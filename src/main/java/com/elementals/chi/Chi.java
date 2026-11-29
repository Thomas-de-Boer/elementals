package com.elementals.chi;

import com.elementals.bending.BendingAttachments;
import com.elementals.bending.BendingLevels;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Chi rules. See docs/Mechanics/Chi.md. */
public final class Chi {
	/** Max chi at level 1. */
	public static final int BASE_MAX = 500;
	/** Extra max chi per level above 1 (990 at level 50). */
	public static final int MAX_PER_LEVEL = 10;
	/** Ticks to go from empty to full at the base rate (2 minutes). */
	public static final int TICKS_EMPTY_TO_FULL = 2 * 60 * 20;
	/** Regen multiplier while meditating (crouching and standing still). */
	public static final float MEDITATE_MULTIPLIER = 3f;
	/** Fraction of max chi gained per hunger point of eaten food. */
	public static final float EAT_FRACTION_PER_HUNGER = 0.01f;

	private Chi() {
	}

	public static int max(int level) {
		return BASE_MAX + MAX_PER_LEVEL * (BendingLevels.clamp(level) - BendingLevels.MIN_LEVEL);
	}

	public static int max(Player player) {
		return max(BendingAttachments.get(player).level());
	}

	/** Current chi, clamped to the max. Works on client and server (the data is synced). */
	public static float get(Player player) {
		ChiData data = player.getAttached(BendingAttachments.CHI);
		float current = data != null ? data.current() : Float.MAX_VALUE;
		return Math.min(current, max(player));
	}

	public static void set(ServerPlayer player, float value) {
		float clamped = Math.max(0, Math.min(value, max(player)));
		ChiData old = player.getAttached(BendingAttachments.CHI);
		if (old == null || old.current() != clamped) {
			player.setAttached(BendingAttachments.CHI, new ChiData(clamped));
		}
	}

	public static void add(ServerPlayer player, float amount) {
		set(player, get(player) + amount);
	}

	public static void fill(ServerPlayer player) {
		set(player, max(player));
	}

	/** Debug (/elementals chi infinite): players whose chi is never used up. Not saved. */
	private static final Set<UUID> INFINITE = new HashSet<>();

	/** Turns free chi on or off for the player. Returns true if it is now on. */
	public static boolean toggleInfinite(ServerPlayer player) {
		if (INFINITE.remove(player.getUUID())) return false;
		INFINITE.add(player.getUUID());
		return true;
	}

	/** Uses chi if there is enough. Returns false (and uses nothing) if not. */
	public static boolean tryUse(ServerPlayer player, float amount) {
		if (INFINITE.contains(player.getUUID())) return true;
		float current = get(player);
		if (current < amount) return false;
		set(player, current - amount);
		return true;
	}

	/** Called when a player eats food: 1% of max chi per hunger point. */
	public static void onEat(ServerPlayer player, int nutrition) {
		add(player, max(player) * EAT_FRACTION_PER_HUNGER * nutrition);
	}
}
