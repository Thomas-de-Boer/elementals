package com.elementals.client.water;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * The water cubes to draw this frame, on one shared world grid of {@link WaterLook#CUBE}-sized cells, so shapes that
 * touch merge into one body. Cells inside solid blocks are left out. Coordinates in the shape helpers are world
 * coordinates in blocks; cells are kept relative to an origin near the camera.
 * <p>
 * Each cell carries a small tag (for fire its colour, for air its fade step), so cubes of different colours can share
 * one set and the faces between them are left out. A {@link #view} adds to another set with a fixed tag, so code that
 * picks a set per colour ({@code colors[i].addAt(..)}) still works. The first cube added to a cell keeps it.
 */
public final class WaterVoxels {
	private static final int BITS = 21;
	private static final long OFF = 1L << (BITS - 1);
	private static final long MASK = (1L << BITS) - 1;
	public static final long STEP_X = 1L << (2 * BITS);
	public static final long STEP_Y = 1L << BITS;
	public static final long STEP_Z = 1L;
	/** Safety cap on cells per frame. */
	private static final int MAX_CELLS = 250_000;

	private static final double S = WaterLook.CUBE;
	private static final int N = WaterLook.CELLS_PER_BLOCK;

	final LongOpenHashSet set = new LongOpenHashSet();
	final LongArrayList order = new LongArrayList();
	/** The tag of each cell in {@link #order}. */
	final IntArrayList tags = new IntArrayList();
	/** For a view: the set it adds to, and the tag it adds with. */
	private final WaterVoxels target;
	private final int tag;
	/** Origin in cells. */
	int ox, oy, oz;

	/** Solid blocks, looked up once per frame for all sets (cleared in {@link #frame}). */
	private static final Long2BooleanOpenHashMap SOLID = new Long2BooleanOpenHashMap();
	private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();
	private static Level level;
	/** Cells added this frame, over all sets. */
	private static int frameCells;

	public WaterVoxels() {
		this(null, 0);
	}

	private WaterVoxels(WaterVoxels target, int tag) {
		this.target = target;
		this.tag = tag;
	}

	/** A set that adds its cubes to {@code target}, tagged {@code tag}. */
	static WaterVoxels view(WaterVoxels target, int tag) {
		return new WaterVoxels(target, tag);
	}

	/** Starts a frame: forgets the solid blocks of the last one. Call before any {@link #begin}. */
	static void frame(Level frameLevel) {
		level = frameLevel;
		SOLID.clear();
		frameCells = 0;
	}

	/** Cells added this frame, over all sets. */
	static int frameCells() {
		return frameCells;
	}

	void begin(Level level, BlockPos origin) {
		if (target != null) return;
		set.clear();
		order.clear();
		tags.clear();
		ox = origin.getX() * N;
		oy = origin.getY() * N;
		oz = origin.getZ() * N;
	}

	static long pack(int dx, int dy, int dz) {
		return ((dx + OFF) & MASK) << (2 * BITS) | ((dy + OFF) & MASK) << BITS | ((dz + OFF) & MASK);
	}

	static int unpackX(long k) {
		return (int) (((k >>> (2 * BITS)) & MASK) - OFF);
	}

	static int unpackY(long k) {
		return (int) (((k >>> BITS) & MASK) - OFF);
	}

	static int unpackZ(long k) {
		return (int) ((k & MASK) - OFF);
	}

	public int size() {
		return target != null ? target.size() : order.size();
	}

	/** Adds the cell with absolute cell coordinates (x, y, z), unless it is inside a solid block. */
	public void addCell(int x, int y, int z) {
		if (target != null) target.addCell(x, y, z, tag);
		else addCell(x, y, z, 0);
	}

	private void addCell(int x, int y, int z, int cellTag) {
		if (order.size() >= MAX_CELLS) return;
		long k = pack(x - ox, y - oy, z - oz);
		if (set.contains(k) || solid(Math.floorDiv(x, N), Math.floorDiv(y, N), Math.floorDiv(z, N))) return;
		set.add(k);
		order.add(k);
		tags.add(cellTag);
		frameCells++;
	}

	/** True if the cell with absolute cell coordinates (x, y, z) is inside a solid block. */
	public boolean solidCell(int x, int y, int z) {
		return solid(Math.floorDiv(x, N), Math.floorDiv(y, N), Math.floorDiv(z, N));
	}

	/** True if the cube at absolute cube coordinates (x, y, z) is inside a solid block (looked up once per frame). */
	static boolean solidAt(int x, int y, int z) {
		return solid(Math.floorDiv(x, N), Math.floorDiv(y, N), Math.floorDiv(z, N));
	}

	private static boolean solid(int bx, int by, int bz) {
		long key = BlockPos.asLong(bx, by, bz);
		if (SOLID.containsKey(key)) return SOLID.get(key);
		boolean solid = level.getBlockState(POS.set(bx, by, bz)).isSolid();
		SOLID.put(key, solid);
		return solid;
	}

	public static int cell(double world) {
		return (int) Math.floor(world / S);
	}

	public static double center(int cell) {
		return (cell + 0.5) * S;
	}

	/** Set while a far shape is built (see VoxelLod#coarse): {@link #addAt} adds 2 by 2 by 2 blocks of cubes. */
	static boolean coarse;

	/** The cell containing a point (while {@link #coarse}: the 2 by 2 by 2 block of cells containing it). */
	public void addAt(double x, double y, double z) {
		int cx = cell(x), cy = cell(y), cz = cell(z);
		if (!coarse) {
			addCell(cx, cy, cz);
			return;
		}
		cx &= ~1;
		cy &= ~1;
		cz &= ~1;
		// All 8 lie in one block (blocks are 8 cells wide): one look at whether it is solid.
		if (solid(Math.floorDiv(cx, N), Math.floorDiv(cy, N), Math.floorDiv(cz, N))) return;
		for (int i = 0; i < 8; i++) addCell(cx + (i & 1), cy + (i >> 1 & 1), cz + (i >> 2 & 1));
	}

	/** Cells within {@code r} of a point. With {@code wobble} the surface ripples over time {@code t} (seconds). */
	public void sphere(double cx, double cy, double cz, double r, double wobble, double t) {
		if (r <= 0) return;
		if (r < S * 0.5) {
			addAt(cx, cy, cz);
			return;
		}
		double reach = r * (1 + wobble * 0.25);
		int x0 = cell(cx - reach), x1 = cell(cx + reach);
		int y0 = cell(cy - reach), y1 = cell(cy + reach);
		int z0 = cell(cz - reach), z1 = cell(cz + reach);
		for (int ix = x0; ix <= x1; ix++) {
			double dx = center(ix) - cx;
			for (int iy = y0; iy <= y1; iy++) {
				double dy = center(iy) - cy;
				for (int iz = z0; iz <= z1; iz++) {
					double dz = center(iz) - cz;
					double d2 = dx * dx + dy * dy + dz * dz;
					double rr = r;
					if (wobble != 0) {
						double d = Math.sqrt(d2);
						if (d < 1e-6) d = 1;
						rr = r * (1 + wobble * 0.2 * Math.sin(5 * dx / d + 7 * t) * Math.cos(5 * dy / d + 5 * t + dz / d * 3));
					}
					if (d2 <= rr * rr) addCell(ix, iy, iz);
				}
			}
		}
	}

	/** A point on a curve, for {@link #tube}. */
	public interface Curve {
		double[] at(double u);
	}

	/** A radius along a curve, for {@link #tube}. */
	public interface Radius {
		double at(double u);
	}

	/** A solid tube along {@code curve} from {@code u0} to {@code u1}. */
	public void tube(Curve curve, double u0, double u1, Radius radius) {
		if (u1 <= u0) return;
		double[] a = curve.at(u0), b = curve.at(u1);
		double len = Math.sqrt(sq(b[0] - a[0]) + sq(b[1] - a[1]) + sq(b[2] - a[2])) * 1.4 + 0.5;
		int n = Math.max(2, (int) Math.ceil(len / (S * 0.5)));
		for (int i = 0; i <= n; i++) {
			double u = u0 + (u1 - u0) * i / n;
			double[] p = curve.at(u);
			sphere(p[0], p[1], p[2], radius.at(u), 0, 0);
		}
	}

	private static double sq(double v) {
		return v * v;
	}

	/** A point on a quadratic Bézier curve. */
	public static double[] bezier(double[] a, double[] c, double[] b, double u) {
		double m = 1 - u;
		return new double[]{
				m * m * a[0] + 2 * m * u * c[0] + u * u * b[0],
				m * m * a[1] + 2 * m * u * c[1] + u * u * b[1],
				m * m * a[2] + 2 * m * u * c[2] + u * u * b[2]};
	}

	public static double clamp01(double v) {
		return Math.max(0, Math.min(1, v));
	}

	/** Smoothstep easing. */
	public static double ease(double v) {
		v = clamp01(v);
		return v * v * (3 - 2 * v);
	}

	/** A stable pseudo-random number in [0, 1). */
	public static double hash(int a, int b, int c, int d) {
		double h = Math.sin(a * 127.1 + b * 311.7 + c * 74.7 + d * 19.3) * 43758.5453;
		return h - Math.floor(h);
	}
}
