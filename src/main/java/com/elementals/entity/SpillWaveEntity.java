package com.elementals.entity;

import com.elementals.water.SpillFlow;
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
 * A spilled water ability: a ring of water cubes spreading out from where the caster stood, then falling apart.
 * It follows the ground: down slopes and steps but never up, and water stuck in a dip pools there for a moment
 * (see {@link SpillFlow}). Everyone touching it is slowed while they touch it, the caster too. Nothing else happens.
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
	/** Pools stay this much longer than the wave, fading out over that time. */
	public static final int POOL_EXTRA_TICKS = 10;
	public static final int LIFE_TICKS = GROW_TICKS + FADE_TICKS + POOL_EXTRA_TICKS;
	/** Slowness II while touching, kept short so it ends right after you're out. */
	private static final int SLOW_TICKS = 3;
	private static final int SLOW_AMPLIFIER = 1;

	private SpillFlow flow;

	public SpillWaveEntity(EntityType<? extends SpillWaveEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	public static double radius(float age) {
		return Math.min(MAX_RADIUS, age * BLOCKS_PER_TICK);
	}

	/** How the water runs over the terrain here (worked out on first use). */
	public SpillFlow flow() {
		if (flow == null) flow = SpillFlow.compute(level(), position(), MAX_RADIUS);
		return flow;
	}

	/** True while the pool exists: from when the wave reaches it until the end. */
	public static boolean poolActive(SpillFlow.Pool pool, float age) {
		return radius(age) >= pool.distance() && age <= LIFE_TICKS;
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		if (tickCount > LIFE_TICKS) {
			discard();
			return;
		}
		SpillFlow flow = flow();
		double r = radius(tickCount);
		AABB area = new AABB(getX() - r - 1, getY() - 5, getZ() - r - 1, getX() + r + 1, getY() + HEIGHT + 1, getZ() + r + 1);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area, e -> e.isAlive() && !e.isSpectator())) {
			if (touchesWave(e, flow, r) || touchesPool(e, flow)) {
				e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SLOW_TICKS, SLOW_AMPLIFIER, false, false, false));
			}
		}
	}

	private boolean touchesWave(LivingEntity e, SpillFlow flow, double r) {
		if (tickCount > GROW_TICKS) return false;
		double dist = Math.hypot(e.getX() - getX(), e.getZ() - getZ());
		double half = e.getBbWidth() / 2;
		if (dist - half > r || dist + half < r - BAND) return false;
		// Where the ring crosses this entity, at the water level there.
		double ringDist = Math.max(0, Math.min(r - BAND / 2, dist));
		double scale = dist < 1.0E-4 ? 0 : ringDist / dist;
		double base = flow.levelAt(getX() + (e.getX() - getX()) * scale, getZ() + (e.getZ() - getZ()) * scale);
		return !Double.isNaN(base) && e.getBoundingBox().minY <= base + HEIGHT && e.getBoundingBox().maxY >= base;
	}

	private boolean touchesPool(LivingEntity e, SpillFlow flow) {
		for (SpillFlow.Pool pool : flow.pools()) {
			if (!poolActive(pool, tickCount)) continue;
			double dist = Math.hypot(e.getX() - pool.x(), e.getZ() - pool.z());
			if (dist <= SpillFlow.POOL_RADIUS + e.getBbWidth() / 2
					&& e.getBoundingBox().minY <= pool.y() + SpillFlow.POOL_HEIGHT && e.getBoundingBox().maxY >= pool.y()) {
				return true;
			}
		}
		return false;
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
