package com.elementals.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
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
import net.minecraft.world.phys.Vec3;

/**
 * A small puddle left behind by a Push &amp; Pull wave. Everyone standing in it is slowed (Slowness II, only while in
 * it), the caster too. It shrinks away at the end. No water block is placed; the client draws it as water cubes.
 * See docs/Bending Styles/Water Abilities/Push &amp; Pull.md.
 */
public class WaterPuddleEntity extends Entity {
	public static final int LIFE_TICKS = 4 * 20;
	/** It shrinks away over the last ticks. */
	public static final int SHRINK_TICKS = 15;
	private static final int SLOW_TICKS = 3;
	private static final int SLOW_AMPLIFIER = 1;

	private static final EntityDataAccessor<Float> DATA_RADIUS = SynchedEntityData.defineId(WaterPuddleEntity.class, EntityDataSerializers.FLOAT);

	public WaterPuddleEntity(EntityType<? extends WaterPuddleEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	public static WaterPuddleEntity create(Level level, Vec3 at, float radius) {
		WaterPuddleEntity puddle = new WaterPuddleEntity(ModEntities.WATER_PUDDLE, level);
		puddle.setPos(at);
		puddle.entityData.set(DATA_RADIUS, radius);
		return puddle;
	}

	public float radius() {
		return entityData.get(DATA_RADIUS);
	}

	/** The radius now (shrinking at the end), with partial ticks. */
	public double radiusNow(float partialTick) {
		double age = tickCount + partialTick;
		double grow = Math.min(1, age / 4);
		double shrink = Math.max(0, Math.min(1, (LIFE_TICKS - age) / SHRINK_TICKS));
		return radius() * grow * shrink;
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		if (tickCount >= LIFE_TICKS) {
			discard();
			return;
		}
		double r = radiusNow(0);
		AABB area = new AABB(getX() - r, getY() - 0.2, getZ() - r, getX() + r, getY() + 0.4, getZ() + r);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area.inflate(0.5), e -> e.isAlive() && !e.isSpectator())) {
			double dist = Math.hypot(e.getX() - getX(), e.getZ() - getZ());
			if (dist > r + e.getBbWidth() / 2 || e.getY() > getY() + 0.4 || e.getBoundingBox().maxY < getY()) continue;
			e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SLOW_TICKS, SLOW_AMPLIFIER, false, false, false));
		}
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_RADIUS, 0.6f);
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
