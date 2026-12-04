package com.elementals.ability.air;

import com.elementals.ability.BendKey;
import com.elementals.entity.TornadoShieldEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Tornado Shield: a tornado spins up around you while you hold left click (5 chi per second; at most 8 seconds
 * at level 1 and 20 at level 50, and twice as big at level 50).
 * Projectiles and mobs caught in it spin up to the top and are flung out. Book ability.
 * See docs/Bending Styles/Air Abilities/Tornado Shield.md.
 */
public final class TornadoShieldAbility extends AirAbility {
	private static final double MIN_SECONDS = 8, MAX_SECONDS = 20;

	public TornadoShieldAbility() {
		super("tornado_shield", 35, List.of(BendKey.THIRD, BendKey.FIRST, BendKey.SECOND, BendKey.FIRST), true);
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength) {
		// A random direction (a failure) doesn't change a shield around you.
		// 8 seconds and radius 2 at level 1; 20 seconds and twice the size at level 50.
		double k = com.elementals.bending.AbilityLevels.curve(level(player));
		int ticks = (int) ((MIN_SECONDS + (MAX_SECONDS - MIN_SECONDS) * k) * 20 * strength);
		TornadoShieldEntity.raise(player, ticks, (float) (1 + k));
		AirFx.ring(player.level(), player.position().add(0, 0.2, 0), 2.5f);
	}
}
