package com.elementals.earth;

/**
 * Short earth effects the server asks nearby clients to play, drawn as rock cubes with a block's texture.
 * See docs/Bending Styles/Earth Abilities.md "Shared look".
 */
public enum EarthFxKind {
	/** Pieces scraped off the ground flying to where they are used: {@code from} = source, {@code to} = target, {@code extra} = travel time in seconds. */
	GATHER,
	/** A rubble burst: pieces burst up around {@code from} and fall, {@code extra} = radius. */
	BURST,
	/** A few pieces falling at {@code from}, {@code extra} = how many. */
	CRUMBLE,
	/** Shockwave: rows of pieces jumping up along the ground. {@code from} = feet, {@code to} = direction (unit), {@code extra} = range. */
	SHOCKWAVE,
	/** A rock breaking: pieces bouncing away from {@code from}, {@code extra} = how many. */
	BREAK
}
