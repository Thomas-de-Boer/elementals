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
 * each other while going up, then glide smoothly into circling the owner and guard them: they lash out at anything
 * that comes within 10 blocks (not the owner, not their tamed animals). Each lash: 1.5 hearts and fire, at most once
 * every 1.5 seconds per dragon. They stay 10 seconds at level 1 up to 20 at level 50; then they fly up in a spiral
 * and explode into a big ball of fire 20 blocks above the owner (just for show: no damage, no block damage). They are
 * 1x the size at level 1 up to 4x at level 50 (bodies, and how far out and high they circle). One set per player.
 * See docs/Bending Styles/Fire/Fire Abilities/Dancing Dragon.md.
 */
public class DancingDragonEntity extends Entity {
	private static final EntityDataAccessor<Integer> DATA_OWNER = SynchedEntityData.defineId(DancingDragonEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_DRAGONS = SynchedEntityData.defineId(DancingDragonEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_LIFE = SynchedEntityData.defineId(DancingDragonEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> DATA_SIZE = SynchedEntityData.defineId(DancingDragonEntity.class, EntityDataSerializers.FLOAT);
	/** Per dragon: the entity it is lashing at (-1 for none) and the tick the lash started. */
	private static final EntityDataAccessor<Integer> DATA_TARGET_0 = SynchedEntityData.defineId(DancingDragonEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_TARGET_1 = SynchedEntityData.defineId(DancingDragonEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_LASH_0 = SynchedEntityData.defineId(DancingDragonEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_LASH_1 = SynchedEntityData.defineId(DancingDragonEntity.class, EntityDataSerializers.INT);

	/**
	 * The spiral up out of the hands, gliding into the circle, the spiral up at the end (ticks), lash timing (ticks)
	 * and how long a lash takes.
	 */
	public static final int RISE_TICKS = 30, SETTLE_TICKS = 25, END_TICKS = 45, LASH_COOLDOWN = 30, LASH_TICKS = 15;
	/** Where the rise starts: above your head, so you can see them start (2026-12-11, was 1.2: at your hands). */
	private static final double START_HEIGHT = 3.8;
	/** Lashes are slower (15 ticks, was 10) and the head twirls on the way (drawn by the client, 2026-12-11). */
	/** The guard range, and how high above the owner they explode at the end. */
	public static final double GUARD_RANGE = 10, END_HEIGHT = 20;
	/** Turning speed (radians per tick): rising, circling, and how much faster it gets per tick at the end. */
	private static final double RISE_SPIN = 0.45, CIRCLE_SPIN = 0.09, END_SPIN_UP = 0.008;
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

	public static void summon(ServerPlayer player, Ability ability, int dragons, int life, float damage, float size) {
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
		d.entityData.set(DATA_SIZE, size);
		d.setPos(player.position());
		player.level().addFreshEntity(d);
		DRAGONS.put(player.getUUID(), d);
		player.level().playSound(null, player.getX(), player.getY() + 1.5, player.getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 0.35f, 1.6f);
	}

	public int ownerId() {
		return entityData.get(DATA_OWNER);
	}

	public int dragons() {
		return entityData.get(DATA_DRAGONS);
	}

	/** Ticks until they leave for the spiral up at the end. */
	public int life() {
		return entityData.get(DATA_LIFE);
	}

	/** 1 at level 1 up to 4 at level 50. */
	public float size() {
		return entityData.get(DATA_SIZE);
	}

	/** Ends the guard now: they leave for the spiral up and the explosion (for the tests). */
	public void finish() {
		entityData.set(DATA_LIFE, Math.min(life(), tickCount));
	}

	/** The entity dragon {@code i} is lashing at, or -1. */
	public int target(int i) {
		return entityData.get(i == 0 ? DATA_TARGET_0 : DATA_TARGET_1);
	}

	/** The tick dragon {@code i}'s lash started. */
	public int lashStart(int i) {
		return entityData.get(i == 0 ? DATA_LASH_0 : DATA_LASH_1);
	}

	/** How far out and how high they circle the owner, for a size. */
	public static double circleRadius(double size) {
		return 2.4 + 1.2 * (size - 1);
	}

	public static double circleHeight(double size) {
		return 2.4 + 0.8 * (size - 1);
	}

	/**
	 * Where dragon {@code i}'s head is (without a lash), {@code age} ticks after it was summoned, around {@code base}
	 * (the owner's feet): spiraling up out of the hands around each other, gliding into the circle around the owner,
	 * circling, and after {@code life} ticks spiraling up to explode {@link #END_HEIGHT} blocks above.
	 */
	public static Vec3 headPosition(Vec3 base, float yaw, int i, double age, double size, int life) {
		double side = i == 0 ? 0 : Math.PI;
		if (age <= life) return base.add(path(yaw, side, age, size));
		// The end: from where they were, faster and faster round, the circle closing, up to the explosion.
		double u = Math.min(1, (age - life) / END_TICKS);
		double e = age - life;
		double a = angle(side, life) + CIRCLE_SPIN * e + 0.5 * END_SPIN_UP * e * e;
		double r0 = radius(life, size), h0 = height(side, life, size);
		double r = r0 + (0.6 * size - r0) * u * u * (3 - 2 * u);
		Vec3 front = front(yaw, life);
		Vec3 start = front.scale(1 - u);
		return base.add(start).add(Math.cos(a) * r, h0 + (END_HEIGHT - h0) * u * u, Math.sin(a) * r);
	}

	/** The point where they explode at the end. */
	public static Vec3 endPoint(Vec3 base) {
		return base.add(0, END_HEIGHT, 0);
	}

	private static Vec3 path(float yaw, double side, double age, double size) {
		double a = angle(side, age), r = radius(age, size);
		return front(yaw, age).add(Math.cos(a) * r, height(side, age, size), Math.sin(a) * r);
	}

	/** Rising, they start a bit in front of the hands. */
	private static Vec3 front(float yaw, double age) {
		double k = Math.min(1, age / RISE_TICKS);
		return new Vec3(-Math.sin(Math.toRadians(yaw)), 0, Math.cos(Math.toRadians(yaw))).scale(0.6 * (1 - k));
	}

	/** The angle round the owner: the turning slows down smoothly from the rise to the circling. */
	private static double angle(double side, double age) {
		if (age < RISE_TICKS) return side + RISE_SPIN * age;
		double t = age - RISE_TICKS;
		double settled = RISE_SPIN * RISE_TICKS + (RISE_SPIN + CIRCLE_SPIN) / 2 * SETTLE_TICKS;
		if (t < SETTLE_TICKS) return side + RISE_SPIN * RISE_TICKS + RISE_SPIN * t - (RISE_SPIN - CIRCLE_SPIN) * t * t / (2.0 * SETTLE_TICKS);
		return side + settled + CIRCLE_SPIN * (t - SETTLE_TICKS);
	}

	private static double radius(double age, double size) {
		if (age < RISE_TICKS) return 0.5 + 0.7 * age / RISE_TICKS;
		double t = age - RISE_TICKS;
		if (t >= SETTLE_TICKS) return circleRadius(size);
		return hermite(1.2, 0.7 / RISE_TICKS * SETTLE_TICKS, circleRadius(size), 0, t / SETTLE_TICKS);
	}

	private static double height(double side, double age, double size) {
		double top = Math.max(circleHeight(size) + 1.4, START_HEIGHT + 1.5);
		if (age < RISE_TICKS) return START_HEIGHT + (top - START_HEIGHT) * age / RISE_TICKS;
		double t = age - RISE_TICKS;
		double bob = 0.7 * (1 + 0.3 * (size - 1));
		if (t < SETTLE_TICKS) {
			return hermite(top, (top - START_HEIGHT) / RISE_TICKS * SETTLE_TICKS, circleHeight(size), bob * 0.11 * Math.cos(side) * SETTLE_TICKS, t / SETTLE_TICKS);
		}
		return circleHeight(size) + Math.sin((t - SETTLE_TICKS) * 0.11 + side) * bob;
	}

	/** A smooth curve from {@code p0} (going {@code m0} per unit) to {@code p1} (going {@code m1}), {@code u} from 0 to 1. */
	private static double hermite(double p0, double m0, double p1, double m1, double u) {
		double u2 = u * u, u3 = u2 * u;
		return (2 * u3 - 3 * u2 + 1) * p0 + (u3 - 2 * u2 + u) * m0 + (-2 * u3 + 3 * u2) * p1 + (u3 - u2) * m1;
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		ServerPlayer player = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
		if (player == null || !player.isAlive() || player.level() != level) {
			if (player != null) FireFx.smoke(level, player.position().add(0, 2.4, 0), 20);
			discard();
			return;
		}
		setPos(player.position());
		if (tickCount >= life() + END_TICKS) {
			// The big ball of fire up high, just for show.
			FireFx.explosion(level, endPoint(player.position()), (float) (2.5 + size() - 1), 0);
			FireFx.shake(level, player.position(), FireFx.SHAKE_MEDIUM);
			discard();
			return;
		}
		if (tickCount == life()) level.playSound(null, getX(), getY() + 3, getZ(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 1f, 1.4f);
		// Spiraling up at the end: no more lashes.
		if (tickCount >= life()) return;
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
		builder.define(DATA_SIZE, 1f);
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
