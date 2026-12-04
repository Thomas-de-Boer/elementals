package com.elementals.ability.air;

import com.elementals.ability.BendKey;
import com.elementals.ability.water.WaterFx;
import com.elementals.entity.TornadoEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Tornado: a small tornado forms in front of you and follows your crosshair along the ground for 6 seconds (no
 * holding click), 4 blocks high, up to 20 blocks from you. Mobs it touches are picked up, spun and flung out: 1 heart.
 * Book ability. See docs/Bending Styles/Air Abilities/Tornado.md.
 */
public final class TornadoAbility extends AirAbility {
	private static final int LIFE_TICKS = 6 * 20;
	private static final float HEIGHT = 4, DAMAGE = 2;

	public TornadoAbility() {
		super("tornado", 40, List.of(BendKey.THIRD, BendKey.SECOND, BendKey.FIRST, BendKey.SECOND), true);
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength) {
		double size = size(player);
		Vec3 start = player.position().add(WaterFx.flat(direction, player).scale(2));
		TornadoEntity.spawn(player, this, start, (int) (LIFE_TICKS * strength * size), (float) (HEIGHT * Math.max(strength, 0.5) * size),
				(float) (DAMAGE * strength * power(player)), TornadoEntity.MAX_DISTANCE * size);
		AirFx.ring(player.level(), start.add(0, 0.2, 0), 1.5f);
	}
}
