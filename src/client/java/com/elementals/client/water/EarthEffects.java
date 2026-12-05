package com.elementals.client.water;

import com.elementals.earth.EarthBlocks;
import com.elementals.earth.EarthMaterials;
import com.elementals.network.ModNetworking;
import com.elementals.water.WaterFxAnchor;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Iterator;
import java.util.List;
import java.util.function.Function;

import static com.elementals.client.water.WaterVoxels.ease;

/**
 * Plays the short earth effects the server sends ({@link com.elementals.earth.EarthFxKind}): pieces of rock flying,
 * bursting, crumbling. Each piece is a small group of cubes with the texture of the block it came from.
 * See docs/Bending Styles/Earth Abilities.md "Shared look".
 */
public final class EarthEffects {
	private static final RandomSource RANDOM = RandomSource.create();
	private static final List<Gather> GATHERS = new ArrayList<>();
	private static final List<Shockwave> WAVES = new ArrayList<>();
	private static final List<Piece> PIECES = new ArrayList<>();
	private static double lastNow = Double.NaN;

	private EarthEffects() {
	}

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(ModNetworking.PlayEarthFx.TYPE, (payload, context) -> {
			ClientLevel level = context.client().level;
			if (level != null) play(payload, WaterRenderer.now(level));
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			GATHERS.clear();
			WAVES.clear();
			PIECES.clear();
		});
	}

	private static void play(ModNetworking.PlayEarthFx fx, double now) {
		BlockState block = Block.stateById(fx.block());
		Vec3 at = fx.from();
		switch (fx.kind()) {
			case GATHER -> GATHERS.add(new Gather(now, at, new WaterEffects.Anchor(fx.to(), fx.follow(),
					fx.follow() >= 0 ? WaterFxAnchor.BENDING_POINT : WaterFxAnchor.NONE), fx.extra(), block));
			case BURST -> {
				int count = Math.round(fx.extra() * 10);
				for (int i = 0; i < count; i++) {
					double a = RANDOM.nextDouble() * Math.PI * 2, r = RANDOM.nextDouble() * fx.extra();
					PIECES.add(new Piece(block, at.x + Math.cos(a) * r, at.y + 0.1, at.z + Math.sin(a) * r,
							Math.cos(a) * 0.8, 4 + RANDOM.nextDouble() * 4, Math.sin(a) * 0.8, 1 + RANDOM.nextDouble() * 0.5, size()));
				}
			}
			case CRUMBLE -> {
				for (int i = 0; i < (int) fx.extra(); i++) {
					PIECES.add(new Piece(block, at.x + (RANDOM.nextDouble() - 0.5) * 0.6, at.y + RANDOM.nextDouble() * 0.3,
							at.z + (RANDOM.nextDouble() - 0.5) * 0.6, RANDOM.nextDouble() - 0.5, RANDOM.nextDouble(), RANDOM.nextDouble() - 0.5,
							0.8 + RANDOM.nextDouble() * 0.5, size()));
				}
			}
			case BREAK -> {
				for (int i = 0; i < (int) fx.extra(); i++) {
					double a = RANDOM.nextDouble() * Math.PI * 2, sp = 1 + RANDOM.nextDouble() * 2;
					PIECES.add(new Piece(block, at.x, at.y, at.z, Math.cos(a) * sp, 2 + RANDOM.nextDouble() * 3, Math.sin(a) * sp,
							0.8 + RANDOM.nextDouble() * 0.6, size()));
				}
			}
			case SHOCKWAVE -> WAVES.add(new Shockwave(now, at, fx.to(), fx.extra(), block));
		}
	}

	/** Pieces are 1 or 2 cubes across. */
	private static int size() {
		return RANDOM.nextDouble() < 0.6 ? 2 : 1;
	}

	/** A loose piece falling from a shape (a wall or pillar crumbling), started by the renderer. */
	public static void piece(BlockState block, double x, double y, double z, double vx, double vy, double vz, double life) {
		if (VoxelLod.keep(x, y, z)) PIECES.add(new Piece(block, x, y, z, vx, vy, vz, life, 1));
	}

	/** Steps the effects and adds their cubes, each to the voxel set of its block. */
	static void collect(Function<BlockState, WaterVoxels> earth, Level level, double now) {
		double dt = Double.isNaN(lastNow) ? 0 : Math.max(0, Math.min(0.1, now - lastNow));
		lastNow = now;
		GATHERS.removeIf(g -> !g.draw(earth, now - g.start));
		WAVES.removeIf(w -> !w.draw(earth, level, now));
		Iterator<Piece> it = PIECES.iterator();
		while (it.hasNext()) {
			Piece p = it.next();
			if (!p.step(level, dt)) {
				it.remove();
				continue;
			}
			WaterVoxels v = earth.apply(p.block);
			for (int i = 0; i < p.size; i++) {
				for (int j = 0; j < p.size; j++) {
					for (int k = 0; k < p.size; k++) v.addAt(p.x + i * WaterLook.CUBE, p.y + 0.001 + j * WaterLook.CUBE, p.z + k * WaterLook.CUBE);
				}
			}
		}
	}

	/** Pieces scraped off the ground at {@code from}, flying in a low arc to the target and arriving after the travel time. */
	private static final class Gather {
		private static final int CHUNKS = 7;
		final double start;
		private final double travel;
		private final WaterEffects.Anchor target;
		private final BlockState block;
		private final double[][] offsets = new double[CHUNKS][4];
		private final Vec3 from;

		Gather(double start, Vec3 from, WaterEffects.Anchor target, double travel, BlockState block) {
			this.start = start;
			this.from = from;
			this.target = target;
			this.travel = travel > 0 ? travel : 0.3;
			this.block = block;
			for (double[] o : offsets) {
				o[0] = (RANDOM.nextDouble() - 0.5) * 1.2;
				o[1] = RANDOM.nextDouble() * 0.2;
				o[2] = (RANDOM.nextDouble() - 0.5) * 1.2;
				// Delay, as a part of the travel time: the chunks don't all leave at once.
				o[3] = RANDOM.nextDouble() * 0.35;
			}
		}

		boolean draw(Function<BlockState, WaterVoxels> earth, double tau) {
			if (tau > travel + 0.05) return false;
			Vec3 to = target.now();
			WaterVoxels v = earth.apply(block);
			for (double[] o : offsets) {
				double k = ease((tau / travel - o[3]) / (1 - o[3]));
				double sx = from.x + o[0], sy = from.y + o[1], sz = from.z + o[2];
				double x = sx + (to.x - sx) * k, z = sz + (to.z - sz) * k;
				double y = sy + (to.y - sy) * k + Math.sin(Math.PI * k) * 0.8;
				// Each chunk is 2 cubes across, the size of a scraped-off bit.
				for (int i = 0; i < 2; i++) {
					for (int j = 0; j < 2; j++) {
						for (int l = 0; l < 2; l++) v.addAt(x + i * WaterLook.CUBE, y + j * WaterLook.CUBE, z + l * WaterLook.CUBE);
					}
				}
			}
			return true;
		}
	}

	/**
	 * Shockwave: a rolling ridge. A bump of earth rolls out through the ground across a 60-degree wedge at 15 blocks per
	 * second, like a wave under the ground: about 0.9 blocks high and 1 wide, lower towards the end of its range and
	 * towards the sides. It is made of the ground it passes through (grass on top on grass, stone at its base) and
	 * kicks up a few pieces at its crest. At the end it sinks back. See docs/Bending Styles/Earth Abilities/Shockwave.md.
	 */
	private static final class Shockwave {
		private static final double SPEED = 15, HALF_ANGLE = Math.toRadians(30);
		/** Height and half width of the ridge (suggested), and how long it takes to sink back at the end. */
		private static final double HEIGHT = 0.9, HALF_WIDTH = 0.5, SINK = 0.25;
		private static final double S = WaterLook.CUBE;
		final double start;
		private final Vec3 feet, dir;
		private final double range;
		private final BlockState fallback;
		/** The ground under each block column (top y, and its block), looked up once. */
		private final Map<Long, BlockState> groundBlock = new HashMap<>();
		private final Map<Long, Integer> groundTop = new HashMap<>();
		private boolean ended;

		Shockwave(double start, Vec3 feet, Vec3 dir, double range, BlockState fallback) {
			this.start = start;
			this.feet = feet;
			this.dir = dir;
			this.range = range;
			this.fallback = fallback;
		}

		boolean draw(Function<BlockState, WaterVoxels> earth, Level level, double now) {
			double t = now - start;
			double d = Math.min(range, t * SPEED);
			double sink = t * SPEED > range ? 1 - (t - range / SPEED) / SINK : 1;
			if (sink <= 0) return false;
			if (sink < 1 && !ended) {
				ended = true;
				crestPieces(level, d, 14);
			}
			double sx = -dir.z, sz = dir.x;
			double reach = d + HALF_WIDTH * 2;
			int x0 = WaterVoxels.cell(feet.x - reach), x1 = WaterVoxels.cell(feet.x + reach);
			int z0 = WaterVoxels.cell(feet.z - reach), z1 = WaterVoxels.cell(feet.z + reach);
			for (int ix = x0; ix <= x1; ix++) {
				for (int iz = z0; iz <= z1; iz++) {
					double rx = WaterVoxels.center(ix) - feet.x, rz = WaterVoxels.center(iz) - feet.z;
					double along = rx * dir.x + rz * dir.z, lat = rx * sx + rz * sz;
					double r = Math.hypot(along, lat);
					if (along <= 0 || Math.abs(r - d) > HALF_WIDTH * 2.2) continue;
					double angle = Math.abs(Math.atan2(lat, along)) / HALF_ANGLE;
					if (angle > 1) continue;
					// A smooth bump around the front, lower further out and towards the sides of the wedge.
					double across = (r - d) / HALF_WIDTH;
					double h = HEIGHT * Math.exp(-across * across) * (1 - 0.3 * d / Math.max(1, range)) * (1 - angle * angle * angle * angle) * sink;
					int cells = (int) Math.round(h / S);
					if (cells <= 0) continue;
					long key = BlockPos.asLong(Math.floorDiv(ix, WaterLook.CELLS_PER_BLOCK), 0, Math.floorDiv(iz, WaterLook.CELLS_PER_BLOCK));
					Integer top = groundTop.get(key);
					if (top == null) {
						BlockPos g = groundAt(level, Math.floorDiv(ix, WaterLook.CELLS_PER_BLOCK), Math.floorDiv(iz, WaterLook.CELLS_PER_BLOCK));
						BlockState state = g == null ? null : level.getBlockState(g);
						// Only through earth: not over sand or other blocks.
						top = state == null || !EarthBlocks.isEarth(state) ? Integer.MIN_VALUE : (g.getY() + 1) * WaterLook.CELLS_PER_BLOCK;
						groundTop.put(key, top);
						groundBlock.put(key, state == null ? fallback : state);
					}
					if (top == Integer.MIN_VALUE) continue;
					EarthMaterials materials = EarthMaterials.of(groundBlock.get(key));
					int full = Math.max(1, (int) Math.round(HEIGHT / S));
					for (int iy = top - 1; iy < top + cells; iy++) {
						boolean isTop = iy == top + cells - 1;
						BlockState m = materials.pick(ix, iy, iz, (iy - top) / (double) full, isTop);
						earth.apply(m).addCell(ix, iy, iz);
					}
				}
			}
			// A few pieces kicked up at the crest as it rolls.
			if (!ended && RANDOM.nextDouble() < 0.6) crestPieces(level, d, 1);
			return true;
		}

		private void crestPieces(Level level, double d, int count) {
			double half = d * Math.tan(HALF_ANGLE);
			for (int i = 0; i < count; i++) {
				double s = (RANDOM.nextDouble() * 2 - 1) * half * 0.9;
				double x = feet.x + dir.x * d - dir.z * s, z = feet.z + dir.z * d + dir.x * s;
				BlockPos g = groundAt(level, (int) Math.floor(x), (int) Math.floor(z));
				if (g == null) continue;
				BlockState state = level.getBlockState(g);
				PIECES.add(new Piece(EarthBlocks.isEarth(state) ? EarthBlocks.looks(state) : fallback, x, g.getY() + 1.3, z,
						dir.x * 0.8, 2 + RANDOM.nextDouble() * 2, dir.z * 0.8, 0.5 + RANDOM.nextDouble() * 0.3, RANDOM.nextDouble() < 0.5 ? 2 : 1));
			}
		}

		/** The top solid block of a column near the stomp's height (2 up to 4 down), or null. */
		private BlockPos groundAt(Level level, int bx, int bz) {
			BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(bx, (int) Math.floor(feet.y) + 2, bz);
			for (int i = 0; i < 7; i++) {
				if (level.getBlockState(pos).isSolid() && !level.getBlockState(pos.above()).isSolid()) return pos.immutable();
				pos.move(0, -1, 0);
			}
			return null;
		}
	}

	/** A loose piece of rock: falls, bounces a little on the ground, and disappears. */
	private static final class Piece {
		final BlockState block;
		final int size;
		double x, y, z, vx, vy, vz, life;

		Piece(BlockState block, double x, double y, double z, double vx, double vy, double vz, double life, int size) {
			this.block = block;
			this.x = x;
			this.y = y;
			this.z = z;
			this.vx = vx;
			this.vy = vy;
			this.vz = vz;
			this.life = life;
			this.size = size;
		}

		boolean step(Level level, double dt) {
			vy -= 20 * dt;
			x += vx * dt;
			z += vz * dt;
			double ny = y + vy * dt;
			BlockPos below = BlockPos.containing(x, ny, z);
			if (vy < 0 && level.getBlockState(below).isSolid()) {
				ny = below.getY() + 1;
				vy = -vy * 0.3;
				vx *= 0.6;
				vz *= 0.6;
				life -= dt;
			}
			y = ny;
			life -= dt;
			return life > 0;
		}
	}
}
