package com.elementals.client.water;

/**
 * The look settings chosen in the look preview. Keep in sync with docs/Tech/Water Rendering.md (Look settings).
 * Two groups: "bent water" (whip, ball, wall, push/pull, spill wave) and "pull from source" (the stream to your hand).
 */
public final class WaterLook {
	/** Cells per block along each axis: 8 means cubes of 1/8 block (2 pixels). */
	public static final int CELLS_PER_BLOCK = 8;
	public static final double CUBE = 1.0 / CELLS_PER_BLOCK;
	/** How opaque the water is (0.7 = 30% see-through). */
	public static final int ALPHA = Math.round(0.7f * 255);
	/** How much shapes ripple and wobble; 1 is normal. */
	public static final double WOBBLE = 1.0;

	/** Bent water: the Water Whip tube radius at the hand, in blocks (it gets thinner towards the tip). */
	public static final double BENT_TUBE_RADIUS = 0.5;
	/** Pull from source: the stream tube radius, in blocks. */
	public static final double PULL_TUBE_RADIUS = 0.25;

	private WaterLook() {
	}
}
