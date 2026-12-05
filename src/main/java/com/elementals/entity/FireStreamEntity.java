package com.elementals.entity;

import com.elementals.ability.Ability;
import com.elementals.ability.fire.FireFx;
import com.elementals.bending.AbilityLevels;
import com.elementals.chi.Chi;
import com.elementals.fire.GroundFlames;
import com.elementals.water.WaterSource;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Fire Stream: a flamethrower from the owner's hands, where they look, while they hold left click (chi per second,
 * a time limit by level). Everything in the stream takes damage every half second and catches fire; where it touches
 * the ground it leaves ground flames. Walls stop it; on an Ice Wall it is one big hit per second.
 * See docs/Bending Styles/Fire/Fire Abilities/Fire Stream.md.
 */
public class FireStreamEntity extends Entity {
	private static final EntityDataAccessor<Integer> DATA_OWNER = SynchedEntityData.defineId(FireStreamEntity.class, EntityDataSerializers.INT);
	/** How far it reaches now (shorter when a block or wall is in the way). */
	private static final EntityDataAccessor<Float> DATA_REACH = SynchedEntityData.defineId(FireStreamEntity.class, EntityDataSerializers.FLOAT);

	public static final float CHI_PER_SECOND = 6f;
	private static final int HIT_EVERY = 10, WALL_EVERY = 20;
	private static final float BURN_SECONDS = 2;
	/** How wide the stream is: at the hands, and how much it widens per block. */
	public static final double START_WIDTH = 0.25, WIDEN = 0.12;

	private static final Map<UUID, FireStreamEntity> STREAMS = new HashMap<>();

	private UUID owner;
	private Ability ability;
	private float maxReach, damage;
	private int maxTicks;

	public FireStreamEntity(EntityType<? extends FireStreamEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	public static void init() {
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			FireStreamEntity s = STREAMS.remove(handler.getPlayer().getUUID());
			if (s != null) s.discard();
		});
	}

	public static void start(ServerPlayer player, Ability ability, float reach, int maxTicks, float damage) {
		FireStreamEntity old = STREAMS.remove(player.getUUID());
		if (old != null) old.discard();
		FireStreamEntity s = new FireStreamEntity(ModEntities.FIRE_STREAM, player.level());
		s.owner = player.getUUID();
		s.ability = ability;
		s.maxReach = reach;
		s.maxTicks = maxTicks;
		s.damage = damage;
		s.entityData.set(DATA_OWNER, player.getId());
		s.entityData.set(DATA_REACH, reach);
		s.setPos(player.position());
		player.level().addFreshEntity(s);
		STREAMS.put(player.getUUID(), s);
	}

	/** True while the player keeps a stream going (chi doesn't regenerate then). */
	public static boolean isHolding(ServerPlayer player) {
		return STREAMS.containsKey(player.getUUID());
	}

	public int ownerId() {
		return entityData.get(DATA_OWNER);
	}

	public float reach() {
		return entityData.get(DATA_REACH);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		ServerPlayer player = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
		if (player == null || !player.isAlive() || player.level() != level || player.isUnderWater() || tickCount > maxTicks
				|| !WaterWallEntity.holdsClick(player) || !Chi.tryUse(player, CHI_PER_SECOND / 20f)) {
			discard();
			return;
		}
		setPos(player.position());
		Vec3 from = WaterSource.bendingPoint(player);
		Vec3 look = player.getLookAngle();
		Vec3 end = from.add(look.scale(maxReach));
		// Blocks and walls cut it short.
		HitResult block = level.clip(new ClipContext(from, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
		boolean hitsBlock = block.getType() != HitResult.Type.MISS;
		if (hitsBlock) end = block.getLocation();
		var wall = AttackBlocker.first(level, from, end);
		if (wall.isPresent()) end = wall.get().crossing().at();
		float reach = (float) from.distanceTo(end);
		entityData.set(DATA_REACH, reach);

		if (tickCount % WALL_EVERY == 0 && wall.isPresent()) FireFx.hitWall(level, from, end.add(look.scale(0.2)));
		if (tickCount % HIT_EVERY == 0) {
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(reach + 1),
					e -> e != player && e.isAlive() && !e.isSpectator())) {
				Vec3 c = e.getBoundingBox().getCenter();
				Vec3 rel = c.subtract(from);
				double along = rel.dot(look);
				if (along < 0 || along > reach + e.getBbWidth() / 2) continue;
				double off = rel.subtract(look.scale(along)).length() - e.getBbWidth() / 2;
				if (off > START_WIDTH + WIDEN * along + 0.3) continue;
				e.hurtServer(level, player.damageSources().playerAttack(player), damage);
				e.igniteForSeconds(BURN_SECONDS);
				if (ability != null) AbilityLevels.hit(player, ability);
			}
			// Where it touches the ground: ground flames.
			if (hitsBlock && wall.isEmpty()) GroundFlames.light(level, GroundFlames.ground(level, end.add(0, 0.3, 0)), 0.7, 1.5f);
		}
		if (tickCount == 1) FireFx.whoosh(level, from, 1f);
		if (tickCount % 6 == 0) level.playSound(null, from.x, from.y, from.z, SoundEvents.BLAZE_BURN, SoundSource.PLAYERS, 0.6f, 1.3f);
		// The low roar of the flamethrower.
		if (tickCount % 14 == 0) level.playSound(null, from.x, from.y, from.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.45f, 0.55f);
	}

	@Override
	public void remove(Entity.RemovalReason reason) {
		if (owner != null) STREAMS.remove(owner, this);
		super.remove(reason);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_OWNER, -1);
		builder.define(DATA_REACH, 5f);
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
