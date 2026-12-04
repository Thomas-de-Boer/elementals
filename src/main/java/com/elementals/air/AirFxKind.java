package com.elementals.air;

/**
 * Short air effects the server asks nearby clients to play, drawn as voxel wisps: bright for attacks, faint for the
 * tornadoes. Where air passes low over the ground it kicks up dust. See docs/Bending Styles/Air/Air Abilities.md
 * "Shared look".
 */
public enum AirFxKind {
	/** A gust streaking from {@code from} to {@code to} in {@code extra} seconds (failures, staff hits). */
	STREAK,
	/** Air Swipe: a thick bright crescent sweeping out. {@code from} = the eye, {@code to} = the direction (unit), {@code extra} = range. */
	SWIPE,
	/** A ring of air bursting out flat around {@code from}, {@code extra} = radius (Air Jump, the spill). */
	RING,
	/** A small puff of wisps at {@code from}, {@code extra} = how many. */
	PUFF,
	/** Air Blast: a swirling ball of air with a trail, from {@code from} to {@code to} in {@code extra} seconds, bursting at the end. */
	BALL,
	/** An impact burst: a dense ring and puff of air at {@code from}, {@code extra} = radius. */
	BURST,
	/** Wind streaks trailing behind entity {@code a} for {@code extra} seconds (Air Jump). */
	TRAIL,
	/** Air Suction: a spiral stream from entity {@code b} (pulled) to entity {@code a}'s hands, with a ring around {@code b}, for {@code extra} seconds. */
	PULL
}
