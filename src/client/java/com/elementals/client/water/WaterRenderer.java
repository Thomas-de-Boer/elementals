package com.elementals.client.water;

import com.elementals.entity.SpillWaveEntity;
import com.elementals.entity.RockEntity;
import com.elementals.entity.WaterPuddleEntity;
import com.elementals.entity.HeldWaterEntity;
import com.elementals.water.WaterSource;
import com.elementals.entity.EarthShapeEntity;
import com.elementals.entity.EarthArmorEntity;
import com.elementals.earth.EarthBlocks;
import com.elementals.earth.EarthMaterials;
import net.minecraft.world.level.block.state.BlockState;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import com.elementals.entity.WaterBallEntity;
import com.elementals.entity.WaterWallEntity;
import com.elementals.water.SpillFlow;
import com.elementals.water.WallShape;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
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
	/** Ice cubes (the Ice Wall, ice chips), drawn the same way with the ice texture. */
	private static final WaterVoxels ICE = new WaterVoxels();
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
		EarthEffects.init();
		com.elementals.client.earth.CameraShake.init();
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
		ICE.begin(level, BlockPos.containing(cam));
		earthFrame(level, BlockPos.containing(cam));
		WaterEffects.collect(VOXELS, ICE, level, now, partial);
		EarthEffects.collect(WaterRenderer::earth, level, now);
		for (Entity e : level.entitiesForRendering()) {
			if (e.position().distanceToSqr(cam) > ENTITY_RANGE * ENTITY_RANGE) continue;
			if (e instanceof WaterBallEntity ball) ball(ball, partial, now);
			else if (e instanceof WaterWallEntity wall) wall(wall, partial, now);
			else if (e instanceof SpillWaveEntity wave) wave(wave, partial);
			else if (e instanceof RockEntity rock) rock(rock, partial);
			else if (e instanceof WaterPuddleEntity puddle) puddle(puddle, partial, now);
			else if (e instanceof HeldWaterEntity held) held(held, level, partial, now);
			else if (e instanceof EarthShapeEntity shape) earthShape(shape, partial);
			else if (e instanceof EarthArmorEntity armor) earthArmor(armor, level, partial);
		}
		if (VOXELS.size() == 0 && ICE.size() == 0 && EARTH_USED.isEmpty()) return;
		if (renderType == null) renderType = RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);

		if (VOXELS.size() > 0) {
			TextureAtlasSprite water = mc.getModelManager().getFluidStateModelSet().get(Fluids.WATER.defaultFluidState()).stillMaterial().sprite();
			Mesh mesh = Mesh.build(level, cam, VOXELS, water, WaterLook.ALPHA, true);
			if (mesh.quads > 0) context.submitNodeCollector().submitCustomGeometry(context.poseStack(), renderType, mesh::emit);
		}
		if (ICE.size() > 0) {
			TextureAtlasSprite ice = mc.getModelManager().getBlockStateModelSet().getParticleMaterial(Blocks.ICE.defaultBlockState()).sprite();
			Mesh mesh = Mesh.build(level, cam, ICE, ice, WaterLook.ICE_ALPHA, false);
			if (mesh.quads > 0) context.submitNodeCollector().submitCustomGeometry(context.poseStack(), renderType, mesh::emit);
		}
		// Earth: one mesh per block, with that block's texture, not see-through.
		for (BlockState state : EARTH_USED) {
			WaterVoxels v = EARTH.get(state);
			if (v.size() == 0) continue;
			// Grass on top of a shape: the grass top, in the biome's grass colour.
			boolean grass = state.is(Blocks.GRASS_BLOCK);
			TextureAtlasSprite sprite = grass
					? mc.getAtlasManager().getAtlasOrThrow(net.minecraft.data.AtlasIds.BLOCKS).getSprite(GRASS_TOP)
					: mc.getModelManager().getBlockStateModelSet().getParticleMaterial(state).sprite();
			Mesh mesh = Mesh.build(level, cam, v, sprite, 255, grass ? Mesh.TINT_GRASS : Mesh.TINT_NONE);
			if (mesh.quads > 0) context.submitNodeCollector().submitCustomGeometry(context.poseStack(), renderType, mesh::emit);
		}
	}

	/**
	 * Water held at a bender's hands while they type: a wobbling blob at their bending point, bigger with their bender
	 * level. It fills up as the stream from the source lands. See docs/Bending Styles/Water Abilities.md "Where the
	 * water comes from".
	 */
	private static void held(HeldWaterEntity held, ClientLevel level, float partial, double now) {
		Entity owner = level.getEntity(held.ownerId());
		if (owner == null) return;
		double r = HeldWaterEntity.radius(held.benderLevel()) * ease(held.filled(partial));
		if (r < S * 0.5) return;
		Vec3 p = WaterSource.bendingPoint(owner, partial);
		VOXELS.sphere(p.x, p.y, p.z, r, W, now);
	}

	/** A puddle left by Push & Pull: a flat round pool, 1 cube high at the rim and 2 in the middle, with a wobbly edge. */
	private static void puddle(WaterPuddleEntity puddle, float partial, double now) {
		double r = puddle.radiusNow(partial);
		if (r < S) return;
		Vec3 p = puddle.getPosition(partial);
		int y0 = WaterVoxels.cell(p.y + 1.0E-3);
		for (int ix = WaterVoxels.cell(p.x - r - S); ix <= WaterVoxels.cell(p.x + r + S); ix++) {
			for (int iz = WaterVoxels.cell(p.z - r - S); iz <= WaterVoxels.cell(p.z + r + S); iz++) {
				double dx = WaterVoxels.center(ix) - p.x, dz = WaterVoxels.center(iz) - p.z;
				double d = Math.hypot(dx, dz) / r;
				double edge = 1 + 0.15 * W * Math.sin(Math.atan2(dz, dx) * 5 + now * 3);
				if (d > edge) continue;
				VOXELS.addCell(ix, y0, iz);
				if (d < 0.5 * edge) VOXELS.addCell(ix, y0 + 1, iz);
			}
		}
	}

	// ---- earth ----

	private static final net.minecraft.resources.Identifier GRASS_TOP = net.minecraft.resources.Identifier.withDefaultNamespace("block/grass_block_top");

	/** Earth cubes, one set per block (each is drawn with that block's texture). Reused between frames. */
	private static final Map<BlockState, WaterVoxels> EARTH = new HashMap<>();
	private static final Set<BlockState> EARTH_USED = new LinkedHashSet<>();
	private static ClientLevel frameLevel;
	private static BlockPos frameOrigin;

	private static void earthFrame(ClientLevel level, BlockPos origin) {
		frameLevel = level;
		frameOrigin = origin;
		EARTH_USED.clear();
	}

	/** The earth cubes of this block for this frame. */
	static WaterVoxels earth(BlockState state) {
		WaterVoxels v = EARTH.computeIfAbsent(state, s -> new WaterVoxels());
		if (EARTH_USED.add(state)) v.begin(frameLevel, frameOrigin);
		return v;
	}

	/**
	 * A wall, pillar or trap of rock: its columns cut to how far it has risen, each cube in its own material (stone at
	 * the base, the surface material above, grass on top). Crumbling throws off loose pieces.
	 */
	private static void earthShape(EarthShapeEntity shape, float partial) {
		if (shape.isCrumbling() && !shape.sinksBack()) {
			if (shape.clientCrumbled) return;
			shape.clientCrumbled = true;
			for (EarthShapeEntity.Column c : shape.columns()) {
				for (int y = c.ground(); y <= c.top(); y += 2) {
					if (hash(c.x(), y, c.z(), 9) > 0.18) continue;
					double a = hash(c.x(), y, c.z(), 4) * Math.PI * 2;
					EarthEffects.piece(EarthBlocks.looks(shape.materialAt(c, y)), WaterVoxels.center(c.x()), WaterVoxels.center(y), WaterVoxels.center(c.z()),
							Math.cos(a) * 0.8, 0.5 + hash(c.x(), y, c.z(), 3), Math.sin(a) * 0.8, 0.6 + 0.5 * hash(c.x(), y, c.z(), 2));
				}
			}
			return;
		}
		double p = shape.progress(partial);
		if (p <= 0) return;
		for (EarthShapeEntity.Column c : shape.columns()) {
			int top = EarthShapeEntity.topAt(c, p);
			// The material moves up with the shape: a cube shows what it is at full height.
			int shift = c.top() - top;
			for (int y = EarthShapeEntity.bottom(c); y <= top; y++) {
				earth(shape.materialAt(c, Math.min(c.top(), y + shift))).addCell(c.x(), y, c.z());
			}
		}
	}
	/**
	 * Earth Armor: heavy rock plates on the wearer, 2 to 3 cubes thick: a chest and a back plate, shoulder pads,
	 * forearm guards and shin guards that swing with the arms and legs (like the vanilla player model). Mostly stone
	 * with the ground's surface material mixed in. At a high level 3 rocks circle the wearer at waist height. The
	 * plates aren't drawn for yourself in first person, where they would block your view.
	 */
	private static void earthArmor(EarthArmorEntity armor, ClientLevel level, float partial) {
		Entity owner = level.getEntity(armor.ownerId());
		if (!(owner instanceof LivingEntity wearer)) return;
		Minecraft mc = Minecraft.getInstance();
		Vec3 feet = owner.getPosition(partial);
		EarthMaterials m = armor.materials();
		if (armor.circlingRocks()) circlingRocks(armor, feet, m, partial);
		if (owner == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) return;

		double scale = owner.getBbHeight() / 1.8;
		double yaw = Math.toRadians(Mth.rotLerp(partial, wearer.yBodyRotO, wearer.yBodyRot));
		double fx = -Math.sin(yaw), fz = Math.cos(yaw), rx = -Math.cos(yaw), rz = -Math.sin(yaw);
		float pos = wearer.walkAnimation.position(partial), speed = Math.min(1, wearer.walkAnimation.speed(partial));
		double swing = Math.cos(pos * 0.6662);
		double[] arm = {-swing * speed, swing * speed}, leg = {swing * 1.4 * speed, -swing * 1.4 * speed};

		double reach = 0.75 * scale;
		int x0 = WaterVoxels.cell(feet.x - reach), x1 = WaterVoxels.cell(feet.x + reach);
		int z0 = WaterVoxels.cell(feet.z - reach), z1 = WaterVoxels.cell(feet.z + reach);
		int y0 = WaterVoxels.cell(feet.y), y1 = WaterVoxels.cell(feet.y + 1.6 * scale);
		for (int ix = x0; ix <= x1; ix++) {
			for (int iz = z0; iz <= z1; iz++) {
				double wx = WaterVoxels.center(ix) - feet.x, wz = WaterVoxels.center(iz) - feet.z;
				double lx = (wx * rx + wz * rz) / scale, lz = (wx * fx + wz * fz) / scale;
				for (int iy = y0; iy <= y1; iy++) {
					double ly = (WaterVoxels.center(iy) - feet.y) / scale;
					if (!onArmor(lx, ly, lz, arm, leg)) continue;
					// The pattern of materials sticks to the body (named by the place on it, in 2-cube patches).
					int px = (int) Math.floor(lx / S / 2), py = (int) Math.floor(ly / S / 2), pz = (int) Math.floor(lz / S / 2);
					double h = hash(px, py, pz, 31);
					BlockState state = h < 0.7 ? (hash(px, py, pz, 32) < 0.3 ? m.stone2() : m.stone()) : (h < 0.9 ? m.surface() : m.surface2());
					earth(EarthBlocks.looks(state)).addCell(ix, iy, iz);
				}
			}
		}
	}

	/** True if a spot in body coordinates (x right, y up from the feet, z forward; blocks) is on one of the plates. */
	private static boolean onArmor(double x, double y, double z, double[] arm, double[] leg) {
		// Chest and back plates.
		if (Math.abs(x) <= 0.3 && y >= 0.8 && y <= 1.42 && Math.abs(z) >= 0.12 && Math.abs(z) <= 0.27) return true;
		for (int s = 0; s < 2; s++) {
			double side = s == 0 ? 1 : -1;
			// Shoulder pads.
			if (x * side >= 0.2 && x * side <= 0.58 && y >= 1.36 && y <= 1.56 && Math.abs(z) <= 0.18) return true;
			// Forearm guards and shin guards: hollow shells around the lower arm and lower leg, swinging from the
			// shoulder and the hip.
			if (limbShell(x - side * 0.375, y - 1.375, z, arm[s], 0.38, 0.7, 0.27, 0.13)) return true;
			if (limbShell(x - side * 0.125, y - 0.75, z, leg[s], 0.3, 0.66, 0.26, 0.13)) return true;
		}
		return false;
	}

	/**
	 * A hollow box around part of a limb hanging from its pivot and swung forward by {@code angle} (as the vanilla
	 * model's xRot: negative is forward). {@code from}..{@code to} is how far down the limb it covers.
	 */
	private static boolean limbShell(double x, double y, double z, double angle, double from, double to, double outer, double inner) {
		double c = Math.cos(angle), s = Math.sin(angle);
		double down = -y * c - z * s, front = -y * s + z * c;
		if (down < from || down > to || Math.abs(x) > outer || Math.abs(front) > outer) return false;
		return Math.abs(x) > inner || Math.abs(front) > inner;
	}

	/** 3 rocks circling the wearer at waist height, 1.2 blocks out, once every 3 seconds. */
	private static void circlingRocks(EarthArmorEntity armor, Vec3 feet, EarthMaterials m, float partial) {
		double age = armor.tickCount + partial;
		for (int k = 0; k < 3; k++) {
			double a = age / 60 * Math.PI * 2 + k * Math.PI * 2 / 3;
			double cx = feet.x + Math.cos(a) * 1.2, cy = feet.y + 1.0 + 0.1 * Math.sin(age * 0.1 + k), cz = feet.z + Math.sin(a) * 1.2;
			double r = 0.16;
			WaterVoxels v = earth(k == 1 ? EarthBlocks.looks(m.surface()) : m.stone());
			for (int ix = WaterVoxels.cell(cx - r); ix <= WaterVoxels.cell(cx + r); ix++) {
				for (int iy = WaterVoxels.cell(cy - r); iy <= WaterVoxels.cell(cy + r); iy++) {
					for (int iz = WaterVoxels.cell(cz - r); iz <= WaterVoxels.cell(cz + r); iz++) {
						double dx = WaterVoxels.center(ix) - cx, dy = WaterVoxels.center(iy) - cy, dz = WaterVoxels.center(iz) - cz;
						if (dx * dx + dy * dy + dz * dz <= r * r * 1.1) v.addCell(ix, iy, iz);
					}
				}
			}
		}
	}

	/**
	 * A boulder: a rough ball of rock cubes made of the ground it came from: grass on top in grassy areas, the surface
	 * material, stone underneath. While it pops up out of the ground it follows the pop (worked out here too).
	 */
	private static void rock(RockEntity rock, float partial) {
		Vec3 p = rock.popping(partial) ? rock.popPosition(partial) : rock.getPosition(partial).add(0, rock.getBbHeight() / 2, 0);
		double r = rock.radius();
		EarthMaterials materials = rock.materials();
		int seed = rock.getId();
		int x0 = WaterVoxels.cell(p.x - r - S), x1 = WaterVoxels.cell(p.x + r + S);
		int y0 = WaterVoxels.cell(p.y - r - S), y1 = WaterVoxels.cell(p.y + r + S);
		int z0 = WaterVoxels.cell(p.z - r - S), z1 = WaterVoxels.cell(p.z + r + S);
		for (int ix = x0; ix <= x1; ix++) {
			for (int iz = z0; iz <= z1; iz++) {
				for (int iy = y1; iy >= y0; iy--) {
					double dx = WaterVoxels.center(ix) - p.x, dy = WaterVoxels.center(iy) - p.y, dz = WaterVoxels.center(iz) - p.z;
					if (!inRock(dx, dy, dz, r, seed)) continue;
					// Only the crown counts as the top (a bit of grass there in grassy areas).
					boolean top = dy > r * 0.55 && !inRock(dx, dy + S, dz, r, seed);
					// Cubes are named by their place in the rock, so the materials stay put while it flies.
					int lx = (int) Math.floor(dx / S), ly = (int) Math.floor(dy / S), lz = (int) Math.floor(dz / S);
					BlockState m = materials.pick(lx + seed, ly, lz, (dy + r) / (2 * r), top);
					earth(top ? m : EarthBlocks.looks(m)).addCell(ix, iy, iz);
				}
			}
		}
	}

	/** True if a spot (from the middle) is inside the boulder: round, flatter underneath, a bit uneven in wide patches. */
	private static boolean inRock(double dx, double dy, double dz, double r, int seed) {
		int lx = (int) Math.floor(dx / S * 0.33), ly = (int) Math.floor(dy / S * 0.33), lz = (int) Math.floor(dz / S * 0.33);
		double rr = r * (0.88 + 0.2 * hash(lx, ly, lz, seed));
		double y = dy < 0 ? dy * 1.15 : dy;
		return dx * dx + y * y + dz * dz <= rr * rr;
	}

	// ---- shapes of the water entities (same math as the look preview) ----

	private static void ball(WaterBallEntity ball, float partial, double now) {
		Vec3 p = ball.getPosition(partial).add(0, ball.getBbHeight() / 2, 0);
		double grow = ease((ball.tickCount + partial) / 2.0);
		VOXELS.sphere(p.x, p.y, p.z, WaterBallEntity.RADIUS * grow, W, now);
	}

	/** Works out wall shapes on the client thread (the server has its own). */
	private static final WallShape WALL_SHAPE = new WallShape();

	/**
	 * The wall, by state (see {@link WaterWallEntity.State}):
	 * <ul>
	 *     <li>held or flying back: a rippling water panel squished where it hits blocks (see {@link WallShape});</li>
	 *     <li>frozen: ice in exactly the shape the water had when it froze, spreading from the middle out as it
	 *     freezes, with chips knocked out where it was hit;</li>
	 *     <li>dropping (also melting ice): the water falls apart with its ripples frozen as they were;</li>
	 *     <li>shattering: the ice cubes fall and scatter.</li>
	 * </ul>
	 */
	private static void wall(WaterWallEntity wall, float partial, double now) {
		WaterWallEntity.Pose pose = wall.clientPose(partial);
		double halfHeight = wall.wallHeight() / 2.0;
		float age = wall.clientStateAge(partial);
		switch (wall.state()) {
			case HELD -> {
				double rise = ease((wall.tickCount + partial) / WaterWallEntity.RISE_TICKS);
				WALL_SHAPE.squished(pose, halfHeight, rise, now, W, VOXELS::solidCell, VOXELS::addCell);
			}
			case RETURNING -> returningWall(wall, halfHeight, age, partial, now);
			case FROZEN -> frozenWall(wall, pose, halfHeight, age);
			case MELTING -> meltingWall(wall, pose, halfHeight, age);
			case DROPPING -> {
				// While dropping, the ripples freeze as they were when the drop started.
				double dT = age / 20.0;
				double t = wall.clientStateBefore() == WaterWallEntity.State.HELD ? now - dT : wall.frozenTime();
				WallShape.panel(pose, halfHeight, 1, t, W, (ix, iy, iz, a, v, b) -> {
					double delay = 0.08 * hash((int) Math.floor(a * N), 0, 0, 1);
					double fall = 0.5 * 30 * Math.pow(Math.max(0, dT - delay), 2);
					VOXELS.addCell(ix, WaterVoxels.cell(WaterVoxels.center(iy) - fall), iz);
				});
			}
			case SHATTERING -> {
				double dT = age / 20.0, gone = age / WaterWallEntity.SHATTER_TICKS;
				Vec3 fw = pose.forward();
				WALL_SHAPE.squished(pose, halfHeight, 1, wall.frozenTime(), W, ICE::solidCell, (x, y, z) -> {
					// Chunks of a few cells break off together, each falling and sliding out a bit on its own.
					int cx = Math.floorDiv(x, 3), cy = Math.floorDiv(y, 3), cz = Math.floorDiv(z, 3);
					if (hash(cx, cy, cz, 7) < gone) return;
					double delay = 0.15 * hash(cx, cy, cz, 3);
					double t = Math.max(0, dT - delay);
					double out = (hash(cx, cy, cz, 5) - 0.5) * 3 * t;
					double fall = 0.5 * 30 * t * t;
					ICE.addAt(WaterVoxels.center(x) + fw.x * out, WaterVoxels.center(y) - fall, WaterVoxels.center(z) + fw.z * out);
				});
			}
		}
	}

	/**
	 * The ice melting away (suggested 2 seconds): from the top and the edges inwards. Each cube is ice until its turn,
	 * then water for a moment (dripping now and then), then gone.
	 */
	private static void meltingWall(WaterWallEntity wall, WaterWallEntity.Pose pose, double halfHeight, float age) {
		var hits = wall.hits();
		double k = age / WaterWallEntity.MELT_TICKS;
		Vec3 c = pose.center(), sd = pose.side(), up = pose.up(), fw = pose.forward();
		double hw = WaterWallEntity.HALF_WIDTH + WaterWallEntity.EDGE, hh = halfHeight + 0.3;
		WALL_SHAPE.squished(pose, halfHeight, 1, wall.frozenTime(), W, ICE::solidCell, (x, y, z) -> {
			double rx = WaterVoxels.center(x) - c.x, ry = WaterVoxels.center(y) - c.y, rz = WaterVoxels.center(z) - c.z;
			double a = rx * sd.x + ry * sd.y + rz * sd.z, v = rx * up.x + ry * up.y + rz * up.z, b = rx * fw.x + ry * fw.y + rz * fw.z;
			for (var h : hits) {
				if (b * Math.signum(h.z()) > -0.15 && Math.hypot(a - h.x(), v - h.y()) < Math.abs(h.z()) * (0.75 + 0.5 * hash(x, y, z, 11))) return;
			}
			// 1 at the top and the edges, 0 in the lower middle: the outside melts first.
			double outside = Math.max(WaterVoxels.clamp01((v + hh) / (2 * hh)), Math.abs(a) / hw);
			double turn = 0.05 + 0.7 * (1 - outside) + 0.2 * hash(x, y, z, 17);
			if (k < turn) {
				ICE.addCell(x, y, z);
			} else if (k < turn + 0.12) {
				VOXELS.addCell(x, y, z);
				if (Math.random() < 0.003) WaterEffects.dripAt(new Vec3(WaterVoxels.center(x), WaterVoxels.center(y), WaterVoxels.center(z)));
			}
		});
	}

	/**
	 * Called back: the ice melts like the timed melt but faster (top and edges first), and each melted cube flies on
	 * its own in a low arc to its place in the wall in front of the owner, so the wall builds up from the flying bits.
	 */
	private static void returningWall(WaterWallEntity wall, double halfHeight, float age, float partial, double now) {
		WaterWallEntity.Pose from = wall.frozenPose();
		Entity owner = wall.level().getEntity(wall.ownerId());
		WaterWallEntity.Pose to = owner != null ? WaterWallEntity.poseFor(owner, partial) : from;
		double melt = WaterWallEntity.RECALL_MELT_TICKS, flight = Math.max(1, wall.returnFlightTicks());
		Vec3 c = from.center(), sd = from.side(), up = from.up(), fw = from.forward();
		double hw = WaterWallEntity.HALF_WIDTH + WaterWallEntity.EDGE, hh = halfHeight + 0.3;
		double arc = Math.min(1.5, 0.25 * c.distanceTo(to.center()));
		WALL_SHAPE.squished(from, halfHeight, 1, wall.frozenTime(), W, ICE::solidCell, (x, y, z) -> {
			double rx = WaterVoxels.center(x) - c.x, ry = WaterVoxels.center(y) - c.y, rz = WaterVoxels.center(z) - c.z;
			double a = rx * sd.x + ry * sd.y + rz * sd.z, v = rx * up.x + ry * up.y + rz * up.z, b = rx * fw.x + ry * fw.y + rz * fw.z;
			double outside = Math.max(WaterVoxels.clamp01((v + hh) / (2 * hh)), Math.abs(a) / hw);
			double turn = (0.05 + 0.7 * (1 - outside) + 0.2 * hash(x, y, z, 17)) * melt;
			if (age < turn) {
				ICE.addCell(x, y, z);
				return;
			}
			// Its place in the new wall: the same spot relative to the wall.
			Vec3 dest = to.center().add(to.side().scale(a)).add(to.up().scale(v)).add(to.forward().scale(b));
			double k = (age - turn) / flight;
			// Landed: from here on it is part of the held wall below.
			if (k >= 1) return;
			double e = ease(k);
			Vec3 start = new Vec3(WaterVoxels.center(x), WaterVoxels.center(y), WaterVoxels.center(z));
			Vec3 p = start.lerp(dest, e);
			VOXELS.addAt(p.x, p.y + Math.sin(Math.PI * k) * arc * (0.7 + 0.6 * hash(x, y, z, 23)), p.z);
		});
		// The wall being built up in front of you: the real held-wall shape (live ripples, squished against blocks), each cube
		// showing once its share of the bits has landed, in the same order (top and edges first). When the last bits land
		// it is exactly the held wall, so it blends into place instead of snapping.
		Vec3 tc = to.center(), tsd = to.side(), tup = to.up();
		WALL_SHAPE.squished(to, halfHeight, 1, now, W, VOXELS::solidCell, (x, y, z) -> {
			double rx = WaterVoxels.center(x) - tc.x, ry = WaterVoxels.center(y) - tc.y, rz = WaterVoxels.center(z) - tc.z;
			double a = rx * tsd.x + ry * tsd.y + rz * tsd.z, v = rx * tup.x + ry * tup.y + rz * tup.z;
			double outside = Math.max(WaterVoxels.clamp01((v + hh) / (2 * hh)), Math.abs(a) / hw);
			double landed = (0.05 + 0.7 * (1 - outside) + 0.2 * hash(x, y, z, 17)) * melt + flight;
			// A little early, so nothing pops in when the held state arrives from the server a tick or two later.
			if (age + 2 >= landed) VOXELS.addCell(x, y, z);
		});
	}

	/** The frozen wall: ice in the shape the water had, cracked where it was hit. */
	private static void frozenWall(WaterWallEntity wall, WaterWallEntity.Pose pose, double halfHeight, float age) {
		var hits = wall.hits();
		Vec3 c = pose.center(), sd = pose.side(), up = pose.up(), fw = pose.forward();
		// Freezing spreads from the middle out over a few ticks; the rest is still water until it gets there.
		double reach = age / WaterLook.ICE_FREEZE_TICKS * 2.4;
		WALL_SHAPE.squished(pose, halfHeight, 1, wall.frozenTime(), W, ICE::solidCell, (x, y, z) -> {
			double rx = WaterVoxels.center(x) - c.x, ry = WaterVoxels.center(y) - c.y, rz = WaterVoxels.center(z) - c.z;
			double a = rx * sd.x + ry * sd.y + rz * sd.z, v = rx * up.x + ry * up.y + rz * up.z, b = rx * fw.x + ry * fw.y + rz * fw.z;
			for (var h : hits) {
				double r = Math.abs(h.z());
				// Chipped out on the side that was hit, a little ragged.
				if (b * Math.signum(h.z()) > -0.15 && Math.hypot(a - h.x(), v - h.y()) < r * (0.75 + 0.5 * hash(x, y, z, 11))) return;
			}
			if (Math.hypot(a, v) > reach) VOXELS.addCell(x, y, z);
			else ICE.addCell(x, y, z);
		});
	}

	/**
	 * The spill wave: a ring whose front moves along each ray of its SpillFlow (faster downhill), getting thinner
	 * as it spreads; curtains where it pours over an edge, and splashes where it lands or hits a block.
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
	}

	private static final double[] FRONT = new double[SpillFlow.RAYS];
	private static final double[] FADE = new double[SpillFlow.RAYS];

	// ---- meshing ----

	/** The faces to draw this frame, kept as plain arrays until the geometry is drawn. */
	private static final class Mesh {
		static final int TINT_NONE = 0, TINT_WATER = 1, TINT_GRASS = 2;
		/** Per quad: 4 corners x (x, y, z, u, v) relative to the camera, plus face index, color and light. */
		final float[] verts;
		final int[] faceColorLight;
		int quads;

		private Mesh(int maxQuads) {
			verts = new float[maxQuads * 20];
			faceColorLight = new int[maxQuads * 3];
		}

		/** The outside faces of {@code v}, textured with {@code sprite}; tinted with the biome water colour or plain white. */
		static Mesh build(ClientLevel level, Vec3 cam, WaterVoxels v, TextureAtlasSprite sprite, int alpha, boolean biomeTint) {
			return build(level, cam, v, sprite, alpha, biomeTint ? TINT_WATER : TINT_NONE);
		}

		/** {@code tintMode}: {@link #TINT_NONE}, {@link #TINT_WATER} (the biome's water colour) or {@link #TINT_GRASS}. */
		static Mesh build(ClientLevel level, Vec3 cam, WaterVoxels v, TextureAtlasSprite sprite, int alpha, int tintMode) {
			LIGHT.clear();
			TINT.clear();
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
				int color = (alpha << 24) | ((tintMode == TINT_NONE ? 0xFFFFFF : tint(level, pos, tintMode)) & 0xFFFFFF);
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

		private static int tint(ClientLevel level, BlockPos pos, int tintMode) {
			long key = pos.asLong();
			if (TINT.containsKey(key)) return TINT.get(key);
			int tint = tintMode == TINT_GRASS ? BiomeColors.getAverageGrassColor(level, pos) : BiomeColors.getAverageWaterColor(level, pos);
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
