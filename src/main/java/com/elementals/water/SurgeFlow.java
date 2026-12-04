package com.elementals.water;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * How a Push &amp; Pull wave runs over the terrain, worked out once from the blocks, the same way on the server (hits,
 * puddles) and the client (drawing). The wave is cut into lanes side by side; each lane steps forward along the
 * ground:
 * <ul>
 *     <li>going down (up to 4 blocks) is free;</li>
 *     <li>every block up costs {@link #CLIMB_COST} of its size, but only above the highest it has been (dipping over a
 *     block corner and coming back up is free);</li>
 *     <li>when its size drops below {@link #STOP_SIZE} the lane stops there (and splashes back).</li>
 * </ul>
 * See docs/Bending Styles/Water Abilities/Push &amp; Pull.md.
 */
public final class SurgeFlow {
	public static final double STEP = 0.25;
	public static final double LANE = 0.25;
	/** Lanes cover this far to each side (the widest the wave gets). */
	public static final double MAX_HALF_WIDTH = 2.75;
	/** Size lost per block up, and the size below which a lane stops. */
	public static final double CLIMB_COST = 0.6;
	public static final double STOP_SIZE = 0.3;
	private static final int MAX_DROP = 4;
	private static final int MAX_CLIMB = 3;
	/** How far the drawing smooths: lanes and steps to each side (half a block sideways, 0.75 blocks along). */
	private static final int SMOOTH_LANES = 2, SMOOTH_STEPS = 3;

	private final Vec3 feet, dir, side;
	private final int lanes, steps;
	/** Ground top (world y) and size (0..1) per lane and step. */
	private final double[][] ground;
	private final double[][] size;
	/** The last step each lane reaches, and whether it stopped against a step up (it splashes back there). */
	private final int[] last;
	private final boolean[] blocked;
	/** Smoothed ground and size, for drawing (see {@link #smooth()}). */
	private double[][] smoothGround, smoothSize;

	private SurgeFlow(Vec3 feet, Vec3 dir, int lanes, int steps) {
		this.feet = feet;
		this.dir = dir;
		this.side = new Vec3(-dir.z, 0, dir.x);
		this.lanes = lanes;
		this.steps = steps;
		this.ground = new double[lanes][steps + 1];
		this.size = new double[lanes][steps + 1];
		this.last = new int[lanes];
		this.blocked = new boolean[lanes];
	}

	/** {@code dir} must be level and unit length. */
	public static SurgeFlow compute(Level level, Vec3 feet, Vec3 dir, double range) {
		int lanes = (int) Math.round(MAX_HALF_WIDTH * 2 / LANE) + 1;
		int steps = (int) Math.ceil(range / STEP);
		SurgeFlow flow = new SurgeFlow(feet, dir, lanes, steps);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		double startLevel = Math.floor(feet.y + 0.01);
		for (int l = 0; l < lanes; l++) {
			double lat = flow.lateral(l);
			double cur = startLevel, s = 1;
			// The highest this lane has been: climbing back up to it (after dipping over a block corner) is free.
			double peak = startLevel;
			flow.ground[l][0] = cur;
			flow.size[l][0] = s;
			int lastStep = steps;
			for (int i = 1; i <= steps; i++) {
				double d = i * STEP;
				int bx = (int) Math.floor(feet.x + dir.x * d + flow.side.x * lat);
				int bz = (int) Math.floor(feet.z + dir.z * d + flow.side.z * lat);
				int by = (int) Math.floor(cur + 0.01);
				if (solid(level, pos.set(bx, by, bz))) {
					// A step up: climb it, but it costs a lot of the wave.
					int rise = 0;
					while (rise < MAX_CLIMB && solid(level, pos.set(bx, by + rise, bz))) rise++;
					s -= CLIMB_COST * Math.max(0, cur + rise - peak);
					if (rise >= MAX_CLIMB || s < STOP_SIZE) {
						lastStep = i - 1;
						flow.blocked[l] = true;
						break;
					}
					cur += rise;
					peak = Math.max(peak, cur);
				} else {
					// Down to the floor (or stay level).
					int fy = by - 1, k = 0;
					while (k < MAX_DROP && !solid(level, pos.set(bx, fy, bz))) {
						fy--;
						k++;
					}
					if (solid(level, pos.set(bx, fy, bz))) cur = fy + 1;
				}
				flow.ground[l][i] = cur;
				flow.size[l][i] = s;
			}
			// Past where it stopped: the same ground and size (only used near the stop).
			for (int i = lastStep + 1; i <= steps; i++) {
				flow.ground[l][i] = flow.ground[l][lastStep];
				flow.size[l][i] = flow.size[l][lastStep];
			}
			flow.last[l] = lastStep;
		}
		flow.smooth();
		return flow;
	}

	/**
	 * Smoothed ground and size for drawing: averaged over nearby lanes and steps, so going up a step the water rises and
	 * shrinks gradually instead of jumping per lane. Past where a lane stopped it counts as size 0, so the wave tapers
	 * off there.
	 */
	private void smooth() {
		smoothGround = new double[lanes][steps + 1];
		smoothSize = new double[lanes][steps + 1];
		for (int l = 0; l < lanes; l++) {
			for (int i = 0; i <= steps; i++) {
				double g = 0, s = 0;
				int n = 0;
				for (int dl = -SMOOTH_LANES; dl <= SMOOTH_LANES; dl++) {
					int ll = Math.max(0, Math.min(lanes - 1, l + dl));
					for (int di = -SMOOTH_STEPS; di <= SMOOTH_STEPS; di++) {
						int ii = Math.max(0, Math.min(steps, i + di));
						g += ground[ll][ii];
						s += ii <= last[ll] ? size[ll][ii] : 0;
						n++;
					}
				}
				smoothGround[l][i] = g / n;
				smoothSize[l][i] = s / n;
			}
		}
	}

	/** Smoothed ground top (world y) at a sideways offset and distance, blended between lanes and steps (for drawing). */
	public double smoothGroundAt(double lateral, double along) {
		return blend(smoothGround, lateral, along);
	}

	/** Smoothed size (0..1) at a sideways offset and distance, blended between lanes and steps (for drawing). */
	public double smoothSizeAt(double lateral, double along) {
		return blend(smoothSize, lateral, along);
	}

	private double blend(double[][] a, double lateral, double along) {
		double fl = Math.max(0, Math.min(lanes - 1, (lateral + MAX_HALF_WIDTH) / LANE));
		double fi = Math.max(0, Math.min(steps, along / STEP));
		int l0 = (int) Math.floor(fl), i0 = (int) Math.floor(fi);
		int l1 = Math.min(lanes - 1, l0 + 1), i1 = Math.min(steps, i0 + 1);
		double tl = fl - l0, ti = fi - i0;
		double near = a[l0][i0] * (1 - ti) + a[l0][i1] * ti;
		double far = a[l1][i0] * (1 - ti) + a[l1][i1] * ti;
		return near * (1 - tl) + far * tl;
	}

	private static boolean solid(Level level, BlockPos pos) {
		return level.getBlockState(pos).isSolid();
	}

	public int lanes() {
		return lanes;
	}

	/** Sideways offset of a lane (negative is left). */
	public double lateral(int lane) {
		return -MAX_HALF_WIDTH + lane * LANE;
	}

	/** The lane at a sideways offset. */
	public int lane(double lateral) {
		return Math.max(0, Math.min(lanes - 1, (int) Math.round((lateral + MAX_HALF_WIDTH) / LANE)));
	}

	private int step(double along) {
		return Math.max(0, Math.min(steps, (int) Math.round(along / STEP)));
	}

	/** How far this lane gets, in blocks. */
	public double reach(int lane) {
		return last[lane] * STEP;
	}

	/** True if this lane stopped against a step up (it splashes back there). */
	public boolean blocked(int lane) {
		return blocked[lane];
	}

	/** Ground top (world y) under a lane at a distance. */
	public double groundAt(int lane, double along) {
		return ground[lane][step(along)];
	}

	/** Size (0..1) of a lane at a distance: smaller after climbing. */
	public double sizeAt(int lane, double along) {
		return size[lane][step(along)];
	}

	/** World position of a lane at a distance, on the ground. */
	public Vec3 at(int lane, double along) {
		double lat = lateral(lane);
		return new Vec3(feet.x + dir.x * along + side.x * lat, groundAt(lane, along), feet.z + dir.z * along + side.z * lat);
	}
}
