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
 * Fire Arc: a spinning low kick, like Zuko's: a full ring of fire (360 degrees) sweeps out around you at foot height,
 * 4 blocks at level 1 up to 6 at level 50. Every mob in it takes 1.5 hearts, catches fire and is pushed away, and it
 * leaves a ring of ground flames. The part that hits a wall stops. Starter ability.
 * See docs/Bending Styles/Fire/Fire Abilities/Fire Arc.md.
 */
public final class FireArcAbility extends FireAbility {
	private static final double MIN_RANGE = 4, MAX_RANGE = 6, SPEED = 18;
	/** How many ground flame patches and wall checks around the ring. */
	private static final int SPOKES = 10;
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
		Vec3 low = player.position().add(0, 0.5, 0);
		float damage = (float) (DAMAGE * strength * power(player) * fire);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(range + 1, 2, range + 1),
				e -> e != player && e.isAlive() && !e.isSpectator())) {
			Vec3 c = e.getBoundingBox().getCenter();
			Vec3 rel = new Vec3(c.x - low.x, 0, c.z - low.z);
			double dist = rel.length() - e.getBbWidth() / 2;
			// Low: it hits anything standing on about the same ground.
			if (dist > range || e.getY() > low.y + 1.2 || e.getBoundingBox().maxY < low.y - 1.5) continue;
			Vec3 at = new Vec3(c.x, low.y, c.z);
			// The part of the ring that hits a wall (or a block) stops.
			if (level.clip(new ClipContext(low, at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() != HitResult.Type.MISS) continue;
			if (AttackBlocker.frontHit(level, low, at).isPresent()) continue;
			int delay = (int) Math.round(Math.max(0, dist) / SPEED * 20);
			Vec3 away = rel.lengthSqr() < 1.0E-4 ? dir : rel.normalize();
			PendingCasts.schedule(player, delay, p -> {
				if (!e.isAlive() || e.level() != level) return;
				e.hurtServer(level, p.damageSources().playerAttack(p), damage);
				e.igniteForSeconds(BURN_SECONDS * strength);
				e.push(away.x * 0.4, 0.2, away.z * 0.4);
				Motion.sync(e);
				AbilityLevels.hit(p, this);
			});
		}
		// Ground flames around the ring, and the wall hits (steam on water, a big hit on ice).
		for (int i = 0; i < SPOKES; i++) {
			double a = Math.PI * 2 * i / SPOKES;
			Vec3 d = new Vec3(dir.x * Math.cos(a) - dir.z * Math.sin(a), 0, dir.x * Math.sin(a) + dir.z * Math.cos(a));
			Vec3 tip = low.add(d.scale(range * 0.85));
			if (FireFx.hitWall(level, low, tip).isPresent()) continue;
			if (level.clip(new ClipContext(low, tip, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() != HitResult.Type.MISS) continue;
			GroundFlames.light(level, GroundFlames.ground(level, tip), 0.7);
		}
		FireFx.ring(level, player.position(), dir, (float) range);
	}
}
