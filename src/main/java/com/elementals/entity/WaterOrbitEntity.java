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
 * Water circling a waterbender, ready to attack. At a high level (25-30 and up) the water is picked up on the first
 * typed key, right or wrong; the attack then comes out of it when they fire. If the sequence ends without it (burned,
 * nothing happened) or they die or leave, it falls and splashes.
 * <p>
 * The rings turn and twist on their own (not with the camera), the same on the server and the client: the water from
 * the source flies to the nearest point of the ring and spools in from there; when the attack takes it, it leaves from
 * the ring point closest to the aim and the ring unspools into it. The client draws it as rings of water cubes.
 * See docs/Bending Styles/Water Abilities.md "Where the water comes from".
 */
public class WaterOrbitEntity extends Entity {
	/** How it leaves the ring when the attack fires (see {@link #take}). */
	public enum Exit {
		/** The ring opens at the exit point and unspools into the attack. */
		UNSPOOL,
		/** The same, and the water freezes where it leaves the ring (ice abilities). */
		UNSPOOL_ICE,
		/** The whole ring drops down in front of you and spreads out (Push &amp; Pull). */
		FALL
	}

	/** Ticks the ring takes to fill from where the water comes in, and to empty into the attack (suggested 0.35 s). */
	public static final int FILL_TICKS = 7, DRAIN_TICKS = 7;
	/** Tilt of the two rings (opposite ways), so they cross each other on two sides. */
	public static final double TILT = Math.toRadians(20);
	/** How fast the rings turn (radians per tick), and how much and how fast they rock (twist). */
	private static final double SPIN = 0.035, TWIST = Math.toRadians(14), TWIST_SPEED = 0.06;

	private static final EntityDataAccessor<Integer> DATA_OWNER = SynchedEntityData.defineId(WaterOrbitEntity.class, EntityDataSerializers.INT);
	/** Ticks the water takes to fly from the source to the ring (it then spools in). */
	private static final EntityDataAccessor<Integer> DATA_ARRIVE = SynchedEntityData.defineId(WaterOrbitEntity.class, EntityDataSerializers.INT);
	/** The level: the ring's size. */
	private static final EntityDataAccessor<Integer> DATA_LEVEL = SynchedEntityData.defineId(WaterOrbitEntity.class, EntityDataSerializers.INT);
	/** The rings' starting turn (radians), and where on the first ring the water comes in (angle). */
	private static final EntityDataAccessor<Float> DATA_YAW0 = SynchedEntityData.defineId(WaterOrbitEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_ENTRY = SynchedEntityData.defineId(WaterOrbitEntity.class, EntityDataSerializers.FLOAT);
	/** Whether the attack took it, how it leaves, where on the first ring (angle), and the turn the rings stopped at. */
	private static final EntityDataAccessor<Boolean> DATA_TAKEN = SynchedEntityData.defineId(WaterOrbitEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Integer> DATA_EXIT = SynchedEntityData.defineId(WaterOrbitEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> DATA_EXIT_ANGLE = SynchedEntityData.defineId(WaterOrbitEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_STOPPED_AT = SynchedEntityData.defineId(WaterOrbitEntity.class, EntityDataSerializers.FLOAT);

	/** Server side: each player's circling water. */
	private static final Map<UUID, WaterOrbitEntity> ORBITS = new HashMap<>();

	private UUID owner;
	private WaterSource.Kind sourceKind = WaterSource.Kind.WORLD;
	/** Own tick count when the attack took it (each side counts its own), and how full it was then. */
	private int takenTick = -1;
	private double fillAtTake = 1;

	public WaterOrbitEntity(EntityType<? extends WaterOrbitEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	/** Picks the water up from {@code source}: it flies to the nearest point of the ring and spools in from there. */
	public static void start(ServerPlayer player, WaterSource.Found source, int level) {
		ServerLevel world = player.level();
		WaterOrbitEntity orbit = new WaterOrbitEntity(ModEntities.WATER_ORBIT, world);
		orbit.owner = player.getUUID();
		orbit.sourceKind = source.kind();
		orbit.setPos(player.position());
		orbit.entityData.set(DATA_OWNER, player.getId());
		orbit.entityData.set(DATA_LEVEL, level);
		orbit.entityData.set(DATA_YAW0, (float) (player.getRandom().nextDouble() * Math.PI * 2));
		Frame frame = orbit.frame(player.position(), 0);
		float entry = (float) frame.nearestAngle(source.from().subtract(frame.center()));
		orbit.entityData.set(DATA_ENTRY, entry);
		Vec3 in = frame.point(0, entry);
		int ticks = (int) Math.max(3, Math.min(10, Math.round(source.from().distanceTo(in))));
		orbit.entityData.set(DATA_ARRIVE, ticks);
		if (!world.addFreshEntity(orbit)) return;
		ORBITS.put(player.getUUID(), orbit);
		WaterFx.stream(world, source.from(), in, ticks / 20f, player, WaterFxAnchor.NONE);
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

	public int ringLevel() {
		return entityData.get(DATA_LEVEL);
	}

	// ---- size by level ----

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

	// ---- where the rings are ----

	/**
	 * The rings at one moment: both turn around the same axis {@code e} (they cross at angle 0 and pi), tilted
	 * opposite ways from the level. A point at angle a on ring k is center + e cos(a) r + side_k sin(a) r.
	 */
	public record Frame(Vec3 center, Vec3 e, Vec3 side0, Vec3 side1, double r) {
		public Vec3 point(int ring, double a) {
			Vec3 side = ring == 0 ? side0 : side1;
			return center.add(e.scale(Math.cos(a) * r)).add(side.scale(Math.sin(a) * r));
		}

		/** The angle on the first ring closest to a direction (from the middle). */
		public double nearestAngle(Vec3 dir) {
			return Math.atan2(dir.dot(side0), dir.dot(e));
		}
	}

	/** The rings for an owner at {@code feet}, after turning for {@code spin} ticks. */
	public Frame frame(Vec3 feet, double spin) {
		int level = ringLevel();
		double yaw = entityData.get(DATA_YAW0) + SPIN * spin;
		double twist = TWIST * Math.sin(TWIST_SPEED * spin);
		double tilt = TILT * secondRing(level);
		Vec3 e = new Vec3(Math.cos(yaw), 0, Math.sin(yaw));
		Vec3 s = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
		Vec3 side0 = s.scale(Math.cos(tilt + twist)).add(0, Math.sin(tilt + twist), 0);
		Vec3 side1 = s.scale(Math.cos(-tilt + twist)).add(0, Math.sin(-tilt + twist), 0);
		return new Frame(feet.add(0, height(level), 0), e, side0, side1, radius(level));
	}

	/** How long the rings have turned (ticks): only once full, and they stop when the attack takes them. */
	public double spin(float partialTick) {
		if (entityData.get(DATA_TAKEN)) return entityData.get(DATA_STOPPED_AT);
		return Math.max(0, tickCount + partialTick - entityData.get(DATA_ARRIVE) - FILL_TICKS);
	}

	/** How full the rings are (0 to 1): they spool in once the water arrives, and spool out into the attack. */
	public double amount(float partialTick) {
		double t = tickCount + partialTick;
		if (takenTick >= 0) return fillAtTake * Math.max(0, 1 - (t - takenTick) / DRAIN_TICKS);
		return fill(t);
	}

	private double fill(double t) {
		return Math.max(0, Math.min(1, (t - entityData.get(DATA_ARRIVE)) / FILL_TICKS));
	}

	/** True once the attack took it (it is emptying into the attack). */
	public boolean taken() {
		return entityData.get(DATA_TAKEN);
	}

	/** Client: how far it has emptied into the attack (0 to 1). */
	public double drained(float partialTick) {
		return takenTick < 0 ? 0 : Math.min(1, (tickCount + partialTick - takenTick) / DRAIN_TICKS);
	}

	public Exit exit() {
		return Exit.values()[Math.max(0, Math.min(Exit.values().length - 1, entityData.get(DATA_EXIT)))];
	}

	/** Where on the first ring the water spools from: where it came in, or where it leaves into the attack. */
	public double anchorAngle() {
		return entityData.get(DATA_TAKEN) ? entityData.get(DATA_EXIT_ANGLE) : entityData.get(DATA_ENTRY);
	}

	/**
	 * The attack takes the water: the rings stop turning, and it leaves from the point of the first ring closest to
	 * {@code look}, which is returned (the attack starts there). The ring is no longer the player's circling water but
	 * stays a moment while it unspools into the attack.
	 */
	public Vec3 take(Vec3 look, Exit exit) {
		double spin = spin(0);
		Frame frame = frame(position(), spin);
		double angle = frame.nearestAngle(look);
		if (owner != null) ORBITS.remove(owner, this);
		entityData.set(DATA_STOPPED_AT, (float) spin);
		entityData.set(DATA_EXIT_ANGLE, (float) angle);
		entityData.set(DATA_EXIT, exit.ordinal());
		entityData.set(DATA_TAKEN, true);
		markTaken();
		return frame.point(0, angle);
	}

	private void markTaken() {
		if (takenTick >= 0) return;
		fillAtTake = Math.max(0.05, fill(tickCount));
		takenTick = tickCount;
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		if (accessor.equals(DATA_TAKEN) && entityData.get(DATA_TAKEN)) markTaken();
	}

	/** The water falls and splashes. */
	public void drop() {
		if (level() instanceof ServerLevel level) {
			WaterFx.splash(level, position().add(0, height(ringLevel()), 0), 30);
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
		if (takenTick >= 0 && tickCount - takenTick >= DRAIN_TICKS + 1) {
			discard();
			return;
		}
		ServerPlayer player = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
		if (player == null || !player.isAlive() || player.level() != level) {
			if (takenTick >= 0) discard();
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
		builder.define(DATA_YAW0, 0f);
		builder.define(DATA_ENTRY, 0f);
		builder.define(DATA_TAKEN, false);
		builder.define(DATA_EXIT, 0);
		builder.define(DATA_EXIT_ANGLE, 0f);
		builder.define(DATA_STOPPED_AT, 0f);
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
