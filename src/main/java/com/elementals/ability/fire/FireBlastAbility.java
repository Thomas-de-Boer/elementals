package com.elementals.ability.fire;

import com.elementals.ability.BendKey;
import com.elementals.ability.PendingCasts;
import com.elementals.ability.water.WaterFx;
import com.elementals.bending.AbilityLevels;
import com.elementals.fire.GroundFlames;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

/**
 * Fire Blast: a punch throws a fast ball of fire at the crosshair, 12 blocks at level 1 up to 18 at level 50. The
 * first mob it hits takes 1.5 hearts and burns for 3 seconds; where it lands it leaves ground flames. Walls stop it
 * (Water Walls put it out, Ice Walls take a big hit). Starter ability. See docs/Bending Styles/Fire/Fire Abilities/Fire Blast.md.
 */
public final class FireBlastAbility extends FireAbility {
	private static final double MIN_RANGE = 12, MAX_RANGE = 18, SPEED = 30;
	private static final float DAMAGE = 3, BURN_SECONDS = 3;

	public FireBlastAbility() {
		super("fire_blast", 15, List.of(BendKey.FIRST, BendKey.FIRST), false);
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength) {
		ServerLevel level = player.level();
		double fire = fire(player);
		double range = byLevel(player, MIN_RANGE, MAX_RANGE) * fire;
		Vec3 eye = player.getEyePosition();
		Optional<LivingEntity> target = WaterFx.firstEntity(player, eye, direction, range, 0.4);
		Vec3 end = target.map(e -> e.getBoundingBox().getCenter())
				.orElseGet(() -> WaterFx.blockHit(player, eye, eye.add(direction.scale(range))));
		Vec3 from = hands(player);
		int ticks = Math.max(2, (int) Math.round(from.distanceTo(end) / SPEED * 20));
		FireFx.ball(level, from, end, ticks / 20f);
		float damage = (float) (DAMAGE * strength * power(player) * fire);
		PendingCasts.schedule(player, ticks, p -> {
			// A wall in the way stops it there.
			if (FireFx.hitWall(level, eye, end.add(direction.scale(0.3))).isPresent()) return;
			if (target.isPresent() && target.get().isAlive() && target.get().level() == level) {
				LivingEntity e = target.get();
				e.hurtServer(level, p.damageSources().playerAttack(p), damage);
				e.igniteForSeconds(BURN_SECONDS * strength);
				AbilityLevels.hit(p, this);
			}
			GroundFlames.light(level, GroundFlames.ground(level, end), 0.9);
		});
	}
}
