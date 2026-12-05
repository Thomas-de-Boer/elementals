package com.elementals.fire;

/**
 * Short fire effects the server asks nearby clients to play, drawn as flickering fire voxels (white-yellow core,
 * orange and red outside, grey smoke as they fade). See docs/Bending Styles/Fire/Fire Abilities.md "Shared look".
 */
public enum FireFxKind {
	/** Fire Blast: a ball of fire with a trail of sparks from {@code from} to {@code to} in {@code extra} seconds, bursting at the end. */
	BALL,
	/** A burst of flames at {@code from}, {@code extra} = radius. */
	BURST,
	/** Ground flames: a patch around {@code from}, radius {@code to.x}, for {@code extra} seconds. */
	FLAMES,
	/** Fire Arc: a sheet of fire sweeping out. {@code from} = the hips, {@code to} = direction (flat unit), {@code extra} = range. */
	ARC,
	/** Fire Jet: jets of fire from the feet of entity {@code a} for {@code extra} seconds. */
	JET,
	/** A puff of grey smoke at {@code from}, {@code extra} = how many. */
	SMOKE,
	/** A few sparks and smoke at {@code from}, {@code extra} = how many. */
	SPARKS,
	/** White steam where fire hits water, {@code from}, {@code extra} = how many. */
	STEAM,
	/** A fire dart: a thin fast streak from {@code from} to {@code to} in {@code extra} seconds. */
	DART,
	/** Fire Comet's explosion: a burst of fire outward and up, then smoke. {@code extra} = radius. */
	EXPLOSION
}
