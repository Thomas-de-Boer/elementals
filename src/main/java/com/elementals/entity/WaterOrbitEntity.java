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
	/** Ring radius around the waist, and the height of its middle above the feet. */
	public static final double RADIUS = 1.1, HEIGHT = 1.0;

	private static final EntityDataAccessor<Integer> DATA_OWNER = SynchedEntityData.defineId(WaterOrbitEntity.class, EntityDataSerializers.INT);
	/** Ticks the water takes to fly from the source to the ring (the ring fills up meanwhile). */
	private static final EntityDataAccessor<Integer> DATA_ARRIVE = SynchedEntityData.defineId(WaterOrbitEntity.class, EntityDataSerializers.INT);

	/** Server side: each player's circling water. */
	private static final Map<UUID, WaterOrbitEntity> ORBITS = new HashMap<>();

	private UUID owner;
	private WaterSource.Kind sourceKind = WaterSource.Kind.WORLD;

	public WaterOrbitEntity(EntityType<? extends WaterOrbitEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	/** Picks the water up from {@code source} and lets it circle the player. */
	public static void start(ServerPlayer player, WaterSource.Found source) {
		ServerLevel level = player.level();
		WaterOrbitEntity orbit = new WaterOrbitEntity(ModEntities.WATER_ORBIT, level);
		orbit.owner = player.getUUID();
		orbit.sourceKind = source.kind();
		orbit.setPos(player.position());
		Vec3 ring = player.position().add(0, HEIGHT, 0);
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

	/** The point of the ring on the side of {@code look} (level), for the given owner position. */
	public static Vec3 ringPoint(Vec3 feet, Vec3 look) {
		Vec3 flat = new Vec3(look.x, 0, look.z);
		flat = flat.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : flat.normalize();
		return feet.add(flat.scale(RADIUS)).add(0, HEIGHT, 0);
	}

	/** The attack takes the water: returns where it leaves the ring (towards {@code look}), and the ring is gone. */
	public Vec3 take(Vec3 look) {
		Vec3 at = ringPoint(position(), look);
		remove();
		return at;
	}

	/** The water falls and splashes. */
	public void drop() {
		if (level() instanceof ServerLevel level) {
			WaterFx.splash(level, position().add(0, HEIGHT, 0), 30);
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
		ServerPlayer player = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
		if (player == null || !player.isAlive() || player.level() != level) {
			drop();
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
