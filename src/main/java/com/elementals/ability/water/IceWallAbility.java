package com.elementals.ability.water;

import com.elementals.ability.BendKey;
import com.elementals.water.BentBlocks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Ice Wall: a wall of ice, 3 wide and 3 high. Learned from a skill book. */
public final class IceWallAbility extends WaterAbility {
	public IceWallAbility() {
		super("ice_wall", 50, 5, List.of(BendKey.THIRD, BendKey.FIRST, BendKey.THIRD, BendKey.SECOND), true);
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength) {
		int height = strength >= 1 ? 3 : 2;
		BentBlocks bent = BentBlocks.get(player.level());
		WaterFx.wall(player, direction, height, pos -> bent.placeIce(player.level(), pos));
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 1f, 0.7f);
	}
}
