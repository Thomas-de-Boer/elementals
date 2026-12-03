package com.elementals.entity;

import com.elementals.ability.water.WaterFx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Base for thrown bending projectiles (Water Ball, Ice Shard). They are not saved with the world.
 * A Water Wall stops them from the front or lets them through, see {@link #wallReaction()}.
 */
public abstract class BendingProjectile extends ThrowableItemProjectile {
	/** Projectiles that fly this long without hitting anything disappear. */
	private static final int MAX_AGE = 5 * 20;

	/** What a Water Wall does to a bending projectile flying into its front. See docs/Bending Styles/Water Abilities/Water Wall.md. */
	public enum WallReaction {
		/** Stopped at the wall. */
		BLOCKED,
		/** Breaks through, but does less damage ({@link #PIERCE_DAMAGE}). */
		PIERCE
	}

	/** Damage left after breaking through a Water Wall. */
	public static final float PIERCE_DAMAGE = 0.5f;

	private float damage;
	/** The ability that made it (for the hit bonus, see AbilityLevels), or null. */
	private com.elementals.ability.Ability ability;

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

	/** Remembers the ability that made it, so a hit trains that ability. */
	public BendingProjectile fromAbility(com.elementals.ability.Ability ability) {
		this.ability = ability;
		return this;
	}

	/** How a Water Wall treats this projectile. Water is stopped; hard things like ice break through. */
	public WallReaction wallReaction() {
		return WallReaction.BLOCKED;
	}

	/** Stopped by a Water Wall (or an Ice Wall) at {@code at}: splashes into it. */
	public void hitWall(ServerLevel level, Vec3 at) {
		WaterFx.splash(level, at, 8);
		discard();
	}

	/** How much this cracks an Ice Wall, in thirds of a hit (see WaterWallEntity): water is a small hit, hard things a big one. */
	public int iceDamage() {
		return WaterWallEntity.SMALL_HIT;
	}

	/** Broke through a Water Wall: it hits softer. */
	public void pierceWall() {
		damage *= PIERCE_DAMAGE;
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
		if (ability != null && getOwner() instanceof net.minecraft.server.level.ServerPlayer player) com.elementals.bending.AbilityLevels.hit(player, ability);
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
