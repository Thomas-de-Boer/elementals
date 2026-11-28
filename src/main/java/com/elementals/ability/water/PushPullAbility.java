package com.elementals.ability.water;

import com.elementals.ability.BendKey;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Push &amp; Pull: a wave about 3 wide and 6 blocks forward that knocks mobs back (1 heart). Starter ability. */
public final class PushPullAbility extends WaterAbility {
	private static final double RANGE = 6;
	private static final double HALF_WIDTH = 1.5;
	private static final float DAMAGE = 2f;
	private static final double PUSH = 1.2;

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
			e.hurtServer(level, player.damageSources().playerAttack(player), DAMAGE * strength);
			e.push(dir.x * PUSH * strength, 0.35 * strength, dir.z * PUSH * strength);
			e.needsSync = true;
			e.extinguishFire();
		}

		for (double d = 1; d <= range; d += 0.75) {
			Vec3 p = origin.add(dir.scale(d));
			level.sendParticles(ParticleTypes.SPLASH, p.x, p.y + 0.4, p.z, 12, HALF_WIDTH * 0.6, 0.3, HALF_WIDTH * 0.6, 0.1);
			level.sendParticles(ParticleTypes.FALLING_WATER, p.x, p.y + 1, p.z, 4, HALF_WIDTH * 0.6, 0.3, HALF_WIDTH * 0.6, 0);
		}
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_SPLASH, SoundSource.PLAYERS, 0.8f, 1f);
	}
}
