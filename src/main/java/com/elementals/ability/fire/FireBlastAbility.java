package com.elementals.ability.fire;

import com.elementals.ability.BendKey;
import com.elementals.ability.PendingCasts;
import com.elementals.ability.water.WaterFx;
import com.elementals.air.Motion;
import com.elementals.bending.AbilityLevels;
import com.elementals.fire.GroundFlames;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Fire Blast: a punch throws a cone of fire at the crosshair, 12 blocks at level 1 up to 17 at level 50. The cone
 * widens as it flies, to 0.5 blocks across at its end at level 1 up to 2 blocks at level 50. The first mob in the cone
 * takes 1.5 hearts and burns for 3 seconds; where it lands it leaves ground flames. When it reaches its full length
 * without hitting anything, it ends in a small explosion (as wide as the cone's end): damage and fire, no block
 * damage. Walls stop it (Water Walls put it out, Ice Walls take a big hit). Starter ability.
 * See docs/Bending Styles/Fire/Fire Abilities/Fire Blast.md.
 */
public final class FireBlastAbility extends FireAbility {
	private static final double MIN_RANGE = 12, MAX_RANGE = 17, SPEED = 30;
	/** How wide the cone is at the hands, and at its end at level 1 and 50 (blocks across). */
	public static final double START_WIDTH = 0.3, MIN_END_WIDTH = 0.5, MAX_END_WIDTH = 2;
	private static final float DAMAGE = 3, BURN_SECONDS = 3;

	public FireBlastAbility() {
		super("fire_blast", 15, List.of(BendKey.FIRST, BendKey.FIRST), false);
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength) {
		ServerLevel level = player.level();
		double fire = fire(player);
		double range = byLevel(player, MIN_RANGE, MAX_RANGE) * fire;
		double endWidth = byLevel(player, MIN_END_WIDTH, MAX_END_WIDTH) * (strength < 1 ? 0.7 : 1);
		Vec3 eye = player.getEyePosition();
		Vec3 blockEnd = WaterFx.blockHit(player, eye, eye.add(direction.scale(range)));
		double open = eye.distanceTo(blockEnd);
		LivingEntity target = firstInCone(player, eye, direction, open, range, endWidth);
		Vec3 end = target != null ? target.getBoundingBox().getCenter() : blockEnd;
		// Nothing in the way for its whole length: it explodes at the end.
		boolean explodes = target == null && open >= range - 0.05;
		Vec3 from = hands(player);
		int ticks = Math.max(2, (int) Math.round(from.distanceTo(end) / SPEED * 20));
		double widthThere = START_WIDTH + (endWidth - START_WIDTH) * Math.min(1, eye.distanceTo(end) / range);
		FireFx.cone(level, from, end, ticks / 20f, (float) widthThere);
		float damage = (float) (DAMAGE * strength * power(player) * fire);
		PendingCasts.schedule(player, ticks, p -> {
			// A wall in the way stops it there.
			if (FireFx.hitWall(level, eye, end.add(direction.scale(0.3))).isPresent()) return;
			if (target != null && target.isAlive() && target.level() == level) {
				target.hurtServer(level, p.damageSources().playerAttack(p), damage);
				target.igniteForSeconds(BURN_SECONDS * strength);
				AbilityLevels.hit(p, this);
			}
			if (explodes) explode(level, p, end, endWidth / 2, damage);
			else GroundFlames.light(level, GroundFlames.ground(level, end), 0.9);
		});
	}

	/**
	 * The nearest mob inside the cone from {@code eye} along {@code dir} (up to {@code open} blocks, where a block
	 * stops it), the cone growing from {@link #START_WIDTH} to {@code endWidth} over {@code range}.
	 */
	private static LivingEntity firstInCone(ServerPlayer player, Vec3 eye, Vec3 dir, double open, double range, double endWidth) {
		AABB area = new AABB(eye, eye.add(dir.scale(open))).inflate(endWidth / 2 + 1);
		LivingEntity best = null;
		double bestAlong = Double.MAX_VALUE;
		for (LivingEntity e : player.level().getEntitiesOfClass(LivingEntity.class, area, e -> e != player && e.isAlive() && !e.isSpectator())) {
			Vec3 rel = e.getBoundingBox().getCenter().subtract(eye);
			double along = rel.dot(dir);
			if (along < 0 || along > open + e.getBbWidth() / 2) continue;
			double radius = (START_WIDTH + (endWidth - START_WIDTH) * Math.min(1, along / range)) / 2;
			double off = rel.subtract(dir.scale(along)).length();
			if (off > radius + e.getBbWidth() / 2 + 0.2) continue;
			if (along < bestAlong) {
				bestAlong = along;
				best = e;
			}
		}
		return best;
	}

	/** The small explosion at the end of the cone: damage (most in the middle), fire and a little push. No block damage. */
	private void explode(ServerLevel level, ServerPlayer player, Vec3 at, double radius, float damage) {
		FireFx.explosion(level, at, (float) radius, FireFx.SHAKE_LIGHT);
		double reach = radius + 0.5;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(reach + 1),
				e -> e != player && e.isAlive() && !e.isSpectator())) {
			double d = e.getBoundingBox().getCenter().distanceTo(at) - e.getBbWidth() / 2;
			if (d > reach) continue;
			double k = 1 - 0.5 * Math.max(0, d) / reach;
			e.hurtServer(level, player.damageSources().playerAttack(player), (float) (damage * k));
			e.igniteForSeconds(BURN_SECONDS);
			Vec3 away = e.position().subtract(at);
			away = away.lengthSqr() < 1.0E-4 ? new Vec3(0, 1, 0) : away.normalize();
			e.push(away.x * 0.4 * k, 0.2 * k, away.z * 0.4 * k);
			Motion.sync(e);
			AbilityLevels.hit(player, this);
		}
		Vec3 ground = GroundFlames.ground(level, at);
		if (at.y - ground.y < 1.5) GroundFlames.light(level, ground, Math.max(0.6, radius));
	}
}
