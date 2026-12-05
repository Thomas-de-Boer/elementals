package com.elementals.ability.fire;

import com.elementals.ability.BendKey;
import com.elementals.entity.FireStreamEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Fire Stream: a flamethrower while you hold left click (6 chi per second): reach 4 blocks at level 1 up to 6 at
 * level 50, at most 4 seconds at level 1 up to 8 at level 50. Starter ability.
 * See docs/Bending Styles/Fire/Fire Abilities/Fire Stream.md.
 */
public final class FireStreamAbility extends FireAbility {
	private static final float DAMAGE = 1;

	public FireStreamAbility() {
		super("fire_stream", 20, List.of(BendKey.SECOND, BendKey.THIRD, BendKey.THIRD), false);
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength) {
		double fire = fire(player);
		float reach = (float) (byLevel(player, 4, 6) * fire * strength);
		int ticks = (int) (byLevel(player, 4, 8) * 20);
		FireStreamEntity.start(player, this, reach, ticks, (float) (DAMAGE * strength * power(player) * fire));
	}
}
