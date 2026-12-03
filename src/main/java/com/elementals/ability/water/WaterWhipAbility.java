package com.elementals.ability.water;

import com.elementals.ability.BendKey;
import com.elementals.entity.WaterWallEntity;
import com.elementals.water.WaterSource;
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
	private static final double RANGE = 12;
	private static final float DAMAGE = 4f;

	public WaterWhipAbility() {
		super("water_whip", 20, 1, List.of(BendKey.FIRST, BendKey.FIRST, BendKey.SECOND), false);
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength, Origin origin) {
		ServerLevel level = player.level();
		Vec3 from = player.getEyePosition();
		double range = RANGE * size(player);
		Optional<LivingEntity> target = WaterFx.firstEntity(player, from, direction, range);
		Vec3 end = target.map(e -> e.getBoundingBox().getCenter())
				.orElseGet(() -> WaterFx.blockHit(player, from, from.add(direction.scale(range))));

		// A whip that ends on an Ice Wall cracks it a little.
		if (target.isEmpty()) WaterWallEntity.strike(level, from, end.add(direction.scale(0.2)), WaterWallEntity.SMALL_HIT);

		// From you (it follows you), or from the source or the circling water.
		if (origin.follows()) WaterFx.whip(level, WaterSource.bendingPoint(player), end, player);
		else WaterFx.whipFrom(level, origin.at(), end);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 0.6f, 1.4f);

		target.ifPresent(e -> {
			double power = power(player);
			e.hurtServer(level, player.damageSources().playerAttack(player), (float) (DAMAGE * strength * power));
			e.push(direction.x * 0.4 * power, 0.1, direction.z * 0.4 * power);
			com.elementals.bending.AbilityLevels.hit(player, this);
			e.needsSync = true;
			e.extinguishFire();
			// The client splashes when the whip reaches the target.
			level.playSound(null, end.x, end.y, end.z, SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 0.6f, 1.2f);
		});
	}
}
