package com.elementals.client.water;

import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Less detail far from the camera, so many benders at once (players or NPCs) cost less:
 * <ul>
 *     <li>loose bits (flames, billows, wisps, drops, pieces) are spawned fewer the farther away they start
 *     ({@link #keep}): all within {@link #NEAR} blocks, down to {@link #MIN_DETAIL} of them at {@link #FAR};</li>
 *     <li>rolling billows of fire farther than {@link #NEAR} are built from 2 by 2 by 2 blocks of cubes
 *     ({@link #coarse}): 8 times less to work out, and their faces merge into bigger quads.</li>
 * </ul>
 * See docs/Tech/Water Rendering.md "Performance".
 */
public final class VoxelLod {
	static final double NEAR = 24, FAR = 64, MIN_DETAIL = 0.3;
	private static final RandomSource RANDOM = RandomSource.create();
	/** The camera of the last frame. */
	private static Vec3 camera = Vec3.ZERO;

	private VoxelLod() {
	}

	static void frame(Vec3 cam) {
		camera = cam;
	}

	/** How much detail at a spot: 1 near the camera, down to {@link #MIN_DETAIL} far away. */
	static double detail(double x, double y, double z) {
		double d = Math.sqrt(camera.distanceToSqr(x, y, z));
		if (d <= NEAR) return 1;
		if (d >= FAR) return MIN_DETAIL;
		return 1 - (1 - MIN_DETAIL) * (d - NEAR) / (FAR - NEAR);
	}

	/** True if a loose bit starting here is kept (at random, by {@link #detail}). */
	static boolean keep(double x, double y, double z) {
		double detail = detail(x, y, z);
		return detail >= 1 || RANDOM.nextDouble() < detail;
	}

	/** True if a shape here is built from 2 by 2 by 2 blocks of cubes. */
	static boolean coarse(double x, double y, double z) {
		return camera.distanceToSqr(x, y, z) > NEAR * NEAR;
	}
}
