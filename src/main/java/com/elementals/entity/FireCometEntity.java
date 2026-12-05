package com.elementals.entity;

import com.elementals.ability.Ability;
import com.elementals.ability.fire.FireFx;
import com.elementals.air.Motion;
import com.elementals.bending.AbilityLevels;
import com.elementals.fire.GroundFlames;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
 * Fire Comet: a huge ball of fire (about 1.5 blocks wide) thrown up into a high arc that comes down on the spot the
 * owner aimed at (up to 30 blocks away). It moves fast, but goes high enough that people have time to dodge: about
 * 1 second for a close throw up to 2 seconds at 30 blocks, 8 to 16 blocks above the straight line. It explodes where
 * it lands (or on anything it hits on the way): damage (most in the middle), a knockback and fire for everyone in it,
 * a camera shake, and ground flames over the area. No block damage. Walls stop it (it explodes there; an Ice Wall
 * takes a big hit). See docs/Bending Styles/Fire/Fire Abilities/Fire Comet.md.
 */
public class FireCometEntity extends Entity {
	/** How far it can be aimed, and its radius (it is about 1.5 blocks wide). */
	public static final double MAX_DISTANCE = 30, RADIUS = 0.75;
	/** The flight: ticks = BASE_TICKS + TICKS_PER_BLOCK * distance; height above the line = BASE_HEIGHT + HEIGHT_PER_BLOCK * distance. */
	private static final double BASE_TICKS = 16, TICKS_PER_BLOCK = 0.8, BASE_HEIGHT = 6, HEIGHT_PER_BLOCK = 0.33;
	private static final float BURN_SECONDS = 4;

	private UUID owner;
	private Ability ability;
	private Vec3 from = Vec3.ZERO, target = Vec3.ZERO;
	private int flightTicks = 20, flown;
	private double height;
	private double blastRadius = 3;
	private float damage;

	public FireCometEntity(EntityType<? extends FireCometEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	public static void launch(ServerPlayer owner, Ability ability, Vec3 from, Vec3 target, double blastRadius, float damage) {
		FireCometEntity c = new FireCometEntity(ModEntities.FIRE_COMET, owner.level());
		c.owner = owner.getUUID();
		c.ability = ability;
		c.from = from;
		c.target = target;
		double distance = from.distanceTo(target);
		c.flightTicks = (int) Math.round(BASE_TICKS + TICKS_PER_BLOCK * distance);
		c.height = BASE_HEIGHT + HEIGHT_PER_BLOCK * distance;
		c.blastRadius = blastRadius;
		c.damage = damage;
		c.setPos(from.subtract(0, RADIUS, 0));
		c.setDeltaMovement(c.at(1).subtract(from));
		owner.level().addFreshEntity(c);
		FireFx.roar(owner.level(), from, 1.4f);
	}

	/** The middle of the ball {@code tick} ticks after the throw: a parabola from the hands to the target. */
	private Vec3 at(int tick) {
		double s = Math.min(1, tick / (double) flightTicks);
		return from.lerp(target, s).add(0, 4 * height * s * (1 - s), 0);
	}

	/** The middle of the ball. */
	public Vec3 center() {
		return position().add(0, RADIUS, 0);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) {
			setPos(position().add(getDeltaMovement()));
			return;
		}
		Vec3 here = center();
		Vec3 next = at(flown + 1);
		Vec3 step = next.subtract(here);
		Vec3 ahead = step.lengthSqr() < 1.0E-6 ? next : next.add(step.normalize().scale(RADIUS));
		ServerPlayer player = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
		// Walls: it explodes there.
		var wall = FireFx.hitWall(level, here, ahead);
		if (wall.isPresent()) {
			explode(level, player, wall.get().subtract(step.normalize().scale(0.3)));
			return;
		}
		HitResult block = level.clip(new ClipContext(here, ahead, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		if (block.getType() != HitResult.Type.MISS) {
			explode(level, player, block.getLocation().subtract(step.normalize().scale(0.3)));
			return;
		}
		AABB box = new AABB(here, next).inflate(RADIUS);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && !e.isSpectator() && (player == null || e != player))) {
			explode(level, player, here);
			return;
		}
		flown++;
		setPos(next.subtract(0, RADIUS, 0));
		setDeltaMovement(at(flown + 1).subtract(next));
		if (flown >= flightTicks) explode(level, player, next);
		else if (tickCount % 6 == 0) level.playSound(null, here.x, here.y, here.z, SoundEvents.BLAZE_BURN, SoundSource.PLAYERS, 1.2f, 0.5f);
	}

	/** The explosion at {@code at}. */
	public void explode(ServerLevel level, ServerPlayer player, Vec3 at) {
		explode(level, player, ability, at, blastRadius, damage);
		discard();
	}

	/** An explosion of fire (also used when Fire Comet backfires on you). */
	public static void explode(ServerLevel level, ServerPlayer player, Ability ability, Vec3 at, double radius, float damage) {
		FireFx.explosion(level, at, (float) radius, FireFx.SHAKE_STRONG);
		AABB area = new AABB(at, at).inflate(radius);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area, e -> e.isAlive() && !e.isSpectator())) {
			double d = e.getBoundingBox().getCenter().distanceTo(at);
			if (d > radius) continue;
			double k = 1 - 0.6 * d / radius; // full in the middle, less towards the edge
			DamageSource source = player != null ? level.damageSources().playerAttack(player) : level.damageSources().inFire();
			e.hurtServer(level, source, (float) (damage * k));
			e.igniteForSeconds(BURN_SECONDS);
			Vec3 away = e.position().subtract(at);
			away = away.lengthSqr() < 1.0E-4 ? new Vec3(0, 1, 0) : away.normalize();
			e.push(away.x * 1.2 * k, 0.5 * k, away.z * 1.2 * k);
			Motion.sync(e);
			if (player != null && ability != null && e != player) AbilityLevels.hit(player, ability);
		}
		GroundFlames.light(level, GroundFlames.ground(level, at.add(0, 0.5, 0)), radius * 0.8);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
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
