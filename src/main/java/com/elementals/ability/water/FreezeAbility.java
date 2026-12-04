package com.elementals.ability.water;

import com.elementals.ability.BendKey;
import com.elementals.entity.WaterWallEntity;
import com.elementals.water.BentBlocks;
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
 * Freeze: aimed at water, the water surface within about 3 blocks turns to ice right where it is (no water is picked
 * up, no source needed). Aimed at a mob, water flies straight from a source to it and freezes around it: the mob is
 * encased in ice for 3 seconds. Learned from a skill book. See docs/Bending Styles/Water Abilities/Freeze.md.
 */
public final class FreezeAbility extends WaterAbility {
	private static final double RANGE = 10;
	private static final double RADIUS = 3;
	private static final int FREEZE_TICKS = 3 * 20;
	/** How much later the middle of a frozen area melts than its edge. */
	private static final int MELT_SPREAD_TICKS = 50;

	public FreezeAbility() {
		super("freeze", 40, 3, List.of(BendKey.SECOND, BendKey.FIRST, BendKey.THIRD, BendKey.FIRST), true);
	}

	/** The mob in the crosshair, if any. */
	private Optional<LivingEntity> mob(ServerPlayer player) {
		return WaterFx.firstEntity(player, player.getEyePosition(), player.getLookAngle(), RANGE * size(player));
	}

	/** Only a mob needs water (from a source); water in the world is frozen where it is. */
	@Override
	protected boolean pullsWater(ServerPlayer player) {
		return mob(player).isPresent();
	}

	/** The water always flies straight from the source to the mob. */
	@Override
	protected Vec3 straightTo(ServerPlayer player) {
		return mob(player).map(m -> m.getBoundingBox().getCenter()).orElse(null);
	}

	@Override
	protected boolean usesOrbit() {
		return false;
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength, Origin origin) {
		ServerLevel level = player.level();
		Vec3 from = player.getEyePosition();
		// The cold reaches out from where the water is: you, the source or the circling water.
		Vec3 cold = origin.at();
		double size = size(player);
		double range = RANGE * size;
		// The water arrived at a mob (straight from the source): freeze the mob it reached, even if it moved a little.
		Optional<LivingEntity> target = origin.route() == Route.DIRECT
				? level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(cold, cold).inflate(1.5), e -> e != player && e.isAlive())
						.stream().min(java.util.Comparator.comparingDouble(e -> e.getBoundingBox().getCenter().distanceToSqr(cold)))
				: WaterFx.firstEntity(player, from, direction, range);
		if (target.isPresent()) {
			freezeEntity(level, target.get(), (int) Math.round(FREEZE_TICKS * strength * size));
			com.elementals.bending.AbilityLevels.hit(player, this);
			return;
		}

		BlockHitResult hit = level.clip(new ClipContext(from, from.add(direction.scale(range)),
				ClipContext.Block.COLLIDER, ClipContext.Fluid.SOURCE_ONLY, player));
		Optional<Vec3> wall = WaterWallEntity.strike(level, from, hit.getLocation(), WaterWallEntity.SMALL_HIT);
		if (wall.isPresent()) {
			// Stopped by the front of a Water Wall, or by an Ice Wall (which cracks a little).
			WaterFx.line(level, ParticleTypes.SNOWFLAKE, cold, wall.get(), 3);
			return;
		}
		WaterFx.line(level, ParticleTypes.SNOWFLAKE, cold, hit.getLocation(), 3);
		if (hit.getType() != HitResult.Type.BLOCK || !level.getFluidState(hit.getBlockPos()).isSourceOfType(Fluids.WATER)) return;

		BentBlocks bent = BentBlocks.get(level);
		BlockPos center = hit.getBlockPos();
		double radius = Math.max(1.5, RADIUS * strength * size);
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
