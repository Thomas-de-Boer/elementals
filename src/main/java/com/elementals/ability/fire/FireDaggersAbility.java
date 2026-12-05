package com.elementals.ability.fire;

import com.elementals.ability.BendKey;
import com.elementals.fire.FireDaggers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Fire Daggers: gives you 4 fire darts (2 for the weak version), shown as flame icons near the crosshair. Every left
 * click with nothing typed throws one. Book ability. See docs/Bending Styles/Fire/Fire Abilities/Fire Daggers.md.
 */
public final class FireDaggersAbility extends FireAbility {
	public FireDaggersAbility() {
		super("fire_daggers", 30, List.of(BendKey.SECOND, BendKey.THIRD, BendKey.SECOND, BendKey.FIRST), true);
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength) {
		FireDaggers.give(player, strength < 1 ? FireDaggers.DARTS / 2 : FireDaggers.DARTS, FireDaggers.damage(power(player), fire(player)));
		FireFx.sparks(player.level(), hands(player), 8);
	}
}
