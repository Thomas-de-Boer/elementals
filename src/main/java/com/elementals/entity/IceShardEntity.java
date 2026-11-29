package com.elementals.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** An ice shard from Ice Spikes. Drawn as a small ice block. */
public class IceShardEntity extends BendingProjectile {
	public IceShardEntity(EntityType<? extends IceShardEntity> type, Level level) {
		super(type, level);
	}

	/** Ice is hard: it breaks through a Water Wall, at half damage. An Ice Wall stops it. */
	@Override
	public WallReaction wallReaction() {
		return WallReaction.PIERCE;
	}

	/** A big hit on an Ice Wall. */
	@Override
	public int iceDamage() {
		return WaterWallEntity.BIG_HIT;
	}

	/** Stopped by an Ice Wall: it breaks into ice chips. */
	@Override
	public void hitWall(ServerLevel level, Vec3 at) {
		com.elementals.ability.water.WaterFx.iceChips(level, at, 6);
		discard();
	}

	public IceShardEntity(LivingEntity owner, Level level, float damage) {
		super(ModEntities.ICE_SHARD, owner, level, damage);
		setItem(new ItemStack(Items.ICE));
	}

	@Override
	protected Item getDefaultItem() {
		return Items.ICE;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.01;
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) level().addParticle(ParticleTypes.SNOWFLAKE, getX(), getY(), getZ(), 0, 0, 0);
	}

	@Override
	protected void impact(ServerLevel level, HitResult hit) {
		Vec3 at = hit.getLocation();
		level.sendParticles(ParticleTypes.SNOWFLAKE, at.x, at.y, at.z, 10, 0.2, 0.2, 0.2, 0.05);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.5f, 1.6f);
	}
}
