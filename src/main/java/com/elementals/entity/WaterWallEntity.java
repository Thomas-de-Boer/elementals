package com.elementals.entity;

import com.elementals.ability.water.WaterFx;
import com.elementals.chi.Chi;
import net.minecraft.world.entity.projectile.Projectile;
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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The held Water Wall: about 3 wide, 3 high (2 when weak) and 1 thick, held {@link #DISTANCE} blocks in front of
 * the owner's eyes and facing them. It turns and tilts with where the owner looks, every tick.
 * It stays while the owner keeps holding left click, costs chi every tick (no regen meanwhile, see ChiRegen),
 * and drops after 10 seconds at the latest. When it drops it stops following, falls and splashes; no water blocks
 * are placed. Stops projectiles that fly in. The client draws it as water cubes.
 * See docs/Bending Styles/Water Abilities/Water Wall.md.
 */
public class WaterWallEntity extends Entity {
	public static final int MAX_HOLD_TICKS = 10 * 20;
	public static final float CHI_PER_SECOND = 5f;
	/** How long the wall takes to rise, and to fall after it drops. */
	public static final int RISE_TICKS = 4;
	public static final int DROP_TICKS = 10;
	/** Distance from the owner's eyes to the middle of the wall. */
	public static final double DISTANCE = 2.5;
	/** The closest the wall comes when a block is right in front of you. */
	public static final double MIN_DISTANCE = 0.8;
	public static final double HALF_WIDTH = 1.5;
	public static final double HALF_DEPTH = 0.5;
	/** How far the soft edges run past the 3-block mark. */
	public static final double EDGE = 0.4;

	private static final EntityDataAccessor<Integer> DATA_OWNER = SynchedEntityData.defineId(WaterWallEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_HEIGHT = SynchedEntityData.defineId(WaterWallEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_DROPPING = SynchedEntityData.defineId(WaterWallEntity.class, EntityDataSerializers.BOOLEAN);

	/** Server side: players who still hold left click since firing (a wall raised later only stays while this holds). */
	private static final Set<UUID> HOLDING = new HashSet<>();
	/** Server side: the wall each player is holding. */
	private static final Map<UUID, WaterWallEntity> HELD = new HashMap<>();

	private UUID owner;
	private int dropTicks;
	/** The current pose (server: updated every tick; client: frozen when the drop starts). */
	private Pose pose;
	/** Client side: the tick count when the drop started, -1 while held. */
	private int clientDropStart = -1;

	/**
	 * Where the wall is: its middle and its axes. {@code forward} points away from the owner, {@code side} to the
	 * owner's right (always level), {@code up} along the wall's height (tilts with the owner's view).
	 */
	public record Pose(Vec3 center, Vec3 forward, Vec3 side, Vec3 up) {
		/** The wall's pose for someone with these eyes, view and yaw. */
		public static Pose fromView(Vec3 eye, Vec3 look, float yRot, double distance) {
			Vec3 side = new Vec3(-look.z, 0, look.x);
			if (side.lengthSqr() < 1.0E-4) {
				// Looking straight up or down: use the yaw.
				double yaw = Math.toRadians(yRot);
				side = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
			}
			side = side.normalize();
			Vec3 up = side.cross(look).normalize();
			return new Pose(eye.add(look.scale(distance)), look, side, up);
		}

		/** Position relative to the wall: x along the width, y along the height, z through the wall. */
		public Vec3 local(Vec3 world) {
			Vec3 rel = world.subtract(center);
			return new Vec3(rel.dot(side), rel.dot(up), rel.dot(forward));
		}

		/** A box around the whole wall with these half sizes (width, height, depth). */
		public AABB bounds(double halfWidth, double halfHeight, double halfDepth) {
			AABB box = new AABB(center, center);
			for (int i = 0; i < 8; i++) {
				Vec3 corner = center.add(side.scale((i & 1) == 0 ? -halfWidth : halfWidth))
						.add(up.scale((i & 2) == 0 ? -halfHeight : halfHeight))
						.add(forward.scale((i & 4) == 0 ? -halfDepth : halfDepth));
				box = box.minmax(new AABB(corner, corner));
			}
			return box;
		}
	}

	public WaterWallEntity(EntityType<? extends WaterWallEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	/**
	 * The pose a wall would have for this player right now: {@link #DISTANCE} in front of their eyes, or closer when
	 * a block is in the way, so the wall presses flat against the block instead of ending up inside it.
	 */
	public static Pose poseFor(Entity player, float partialTick) {
		Vec3 eye = player.getEyePosition(partialTick), look = player.getViewVector(partialTick);
		double distance = DISTANCE;
		HitResult hit = player.level().clip(new ClipContext(eye, eye.add(look.scale(DISTANCE + HALF_DEPTH)),
				ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		if (hit.getType() != HitResult.Type.MISS) distance = Math.max(MIN_DISTANCE, eye.distanceTo(hit.getLocation()) - HALF_DEPTH - 0.05);
		return Pose.fromView(eye, look, player.getViewYRot(partialTick), distance);
	}

	/** Raises a wall for {@code player}. A wall the player was still holding drops. */
	public static void raise(ServerPlayer player, int height) {
		release(player);
		WaterWallEntity wall = new WaterWallEntity(ModEntities.WATER_WALL, player.level());
		wall.pose = poseFor(player, 1);
		wall.setPos(wall.pose.center());
		wall.entityData.set(DATA_OWNER, player.getId());
		wall.entityData.set(DATA_HEIGHT, height);
		wall.owner = player.getUUID();
		if (!player.level().addFreshEntity(wall)) return;
		HELD.put(wall.owner, wall);
		// Let go before the water arrived: the wall rises and falls right away.
		if (!HOLDING.contains(wall.owner)) wall.drop();
	}

	/** The player fired with left click and is holding it. */
	public static void startHolding(ServerPlayer player) {
		HOLDING.add(player.getUUID());
	}

	/** The player let go of left click (or left the game): their wall drops. */
	public static void stopHolding(ServerPlayer player) {
		HOLDING.remove(player.getUUID());
		release(player);
	}

	/** Drops the player's wall, if they have one. */
	public static void release(ServerPlayer player) {
		WaterWallEntity wall = HELD.get(player.getUUID());
		if (wall != null) wall.drop();
	}

	/** True while the player is holding up a wall (chi doesn't regenerate then). */
	public static boolean isHolding(ServerPlayer player) {
		return HELD.containsKey(player.getUUID());
	}

	public int wallHeight() {
		return entityData.get(DATA_HEIGHT);
	}

	public boolean isDropping() {
		return entityData.get(DATA_DROPPING);
	}

	/** Server side: the current pose. */
	public Pose pose() {
		return pose;
	}

	/** Client side: ticks since the drop started (with partial ticks), or -1 while held. */
	public float clientDropAge(float partialTick) {
		return clientDropStart < 0 ? -1 : tickCount - clientDropStart + partialTick;
	}

	/**
	 * Client side: the pose to draw. While held it follows the owner's smooth (interpolated) view; once dropping
	 * it stays where it was.
	 */
	public Pose clientPose(float partialTick) {
		if (isDropping() && pose != null) return pose;
		Entity ownerEntity = level().getEntity(entityData.get(DATA_OWNER));
		if (ownerEntity != null) pose = poseFor(ownerEntity, partialTick);
		if (pose == null) pose = new Pose(position(), new Vec3(0, 0, 1), new Vec3(-1, 0, 0), new Vec3(0, 1, 0));
		return pose;
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		if (isDropping()) {
			if (++dropTicks >= DROP_TICKS) discard();
			return;
		}
		ServerPlayer player = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
		if (player == null || !player.isAlive() || player.level() != level || tickCount > MAX_HOLD_TICKS || !HOLDING.contains(owner)
				|| !Chi.tryUse(player, CHI_PER_SECOND / 20f)) {
			drop();
			return;
		}
		pose = poseFor(player, 1);
		setPos(pose.center());
		stopFromFront(level);
	}

	/** Server side: projectiles that already broke through this wall (each only once). */
	private final Set<Integer> pierced = new HashSet<>();

	/**
	 * One-sided: projectiles flying into the front (from outside, towards the owner) are stopped, or break through
	 * weaker if they are hard (see {@link BendingProjectile#wallReaction()}). From behind, everything passes.
	 */
	private void stopFromFront(ServerLevel level) {
		Pose p = pose;
		double halfHeight = wallHeight() / 2.0;
		for (Projectile proj : level.getEntitiesOfClass(Projectile.class, p.bounds(HALF_WIDTH + 3, halfHeight + 3, HALF_DEPTH + 3))) {
			Vec3 v = proj.getDeltaMovement(), at = proj.position();
			// Check the path from last tick to next tick, so fast projectiles can't skip over the wall.
			Vec3 hit = crossesFront(at.subtract(v), at.add(v));
			if (hit == null) continue;
			if (proj instanceof BendingProjectile bp) {
				if (bp.wallReaction() == BendingProjectile.WallReaction.BLOCKED) bp.hitWall(level, hit);
				else if (pierced.add(bp.getId())) bp.pierceWall();
			} else {
				proj.setPos(hit.add(p.forward().scale(0.05)));
				proj.setDeltaMovement(new Vec3(0, -0.05, 0));
				proj.needsSync = true;
			}
		}
	}

	/** Where the path from {@code from} to {@code to} goes into this wall's front (from outside), or null. */
	public Vec3 crossesFront(Vec3 from, Vec3 to) {
		if (pose == null || isDropping()) return null;
		Vec3 lf = pose.local(from), lt = pose.local(to);
		double face = HALF_DEPTH;
		// Must start in front of the wall and end behind its front face: coming from outside, towards the owner.
		if (lf.z < face || lt.z >= face) return null;
		double t = (lf.z - face) / (lf.z - lt.z);
		double a = lf.x + (lt.x - lf.x) * t, v = lf.y + (lt.y - lf.y) * t;
		if (Math.abs(a) > HALF_WIDTH + 0.2 || Math.abs(v) > wallHeight() / 2.0 + 0.2) return null;
		return from.add(to.subtract(from).scale(t));
	}

	/**
	 * Where a straight attack from {@code from} to {@code to} (a whip, Freeze) hits the front of a held wall, if it
	 * does. Attacks from behind a wall pass. Server side.
	 */
	public static Optional<Vec3> frontHit(Level level, Vec3 from, Vec3 to) {
		Vec3 best = null;
		for (WaterWallEntity wall : level.getEntitiesOfClass(WaterWallEntity.class, new AABB(from, to).inflate(4))) {
			Vec3 hit = wall.crossesFront(from, to);
			if (hit != null && (best == null || hit.distanceToSqr(from) < best.distanceToSqr(from))) best = hit;
		}
		return Optional.ofNullable(best);
	}

	/** Starts the fall: the wall stops following and is removed once the fall is done. */
	public void drop() {
		if (isDropping()) return;
		entityData.set(DATA_DROPPING, true);
		if (owner != null) HELD.remove(owner, this);
		if (level() instanceof ServerLevel level) {
			WaterFx.splash(level, position(), 40);
		}
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		if (accessor.equals(DATA_DROPPING) && level().isClientSide() && isDropping() && clientDropStart < 0) {
			clientDropStart = tickCount;
			// Freeze the pose where it is now.
			Entity ownerEntity = level().getEntity(entityData.get(DATA_OWNER));
			if (ownerEntity != null) pose = poseFor(ownerEntity, 1);
		}
	}

	@Override
	public void remove(Entity.RemovalReason reason) {
		if (owner != null) HELD.remove(owner, this);
		super.remove(reason);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_OWNER, -1);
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
