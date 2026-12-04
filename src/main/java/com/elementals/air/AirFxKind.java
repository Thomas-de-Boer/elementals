package com.elementals.air;

/**
 * Short air effects the server asks nearby clients to play, drawn as faint voxel wisps that fade quickly.
 * See docs/Bending Styles/Air Abilities.md "Shared look".
 */
public enum AirFxKind {
	/** A gust streaking from {@code from} to {@code to} in {@code extra} seconds (Air Blast, Air Suction, staff hits). */
	STREAK,
	/** A slicing arc: {@code from} = the eye, {@code to} = the direction (unit), {@code extra} = range. */
	SWIPE,
	/** A ring of air bursting out flat around {@code from}, {@code extra} = radius (Air Jump, the spill). */
	RING,
	/** A small puff of wisps at {@code from}, {@code extra} = how many. */
	PUFF
}
