package com.elementals.water;

/**
 * The grid all bent water and ice is built on, shared by client (drawing) and server (ice wall collision).
 * The look settings around it are in the client's WaterLook. See docs/Tech/Water Rendering.md (Look settings).
 */
public final class WaterGrid {
	/** Cells per block along each axis: 8 means cubes of 1/8 block (2 pixels). */
	public static final int CELLS_PER_BLOCK = 8;
	public static final double CUBE = 1.0 / CELLS_PER_BLOCK;
	/** How much shapes ripple and wobble; 1 is normal. Shared because a frozen wall keeps its ripples as its shape. */
	public static final double WOBBLE = 1.0;

	private WaterGrid() {
	}
}
