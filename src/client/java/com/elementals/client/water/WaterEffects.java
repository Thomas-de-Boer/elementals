package com.elementals.client.water;

import com.elementals.ability.water.PushPullAbility;
import com.elementals.network.ModNetworking;
import com.elementals.entity.WaterWallEntity;
import com.elementals.water.SurgeFlow;
import com.elementals.water.WaterFxAnchor;
import com.elementals.water.WaterFxKind;
import com.elementals.water.WaterSource;
import net.minecraft.world.entity.Entity;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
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
	/** Ice shells around frozen mobs (Freeze), drawn with the ice look. */
	private static final List<Encase> ENCASES = new ArrayList<>();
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
			ENCASES.clear();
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
			case RISE -> EFFECTS.add(new Rise(now, fx.from(), fx.to(), fx.extra()));
			case ENCASE -> ENCASES.add(new Encase(now, fx.follow(), fx.extra()));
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
		ENCASES.removeIf(e -> !e.draw(ice, now - e.start));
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

	/**
	 * Push &amp; Pull: a breaking wave rolling along the ground in front of you. The crest is an arch at the front that
	 * curls forward over a hollow, with a long, low trail stretching out behind. The front is curved (the sides lag
	 * behind) and the sides get lower and ragged towards the edges. It spreads from 3 to 5 wide (the same width the
	 * server hits, {@link PushPullAbility#halfWidthAt}). It runs over the terrain the way {@link SurgeFlow} works it out
	 * (the same as the server): down freely, smaller per block up, and a lane that gets too low stops, splashes back
	 * against the step and drains away. It splashes down at the end (no spray on top).
	 */
	private static final class Surge extends Effect {
		/** Trail length behind the crest, crest height, how far the lip curls out past the front, how far the sides lag. */
		private static final double LENGTH = 5.5, HEIGHT = 1.9, CURL = 0.6, SIDE_LAG = 1.2;
		/** Where along the body (0 = back, 1 = front) the crest is. */
		private static final double CREST = 0.85;
		/** How long it takes to sink away at the end, in seconds. */
		private static final double SINK = 0.35;
		private final Vec3 feet, dir;
		private final double range;
		private SurgeFlow flow;
		private boolean splashed;
		private final java.util.BitSet bounced = new java.util.BitSet();

		Surge(double start, Vec3 feet, Vec3 dir, double range) {
			super(start);
			this.feet = feet;
			this.dir = dir;
			this.range = range;
		}

		/** Height of the body at {@code k} (0 = back, 1 = front): a long thin trail rising to the crest, then a steep face. */
		private static double profile(double k) {
			if (k < CREST) return 0.08 + 0.92 * Math.pow(k / CREST, 2.2);
			return 1 - 0.4 * (k - CREST) / (1 - CREST);
		}

		@Override
		boolean draw(WaterVoxels v, double tau) {
			if (level == null) return false;
			if (flow == null) flow = SurgeFlow.compute(level, feet, dir, range);
			// The front moves at a steady speed, in step with the hits on the server (PushPullAbility.SPEED).
			double reach = range / PushPullAbility.SPEED;
			if (tau > reach + SINK) return false;
			double front = Math.max(1.2, range * Math.min(1, tau / reach));
			double fade = tau > reach ? 1 - (tau - reach) / SINK : 1;
			// It grows to full height over the first blocks, so it doesn't pop up at your feet.
			double grow = Math.min(1, 0.4 + front / 4);
			double sx = -dir.z, sz = dir.x;
			double hwMax = PushPullAbility.halfWidthAt(front, range);
			int frame = (int) Math.floor(tau * 12);

			// Lanes that stopped against a step: splash back once when the front gets there.
			for (int l = 0; l < flow.lanes(); l += 2) {
				if (!flow.blocked(l) || bounced.get(l) || front < flow.reach(l)) continue;
				double lat = flow.lateral(l);
				if (Math.abs(lat) > PushPullAbility.halfWidthAt(flow.reach(l), range)) continue;
				bounced.set(l);
				Vec3 at = flow.at(l, flow.reach(l)).add(0, 0.2, 0);
				splashBack(at, -dir.x, -dir.z, 2);
			}
			if (tau >= reach && !splashed) {
				splashed = true;
				for (double s = -hwMax; s <= hwMax; s += 0.5) {
					int l = flow.lane(s);
					if (flow.reach(l) < front - 0.5) continue;
					splash(flow.at(l, Math.min(front, flow.reach(l))).add(0, 0.3, 0), 2, 1.6);
				}
			}

			double back = Math.max(0.3, front - SIDE_LAG - LENGTH);
			double ahead = front + CURL;
			double[] xs = {feet.x + dir.x * back + sx * hwMax, feet.x + dir.x * back - sx * hwMax, feet.x + dir.x * ahead + sx * hwMax, feet.x + dir.x * ahead - sx * hwMax};
			double[] zs = {feet.z + dir.z * back + sz * hwMax, feet.z + dir.z * back - sz * hwMax, feet.z + dir.z * ahead + sz * hwMax, feet.z + dir.z * ahead - sz * hwMax};
			int x0 = WaterVoxels.cell(min(xs)), x1 = WaterVoxels.cell(max(xs));
			int z0 = WaterVoxels.cell(min(zs)), z1 = WaterVoxels.cell(max(zs));
			for (int ix = x0; ix <= x1; ix++) {
				for (int iz = z0; iz <= z1; iz++) {
					double rx = WaterVoxels.center(ix) - feet.x, rz = WaterVoxels.center(iz) - feet.z;
					double along = rx * dir.x + rz * dir.z, lat = rx * sx + rz * sz;
					if (along < 0.2) continue;
					double side = Math.abs(lat) / PushPullAbility.halfWidthAt(Math.min(along, front), range);
					if (side > 1) continue;
					// Ragged, foamy edges that change as it runs, instead of a clean cut.
					if (side > 0.8 && WaterVoxels.hash(ix, frame, iz, 41) < (side - 0.8) * 3) continue;
					int lane = flow.lane(lat);
					double laneFront = front - SIDE_LAG * side * side;
					double laneBack = laneFront - LENGTH;
					double laneReach = flow.reach(lane);
					boolean stopped = laneReach < laneFront;
					// A lane that stopped drains away as the rest of the wave moves on.
					double drain = stopped ? Math.max(0, 1 - (front - laneReach) / LENGTH) : 1;
					if (drain <= 0) continue;
					double end = Math.min(laneFront, laneReach);
					if (along < laneBack || along > end + (stopped ? 0 : CURL)) continue;
					double across = 0.35 + 0.65 * Math.sqrt(1 - side * side);
					double ripple = 0.88 + 0.12 * W * Math.sin(lat * 3 + tau * 10) * Math.cos(along * 2 - tau * 8);
					double sample = Math.min(along, laneReach);
					// The water's surface is worked out from the smoothed ground and size (the same around neighbouring
					// columns), and the water fills from the real ground of this column up to it. Going up a step the surface
					// rises and shrinks gradually, so the water over the step is just thinner: no spikes, no strips.
					double base = flow.smoothGroundAt(lat, sample);
					double scale = HEIGHT * flow.smoothSizeAt(lat, sample) * grow * fade * drain * across * ripple;
					int b = WaterVoxels.cell(base + 1.0E-3);
					int g = realGround(v, ix, iz, flow.groundAt(lane, sample));
					if (along <= end) {
						double h = scale * profile((along - laneBack) / (laneFront - laneBack));
						// Right past a step edge the smooth surface is still low: keep most of the wave's own thickness there.
						double top = Math.max(b * WaterLook.CUBE + h, g * WaterLook.CUBE + 0.75 * h);
						for (int y = g; y * WaterLook.CUBE < top; y++) v.addCell(ix, y, iz);
					} else {
						// The lip curling out past the front: only its upper part, over a hollow, thinner further out.
						double crest = scale * profile(CREST);
						double out = (along - laneFront) / CURL;
						double from = crest * (0.5 + 0.45 * out), to = crest * (1.02 - 0.12 * out);
						int lip = Math.max(b, g);
						for (int iy = (int) (from / WaterLook.CUBE); iy * WaterLook.CUBE < to; iy++) {
							v.addCell(ix, lip + iy, iz);
						}
					}
				}
			}
			return true;
		}

		/**
		 * The lowest free cell of a column, starting from the lane's ground: up onto a block that is really there (the
		 * lane may step up a little later than this column, crossing a block corner), or down into a dip.
		 */
		private static int realGround(WaterVoxels v, int ix, int iz, double laneGround) {
			int n = WaterLook.CELLS_PER_BLOCK;
			int y = WaterVoxels.cell(laneGround + 1.0E-3);
			for (int k = 0; k < 3 && v.solidCell(ix, y, iz); k++) y = (Math.floorDiv(y, n) + 1) * n;
			for (int k = 0; k < 4 && !v.solidCell(ix, y - 1, iz); k++) y = (Math.floorDiv(y - 1, n)) * n;
			return y;
		}

		private static double min(double[] a) {
			return Math.min(Math.min(a[0], a[1]), Math.min(a[2], a[3]));
		}

		private static double max(double[] a) {
			return Math.max(Math.max(a[0], a[1]), Math.max(a[2], a[3]));
		}
	}

	/**
	 * Freeze: a solid block of ice around a mob's legs (up to half its height), following it while it is frozen. In the
	 * last part it melts from the top down and drips. Not drawn around yourself in first person.
	 */
	private static final class Encase {
		private static final double MELT = 0.6;
		final double start;
		private final int entityId;
		private final double seconds;

		Encase(double start, int entityId, double seconds) {
			this.start = start;
			this.entityId = entityId;
			this.seconds = Math.max(0.3, seconds);
		}

		boolean draw(WaterVoxels ice, double tau) {
			if (tau > seconds || level == null) return false;
			Entity e = level.getEntity(entityId);
			if (e == null || e.isRemoved()) return false;
			net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
			if (e == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) return true;
			// A solid block of ice around the legs, up to about half the mob's height, a little wider than the mob.
			// It grows up from the ground at the start and melts from the top down at the end.
			double grow = ease(tau / 0.15), melt = WaterVoxels.clamp01((tau - (seconds - MELT)) / MELT);
			net.minecraft.world.phys.AABB box = e.getBoundingBox().move(e.getPosition(partial).subtract(e.position())).inflate(0.12, 0, 0.12);
			double fullHeight = Math.max(0.35, (box.maxY - box.minY) * 0.5);
			int x0 = WaterVoxels.cell(box.minX), x1 = WaterVoxels.cell(box.maxX);
			int y0 = WaterVoxels.cell(box.minY + 1.0E-3);
			int z0 = WaterVoxels.cell(box.minZ), z1 = WaterVoxels.cell(box.maxZ);
			int cells = (int) Math.round(fullHeight * WaterLook.CELLS_PER_BLOCK);
			for (int x = x0; x <= x1; x++) {
				for (int z = z0; z <= z1; z++) {
					// A slightly uneven top: each 2x2 column is up to 2 cells lower, lower still at the edges.
					double r = WaterVoxels.hash(Math.floorDiv(x - x0, 2), 0, Math.floorDiv(z - z0, 2), 29);
					boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
					double top = cells - r * 2 - (edge ? 1 : 0);
					// Melting lowers the top unevenly.
					top = top * grow - melt * (cells + 2) * (0.7 + 0.6 * r);
					int topCell = y0 + (int) Math.floor(top);
					if (topCell < y0) continue;
					for (int y = y0; y <= topCell; y++) ice.addCell(x, y, z);
					if (melt > 0 && RANDOM.nextDouble() < 0.004) {
						dripAt(new Vec3(WaterVoxels.center(x), WaterVoxels.center(topCell), WaterVoxels.center(z)));
					}
				}
			}
			return true;
		}
	}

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

	/**
	 * Water rising out of its source in a short spout before an attack starts there (straight from the source).
	 * The top grows up to the start point, then the column drains down into it.
	 */
	private static final class Rise extends Effect {
		private final Vec3 from, to;
		private final double seconds;

		Rise(double start, Vec3 from, Vec3 to, double seconds) {
			super(start);
			this.from = from;
			this.to = to;
			this.seconds = seconds > 0 ? seconds : 0.2;
		}

		@Override
		boolean draw(WaterVoxels v, double tau) {
			if (tau > seconds + 0.25) return false;
			double k = ease(tau / seconds), drain = tau > seconds ? ease((tau - seconds) / 0.25) : 0;
			double[] a = {from.x, from.y, from.z};
			double[] b = {from.x + (to.x - from.x) * k, from.y + (to.y - from.y) * k, from.z + (to.z - from.z) * k};
			v.tube(u -> new double[]{a[0] + (b[0] - a[0]) * u, a[1] + (b[1] - a[1]) * u, a[2] + (b[2] - a[2]) * u}, drain, 1,
					u -> WaterLook.PULL_TUBE_RADIUS * (1 + 0.3 * W * Math.sin(10 * u - 12 * tau)));
			if (drain < 1) v.sphere(b[0], b[1], b[2], 0.3 * k * (1 - drain), W, start + tau);
			return true;
		}
	}

	/** One loose cube with gravity. Stops on solid ground and disappears after a moment. */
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
