package com.elementals.water;

/**
 * Short bent-water effects the server asks nearby clients to play. The client draws them as water (or ice) cubes.
 * See docs/Tech/Water Rendering.md.
 */
public enum WaterFxKind {
	/** Water pulled from a source: {@code from} = source, {@code to} = where it goes, {@code extra} = travel time in seconds. */
	STREAM,
	/** Water Whip lash: {@code from} = hand, {@code to} = where it hits. */
	WHIP,
	/** Push &amp; Pull surge along the ground: {@code from} = feet, {@code to} = direction (unit), {@code extra} = range. */
	SURGE,
	/** Loose water cubes bursting out: {@code from} = where, {@code extra} = how many. */
	SPLASH,
	/** A few drops falling from the hand: {@code from} = hand. */
	DRIP,
	/** Loose ice cubes knocked off an Ice Wall: {@code from} = where, {@code extra} = how many. */
	ICE_CHIPS,
	/** Water rising out of its source before an attack starts there: {@code from} = source, {@code to} = top, {@code extra} = seconds. */
	RISE,
	/** A shell of ice around an entity: {@code follow} = the entity, {@code extra} = seconds. */
	ENCASE,
	/** A block of ice melting away: {@code from} = the block's lower corner. */
	MELT
}
