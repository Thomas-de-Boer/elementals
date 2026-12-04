package com.elementals.entity;

import com.elementals.ability.water.WaterFx;
import com.elementals.water.WaterFxAnchor;
import com.elementals.water.WaterSource;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Water circling a waterbender's waist, ready to attack. At a high level in a water ability (25-30 and up) the water
 * is picked up on the first typed key, right or wrong; the attack then comes out of it when they fire. If the
 * sequence ends without it (burned, nothing happened) or they die or leave, it falls and splashes. The client draws
 * it as a ring of water cubes. See docs/Bending Styles/Water Abilities.md "Where the water comes from".
 */
public class WaterOrbitEntity extends Entity {
	/** How it leaves the ring when the attack fires (see {@link #take}). */
	public enum Exit {
		/** The ring opens where the rings cross in front and unspools into the attack. */
		UNSPOOL,
		/** The same, and the water freezes where it leaves the ring (ice abilities). */
		UNSPOOL_ICE,
		/** The whole ring drops down in front of you and spreads out (Push &amp; Pull). */
		FALL
	}

	/** Ticks the ring takes to empty into the attack (suggested 0.35 s). */
	public static final int DRAIN_TICKS = 7;
	/** Tilt of the two rings (opposite ways), so they cross in front of you and behind you. */
	public static final double TILT = Math.toRadians(20);


	private static final EntityDataAccessor<Integer> DATA_OWNER = SynchedEntityData.defineId(WaterOrbitEntity.class, EntityDataSerializers.INT);
	/** Ticks the water takes to fly from the source to the ring (the ring fills up meanwhile). */
	private static final EntityDataAccessor<Integer> DATA_ARRIVE = SynchedEntityData.defineId(WaterOrbitEntity.class, EntityDataSerializers.INT);
	/** The ability level: the ring's size. */
	private static final EntityDataAccessor<Integer> DATA_LEVEL = SynchedEntityData.defineId(WaterOrbitEntity.class, EntityDataSerializers.INT);
	/** When the attack took the water (tick count, -1 while it circles), how it leaves, and the exit direction (yaw, degrees). */
	private static final EntityDataAccessor<Integer> DATA_TAKEN = SynchedEntityData.defineId(WaterOrbitEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_EXIT = SynchedEntityData.defineId(WaterOrbitEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> DATA_EXIT_YAW = SynchedEntityData.defineId(WaterOrbitEntity.class, EntityDataSerializers.FLOAT);

	/** Server side: each player's circling water. */
	private static final Map<UUID, WaterOrbitEntity> ORBITS = new HashMap<>();

	private UUID owner;
	private WaterSource.Kind sourceKind = WaterSource.Kind.WORLD;

	public WaterOrbitEntity(EntityType<? extends WaterOrbitEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	/** Picks the water up from {@code source} and lets it circle the player. */
	public static void start(ServerPlayer player, WaterSource.Found source, int abilityLevel) {
		ServerLevel level = player.level();
		WaterOrbitEntity orbit = new WaterOrbitEntity(ModEntities.WATER_ORBIT, level);
		orbit.owner = player.getUUID();
		orbit.sourceKind = source.kind();
		orbit.setPos(player.position());
		orbit.entityData.set(DATA_LEVEL, abilityLevel);
		Vec3 ring = player.position().add(0, height(abilityLevel), 0);
		int ticks = (int) Math.max(3, Math.min(10, Math.round(source.from().distanceTo(ring))));
		orbit.entityData.set(DATA_OWNER, player.getId());
		orbit.entityData.set(DATA_ARRIVE, ticks);
		if (!level.addFreshEntity(orbit)) return;
		ORBITS.put(player.getUUID(), orbit);
		WaterFx.stream(level, source.from(), ring, ticks / 20f, player, WaterFxAnchor.BENDING_POINT);
	}

	/** The player's circling water, if any (server side). */
	public static Optional<WaterOrbitEntity> of(ServerPlayer player) {
		WaterOrbitEntity orbit = ORBITS.get(player.getUUID());
		return orbit == null || orbit.isRemoved() ? Optional.empty() : Optional.of(orbit);
	}

	/** Where the water came from (a bucket or the pouch is used up when the attack fires). */
	public WaterSource.Kind sourceKind() {
		return sourceKind;
	}

	public int ownerId() {
		return entityData.get(DATA_OWNER);
	}

	/** Client: how full the ring is (0 to 1) while the water arrives. */
	public double filled(float partialTick) {
		return Math.min(1, (tickCount + partialTick) / Math.max(1, entityData.get(DATA_ARRIVE)));
	}

	/** 0 at level 30 (or below), 1 at level 50: how far the ring has grown. */
	public static double growth(int level) {
		return Math.max(0, Math.min(1, (level - 30) / 20.0));
	}

	/** Ring radius: 1.1 blocks at level 30, 3 at level 50 (suggested). */
	public static double radius(int level) {
		return 1.1 + 1.9 * growth(level);
	}

	/** Height of the ring's middle above the feet: the waist, a little higher when it is big (so it clears the ground). */
	public static double height(int level) {
		return 1.0 + 0.3 * growth(level);
	}

	/** Thickness of the ring band: about twice as thick at level 50. */
	public static double thickness(int level) {
		return 0.15 + 0.13 * growth(level);
	}

	/** How much of the second ring there is: none below level 40, all of it at 50. */
	public static double secondRing(int level) {
		return Math.max(0, Math.min(1, (level - 40) / 10.0));
	}

	public int abilityLevel() {
		return entityData.get(DATA_LEVEL);
	}

	/** Client: how far it has emptied into the attack (0 to 1), or -1 while it still circles. */
	public double drained(float partialTick) {
		int taken = entityData.get(DATA_TAKEN);
		if (taken < 0) return -1;
		return Math.min(1, (tickCount - taken + partialTick) / DRAIN_TICKS);
	}

	public Exit exit() {
		return Exit.values()[Math.max(0, Math.min(Exit.values().length - 1, entityData.get(DATA_EXIT)))];
	}

	/** The exit direction's yaw (degrees), fixed when the attack took the water. */
	public float exitYaw() {
		return entityData.get(DATA_EXIT_YAW);
	}

	/** The point of the ring on the side of {@code look} (level): where the rings cross in front. */
	public static Vec3 ringPoint(Vec3 feet, Vec3 look, int level) {
		Vec3 flat = new Vec3(look.x, 0, look.z);
		flat = flat.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : flat.normalize();
		return feet.add(flat.scale(radius(level))).add(0, height(level), 0);
	}

	/**
	 * The attack takes the water: returns where it leaves the ring (where the rings cross, towards {@code look}). The
	 * ring is no longer the player's circling water, but stays a moment while it empties into the attack.
	 */
	public Vec3 take(Vec3 look, Exit exit) {
		int level = abilityLevel();
		Vec3 at = ringPoint(position(), look, level);
		if (owner != null) ORBITS.remove(owner, this);
		entityData.set(DATA_TAKEN, tickCount);
		entityData.set(DATA_EXIT, exit.ordinal());
		entityData.set(DATA_EXIT_YAW, (float) Math.toDegrees(Math.atan2(-look.x, look.z)));
		return at;
	}

	/** The water falls and splashes. */
	public void drop() {
		if (level() instanceof ServerLevel level) {
			WaterFx.splash(level, position().add(0, height(abilityLevel()), 0), 30);
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_SPLASH, SoundSource.PLAYERS, 0.6f, 1.2f);
		}
		remove();
	}

	private void remove() {
		if (owner != null) ORBITS.remove(owner, this);
		discard();
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		int taken = entityData.get(DATA_TAKEN);
		if (taken >= 0 && tickCount - taken >= DRAIN_TICKS) {
			discard();
			return;
		}
		ServerPlayer player = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
		if (player == null || !player.isAlive() || player.level() != level) {
			if (taken >= 0) discard();
			else drop();
			return;
		}
		setPos(player.position());
	}

	@Override
	public void remove(Entity.RemovalReason reason) {
		if (owner != null) ORBITS.remove(owner, this);
		super.remove(reason);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_OWNER, -1);
		builder.define(DATA_ARRIVE, 5);
		builder.define(DATA_LEVEL, 30);
		builder.define(DATA_TAKEN, -1);
		builder.define(DATA_EXIT, 0);
		builder.define(DATA_EXIT_YAW, 0f);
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
