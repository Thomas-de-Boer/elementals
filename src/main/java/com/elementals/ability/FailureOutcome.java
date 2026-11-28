package com.elementals.ability;

import net.minecraft.util.RandomSource;

/**
 * What happens when a key sequence is done wrong. Chances are fixed and don't change with level.
 * See docs/Mechanics/Controls.md "Doing it wrong".
 */
public enum FailureOutcome {
	/** You hit yourself. */
	BACKFIRE(20, true),
	/** You completely miss. */
	MISS(10, true),
	/** The ability fires off in a random direction. */
	RANDOM_DIRECTION(10, true),
	/** The element goes wild around you. */
	SPILL(10, true),
	/** Nothing happens, but you still lose the chi. */
	FIZZLE(10, true),
	/** The ability works, but much weaker. */
	WEAK(10, true),
	/** Nothing happens and no chi is used. */
	NOTHING(30, false);

	private static final int TOTAL_WEIGHT;

	static {
		int total = 0;
		for (FailureOutcome outcome : values()) total += outcome.weight;
		TOTAL_WEIGHT = total;
	}

	/** Chance in percent. All weights add up to 100. */
	public final int weight;
	public final boolean usesChi;

	FailureOutcome(int weight, boolean usesChi) {
		this.weight = weight;
		this.usesChi = usesChi;
	}

	public static FailureOutcome roll(RandomSource random) {
		int roll = random.nextInt(TOTAL_WEIGHT);
		for (FailureOutcome outcome : values()) {
			roll -= outcome.weight;
			if (roll < 0) return outcome;
		}
		return NOTHING;
	}
}
