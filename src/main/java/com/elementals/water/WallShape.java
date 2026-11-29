package com.elementals.water;

import com.elementals.entity.WaterWallEntity;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The shape of a Water Wall (or Ice Wall) as cells of the shared 1/8-block grid. Used by the client to draw it and,
 * for an ice wall, by both sides for its collision, so what you see is exactly what is solid.
 * <ul>
 *     <li>{@link #panel}: a rounded panel facing the owner. The edges are a superellipse that runs a bit past the
 *     3-block mark, so there are no hard cut-offs; it thins out towards the edges and ripples over time.</li>
 *     <li>{@link #squished}: the panel cut off where it hits blocks (floor, ceiling, sides): only the part reachable
 *     from the middle without crossing a block stays, and the cut-off water spreads out as a thin layer along the
 *     block's surface.</li>
 * </ul>
 * One instance per user (it keeps work sets), never shared between the server and client threads.
 * See docs/Tech/Water Rendering.md.
 */
public final class WallShape {
	public static final int N = WaterGrid.CELLS_PER_BLOCK;
	private static final double S = WaterGrid.CUBE;
	private static final int[][] DIRS = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

	/** True if the cell (absolute cell coordinates) is inside a solid block. */
	public interface Solid {
		boolean cell(int x, int y, int z);
	}

	/** Receives cells (absolute cell coordinates). */
	public interface Sink {
		void cell(int x, int y, int z);
	}

	/** Receives panel cells with their position along the wall: a = width, v = height, b = depth. */
	public interface PanelSink {
		void cell(int x, int y, int z, double a, double v, double b);
	}

	private final LongOpenHashSet shape = new LongOpenHashSet();
	private final LongOpenHashSet reached = new LongOpenHashSet();
	private final LongArrayFIFOQueue queue = new LongArrayFIFOQueue();

	public static int cell(double world) {
		return (int) Math.floor(world / S);
	}

	public static double center(int cell) {
		return (cell + 0.5) * S;
	}

	/** A box around every cell the wall can have. */
	public static AABB bounds(WaterWallEntity.Pose pose, double halfHeight) {
		return pose.bounds(WaterWallEntity.HALF_WIDTH + WaterWallEntity.EDGE + 0.2, halfHeight + 0.7, WaterWallEntity.HALF_DEPTH + 0.1)
				.inflate(5 * S);
	}

	/**
	 * The panel's cells. {@code rise} (0..1) grows it while it rises, {@code t} is the time in seconds for the ripples
	 * and {@code wobble} how much it ripples (0 = still).
	 */
	public static void panel(WaterWallEntity.Pose pose, double halfHeight, double rise, double t, double wobble, PanelSink out) {
		double hw = (WaterWallEntity.HALF_WIDTH + WaterWallEntity.EDGE) * rise;
		double hh = (halfHeight + 0.3) * rise;
		if (hw < S || hh < S) return;
		var box = pose.bounds(hw + 0.2, hh + 0.4, WaterWallEntity.HALF_DEPTH + 0.1);
		int x0 = cell(box.minX), x1 = cell(box.maxX);
		int y0 = cell(box.minY), y1 = cell(box.maxY);
		int z0 = cell(box.minZ), z1 = cell(box.maxZ);
		Vec3 c = pose.center(), sd = pose.side(), up = pose.up(), fw = pose.forward();
		double W = wobble;
		for (int ix = x0; ix <= x1; ix++) {
			double rx = center(ix) - c.x;
			for (int iy = y0; iy <= y1; iy++) {
				double ry = center(iy) - c.y;
				for (int iz = z0; iz <= z1; iz++) {
					double rz = center(iz) - c.z;
					double a = rx * sd.x + ry * sd.y + rz * sd.z;
					double v = rx * up.x + ry * up.y + rz * up.z;
					double b = rx * fw.x + ry * fw.y + rz * fw.z;
					// Wavy top edge, plus a gentle ripple all around.
					double top = v > 0 ? 0.25 * W * Math.sin(1.7 * a + 3.1 * t) : 0;
					double ripple = 0.08 * W * Math.sin(2.3 * a + 3.1 * t) * Math.cos(1.9 * v + 2.3 * t);
					double ea = Math.abs(a) / hw, ev = Math.abs(v) / (hh + top);
					double shape = ea * ea * ea * ea + ev * ev * ev * ev;
					if (shape > 1 + ripple) continue;
					double halfDepth = Math.max(0.12, WaterWallEntity.HALF_DEPTH * (1 - 0.6 * shape));
					double carve = 0.12 * W * (0.5 + 0.5 * Math.sin(2.1 * v + 1.7 * a + 4 * t));
					if (Math.abs(b) > halfDepth - carve) continue;
					out.cell(ix, iy, iz, a, v, b);
				}
			}
		}
	}

	/** The panel cut off and squished against blocks. Each cell is given once and is never inside a solid block. */
	public void squished(WaterWallEntity.Pose pose, double halfHeight, double rise, double t, double wobble, Solid solid, Sink out) {
		shape.clear();
		panel(pose, halfHeight, rise, t, wobble, (x, y, z, a, v, b) -> shape.add(key(x, y, z)));
		if (shape.isEmpty()) return;
		reached.clear();
		queue.clear();
		// Start in the middle, or the first free spot from the middle back towards the owner.
		Vec3 c = pose.center(), back = pose.forward().scale(-S);
		for (int i = 0; i <= 2 * N && queue.isEmpty(); i++) {
			Vec3 p = c.add(back.scale(i));
			long k = key(cell(p.x), cell(p.y), cell(p.z));
			if (shape.contains(k) && !solid.cell(kx(k), ky(k), kz(k))) {
				reached.add(k);
				queue.enqueue(k);
			}
		}
		if (queue.isEmpty()) {
			// The middle is blocked: start from the free wall cell closest to it instead, so the wall never vanishes.
			int mx = cell(c.x), my = cell(c.y), mz = cell(c.z);
			long best = 0;
			long bestDist = Long.MAX_VALUE;
			for (long k : shape) {
				int x = kx(k), y = ky(k), z = kz(k);
				long d = (long) (x - mx) * (x - mx) + (long) (y - my) * (y - my) + (long) (z - mz) * (z - mz);
				if (d < bestDist && !solid.cell(x, y, z)) {
					best = k;
					bestDist = d;
				}
			}
			if (bestDist == Long.MAX_VALUE) return;
			reached.add(best);
			queue.enqueue(best);
		}
		while (!queue.isEmpty()) {
			long k = queue.dequeueLong();
			int x = kx(k), y = ky(k), z = kz(k);
			for (int[] d : DIRS) {
				long nk = key(x + d[0], y + d[1], z + d[2]);
				if (!shape.contains(nk) || reached.contains(nk) || solid.cell(x + d[0], y + d[1], z + d[2])) continue;
				reached.add(nk);
				queue.enqueue(nk);
			}
		}
		// Where reached water touches a block that the wall reaches into, the cut-off water spreads out.
		// Collected into the same set (spread cells are never in the panel's reach of a block, so no conflict).
		LongOpenHashSet result = new LongOpenHashSet(reached);
		for (long k : reached) {
			int x = kx(k), y = ky(k), z = kz(k);
			for (int[] d : DIRS) {
				int sx = x + d[0], sy = y + d[1], sz = z + d[2];
				if (!shape.contains(key(sx, sy, sz)) || !solid.cell(sx, sy, sz)) continue;
				// How much of the wall is cut off beyond this point.
				int n = 0;
				while (n < 3 * N && shape.contains(key(sx + d[0] * n, sy + d[1] * n, sz + d[2] * n))) n++;
				spreadAlong(x, y, z, d, n, t, wobble, solid, result);
			}
		}
		for (long k : result) out.cell(kx(k), ky(k), kz(k));
	}

	/** A thin layer of water on the surface of the block in direction {@code d}, wider when more is pushed in. */
	private static void spreadAlong(int x, int y, int z, int[] d, int n, double t, double wobble, Solid solid, LongOpenHashSet out) {
		int reach = Math.min(5, 1 + n / 3);
		// The two axes along the surface.
		int[] p = d[0] != 0 ? new int[]{0, 1, 0} : new int[]{1, 0, 0};
		int[] q = d[2] != 0 ? new int[]{0, 1, 0} : new int[]{0, 0, 1};
		if (d[1] != 0) {
			p = new int[]{1, 0, 0};
			q = new int[]{0, 0, 1};
		}
		for (int i = -reach; i <= reach; i++) {
			for (int j = -reach; j <= reach; j++) {
				double dist = Math.sqrt(i * i + j * j) / reach;
				if (dist > 1 + 0.15 * wobble * Math.sin(i * 1.3 + j * 0.9 + t * 4)) continue;
				int cx = x + p[0] * i + q[0] * j, cy = y + p[1] * i + q[1] * j, cz = z + p[2] * i + q[2] * j;
				// Only against the surface: no layer hanging in the air past an edge.
				if (!solid.cell(cx + d[0], cy + d[1], cz + d[2])) continue;
				if (!solid.cell(cx, cy, cz)) out.add(key(cx, cy, cz));
				int bx = cx - d[0], by = cy - d[1], bz = cz - d[2];
				if (n > 6 && dist < 0.5 && !solid.cell(bx, by, bz)) out.add(key(bx, by, bz));
			}
		}
	}

	public static long key(int x, int y, int z) {
		return ((long) (x & 0x1FFFFF) << 42) | ((long) (y & 0x1FFFFF) << 21) | (z & 0x1FFFFF);
	}

	public static int kx(long k) {
		return (int) (k >> 42) << 11 >> 11;
	}

	public static int ky(long k) {
		return (int) ((k >> 21) & 0x1FFFFF) << 11 >> 11;
	}

	public static int kz(long k) {
		return (int) (k & 0x1FFFFF) << 11 >> 11;
	}
}
