package com.elementals.water;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * How a spill wave runs over the terrain. Worked out once per wave from the blocks around it, the same way on the
 * server (for slowness) and the client (for drawing). The water flows down slopes and steps but never up: a ray
 * stops where the block at its water level is solid. Water that ran down into a dip and then got stuck pools
 * there. See docs/Bending Styles/Water Abilities.md (Wrong sequences).
 */
public final class SpillFlow {
	public static final int RAYS = 96;
	public static final double STEP = 0.25;
	/** How far down the water looks for a floor at each step. */
	private static final int MAX_DROP = 4;
	public static final double POOL_RADIUS = 0.7;
	public static final double POOL_HEIGHT = 0.375;

	/** A puddle where the water got stuck. {@code distance} is how far from the start it is (when the wave reaches it). */
	public record Pool(double x, double y, double z, double distance) {
	}

	private final double cx, cz;
	private final int steps;
	/** Water level (floor height) per ray and step. */
	private final double[][] levels;
	/** The last step each ray reaches. */
	private final int[] lastStep;
	private final List<Pool> pools;

	private SpillFlow(double cx, double cz, int steps, double[][] levels, int[] lastStep, List<Pool> pools) {
		this.cx = cx;
		this.cz = cz;
		this.steps = steps;
		this.levels = levels;
		this.lastStep = lastStep;
		this.pools = pools;
	}

	public static SpillFlow compute(Level level, Vec3 start, double maxRadius) {
		int steps = (int) Math.round(maxRadius / STEP);
		double[][] levels = new double[RAYS][steps + 1];
		int[] lastStep = new int[RAYS];
		List<Pool> pools = new ArrayList<>();
		double startLevel = Math.floor(start.y + 1.0E-3);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

		for (int r = 0; r < RAYS; r++) {
			double angle = 2 * Math.PI * r / RAYS;
			double dx = Math.cos(angle), dz = Math.sin(angle);
			double cur = startLevel;
			levels[r][0] = cur;
			int last = steps;
			boolean blocked = false;
			for (int i = 1; i <= steps; i++) {
				int bx = (int) Math.floor(start.x + dx * i * STEP), bz = (int) Math.floor(start.z + dz * i * STEP);
				int by = (int) Math.floor(cur + 1.0E-3);
				if (solid(level, pos.set(bx, by, bz))) {
					// A step up or a wall: this part of the wave stops.
					last = i - 1;
					blocked = true;
					break;
				}
				// Flow down to the floor below (up to MAX_DROP blocks).
				int fy = by - 1;
				int k = 0;
				while (k < MAX_DROP && !solid(level, pos.set(bx, fy, bz))) {
					fy--;
					k++;
				}
				cur = solid(level, pos.set(bx, fy, bz)) ? fy + 1 : cur - MAX_DROP;
				levels[r][i] = cur;
			}
			lastStep[r] = last;
			if (blocked && cur < startLevel - 0.01) {
				double dist = last * STEP;
				double px = start.x + dx * dist, pz = start.z + dz * dist;
				boolean near = false;
				for (Pool p : pools) {
					if (Math.hypot(p.x - px, p.z - pz) < POOL_RADIUS && Math.abs(p.y - cur) < 0.5) near = true;
				}
				if (!near) pools.add(new Pool(px, cur, pz, dist));
			}
		}
		return new SpillFlow(start.x, start.z, steps, levels, lastStep, Collections.unmodifiableList(pools));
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

	/** The water level at (x, z), or NaN where the water doesn't get to. */
	public double levelAt(double x, double z) {
		int r = ray(x, z);
		int step = (int) Math.round(Math.hypot(x - cx, z - cz) / STEP);
		if (step > lastStep[r] || step > steps) return Double.NaN;
		return levels[r][step];
	}

	public List<Pool> pools() {
		return pools;
	}
}
