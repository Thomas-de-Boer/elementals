package com.elementals.water;

/**
 * What a water effect's moving end sticks to, so the water follows its bender while they move.
 * See docs/Tech/Water Rendering.md.
 */
public enum WaterFxAnchor {
	/** Doesn't follow anything. */
	NONE,
	/** The bender's bending point (a bit below their eyes, see {@link WaterSource#bendingPoint}). */
	BENDING_POINT,
	/** The middle of the bender's Water Wall, in front of their eyes. */
	WALL
}
