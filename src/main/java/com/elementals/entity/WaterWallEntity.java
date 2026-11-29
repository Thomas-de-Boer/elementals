package com.elementals.entity;

import com.elementals.ability.water.WaterFx;
import com.elementals.chi.Chi;
import com.elementals.water.BentBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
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
 * The held Water Wall: 3 wide, 1 thick, 3 high (2 when weak), standing on its position (the middle of the bottom).
 * It stays while the owner keeps holding left click, costs chi every tick, and drops after 10 seconds at the latest.
 * When it drops it falls and splashes; no water blocks are placed. Stops projectiles that fly in.
 * The client draws it as water cubes. See docs/Bending Styles/Water Abilities/Water Wall.md.
 */
public class WaterWallEntity extends Entity {
	public static final int MAX_HOLD_TICKS = 10 * 20;
	public static final float CHI_PER_SECOND = 5f;
	/** How long the wall takes to rise, and to fall after it drops. */
	public static final int RISE_TICKS = 4;
	public static final int DROP_TICKS = 10;
	public static final double HALF_WIDTH = 1.5;
	public static final double HALF_DEPTH = 0.5;

	private static final EntityDataAccessor<Integer> DATA_FACING = SynchedEntityData.defineId(WaterWallEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_HEIGHT = SynchedEntityData.defineId(WaterWallEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_DROPPING = SynchedEntityData.defineId(WaterWallEntity.class, EntityDataSerializers.BOOLEAN);

	/** Server side: the wall each player is holding. */
	private static final Map<UUID, WaterWallEntity> HELD = new HashMap<>();

	private UUID owner;
	private int dropTicks;
	/** Client side: the tick count when the drop started, -1 while held. */
	private int clientDropStart = -1;

	public WaterWallEntity(EntityType<? extends WaterWallEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	/** Raises a wall for {@code player}. A wall the player was still holding drops. */
	public static void raise(ServerPlayer player, Direction facing, BlockPos base, int height) {
		release(player);
		WaterWallEntity wall = new WaterWallEntity(ModEntities.WATER_WALL, player.level());
		wall.setPos(base.getX() + 0.5, base.getY(), base.getZ() + 0.5);
		wall.entityData.set(DATA_FACING, facing.get2DDataValue());
		wall.entityData.set(DATA_HEIGHT, height);
		wall.owner = player.getUUID();
		if (player.level().addFreshEntity(wall)) HELD.put(wall.owner, wall);
	}

	/** True while the player is holding up a wall (chi doesn't regenerate then). */
	public static boolean isHolding(ServerPlayer player) {
		return HELD.containsKey(player.getUUID());
	}

	/** The player let go of left click: their wall drops. */
	public static void release(ServerPlayer player) {
		WaterWallEntity wall = HELD.get(player.getUUID());
		if (wall != null) wall.drop();
	}

	public Direction facing() {
		return Direction.from2DDataValue(entityData.get(DATA_FACING));
	}

	public int wallHeight() {
		return entityData.get(DATA_HEIGHT);
	}

	/** Client side: ticks since the drop started (with partial ticks), or -1 while held. */
	public float clientDropAge(float partialTick) {
		return clientDropStart < 0 ? -1 : tickCount - clientDropStart + partialTick;
	}

	/** The space the wall fills. */
	public AABB wallBox() {
		Direction f = facing(), side = f.getClockWise();
		double hx = Math.abs(side.getStepX()) * HALF_WIDTH + Math.abs(f.getStepX()) * HALF_DEPTH;
		double hz = Math.abs(side.getStepZ()) * HALF_WIDTH + Math.abs(f.getStepZ()) * HALF_DEPTH;
		return new AABB(getX() - hx, getY(), getZ() - hz, getX() + hx, getY() + wallHeight(), getZ() + hz);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		if (entityData.get(DATA_DROPPING)) {
			if (++dropTicks >= DROP_TICKS) discard();
			return;
		}
		ServerPlayer player = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
		if (player == null || !player.isAlive() || player.level() != level || tickCount > MAX_HOLD_TICKS
				|| !Chi.tryUse(player, CHI_PER_SECOND / 20f)) {
			drop();
			return;
		}
		BentBlocks.stopProjectiles(level, wallBox());
	}

	/** Starts the fall. The entity is removed once the fall is done. */
	public void drop() {
		if (entityData.get(DATA_DROPPING)) return;
		entityData.set(DATA_DROPPING, true);
		if (owner != null) HELD.remove(owner, this);
		if (level() instanceof ServerLevel level) {
			WaterFx.splash(level, new Vec3(getX(), getY() + 0.3, getZ()), 40);
		}
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		if (accessor.equals(DATA_DROPPING) && level().isClientSide() && entityData.get(DATA_DROPPING) && clientDropStart < 0) {
			clientDropStart = tickCount;
		}
	}

	@Override
	public void remove(Entity.RemovalReason reason) {
		if (owner != null) HELD.remove(owner, this);
		super.remove(reason);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_FACING, Direction.SOUTH.get2DDataValue());
		builder.define(DATA_HEIGHT, 3);
		builder.define(DATA_DROPPING, false);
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
