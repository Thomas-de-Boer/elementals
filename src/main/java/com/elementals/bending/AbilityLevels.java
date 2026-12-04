package com.elementals.bending;

import com.elementals.ability.Abilities;
import com.elementals.ability.Ability;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Ability levels: every ability has its own level (1-50) from its XP. Correct casts give XP (more on a hit), and the
 * other abilities of the same style get a part of it. Low levels are really weak, get better quickly, then slower.
 * Your bender level is the average of your best 5 ability levels of your style. All numbers are suggested starting
 * values. See docs/Mechanics/Ability Levels.md.
 */
public final class AbilityLevels {
	public static final int MAX_LEVEL = BendingLevels.MAX_LEVEL;
	/** XP for a correct cast, and the extra when it hits something (once per cast). */
	public static final int CAST_XP = 10;
	public static final int HIT_XP = 5;
	/** The part of the XP the other abilities of the same style get. */
	public static final double SPILLOVER = 0.2;
	/** How many abilities count for the bender level. */
	private static final int BEST = 5;

	/** Total XP needed to reach each level (index = level). */
	private static final int[] TOTAL = new int[MAX_LEVEL + 1];

	static {
		int total = 0;
		TOTAL[1] = 0;
		for (int l = 1; l < MAX_LEVEL; l++) {
			total += xpToNext(l);
			TOTAL[l + 1] = total;
		}
	}

	/** Per player: the ability of the last correct cast, which can still get its hit bonus. */
	private static final Map<UUID, Identifier> HIT_PENDING = new HashMap<>();

	private AbilityLevels() {
	}

	/** XP from {@code level} to the next level: 10 + 2 x level^1.5. */
	public static int xpToNext(int level) {
		return (int) Math.round(10 + 2 * Math.pow(level, 1.5));
	}

	/** Total XP needed to reach {@code level}. */
	public static int xpFor(int level) {
		return TOTAL[Math.max(1, Math.min(MAX_LEVEL, level))];
	}

	/** The level for an amount of XP. */
	public static int level(int xp) {
		int level = 1;
		while (level < MAX_LEVEL && xp >= TOTAL[level + 1]) level++;
		return level;
	}

	/** 0 at level 0, 1 at level 50: fast at first, then slower. */
	public static double curve(int level) {
		return 1 - Math.pow(1 - Math.max(0, Math.min(MAX_LEVEL, level)) / (double) MAX_LEVEL, 2.2);
	}

	/** Damage and strength factor: about 37% at level 1, 100% at 50. */
	public static double power(int level) {
		return 0.35 + 0.65 * curve(level);
	}

	/** Range and size factor: about 61% at level 1, 100% at 50. */
	public static double size(int level) {
		return 0.6 + 0.4 * curve(level);
	}

	/** Chance that a water ability's water circles you: 0 at level 25, 1 at level 30. */
	public static double circleChance(int level) {
		return Math.max(0, Math.min(1, (level - 25) / 5.0));
	}

	/**
	 * The id an ability's XP is kept under: Ice Wall shares the Water Wall's level (the same water).
	 */
	public static Identifier levelKey(Identifier ability) {
		return ability.equals(Abilities.ICE_WALL.id()) ? Abilities.WATER_WALL.id() : ability;
	}

	/** The abilities of your style you know (starters, and book abilities once learned). */
	public static List<Ability> known(BendingData data) {
		List<Ability> list = new ArrayList<>();
		if (data.style().isEmpty()) return list;
		for (Ability a : Abilities.all()) {
			if (a.style() == data.style().get() && (!a.requiresLearning() || data.learnedSkills().contains(a.id()))) list.add(a);
		}
		return list;
	}

	/** The average of your best 5 ability levels of your style; missing ones count as level 1. */
	public static int benderLevel(BendingData data) {
		List<Integer> levels = new ArrayList<>();
		Set<Identifier> seen = new HashSet<>();
		for (Ability a : known(data)) {
			// Abilities sharing a level (Water Wall and Ice Wall) count once.
			if (seen.add(levelKey(a.id()))) levels.add(data.abilityLevel(a.id()));
		}
		levels.sort((a, b) -> b - a);
		int sum = 0;
		for (int i = 0; i < BEST; i++) sum += i < levels.size() ? levels.get(i) : 1;
		return BendingLevels.clamp((int) Math.round(sum / (double) BEST));
	}

	/** A correct cast: XP for the ability (the others of the style get a part), and it can get a hit bonus once. */
	public static void cast(ServerPlayer player, Ability ability) {
		HIT_PENDING.put(player.getUUID(), ability.id());
		reward(player, ability, CAST_XP);
	}

	/** The ability of the player's last correct cast hit something: the hit bonus, once per cast. */
	public static void hit(ServerPlayer player, Ability ability) {
		if (!ability.id().equals(HIT_PENDING.get(player.getUUID()))) return;
		HIT_PENDING.remove(player.getUUID());
		reward(player, ability, HIT_XP);
	}

	/** Gives {@code xp} to {@code ability} and 20% of it to the other abilities of the same style the player knows. */
	public static void reward(ServerPlayer player, Ability ability, int xp) {
		BendingData data = BendingAttachments.get(player);
		int before = data.abilityLevel(ability.id());
		data = data.withXp(ability.id(), data.xp(ability.id()) + xp);
		int spill = (int) Math.max(1, Math.round(xp * SPILLOVER));
		Set<Identifier> given = new HashSet<>();
		given.add(levelKey(ability.id()));
		for (Ability other : known(data)) {
			if (given.add(levelKey(other.id()))) data = data.withXp(other.id(), data.xp(other.id()) + spill);
		}
		BendingAttachments.set(player, data);
		int after = data.abilityLevel(ability.id());
		if (after > before) {
			player.sendOverlayMessage(Component.translatable("message.elementals.ability_level_up", ability.displayName(), after));
		}
	}

	/** Sets an ability to the start of a level (debug command). */
	public static void setLevel(ServerPlayer player, Ability ability, int level) {
		BendingAttachments.set(player, BendingAttachments.get(player).withXp(ability.id(), xpFor(level)));
	}
}
