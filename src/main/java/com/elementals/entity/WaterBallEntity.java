package com.elementals.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A thrown ball of water. Puts out burning mobs and fire where it lands. Drawn with particles only. */
public class WaterBallEntity extends BendingProjectile {
	public WaterBallEntity(EntityType<? extends WaterBallEntity> type, Level level) {
		super(type, level);
	}

	public WaterBallEntity(LivingEntity owner, Level level, float damage) {
		super(ModEntities.WATER_BALL, owner, level, damage);
	}

	@Override
	protected Item getDefaultItem() {
		return Items.AIR;
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			for (int i = 0; i < 4; i++) {
				level().addParticle(ParticleTypes.SPLASH, getRandomX(0.4), getRandomY(), getRandomZ(0.4), 0, 0, 0);
			}
			level().addParticle(ParticleTypes.FALLING_WATER, getX(), getY(), getZ(), 0, 0, 0);
		}
	}

	@Override
	protected void affect(ServerLevel level, Entity target) {
		target.extinguishFire();
	}

	@Override
	protected void impact(ServerLevel level, HitResult hit) {
		Vec3 at = hit.getLocation();
		level.sendParticles(ParticleTypes.SPLASH, at.x, at.y, at.z, 25, 0.3, 0.3, 0.3, 0.1);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 0.8f, 1.2f);
		// Put out fire where it lands.
		for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(at).offset(-1, -1, -1), BlockPos.containing(at).offset(1, 1, 1))) {
			if (level.getBlockState(pos).is(BlockTags.FIRE)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		}
	}
}
