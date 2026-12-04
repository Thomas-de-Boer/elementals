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
 * Water held at a waterbender's hands. The first typed key (right or wrong) pulls it from the source; it floats at the
 * bending point while they type, and every attack leaves from there when they fire. If the sequence ends without an
 * attack (burned, nothing happened) or they die or leave, it drops and splashes. It is bigger and comes in faster at a
 * higher bender level. The client draws it as a wobbling blob of water cubes.
 * See docs/Bending Styles/Water Abilities.md "Where the water comes from".
 */
public class HeldWaterEntity extends Entity {
	/** How fast the water flies from its source (blocks per second, at level 50 x1.4, at level 1 x0.8). */
	private static final double WATER_SPEED = 20;
	private static final int MIN_TRAVEL_TICKS = 2, MAX_TRAVEL_TICKS = 10;

	private static final EntityDataAccessor<Integer> DATA_OWNER = SynchedEntityData.defineId(HeldWaterEntity.class, EntityDataSerializers.INT);
	/** Ticks the water takes to fly from the source to the hands. */
	private static final EntityDataAccessor<Integer> DATA_ARRIVE = SynchedEntityData.defineId(HeldWaterEntity.class, EntityDataSerializers.INT);
	/** The bender level: the blob's size. */
	private static final EntityDataAccessor<Integer> DATA_LEVEL = SynchedEntityData.defineId(HeldWaterEntity.class, EntityDataSerializers.INT);

	/** Server side: each player's held water. */
	private static final Map<UUID, HeldWaterEntity> HELD = new HashMap<>();

	private UUID owner;
	private WaterSource.Kind sourceKind = WaterSource.Kind.WORLD;

	public HeldWaterEntity(EntityType<? extends HeldWaterEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	/** 0 at level 1, 1 at level 50. */
	private static double growth(int level) {
		return Math.max(0, Math.min(1, (level - 1) / 49.0));
	}

	/** The blob's radius: 0.25 blocks at level 1, 0.5 at level 50 (suggested). */
	public static double radius(int level) {
		return 0.25 + 0.25 * growth(level);
	}

	/** How much faster than normal the water is pulled in: 0.8 at level 1, 1.4 at level 50 (suggested). */
	public static double pullSpeed(int level) {
		return 0.8 + 0.6 * growth(level);
	}

	/** Pulls water from {@code source} to the player's hands. */
	public static void start(ServerPlayer player, WaterSource.Found source, int benderLevel) {
		ServerLevel level = player.level();
		HeldWaterEntity held = new HeldWaterEntity(ModEntities.HELD_WATER, level);
		held.owner = player.getUUID();
		held.sourceKind = source.kind();
		Vec3 hands = WaterSource.bendingPoint(player);
		held.setPos(hands);
		double speed = WATER_SPEED * pullSpeed(benderLevel);
		int ticks = (int) Math.max(MIN_TRAVEL_TICKS, Math.min(MAX_TRAVEL_TICKS, Math.round(source.from().distanceTo(hands) / speed * 20)));
		held.entityData.set(DATA_OWNER, player.getId());
		held.entityData.set(DATA_ARRIVE, ticks);
		held.entityData.set(DATA_LEVEL, benderLevel);
		if (!level.addFreshEntity(held)) return;
		HELD.put(player.getUUID(), held);
		WaterFx.stream(level, source.from(), hands, ticks / 20f, player, WaterFxAnchor.BENDING_POINT);
	}

	/** The player's held water, if any (server side). */
	public static Optional<HeldWaterEntity> of(ServerPlayer player) {
		HeldWaterEntity held = HELD.get(player.getUUID());
		return held == null || held.isRemoved() ? Optional.empty() : Optional.of(held);
	}

	/** Where the water came from (a bucket or the pouch is used up when the attack fires). */
	public WaterSource.Kind sourceKind() {
		return sourceKind;
	}

	public int ownerId() {
		return entityData.get(DATA_OWNER);
	}

	public int benderLevel() {
		return entityData.get(DATA_LEVEL);
	}

	/** Client: how much of the blob is there (0 to 1): it fills up as the stream lands. */
	public double filled(float partialTick) {
		int arrive = entityData.get(DATA_ARRIVE);
		return Math.max(0, Math.min(1, (tickCount + partialTick - (arrive - 2)) / 4.0));
	}

	/**
	 * The attack takes the water: it is gone. Returns how many ticks it still needs to arrive (0 if it is already in
	 * your hands); the attack waits that long.
	 */
	public int take() {
		int left = Math.max(0, entityData.get(DATA_ARRIVE) - tickCount);
		remove();
		return left;
	}

	/** The water drops and splashes. */
	public void drop() {
		if (level() instanceof ServerLevel level) {
			WaterFx.splash(level, position(), 20);
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_SPLASH, SoundSource.PLAYERS, 0.5f, 1.3f);
		}
		remove();
	}

	private void remove() {
		if (owner != null) HELD.remove(owner, this);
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
		setPos(WaterSource.bendingPoint(player));
	}

	@Override
	public void remove(Entity.RemovalReason reason) {
		if (owner != null) HELD.remove(owner, this);
		super.remove(reason);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_OWNER, -1);
		builder.define(DATA_ARRIVE, 5);
		builder.define(DATA_LEVEL, 1);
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
