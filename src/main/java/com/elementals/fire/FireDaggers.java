package com.elementals.fire;

import com.elementals.ability.Abilities;
import com.elementals.ability.Ability;
import com.elementals.ability.PendingCasts;
import com.elementals.ability.fire.FireFx;
import com.elementals.ability.water.WaterFx;
import com.elementals.bending.AbilityLevels;
import com.elementals.network.ModNetworking;
import com.elementals.water.WaterSource;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Fire Daggers ammo: the darts a player has (4, or 2 for the weak version), shown on their HUD. A left click with
 * nothing typed throws one: fast and straight at the crosshair, up to 20 blocks, 1 heart and 2 seconds of fire.
 * Unused darts go out after 15 seconds. Server side. See docs/Bending Styles/Fire/Fire Abilities/Fire Daggers.md.
 */
public final class FireDaggers {
	public static final int DARTS = 4;
	private static final int EXPIRE_TICKS = 15 * 20;
	private static final double RANGE = 20, SPEED = 50;
	private static final float DAMAGE = 2, BURN_SECONDS = 2;

	private record Ammo(int count, long until, float damage) {
	}

	private static final Map<UUID, Ammo> AMMO = new HashMap<>();

	private FireDaggers() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(FireDaggers::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> AMMO.remove(handler.getPlayer().getUUID()));
	}

	/** Gives {@code count} darts (replacing any left), each doing {@code damage}. */
	public static void give(ServerPlayer player, int count, float damage) {
		AMMO.put(player.getUUID(), new Ammo(count, player.level().getServer().getTickCount() + EXPIRE_TICKS, damage));
		sync(player, count);
	}

	public static int count(ServerPlayer player) {
		Ammo a = AMMO.get(player.getUUID());
		return a == null ? 0 : a.count;
	}

	/** Left click with nothing typed: throws one dart, if there is one. */
	public static void throwDart(ServerPlayer player) {
		Ammo a = AMMO.get(player.getUUID());
		if (a == null || a.count <= 0 || !player.isAlive()) return;
		int left = a.count - 1;
		if (left > 0) AMMO.put(player.getUUID(), new Ammo(left, a.until, a.damage));
		else AMMO.remove(player.getUUID());
		sync(player, left);

		ServerLevel level = player.level();
		Vec3 eye = player.getEyePosition(), dir = player.getLookAngle();
		Optional<LivingEntity> target = WaterFx.firstEntity(player, eye, dir, RANGE, 0.35);
		Vec3 end = target.map(e -> e.getBoundingBox().getCenter()).orElseGet(() -> WaterFx.blockHit(player, eye, eye.add(dir.scale(RANGE))));
		Vec3 from = WaterSource.bendingPoint(player);
		int ticks = Math.max(1, (int) Math.round(from.distanceTo(end) / SPEED * 20));
		FireFx.dart(level, from, end, ticks / 20f);
		Ability ability = Abilities.FIRE_DAGGERS;
		float damage = a.damage;
		PendingCasts.schedule(player, ticks, p -> {
			if (FireFx.hitWall(level, eye, end.add(dir.scale(0.3))).isPresent()) return;
			if (target.isEmpty() || !target.get().isAlive() || target.get().level() != level) return;
			LivingEntity e = target.get();
			e.hurtServer(level, p.damageSources().playerAttack(p), damage);
			e.igniteForSeconds(BURN_SECONDS);
			AbilityLevels.hit(p, ability);
		});
	}

	/** The damage of one dart at this player's level and the fire strength. */
	public static float damage(double power, double fire) {
		return (float) (DAMAGE * power * fire);
	}

	private static void sync(ServerPlayer player, int count) {
		if (ServerPlayNetworking.canSend(player, ModNetworking.DaggerAmmo.TYPE)) ServerPlayNetworking.send(player, new ModNetworking.DaggerAmmo(count));
	}

	private static void tick(MinecraftServer server) {
		if (AMMO.isEmpty()) return;
		long now = server.getTickCount();
		AMMO.entrySet().removeIf(e -> {
			if (now < e.getValue().until) return false;
			ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
			if (p != null) sync(p, 0);
			return true;
		});
	}
}
