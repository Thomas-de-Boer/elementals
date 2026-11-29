package com.elementals.client.water;

import com.elementals.water.WaterGrid;

/**
 * The look settings chosen in the look preview. Keep in sync with docs/Tech/Water Rendering.md (Look settings).
 * Two groups: "bent water" (whip, ball, wall, push/pull, spill wave) and "pull from source" (the stream to your hand).
 */
public final class WaterLook {
	/** Cells per block along each axis: 8 means cubes of 1/8 block (2 pixels). Set in the shared WaterGrid. */
	public static final int CELLS_PER_BLOCK = WaterGrid.CELLS_PER_BLOCK;
	public static final double CUBE = WaterGrid.CUBE;
	/** How opaque the water is (0.7 = 30% see-through). */
	public static final int ALPHA = Math.round(0.7f * 255);
	/** How much shapes ripple and wobble; 1 is normal. Set in the shared WaterGrid. */
	public static final double WOBBLE = WaterGrid.WOBBLE;

	/** Bent water: the Water Whip tube radius at the hand, in blocks (it gets thinner towards the tip). */
	public static final double BENT_TUBE_RADIUS = 0.5;
	/** Pull from source: the stream tube radius, in blocks. */
	public static final double PULL_TUBE_RADIUS = 0.25;

	/** Ice (the Ice Wall, ice chips): how opaque it is (0.85 = 15% see-through), on top of the ice texture's own see-through parts. */
	public static final int ICE_ALPHA = Math.round(0.85f * 255);
	/** Ice: ticks the freezing takes to spread from the middle of the wall to its edges. */
	public static final double ICE_FREEZE_TICKS = 4;

	private WaterLook() {
	}
}
