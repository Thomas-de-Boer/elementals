package com.elementals.client.water;

import com.elementals.entity.SpillWaveEntity;
import com.elementals.entity.WaterBallEntity;
import com.elementals.entity.WaterWallEntity;
import com.elementals.water.SpillFlow;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

import static com.elementals.client.water.WaterVoxels.ease;
import static com.elementals.client.water.WaterVoxels.hash;

/**
 * Draws all bent water as one mesh of water cubes each frame: the short effects ({@link WaterEffects}) and the
 * water entities (ball, held wall, spill wave). Only the outside faces are drawn, and each face shows the part of
 * the vanilla water texture that belongs at that spot in the world, so the texture runs across cubes.
 * See docs/Tech/Water Rendering.md.
 */
public final class WaterRenderer {
	private static final double S = WaterLook.CUBE;
	private static final int N = WaterLook.CELLS_PER_BLOCK;
	private static final double W = WaterLook.WOBBLE;
	/** Water entities farther from the camera than this are not drawn. */
	private static final double ENTITY_RANGE = 96;
	private static RenderType renderType;

	private static final WaterVoxels VOXELS = new WaterVoxels();
	private static final Long2IntOpenHashMap LIGHT = new Long2IntOpenHashMap();
	private static final Long2IntOpenHashMap TINT = new Long2IntOpenHashMap();

	/** Per face: neighbour step, normal, the 4 corners (as 0/1 cell offsets), and which axes the texture uses. */
	private static final long[] NEIGHBOUR = {WaterVoxels.STEP_X, -WaterVoxels.STEP_X, WaterVoxels.STEP_Y, -WaterVoxels.STEP_Y, WaterVoxels.STEP_Z, -WaterVoxels.STEP_Z};
	private static final int[][] NORMAL = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
	private static final int[][][] CORNERS = {
			{{1, 0, 0}, {1, 1, 0}, {1, 1, 1}, {1, 0, 1}},
			{{0, 0, 1}, {0, 1, 1}, {0, 1, 0}, {0, 0, 0}},
			{{0, 1, 1}, {1, 1, 1}, {1, 1, 0}, {0, 1, 0}},
			{{0, 0, 0}, {1, 0, 0}, {1, 0, 1}, {0, 0, 1}},
			{{1, 0, 1}, {1, 1, 1}, {0, 1, 1}, {0, 0, 1}},
			{{0, 0, 0}, {0, 1, 0}, {1, 1, 0}, {1, 0, 0}}};
	/** Texture axes per face: 0 = x, 1 = y, 2 = z (u axis, v axis). */
	private static final int[][] UV_AXES = {{2, 1}, {2, 1}, {0, 2}, {0, 2}, {0, 1}, {0, 1}};

	private WaterRenderer() {
	}

	public static void init() {
		WaterEffects.init();
		LevelRenderEvents.COLLECT_SUBMITS.register(WaterRenderer::collect);
	}

	/** Client time in seconds, smooth between ticks. */
	static double now(ClientLevel level) {
		float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
		return (level.getGameTime() + partial) / 20.0;
	}

	private static void collect(LevelRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		ClientLevel level = mc.level;
		if (level == null) return;
		Vec3 cam = context.levelState().cameraRenderState.pos;
		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		double now = now(level);

		VOXELS.begin(level, BlockPos.containing(cam));
		WaterEffects.collect(VOXELS, level, now, partial);
		for (Entity e : level.entitiesForRendering()) {
			if (e.position().distanceToSqr(cam) > ENTITY_RANGE * ENTITY_RANGE) continue;
			if (e instanceof WaterBallEntity ball) ball(ball, partial, now);
			else if (e instanceof WaterWallEntity wall) wall(wall, partial, now);
			else if (e instanceof SpillWaveEntity wave) wave(wave, partial);
		}
		if (VOXELS.size() == 0) return;

		Mesh mesh = Mesh.build(level, cam);
		if (mesh.quads == 0) return;
		if (renderType == null) renderType = RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);
		context.submitNodeCollector().submitCustomGeometry(context.poseStack(), renderType, mesh::emit);
	}

	// ---- shapes of the water entities (same math as the look preview) ----

	private static void ball(WaterBallEntity ball, float partial, double now) {
		Vec3 p = ball.getPosition(partial).add(0, ball.getBbHeight() / 2, 0);
		double grow = ease((ball.tickCount + partial) / 2.0);
		VOXELS.sphere(p.x, p.y, p.z, WaterBallEntity.RADIUS * grow, W, now);
	}

	/**
	 * The held wall: a rounded panel facing its owner, following their view. The edges are a superellipse that
	 * runs a bit past the 3-block mark, so there are no hard cut-offs; it thins out towards the edges and ripples.
	 * Where it hits blocks (floor, ceiling, sides) it is cut off and squishes: the water that would be inside or
	 * behind the block spreads out as a thin layer along the block's surface.
	 */
	private static void wall(WaterWallEntity wall, float partial, double now) {
		WaterWallEntity.Pose pose = wall.clientPose(partial);
		double halfHeight = wall.wallHeight() / 2.0;
		float dropAge = wall.clientDropAge(partial);
		boolean dropping = dropAge >= 0;
		double rise = dropping ? 1 : ease((wall.tickCount + partial) / WaterWallEntity.RISE_TICKS);
		// While dropping, the ripples freeze as they were when the drop started.
		double tt = dropping ? now - dropAge / 20.0 : now;
		double dT = dropping ? dropAge / 20.0 : 0;

		double hw = (WaterWallEntity.HALF_WIDTH + WaterWallEntity.EDGE) * rise;
		double hh = (halfHeight + 0.3) * rise;
		if (hw < S || hh < S) return;
		var box = pose.bounds(hw + 0.2, hh + 0.4, WaterWallEntity.HALF_DEPTH + 0.1);
		int x0 = WaterVoxels.cell(box.minX), x1 = WaterVoxels.cell(box.maxX);
		int y0 = WaterVoxels.cell(box.minY), y1 = WaterVoxels.cell(box.maxY);
		int z0 = WaterVoxels.cell(box.minZ), z1 = WaterVoxels.cell(box.maxZ);
		Vec3 c = pose.center(), sd = pose.side(), up = pose.up(), fw = pose.forward();
		SHAPE.clear();
		for (int ix = x0; ix <= x1; ix++) {
			double rx = WaterVoxels.center(ix) - c.x;
			for (int iy = y0; iy <= y1; iy++) {
				double ry = WaterVoxels.center(iy) - c.y;
				for (int iz = z0; iz <= z1; iz++) {
					double rz = WaterVoxels.center(iz) - c.z;
					double a = rx * sd.x + ry * sd.y + rz * sd.z;
					double v = rx * up.x + ry * up.y + rz * up.z;
					double b = rx * fw.x + ry * fw.y + rz * fw.z;
					// Wavy top edge, plus a gentle ripple all around.
					double top = v > 0 ? 0.25 * W * Math.sin(1.7 * a + 3.1 * tt) : 0;
					double ripple = 0.08 * W * Math.sin(2.3 * a + 3.1 * tt) * Math.cos(1.9 * v + 2.3 * tt);
					double ea = Math.abs(a) / hw, ev = Math.abs(v) / (hh + top);
					double shape = ea * ea * ea * ea + ev * ev * ev * ev;
					if (shape > 1 + ripple) continue;
					double halfDepth = Math.max(0.12, WaterWallEntity.HALF_DEPTH * (1 - 0.6 * shape));
					double carve = 0.12 * W * (0.5 + 0.5 * Math.sin(2.1 * v + 1.7 * a + 4 * tt));
					if (Math.abs(b) > halfDepth - carve) continue;
					if (!dropping) {
						SHAPE.add(key(ix, iy, iz));
						continue;
					}
					double delay = 0.08 * hash((int) Math.floor(a * N), 0, 0, 1);
					double fall = 0.5 * 30 * Math.pow(Math.max(0, dT - delay), 2);
					VOXELS.addCell(ix, WaterVoxels.cell(WaterVoxels.center(iy) - fall), iz);
				}
			}
		}
		if (!dropping) squish(pose, tt);
	}

	/** Cells of the held wall's shape this frame, and the ones reachable from its middle without crossing a block. */
	private static final LongOpenHashSet SHAPE = new LongOpenHashSet();
	private static final LongOpenHashSet REACHED = new LongOpenHashSet();
	private static final LongArrayFIFOQueue QUEUE = new LongArrayFIFOQueue();
	private static final int[][] DIRS = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

	private static long key(int x, int y, int z) {
		return ((long) (x & 0x1FFFFF) << 42) | ((long) (y & 0x1FFFFF) << 21) | (z & 0x1FFFFF);
	}

	private static int kx(long k) {
		return (int) (k >> 42) << 11 >> 11;
	}

	private static int ky(long k) {
		return (int) ((k >> 21) & 0x1FFFFF) << 11 >> 11;
	}

	private static int kz(long k) {
		return (int) (k & 0x1FFFFF) << 11 >> 11;
	}

	/**
	 * Keeps only the part of the wall reachable from its middle without passing through a block (so nothing comes
	 * out on the other side of a floor, ceiling or side block), and spreads the cut-off water along the surfaces
	 * it pushes against.
	 */
	private static void squish(WaterWallEntity.Pose pose, double t) {
		REACHED.clear();
		QUEUE.clear();
		// Start in the middle, or the first free spot from the middle back towards the owner.
		Vec3 c = pose.center(), back = pose.forward().scale(-S);
		for (int i = 0; i <= 2 * N && QUEUE.isEmpty(); i++) {
			Vec3 p = c.add(back.scale(i));
			long k = key(WaterVoxels.cell(p.x), WaterVoxels.cell(p.y), WaterVoxels.cell(p.z));
			if (SHAPE.contains(k) && !VOXELS.solidCell(kx(k), ky(k), kz(k))) {
				REACHED.add(k);
				QUEUE.enqueue(k);
			}
		}
		if (QUEUE.isEmpty()) {
			// The middle is blocked: start from the free wall cell closest to it instead, so the wall never vanishes.
			int mx = WaterVoxels.cell(c.x), my = WaterVoxels.cell(c.y), mz = WaterVoxels.cell(c.z);
			long best = 0;
			long bestDist = Long.MAX_VALUE;
			for (long k : SHAPE) {
				int x = kx(k), y = ky(k), z = kz(k);
				long d = (long) (x - mx) * (x - mx) + (long) (y - my) * (y - my) + (long) (z - mz) * (z - mz);
				if (d < bestDist && !VOXELS.solidCell(x, y, z)) {
					best = k;
					bestDist = d;
				}
			}
			if (bestDist == Long.MAX_VALUE) return;
			REACHED.add(best);
			QUEUE.enqueue(best);
		}
		while (!QUEUE.isEmpty()) {
			long k = QUEUE.dequeueLong();
			int x = kx(k), y = ky(k), z = kz(k);
			VOXELS.addCell(x, y, z);
			for (int[] d : DIRS) {
				long nk = key(x + d[0], y + d[1], z + d[2]);
				if (!SHAPE.contains(nk) || REACHED.contains(nk) || VOXELS.solidCell(x + d[0], y + d[1], z + d[2])) continue;
				REACHED.add(nk);
				QUEUE.enqueue(nk);
			}
		}
		// Where reached water touches a block that the wall reaches into, the cut-off water spreads out.
		for (long k : REACHED) {
			int x = kx(k), y = ky(k), z = kz(k);
			for (int[] d : DIRS) {
				int sx = x + d[0], sy = y + d[1], sz = z + d[2];
				if (!SHAPE.contains(key(sx, sy, sz)) || !VOXELS.solidCell(sx, sy, sz)) continue;
				// How much of the wall is cut off beyond this point.
				int n = 0;
				while (n < 3 * N && SHAPE.contains(key(sx + d[0] * n, sy + d[1] * n, sz + d[2] * n))) n++;
				spreadAlong(x, y, z, d, n, t);
			}
		}
	}

	/** A thin layer of water on the surface of the block in direction {@code d}, wider when more is pushed in. */
	private static void spreadAlong(int x, int y, int z, int[] d, int n, double t) {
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
				if (dist > 1 + 0.15 * W * Math.sin(i * 1.3 + j * 0.9 + t * 4)) continue;
				int cx = x + p[0] * i + q[0] * j, cy = y + p[1] * i + q[1] * j, cz = z + p[2] * i + q[2] * j;
				// Only against the surface: no layer hanging in the air past an edge.
				if (!VOXELS.solidCell(cx + d[0], cy + d[1], cz + d[2])) continue;
				VOXELS.addCell(cx, cy, cz);
				if (n > 6 && dist < 0.5) VOXELS.addCell(cx - d[0], cy - d[1], cz - d[2]);
			}
		}
	}

	/**
	 * The spill wave: a ring whose front moves along each ray of its SpillFlow (faster downhill), getting thinner
	 * as it spreads; curtains where it pours over an edge, splashes where it lands or hits a block, and puddles
	 * where it got stuck.
	 */
	private static void wave(SpillWaveEntity wave, float partial) {
		double age = wave.tickCount + partial;
		double tau = age / 20.0;
		SpillFlow flow = wave.flow();
		int seed = wave.getId();
		Vec3 c = wave.position();
		double band = SpillWaveEntity.BAND;

		// The front and how far it has faded, per ray.
		double maxFront = 0;
		for (int r = 0; r < SpillFlow.RAYS; r++) {
			double stopped = flow.stoppedFor(r, age);
			FADE[r] = stopped > 0 ? stopped / SpillWaveEntity.FADE_TICKS : 0;
			FRONT[r] = FADE[r] >= 1 ? Double.NaN : flow.front(r, age);
			if (!Double.isNaN(FRONT[r])) maxFront = Math.max(maxFront, FRONT[r]);
		}
		if (maxFront > 0) {
			int x0 = WaterVoxels.cell(c.x - maxFront), x1 = WaterVoxels.cell(c.x + maxFront);
			int z0 = WaterVoxels.cell(c.z - maxFront), z1 = WaterVoxels.cell(c.z + maxFront);
			for (int ix = x0; ix <= x1; ix++) {
				for (int iz = z0; iz <= z1; iz++) {
					double x = WaterVoxels.center(ix), z = WaterVoxels.center(iz);
					double dx = x - c.x, dz = z - c.z;
					double d = Math.hypot(dx, dz);
					if (d > maxFront) continue;
					int r = flow.ray(x, z);
					double f = FRONT[r];
					if (Double.isNaN(f) || d > f || d < f - band) continue;
					double base = flow.levelAt(r, d);
					if (Double.isNaN(base)) continue;
					double k = (d - (f - band)) / band;
					double ang = Math.atan2(dz, dx);
					double h = SpillWaveEntity.heightAt(d) * (0.35 + 0.65 * Math.sin(Math.min(1, k * 1.15) * Math.PI * 0.85))
							* (0.75 + 0.25 * W * Math.sin(ang * 7 + tau * 9));
					double fade = FADE[r];
					h *= (1 - fade * 0.6) * Math.min(1, 0.4 + f);
					int yb = WaterVoxels.cell(base + 1.0E-3);
					for (int iy = 0; iy * S < h; iy++) {
						if (fade > 0 && hash(ix, iy, iz, seed) < fade) continue;
						VOXELS.addCell(ix, yb + iy, iz);
					}
				}
			}
		}

		// Pouring over edges: a short curtain falling down, and a splash where it lands.
		var falls = flow.falls();
		for (int i = 0; i < falls.size(); i++) {
			SpillFlow.Fall fall = falls.get(i);
			double since = age - fall.arrival();
			double fallTicks = fall.fallTicks();
			if (since < 0 || since > fallTicks + 6) continue;
			double height = fall.fromY() - fall.toY();
			// The curtain's bottom moves down as the water falls; its top drains after a moment.
			double bottom = fall.fromY() - Math.min(height, 0.5 * 0.08 * since * since);
			double top = since > 4 ? fall.fromY() - Math.min(height, 0.5 * 0.08 * (since - 4) * (since - 4)) : fall.fromY();
			int cx = WaterVoxels.cell(fall.x()), cz = WaterVoxels.cell(fall.z());
			for (int iy = WaterVoxels.cell(bottom); iy <= WaterVoxels.cell(top - 1.0E-3); iy++) {
				VOXELS.addCell(cx, iy, cz);
				if (hash(cx, iy, cz, seed) < 0.5) VOXELS.addCell(cx, iy, cz + 1);
			}
			int bit = flow.bounces().size() + i;
			if (since >= fallTicks && !wave.clientPlayed.get(bit)) {
				wave.clientPlayed.set(bit);
				WaterEffects.splash(new Vec3(fall.x(), fall.toY() + 0.05, fall.z()), 3, 1.0);
			}
		}

		// Hitting a block: splash up and back.
		var bounces = flow.bounces();
		for (int i = 0; i < bounces.size(); i++) {
			SpillFlow.Bounce b = bounces.get(i);
			if (age >= b.arrival() && !wave.clientPlayed.get(i)) {
				wave.clientPlayed.set(i);
				double strength = SpillWaveEntity.heightAt(Math.hypot(b.x() - c.x, b.z() - c.z)) / SpillWaveEntity.HEIGHT;
				WaterEffects.splashBack(new Vec3(b.x(), b.y() + 0.1, b.z()), -b.dx(), -b.dz(), strength < 0.5 ? 1 : 2);
			}
		}

		// Puddles where the water got stuck.
		double life = wave.lifeTicks();
		for (SpillFlow.Pool pool : flow.pools()) {
			if (!wave.poolActive(pool, age)) continue;
			double end = life - SpillWaveEntity.POOL_EXTRA_TICKS;
			double poolFade = age > end ? (age - end) / SpillWaveEntity.POOL_EXTRA_TICKS : 0;
			double grow = ease((age - pool.arrival()) / 6 + 0.3);
			double pr = SpillFlow.POOL_RADIUS * grow;
			int x0 = WaterVoxels.cell(pool.x() - pr), x1 = WaterVoxels.cell(pool.x() + pr);
			int z0 = WaterVoxels.cell(pool.z() - pr), z1 = WaterVoxels.cell(pool.z() + pr);
			int yb = WaterVoxels.cell(pool.y() + 1.0E-3);
			for (int ix = x0; ix <= x1; ix++) {
				for (int iz = z0; iz <= z1; iz++) {
					double d = Math.hypot(WaterVoxels.center(ix) - pool.x(), WaterVoxels.center(iz) - pool.z()) / Math.max(pr, 1.0E-3);
					if (d > 1) continue;
					double h = SpillFlow.POOL_HEIGHT * (1 - d * d) * (0.85 + 0.15 * W * Math.sin(d * 9 - tau * 6)) * (1 - poolFade);
					for (int iy = 0; iy * S < h; iy++) {
						if (poolFade > 0 && hash(ix, iy, iz, seed + 1) < poolFade) continue;
						VOXELS.addCell(ix, yb + iy, iz);
					}
				}
			}
		}
	}

	private static final double[] FRONT = new double[SpillFlow.RAYS];
	private static final double[] FADE = new double[SpillFlow.RAYS];

	// ---- meshing ----

	/** The faces to draw this frame, kept as plain arrays until the geometry is drawn. */
	private static final class Mesh {
		/** Per quad: 4 corners x (x, y, z, u, v) relative to the camera, plus face index, color and light. */
		final float[] verts;
		final int[] faceColorLight;
		int quads;

		private Mesh(int maxQuads) {
			verts = new float[maxQuads * 20];
			faceColorLight = new int[maxQuads * 3];
		}

		static Mesh build(ClientLevel level, Vec3 cam) {
			WaterVoxels v = VOXELS;
			LIGHT.clear();
			TINT.clear();
			TextureAtlasSprite sprite = Minecraft.getInstance().getModelManager().getFluidStateModelSet()
					.get(Fluids.WATER.defaultFluidState()).stillMaterial().sprite();
			Mesh mesh = new Mesh(countFaces(v));
			BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
			int[] cell = new int[3];
			for (int i = 0; i < v.order.size(); i++) {
				long k = v.order.getLong(i);
				cell[0] = WaterVoxels.unpackX(k) + v.ox;
				cell[1] = WaterVoxels.unpackY(k) + v.oy;
				cell[2] = WaterVoxels.unpackZ(k) + v.oz;
				pos.set(Math.floorDiv(cell[0], N), Math.floorDiv(cell[1], N), Math.floorDiv(cell[2], N));
				int light = light(level, pos);
				int color = (WaterLook.ALPHA << 24) | (tint(level, pos) & 0xFFFFFF);
				for (int f = 0; f < 6; f++) {
					if (v.set.contains(k + NEIGHBOUR[f])) continue;
					// A face against a solid block can't be seen, and would flicker with the block's own face.
					int[] nb = NORMAL[f];
					if (v.solidCell(cell[0] + nb[0], cell[1] + nb[1], cell[2] + nb[2])) continue;
					int q = mesh.quads++;
					int[] axes = UV_AXES[f];
					for (int c = 0; c < 4; c++) {
						int[] corner = CORNERS[f][c];
						int o = q * 20 + c * 5;
						mesh.verts[o] = (float) ((cell[0] + corner[0]) * S - cam.x);
						mesh.verts[o + 1] = (float) ((cell[1] + corner[1]) * S - cam.y);
						mesh.verts[o + 2] = (float) ((cell[2] + corner[2]) * S - cam.z);
						// Position inside the block (0..1) picks the matching part of the texture.
						float fu = (Math.floorMod(cell[axes[0]], N) + corner[axes[0]]) / (float) N;
						float fv = (Math.floorMod(cell[axes[1]], N) + corner[axes[1]]) / (float) N;
						mesh.verts[o + 3] = sprite.getU(fu);
						mesh.verts[o + 4] = sprite.getV(1 - fv);
					}
					mesh.faceColorLight[q * 3] = f;
					mesh.faceColorLight[q * 3 + 1] = color;
					mesh.faceColorLight[q * 3 + 2] = light;
				}
			}
			return mesh;
		}

		private static int countFaces(WaterVoxels v) {
			int faces = 0;
			for (int i = 0; i < v.order.size(); i++) {
				long k = v.order.getLong(i);
				for (long step : NEIGHBOUR) if (!v.set.contains(k + step)) faces++;
			}
			return faces;
		}

		private static int light(ClientLevel level, BlockPos pos) {
			long key = pos.asLong();
			if (LIGHT.containsKey(key)) return LIGHT.get(key);
			int light = LightCoordsUtil.pack(level.getBrightness(LightLayer.BLOCK, pos), level.getBrightness(LightLayer.SKY, pos));
			LIGHT.put(key, light);
			return light;
		}

		private static int tint(ClientLevel level, BlockPos pos) {
			long key = pos.asLong();
			if (TINT.containsKey(key)) return TINT.get(key);
			int tint = BiomeColors.getAverageWaterColor(level, pos);
			TINT.put(key, tint);
			return tint;
		}

		void emit(PoseStack.Pose pose, VertexConsumer buffer) {
			for (int q = 0; q < quads; q++) {
				int[] n = NORMAL[faceColorLight[q * 3]];
				int color = faceColorLight[q * 3 + 1], light = faceColorLight[q * 3 + 2];
				for (int c = 0; c < 4; c++) {
					int o = q * 20 + c * 5;
					buffer.addVertex(pose, verts[o], verts[o + 1], verts[o + 2])
							.setColor(color)
							.setUv(verts[o + 3], verts[o + 4])
							.setOverlay(OverlayTexture.NO_OVERLAY)
							.setLight(light)
							.setNormal(pose, n[0], n[1], n[2]);
				}
			}
		}
	}
}
