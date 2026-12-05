package com.elementals.entity;

import com.elementals.ability.Ability;
import com.elementals.ability.fire.FireFx;
import com.elementals.bending.AbilityLevels;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Dancing Dragon: two flame dragons (one red-orange, one yellow-gold) fly out of the owner's hands spiraling around
 * each other while going up, then guard the owner: they circle around them and lash out at anything that comes within
 * 10 blocks (not the owner, not their tamed animals). Each lash: 1.5 hearts and fire, at most once every 1.5 seconds
 * per dragon. They stay 10 seconds at level 1 up to 20 at level 50. One set per player.
 * See docs/Bending Styles/Fire/Fire Abilities/Dancing Dragon.md.
 */
public class DancingDragonEntity extends Entity {
	private static final EntityDataAccessor<Integer> DATA_OWNER = SynchedEntityData.defineId(DancingDragonEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_DRAGONS = SynchedEntityData.defineId(DancingDragonEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_LIFE = SynchedEntityData.defineId(DancingDragonEntity.class, EntityDataSerializers.INT);
	/** Per dragon: the entity it is lashing at (-1 for none) and the tick the lash started. */
	private static final EntityDataAccessor<Integer> DATA_TARGET_0 = SynchedEntityData.defineId(DancingDragonEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_TARGET_1 = SynchedEntityData.defineId(DancingDragonEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_LASH_0 = SynchedEntityData.defineId(DancingDragonEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_LASH_1 = SynchedEntityData.defineId(DancingDragonEntity.class, EntityDataSerializers.INT);

	/** The spiral up out of the hands (ticks), the guard range, lash timing (ticks) and how long a lash takes. */
	public static final int RISE_TICKS = 30, LASH_COOLDOWN = 30, LASH_TICKS = 10;
	public static final double GUARD_RANGE = 10;
	private static final float BURN_SECONDS = 3;

	private static final Map<UUID, DancingDragonEntity> DRAGONS = new HashMap<>();

	private UUID owner;
	private Ability ability;
	private float damage;
	private final int[] nextLash = new int[2];

	public DancingDragonEntity(EntityType<? extends DancingDragonEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	public static void summon(ServerPlayer player, Ability ability, int dragons, int life, float damage) {
		DancingDragonEntity old = DRAGONS.remove(player.getUUID());
		if (old != null) old.discard();
		DancingDragonEntity d = new DancingDragonEntity(ModEntities.DANCING_DRAGON, player.level());
		d.owner = player.getUUID();
		d.ability = ability;
		d.damage = damage;
		d.nextLash[0] = d.nextLash[1] = RISE_TICKS;
		d.entityData.set(DATA_OWNER, player.getId());
		d.entityData.set(DATA_DRAGONS, dragons);
		d.entityData.set(DATA_LIFE, life);
		d.setPos(player.position());
		player.level().addFreshEntity(d);
		DRAGONS.put(player.getUUID(), d);
	}

	public int ownerId() {
		return entityData.get(DATA_OWNER);
	}

	public int dragons() {
		return entityData.get(DATA_DRAGONS);
	}

	public int life() {
		return entityData.get(DATA_LIFE);
	}

	/** The entity dragon {@code i} is lashing at, or -1. */
	public int target(int i) {
		return entityData.get(i == 0 ? DATA_TARGET_0 : DATA_TARGET_1);
	}

	/** The tick dragon {@code i}'s lash started. */
	public int lashStart(int i) {
		return entityData.get(i == 0 ? DATA_LASH_0 : DATA_LASH_1);
	}

	/**
	 * Where dragon {@code i}'s head is (without a lash), {@code age} ticks after it was summoned, around {@code base}
	 * (the owner's feet): first spiraling up out of the hands around each other, then circling the owner.
	 */
	public static Vec3 headPosition(Vec3 base, float yaw, int i, double age) {
		double side = i == 0 ? 0 : Math.PI;
		if (age < RISE_TICKS) {
			double k = age / RISE_TICKS;
			double a = age * 0.45 + side;
			double r = 0.5 + 0.7 * k;
			Vec3 front = new Vec3(-Math.sin(Math.toRadians(yaw)), 0, Math.cos(Math.toRadians(yaw))).scale(0.6 * (1 - k));
			return base.add(front).add(Math.cos(a) * r, 1.2 + 2.6 * k, Math.sin(a) * r);
		}
		double t = age - RISE_TICKS;
		double a = t * 0.09 + side + RISE_TICKS * 0.45;
		return base.add(Math.cos(a) * 2.4, 2.4 + Math.sin(t * 0.11 + side) * 0.7, Math.sin(a) * 2.4);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		ServerPlayer player = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
		if (player == null || !player.isAlive() || player.level() != level || tickCount > life()) {
			if (player != null) FireFx.smoke(level, player.position().add(0, 2.4, 0), 20);
			discard();
			return;
		}
		setPos(player.position());
		for (int i = 0; i < dragons(); i++) {
			// The lash lands halfway.
			int target = target(i);
			if (target >= 0 && tickCount - lashStart(i) == LASH_TICKS / 2) {
				Entity e = level.getEntity(target);
				if (e instanceof LivingEntity living && living.isAlive()) {
					living.hurtServer(level, player.damageSources().playerAttack(player), damage);
					living.igniteForSeconds(BURN_SECONDS);
					FireFx.burst(level, living.getBoundingBox().getCenter(), 0.6f);
					if (ability != null) AbilityLevels.hit(player, ability);
				}
			}
			if (target >= 0 && tickCount - lashStart(i) >= LASH_TICKS) entityData.set(i == 0 ? DATA_TARGET_0 : DATA_TARGET_1, -1);
			if (tickCount < nextLash[i] || target(i) >= 0) continue;
			LivingEntity prey = nearest(level, player, i);
			if (prey == null) continue;
			entityData.set(i == 0 ? DATA_TARGET_0 : DATA_TARGET_1, prey.getId());
			entityData.set(i == 0 ? DATA_LASH_0 : DATA_LASH_1, tickCount);
			nextLash[i] = tickCount + LASH_COOLDOWN;
			level.playSound(null, prey.getX(), prey.getY(), prey.getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.8f, 0.7f);
		}
		if (tickCount % 20 == 0) level.playSound(null, getX(), getY() + 2, getZ(), SoundEvents.BLAZE_BURN, SoundSource.PLAYERS, 0.5f, 0.6f);
	}

	/** The nearest thing within guard range that dragon {@code i} may lash (not one the other dragon is lashing). */
	private LivingEntity nearest(ServerLevel level, ServerPlayer player, int i) {
		int other = target(1 - i);
		LivingEntity best = null;
		double bestDist = GUARD_RANGE * GUARD_RANGE;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(GUARD_RANGE),
				e -> e != player && e.isAlive() && !e.isSpectator() && !(e instanceof ArmorStand))) {
			if (e.getId() == other) continue;
			if (e instanceof OwnableEntity pet && player.getUUID().equals(pet.getOwnerReference() == null ? null : pet.getOwnerReference().getUUID())) continue;
			double d = e.distanceToSqr(player);
			if (d < bestDist) {
				bestDist = d;
				best = e;
			}
		}
		return best;
	}

	@Override
	public void remove(Entity.RemovalReason reason) {
		if (owner != null) DRAGONS.remove(owner, this);
		super.remove(reason);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_OWNER, -1);
		builder.define(DATA_DRAGONS, 2);
		builder.define(DATA_LIFE, 200);
		builder.define(DATA_TARGET_0, -1);
		builder.define(DATA_TARGET_1, -1);
		builder.define(DATA_LASH_0, 0);
		builder.define(DATA_LASH_1, 0);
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
