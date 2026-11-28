package com.elementals.ability.water;

import com.elementals.ability.BendKey;
import com.elementals.water.WaterSource;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

/** Water Whip: lashes the target in your crosshair, up to 8 blocks away (2 hearts). Starter ability. */
public final class WaterWhipAbility extends WaterAbility {
	private static final double RANGE = 8;
	private static final float DAMAGE = 4f;

	public WaterWhipAbility() {
		super("water_whip", 20, 1, List.of(BendKey.FIRST, BendKey.FIRST, BendKey.SECOND), false);
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength) {
		ServerLevel level = player.level();
		Vec3 from = player.getEyePosition();
		Optional<LivingEntity> target = WaterFx.firstEntity(player, from, direction, RANGE);
		Vec3 end = target.map(e -> e.getBoundingBox().getCenter())
				.orElseGet(() -> WaterFx.blockHit(player, from, from.add(direction.scale(RANGE))));

		Vec3 hand = WaterSource.handPosition(player);
		WaterFx.line(level, ParticleTypes.SPLASH, hand, end, 4);
		WaterFx.line(level, ParticleTypes.FALLING_WATER, hand, end, 2);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 0.6f, 1.4f);

		target.ifPresent(e -> {
			e.hurtServer(level, player.damageSources().playerAttack(player), DAMAGE * strength);
			e.push(direction.x * 0.4, 0.1, direction.z * 0.4);
			e.needsSync = true;
			e.extinguishFire();
			WaterFx.splash(level, end, 15);
		});
	}
}
