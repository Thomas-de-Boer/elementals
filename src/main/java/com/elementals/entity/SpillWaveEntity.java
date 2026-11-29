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

import java.util.BitSet;

/**
 * A spilled water ability: a ring of water cubes spreading out up to 15 blocks from where the caster stood, then
 * falling apart. It follows the terrain (see {@link SpillFlow}): down but never up, faster downhill, pouring over
 * edges, splashing back against blocks, pooling in dips. It gets thinner as it spreads. Everyone touching it is
 * slowed while they touch it, the caster too. Nothing else happens. The client draws it as water cubes.
 * See docs/Bending Styles/Water Abilities.md (Wrong sequences).
 */
public class SpillWaveEntity extends Entity {
	public static final double MAX_RADIUS = 15;
	/** How thick the ring is, and how high near the start. */
	public static final double BAND = 0.55;
	public static final double HEIGHT = 0.5;
	/** A part of the wave that stopped fades out over this many ticks. */
	public static final int FADE_TICKS = 10;
	/** Pools stay this much longer than the wave, fading out over that time. */
	public static final int POOL_EXTRA_TICKS = 10;
	/** Slowness II while touching, kept short so it ends right after you're out. */
	private static final int SLOW_TICKS = 3;
	private static final int SLOW_AMPLIFIER = 1;

	private SpillFlow flow;
	/** Client side: which splashes (bounces, then landings) were already played. */
	public final BitSet clientPlayed = new BitSet();

	public SpillWaveEntity(EntityType<? extends SpillWaveEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	/** How the water runs over the terrain here (worked out on first use). */
	public SpillFlow flow() {
		if (flow == null) flow = SpillFlow.compute(level(), position(), MAX_RADIUS);
		return flow;
	}

	/** When the whole wave, pools included, is gone. */
	public double lifeTicks() {
		return flow().endTick() + FADE_TICKS + POOL_EXTRA_TICKS;
	}

	/** True while the pool exists: from when the wave reaches it until the end. */
	public boolean poolActive(SpillFlow.Pool pool, double age) {
		return age >= pool.arrival() && age <= lifeTicks();
	}

	/** Wave height at this distance: about half a block near the start, thinner far out. */
	public static double heightAt(double dist) {
		return HEIGHT * (0.3 + 0.7 * Math.max(0, 1 - dist / MAX_RADIUS));
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		if (tickCount > lifeTicks()) {
			discard();
			return;
		}
		SpillFlow flow = flow();
		double r = MAX_RADIUS;
		AABB area = new AABB(getX() - r - 1, getY() - 6, getZ() - r - 1, getX() + r + 1, getY() + HEIGHT + 1, getZ() + r + 1);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area, e -> e.isAlive() && !e.isSpectator())) {
			if (touchesWave(e, flow) || touchesPool(e, flow)) {
				e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SLOW_TICKS, SLOW_AMPLIFIER, false, false, false));
			}
		}
	}

	private boolean touchesWave(LivingEntity e, SpillFlow flow) {
		int ray = flow.ray(e.getX(), e.getZ());
		if (flow.stoppedFor(ray, tickCount) > FADE_TICKS) return false;
		double front = flow.front(ray, tickCount);
		double dist = Math.hypot(e.getX() - getX(), e.getZ() - getZ());
		double half = e.getBbWidth() / 2;
		if (dist - half > front || dist + half < front - BAND) return false;
		double base = flow.levelAt(ray, Math.max(0, Math.min(front - BAND / 2, dist)));
		return !Double.isNaN(base) && e.getBoundingBox().minY <= base + heightAt(dist) && e.getBoundingBox().maxY >= base;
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
