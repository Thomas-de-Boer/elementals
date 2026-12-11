package com.elementals.ability.earth;

import com.elementals.ability.BendKey;
import com.elementals.ability.water.WaterFx;
import com.elementals.earth.EarthBlocks;
import com.elementals.earth.EarthMaterials;
import com.elementals.earth.EarthSource;
import com.elementals.entity.EarthWallEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

/**
 * Earth Wall: a wall of rock 3 wide and 3 high rises from the ground 2.5 blocks in front of you, stays 8 seconds and
 * crumbles. Starter ability. See docs/Bending Styles/Earth Abilities/Earth Wall.md.
 */
public final class EarthWallAbility extends EarthAbility {
	private static final double DISTANCE = 2.5;
	/** How far below your feet the ground may be. */
	private static final int MAX_DOWN = 3;

	public EarthWallAbility() {
		super("earth_wall", 30, List.of(BendKey.THIRD, BendKey.SECOND, BendKey.THIRD), false);
	}

	/** Where the wall stands for a cast in {@code direction}: its spot and the ground block under it. */
	private static Optional<BlockPos> ground(ServerPlayer player, Vec3 direction) {
		Vec3 spot = spot(player, direction);
		return EarthSource.earthBelow(player.level(), new Vec3(spot.x, player.getY() + 1, spot.z), MAX_DOWN + 1 + EarthSource.airGap(player));
	}

	private static Vec3 spot(ServerPlayer player, Vec3 direction) {
		return player.position().add(WaterFx.flat(direction, player).scale(DISTANCE));
	}

	@Override
	protected boolean canFire(ServerPlayer player) {
		if (!super.canFire(player)) return false;
		if (ground(player, player.getLookAngle()).isPresent()) return true;
		player.sendOverlayMessage(Component.translatable("message.elementals.no_ground"));
		return false;
	}

	/** The pieces fly to where the wall will rise. */
	@Override
	protected Vec3 gatherTarget(ServerPlayer player) {
		Vec3 spot = spot(player, player.getLookAngle());
		return ground(player, player.getLookAngle()).map(g -> new Vec3(spot.x, g.getY() + 1, spot.z)).orElse(spot);
	}

	@Override
	protected boolean gatherToYou() {
		return false;
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength, BlockState earth) {
		ServerLevel level = player.level();
		Optional<BlockPos> ground = ground(player, direction);
		Vec3 spot = spot(player, direction);
		if (ground.isEmpty()) {
			EarthFx.crumble(level, spot, 8, earth);
			return;
		}
		Vec3 flat = WaterFx.flat(direction, player);
		float yaw = (float) Math.toDegrees(Math.atan2(-flat.x, flat.z));
		Vec3 base = new Vec3(spot.x, ground.get().getY() + 1, spot.z);
		// Made of the ground around it: surface material outside, stone at the base, grass on top in grassy areas.
		EarthMaterials materials = EarthMaterials.sample(level, ground.get());
		level.addFreshEntity(EarthWallEntity.create(level, base, yaw, strength >= 1 ? 3 : 2, (int) Math.round(EarthWallEntity.LIFE_TICKS * size(player)), materials));
		EarthFx.burst(level, base, 1.5f, materials.stone());
		EarthFx.rumble(level, base);
	}
}
