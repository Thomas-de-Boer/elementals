package com.elementals.ability.water;

import com.elementals.ability.BendKey;
import com.elementals.ability.PendingCasts;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Push &amp; Pull: a wave about 3 wide and 12 blocks forward that knocks mobs back (1 heart). The wave moves forward
 * at {@link #SPEED}; each mob is hit when the front reaches it. Starter ability.
 */
public final class PushPullAbility extends WaterAbility {
	private static final double RANGE = 12;
	private static final double HALF_WIDTH = 1.5;
	private static final float DAMAGE = 2f;
	private static final double PUSH = 1.2;
	/** How fast the wave front moves, in blocks per second. The client draws it at the same speed. */
	public static final double SPEED = 15;

	public PushPullAbility() {
		super("push_pull", 15, 1, List.of(BendKey.FIRST, BendKey.SECOND), false);
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength) {
		ServerLevel level = player.level();
		Vec3 dir = WaterFx.flat(direction, player);
		double range = RANGE * strength;
		Vec3 origin = player.position();

		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(range + 1),
				e -> e != player && e.isAlive() && !e.isSpectator())) {
			Vec3 rel = e.position().subtract(origin);
			double along = rel.x * dir.x + rel.z * dir.z;
			double lateral = Math.abs(rel.x * dir.z - rel.z * dir.x);
			if (along < 0.3 || along > range || lateral > HALF_WIDTH || Math.abs(rel.y) > 2.5) continue;
			int delay = (int) Math.round(along / SPEED * 20);
			PendingCasts.schedule(player, delay, p -> {
				if (!e.isAlive() || e.level() != level) return;
				e.hurtServer(level, p.damageSources().playerAttack(p), DAMAGE * strength);
				e.push(dir.x * PUSH * strength, 0.35 * strength, dir.z * PUSH * strength);
				e.needsSync = true;
				e.extinguishFire();
			});
		}

		WaterFx.surge(level, origin, dir, range);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_SPLASH, SoundSource.PLAYERS, 0.8f, 1f);
	}
}
