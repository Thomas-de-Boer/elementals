package com.elementals.water;

/**
 * Short bent-water effects the server asks nearby clients to play. The client draws them as water cubes.
 * See docs/Tech/Water Rendering.md.
 */
public enum WaterFxKind {
	/** Water pulled from a source to the hand: {@code from} = source, {@code to} = hand. */
	STREAM,
	/** Water Whip lash: {@code from} = hand, {@code to} = where it hits. */
	WHIP,
	/** Push &amp; Pull surge along the ground: {@code from} = feet, {@code to} = direction (unit), {@code extra} = range. */
	SURGE,
	/** Loose water cubes bursting out: {@code from} = where, {@code extra} = how many. */
	SPLASH,
	/** A few drops falling from the hand: {@code from} = hand. */
	DRIP
}
