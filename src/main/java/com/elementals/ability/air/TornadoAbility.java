package com.elementals.ability.air;

import com.elementals.ability.BendKey;
import com.elementals.ability.water.WaterFx;
import com.elementals.bending.AbilityLevels;
import com.elementals.entity.TornadoEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Tornado: a small tornado forms in front of you and follows your crosshair along the ground (no holding click).
 * Mobs it touches are picked up, spun and flung out: 1 heart. At level 1 it lasts 6 seconds and is 4 blocks high; at
 * level 50 it lasts 12 seconds and is 4 times as big. Book ability. See docs/Bending Styles/Air/Air Abilities/Tornado.md.
 */
public final class TornadoAbility extends AirAbility {
	/** At level 1: life (ticks) and height. At level 50: twice the life and 4 times the size. */
	private static final int LIFE_TICKS = 6 * 20;
	private static final float HEIGHT = 4, DAMAGE = 1; // damage halved 2026-12-11
	private static final double MAX_LIFE = 2, MAX_SCALE = 4;

	public TornadoAbility() {
		super("tornado", 40, List.of(BendKey.THIRD, BendKey.SECOND, BendKey.FIRST, BendKey.SECOND), true);
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength) {
		double k = AbilityLevels.curve(level(player));
		double scale = (1 + (MAX_SCALE - 1) * k) * Math.max(strength, 0.5);
		int life = (int) (LIFE_TICKS * (1 + (MAX_LIFE - 1) * k) * strength);
		// A bigger tornado forms a little further out, so it doesn't swallow you.
		Vec3 start = player.position().add(WaterFx.flat(direction, player).scale(1.5 + TornadoEntity.TOP_RADIUS * scale * 0.6));
		TornadoEntity.spawn(player, this, start, life, (float) (HEIGHT * scale), (float) scale,
				(float) (DAMAGE * strength * power(player)), TornadoEntity.MAX_DISTANCE * size(player));
		AirFx.ring(player.level(), start.add(0, 0.2, 0), (float) (1.5 * scale));
	}
}
