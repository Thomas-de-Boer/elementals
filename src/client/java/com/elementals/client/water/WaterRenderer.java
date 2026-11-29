package com.elementals.client.water;

import com.elementals.entity.SpillWaveEntity;
import com.elementals.entity.WaterBallEntity;
import com.elementals.entity.WaterWallEntity;
import com.elementals.water.SpillFlow;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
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
						if (VOXELS.solidCell(ix, iy, iz)) {
							// Pushed into the ground: remember it, it spreads out over the ground below.
							long col = column(ix, iz);
							BURIED.addTo(col, 1);
							if (!BURIED_TOP.containsKey(col) || BURIED_TOP.get(col) < iy) BURIED_TOP.put(col, iy);
						} else {
							VOXELS.addCell(ix, iy, iz);
						}
						continue;
					}
					double delay = 0.08 * hash((int) Math.floor(a * N), 0, 0, 1);
					double fall = 0.5 * 30 * Math.pow(Math.max(0, dT - delay), 2);
					VOXELS.addCell(ix, WaterVoxels.cell(WaterVoxels.center(iy) - fall), iz);
				}
			}
		}
		spreadBuried(tt);
	}

	/** Per column (cell x, z): how many wall cells ended up inside blocks, and the highest of them. */
	private static final Long2IntOpenHashMap BURIED = new Long2IntOpenHashMap();
	private static final Long2IntOpenHashMap BURIED_TOP = new Long2IntOpenHashMap();

	private static long column(int x, int z) {
		return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
	}

	/**
	 * Water of the wall that is pushed into the ground spreads out as a thin puddle on top of it, wider where
	 * more is pushed in, instead of disappearing into the blocks.
	 */
	private static void spreadBuried(double t) {
		for (var entry : BURIED.long2IntEntrySet()) {
			long col = entry.getLongKey();
			int n = entry.getIntValue();
			int cx = (int) (col >> 32), cz = (int) col;
			// Find the ground surface above the buried cells (at most 3 blocks up).
			int y = BURIED_TOP.get(col) + 1;
			for (int k = 0; k < 3 * N && VOXELS.solidCell(cx, y, cz); k++) y++;
			if (VOXELS.solidCell(cx, y, cz)) continue;
			int reach = Math.min(5, 1 + n / 3);
			for (int dx = -reach; dx <= reach; dx++) {
				for (int dz = -reach; dz <= reach; dz++) {
					double d = Math.sqrt(dx * dx + dz * dz) / reach;
					if (d > 1 + 0.15 * W * Math.sin(dx * 1.3 + dz * 0.9 + t * 4)) continue;
					int x = cx + dx, z = cz + dz;
					// Only on ground: no puddles floating over an edge.
					if (!VOXELS.solidCell(x, y - 1, z)) continue;
					VOXELS.addCell(x, y, z);
					if (n > 6 && d < 0.5) VOXELS.addCell(x, y + 1, z);
				}
			}
		}
		BURIED.clear();
		BURIED_TOP.clear();
	}

	/** The spill wave: a ring that follows the ground (see SpillFlow), plus puddles where water got stuck. */
	private static void wave(SpillWaveEntity wave, float partial) {
		float ageTicks = wave.tickCount + partial;
		double tau = ageTicks / 20.0;
		SpillFlow flow = wave.flow();
		int seed = wave.getId();

		double fade = ageTicks > SpillWaveEntity.GROW_TICKS ? (ageTicks - SpillWaveEntity.GROW_TICKS) / SpillWaveEntity.FADE_TICKS : 0;
		if (fade < 1) {
			double r = SpillWaveEntity.radius(ageTicks);
			double band = SpillWaveEntity.BAND;
			Vec3 c = wave.position();
			int x0 = WaterVoxels.cell(c.x - r), x1 = WaterVoxels.cell(c.x + r);
			int z0 = WaterVoxels.cell(c.z - r), z1 = WaterVoxels.cell(c.z + r);
			for (int ix = x0; ix <= x1; ix++) {
				for (int iz = z0; iz <= z1; iz++) {
					double x = WaterVoxels.center(ix), z = WaterVoxels.center(iz);
					double dx = x - c.x, dz = z - c.z;
					double d = Math.hypot(dx, dz);
					if (d > r || d < r - band) continue;
					double base = flow.levelAt(x, z);
					if (Double.isNaN(base)) continue;
					double k = (d - (r - band)) / band;
					double ang = Math.atan2(dz, dx);
					double h = SpillWaveEntity.HEIGHT * (0.35 + 0.65 * Math.sin(Math.min(1, k * 1.15) * Math.PI * 0.85))
							* (0.75 + 0.25 * W * Math.sin(ang * 7 + tau * 9));
					h *= (1 - fade * 0.6) * Math.min(1, 0.4 + r);
					int yb = WaterVoxels.cell(base + 1.0E-3);
					for (int iy = 0; iy * S < h; iy++) {
						if (fade > 0 && hash(ix, iy, iz, seed) < fade) continue;
						VOXELS.addCell(ix, yb + iy, iz);
					}
				}
			}
		}

		for (SpillFlow.Pool pool : flow.pools()) {
			if (!SpillWaveEntity.poolActive(pool, ageTicks)) continue;
			double end = SpillWaveEntity.LIFE_TICKS - SpillWaveEntity.POOL_EXTRA_TICKS;
			double poolFade = ageTicks > end ? (ageTicks - end) / SpillWaveEntity.POOL_EXTRA_TICKS : 0;
			double grow = ease((SpillWaveEntity.radius(ageTicks) - pool.distance()) / 0.5 + 0.3);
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
