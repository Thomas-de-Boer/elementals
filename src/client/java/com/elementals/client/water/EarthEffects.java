package com.elementals.client.water;

import com.elementals.earth.EarthBlocks;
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
		PIECES.add(new Piece(block, x, y, z, vx, vy, vz, life, 1));
	}

	/** Steps the effects and adds their cubes, each to the voxel set of its block. */
	static void collect(Function<BlockState, WaterVoxels> earth, Level level, double now) {
		double dt = Double.isNaN(lastNow) ? 0 : Math.max(0, Math.min(0.1, now - lastNow));
		lastNow = now;
		GATHERS.removeIf(g -> !g.draw(earth, now - g.start));
		Iterator<Shockwave> waves = WAVES.iterator();
		while (waves.hasNext()) {
			if (!waves.next().spawn(level, now)) waves.remove();
		}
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

	/** Shockwave: row after row of pieces jumping up along the ground in a 60-degree wedge, at 15 blocks per second. */
	private static final class Shockwave {
		private static final double SPEED = 15, HALF_ANGLE = Math.toRadians(30), ROW = 0.5;
		final double start;
		private final Vec3 feet, dir;
		private final double range;
		private final BlockState fallback;
		private int rows;

		Shockwave(double start, Vec3 feet, Vec3 dir, double range, BlockState fallback) {
			this.start = start;
			this.feet = feet;
			this.dir = dir;
			this.range = range;
			this.fallback = fallback;
		}

		boolean spawn(Level level, double now) {
			double reached = (now - start) * SPEED;
			while ((rows + 1) * ROW <= Math.min(reached, range)) {
				rows++;
				double d = rows * ROW, half = d * Math.tan(HALF_ANGLE);
				double sx = -dir.z, sz = dir.x;
				int count = Math.max(1, (int) (half * 2 / 0.45));
				for (int i = 0; i <= count; i++) {
					double s = -half + 2 * half * i / count + (RANDOM.nextDouble() - 0.5) * 0.3;
					double x = feet.x + dir.x * d + sx * s, z = feet.z + dir.z * d + sz * s;
					BlockPos ground = BlockPos.containing(x, feet.y - 0.5, z);
					for (int k = 0; k < 3 && !level.getBlockState(ground).isSolid(); k++) ground = ground.below();
					BlockState state = level.getBlockState(ground);
					BlockState look = EarthBlocks.isEarth(state) ? EarthBlocks.looks(state) : fallback;
					PIECES.add(new Piece(look, x, ground.getY() + 1.0, z, dir.x * 0.6, 3 + RANDOM.nextDouble() * 2.5, dir.z * 0.6,
							0.5 + RANDOM.nextDouble() * 0.3, 2));
				}
			}
			return rows * ROW < range;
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
