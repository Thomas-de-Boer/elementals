package com.elementals.water;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * How a spill wave runs over the terrain. Worked out once per wave from the blocks around it, the same way on the
 * server (for slowness) and the client (for drawing). Rays go out from the start in small steps:
 * <ul>
 *     <li>the water flows down slopes and steps but never up: a solid block at the water level stops the ray
 *     and the water splashes back against it ({@link Bounce});</li>
 *     <li>where it drops a block or more it pours over the edge ({@link Fall});</li>
 *     <li>it speeds up going down and slows down as it spreads on flat ground, so the ring isn't a perfect circle;</li>
 *     <li>water that ran down into a dip and then got stuck pools there ({@link Pool}).</li>
 * </ul>
 * Times are in ticks since the wave started. See docs/Bending Styles/Water Abilities.md (Wrong sequences).
 */
public final class SpillFlow {
	public static final int RAYS = 192;
	public static final double STEP = 0.25;
	/** Speed on flat ground near the start, in blocks per tick (3.5 blocks per second). */
	public static final double BASE_SPEED = 3.5 / 20;
	/** How far down the water looks for a floor at each step. */
	private static final int MAX_DROP = 4;
	public static final double POOL_RADIUS = 0.7;
	public static final double POOL_HEIGHT = 0.375;

	/** A puddle where the water got stuck, reached at {@code arrival}. */
	public record Pool(double x, double y, double z, double arrival) {
	}

	/** Water pouring over an edge at (x, z) from {@code fromY} down to {@code toY}, starting at {@code arrival}. */
	public record Fall(double x, double z, double fromY, double toY, double arrival) {
		/** Ticks the water takes to fall down. */
		public double fallTicks() {
			return Math.sqrt(2 * (fromY - toY) / 0.08);
		}
	}

	/** Water hitting a block at (x, y, z) while moving in direction (dx, dz), at {@code arrival}. */
	public record Bounce(double x, double y, double z, double dx, double dz, double arrival) {
	}

	private final double cx, cz;
	private final double maxRadius;
	/** Water level (floor height) and arrival time per ray and step. */
	private final double[][] levels;
	private final double[][] arrivals;
	/** The last step each ray reaches. */
	private final int[] lastStep;
	private final double endTick;
	private final List<Pool> pools;
	private final List<Fall> falls;
	private final List<Bounce> bounces;

	private SpillFlow(double cx, double cz, double maxRadius, double[][] levels, double[][] arrivals, int[] lastStep,
			List<Pool> pools, List<Fall> falls, List<Bounce> bounces) {
		this.cx = cx;
		this.cz = cz;
		this.maxRadius = maxRadius;
		this.levels = levels;
		this.arrivals = arrivals;
		this.lastStep = lastStep;
		this.pools = Collections.unmodifiableList(pools);
		this.falls = Collections.unmodifiableList(falls);
		this.bounces = Collections.unmodifiableList(bounces);
		double end = 0;
		for (int r = 0; r < RAYS; r++) end = Math.max(end, arrivals[r][lastStep[r]]);
		this.endTick = end;
	}

	public static SpillFlow compute(Level level, Vec3 start, double maxRadius) {
		int steps = (int) Math.round(maxRadius / STEP);
		double[][] levels = new double[RAYS][steps + 1];
		double[][] arrivals = new double[RAYS][steps + 1];
		int[] lastStep = new int[RAYS];
		List<Pool> pools = new ArrayList<>();
		List<Fall> falls = new ArrayList<>();
		List<Bounce> bounces = new ArrayList<>();
		double startLevel = Math.floor(start.y + 1.0E-3);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

		for (int r = 0; r < RAYS; r++) {
			double angle = 2 * Math.PI * r / RAYS;
			double dx = Math.cos(angle), dz = Math.sin(angle);
			double cur = startLevel, time = 0, momentum = 0;
			levels[r][0] = cur;
			int last = steps;
			boolean blocked = false;
			for (int i = 1; i <= steps; i++) {
				double x = start.x + dx * i * STEP, z = start.z + dz * i * STEP;
				int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
				int by = (int) Math.floor(cur + 1.0E-3);
				if (solid(level, pos.set(bx, by, bz))) {
					// A step up or a wall: this part of the wave stops and splashes back.
					last = i - 1;
					blocked = true;
					double lx = start.x + dx * last * STEP, lz = start.z + dz * last * STEP;
					if (cur >= startLevel - 0.01) bounces.add(new Bounce(lx, cur, lz, dx, dz, time));
					break;
				}
				// Flow down to the floor below (up to MAX_DROP blocks).
				int fy = by - 1;
				int k = 0;
				while (k < MAX_DROP && !solid(level, pos.set(bx, fy, bz))) {
					fy--;
					k++;
				}
				double next = solid(level, pos.set(bx, fy, bz)) ? fy + 1 : cur - MAX_DROP;
				double drop = cur - next;
				if (drop >= 1) falls.add(new Fall(x - dx * STEP * 0.5, z - dz * STEP * 0.5, cur, next, time));
				cur = next;
				// Faster after going down, slower as it spreads out on the flat.
				momentum = momentum * 0.85 + drop;
				double speed = BASE_SPEED * (0.7 + 0.3 * (1 - i * STEP / maxRadius)) * (1 + 0.35 * Math.min(momentum, 3));
				time += STEP / speed;
				levels[r][i] = cur;
				arrivals[r][i] = time;
			}
			lastStep[r] = last;
			if (blocked && cur < startLevel - 0.01) {
				double dist = last * STEP;
				double px = start.x + dx * dist, pz = start.z + dz * dist;
				boolean near = false;
				for (Pool p : pools) {
					if (Math.hypot(p.x - px, p.z - pz) < POOL_RADIUS && Math.abs(p.y - cur) < 0.5) near = true;
				}
				if (!near) pools.add(new Pool(px, cur, pz, arrivals[r][last]));
			}
		}
		return new SpillFlow(start.x, start.z, maxRadius, levels, arrivals, lastStep, pools, falls, bounces);
	}

	private static boolean solid(Level level, BlockPos pos) {
		return level.getBlockState(pos).isSolid();
	}

	/** The ray closest to the direction of (x, z) from the start. */
	public int ray(double x, double z) {
		double angle = Math.atan2(z - cz, x - cx);
		int r = (int) Math.round(angle / (2 * Math.PI) * RAYS);
		return Math.floorMod(r, RAYS);
	}

	/** The water level on ray {@code r} at distance {@code dist}, or NaN where the water doesn't get to. */
	public double levelAt(int r, double dist) {
		int step = (int) Math.round(dist / STEP);
		if (step < 0 || step > lastStep[r]) return Double.NaN;
		return levels[r][step];
	}

	/** The water level at (x, z), or NaN where the water doesn't get to. */
	public double levelAt(double x, double z) {
		return levelAt(ray(x, z), Math.hypot(x - cx, z - cz));
	}

	/** How far the wave front on ray {@code r} is at {@code age} ticks. Stays at its last step once it got there. */
	public double front(int r, double age) {
		double[] t = arrivals[r];
		int last = lastStep[r];
		if (age >= t[last]) return last * STEP;
		int i = 0;
		while (i < last && t[i + 1] <= age) i++;
		double span = t[i + 1] - t[i];
		return (i + (span <= 0 ? 0 : (age - t[i]) / span)) * STEP;
	}

	/** Ticks since the wave front on ray {@code r} stopped (negative while it is still moving). */
	public double stoppedFor(int r, double age) {
		return age - arrivals[r][lastStep[r]];
	}

	/** When the last part of the wave stops moving. */
	public double endTick() {
		return endTick;
	}

	public double maxRadius() {
		return maxRadius;
	}

	public List<Pool> pools() {
		return pools;
	}

	public List<Fall> falls() {
		return falls;
	}

	public List<Bounce> bounces() {
		return bounces;
	}
}
