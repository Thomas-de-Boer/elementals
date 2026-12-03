package com.elementals.ability.earth;

import com.elementals.ability.BendKey;
import com.elementals.ability.water.WaterFx;
import com.elementals.earth.EarthBlocks;
import com.elementals.earth.EarthSource;
import com.elementals.entity.EarthTrapEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

/**
 * Earth Trap: rock grabs the feet of the mob in your crosshair (up to 15 blocks): it can't walk or jump for 4
 * seconds (2 when weak). Only on the ground. Backfire traps your own feet. Learned from a skill book.
 * See docs/Bending Styles/Earth Abilities/Earth Trap.md.
 */
public final class EarthTrapAbility extends EarthAbility {
	private static final double RANGE = 15;
	private static final int TICKS = 4 * 20;

	public EarthTrapAbility() {
		super("earth_trap", 35, List.of(BendKey.FIRST, BendKey.SECOND, BendKey.FIRST, BendKey.THIRD), true);
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength, BlockState earth) {
		ServerLevel level = player.level();
		Optional<LivingEntity> target = WaterFx.firstEntity(player, player.getEyePosition(), direction, RANGE);
		if (target.isEmpty() || !trap(level, target.get(), (int) Math.round(TICKS * strength * size(player)), earth)) {
			EarthFx.crumble(level, player.getEyePosition().add(direction.scale(2)), 8, earth);
		} else {
			com.elementals.bending.AbilityLevels.hit(player, this);
		}
	}

	/** Traps {@code target}'s feet if it is on (or just above) the ground. */
	static boolean trap(ServerLevel level, LivingEntity target, int ticks, BlockState earth) {
		Optional<BlockPos> ground = EarthSource.groundBelow(level, target.position().add(0, -0.05, 0), 1);
		if (ground.isEmpty() || target.getY() - (ground.get().getY() + 1) > 0.5) return false;
		BlockState under = level.getBlockState(ground.get());
		BlockState look = EarthBlocks.looks(EarthBlocks.isEarth(under) ? under : earth);
		level.addFreshEntity(EarthTrapEntity.create(level, target, ticks, look));
		EarthTrapEntity.hold(target);
		level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.STONE_PLACE, SoundSource.PLAYERS, 1f, 0.7f);
		return true;
	}

	/** Backfire: your own feet are trapped. */
	@Override
	protected void backfire(ServerPlayer player, BlockState earth) {
		trap(player.level(), player, TICKS, earth);
	}
}
