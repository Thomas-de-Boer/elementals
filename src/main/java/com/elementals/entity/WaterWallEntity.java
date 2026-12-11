package com.elementals.entity;

import com.elementals.ability.Abilities;
import com.elementals.ability.water.WaterFx;
import com.elementals.bending.BendingAttachments;
import com.elementals.chi.Chi;
import com.elementals.water.WallShape;
import com.elementals.water.WaterGrid;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The Water Wall, and the Ice Wall it can be frozen into. About 3 wide, 3 high (2 when weak) and 1 thick.
 * <ul>
 *     <li><b>Held:</b> {@link #DISTANCE} blocks in front of the owner's eyes, facing them, turning and tilting with
 *     their view every tick. Stays while the owner holds left click, costs chi every tick (no regen meanwhile, see
 *     ChiRegen), drops after 10 seconds at the latest. One-sided: stops attacks coming at the front.</li>
 *     <li><b>Frozen</b> (right click, needs the Ice Wall book): ice, standing where it was, in the shape it had.
 *     Free, melts after 30 seconds, blocks from both sides, solid to walk against. Hits crack it; at 3 hits it
 *     shatters.</li>
 *     <li><b>Returning</b> (right click again): water again, flying back to the owner. If they hold left click when
 *     it arrives they hold it again, otherwise it drops.</li>
 *     <li><b>Dropping / shattering:</b> falls (as water) or breaks (as ice), then is removed. No blocks are placed.</li>
 * </ul>
 * The client draws it as water or ice cubes. See docs/Bending Styles/Water Abilities/Water Wall.md and Ice Wall.md.
 */
public class WaterWallEntity extends Entity implements AttackBlocker, SolidShape {
	public static final int MAX_HOLD_TICKS = 10 * 20;
	public static final float CHI_PER_SECOND = 5f;
	/** How long the wall takes to rise, and to fall after it drops. */
	public static final int RISE_TICKS = 4;
	public static final int DROP_TICKS = 10;
	/** Distance from the owner's eyes to the middle of the wall. */
	public static final double DISTANCE = 2.5;
	/** The closest the wall comes when a block is right in front of you. */
	public static final double MIN_DISTANCE = 0.8;
	public static final double HALF_WIDTH = 2.0; // 4 wide (was 3, water buff 2026-12-11)
	public static final double HALF_DEPTH = 0.5;
	/** How far the soft edges run past the 3-block mark. */
	public static final double EDGE = 0.4;

	/** A frozen wall melts after this long. */
	public static final int ICE_TICKS = 30 * 20;
	/** Damage is counted in thirds of a hit: a big attack is a full hit, a small one a third. 3 hits break it. */
	public static final int BIG_HIT = 3, SMALL_HIT = 1, BREAK_AT = 9;
	/** How long the ice takes to shatter and fall. */
	public static final int SHATTER_TICKS = 14;
	/** How long the ice takes to melt away (it melts from the top and edges inwards). */
	public static final int MELT_TICKS = 40;
	/** Calling it back: the ice melts in this long (top and edges first), and each melted cube then flies over. */
	public static final int RECALL_MELT_TICKS = 10;
	/** In the last ticks of the call-back (nearly built) a right click finishes it right away and freezes it. */
	public static final int EARLY_FREEZE_TICKS = 6;
	/** How fast the melted cubes fly to the owner (blocks per tick), and the shortest and longest flight of a cube. */
	private static final double RETURN_SPEED = 0.7;
	private static final int MIN_RETURN_TICKS = 6, MAX_RETURN_TICKS = 14;
	/** How high you can step up next to ice: the thin layer on the ground and gentle slopes, but not a steep wall. */
	public static final float ICE_STEP_UP = 0.3f;
	/** Hit spots remembered for the cracks. */
	public static final int HIT_SLOTS = 6;

	/** What the wall is doing. */
	public enum State {
		HELD, FROZEN, RETURNING, DROPPING, SHATTERING, MELTING;

		static State of(int i) {
			return i >= 0 && i < values().length ? values()[i] : HELD;
		}
	}

	private static final EntityDataAccessor<Integer> DATA_OWNER = SynchedEntityData.defineId(WaterWallEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_HEIGHT = SynchedEntityData.defineId(WaterWallEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_STATE = SynchedEntityData.defineId(WaterWallEntity.class, EntityDataSerializers.INT);
	/** The frozen pose (both sides build it from these same float values, so the ice is the same everywhere). */
	private static final EntityDataAccessor<Vector3fc> DATA_CENTER = SynchedEntityData.defineId(WaterWallEntity.class, EntityDataSerializers.VECTOR3);
	private static final EntityDataAccessor<Vector3fc> DATA_FORWARD = SynchedEntityData.defineId(WaterWallEntity.class, EntityDataSerializers.VECTOR3);
	private static final EntityDataAccessor<Vector3fc> DATA_UP = SynchedEntityData.defineId(WaterWallEntity.class, EntityDataSerializers.VECTOR3);
	/** Game tick when it froze: the ripples are kept as they were at that moment. */
	private static final EntityDataAccessor<Integer> DATA_FROZEN_AT = SynchedEntityData.defineId(WaterWallEntity.class, EntityDataSerializers.INT);
	/** Damage in thirds of a hit. */
	private static final EntityDataAccessor<Integer> DATA_DAMAGE = SynchedEntityData.defineId(WaterWallEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_RETURN_TICKS = SynchedEntityData.defineId(WaterWallEntity.class, EntityDataSerializers.INT);
	/** Hit spots on the wall: (width, height, chip radius signed by the side that was hit; 0 = none). */
	@SuppressWarnings("unchecked")
	private static final EntityDataAccessor<Vector3fc>[] DATA_HITS = new EntityDataAccessor[HIT_SLOTS];

	static {
		for (int i = 0; i < HIT_SLOTS; i++) DATA_HITS[i] = SynchedEntityData.defineId(WaterWallEntity.class, EntityDataSerializers.VECTOR3);
	}

	/** Server side: players who still hold left click since firing (a wall raised later only stays while this holds). */
	private static final Set<UUID> HOLDING = new HashSet<>();
	/** Server side: the wall each player is holding. */
	private static final Map<UUID, WaterWallEntity> HELD = new HashMap<>();
	/** Server side: each player's frozen (or returning) wall. */
	private static final Map<UUID, WaterWallEntity> ICE = new HashMap<>();

	private UUID owner;
	/** Server: ticks in the current state. */
	private int stateTicks;
	private int nextHitSlot;
	/** The current pose (server: updated every tick; client: kept when the wall stops following). */
	private Pose pose;
	/** Client side: the state last seen, the one before it, and the tick count when it started. */
	private State clientState = State.HELD;
	private State clientStateBefore = State.HELD;
	private int clientStateStart;
	/** The frozen pose, built from the synced values (cached). */
	private Pose frozenPose;
	/** Collision boxes of the frozen wall (cached, both sides). */
	private List<AABB> iceBoxes;

	/**
	 * Where the wall is: its middle and its axes. {@code forward} points away from the owner, {@code side} to the
	 * owner's right (always level while held), {@code up} along the wall's height (tilts with the owner's view).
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

		/** A pose from its middle, forward and up axes (the side axis is worked out). */
		public static Pose fromAxes(Vec3 center, Vec3 forward, Vec3 up) {
			Vec3 f = forward.normalize();
			Vec3 side = f.cross(up).normalize();
			return new Pose(center, f, side, side.cross(f).normalize());
		}

		/** Between two poses: {@code k} = 0 is {@code a}, 1 is {@code b}. */
		public static Pose lerp(Pose a, Pose b, double k) {
			Vec3 f = a.forward.lerp(b.forward, k), u = a.up.lerp(b.up, k);
			if (f.lengthSqr() < 1.0E-6 || u.lengthSqr() < 1.0E-6 || f.cross(u).lengthSqr() < 1.0E-6) return k < 0.5 ? a : b;
			return fromAxes(a.center.lerp(b.center, k), f, u);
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

	// ---- poses ----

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

	/** The pose the ice froze in (both sides). */
	public Pose frozenPose() {
		if (frozenPose == null) {
			Vector3fc c = entityData.get(DATA_CENTER), f = entityData.get(DATA_FORWARD), u = entityData.get(DATA_UP);
			frozenPose = Pose.fromAxes(new Vec3(c.x(), c.y(), c.z()), new Vec3(f.x(), f.y(), f.z()), new Vec3(u.x(), u.y(), u.z()));
		}
		return frozenPose;
	}

	/** Server side: the current pose. */
	public Pose pose() {
		return pose;
	}

	/** Client side: the pose to draw. */
	public Pose clientPose(float partialTick) {
		Entity ownerEntity = level().getEntity(entityData.get(DATA_OWNER));
		switch (state()) {
			case HELD -> {
				if (ownerEntity != null) pose = poseFor(ownerEntity, partialTick);
			}
			case FROZEN, SHATTERING, MELTING -> pose = frozenPose();
			case RETURNING -> {
				if (ownerEntity != null) pose = Pose.lerp(frozenPose(), poseFor(ownerEntity, partialTick), returnProgress(clientStateAge(partialTick)));
			}
			case DROPPING -> {
				if (pose == null && clientStateBefore != State.HELD) pose = frozenPose();
			}
		}
		if (pose == null) pose = new Pose(position(), new Vec3(0, 0, 1), new Vec3(-1, 0, 0), new Vec3(0, 1, 0));
		return pose;
	}

	/** How long each melted cube flies when called back. */
	public int returnFlightTicks() {
		return entityData.get(DATA_RETURN_TICKS);
	}

	/** The whole call-back: melting, then the last cubes flying over. */
	public int returnTicks() {
		return RECALL_MELT_TICKS + returnFlightTicks();
	}

	private double returnProgress(double age) {
		double k = Math.min(1, age / Math.max(1, returnTicks()));
		return k * k * (3 - 2 * k);
	}

	// ---- state ----

	public State state() {
		return State.of(entityData.get(DATA_STATE));
	}

	public int wallHeight() {
		return entityData.get(DATA_HEIGHT);
	}

	public boolean isDropping() {
		return state() == State.DROPPING;
	}

	/** The id of the player the wall belongs to (both sides). */
	public int ownerId() {
		return entityData.get(DATA_OWNER);
	}

	/** Client side: ticks (with partial ticks) since the current state started. */
	public float clientStateAge(float partialTick) {
		return tickCount - clientStateStart + partialTick;
	}

	/** Client side: ticks since the drop started (with partial ticks), or -1 if not dropping. */
	public float clientDropAge(float partialTick) {
		return isDropping() ? clientStateAge(partialTick) : -1;
	}

	/** Client side: the state the wall was in before the current one (to know whether a drop is melting ice). */
	public State clientStateBefore() {
		return clientStateBefore;
	}

	/** Time in seconds the ripples were frozen at. */
	public double frozenTime() {
		return entityData.get(DATA_FROZEN_AT) / 20.0;
	}

	/** Damage in thirds of a hit (see {@link #BREAK_AT}). */
	public int damage() {
		return entityData.get(DATA_DAMAGE);
	}

	/** Hit spots: (width, height, chip radius signed by the side that was hit). Zero radius means none. */
	public List<Vector3fc> hits() {
		List<Vector3fc> list = new ArrayList<>();
		for (EntityDataAccessor<Vector3fc> slot : DATA_HITS) {
			Vector3fc h = entityData.get(slot);
			if (h.z() != 0) list.add(h);
		}
		return list;
	}

	private void setState(State state) {
		entityData.set(DATA_STATE, state.ordinal());
		stateTicks = 0;
	}

	// ---- server: raising, holding, freezing, calling back ----

	/** Raises a wall for {@code player}. A wall the player was still holding drops, and their ice wall melts. */
	public static void raise(ServerPlayer player, int height) {
		release(player);
		WaterWallEntity ice = ICE.get(player.getUUID());
		if (ice != null) ice.melt();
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

	/** The player fired with left click (or is catching their wall) and is holding it. */
	public static void startHolding(ServerPlayer player) {
		HOLDING.add(player.getUUID());
	}

	/** The player let go of left click (or left the game): their held wall drops. A frozen wall stays. */
	public static void stopHolding(ServerPlayer player) {
		HOLDING.remove(player.getUUID());
		release(player);
	}

	/** Drops the player's held wall, if they have one. */
	public static void release(ServerPlayer player) {
		WaterWallEntity wall = HELD.get(player.getUUID());
		if (wall != null) wall.drop();
	}

	/** True while the player still holds left click since firing (held abilities like the Water Wall). */
	public static boolean holdsClick(ServerPlayer player) {
		return HOLDING.contains(player.getUUID());
	}

	/** True while the player is holding up a wall (chi doesn't regenerate then). */
	public static boolean isHolding(ServerPlayer player) {
		return HELD.containsKey(player.getUUID());
	}

	/** True if the player learned the Ice Wall book, so they can freeze their Water Wall. */
	public static boolean canFreeze(ServerPlayer player) {
		return BendingAttachments.get(player).learnedSkills().contains(Abilities.ICE_WALL.id());
	}

	/** Right click: freezes the held wall, or calls the frozen one back. */
	public static void toggleIce(ServerPlayer player) {
		if (!canFreeze(player)) return;
		WaterWallEntity held = HELD.get(player.getUUID());
		if (held != null && held.state() == State.HELD) {
			// Freezing trains the Ice Wall (see docs/Mechanics/Ability Levels.md).
			com.elementals.bending.AbilityLevels.cast(player, Abilities.ICE_WALL);
			held.freeze();
			return;
		}
		WaterWallEntity ice = ICE.get(player.getUUID());
		if (ice == null) return;
		if (ice.state() == State.FROZEN) {
			ice.recall(player);
		} else if (ice.state() == State.RETURNING && ice.stateTicks >= ice.returnTicks() - EARLY_FREEZE_TICKS) {
			// Nearly built: it arrives now (caught when holding left click) and freezes.
			ice.arrive();
			if (ice.state() == State.HELD) {
				// Freeze it where it would have landed: in front of you.
				ice.pose = poseFor(player, 1);
				com.elementals.bending.AbilityLevels.cast(player, Abilities.ICE_WALL);
				ice.freeze();
			}
		}
	}

	/** Held to frozen: it stays where it is, in the shape it has now. */
	private void freeze() {
		if (!(level() instanceof ServerLevel level) || pose == null) return;
		Pose p = pose;
		entityData.set(DATA_CENTER, new Vector3f((float) p.center().x, (float) p.center().y, (float) p.center().z));
		entityData.set(DATA_FORWARD, new Vector3f((float) p.forward().x, (float) p.forward().y, (float) p.forward().z));
		entityData.set(DATA_UP, new Vector3f((float) p.up().x, (float) p.up().y, (float) p.up().z));
		entityData.set(DATA_FROZEN_AT, (int) level.getGameTime());
		frozenPose = null;
		iceBoxes = null;
		pose = frozenPose();
		setPos(pose.center());
		clearDamage();
		setState(State.FROZEN);
		HELD.remove(owner, this);
		ICE.put(owner, this);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 1f, 0.8f);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_PLACE, SoundSource.PLAYERS, 1f, 0.7f);
	}

	/** Frozen to returning: water again, flying back to the owner. The cracks are gone. */
	private void recall(ServerPlayer player) {
		double dist = frozenPose().center().distanceTo(poseFor(player, 1).center());
		entityData.set(DATA_RETURN_TICKS, (int) Math.max(MIN_RETURN_TICKS, Math.min(MAX_RETURN_TICKS, Math.ceil(dist / RETURN_SPEED))));
		clearDamage();
		setState(State.RETURNING);
		level().playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_SPLASH, SoundSource.PLAYERS, 0.8f, 1.2f);
	}

	private void clearDamage() {
		entityData.set(DATA_DAMAGE, 0);
		for (EntityDataAccessor<Vector3fc> slot : DATA_HITS) entityData.set(slot, new Vector3f());
		nextHitSlot = 0;
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		stateTicks++;
		ServerPlayer player = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
		boolean ownerHere = player != null && player.isAlive() && player.level() == level;
		switch (state()) {
			case DROPPING -> {
				if (stateTicks >= DROP_TICKS) discard();
			}
			case SHATTERING -> {
				if (stateTicks >= SHATTER_TICKS) discard();
			}
			case MELTING -> {
				if (stateTicks >= MELT_TICKS) discard();
			}
			case HELD -> {
				if (!ownerHere || stateTicks > MAX_HOLD_TICKS || !HOLDING.contains(owner) || !Chi.tryUse(player, CHI_PER_SECOND / 20f)) {
					drop();
					return;
				}
				pose = poseFor(player, 1);
				setPos(pose.center());
				stopProjectiles(level, false);
			}
			case FROZEN -> {
				if (!ownerHere || stateTicks > ICE_TICKS) {
					melt();
					return;
				}
				pose = frozenPose();
				stopProjectiles(level, true);
			}
			case RETURNING -> {
				if (!ownerHere) {
					drop();
					return;
				}
				int flight = returnTicks();
				pose = Pose.lerp(frozenPose(), poseFor(player, 1), returnProgress(stateTicks));
				setPos(pose.center());
				if (stateTicks < flight) return;
				arrive();
			}
		}
	}

	// ---- blocking ----

	/** Server side: projectiles that already broke through this wall (each only once). */
	private final Set<Integer> pierced = new HashSet<>();

	/**
	 * Held (one-sided): projectiles flying into the front are stopped, or break through weaker if they are hard (see
	 * {@link BendingProjectile#wallReaction()}). From behind, everything passes.
	 * Frozen: everything is stopped from both sides, and every hit cracks the ice.
	 */
	private void stopProjectiles(ServerLevel level, boolean ice) {
		Pose p = pose;
		double halfHeight = wallHeight() / 2.0;
		for (Projectile proj : level.getEntitiesOfClass(Projectile.class, p.bounds(HALF_WIDTH + 3, halfHeight + 3, HALF_DEPTH + 3))) {
			Vec3 v = proj.getDeltaMovement(), at = proj.position();
			// Check the path from last tick to next tick, so fast projectiles can't skip over the wall.
			WallCrossing hit = crossing(at.subtract(v), at.add(v), ice);
			if (hit == null) continue;
			if (proj instanceof BendingProjectile bp) {
				if (ice || bp.wallReaction() == BendingProjectile.WallReaction.BLOCKED) bp.hitWall(level, hit.at());
				else if (pierced.add(bp.getId())) bp.pierceWall();
			} else {
				proj.setPos(hit.at().add(p.forward().scale(0.05 * hit.side())));
				proj.setDeltaMovement(new Vec3(0, -0.05, 0));
				proj.needsSync = true;
			}
			if (ice) {
				crack(level, hit, proj instanceof BendingProjectile bp ? bp.iceDamage() : SMALL_HIT);
				if (state() != State.FROZEN) return;
			}
		}
	}

	/**
	 * Where the path from {@code from} to {@code to} goes into this wall. Held walls only count the front (coming from
	 * outside, towards the owner); frozen walls ({@code bothSides}) count both faces. Null if it doesn't.
	 */
	private WallCrossing crossing(Vec3 from, Vec3 to, boolean bothSides) {
		return WallCrossing.of(pose, HALF_WIDTH, wallHeight() / 2.0, HALF_DEPTH, from, to, bothSides);
	}

	/** Straight attacks: the front of a held wall stops them, an Ice Wall both sides. */
	@Override
	public WallCrossing blockAttack(Vec3 from, Vec3 to) {
		return switch (state()) {
			case HELD -> crossing(from, to, false);
			case FROZEN -> crossing(from, to, true);
			default -> null;
		};
	}

	/** An attack landed: an Ice Wall cracks. */
	@Override
	public void struck(ServerLevel level, WallCrossing hit, int damage) {
		if (state() == State.FROZEN) crack(level, hit, damage);
	}

	/**
	 * Where a straight attack from {@code from} to {@code to} (a whip, Freeze) is stopped by a wall, if it is: the
	 * front of a held Water Wall, or either side of an Ice Wall or Earth Wall. See {@link AttackBlocker}.
	 */
	public static Optional<Vec3> frontHit(Level level, Vec3 from, Vec3 to) {
		return AttackBlocker.frontHit(level, from, to);
	}

	/** Like {@link #frontHit}, for an attack that really lands: a wall that cracks takes {@code damage} (in thirds). */
	public static Optional<Vec3> strike(ServerLevel level, Vec3 from, Vec3 to, int damage) {
		return AttackBlocker.strike(level, from, to, damage);
	}

	/** A hit on the ice: it cracks there, and breaks at {@link #BREAK_AT}. */
	private void crack(ServerLevel level, WallCrossing hit, int amount) {
		int damage = damage() + amount;
		entityData.set(DATA_DAMAGE, damage);
		float radius = amount >= BIG_HIT ? 0.35f : 0.2f;
		entityData.set(DATA_HITS[nextHitSlot], new Vector3f((float) hit.a(), (float) hit.v(), radius * hit.side()));
		nextHitSlot = (nextHitSlot + 1) % HIT_SLOTS;
		WaterFx.iceChips(level, hit.at(), amount >= BIG_HIT ? 10 : 4);
		level.playSound(null, hit.at().x, hit.at().y, hit.at().z, SoundEvents.GLASS_HIT, SoundSource.PLAYERS, 1f, 1.2f);
		if (damage >= BREAK_AT) shatter(level);
	}

	/** Broken: the ice falls apart. */
	private void shatter(ServerLevel level) {
		setState(State.SHATTERING);
		ICE.remove(owner, this);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.2f, 0.8f);
	}

	/** The ice melts away where it stands (a wall that isn't frozen just drops). It no longer blocks or is solid. */
	public void melt() {
		if (state() != State.FROZEN) {
			drop();
			return;
		}
		setState(State.MELTING);
		if (owner != null) ICE.remove(owner, this);
		level().playSound(null, getX(), getY(), getZ(), SoundEvents.POINTED_DRIPSTONE_DRIP_WATER, SoundSource.PLAYERS, 1f, 0.8f);
	}

	/** The call-back is done: caught if the owner holds left click (held again), otherwise it drops. */
	private void arrive() {
		ICE.remove(owner, this);
		if (HOLDING.contains(owner)) {
			setState(State.HELD);
			HELD.put(owner, this);
		} else {
			drop();
		}
	}

	/** Starts the fall: the wall stops following (or melts) and is removed once the fall is done. */
	public void drop() {
		State s = state();
		if (s == State.DROPPING || s == State.SHATTERING || s == State.MELTING) return;
		setState(State.DROPPING);
		if (owner != null) {
			HELD.remove(owner, this);
			ICE.remove(owner, this);
		}
		if (level() instanceof ServerLevel level) {
			WaterFx.splash(level, position(), 40);
		}
	}

	// ---- solid ice ----

	/** A frozen wall is solid (both sides); water isn't. */
	@Override
	public void addCollisions(AABB area, List<VoxelShape> out) {
		if (state() != State.FROZEN) return;
		for (AABB box : iceBoxes()) {
			if (box.intersects(area)) out.add(Shapes.create(box));
		}
	}

	/** The frozen wall as boxes: each column of ice cells merged into one box. */
	private List<AABB> iceBoxes() {
		if (iceBoxes != null) return iceBoxes;
		Map<Long, List<Integer>> columns = new HashMap<>();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int n = WaterGrid.CELLS_PER_BLOCK;
		new WallShape().squished(frozenPose(), wallHeight() / 2.0, 1, frozenTime(), WaterGrid.WOBBLE,
				(x, y, z) -> level().getBlockState(pos.set(Math.floorDiv(x, n), Math.floorDiv(y, n), Math.floorDiv(z, n))).isSolid(),
				(x, y, z) -> columns.computeIfAbsent(WallShape.key(x, 0, z), k -> new ArrayList<>()).add(y));
		List<AABB> boxes = new ArrayList<>();
		double s = WaterGrid.CUBE;
		for (Map.Entry<Long, List<Integer>> col : columns.entrySet()) {
			int x = WallShape.kx(col.getKey()), z = WallShape.kz(col.getKey());
			List<Integer> ys = col.getValue();
			ys.sort(null);
			int start = ys.get(0), prev = start;
			for (int i = 1; i <= ys.size(); i++) {
				if (i < ys.size() && ys.get(i) == prev + 1) {
					prev = ys.get(i);
					continue;
				}
				boxes.add(new AABB(x * s, start * s, z * s, (x + 1) * s, (prev + 1) * s, (z + 1) * s));
				if (i < ys.size()) start = prev = ys.get(i);
			}
		}
		iceBoxes = boxes;
		return boxes;
	}

	// ---- syncing ----

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		if (accessor.equals(DATA_CENTER) || accessor.equals(DATA_FORWARD) || accessor.equals(DATA_UP) || accessor.equals(DATA_FROZEN_AT)) {
			frozenPose = null;
			iceBoxes = null;
		}
		if (accessor.equals(DATA_STATE) && level().isClientSide()) {
			State now = state();
			if (now == clientState) return;
			if (now == State.DROPPING && clientState == State.HELD) {
				// Keep the pose where it is now.
				Entity ownerEntity = level().getEntity(entityData.get(DATA_OWNER));
				if (ownerEntity != null) pose = poseFor(ownerEntity, 1);
			}
			clientStateBefore = clientState;
			clientState = now;
			clientStateStart = tickCount;
		}
	}

	@Override
	public void remove(Entity.RemovalReason reason) {
		if (owner != null) {
			HELD.remove(owner, this);
			ICE.remove(owner, this);
		}
		super.remove(reason);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_OWNER, -1);
		builder.define(DATA_HEIGHT, 3);
		builder.define(DATA_STATE, State.HELD.ordinal());
		builder.define(DATA_CENTER, new Vector3f());
		builder.define(DATA_FORWARD, new Vector3f(0, 0, 1));
		builder.define(DATA_UP, new Vector3f(0, 1, 0));
		builder.define(DATA_FROZEN_AT, 0);
		builder.define(DATA_DAMAGE, 0);
		builder.define(DATA_RETURN_TICKS, MIN_RETURN_TICKS);
		for (EntityDataAccessor<Vector3fc> slot : DATA_HITS) builder.define(slot, new Vector3f());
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
