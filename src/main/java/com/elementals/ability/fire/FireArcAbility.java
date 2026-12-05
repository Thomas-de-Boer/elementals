package com.elementals.ability.fire;

import com.elementals.ability.BendKey;
import com.elementals.ability.PendingCasts;
import com.elementals.ability.water.WaterFx;
import com.elementals.air.Motion;
import com.elementals.bending.AbilityLevels;
import com.elementals.entity.AttackBlocker;
import com.elementals.fire.GroundFlames;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Fire Arc: a sweeping kick sends a flat arc of fire in front of you, 120 degrees, 4 blocks at level 1 up to 6 at
 * level 50. Every mob in it takes 1.5 hearts and catches fire, and it leaves a line of ground flames along the arc.
 * The part that hits a wall stops. Starter ability. See docs/Bending Styles/Fire/Fire Abilities/Fire Arc.md.
 */
public final class FireArcAbility extends FireAbility {
	private static final double MIN_RANGE = 4, MAX_RANGE = 6, HALF_ANGLE = Math.toRadians(60), SPEED = 18;
	private static final float DAMAGE = 3, BURN_SECONDS = 3;

	public FireArcAbility() {
		super("fire_arc", 20, List.of(BendKey.THIRD, BendKey.FIRST, BendKey.THIRD), false);
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength) {
		ServerLevel level = player.level();
		double fire = fire(player);
		double range = byLevel(player, MIN_RANGE, MAX_RANGE) * fire * (strength < 1 ? 0.7 : 1);
		Vec3 dir = WaterFx.flat(direction, player);
		Vec3 hips = player.position().add(0, 0.8, 0);
		float damage = (float) (DAMAGE * strength * power(player) * fire);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(range + 1, 2, range + 1),
				e -> e != player && e.isAlive() && !e.isSpectator())) {
			Vec3 c = e.getBoundingBox().getCenter();
			Vec3 rel = new Vec3(c.x - hips.x, 0, c.z - hips.z);
			double dist = rel.length() - e.getBbWidth() / 2;
			if (dist > range || Math.abs(c.y - hips.y) > 1.8 || rel.lengthSqr() < 1.0E-4) continue;
			if (Math.acos(Math.clamp(rel.normalize().dot(dir), -1, 1)) > HALF_ANGLE) continue;
			// The part of the arc that hits a wall (or a block) stops.
			if (level.clip(new ClipContext(hips, c, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() != HitResult.Type.MISS) continue;
			if (AttackBlocker.frontHit(level, hips, c).isPresent()) continue;
			int delay = (int) Math.round(Math.max(0, dist) / SPEED * 20);
			PendingCasts.schedule(player, delay, p -> {
				if (!e.isAlive() || e.level() != level) return;
				e.hurtServer(level, p.damageSources().playerAttack(p), damage);
				e.igniteForSeconds(BURN_SECONDS * strength);
				Vec3 away = rel.normalize();
				e.push(away.x * 0.3, 0.15, away.z * 0.3);
				Motion.sync(e);
				AbilityLevels.hit(p, this);
			});
		}
		// Ground flames along the arc, and the wall hits (steam on water, a big hit on ice).
		for (int i = -2; i <= 2; i++) {
			double a = HALF_ANGLE * i / 2.5;
			Vec3 d = new Vec3(dir.x * Math.cos(a) - dir.z * Math.sin(a), 0, dir.x * Math.sin(a) + dir.z * Math.cos(a));
			Vec3 tip = hips.add(d.scale(range * 0.85));
			if (FireFx.hitWall(level, hips, tip).isPresent()) continue;
			if (level.clip(new ClipContext(hips, tip, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() != HitResult.Type.MISS) continue;
			GroundFlames.light(level, GroundFlames.ground(level, tip), 0.7);
		}
		FireFx.arc(level, hips, dir, (float) range);
	}
}
