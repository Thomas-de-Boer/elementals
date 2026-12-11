package com.elementals.ability.air;

import com.elementals.ability.BendKey;
import com.elementals.ability.PendingCasts;
import com.elementals.ability.water.WaterFx;
import com.elementals.bending.AbilityLevels;
import com.elementals.entity.AttackBlocker;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Air Swipe: a slicing arc of air sweeps sideways in front of you, 90 degrees wide, 3.5 blocks far at level 1 and 6 at
 * level 50. Every mob in it
 * takes 1.5 hearts and a light knockback. The part of the arc that hits a wall (or a block) stops; the rest goes on
 * past it. Starter ability. See docs/Bending Styles/Air Abilities/Air Swipe.md.
 */
public final class AirSwipeAbility extends AirAbility {
	private static final double RANGE = 6;
	private static final double HALF_ANGLE = Math.toRadians(45);
	private static final float DAMAGE = 1.5f; // halved 2026-12-11
	private static final double PUSH = 0.6, LIFT = 0.2;
	private static final double SPEED = 25;

	public AirSwipeAbility() {
		super("air_swipe", 20, List.of(BendKey.THIRD, BendKey.FIRST), false);
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength) {
		ServerLevel level = player.level();
		double range = RANGE * size(player) * (strength < 1 ? 0.5 : 1);
		Vec3 eye = player.getEyePosition();
		Vec3 dir = direction.normalize();
		double power = power(player);
		hitArc(player, this, eye, dir, range, HALF_ANGLE, (float) (DAMAGE * strength * power), PUSH * strength * power, LIFT * strength, SPEED);
		AirFx.swipe(level, eye.add(0, -0.3, 0), dir, (float) range);
	}

	/**
	 * Hits every living thing (not {@code player}) in a cone from {@code eye}: when the air reaches it (at {@code speed}
	 * blocks per second), and only if the straight way to it isn't blocked by a block or a wall. Shared with the staff.
	 */
	static void hitArc(ServerPlayer player, AirAbility ability, Vec3 eye, Vec3 dir, double range, double halfAngle,
					   float damage, double push, double lift, double speed) {
		ServerLevel level = player.level();
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(range + 1),
				e -> e != player && e.isAlive() && !e.isSpectator())) {
			Vec3 aim = closestPoint(e, eye);
			Vec3 rel = aim.subtract(eye);
			double dist = rel.length();
			if (dist > range || dist < 1.0E-3) continue;
			if (Math.acos(Math.clamp(rel.dot(dir) / dist, -1, 1)) > halfAngle) continue;
			// Air goes around walls, not through them: only the part of the arc that hits the wall stops.
			if (level.clip(new ClipContext(eye, aim, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() != HitResult.Type.MISS) continue;
			if (AttackBlocker.frontHit(level, eye, aim).isPresent()) continue;
			int delay = (int) Math.round(dist / speed * 20);
			PendingCasts.schedule(player, delay, p -> {
				if (!e.isAlive() || e.level() != level) return;
				e.hurtServer(level, p.damageSources().playerAttack(p), damage);
				AirFx.burst(level, e.getBoundingBox().getCenter(), 0.7f);
				Vec3 away = WaterFx.flat(rel, p);
				e.push(away.x * push, lift, away.z * push);
				com.elementals.air.Motion.sync(e);
				if (ability != null) AbilityLevels.hit(p, ability);
			});
		}
	}

	/** The point of {@code e}'s box closest to {@code from} (so a mob half behind a wall can still be hit). */
	private static Vec3 closestPoint(LivingEntity e, Vec3 from) {
		var box = e.getBoundingBox();
		Vec3 c = box.getCenter();
		return new Vec3(Math.clamp(from.x, box.minX, box.maxX), Math.clamp(c.y, box.minY, box.maxY), Math.clamp(from.z, box.minZ, box.maxZ))
				.lerp(c, 0.5);
	}
}
