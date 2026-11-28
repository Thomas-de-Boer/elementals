package com.elementals.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Base for thrown bending projectiles (Water Ball, Ice Shard). They are not saved with the world.
 * Bent water doesn't stop them (see {@code BentBlocks}).
 */
public abstract class BendingProjectile extends ThrowableItemProjectile {
	/** Projectiles that fly this long without hitting anything disappear. */
	private static final int MAX_AGE = 5 * 20;

	private float damage;

	protected BendingProjectile(EntityType<? extends BendingProjectile> type, Level level) {
		super(type, level);
	}

	protected BendingProjectile(EntityType<? extends BendingProjectile> type, LivingEntity owner, Level level, float damage) {
		super(type, owner, level, ItemStack.EMPTY);
		this.damage = damage;
	}

	@Override
	public void tick() {
		super.tick();
		if (!level().isClientSide() && tickCount > MAX_AGE) discard();
	}

	/** Effect on the entity that was hit, after the damage. */
	protected void affect(ServerLevel level, Entity target) {
	}

	/** Particles and sound where the projectile hit something. */
	protected abstract void impact(ServerLevel level, HitResult hit);

	@Override
	protected void onHitEntity(EntityHitResult hitResult) {
		super.onHitEntity(hitResult);
		if (!(level() instanceof ServerLevel level)) return;
		Entity target = hitResult.getEntity();
		target.hurtServer(level, damageSources().thrown(this, getOwner()), damage);
		affect(level, target);
	}

	@Override
	protected void onHit(HitResult hitResult) {
		super.onHit(hitResult);
		if (level() instanceof ServerLevel level) {
			impact(level, hitResult);
			discard();
		}
	}
}
