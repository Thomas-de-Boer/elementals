package com.elementals.ability.fire;

import com.elementals.ability.earth.EarthFx;
import com.elementals.entity.AttackBlocker;
import com.elementals.entity.WaterWallEntity;
import com.elementals.fire.FireFxKind;
import com.elementals.network.ModNetworking;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * Sends short fire effects (fire voxels) to nearby players, with their sounds, and handles fire hitting walls. The
 * weight of fire: whooshes and roars (vanilla sounds mixed), and a camera shake on big moves. Server side.
 * See docs/Bending Styles/Fire/Fire Abilities.md "Look remake".
 */
public final class FireFx {
	private static final double FX_RANGE = 64;
	/** Camera shake strengths: the comet's explosion strong, the dragons' end medium, a Fire Blast explosion light. */
	public static final float SHAKE_STRONG = 1f, SHAKE_MEDIUM = 0.5f, SHAKE_LIGHT = 0.2f;

	private FireFx() {
	}

	public static void play(ServerLevel level, FireFxKind kind, Vec3 at, Vec3 to, float extra, int a) {
		ModNetworking.PlayFireFx payload = new ModNetworking.PlayFireFx(kind, at, to, extra, a);
		for (ServerPlayer p : PlayerLookup.around(level, at, FX_RANGE)) {
			if (ServerPlayNetworking.canSend(p, ModNetworking.PlayFireFx.TYPE)) ServerPlayNetworking.send(p, payload);
		}
	}

	public static void play(ServerLevel level, FireFxKind kind, Vec3 at, Vec3 to, float extra) {
		play(level, kind, at, to, extra, -1);
	}

	/** Fire Blast: a cone of fire from {@code from} to {@code to} in {@code seconds}, {@code endWidth} blocks across at the end. */
	public static void cone(ServerLevel level, Vec3 from, Vec3 to, float seconds, float endWidth) {
		play(level, FireFxKind.CONE, from, to, seconds, Math.round(endWidth * 100));
		whoosh(level, from, 1f);
	}

	/** A whoosh of fire leaving the hands. */
	public static void whoosh(ServerLevel level, Vec3 at, float volume) {
		level.playSound(null, at.x, at.y, at.z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.8f * volume, 0.9f);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.BREEZE_SHOOT, SoundSource.PLAYERS, 0.5f * volume, 0.6f);
	}

	/** A deep roar of a lot of fire at once (the comet). */
	public static void roar(ServerLevel level, Vec3 at, float volume) {
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GHAST_SHOOT, SoundSource.PLAYERS, 0.9f * volume, 0.5f);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, volume, 0.5f);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, volume, 0.6f);
	}

	/** Shakes the camera of everyone close (within 16 blocks, weaker further away), like heavy earth does. */
	public static void shake(ServerLevel level, Vec3 at, float strength) {
		EarthFx.shake(level, at, strength);
	}

	public static void burst(ServerLevel level, Vec3 at, float radius) {
		play(level, FireFxKind.BURST, at, Vec3.ZERO, radius);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.7f, 1.2f);
	}

	public static void flames(ServerLevel level, Vec3 center, double radius, float seconds) {
		play(level, FireFxKind.FLAMES, center, new Vec3(radius, 0, 0), seconds);
	}

	/** Fire Arc: the ring of fire of a spinning kick, around {@code feet}, starting in {@code direction}. */
	public static void ring(ServerLevel level, Vec3 feet, Vec3 direction, float range) {
		play(level, FireFxKind.RING, feet, direction, range);
		level.playSound(null, feet.x, feet.y, feet.z, SoundEvents.BREEZE_SHOOT, SoundSource.PLAYERS, 0.8f, 0.7f);
		level.playSound(null, feet.x, feet.y, feet.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1f, 0.7f);
	}

	/** Fire Daggers: flame {@code n} lights up at the hands (sparks and a little flick of fire). */
	public static void ignite(ServerLevel level, Vec3 hands, int n) {
		play(level, FireFxKind.IGNITE, hands, Vec3.ZERO, n);
		level.playSound(null, hands.x, hands.y, hands.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.35f, 1.5f + n * 0.12f);
	}

	public static void jet(ServerLevel level, Entity entity, float seconds) {
		play(level, FireFxKind.JET, entity.position(), Vec3.ZERO, seconds, entity.getId());
		whoosh(level, entity.position(), 1.1f);
	}

	public static void smoke(ServerLevel level, Vec3 at, int count) {
		play(level, FireFxKind.SMOKE, at, Vec3.ZERO, count);
	}

	public static void sparks(ServerLevel level, Vec3 at, int count) {
		play(level, FireFxKind.SPARKS, at, Vec3.ZERO, count);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.3f, 1.8f);
	}

	public static void steam(ServerLevel level, Vec3 at, int count) {
		play(level, FireFxKind.STEAM, at, Vec3.ZERO, count);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.8f, 1f);
	}

	public static void dart(ServerLevel level, Vec3 from, Vec3 to, float seconds) {
		play(level, FireFxKind.DART, from, to, seconds);
		level.playSound(null, from.x, from.y, from.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.5f, 1.8f);
		level.playSound(null, from.x, from.y, from.z, SoundEvents.BREEZE_SHOOT, SoundSource.PLAYERS, 0.3f, 1.6f);
	}

	/** An explosion of fire, {@code radius} blocks around, with a camera shake of {@code shake} (0 for none). */
	public static void explosion(ServerLevel level, Vec3 at, float radius, float shake) {
		play(level, FireFxKind.EXPLOSION, at, Vec3.ZERO, radius);
		float big = Math.min(1, radius / 4);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.6f + 0.8f * big, 1.1f - 0.35f * big);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.DRAGON_FIREBALL_EXPLODE, SoundSource.PLAYERS, 0.4f + 0.6f * big, 0.8f);
		if (shake > 0) shake(level, at, shake);
	}

	/**
	 * Fire running into a wall on its way from {@code from} to {@code to}: a Water Wall stops it and puts it out (steam),
	 * an Earth Wall stops it, an Ice Wall stops it and takes a big hit (it melts fast). Returns where it stopped.
	 * See docs/Bending Styles/Fire/Fire Abilities.md "Fire and walls".
	 */
	public static Optional<Vec3> hitWall(ServerLevel level, Vec3 from, Vec3 to) {
		Optional<AttackBlocker.Hit> hit = AttackBlocker.first(level, from, to);
		if (hit.isEmpty()) return Optional.empty();
		AttackBlocker blocker = hit.get().blocker();
		Vec3 at = hit.get().crossing().at();
		if (blocker instanceof WaterWallEntity wall && wall.state() == WaterWallEntity.State.FROZEN) {
			blocker.struck(level, hit.get().crossing(), WaterWallEntity.BIG_HIT);
			steam(level, at, 10);
		} else if (blocker instanceof WaterWallEntity) {
			steam(level, at, 16);
		} else {
			burst(level, at, 0.5f);
		}
		return Optional.of(at);
	}
}
