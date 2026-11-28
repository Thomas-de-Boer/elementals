package com.elementals.bending;

import net.minecraft.network.chat.Component;

/** Level range and level titles. See docs/Progression.md "Levels and mastery". */
public final class BendingLevels {
	public static final int MIN_LEVEL = 1;
	public static final int MAX_LEVEL = 50;

	private BendingLevels() {
	}

	public static int clamp(int level) {
		return Math.max(MIN_LEVEL, Math.min(MAX_LEVEL, level));
	}

	/** 1-10 Beginner, 11-20 Apprentice, 21-30 Skilled, 31-39 Expert, 40-50 Master. */
	public static String titleKey(int level) {
		String title;
		if (level <= 10) title = "beginner";
		else if (level <= 20) title = "apprentice";
		else if (level <= 30) title = "skilled";
		else if (level <= 39) title = "expert";
		else title = "master";
		return "bending_title.elementals." + title;
	}

	public static Component title(int level) {
		return Component.translatable(titleKey(level));
	}
}
