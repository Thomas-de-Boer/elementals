package com.elementals.ability.water;

import com.elementals.ability.BendKey;
import com.elementals.water.BentBlocks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Water Wall: a 3x3 wall of bent water in front of you that stops projectiles. Starter ability. */
public final class WaterWallAbility extends WaterAbility {
	public WaterWallAbility() {
		super("water_wall", 30, 3, List.of(BendKey.THIRD, BendKey.THIRD, BendKey.FIRST), false);
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength) {
		int height = strength >= 1 ? 3 : 2;
		BentBlocks bent = BentBlocks.get(player.level());
		WaterFx.wall(player, direction, height, pos -> bent.placeWater(player.level(), pos));
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BUCKET_EMPTY, SoundSource.PLAYERS, 1f, 0.8f);
	}
}
