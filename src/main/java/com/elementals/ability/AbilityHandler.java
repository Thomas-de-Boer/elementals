package com.elementals.ability;

import com.elementals.bending.AbilityLevels;
import com.elementals.bending.BendingAttachments;
import com.elementals.chi.Chi;
import net.minecraft.network.chat.Component;
import com.elementals.bending.BendingData;
import net.minecraft.util.RandomSource;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Server side: finds the ability from the key sequence the client sent, and runs it. */
public final class AbilityHandler {
	private AbilityHandler() {
	}

	/** Which ability a typed sequence is, and whether it was typed right. */
	public record Match(Ability ability, boolean correct) {
	}

	/**
	 * The sequence decides the ability (there is no wheel): an exact match among the abilities you know in your style
	 * is that ability, done right. Anything else is a wrong try of the closest one (fewest keys different, random on a
	 * tie). The correct sequence of an ability you haven't learned counts as wrong too. Empty if you know nothing.
	 */
	public static Optional<Match> resolve(BendingData data, List<BendKey> keys, RandomSource random) {
		List<Ability> known = new ArrayList<>();
		for (Ability a : AbilityLevels.known(data)) if (a.hasSequence()) known.add(a);
		for (Ability a : known) if (a.sequence().equals(keys)) return Optional.of(new Match(a, true));
		List<Ability> closest = new ArrayList<>();
		int best = Integer.MAX_VALUE;
		for (Ability a : known) {
			int d = distance(a.sequence(), keys);
			if (d < best) {
				best = d;
				closest.clear();
			}
			if (d == best) closest.add(a);
		}
		if (closest.isEmpty()) return Optional.empty();
		return Optional.of(new Match(closest.get(random.nextInt(closest.size())), false));
	}

	/** Keys different: the positions that differ, plus the difference in length. */
	static int distance(List<BendKey> a, List<BendKey> b) {
		int d = Math.abs(a.size() - b.size());
		for (int i = 0; i < Math.min(a.size(), b.size()); i++) if (a.get(i) != b.get(i)) d++;
		return d;
	}

	public static void perform(ServerPlayer player, List<BendKey> keys) {
		if (!player.isAlive() || player.isSpectator()) return;
		if (keys.isEmpty() || keys.size() > Ability.MAX_SEQUENCE_LENGTH) return;
		// Bending anything makes your tornado disappear (one at a time; see docs/Bending Styles/Air/Air Abilities/Tornado.md).
		com.elementals.entity.TornadoEntity.dismiss(player);
		// No bending while gliding (see docs/Items/Glider Staff.md).
		if (player.isFallFlying()) {
			player.sendOverlayMessage(Component.translatable("message.elementals.no_bending_gliding"));
			return;
		}
		Optional<Match> match = resolve(BendingAttachments.get(player), keys, player.getRandom());
		if (match.isEmpty()) return;
		Ability ability = match.get().ability();

		// E.g. no water nearby: nothing happens and no chi is used. The ability tells the player why.
		if (!ability.canFire(player)) return;

		if (Chi.get(player) < ability.chiCost()) {
			player.sendOverlayMessage(Component.translatable("message.elementals.not_enough_chi"));
			return;
		}

		if (match.get().correct()) {
			useChi(player, ability);
			// A correct cast trains the ability (see docs/Mechanics/Ability Levels.md).
			AbilityLevels.cast(player, ability);
			ability.onSuccess(player);
			return;
		}

		FailureOutcome outcome = FailureOutcome.roll(player.getRandom());
		if (outcome.usesChi) useChi(player, ability);
		ability.runFailure(player, outcome);
		if (outcome == FailureOutcome.NOTHING) {
			player.sendOverlayMessage(Component.translatable("message.elementals.wrong_sequence"));
		}
	}

	/**
	 * Debug (/elementals fail): runs one wrong-sequence outcome of an ability, as if it had been rolled. Still needs
	 * what the ability needs (like water) and uses chi when the outcome does, but doesn't require enough chi.
	 * Returns false if the ability can't fire here (it tells the player why).
	 */
	public static boolean forceOutcome(ServerPlayer player, Ability ability, FailureOutcome outcome) {
		if (!player.isAlive() || player.isSpectator() || !ability.hasSequence() || !ability.canFire(player)) return false;
		if (outcome.usesChi) useChi(player, ability);
		ability.runFailure(player, outcome);
		return true;
	}

	/** Debug (/elementals cast): fires an ability as if its sequence was typed right. Needs water and chi like a real cast. */
	public static void forceSuccess(ServerPlayer player, Ability ability) {
		if (!player.isAlive() || player.isSpectator() || !ability.hasSequence() || !ability.canFire(player)) return;
		com.elementals.entity.TornadoEntity.dismiss(player);
		if (Chi.get(player) < ability.chiCost()) {
			player.sendOverlayMessage(Component.translatable("message.elementals.not_enough_chi"));
			return;
		}
		useChi(player, ability);
		AbilityLevels.cast(player, ability);
		ability.onSuccess(player);
	}

	private static void useChi(ServerPlayer player, Ability ability) {
		Chi.tryUse(player, ability.chiCost());
		ability.onChiUsed(player);
	}
}
