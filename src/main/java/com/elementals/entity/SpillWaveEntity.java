package com.elementals.entity;

import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;

/**
 * A spilled water ability: a ring of water cubes spreading out along the ground from where the caster stood, then
 * falling apart. Everyone touching it is slowed while they touch it, the caster too. Nothing else happens.
 * The client draws it as water cubes. See docs/Bending Styles/Water Abilities.md (Wrong sequences).
 */
public class SpillWaveEntity extends Entity {
	public static final double BLOCKS_PER_TICK = 3.5 / 20;
	public static final double MAX_RADIUS = 5;
	/** How thick the ring is, and how high. */
	public static final double BAND = 0.55;
	public static final double HEIGHT = 0.5;
	public static final int GROW_TICKS = (int) Math.ceil(MAX_RADIUS / BLOCKS_PER_TICK);
	public static final int FADE_TICKS = 10;
	/** Slowness II while touching, kept short so it ends right after you're out. */
	private static final int SLOW_TICKS = 3;
	private static final int SLOW_AMPLIFIER = 1;

	public SpillWaveEntity(EntityType<? extends SpillWaveEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	public static double radius(float age) {
		return Math.min(MAX_RADIUS, age * BLOCKS_PER_TICK);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		if (tickCount > GROW_TICKS + FADE_TICKS) {
			discard();
			return;
		}
		if (tickCount > GROW_TICKS) return;
		double r = radius(tickCount);
		AABB area = new AABB(getX() - r - 1, getY() - 0.5, getZ() - r - 1, getX() + r + 1, getY() + HEIGHT + 0.5, getZ() + r + 1);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area, e -> e.isAlive() && !e.isSpectator())) {
			double dist = Math.hypot(e.getX() - getX(), e.getZ() - getZ());
			double half = e.getBbWidth() / 2;
			boolean touches = dist - half <= r && dist + half >= r - BAND
					&& e.getBoundingBox().minY <= getY() + HEIGHT && e.getBoundingBox().maxY >= getY();
			if (touches) e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SLOW_TICKS, SLOW_AMPLIFIER, false, false, false));
		}
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}

	@Override
	public PushReaction getPistonPushReaction() {
		return PushReaction.IGNORE_ENTITY;
	}

	@Override
	public boolean isIgnoringBlockTriggers() {
		return true;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return false;
	}
}
