package com.elementals.ability.water;

import com.elementals.ability.BendKey;
import com.elementals.ability.PendingCasts;
import com.elementals.bending.AbilityLevels;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import com.elementals.entity.WaterPuddleEntity;
import com.elementals.water.SurgeFlow;

import java.util.List;

/**
 * Push &amp; Pull: a wave 15 blocks forward, 3 wide spreading to 5, that knocks mobs back (1 heart). The wave moves forward
 * at {@link #SPEED}; each mob is hit when the front reaches it. Starter ability.
 */
public final class PushPullAbility extends WaterAbility {
	private static final double RANGE = 15;
	/** Half the width of the wave at you and at the end of its range: it spreads as it goes. */
	public static final double START_HALF_WIDTH = 1.5, END_HALF_WIDTH = 2.5;
	private static final float DAMAGE = 2f;
	private static final double PUSH = 1.2;
	/** How fast the wave front moves, in blocks per second. The client draws it at the same speed. */
	public static final double SPEED = 15;

	public PushPullAbility() {
		super("push_pull", 15, 1, List.of(BendKey.FIRST, BendKey.SECOND), false);
	}

	/** Half the width of the wave {@code along} blocks out, for a wave reaching {@code range}. The client draws it the same. */
	public static double halfWidthAt(double along, double range) {
		return START_HALF_WIDTH + (END_HALF_WIDTH - START_HALF_WIDTH) * Math.max(0, Math.min(1, along / Math.max(1, range)));
	}

	/** The wave always starts at your feet, so the water always comes to you first. */
	@Override
	protected com.elementals.entity.WaterOrbitEntity.Exit ringExit() {
		// The ring drops down in front of you and spreads into the wave.
		return com.elementals.entity.WaterOrbitEntity.Exit.FALL;
	}

	@Override
	protected boolean alwaysViaYou() {
		return true;
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength, Origin water) {
		ServerLevel level = player.level();
		Vec3 dir = WaterFx.flat(direction, player);
		double range = RANGE * strength * size(player);
		double power = power(player);
		Vec3 origin = player.position();
		// Where the wave gets to: it flows down freely, shrinks going up and stops at a step too high.
		SurgeFlow flow = SurgeFlow.compute(level, origin, dir, range);

		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(range + 1, 4, range + 1),
				e -> e != player && e.isAlive() && !e.isSpectator())) {
			Vec3 rel = e.position().subtract(origin);
			double along = rel.x * dir.x + rel.z * dir.z;
			double lateral = rel.x * -dir.z + rel.z * dir.x;
			if (along < 0.3 || along > range || Math.abs(lateral) > halfWidthAt(along, range)) continue;
			int lane = flow.lane(lateral);
			if (along > flow.reach(lane) + 0.3) continue;
			double ground = flow.groundAt(lane, along);
			if (e.getY() > ground + 2.5 || e.getBoundingBox().maxY < ground) continue;
			// A wave that climbed is smaller and hits softer.
			double size = flow.sizeAt(lane, along);
			int delay = (int) Math.round(along / SPEED * 20);
			PendingCasts.schedule(player, delay, p -> {
				if (!e.isAlive() || e.level() != level) return;
				e.hurtServer(level, p.damageSources().playerAttack(p), (float) (DAMAGE * strength * power * size));
				e.push(dir.x * PUSH * strength * power * size, 0.35 * strength * power * size, dir.z * PUSH * strength * power * size);
				AbilityLevels.hit(p, this);
				e.needsSync = true;
				e.extinguishFire();
			});
		}

		// Small puddles in the trail, where the wave got to, after the crest has passed.
		var random = level.getRandom();
		int puddles = (int) Math.round(range / 2);
		for (int i = 0; i < puddles; i++) {
			double d = 1.5 + random.nextDouble() * Math.max(0, range - 1.5);
			double lat = (random.nextDouble() * 2 - 1) * 0.8 * halfWidthAt(d, range);
			int lane = flow.lane(lat);
			if (d > flow.reach(lane)) continue;
			Vec3 at = flow.at(lane, d);
			float radius = (float) (0.25 + random.nextDouble() * 0.5);
			PendingCasts.schedule(player, (int) Math.round((d + 2) / SPEED * 20),
					p -> level.addFreshEntity(WaterPuddleEntity.create(level, at, radius)));
		}

		WaterFx.surge(level, origin, dir, range);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_SPLASH, SoundSource.PLAYERS, 0.8f, 1f);
	}
}
