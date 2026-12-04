package com.elementals.ability.air;

import com.elementals.ability.BendKey;
import com.elementals.entity.TornadoShieldEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Tornado Shield: a tornado spins up around you while you hold left click (5 chi per second, 20 seconds at most).
 * Projectiles and mobs caught in it spin up to the top and are flung out. Book ability.
 * See docs/Bending Styles/Air Abilities/Tornado Shield.md.
 */
public final class TornadoShieldAbility extends AirAbility {
	public TornadoShieldAbility() {
		super("tornado_shield", 35, List.of(BendKey.THIRD, BendKey.FIRST, BendKey.SECOND, BendKey.FIRST), true);
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength) {
		// A random direction (a failure) doesn't change a shield around you.
		TornadoShieldEntity.raise(player, (int) (TornadoShieldEntity.MAX_HOLD_TICKS * strength));
		AirFx.ring(player.level(), player.position().add(0, 0.2, 0), 2.5f);
	}
}
