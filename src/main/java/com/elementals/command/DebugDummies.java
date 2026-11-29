package com.elementals.command;

import com.elementals.ability.water.WaterFx;
import com.elementals.entity.IceShardEntity;
import com.elementals.entity.WaterBallEntity;
import com.elementals.entity.WaterWallEntity;
import com.elementals.water.WaterSource;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Debug dummies (see /elementals dummy): a target dummy that shows the damage it takes and never dies, and turret
 * dummies that fire an attack at you every 3 seconds to test the Water Wall. Turret attacks do no damage, only
 * knockback and their other effects. See docs/Tech/Code Overview.md "Debug commands".
 */
public final class DebugDummies {
	public static final String TAG = "elementals_dummy";
	private static final int TURRET_INTERVAL = 3 * 20;
	private static final double TURRET_RANGE = 48;

	/** What a turret fires. */
	public enum Shot {
		ARROW, WATER_BALL, ICE_SHARD, WHIP;

		public String commandName() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	private static final class Turret {
		final UUID dummy, target;
		final Shot shot;
		int ticks;

		Turret(UUID dummy, UUID target, Shot shot) {
			this.dummy = dummy;
			this.target = target;
			this.shot = shot;
		}
	}

	private static final List<Turret> TURRETS = new ArrayList<>();

	private DebugDummies() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(DebugDummies::tick);
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damage, blocked) -> {
			if (!entity.entityTags().contains(TAG)) return;
			float total = TOTALS.merge(entity.getUUID(), damage, Float::sum);
			entity.setCustomName(Component.literal(String.format(Locale.ROOT, "Last hit: %.1f ♥  (%.1f ♥ total)", damage / 2, total / 2)));
			entity.setHealth(entity.getMaxHealth());
		});
		// Dummies never die.
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, damage) -> {
			if (!entity.entityTags().contains(TAG)) return true;
			entity.setHealth(entity.getMaxHealth());
			return false;
		});
	}

	/** Damage each dummy took in total. */
	private static final java.util.Map<UUID, Float> TOTALS = new java.util.HashMap<>();

	/** A target dummy 3 blocks in front of the player. */
	public static void spawnTarget(ServerPlayer player) {
		spawn(player, 3, Component.literal("Target dummy"));
	}

	/** A turret dummy 8 blocks in front of the player that fires {@code shot} at them every 3 seconds. */
	public static void spawnTurret(ServerPlayer player, Shot shot) {
		Husk dummy = spawn(player, 8, Component.literal("Turret: " + shot.commandName()));
		if (dummy != null) TURRETS.add(new Turret(dummy.getUUID(), player.getUUID(), shot));
	}

	/** Removes all dummies within 64 blocks of the player. */
	public static int removeNear(ServerPlayer player) {
		List<Husk> dummies = player.level().getEntitiesOfClass(Husk.class, player.getBoundingBox().inflate(64),
				e -> e.entityTags().contains(TAG));
		dummies.forEach(Entity::discard);
		return dummies.size();
	}

	private static Husk spawn(ServerPlayer player, double distance, Component name) {
		ServerLevel level = player.level();
		Husk dummy = EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
		if (dummy == null) return null;
		Vec3 look = player.getLookAngle();
		Vec3 flat = new Vec3(look.x, 0, look.z);
		flat = flat.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : flat.normalize();
		Vec3 at = player.position().add(flat.scale(distance));
		float yaw = (float) Math.toDegrees(Math.atan2(-flat.x, flat.z)) + 180;
		dummy.snapTo(at.x, player.getY(), at.z, yaw, 0);
		dummy.setYHeadRot(yaw);
		dummy.setNoAi(true);
		dummy.setSilent(true);
		dummy.setPersistenceRequired();
		dummy.addTag(TAG);
		dummy.setCustomName(name);
		dummy.setCustomNameVisible(true);
		level.addFreshEntity(dummy);
		return dummy;
	}

	private static void tick(MinecraftServer server) {
		Iterator<Turret> it = TURRETS.iterator();
		while (it.hasNext()) {
			Turret turret = it.next();
			Entity entity = null;
			for (ServerLevel level : server.getAllLevels()) {
				entity = level.getEntity(turret.dummy);
				if (entity != null) break;
			}
			if (!(entity instanceof LivingEntity dummy) || dummy.isRemoved()) {
				it.remove();
				continue;
			}
			if (++turret.ticks % TURRET_INTERVAL != 0) continue;
			ServerPlayer target = server.getPlayerList().getPlayer(turret.target);
			if (target == null || target.level() != dummy.level() || target.distanceTo(dummy) > TURRET_RANGE) continue;
			fire((ServerLevel) dummy.level(), dummy, target, turret.shot);
		}
	}

	/** Fires at the target. No damage: only knockback and the attack's other effects. */
	private static void fire(ServerLevel level, LivingEntity dummy, ServerPlayer target, Shot shot) {
		Vec3 from = dummy.getEyePosition();
		Vec3 aim = target.getBoundingBox().getCenter();
		Vec3 dir = aim.subtract(from).normalize();
		switch (shot) {
			case ARROW -> {
				Arrow arrow = new Arrow(level, dummy, new ItemStack(Items.ARROW), null);
				arrow.setBaseDamage(0);
				arrow.shoot(dir.x, dir.y, dir.z, 1.6f, 0);
				level.addFreshEntity(arrow);
			}
			case WATER_BALL -> {
				WaterBallEntity ball = new WaterBallEntity(dummy, level, 0);
				ball.setPos(from.x, from.y - 0.2, from.z);
				ball.shoot(dir.x, dir.y, dir.z, 1.5f, 0);
				level.addFreshEntity(ball);
			}
			case ICE_SHARD -> {
				IceShardEntity shard = new IceShardEntity(dummy, level, 0);
				shard.setPos(from.x, from.y - 0.2, from.z);
				shard.shoot(dir.x, dir.y, dir.z, 2f, 0);
				level.addFreshEntity(shard);
			}
			case WHIP -> {
				Vec3 start = WaterSource.bendingPoint(dummy, 1);
				Vec3 end = WaterWallEntity.frontHit(level, start, aim).orElse(aim);
				WaterFx.whip(level, start, end, dummy);
				if (end == aim) {
					target.push(dir.x * 0.4, 0.1, dir.z * 0.4);
					target.needsSync = true;
				}
			}
		}
	}
}
