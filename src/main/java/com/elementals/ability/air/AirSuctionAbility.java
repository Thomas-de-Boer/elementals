package com.elementals.ability.air;

import com.elementals.ability.BendKey;
import com.elementals.ability.PendingCasts;
import com.elementals.ability.water.WaterFx;
import com.elementals.bending.AbilityLevels;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

/**
 * Air Suction: pulls the mob or dropped item in your crosshair (15 blocks at level 1, 23 at level 50) to about 2 blocks in front of
 * you. Not too fast: from its furthest reach it takes about 1.5 seconds, so you can get an attack ready.
 * No damage. A wall in the straight line stops it. Book ability. See docs/Bending Styles/Air Abilities/Air Suction.md.
 */
public final class AirSuctionAbility extends AirAbility {
	private static final double RANGE = 20, EXTRA_RANGE = 3, STOP_IN_FRONT = 2;
	/** Ticks a pull takes from the furthest reach (the speed is set from that), and the longest a pull can take. */
	private static final int FULL_PULL_TICKS = 30, MAX_PULL_TICKS = 60;

	public AirSuctionAbility() {
		super("air_suction", 25, List.of(BendKey.FIRST, BendKey.THIRD, BendKey.FIRST, BendKey.SECOND), true);
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength) {
		ServerLevel level = player.level();
		Vec3 eye = player.getEyePosition();
		double range = RANGE * size(player) + EXTRA_RANGE;
		double speed = range / FULL_PULL_TICKS;
		Optional<Entity> target = firstTarget(player, eye, direction, range);
		if (target.isEmpty()) {
			Vec3 end = WaterFx.blockHit(player, eye, eye.add(direction.scale(range)));
			AirFx.streak(level, end, hands(player), 0.4f);
			return;
		}
		Entity e = target.get();
		// The spiral stream lasts the whole pull (about the time it takes to arrive).
		AirFx.pull(level, player, e, (float) (e.distanceTo(player) / speed / 20 + 0.3));
		// The weak version only pulls it half the way.
		Vec3 halfway = strength < 1 ? e.position().lerp(player.position(), 0.5) : null;
		if (e instanceof LivingEntity) AbilityLevels.hit(player, this);
		pull(player, e, halfway, speed, 0);
	}

	/** One tick of the pull: towards the spot in front of you (or {@code fixed}), until it is there. */
	private static void pull(ServerPlayer player, Entity e, Vec3 fixed, double speed, int tick) {
		if (!e.isAlive() || e.level() != player.level() || tick > MAX_PULL_TICKS) return;
		// Mobs stop in front of you; items come all the way and are picked up.
		boolean item = e instanceof ItemEntity;
		Vec3 dest = fixed != null ? fixed
				: item ? player.position().add(0, 0.6, 0)
				: player.position().add(WaterFx.flat(player.getLookAngle(), player).scale(STOP_IN_FRONT)).add(0, 0.1, 0);
		Vec3 to = dest.subtract(e.position());
		double dist = to.length();
		if (item && fixed == null && dist < 1.2) {
			ItemEntity drop = (ItemEntity) e;
			drop.setNoPickUpDelay();
			// Into your inventory like a normal pickup (what doesn't fit stays at your feet).
			drop.playerTouch(player);
			return;
		}
		if (dist < 0.6) {
			e.setDeltaMovement(e.getDeltaMovement().scale(0.2));
			com.elementals.air.Motion.sync(e);
			return;
		}
		Vec3 v = to.scale(Math.min(speed, dist * 0.5) / dist);
		e.setDeltaMovement(v.x, v.y + 0.08, v.z);
		e.resetFallDistance();
		com.elementals.air.Motion.sync(e);
		PendingCasts.schedule(player, 1, p -> pull(p, e, fixed, speed, tick + 1));
	}

	/** The first mob or dropped item along the ray, stopping at blocks and walls. */
	private static Optional<Entity> firstTarget(ServerPlayer player, Vec3 from, Vec3 direction, double range) {
		Vec3 to = WaterFx.blockHit(player, from, from.add(direction.scale(range)));
		Entity best = null;
		double bestDist = Double.MAX_VALUE;
		for (Entity e : player.level().getEntities(player, new AABB(from, to).inflate(1),
				e -> (e instanceof LivingEntity || e instanceof ItemEntity) && e.isAlive() && !e.isSpectator())) {
			Optional<Vec3> hit = e.getBoundingBox().inflate(e instanceof ItemEntity ? 0.5 : 0.3).clip(from, to);
			if (hit.isEmpty()) continue;
			double d = hit.get().distanceToSqr(from);
			if (d < bestDist) {
				bestDist = d;
				best = e;
			}
		}
		return Optional.ofNullable(best);
	}
}
