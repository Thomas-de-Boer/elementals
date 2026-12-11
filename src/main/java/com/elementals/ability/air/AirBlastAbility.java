package com.elementals.ability.air;

import com.elementals.ability.BendKey;
import com.elementals.ability.PendingCasts;
import com.elementals.ability.water.WaterFx;
import com.elementals.bending.AbilityLevels;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

/**
 * Air Blast: a fast gust from your hands at the crosshair, 10 blocks at level 1 up to 16 at level 50, hitting anything
 * within 0.5 to 1 block of its path. The first mob it hits takes 1 heart and a
 * strong knockback. A wall in the way stops it. Starter ability. See docs/Bending Styles/Air Abilities/Air Blast.md.
 */
public final class AirBlastAbility extends AirAbility {
	private static final double RANGE = 16;
	/** How close to its path it hits: 0.5 blocks at level 1, 1 at level 50. */
	private static final double MIN_WIDTH = 0.5, MAX_WIDTH = 1.0;
	private static final float DAMAGE = 1f; // halved 2026-12-11
	/** Knockback away from you, and a little up (suggested). */
	private static final double PUSH = 1.6, LIFT = 0.35;
	/** Blocks per second the gust travels. */
	private static final double SPEED = 40;

	public AirBlastAbility() {
		super("air_blast", 15, List.of(BendKey.SECOND, BendKey.FIRST), false);
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength) {
		ServerLevel level = player.level();
		double range = RANGE * size(player) * (strength < 1 ? 0.75 : 1);
		Vec3 eye = player.getEyePosition();
		double width = MIN_WIDTH + (MAX_WIDTH - MIN_WIDTH) * AbilityLevels.curve(level(player));
		Optional<LivingEntity> target = WaterFx.firstEntity(player, eye, direction, range, width);
		Vec3 end = target.map(e -> e.getBoundingBox().getCenter())
				.orElseGet(() -> WaterFx.blockHit(player, eye, eye.add(direction.scale(range))));
		Vec3 from = hands(player);
		int ticks = (int) Math.round(from.distanceTo(end) / SPEED * 20);
		AirFx.ball(level, from, end, Math.max(ticks, 2) / 20f);
		double power = power(player);
		PendingCasts.schedule(player, ticks, p -> {
			// The ball bursts where it ends (drawn by the client), hit or not.
			if (target.isEmpty()) return;
			LivingEntity e = target.get();
			if (!e.isAlive() || e.level() != level) return;
			e.hurtServer(level, p.damageSources().playerAttack(p), (float) (DAMAGE * strength * power));
			Vec3 away = WaterFx.flat(direction, p);
			double push = PUSH * strength * power;
			e.push(away.x * push, LIFT * strength, away.z * push);
			com.elementals.air.Motion.sync(e);
			AbilityLevels.hit(p, this);
		});
	}
}
