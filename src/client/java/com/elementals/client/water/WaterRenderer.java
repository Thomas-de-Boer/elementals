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
	/** Earth is solid: drawn without the see-through sorting (the game would sort every face by distance every frame). */
	private static RenderType solidType;

	private static final WaterVoxels VOXELS = new WaterVoxels();
	/** Ice cubes (the Ice Wall, ice chips), drawn the same way with the ice texture. */
	private static final WaterVoxels ICE = new WaterVoxels();
	/**
	 * Air wisps: all fade steps in one cube set, each cube tagged with its step (its alpha), so the faces between wisps
	 * of different steps are left out. {@link #AIR} are views per step for AirEffects.
	 */
	private static final WaterVoxels AIR_ALL = new WaterVoxels();
	private static final WaterVoxels[] AIR = new WaterVoxels[AirEffects.LAYERS];
	private static final int[] AIR_PALETTE = new int[AirEffects.LAYERS];
	/**
	 * Fire: one cube set for the glowing flame colours, one for smoke and steam (not glowing), one for the faint heat
	 * shimmer; each cube tagged with its colour, so the faces between flame cubes of different colours are left out.
	 * {@link #FIRE} are views per colour for FireEffects.
	 */
	private static final WaterVoxels FIRE_FLAME = new WaterVoxels(), FIRE_SMOKE = new WaterVoxels(), FIRE_HEAT = new WaterVoxels();
	private static final WaterVoxels[] FIRE_SETS = {FIRE_FLAME, FIRE_SMOKE, FIRE_HEAT};
	private static final boolean[] FIRE_SET_GLOWS = {true, false, true};
	private static final WaterVoxels[] FIRE = new WaterVoxels[FireEffects.COLORS.length];
	private static final int[] FIRE_PALETTE = new int[FireEffects.COLORS.length];

	static {
		for (int i = 0; i < AIR.length; i++) {
			AIR[i] = WaterVoxels.view(AIR_ALL, i);
			AIR_PALETTE[i] = AirEffects.ALPHA[i] << 24 | Mesh.AIR_COLOR;
		}
		for (int i = 0; i < FIRE.length; i++) {
			WaterVoxels set = i == FireEffects.HEAT ? FIRE_HEAT : FireEffects.GLOWS[i] ? FIRE_FLAME : FIRE_SMOKE;
			FIRE[i] = WaterVoxels.view(set, i);
			FIRE_PALETTE[i] = FireEffects.ALPHA[i] << 24 | FireEffects.COLORS[i] & 0xFFFFFF;
		}
	}
	/** Light and tints per block, looked up once per frame for all meshes. */
	private static final Long2IntOpenHashMap LIGHT = new Long2IntOpenHashMap();
	private static final Long2IntOpenHashMap WATER_TINT = new Long2IntOpenHashMap();
	private static final Long2IntOpenHashMap GRASS_TINT = new Long2IntOpenHashMap();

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
		AirEffects.init();
		FireEffects.init();
		VoxelStats.init();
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
		long started = System.nanoTime();
		BlockPos origin = BlockPos.containing(cam);

		WaterVoxels.frame(level);
		VoxelLod.frame(cam);
		LIGHT.clear();
		WATER_TINT.clear();
		GRASS_TINT.clear();
		Mesh.resetPool();
		VOXELS.begin(level, origin);
		ICE.begin(level, origin);
		earthFrame(level, origin);
		AIR_ALL.begin(level, origin);
		for (WaterVoxels f : FIRE_SETS) f.begin(level, origin);
		SHAPES_SEEN.clear();
		SHAPES_DRAWN.clear();
		GpuShapes.begin(solidType);
		shapeRefreshes = 0;
		RISING_DRAWN.clear();
		risingCells = 0;
		cameraPos = cam;
		cameraCell = origin;
		frustum = context.levelState().cameraRenderState.cullFrustum;
		// The entity shapes first, so the loose bits (flames, wisps) are the ones left out if the frame gets too full.
		for (Entity e : level.entitiesForRendering()) {
			if (e.position().distanceToSqr(cam) > ENTITY_RANGE * ENTITY_RANGE) continue;
			if (e instanceof WaterBallEntity ball) ball(ball, partial, now);
			else if (e instanceof WaterWallEntity wall) wall(wall, partial, now);
			else if (e instanceof SpillWaveEntity wave) wave(wave, partial);
			else if (e instanceof RockEntity rock) rock(rock, partial);
			else if (e instanceof WaterPuddleEntity puddle) puddle(puddle, partial, now);
			else if (e instanceof HeldWaterEntity held) held(held, level, partial, now);
			else if (e instanceof EarthShapeEntity shape) earthShape(shape, level, partial);
			else if (e instanceof EarthArmorEntity armor) earthArmor(armor, level, partial);
		}
		WaterEffects.collect(VOXELS, ICE, level, now, partial);
		EarthEffects.collect(WaterRenderer::earth, level, now);
		AirEffects.collect(AIR, WaterRenderer::earth, level, now, partial, level.entitiesForRendering(), cam, ENTITY_RANGE);
		FireEffects.collect(FIRE, level, now, partial, level.entitiesForRendering(), cam, ENTITY_RANGE);
		for (var it = SHAPES.entrySet().iterator(); it.hasNext(); ) {
			var e = it.next();
			if (SHAPES_SEEN.contains(e.getKey())) continue;
			GpuShapes.free(e.getValue().gpu);
			it.remove();
		}
		FROZEN.keySet().retainAll(SHAPES_SEEN);
		VoxelStats.cells(VOXELS.size() + ICE.size(), earthCells(), AIR_ALL.size(), FIRE_FLAME.size() + FIRE_SMOKE.size() + FIRE_HEAT.size());

		if (VOXELS.size() == 0 && ICE.size() == 0 && EARTH_ALL.size() == 0 && EARTH_USED.isEmpty() && SHAPES_DRAWN.isEmpty() && RISING_DRAWN.isEmpty() && AIR_ALL.size() == 0
				&& FIRE_FLAME.size() == 0 && FIRE_SMOKE.size() == 0 && FIRE_HEAT.size() == 0) {
			VoxelStats.frame(0, System.nanoTime() - started);
			return;
		}
		if (renderType == null) {
			renderType = RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);
			solidType = RenderTypes.entitySolid(TextureAtlas.LOCATION_BLOCKS);
		}
		int quads = 0;

		if (VOXELS.size() > 0) {
			TextureAtlasSprite water = mc.getModelManager().getFluidStateModelSet().get(Fluids.WATER.defaultFluidState()).stillMaterial().sprite();
			quads += submit(context, Mesh.build(level, cam, VOXELS, water, WaterLook.ALPHA, true));
		}
		if (ICE.size() > 0) {
			TextureAtlasSprite ice = mc.getModelManager().getBlockStateModelSet().getParticleMaterial(Blocks.ICE.defaultBlockState()).sprite();
			quads += submit(context, Mesh.build(level, cam, ICE, ice, WaterLook.ICE_ALPHA, false));
		}
		// Air: faint pale wisps, one mesh, each cube with the alpha of its fade step.
		if (AIR_ALL.size() > 0) {
			TextureAtlasSprite white = mc.getModelManager().getBlockStateModelSet().getParticleMaterial(Blocks.SNOW_BLOCK.defaultBlockState()).sprite();
			quads += submit(context, Mesh.build(level, cam, AIR_ALL, white, AIR_PALETTE, false));
		}
		// Fire: flames glowing (full brightness), smoke and steam lit by the world, the heat shimmer on its own.
		for (int s = 0; s < FIRE_SETS.length; s++) {
			if (FIRE_SETS[s].size() == 0) continue;
			TextureAtlasSprite white = mc.getModelManager().getBlockStateModelSet().getParticleMaterial(Blocks.SNOW_BLOCK.defaultBlockState()).sprite();
			quads += submit(context, Mesh.build(level, cam, FIRE_SETS[s], white, FIRE_PALETTE, FIRE_SET_GLOWS[s]));
		}
		// Earth: one mesh, each cube with its block's texture, solid.
		if (EARTH_ALL.size() > 0) {
			int n = EARTH_STATES.size();
			TextureAtlasSprite[] sprites = new TextureAtlasSprite[n];
			int[] tints = new int[n];
			for (int i = 0; i < n; i++) {
				sprites[i] = earthSprite(EARTH_STATES.get(i));
				tints[i] = earthTint(EARTH_STATES.get(i));
			}
			Mesh mesh = Mesh.obtain();
			mesh.fill(level, cam, EARTH_ALL, sprites, tints);
			quads += submit(context, mesh, solidType);
		}
		// More kinds of earth than tags: one mesh per block.
		for (BlockState state : EARTH_USED) {
			WaterVoxels v = EARTH.get(state);
			if (v.size() == 0) continue;
			quads += submit(context, Mesh.build(level, cam, v, earthSprite(state), 255, earthTint(state)), solidType);
		}
		for (Mesh mesh : RISING_DRAWN) quads += submit(context, mesh, solidType);
		// Risen earth shapes: their stored faces, moved to where the camera is now (kept on the graphics card).
		for (ShapeMesh shape : SHAPES_DRAWN) {
			if (shape.mesh.quads == 0) continue;
			float dx = (float) (shape.origin.x - cam.x), dy = (float) (shape.origin.y - cam.y), dz = (float) (shape.origin.z - cam.z);
			quads += shape.mesh.quads;
			if (GpuShapes.ENABLED) {
				if (!shape.uploaded) {
					GpuShapes.upload(shape.gpu, shape.mesh.quads, shape.mesh::emit, solidType);
					shape.uploaded = true;
				}
				GpuShapes.draw(shape.gpu, dx, dy, dz);
				continue;
			}
			context.submitNodeCollector().submitCustomGeometry(context.poseStack(), solidType, (pose, buffer) -> shape.mesh.emit(pose, buffer, dx, dy, dz));
		}
		VoxelStats.frame(quads, System.nanoTime() - started);
	}

	/** The texture of an earth cube: grass on top of a shape shows the grass top. */
	private static TextureAtlasSprite earthSprite(BlockState state) {
		Minecraft mc = Minecraft.getInstance();
		return state.is(Blocks.GRASS_BLOCK)
				? mc.getAtlasManager().getAtlasOrThrow(net.minecraft.data.AtlasIds.BLOCKS).getSprite(GRASS_TOP)
				: mc.getModelManager().getBlockStateModelSet().getParticleMaterial(state).sprite();
	}

	/** Grass in the biome's grass colour; other earth as it is. */
	private static int earthTint(BlockState state) {
		return state.is(Blocks.GRASS_BLOCK) ? Mesh.TINT_GRASS : Mesh.TINT_NONE;
	}

	/** Hands a see-through mesh to the game to draw; returns its number of faces. */
	private static int submit(LevelRenderContext context, Mesh mesh) {
		return submit(context, mesh, renderType);
	}

	private static int submit(LevelRenderContext context, Mesh mesh, RenderType type) {
		if (mesh.quads > 0) context.submitNodeCollector().submitCustomGeometry(context.poseStack(), type, mesh::emit);
		return mesh.quads;
	}

	private static int earthCells() {
		int n = 0;
		n += EARTH_ALL.size() + risingCells;
		for (BlockState state : EARTH_USED) n += EARTH.get(state).size();
		for (ShapeMesh shape : SHAPES_DRAWN) n += shape.cells;
		return n;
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

	/**
	 * Earth cubes: one set, each cube tagged with its block (drawn with that block's texture), so the faces between
	 * cubes of different blocks are left out. {@link #EARTH_STATES} are this frame's blocks, by tag.
	 */
	private static final WaterVoxels EARTH_ALL = new WaterVoxels();
	private static final java.util.List<BlockState> EARTH_STATES = new java.util.ArrayList<>();
	private static final Map<BlockState, WaterVoxels> EARTH_VIEWS = new HashMap<>();
	/** Views by tag, reused between frames. */
	private static final java.util.List<WaterVoxels> EARTH_TAG_VIEWS = new java.util.ArrayList<>();
	/** Past {@link Mesh#MAX_TAGS} blocks in a frame: a set per block. Reused between frames. */
	private static final Map<BlockState, WaterVoxels> EARTH = new HashMap<>();
	private static final Set<BlockState> EARTH_USED = new LinkedHashSet<>();
	private static ClientLevel frameLevel;
	private static BlockPos frameOrigin;

	private static void earthFrame(ClientLevel level, BlockPos origin) {
		frameLevel = level;
		frameOrigin = origin;
		EARTH_USED.clear();
		EARTH_STATES.clear();
		EARTH_VIEWS.clear();
		EARTH_ALL.begin(level, origin);
	}

	/** The earth cubes of this block for this frame. */
	static WaterVoxels earth(BlockState state) {
		WaterVoxels view = EARTH_VIEWS.get(state);
		if (view != null) return view;
		int tag = EARTH_STATES.size();
		if (tag < Mesh.MAX_TAGS) {
			while (EARTH_TAG_VIEWS.size() <= tag) EARTH_TAG_VIEWS.add(WaterVoxels.view(EARTH_ALL, EARTH_TAG_VIEWS.size()));
			EARTH_STATES.add(state);
			view = EARTH_TAG_VIEWS.get(tag);
		} else {
			view = EARTH.computeIfAbsent(state, s -> new WaterVoxels());
			if (EARTH_USED.add(state)) view.begin(frameLevel, frameOrigin);
		}
		EARTH_VIEWS.put(state, view);
		return view;
	}

	/**
	 * A wall, pillar or trap of rock: its columns cut to how far it has risen, each cube in its own material (stone at
	 * the base, the surface material above, grass on top). Crumbling throws off loose pieces.
	 */
	private static void earthShape(EarthShapeEntity shape, ClientLevel level, float partial) {
		// Risen and standing still: drawn from its stored faces, if it is in view.
		if (!shape.isCrumbling() && shape.tickCount >= EarthShapeEntity.RISE_TICKS + EarthShapeEntity.SETTLE_TICKS) {
			SHAPES_SEEN.add(shape.getId());
			ShapeMesh stored = storedShape(shape, level);
			if (frustum == null || stored.bounds == null || frustum.isVisible(stored.bounds)) SHAPES_DRAWN.add(stored);
			return;
		}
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
		// Rising or sinking: its faces worked out from the column heights this frame.
		SHAPES_SEEN.add(shape.getId());
		ShapeMesh data = shapeData(shape);
		if (frustum != null && data.bounds != null && !frustum.isVisible(data.bounds)) return;
		Mesh mesh = Mesh.obtain();
		risingCells += meshColumns(data, p, level, mesh, cameraPos, cameraCell);
		RISING_DRAWN.add(mesh);
	}

	/**
	 * The faces of a shape's columns cut to progress {@code p} (see {@link EarthShapeEntity#topAt}), added to {@code mesh}
	 * with positions relative to {@code origin}; {@code originCell} is a block corner, in cubes. Works on the column heights
	 * instead of on each cube: a cube's side shows where the next column is lower (or missing), its top and bottom only at
	 * the ends of its column. Each cube shows the material it has at full height (the material moves up with the shape).
	 * Cubes inside solid blocks are left out, and so are faces against them. Returns the number of cubes.
	 */
	private static int meshColumns(ShapeMesh d, double p, ClientLevel level, Mesh mesh, Vec3 origin, BlockPos originCell) {
		int n = d.columns.size();
		if (TOPS.length < n) {
			TOPS = new int[n * 2];
			BOTS = new int[n * 2];
		}
		for (int i = 0; i < n; i++) {
			EarthShapeEntity.Column c = d.columns.get(i);
			BOTS[i] = EarthShapeEntity.bottom(c);
			TOPS[i] = EarthShapeEntity.topAt(c, p);
		}
		int ox = originCell.getX() * N, oy = originCell.getY() * N, oz = originCell.getZ() * N;
		int cells = 0;
		Mesh.beginFaces();
		for (int i = 0; i < n; i++) {
			EarthShapeEntity.Column c = d.columns.get(i);
			int x = c.x(), z = c.z(), bot = BOTS[i], top = TOPS[i];
			if (top < bot) continue;
			int shift = c.top() - top;
			byte[] tags = d.tags[i];
			int[] nb = d.neighbours[i];
			for (int y = bot; y <= top; y++) {
				if (WaterVoxels.solidAt(x, y, z)) {
					// The rest of this block is solid too.
					y = Math.floorDiv(y, N) * N + N - 1;
					continue;
				}
				cells++;
				int tag = tags[Mth.clamp(Math.min(c.top(), y + shift) - bot, 0, tags.length - 1)];
				int rx = x - ox, ry = y - oy, rz = z - oz;
				if (y == top && !WaterVoxels.solidAt(x, y + 1, z)) Mesh.addFace(2, rx, ry, rz, tag);
				if (y == bot && !WaterVoxels.solidAt(x, y - 1, z)) Mesh.addFace(3, rx, ry, rz, tag);
				for (int s = 0; s < 4; s++) {
					int f = SIDE_FACES[s], j = nb[s];
					if (j >= 0 && BOTS[j] <= y && y <= TOPS[j]) continue;
					int[] o = NORMAL[f];
					if (WaterVoxels.solidAt(x + o[0], y, z + o[2])) continue;
					Mesh.addFace(f, rx, ry, rz, tag);
				}
			}
		}
		mesh.endFaces(level, origin, ox, oy, oz, null, d.sprites, 255, Mesh.TINT_NONE, d.tints, null, false);
		return cells;
	}

	/** The side faces (x+, x-, z+, z-), in the order of {@link ShapeMesh#neighbours}. */
	private static final int[] SIDE_FACES = {0, 1, 4, 5};
	private static int[] TOPS = new int[256], BOTS = new int[256];
	/** Rising and sinking shapes this frame, drawn solid; and their cubes (for the numbers). */
	private static final java.util.List<Mesh> RISING_DRAWN = new java.util.ArrayList<>();
	private static int risingCells;
	private static Vec3 cameraPos;
	private static BlockPos cameraCell;
	/**
	 * A risen earth shape doesn't change, so its faces are worked out once and drawn again every frame. They are worked
	 * out again when its shape or materials change, and every 2 seconds or so (for light and blocks around it changing).
	 */
	private static final class ShapeMesh {
		final Mesh mesh = new Mesh();
		/** The mesh on the graphics card, and whether it is the current one. */
		final GpuShapes.Buffer gpu = new GpuShapes.Buffer();
		boolean uploaded;
		java.util.List<EarthShapeEntity.Column> columns;
		EarthMaterials materials;
		/** Per column: the tag of each cube at full height, from its bottom up; and the next columns (see SIDE_FACES), or -1. */
		byte[][] tags;
		int[][] neighbours;
		TextureAtlasSprite[] sprites;
		int[] tints;
		boolean stored;
		long built;
		int cells;
		Vec3 origin;
		/** Where its cubes are, for leaving it out when it is out of view. */
		net.minecraft.world.phys.AABB bounds;
	}

	/** At most this many stored shapes are worked out again per frame just to stay fresh (changed ones always are). */
	private static final int SHAPE_REFRESHES_PER_FRAME = 2;
	private static int shapeRefreshes;
	private static net.minecraft.client.renderer.culling.Frustum frustum;

	private static final Map<Integer, ShapeMesh> SHAPES = new HashMap<>();
	private static final Set<Integer> SHAPES_SEEN = new java.util.HashSet<>();
	private static final java.util.List<ShapeMesh> SHAPES_DRAWN = new java.util.ArrayList<>();
	private static final int SHAPE_REFRESH_TICKS = 40;

	/**
	 * A shape's columns ready for {@link #meshColumns}: each cube's material picked once (as tags, with the textures
	 * per tag), and each column's neighbours. Worked out again when the shape or its materials change.
	 */
	private static ShapeMesh shapeData(EarthShapeEntity shape) {
		ShapeMesh d = SHAPES.computeIfAbsent(shape.getId(), id -> new ShapeMesh());
		if (d.columns == shape.columns() && d.materials == shape.materials()) return d;
		java.util.List<EarthShapeEntity.Column> columns = shape.columns();
		java.util.List<BlockState> states = new java.util.ArrayList<>();
		it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap index = new it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap();
		index.defaultReturnValue(-1);
		d.tags = new byte[columns.size()][];
		int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
		for (int i = 0; i < columns.size(); i++) {
			EarthShapeEntity.Column c = columns.get(i);
			index.put(BlockPos.asLong(c.x(), 0, c.z()), i);
			int bot = EarthShapeEntity.bottom(c);
			byte[] tags = new byte[Math.max(1, c.top() - bot + 1)];
			for (int y = bot; y <= c.top(); y++) {
				BlockState m = shape.materialAt(c, y);
				int tag = states.indexOf(m);
				if (tag < 0) {
					tag = states.size() < Mesh.MAX_TAGS ? states.size() : 0;
					if (tag == states.size()) states.add(m);
				}
				tags[y - bot] = (byte) tag;
			}
			d.tags[i] = tags;
			minX = Math.min(minX, c.x());
			maxX = Math.max(maxX, c.x());
			minZ = Math.min(minZ, c.z());
			maxZ = Math.max(maxZ, c.z());
			minY = Math.min(minY, bot);
			maxY = Math.max(maxY, c.top());
		}
		d.neighbours = new int[columns.size()][4];
		for (int i = 0; i < columns.size(); i++) {
			EarthShapeEntity.Column c = columns.get(i);
			d.neighbours[i][0] = index.get(BlockPos.asLong(c.x() + 1, 0, c.z()));
			d.neighbours[i][1] = index.get(BlockPos.asLong(c.x() - 1, 0, c.z()));
			d.neighbours[i][2] = index.get(BlockPos.asLong(c.x(), 0, c.z() + 1));
			d.neighbours[i][3] = index.get(BlockPos.asLong(c.x(), 0, c.z() - 1));
		}
		d.sprites = new TextureAtlasSprite[states.size()];
		d.tints = new int[states.size()];
		for (int i = 0; i < states.size(); i++) {
			d.sprites[i] = earthSprite(states.get(i));
			d.tints[i] = earthTint(states.get(i));
		}
		d.bounds = minX > maxX ? null : new net.minecraft.world.phys.AABB(minX * S, minY * S, minZ * S, (maxX + 1) * S, (maxY + 1) * S, (maxZ + 1) * S);
		d.columns = columns;
		d.materials = shape.materials();
		d.stored = false;
		return d;
	}

	private static ShapeMesh storedShape(EarthShapeEntity shape, ClientLevel level) {
		ShapeMesh stored = shapeData(shape);
		long tick = level.getGameTime();
		// Spread over the ticks, so many shapes don't all work theirs out in one frame.
		boolean stale = tick - stored.built >= SHAPE_REFRESH_TICKS + (shape.getId() & 15) || tick < stored.built;
		if (stored.stored && (!stale || shapeRefreshes >= SHAPE_REFRESHES_PER_FRAME)) return stored;
		if (stored.stored) shapeRefreshes++;
		BlockPos origin = shape.blockPosition();
		stored.built = tick;
		stored.stored = true;
		stored.origin = new Vec3(origin.getX(), origin.getY(), origin.getZ());
		stored.mesh.quads = 0;
		stored.cells = meshColumns(stored, 1, level, stored.mesh, stored.origin, origin);
		stored.uploaded = false;
		return stored;
	}

	/**
	 * Earth Armor: the plates are a model on the player (see {@code client/earth/EarthArmorLayer}); here only the 3 rocks
	 * that circle the wearer at a high level in the ability.
	 */
	private static void earthArmor(EarthArmorEntity armor, ClientLevel level, float partial) {
		Entity owner = level.getEntity(armor.ownerId());
		if (owner == null || !armor.circlingRocks()) return;
		circlingRocks(armor, owner.getPosition(partial), armor.materials(), partial);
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
		// Ability level 40+: it turns to ice right before it hits (docs: Water Ball).
		if (ball.isIcy() && aboutToHit(ball)) ICE.sphere(p.x, p.y, p.z, WaterBallEntity.RADIUS * grow, 0, now);
		else VOXELS.sphere(p.x, p.y, p.z, WaterBallEntity.RADIUS * grow, W, now);
	}

	/** True if the ball will hit a block or a mob within the next few ticks of flight. */
	private static boolean aboutToHit(WaterBallEntity ball) {
		Vec3 motion = ball.getDeltaMovement().scale(5);
		Vec3 from = ball.position().add(0, ball.getBbHeight() / 2, 0);
		var hit = ball.level().clip(new net.minecraft.world.level.ClipContext(from, from.add(motion),
				net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, ball));
		if (hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS) return true;
		return !ball.level().getEntities(ball, ball.getBoundingBox().expandTowards(motion).inflate(0.3),
				e -> e instanceof net.minecraft.world.entity.LivingEntity && e != ball.getOwner()).isEmpty();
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
			case FROZEN -> frozenWall(wall, pose, halfHeight, age, partial);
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

	/**
	 * Frozen walls whose ice has finished spreading: their ice cubes, worked out once (the shape takes a flood fill
	 * against the blocks around, which is costly) and added again every frame. Worked out again when the wall is hit.
	 */
	private static final class FrozenIce {
		java.util.List<org.joml.Vector3fc> hits;
		double frozenTime;
		Vec3 center;
		final it.unimi.dsi.fastutil.ints.IntArrayList cells = new it.unimi.dsi.fastutil.ints.IntArrayList();
	}

	private static final Map<Integer, FrozenIce> FROZEN = new HashMap<>();

	/** The frozen wall: ice in the shape the water had, cracked where it was hit. */
	private static void frozenWall(WaterWallEntity wall, WaterWallEntity.Pose pose, double halfHeight, float age, float partial) {
		var hits = wall.hits();
		SHAPES_SEEN.add(wall.getId());
		// All ice (the freezing has spread past its corners): the stored cubes, if it hasn't been hit since.
		double reach = age / WaterLook.ICE_FREEZE_TICKS * 2.4;
		if (reach > Math.hypot(WaterWallEntity.HALF_WIDTH + WaterWallEntity.EDGE + 1, halfHeight + 1)) {
			FrozenIce stored = FROZEN.get(wall.getId());
			if (stored == null || !stored.hits.equals(hits) || stored.frozenTime != wall.frozenTime() || !stored.center.equals(pose.center())) {
				stored = new FrozenIce();
				stored.hits = hits;
				stored.frozenTime = wall.frozenTime();
				stored.center = pose.center();
				FROZEN.put(wall.getId(), stored);
				FrozenIce into = stored;
				Vec3 c = pose.center(), sd = pose.side(), up = pose.up(), fw = pose.forward();
				WALL_SHAPE.squished(pose, halfHeight, 1, wall.frozenTime(), W, ICE::solidCell, (x, y, z) -> {
					if (chipped(x, y, z, c, sd, up, fw, hits)) return;
					into.cells.add(x);
					into.cells.add(y);
					into.cells.add(z);
				});
			}
			for (int i = 0; i < stored.cells.size(); i += 3) ICE.addCell(stored.cells.getInt(i), stored.cells.getInt(i + 1), stored.cells.getInt(i + 2));
			return;
		}
		frozenWallSpreading(wall, pose, halfHeight, age, hits);
	}

	/** True if a cube of a frozen wall was knocked out by one of its hits. */
	private static boolean chipped(int x, int y, int z, Vec3 c, Vec3 sd, Vec3 up, Vec3 fw, java.util.List<org.joml.Vector3fc> hits) {
		double rx = WaterVoxels.center(x) - c.x, ry = WaterVoxels.center(y) - c.y, rz = WaterVoxels.center(z) - c.z;
		double a = rx * sd.x + ry * sd.y + rz * sd.z, v = rx * up.x + ry * up.y + rz * up.z, b = rx * fw.x + ry * fw.y + rz * fw.z;
		for (var h : hits) {
			double r = Math.abs(h.z());
			// Chipped out on the side that was hit, a little ragged.
			if (b * Math.signum(h.z()) > -0.15 && Math.hypot(a - h.x(), v - h.y()) < r * (0.75 + 0.5 * hash(x, y, z, 11))) return true;
		}
		return false;
	}

	/** The wall while the freezing spreads from the middle out (the rest still water). */
	private static void frozenWallSpreading(WaterWallEntity wall, WaterWallEntity.Pose pose, double halfHeight, float age, java.util.List<org.joml.Vector3fc> hits) {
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

	/**
	 * The faces to draw this frame, kept as plain arrays until the geometry is drawn. Meshes come from a pool that is
	 * reused every frame (the game draws them later in the frame, so each needs its own arrays until the next one); the
	 * stored meshes of risen earth shapes are kept apart ({@link ShapeMesh}).
	 * <p>
	 * Faces are merged: the visible faces of cubes that lie in one block's side, look the same way and have the same tag
	 * are drawn as a few bigger quads (each block side is an 8 by 8 grid, kept as the bits of a long, and cut into
	 * rectangles). The texture runs across the block either way, and light and tint are per block, so it looks the same.
	 */
	private static final class Mesh {
		static final int TINT_NONE = 0, TINT_WATER = 1, TINT_GRASS = 2;
		/** Tags fit in 6 bits (see {@link #fill}). */
		static final int MAX_TAGS = 64;
		static final int FULL_BRIGHT = LightCoordsUtil.pack(15, 15);
		/** Air wisps: a pale, slightly blue white. */
		static final int AIR_COLOR = 0xE4F0FF;
		private static final java.util.List<Mesh> POOL = new java.util.ArrayList<>();
		private static int used;
		/** Per face direction: block side (with the tag in the low bits) -> which of its 8 by 8 cube faces show. */
		private static final it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap[] SIDES = new it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap[6];

		static {
			for (int f = 0; f < 6; f++) SIDES[f] = new it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap();
		}

		/** Per quad: 4 corners x (x, y, z, u, v) relative to the camera, plus face index, color and light. */
		float[] verts = new float[256 * 20];
		int[] faceColorLight = new int[256 * 3];
		int quads;

		static void resetPool() {
			used = 0;
		}

		static Mesh obtain() {
			if (used == POOL.size()) POOL.add(new Mesh());
			Mesh mesh = POOL.get(used++);
			mesh.quads = 0;
			return mesh;
		}

		/** Room for one more quad. */
		private void grow() {
			if ((quads + 1) * 20 <= verts.length) return;
			int cap = Math.max(quads + 1, verts.length / 20 * 2);
			verts = java.util.Arrays.copyOf(verts, cap * 20);
			faceColorLight = java.util.Arrays.copyOf(faceColorLight, cap * 3);
		}

		/** The outside faces of {@code v}, textured with {@code sprite}; tinted with the biome water colour or plain white. */
		static Mesh build(ClientLevel level, Vec3 cam, WaterVoxels v, TextureAtlasSprite sprite, int alpha, boolean biomeTint) {
			return build(level, cam, v, sprite, alpha, biomeTint ? TINT_WATER : TINT_NONE);
		}

		/** {@code tintMode}: {@link #TINT_NONE}, {@link #TINT_WATER} (the biome's water colour) or {@link #TINT_GRASS}. */
		static Mesh build(ClientLevel level, Vec3 cam, WaterVoxels v, TextureAtlasSprite sprite, int alpha, int tintMode) {
			Mesh mesh = obtain();
			mesh.fill(level, cam, v, sprite, alpha, tintMode, null, false);
			return mesh;
		}

		/** Each cube coloured by its tag: {@code palette[tag]} (ARGB). For fire, full brightness (it gives its own light). */
		static Mesh build(ClientLevel level, Vec3 cam, WaterVoxels v, TextureAtlasSprite sprite, int[] palette, boolean fullBright) {
			Mesh mesh = obtain();
			mesh.fill(level, cam, v, sprite, 255, TINT_NONE, palette, fullBright);
			return mesh;
		}

		/** Earth: each cube with the texture ({@code sprites}) and tint mode ({@code tints}) of its tag, solid. */
		void fill(ClientLevel level, Vec3 origin, WaterVoxels v, TextureAtlasSprite[] sprites, int[] tints) {
			fill(level, origin, v, null, sprites, 255, TINT_NONE, tints, null, false);
		}

		/** Adds the outside faces of {@code v} to this mesh, with positions relative to {@code origin}. */
		void fill(ClientLevel level, Vec3 origin, WaterVoxels v, TextureAtlasSprite sprite, int alpha, int tintMode, int[] palette, boolean fullBright) {
			fill(level, origin, v, sprite, null, alpha, tintMode, null, palette, fullBright);
		}

		private void fill(ClientLevel level, Vec3 origin, WaterVoxels v, TextureAtlasSprite sprite, TextureAtlasSprite[] sprites, int alpha,
						  int tintMode, int[] tints, int[] palette, boolean fullBright) {
			beginFaces();
			// Which cube faces show, gathered per block side.
			for (int i = 0; i < v.order.size(); i++) {
				long k = v.order.getLong(i);
				int rx = WaterVoxels.unpackX(k), ry = WaterVoxels.unpackY(k), rz = WaterVoxels.unpackZ(k);
				int tag = v.tags.getInt(i);
				for (int f = 0; f < 6; f++) {
					if (v.set.contains(k + NEIGHBOUR[f])) continue;
					// A face against a solid block can't be seen, and would flicker with the block's own face.
					int[] nb = NORMAL[f];
					if (v.solidCell(rx + v.ox + nb[0], ry + v.oy + nb[1], rz + v.oz + nb[2])) continue;
					addFace(f, rx, ry, rz, tag);
				}
			}
			endFaces(level, origin, v.ox, v.oy, v.oz, sprite, sprites, alpha, tintMode, tints, palette, fullBright);
		}

		/** Starts gathering faces for {@link #addFace}. */
		static void beginFaces() {
			for (var side : SIDES) side.clear();
		}

		/** A visible face {@code f} of the cube at (rx, ry, rz) (cubes from the origin given to {@link #endFaces}). */
		static void addFace(int f, int rx, int ry, int rz, int tag) {
			int ua = UV_AXES[f][0], va = UV_AXES[f][1];
			int ru = ua == 0 ? rx : ua == 1 ? ry : rz, rv = va == 0 ? rx : va == 1 ? ry : rz;
			int fu = ru & (N - 1), fv = rv & (N - 1);
			// The block side: the in-plane cube coordinates rounded down to the block, the tag in their low bits.
			int su = ru - fu + (tag & 7), sv = rv - fv + ((tag >> 3) & 7);
			int x = ua == 0 ? su : va == 0 ? sv : rx;
			int y = ua == 1 ? su : va == 1 ? sv : ry;
			int z = ua == 2 ? su : va == 2 ? sv : rz;
			long key = WaterVoxels.pack(x, y, z);
			SIDES[f].put(key, SIDES[f].get(key) | 1L << (fu * N + fv));
		}

		/** Turns the gathered faces into quads, with positions relative to {@code origin}; (ox, oy, oz): their origin in cubes. */
		void endFaces(ClientLevel level, Vec3 origin, int ox, int oy, int oz, TextureAtlasSprite sprite, TextureAtlasSprite[] sprites, int alpha,
					  int tintMode, int[] tints, int[] palette, boolean fullBright) {
			int[] r = new int[3];
			// Each block side cut into rectangles.
			BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
			int[] base = new int[3], size = new int[3];
			for (int f = 0; f < 6; f++) {
				int ua = UV_AXES[f][0], va = UV_AXES[f][1];
				for (var e : SIDES[f].long2LongEntrySet()) {
					long key = e.getLongKey();
					r[0] = WaterVoxels.unpackX(key);
					r[1] = WaterVoxels.unpackY(key);
					r[2] = WaterVoxels.unpackZ(key);
					int tag = (r[ua] & 7) | (r[va] & 7) << 3;
					r[ua] &= ~(N - 1);
					r[va] &= ~(N - 1);
					base[0] = r[0] + ox;
					base[1] = r[1] + oy;
					base[2] = r[2] + oz;
					pos.set(Math.floorDiv(base[0], N), Math.floorDiv(base[1], N), Math.floorDiv(base[2], N));
					int light = fullBright ? FULL_BRIGHT : light(level, pos);
					int tm = tints != null ? tints[tag] : tintMode;
					TextureAtlasSprite tex = sprites != null ? sprites[tag] : sprite;
					int color = palette != null ? palette[tag]
							: (alpha << 24) | ((tm == TINT_NONE ? 0xFFFFFF : tint(level, pos, tm)) & 0xFFFFFF);
					long mask = e.getLongValue();
					while (mask != 0) {
						int bit = Long.numberOfTrailingZeros(mask);
						int a = bit / N, b = bit % N;
						// Grow along v, then along u while the whole strip is there.
						int h = 1;
						while (b + h < N && (mask & 1L << (a * N + b + h)) != 0) h++;
						long strip = ((1L << h) - 1) << b;
						int w = 1;
						while (a + w < N && (mask & strip << ((a + w) * N)) == strip << ((a + w) * N)) w++;
						for (int j = 0; j < w; j++) mask &= ~(strip << ((a + j) * N));
						quad(origin, tex, f, base, size, ua, va, a, b, w, h, color, light);
					}
				}
			}
		}

		/** One face, {@code w} by {@code h} cubes, starting {@code a}, {@code b} cubes into the block side at {@code base}. */
		private void quad(Vec3 origin, TextureAtlasSprite sprite, int f, int[] base, int[] size, int ua, int va, int a, int b, int w, int h,
						  int color, int light) {
			grow();
			int q = quads++;
			size[0] = size[1] = size[2] = 1;
			size[ua] = w;
			size[va] = h;
			for (int c = 0; c < 4; c++) {
				int[] corner = CORNERS[f][c];
				int o = q * 20 + c * 5;
				int cu = a + corner[ua] * w, cv = b + corner[va] * h;
				int x = ua == 0 ? cu : va == 0 ? cv : corner[0] * size[0];
				int y = ua == 1 ? cu : va == 1 ? cv : corner[1] * size[1];
				int z = ua == 2 ? cu : va == 2 ? cv : corner[2] * size[2];
				verts[o] = (float) ((base[0] + x) * S - origin.x);
				verts[o + 1] = (float) ((base[1] + y) * S - origin.y);
				verts[o + 2] = (float) ((base[2] + z) * S - origin.z);
				// Position inside the block (0..1) picks the matching part of the texture.
				verts[o + 3] = sprite.getU(cu / (float) N);
				verts[o + 4] = sprite.getV(1 - cv / (float) N);
			}
			faceColorLight[q * 3] = f;
			faceColorLight[q * 3 + 1] = color;
			faceColorLight[q * 3 + 2] = light;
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
			Long2IntOpenHashMap cache = tintMode == TINT_GRASS ? GRASS_TINT : WATER_TINT;
			if (cache.containsKey(key)) return cache.get(key);
			int tint = tintMode == TINT_GRASS ? BiomeColors.getAverageGrassColor(level, pos) : BiomeColors.getAverageWaterColor(level, pos);
			cache.put(key, tint);
			return tint;
		}

		void emit(PoseStack.Pose pose, VertexConsumer buffer) {
			emit(pose, buffer, 0, 0, 0);
		}

		/** Draws the faces moved by (dx, dy, dz). */
		void emit(PoseStack.Pose pose, VertexConsumer buffer, float dx, float dy, float dz) {
			for (int q = 0; q < quads; q++) {
				int[] n = NORMAL[faceColorLight[q * 3]];
				int color = faceColorLight[q * 3 + 1], light = faceColorLight[q * 3 + 2];
				for (int c = 0; c < 4; c++) {
					int o = q * 20 + c * 5;
					buffer.addVertex(pose, verts[o] + dx, verts[o + 1] + dy, verts[o + 2] + dz)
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
