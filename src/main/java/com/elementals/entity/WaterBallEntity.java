package com.elementals.entity;

import com.elementals.ability.water.WaterFx;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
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

/**
 * A thrown ball of water. Puts out burning mobs and fire where it lands.
 * The client draws it as a wobbling ball of water cubes (see docs/Tech/Water Rendering.md).
 */
public class WaterBallEntity extends BendingProjectile {
	/** Radius of the drawn ball, in blocks. */
	public static final double RADIUS = 0.4;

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
	protected void affect(ServerLevel level, Entity target) {
		target.extinguishFire();
	}

	@Override
	protected void impact(ServerLevel level, HitResult hit) {
		Vec3 at = hit.getLocation();
		WaterFx.splash(level, at, 30);
		// Put out fire where it lands.
		for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(at).offset(-1, -1, -1), BlockPos.containing(at).offset(1, 1, 1))) {
			if (level.getBlockState(pos).is(BlockTags.FIRE)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		}
	}
}
