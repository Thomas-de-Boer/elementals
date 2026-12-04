package com.elementals.ability.water;

import com.elementals.ability.BendKey;
import com.elementals.entity.WaterWallEntity;
import com.elementals.water.BentBlocks;
import com.elementals.water.WaterFxAnchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

/**
 * Freeze: the water held in your hands is thrown at what you aim. At a mob it freezes around its legs: the mob can't
 * move for 3 seconds. At water, the water surface within about 3 blocks of that spot turns to ice where it is. Learned from a skill book. See docs/Bending Styles/Water Abilities/Freeze.md.
 */
public final class FreezeAbility extends WaterAbility {
	private static final double RANGE = 10;
	private static final double RADIUS = 3;
	private static final int FREEZE_TICKS = 3 * 20;
	/** How much later the middle of a frozen area melts than its edge. */
	private static final int MELT_SPREAD_TICKS = 50;
	/** How fast the thrown water flies (blocks per second). */
	private static final double THROW_SPEED = 25;

	public FreezeAbility() {
		super("freeze", 40, 3, List.of(BendKey.SECOND, BendKey.FIRST, BendKey.THIRD, BendKey.FIRST), true);
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength, Origin origin) {
		ServerLevel level = player.level();
		Vec3 from = player.getEyePosition();
		Vec3 hands = origin.at();
		double size = size(player);
		double range = RANGE * size;
		// The held water is thrown at what you aim: a mob, or water. It freezes when it gets there.
		Optional<LivingEntity> target = WaterFx.firstEntity(player, from, direction, range);
		if (target.isPresent()) {
			LivingEntity mob = target.get();
			throwWater(player, hands, mob.getBoundingBox().getCenter(), p -> {
				if (!mob.isAlive() || mob.level() != level) return;
				freezeEntity(level, mob, (int) Math.round(FREEZE_TICKS * strength * size));
				com.elementals.bending.AbilityLevels.hit(p, this);
			});
			return;
		}

		BlockHitResult hit = level.clip(new ClipContext(from, from.add(direction.scale(range)),
				ClipContext.Block.COLLIDER, ClipContext.Fluid.SOURCE_ONLY, player));
		Optional<Vec3> wall = WaterWallEntity.strike(level, from, hit.getLocation(), WaterWallEntity.SMALL_HIT);
		if (wall.isPresent()) {
			// Stopped by the front of a Water Wall, or by an Ice Wall (which cracks a little).
			throwWater(player, hands, wall.get(), p -> WaterFx.line(level, ParticleTypes.SNOWFLAKE, wall.get(), wall.get(), 3));
			return;
		}
		boolean water = hit.getType() == HitResult.Type.BLOCK && level.getFluidState(hit.getBlockPos()).isSourceOfType(Fluids.WATER);
		BlockPos center = hit.getBlockPos().immutable();
		throwWater(player, hands, hit.getLocation(), p -> {
			if (water) freezeWater(level, center, Math.max(1.5, RADIUS * strength * size));
			else WaterFx.splash(level, hit.getLocation(), 12);
		});
	}

	/** The held water flies from your hands to {@code to}, then {@code then} runs. */
	private static void throwWater(ServerPlayer player, Vec3 hands, Vec3 to, java.util.function.Consumer<ServerPlayer> then) {
		int ticks = (int) Math.max(3, Math.min(10, Math.round(hands.distanceTo(to) / THROW_SPEED * 20)));
		WaterFx.stream(player.level(), hands, to, ticks / 20f, player, WaterFxAnchor.NONE);
		com.elementals.ability.PendingCasts.schedule(player, ticks, then);
	}

	/** The water surface within {@code radius} of {@code center} turns to ice where it is. */
	private static void freezeWater(ServerLevel level, BlockPos center, double radius) {
		if (!level.getFluidState(center).isSourceOfType(Fluids.WATER)) return;
		BentBlocks bent = BentBlocks.get(level);
		int r = (int) Math.ceil(radius);
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -r, -r), center.offset(r, r, r))) {
			if (pos.distSqr(center) > radius * radius) continue;
			// Only the surface, so nothing gets trapped under the ice.
			if (level.getFluidState(pos.above()).isSourceOfType(Fluids.WATER)) continue;
			// The outside melts first and the middle last, with a little randomness (about 3 seconds in all).
			double dist = Math.sqrt(pos.distSqr(center));
			int later = (int) Math.round((1 - dist / radius) * MELT_SPREAD_TICKS) + level.getRandom().nextInt(15);
			bent.freeze(level, pos.immutable(), later);
		}
		Vec3 c = Vec3.atCenterOf(center);
		level.sendParticles(ParticleTypes.SNOWFLAKE, c.x, c.y + 0.6, c.z, 40, radius / 2, 0.2, radius / 2, 0.02);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 1f, 1.5f);
	}

	/** Backfire: you freeze yourself. */
	@Override
	protected void backfire(ServerPlayer player) {
		freezeEntity(player.level(), player, FREEZE_TICKS);
	}

	private static void freezeEntity(ServerLevel level, LivingEntity entity, int ticks) {
		entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 9, false, false), null);
		entity.setDeltaMovement(Vec3.ZERO);
		entity.needsSync = true;
		Vec3 c = entity.getBoundingBox().getCenter();
		// A shell of ice around it for as long as it is frozen (drawn by the client).
		WaterFx.encase(level, entity, ticks / 20f);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 1f, 1f);
	}
}
