package com.elementals.ability.water;

import com.elementals.ability.BendKey;
import com.elementals.entity.WaterWallEntity;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Water Wall: a 3x3 wall of water in front of you that stops projectiles. You hold it up by holding left click
 * (it costs chi while held, 10 seconds at most). Starter ability. See docs/Bending Styles/Water Abilities/Water Wall.md.
 */
public final class WaterWallAbility extends WaterAbility {
	public WaterWallAbility() {
		super("water_wall", 30, 3, List.of(BendKey.THIRD, BendKey.THIRD, BendKey.FIRST), false);
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength) {
		int height = strength >= 1 ? 3 : 2;
		Direction facing = Direction.getApproximateNearest(WaterFx.flat(direction, player));
		WaterWallEntity.raise(player, facing, player.blockPosition().relative(facing, 2), height);
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BUCKET_EMPTY, SoundSource.PLAYERS, 1f, 0.8f);
	}
}
