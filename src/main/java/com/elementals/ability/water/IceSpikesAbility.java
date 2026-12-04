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

	/** How far to look for what the crosshair points at. */
	private static final double AIM_RANGE = 64;

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength, Origin origin) {
		ServerLevel level = player.level();
		// From you, the source or the circling water, towards what the crosshair points at.
		Vec3 eye = player.getEyePosition();
		Vec3 aim = WaterFx.firstEntity(player, eye, direction, AIM_RANGE)
				.map(e -> e.getBoundingBox().getCenter())
				.orElseGet(() -> WaterFx.blockHit(player, eye, eye.add(direction.scale(AIM_RANGE))));
		Vec3 start = origin.at();
		Vec3 toAim = aim.subtract(start);
		Vec3 shot = toAim.lengthSqr() < 1.0E-4 ? direction : toAim.normalize();
		for (int i = 0; i < SHARDS; i++) {
			IceShardEntity shard = new IceShardEntity(player, level, (float) (DAMAGE * strength * power(player)));
			shard.fromAbility(this);
			shard.setPos(start.x, start.y - shard.getBbHeight() / 2, start.z);
			shard.shoot(shot.x, shot.y, shot.z, SPEED, SPREAD);
			level.addFreshEntity(shard);
		}
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.6f, 1.8f);
	}

	@Override
	protected com.elementals.entity.WaterOrbitEntity.Exit ringExit() {
		// The water freezes where it leaves the ring.
		return com.elementals.entity.WaterOrbitEntity.Exit.UNSPOOL_ICE;
	}
}
