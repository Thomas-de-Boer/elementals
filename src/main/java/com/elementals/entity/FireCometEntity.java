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
 * Fire Comet: a huge, slow ball of fire (about 1.5 blocks wide) flying straight towards where the owner aimed, up to
 * 30 blocks, exploding where it lands: damage (most in the middle), a knockback and fire for everyone in it, and
 * ground flames over the area. No block damage. Walls stop it (it explodes there; an Ice Wall takes a big hit).
 * See docs/Bending Styles/Fire/Fire Abilities/Fire Comet.md.
 */
public class FireCometEntity extends Entity {
	/** Blocks per tick (8 per second), how far it flies, and its radius (it is about 1.5 blocks wide). */
	public static final double SPEED = 0.4, MAX_DISTANCE = 30, RADIUS = 0.75;
	private static final float BURN_SECONDS = 4;

	private UUID owner;
	private Ability ability;
	private Vec3 direction = new Vec3(0, 0, 1);
	private double travelled, blastRadius = 3;
	private float damage;

	public FireCometEntity(EntityType<? extends FireCometEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	public static void launch(ServerPlayer owner, Ability ability, Vec3 from, Vec3 direction, double blastRadius, float damage) {
		FireCometEntity c = new FireCometEntity(ModEntities.FIRE_COMET, owner.level());
		c.owner = owner.getUUID();
		c.ability = ability;
		c.direction = direction.normalize();
		c.blastRadius = blastRadius;
		c.damage = damage;
		c.setPos(from.subtract(0, RADIUS, 0));
		c.setDeltaMovement(c.direction.scale(SPEED));
		owner.level().addFreshEntity(c);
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
		Vec3 from = center();
		Vec3 to = from.add(direction.scale(SPEED));
		ServerPlayer player = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
		// Walls: it explodes there.
		var wall = FireFx.hitWall(level, from, to.add(direction.scale(RADIUS)));
		if (wall.isPresent()) {
			explode(level, player, wall.get().subtract(direction.scale(0.3)));
			return;
		}
		HitResult block = level.clip(new ClipContext(from, to.add(direction.scale(RADIUS)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		if (block.getType() != HitResult.Type.MISS) {
			explode(level, player, block.getLocation().subtract(direction.scale(0.3)));
			return;
		}
		AABB box = new AABB(from, to).inflate(RADIUS);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && !e.isSpectator() && (player == null || e != player))) {
			explode(level, player, from);
			return;
		}
		travelled += SPEED;
		setPos(to.subtract(0, RADIUS, 0));
		setDeltaMovement(direction.scale(SPEED));
		if (travelled >= MAX_DISTANCE) explode(level, player, to);
		else if (tickCount % 8 == 0) level.playSound(null, from.x, from.y, from.z, SoundEvents.BLAZE_BURN, SoundSource.PLAYERS, 1f, 0.5f);
	}

	/** The explosion at {@code at}. */
	public void explode(ServerLevel level, ServerPlayer player, Vec3 at) {
		explode(level, player, ability, at, blastRadius, damage);
		discard();
	}

	/** An explosion of fire (also used when Fire Comet backfires on you). */
	public static void explode(ServerLevel level, ServerPlayer player, Ability ability, Vec3 at, double radius, float damage) {
		FireFx.explosion(level, at, (float) radius);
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
