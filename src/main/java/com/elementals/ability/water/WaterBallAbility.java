package com.elementals.ability.water;

import com.elementals.ability.BendKey;
import com.elementals.entity.WaterBallEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Water Ball: a thrown ball of water (1.5 hearts) that puts out fire and burning mobs. Starter ability. */
public final class WaterBallAbility extends WaterAbility {
	private static final float DAMAGE = 3f;
	private static final float SPEED = 1.5f;

	public WaterBallAbility() {
		super("water_ball", 15, 1, List.of(BendKey.SECOND, BendKey.THIRD), false);
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength) {
		ServerLevel level = player.level();
		WaterBallEntity ball = new WaterBallEntity(player, level, DAMAGE * strength);
		ball.shoot(direction.x, direction.y, direction.z, SPEED, 0.5f);
		level.addFreshEntity(ball);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GENERIC_SWIM, SoundSource.PLAYERS, 0.8f, 1.2f);
	}
}
