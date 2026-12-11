package com.elementals.entity;

import com.elementals.ability.air.AirFx;
import com.elementals.air.AirSpin;
import com.elementals.chi.Chi;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Tornado Shield: a tornado spinning around its owner while they hold left click (chi per second, 20 seconds at
 * most). Projectiles of every kind and mobs caught in it spin up to the top and are flung out in an outward
 * direction. See docs/Bending Styles/Air Abilities/Tornado Shield.md.
 */
public class TornadoShieldEntity extends Entity {
	private static final EntityDataAccessor<Integer> DATA_OWNER = SynchedEntityData.defineId(TornadoShieldEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_ENDING = SynchedEntityData.defineId(TornadoShieldEntity.class, EntityDataSerializers.BOOLEAN);
	/** How much bigger than at level 1 (1 to 2). */
	private static final EntityDataAccessor<Float> DATA_SCALE = SynchedEntityData.defineId(TornadoShieldEntity.class, EntityDataSerializers.FLOAT);

	public static final int MAX_HOLD_TICKS = 20 * 20;
	public static final float CHI_PER_SECOND = 5f;
	/** Its radius and height at level 1 (twice that at level 50), and how long it takes to spin up and die down (ticks). */
	public static final double RADIUS = 2, HEIGHT = 4;
	public static final int GROW_TICKS = 6, END_TICKS = 8;
	/** Projectiles flying towards you are caught this much further out, so fast arrows can't skip past it in one tick. */
	private static final double CATCH_PROJECTILES = 1.5;
	private static final double TURN = 0.4, RISE = 0.22, FLING = 1.3;

	/** Server side: each player's shield. */
	private static final Map<UUID, TornadoShieldEntity> SHIELDS = new HashMap<>();

	private UUID owner;
	private int maxTicks = MAX_HOLD_TICKS;
	private int endedAt = -1;
	private final AirSpin spin = new AirSpin();

	public TornadoShieldEntity(EntityType<? extends TornadoShieldEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	public static void init() {
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			TornadoShieldEntity s = SHIELDS.remove(handler.getPlayer().getUUID());
			if (s != null) s.discard();
		});
	}

	/** Spins up a shield around {@code player} (one at a time), lasting at most {@code maxTicks}. */
	public static void raise(ServerPlayer player, int maxTicks, float scale) {
		TornadoShieldEntity old = SHIELDS.remove(player.getUUID());
		if (old != null) old.discard();
		TornadoShieldEntity s = new TornadoShieldEntity(ModEntities.TORNADO_SHIELD, player.level());
		s.owner = player.getUUID();
		s.maxTicks = maxTicks;
		s.entityData.set(DATA_OWNER, player.getId());
		s.entityData.set(DATA_SCALE, scale);
		s.setPos(player.position());
		player.level().addFreshEntity(s);
		SHIELDS.put(player.getUUID(), s);
	}

	/** True while the player holds up a shield (chi doesn't regenerate then). */
	public static boolean isHolding(ServerPlayer player) {
		TornadoShieldEntity s = SHIELDS.get(player.getUUID());
		return s != null && s.endedAt < 0;
	}

	public int ownerId() {
		return entityData.get(DATA_OWNER);
	}

	public double radius() {
		return RADIUS * entityData.get(DATA_SCALE);
	}

	public double height() {
		return HEIGHT * entityData.get(DATA_SCALE);
	}

	public boolean ending() {
		return entityData.get(DATA_ENDING);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		ServerPlayer player = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
		boolean ownerHere = player != null && player.isAlive() && player.level() == level;
		if (ownerHere) setPos(player.position());
		if (endedAt >= 0) {
			if (tickCount - endedAt >= END_TICKS) discard();
			return;
		}
		if (!ownerHere || tickCount > maxTicks || !WaterWallEntity.holdsClick(player) || !Chi.tryUse(player, CHI_PER_SECOND / 20f)) {
			end();
			return;
		}
		// Slower while it spins, so you can't just run up to someone with it (Slowness III).
		player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, 5, 2, false, false, true));
		Vec3 base = position();
		double radius = radius(), height = height(), catchProjectiles = radius + CATCH_PROJECTILES;
		AABB area = new AABB(base.x - catchProjectiles, base.y - 1, base.z - catchProjectiles,
				base.x + catchProjectiles, base.y + height + 1, base.z + catchProjectiles);
		for (Entity e : level.getEntities(this, area, e -> e != player && e.isAlive() && !e.isSpectator())) {
			Vec3 rel = e.position().subtract(base);
			double d = rel.horizontalDistance();
			if (rel.y < -1 || rel.y > height + 0.5 || !spin.canCatch(e)) continue;
			if (e instanceof Projectile proj) {
				if (proj.getOwner() == player) continue;
				// Arrows stuck in the ground (barely moving) stay where they are.
				if (proj instanceof AbstractArrow && proj.getDeltaMovement().lengthSqr() < 0.01) continue;
				// Close, or coming at you from a little further out.
				boolean incoming = proj.getDeltaMovement().dot(rel) < 0;
				if (d <= radius + 0.6 || (incoming && d <= catchProjectiles)) spin.catchEntity(e, base);
			} else if (e instanceof LivingEntity && d <= radius + e.getBbWidth() / 2 + 0.3) {
				spin.catchEntity(e, base);
			}
		}
		spin.step(base, radius, height, TURN / entityData.get(DATA_SCALE), RISE * entityData.get(DATA_SCALE), FLING, 1, e -> {
		});
		if (tickCount % 8 == 0) AirFx.whoosh(level, base.add(0, 1.5, 0), 0.7f);
	}

	/** The shield dies down: everything caught drops out. */
	private void end() {
		if (endedAt >= 0) return;
		endedAt = tickCount;
		entityData.set(DATA_ENDING, true);
		spin.releaseAll();
		SHIELDS.remove(owner, this);
	}

	@Override
	public void remove(Entity.RemovalReason reason) {
		spin.releaseAll();
		if (owner != null) SHIELDS.remove(owner, this);
		super.remove(reason);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_OWNER, -1);
		builder.define(DATA_ENDING, false);
		builder.define(DATA_SCALE, 1f);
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
