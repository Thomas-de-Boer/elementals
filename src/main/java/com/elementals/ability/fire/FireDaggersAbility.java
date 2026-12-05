package com.elementals.ability.fire;

import com.elementals.ability.BendKey;
import com.elementals.ability.PendingCasts;
import com.elementals.fire.FireDaggers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Fire Daggers: gives you 4 fire darts (2 for the weak version), shown as flame icons near the crosshair. The start:
 * a flick of the hand and a burst of sparks as the flames light up one after the other. Every left click with nothing
 * typed throws one. Book ability. See docs/Bending Styles/Fire/Fire Abilities/Fire Daggers.md.
 */
public final class FireDaggersAbility extends FireAbility {
	/** Ticks between two flames lighting up (the HUD icons light up at the same pace). */
	public static final int IGNITE_EVERY = 3;

	public FireDaggersAbility() {
		super("fire_daggers", 30, List.of(BendKey.SECOND, BendKey.THIRD, BendKey.SECOND, BendKey.FIRST), true);
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength) {
		int darts = strength < 1 ? FireDaggers.DARTS / 2 : FireDaggers.DARTS;
		FireDaggers.give(player, darts, FireDaggers.damage(power(player), fire(player)));
		// The flick of the hand, then a burst of sparks per flame as they light up one after the other.
		player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
		FireFx.sparks(player.level(), hands(player), 8);
		for (int i = 0; i < darts; i++) {
			int n = i;
			PendingCasts.schedule(player, i * IGNITE_EVERY, p -> FireFx.ignite(p.level(), hands(p), n));
		}
	}
}
