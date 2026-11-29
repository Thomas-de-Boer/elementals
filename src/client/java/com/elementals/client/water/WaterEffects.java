package com.elementals.client.water;

import com.elementals.ability.water.PushPullAbility;
import com.elementals.network.ModNetworking;
import com.elementals.entity.WaterWallEntity;
import com.elementals.water.WaterFxAnchor;
import com.elementals.water.WaterFxKind;
import com.elementals.water.WaterSource;
import net.minecraft.world.entity.Entity;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import static com.elementals.client.water.WaterVoxels.bezier;
import static com.elementals.client.water.WaterVoxels.clamp01;
import static com.elementals.client.water.WaterVoxels.ease;

/**
 * Short bent-water effects sent by the server ({@link ModNetworking.PlayWaterFx}): the stream from a source,
 * the whip, the push/pull surge, splashes and drips. Timings match the look preview. Times are in seconds.
 */
public final class WaterEffects {
	private static final double W = WaterLook.WOBBLE;
	private static final List<Effect> EFFECTS = new ArrayList<>();
	private static final List<Drop> DROPS = new ArrayList<>();
	/** Blocks of ice melting away (Freeze), drawn with the ice look. */
	private static final List<Melt> MELTS = new ArrayList<>();
	/** Loose ice cubes (chips knocked off an Ice Wall, a shattered wall), drawn with the ice look. */
	private static final List<Drop> ICE_DROPS = new ArrayList<>();
	private static final RandomSource RANDOM = RandomSource.create();
	/** Time of the last update, to step the loose cubes. */
	private static double lastNow = Double.NaN;
	/** The level and partial tick of the frame being drawn, for anchored effects. */
	static Level level;
	static float partial;

	private WaterEffects() {
	}

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(ModNetworking.PlayWaterFx.TYPE, (payload, context) -> {
			ClientLevel level = context.client().level;
			if (level != null) play(payload, WaterRenderer.now(level));
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			EFFECTS.clear();
			DROPS.clear();
			ICE_DROPS.clear();
			MELTS.clear();
		});
	}

	private static void play(ModNetworking.PlayWaterFx fx, double now) {
		switch (fx.kind()) {
			case STREAM -> EFFECTS.add(new Stream(now, fx.from(), new Anchor(fx.to(), fx.follow(), fx.anchor()), fx.extra()));
			case WHIP -> EFFECTS.add(new Whip(now, new Anchor(fx.from(), fx.follow(), fx.anchor()), fx.to()));
			case SURGE -> EFFECTS.add(new Surge(now, fx.from(), fx.to(), fx.extra()));
			case SPLASH -> splash(fx.from(), Math.max(1, (int) fx.extra()), 2.2);
			case DRIP -> drip(fx.from());
			case ICE_CHIPS -> iceChips(fx.from(), Math.max(1, (int) fx.extra()));
			case MELT -> MELTS.add(new Melt(now, fx.from()));
		}
	}

	/** Loose cubes bursting out of a point. */
	public static void splash(Vec3 at, int count, double spread) {
		for (int i = 0; i < count; i++) {
			double a = RANDOM.nextDouble() * Math.PI * 2, sp = (0.5 + RANDOM.nextDouble()) * spread;
			DROPS.add(new Drop(at.x, at.y, at.z, Math.cos(a) * sp, 2 + RANDOM.nextDouble() * 4, Math.sin(a) * sp,
					0.45 + RANDOM.nextDouble() * 0.5));
		}
	}

	/** Loose ice cubes knocked off at a point. */
	public static void iceChips(Vec3 at, int count) {
		for (int i = 0; i < count; i++) {
			double a = RANDOM.nextDouble() * Math.PI * 2, sp = 0.5 + RANDOM.nextDouble() * 1.5;
			ICE_DROPS.add(new Drop(at.x, at.y, at.z, Math.cos(a) * sp, 1 + RANDOM.nextDouble() * 3, Math.sin(a) * sp,
					0.6 + RANDOM.nextDouble() * 0.6));
		}
	}

	/** A falling ice cube (for a shattering wall), starting at a point with a velocity. */
	public static void iceCube(Vec3 at, double vx, double vy, double vz, double life) {
		ICE_DROPS.add(new Drop(at.x, at.y, at.z, vx, vy, vz, life));
	}

	/** Loose cubes thrown up and back (direction dx, dz), like water splashing against a block. */
	public static void splashBack(Vec3 at, double dx, double dz, int count) {
		for (int i = 0; i < count; i++) {
			double sp = 1 + RANDOM.nextDouble() * 1.5, side = (RANDOM.nextDouble() - 0.5) * 0.8;
			DROPS.add(new Drop(at.x, at.y, at.z, (dx - dz * side) * sp, 2.5 + RANDOM.nextDouble() * 2, (dz + dx * side) * sp,
					0.4 + RANDOM.nextDouble() * 0.4));
		}
	}

	/** One drop of water falling from a point (melting ice). */
	public static void dripAt(Vec3 at) {
		DROPS.add(new Drop(at.x, at.y, at.z, 0, -0.5, 0, 0.6 + RANDOM.nextDouble() * 0.4));
	}

	private static void drip(Vec3 at) {
		for (int i = 0; i < 6; i++) {
			DROPS.add(new Drop(at.x + (RANDOM.nextDouble() - 0.5) * 0.3, at.y, at.z + (RANDOM.nextDouble() - 0.5) * 0.3,
					0, -RANDOM.nextDouble(), 0, 0.5 + RANDOM.nextDouble() * 0.4));
		}
	}

	/** Steps the loose cubes and adds every live effect's cubes to {@code voxels} (ice chips go to {@code ice}). */
	static void collect(WaterVoxels voxels, WaterVoxels ice, Level level, double now, float partial) {
		WaterEffects.level = level;
		WaterEffects.partial = partial;
		double dt = Double.isNaN(lastNow) ? 0 : Math.max(0, Math.min(0.1, now - lastNow));
		lastNow = now;

		Iterator<Effect> it = EFFECTS.iterator();
		while (it.hasNext()) {
			Effect e = it.next();
			if (!e.draw(voxels, now - e.start)) it.remove();
		}

		Iterator<Drop> drops = DROPS.iterator();
		while (drops.hasNext()) {
			Drop d = drops.next();
			if (!d.step(level, dt)) drops.remove();
			else voxels.addAt(d.x, d.y + 0.001, d.z);
		}
		MELTS.removeIf(m -> !m.draw(ice, now - m.start));
		Iterator<Drop> chips = ICE_DROPS.iterator();
		while (chips.hasNext()) {
			Drop d = chips.next();
			if (!d.step(level, dt)) chips.remove();
			else ice.addAt(d.x, d.y + 0.001, d.z);
		}
	}

	private abstract static class Effect {
		final double start;

		Effect(double start) {
			this.start = start;
		}

		/** Adds this effect's cubes at {@code tau} seconds in. Returns false once it's over. */
		abstract boolean draw(WaterVoxels v, double tau);
	}

	/**
	 * A point that sticks to a bender (their bending point, or their wall's middle) while they move.
	 * Keeps the last known position if the bender is gone, and the sent position if it follows nothing.
	 */
	static final class Anchor {
		private final int follow;
		private final WaterFxAnchor kind;
		private Vec3 last;

		Anchor(Vec3 sent, int follow, WaterFxAnchor kind) {
			this.last = sent;
			this.follow = follow;
			this.kind = kind;
		}

		Vec3 now() {
			if (kind == WaterFxAnchor.NONE || follow < 0 || level == null) return last;
			Entity bender = level.getEntity(follow);
			if (bender == null) return last;
			last = kind == WaterFxAnchor.WALL ? WaterWallEntity.poseFor(bender, partial).center() : WaterSource.bendingPoint(bender, partial);
			return last;
		}
	}

	/**
	 * Water pulled from a source: a solid tube whose head reaches the target after the travel time (when the
	 * attack happens), with the tail following. The target sticks to the bender, so the water follows them.
	 * A small ball shows at the target for a moment.
	 */
	private static final class Stream extends Effect {
		private final double[] a;
		private final Anchor target;
		private final double travel;

		Stream(double start, Vec3 from, Anchor target, double travel) {
			super(start);
			this.travel = travel > 0 ? travel : 0.45;
			this.target = target;
			a = new double[]{from.x, from.y, from.z};
		}

		@Override
		boolean draw(WaterVoxels v, double tau) {
			double t = start + tau;
			if (tau > travel * 1.65 + 0.3) return false;
			Vec3 to = target.now();
			double[] b = {to.x, to.y, to.z};
			double d = Math.sqrt((b[0] - a[0]) * (b[0] - a[0]) + (b[1] - a[1]) * (b[1] - a[1]) + (b[2] - a[2]) * (b[2] - a[2]));
			if (d > 0.6) {
				// A low arc, so the stream stays out of your view.
				double[] c = {(a[0] + b[0]) / 2, Math.max(a[1], b[1]) + Math.min(1.2, d * 0.25), (a[2] + b[2]) / 2};
				double head = ease(tau / travel), tail = ease((tau - 0.65 * travel) / travel);
				double r = WaterLook.PULL_TUBE_RADIUS;
				v.tube(u -> {
					double[] q = bezier(a, c, b, u);
					double e = Math.sin(Math.PI * u) * W * 0.14;
					return new double[]{q[0] + e * Math.cos(7 * u - 6 * t), q[1] + e * Math.sin(9 * u - 7 * t), q[2] + e * Math.sin(6 * u - 5 * t)};
				}, tail, head, u -> r * (1 + 0.3 * W * Math.sin(12 * u - 10 * t)) * (0.55 + 0.45 * clamp01((head - u) / 0.12 + 0.35)));
			}
			if (tau > travel * 0.8 && tau < travel + 0.3) {
				double grow = ease((tau - travel * 0.8) / (travel * 0.2)), fade = tau > travel ? 1 - ease((tau - travel) / 0.3) : 1;
				v.sphere(b[0], b[1], b[2], 0.28 * grow * fade, W, t);
			}
			return true;
		}
	}

	/**
	 * Water Whip: lashes out from the bending point along a low curve, hits, pulls back. Thinner towards the tip.
	 * The start sticks to the bender, so it moves with them.
	 */
	private static final class Whip extends Effect {
		private final Anchor from;
		private final double[] b;
		private boolean hit;

		Whip(double start, Anchor from, Vec3 to) {
			super(start);
			this.from = from;
			b = new double[]{to.x, to.y, to.z};
		}

		@Override
		boolean draw(WaterVoxels v, double tau) {
			double head;
			if (tau < 0.18) head = ease(tau / 0.18);
			else if (tau < 0.3) head = 1;
			else if (tau < 0.6) head = 1 - ease((tau - 0.3) / 0.3);
			else return false;
			if (tau >= 0.18 && !hit) {
				hit = true;
				splash(new Vec3(b[0], b[1], b[2]), 16, 1.8);
			}
			Vec3 start = from.now();
			double[] a = {start.x, start.y, start.z};
			double dx = b[0] - a[0], dz = b[2] - a[2], l = Math.max(1e-4, Math.hypot(dx, dz));
			double[] side = {-dz / l, 0, dx / l};
			double t = this.start + tau;
			double lash = tau < 0.3 ? 1.6 * (1 - head) + 0.3 : -0.5;
			// Sags sideways and a little down, so the whip stays below your view.
			double[] c = {(a[0] + b[0]) / 2 + side[0] * lash, (a[1] + b[1]) / 2 - 0.35, (a[2] + b[2]) / 2 + side[2] * lash};
			double r = WaterLook.BENT_TUBE_RADIUS * 0.9;
			v.tube(u -> {
				double[] q = bezier(a, c, b, u);
				double e = Math.sin(Math.PI * u) * W * 0.22 * Math.sin(6 * u - 22 * t);
				return new double[]{q[0] + side[0] * e, q[1] + e * 0.6, q[2] + side[2] * e};
			}, 0, head, u -> r * (1 - 0.5 * u) * (1 + 0.25 * W * Math.sin(14 * u - 12 * t)));
			return true;
		}
	}

	/** Push &amp; Pull: a 3-wide surge of water rolling along the ground in front of you. */
	private static final class Surge extends Effect {
		private static final double HALF_WIDTH = 1.5, LENGTH = 1.4, HEIGHT = 0.9;
		private final Vec3 feet, dir;
		private final double range;

		Surge(double start, Vec3 feet, Vec3 dir, double range) {
			super(start);
			this.feet = feet;
			this.dir = dir;
			this.range = range;
		}

		@Override
		boolean draw(WaterVoxels v, double tau) {
			// The front moves at a steady speed, in step with the hits on the server (PushPullAbility.SPEED).
			double reach = range / PushPullAbility.SPEED;
			if (tau > reach + 0.25) return false;
			double front = Math.max(1.0, range * Math.min(1, tau / reach));
			double back = Math.max(0.5, front - LENGTH);
			double fade = tau > reach ? 1 - (tau - reach) / 0.25 : 1;
			double sx = -dir.z, sz = dir.x;
			// Bounding box of the slab in world space.
			double[] xs = {feet.x + dir.x * back + sx * HALF_WIDTH, feet.x + dir.x * back - sx * HALF_WIDTH, feet.x + dir.x * front + sx * HALF_WIDTH, feet.x + dir.x * front - sx * HALF_WIDTH};
			double[] zs = {feet.z + dir.z * back + sz * HALF_WIDTH, feet.z + dir.z * back - sz * HALF_WIDTH, feet.z + dir.z * front + sz * HALF_WIDTH, feet.z + dir.z * front - sz * HALF_WIDTH};
			int x0 = WaterVoxels.cell(min(xs)), x1 = WaterVoxels.cell(max(xs));
			int z0 = WaterVoxels.cell(min(zs)), z1 = WaterVoxels.cell(max(zs));
			int y0 = WaterVoxels.cell(feet.y);
			for (int ix = x0; ix <= x1; ix++) {
				for (int iz = z0; iz <= z1; iz++) {
					double rx = WaterVoxels.center(ix) - feet.x, rz = WaterVoxels.center(iz) - feet.z;
					double along = rx * dir.x + rz * dir.z, lat = rx * sx + rz * sz;
					if (along < back || along > front || Math.abs(lat) > HALF_WIDTH) continue;
					double k = (along - back) / (front - back);
					double h = HEIGHT * (0.3 + 0.7 * Math.sin(Math.min(1, k * 1.1) * Math.PI * 0.85))
							* (0.8 + 0.2 * W * Math.sin(lat * 3 + tau * 10)) * fade;
					for (int iy = 0; iy * WaterLook.CUBE < h; iy++) v.addCell(ix, y0 + iy, iz);
				}
			}
			return true;
		}

		private static double min(double[] a) {
			return Math.min(Math.min(a[0], a[1]), Math.min(a[2], a[3]));
		}

		private static double max(double[] a) {
			return Math.max(Math.max(a[0], a[1]), Math.max(a[2], a[3]));
		}
	}

	/** One loose cube with gravity. Stops on solid ground and disappears after a moment. */
	/**
	 * A block of ice melting away over a second: a chunk of ice cubes that shrinks from the top and the sides,
	 * a bit ragged, dripping now and then. The water block is already back underneath.
	 */
	private static final class Melt {
		private static final double SECONDS = 1.0;
		private static final int N = WaterLook.CELLS_PER_BLOCK;
		final double start;
		private final int x0, y0, z0;

		Melt(double start, Vec3 corner) {
			this.start = start;
			x0 = WaterVoxels.cell(corner.x + 1.0E-3);
			y0 = WaterVoxels.cell(corner.y + 1.0E-3);
			z0 = WaterVoxels.cell(corner.z + 1.0E-3);
		}

		boolean draw(WaterVoxels ice, double tau) {
			double k = tau / SECONDS;
			if (k >= 1) return false;
			double half = N / 2.0;
			for (int i = 0; i < N; i++) {
				for (int l = 0; l < N; l++) {
					double side = Math.max(Math.abs(i + 0.5 - half), Math.abs(l + 0.5 - half));
					for (int j = 0; j < N; j++) {
						double r = WaterVoxels.hash(x0 + i, y0 + j, z0 + l, 31);
						if (j >= N * (1 - k) * (0.85 + 0.15 * r)) continue;
						if (side > half - half * 0.7 * k * (0.6 + 0.4 * r)) continue;
						ice.addCell(x0 + i, y0 + j, z0 + l);
					}
				}
			}
			if (RANDOM.nextDouble() < 0.08) {
				double s = WaterLook.CUBE;
				dripAt(new Vec3((x0 + RANDOM.nextInt(N) + 0.5) * s, (y0 + N * (1 - k)) * s, (z0 + RANDOM.nextInt(N) + 0.5) * s));
			}
			return true;
		}
	}

	private static final class Drop {
		double x, y, z, vx, vy, vz, life;

		Drop(double x, double y, double z, double vx, double vy, double vz, double life) {
			this.x = x;
			this.y = y;
			this.z = z;
			this.vx = vx;
			this.vy = vy;
			this.vz = vz;
			this.life = life;
		}

		boolean step(Level level, double dt) {
			vy -= 20 * dt;
			x += vx * dt;
			z += vz * dt;
			double ny = y + vy * dt;
			BlockPos below = BlockPos.containing(x, ny, z);
			if (vy < 0 && level.getBlockState(below).isSolid()) {
				ny = below.getY() + 1;
				vy = 0;
				vx *= 0.8;
				vz *= 0.8;
				life -= dt * 2;
			}
			y = ny;
			life -= dt;
			return life > 0;
		}
	}
}
