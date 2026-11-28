package com.elementals.ability.water;

import com.elementals.ability.BendKey;
import com.elementals.entity.IceShardEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Ice Spikes: shoots 3 ice shards (2 hearts each). Learned from a skill book. */
public final class IceSpikesAbility extends WaterAbility {
	private static final int SHARDS = 3;
	private static final float DAMAGE = 4f;
	private static final float SPEED = 2f;
	private static final float SPREAD = 4f;

	public IceSpikesAbility() {
		super("ice_spikes", 35, 2, List.of(BendKey.FIRST, BendKey.THIRD, BendKey.SECOND, BendKey.THIRD), true);
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength) {
		ServerLevel level = player.level();
		for (int i = 0; i < SHARDS; i++) {
			IceShardEntity shard = new IceShardEntity(player, level, DAMAGE * strength);
			shard.shoot(direction.x, direction.y, direction.z, SPEED, SPREAD);
			level.addFreshEntity(shard);
		}
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.6f, 1.8f);
	}
}
