package com.elementals.ability;

import com.elementals.Elementals;
import com.elementals.bending.AbilityLevels;
import com.elementals.bending.BendingAttachments;
import com.elementals.chi.Chi;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/** Server side: checks a key sequence the client sent and runs the ability. */
public final class AbilityHandler {
	private AbilityHandler() {
	}

	public static void perform(ServerPlayer player, Identifier abilityId, List<BendKey> keys) {
		if (!player.isAlive() || player.isSpectator()) return;

		Ability ability = Abilities.get(abilityId);
		if (ability == null || !ability.hasSequence() || !ability.isAvailableTo(BendingAttachments.get(player))) {
			Elementals.LOGGER.debug("{} tried unavailable ability {}", player.getName().getString(), abilityId);
			return;
		}
		if (keys.isEmpty() || keys.size() > Ability.MAX_SEQUENCE_LENGTH) return;

		// E.g. no water nearby: nothing happens and no chi is used. The ability tells the player why.
		if (!ability.canFire(player)) return;

		if (Chi.get(player) < ability.chiCost()) {
			player.sendOverlayMessage(Component.translatable("message.elementals.not_enough_chi"));
			return;
		}

		if (keys.equals(ability.sequence())) {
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
