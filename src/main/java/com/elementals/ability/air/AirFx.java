package com.elementals.ability.air;

import com.elementals.air.AirFxKind;
import com.elementals.network.ModNetworking;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Sends short air effects (voxel wisps) to nearby players, with their sounds. Server side. See docs/Bending Styles/Air/Air Abilities.md. */
public final class AirFx {
	private static final double FX_RANGE = 64;

	private AirFx() {
	}

	public static void play(ServerLevel level, AirFxKind kind, Vec3 at, Vec3 to, float extra) {
		play(level, kind, at, to, extra, -1, -1);
	}

	public static void play(ServerLevel level, AirFxKind kind, Vec3 at, Vec3 to, float extra, int a, int b) {
		ModNetworking.PlayAirFx payload = new ModNetworking.PlayAirFx(kind, at, to, extra, a, b);
		for (ServerPlayer p : PlayerLookup.around(level, at, FX_RANGE)) {
			if (ServerPlayNetworking.canSend(p, ModNetworking.PlayAirFx.TYPE)) ServerPlayNetworking.send(p, payload);
		}
	}

	/** A gust from {@code from} to {@code to}, arriving after {@code seconds}. */
	public static void streak(ServerLevel level, Vec3 from, Vec3 to, float seconds) {
		play(level, AirFxKind.STREAK, from, to, seconds);
		whoosh(level, from, 1.2f);
	}

	/** Air Blast: a swirling ball flying from {@code from} to {@code to} in {@code seconds}, bursting where it ends. */
	public static void ball(ServerLevel level, Vec3 from, Vec3 to, float seconds) {
		play(level, AirFxKind.BALL, from, to, seconds);
		level.playSound(null, from.x, from.y, from.z, SoundEvents.BREEZE_SHOOT, SoundSource.PLAYERS, 1f, 0.9f);
	}

	/** Air Swipe: a thick bright crescent from the eye in {@code direction}, {@code range} blocks far. */
	public static void swipe(ServerLevel level, Vec3 eye, Vec3 direction, float range) {
		play(level, AirFxKind.SWIPE, eye, direction, range);
		level.playSound(null, eye.x, eye.y, eye.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1f, 1.1f);
		whoosh(level, eye, 0.9f);
	}

	/** A ring of air bursting out around {@code at}. */
	public static void ring(ServerLevel level, Vec3 at, float radius) {
		play(level, AirFxKind.RING, at, Vec3.ZERO, radius);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 0.8f, 1.1f);
	}

	/** An impact burst where an attack hits. */
	public static void burst(ServerLevel level, Vec3 at, float radius) {
		play(level, AirFxKind.BURST, at, Vec3.ZERO, radius);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 0.6f, 1.4f);
	}

	/** Wind streaks behind {@code entity} for {@code seconds}. */
	public static void trail(ServerLevel level, Entity entity, float seconds) {
		play(level, AirFxKind.TRAIL, entity.position(), Vec3.ZERO, seconds, entity.getId(), -1);
	}

	/** Air Suction: a spiral stream from {@code pulled} to {@code bender}'s hands, with a ring around it, for {@code seconds}. */
	public static void pull(ServerLevel level, Entity bender, Entity pulled, float seconds) {
		play(level, AirFxKind.PULL, pulled.position(), bender.position(), seconds, bender.getId(), pulled.getId());
		level.playSound(null, pulled.getX(), pulled.getY(), pulled.getZ(), SoundEvents.BREEZE_INHALE, SoundSource.PLAYERS, 1f, 1.2f);
	}

	/** A small puff of wisps. */
	public static void puff(ServerLevel level, Vec3 at, int count) {
		play(level, AirFxKind.PUFF, at, Vec3.ZERO, count);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.BREEZE_IDLE_GROUND, SoundSource.PLAYERS, 0.4f, 1.6f);
	}

	/** The rush of moving air. */
	public static void whoosh(ServerLevel level, Vec3 at, float pitch) {
		level.playSound(null, at.x, at.y, at.z, SoundEvents.BREEZE_SHOOT, SoundSource.PLAYERS, 0.6f, pitch);
	}
}
