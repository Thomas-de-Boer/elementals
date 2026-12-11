package com.elementals.entity;

import com.elementals.ability.Ability;
import com.elementals.ability.air.AirFx;
import com.elementals.air.AirSpin;
import com.elementals.bending.AbilityLevels;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * A small tornado that travels along the ground. For its whole life it follows the spot the owner's crosshair points
 * at on the ground (no holding click), up to 20 blocks from them, at about 5 blocks per second. Mobs it touches are
 * picked up, spun around and flung out (1 heart). It can't pass through a wall: it goes around it, or over it when
 * there is no way around. See docs/Bending Styles/Air Abilities/Tornado.md.
 */
public class TornadoEntity extends Entity {
	private static final EntityDataAccessor<Float> DATA_HEIGHT = SynchedEntityData.defineId(TornadoEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Integer> DATA_LIFE = SynchedEntityData.defineId(TornadoEntity.class, EntityDataSerializers.INT);
	/** How much bigger than at level 1 (1 to 4): its width. Its height is set on its own. */
	private static final EntityDataAccessor<Float> DATA_SCALE = SynchedEntityData.defineId(TornadoEntity.class, EntityDataSerializers.FLOAT);

	/** Blocks per tick (5 per second), how far from the owner it can go, and its radius at the bottom and top at level 1. */
	public static final double SPEED = 0.15, MAX_DISTANCE = 20, BOTTOM_RADIUS = 0.6, TOP_RADIUS = 1.5;
	/** How fast caught things turn and rise, and how hard they are flung out. */
	private static final double TURN = 0.45, RISE = 0.18, FLING = 1.1;
	/** Players were flung far too far: they get a quarter of the throw (2026-12-11). Moves 3 blocks/s (was 5). */
	private static final double PLAYER_FLING = 0.25;
	/** It grows at the start and dies down at the end (ticks). */
	public static final int GROW_TICKS = 8;

	/** Server side: each player's tornado (one at a time). */
	private static final java.util.Map<UUID, TornadoEntity> TORNADOES = new java.util.HashMap<>();

	private UUID owner;
	private Ability ability;
	private float damage;
	private double maxDistance = MAX_DISTANCE;
	/** Extra height above the ground while it goes over a wall. */
	private double lift;
	private final AirSpin spin = new AirSpin();

	public TornadoEntity(EntityType<? extends TornadoEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	public static TornadoEntity spawn(ServerPlayer owner, Ability ability, Vec3 at, int life, float height, float scale, float damage, double maxDistance) {
		dismiss(owner);
		TornadoEntity t = new TornadoEntity(ModEntities.TORNADO, owner.level());
		t.owner = owner.getUUID();
		t.ability = ability;
		t.damage = damage;
		t.maxDistance = maxDistance;
		t.entityData.set(DATA_LIFE, life);
		t.entityData.set(DATA_HEIGHT, height);
		t.entityData.set(DATA_SCALE, scale);
		t.setPos(at);
		owner.level().addFreshEntity(t);
		TORNADOES.put(owner.getUUID(), t);
		return t;
	}

	/** The player's tornado disappears (they bend something else, or make a new one). */
	public static void dismiss(ServerPlayer owner) {
		TornadoEntity t = TORNADOES.remove(owner.getUUID());
		if (t != null && !t.isRemoved()) {
			if (t.level() instanceof ServerLevel level) AirFx.puff(level, t.position().add(0, 1, 0), 20);
			t.discard();
		}
	}

	public float height() {
		return entityData.get(DATA_HEIGHT);
	}

	public float scale() {
		return entityData.get(DATA_SCALE);
	}

	public double bottomRadius() {
		return BOTTOM_RADIUS * scale();
	}

	public double topRadius() {
		return TOP_RADIUS * scale();
	}

	public int life() {
		return entityData.get(DATA_LIFE);
	}

	/** 0 to 1: grows at the start, dies down at the end. */
	public float strength(float partial) {
		float age = tickCount + partial;
		return (float) Math.clamp(Math.min(age / GROW_TICKS, (life() - age) / GROW_TICKS), 0, 1);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		ServerPlayer player = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
		if (tickCount >= life() || player == null || !player.isAlive() || player.level() != level) {
			spin.releaseAll();
			discard();
			return;
		}
		move(level, player);
		Vec3 base = position();
		double height = height();
		// Catch the mobs it touches.
		double top = topRadius(), bottom = bottomRadius();
		AABB area = new AABB(base.x - top, base.y - 0.5, base.z - top, base.x + top, base.y + height, base.z + top);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area, e -> e != player && e.isAlive() && !e.isSpectator())) {
			double h = Math.clamp((e.getY() - base.y) / height, 0, 1);
			double r = bottom + (top - bottom) * h + e.getBbWidth() / 2;
			if (e.position().subtract(base).horizontalDistance() <= r && spin.canCatch(e)) spin.catchEntity(e, base);
		}
		spin.step(base, 0.9 * scale(), height, TURN / Math.sqrt(scale()), RISE * Math.sqrt(scale()), FLING * Math.sqrt(scale()), PLAYER_FLING, e -> {
			if (e instanceof LivingEntity living) {
				living.hurtServer(level, player.damageSources().playerAttack(player), damage);
				if (ability != null) AbilityLevels.hit(player, ability);
			}
		});
		if (tickCount % 10 == 0) AirFx.whoosh(level, base.add(0, 1, 0), 0.6f);
	}

	/** One step towards the spot the owner's crosshair points at, around (or over) walls, following the ground. */
	private void move(ServerLevel level, ServerPlayer player) {
		Vec3 eye = player.getEyePosition();
		Vec3 end = eye.add(player.getLookAngle().scale(maxDistance + 4));
		HitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		Vec3 aim = hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
		// Never further from the owner than its range.
		Vec3 fromOwner = new Vec3(aim.x - player.getX(), 0, aim.z - player.getZ());
		if (fromOwner.length() > maxDistance) aim = player.position().add(fromOwner.normalize().scale(maxDistance)).add(0, aim.y - player.getY(), 0);

		Vec3 pos = position();
		Vec3 flat = new Vec3(aim.x - pos.x, 0, aim.z - pos.z);
		double dist = flat.length();
		if (dist < 0.05) {
			settle(level, pos);
			return;
		}
		Vec3 dir = flat.scale(1 / dist);
		double step = Math.min(SPEED, dist);
		// Straight on if it can; otherwise around the wall (turning up to 90 degrees each way); otherwise up and over it.
		for (double turn : new double[]{0, Math.PI / 4, -Math.PI / 4, Math.PI / 2, -Math.PI / 2}) {
			Vec3 d = rotate(dir, turn);
			Vec3 next = pos.add(d.scale(step));
			if (!blocked(level, pos, next)) {
				settle(level, next);
				return;
			}
		}
		lift = Math.min(lift + 0.35, 5);
		Vec3 next = pos.add(dir.scale(step));
		setPos(next.x, groundY(level, next) + lift, next.z);
	}

	/** Moves to {@code next}, on the ground (coming down slowly after going over a wall). */
	private void settle(ServerLevel level, Vec3 next) {
		double ground = groundY(level, next);
		double y = Math.max(ground, Math.max(next.y - 0.35, ground));
		if (y > ground + 0.01) {
			// Still above the ground after a wall: sink back, but not into a wall below.
			double down = Math.max(ground, getY() - 0.35);
			y = blocked(level, position(), new Vec3(next.x, down, next.z)) ? getY() : down;
		}
		lift = Math.max(0, y - ground);
		setPos(next.x, y, next.z);
	}

	/** A wall (Water, Ice or Earth Wall) between {@code from} and {@code to}, anywhere up the lower part of the tornado. */
	private boolean blocked(ServerLevel level, Vec3 from, Vec3 to) {
		for (double h = 0.3; h < Math.min(height(), 3.5); h += 1) {
			if (AttackBlocker.first(level, from.add(0, h, 0), to.add(0, h, 0)).isPresent()) return true;
		}
		return false;
	}

	/** The top of the ground under {@code at}: up to 1.5 blocks up (a step), or down to 6 below. */
	private double groundY(ServerLevel level, Vec3 at) {
		BlockPos.MutableBlockPos pos = BlockPos.containing(at.x, at.y + 1.5, at.z).mutable();
		for (int i = 0; i < 8; i++) {
			if (level.getBlockState(pos).isSolid()) return pos.getY() + 1;
			pos.move(0, -1, 0);
		}
		return at.y - 0.4;
	}

	private static Vec3 rotate(Vec3 d, double angle) {
		double c = Math.cos(angle), s = Math.sin(angle);
		return new Vec3(d.x * c - d.z * s, 0, d.x * s + d.z * c);
	}

	@Override
	public void remove(Entity.RemovalReason reason) {
		spin.releaseAll();
		if (owner != null) TORNADOES.remove(owner, this);
		super.remove(reason);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_HEIGHT, 4f);
		builder.define(DATA_LIFE, 120);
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
