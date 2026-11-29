package com.elementals.entity;

import com.elementals.ability.earth.EarthFx;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A thrown rock (Rock Throw). Hard: it breaks through a Water Wall at half damage and is a big hit on an Ice Wall.
 * The client draws it as a rough rock of cubes with the texture of the earth it came from.
 * See docs/Bending Styles/Earth Abilities/Rock Throw.md.
 */
public class RockEntity extends BendingProjectile {
	/** Radius of the drawn rock, in blocks. */
	public static final double RADIUS = 0.4;
	private static final double KNOCKBACK = 0.4;

	private static final EntityDataAccessor<Integer> DATA_BLOCK = SynchedEntityData.defineId(RockEntity.class, EntityDataSerializers.INT);

	public RockEntity(EntityType<? extends RockEntity> type, Level level) {
		super(type, level);
	}

	public RockEntity(LivingEntity owner, Level level, float damage, BlockState block) {
		super(ModEntities.ROCK, owner, level, damage);
		entityData.set(DATA_BLOCK, Block.getId(block));
	}

	/** The block the rock is made of (for its texture). */
	public BlockState block() {
		return Block.stateById(entityData.get(DATA_BLOCK));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_BLOCK, Block.getId(Blocks.STONE.defaultBlockState()));
	}

	@Override
	protected Item getDefaultItem() {
		return Items.AIR;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.015;
	}

	/** Rock is hard: it breaks through a Water Wall, at half damage. */
	@Override
	public WallReaction wallReaction() {
		return WallReaction.PIERCE;
	}

	/** A big hit on an Ice Wall or Earth Wall. */
	@Override
	public int iceDamage() {
		return WaterWallEntity.BIG_HIT;
	}

	@Override
	public void hitWall(ServerLevel level, Vec3 at) {
		EarthFx.breakRock(level, at, 10, block());
		discard();
	}

	@Override
	protected void affect(ServerLevel level, Entity target) {
		Vec3 v = getDeltaMovement().normalize();
		target.push(v.x * KNOCKBACK, 0.1, v.z * KNOCKBACK);
		target.needsSync = true;
	}

	@Override
	protected void impact(ServerLevel level, HitResult hit) {
		EarthFx.breakRock(level, hit.getLocation(), 12, block());
	}
}
