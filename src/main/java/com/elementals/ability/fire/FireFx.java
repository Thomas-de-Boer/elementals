package com.elementals.ability.fire;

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

/** Sends short fire effects (fire voxels) to nearby players, with their sounds, and handles fire hitting walls. Server side. */
public final class FireFx {
	private static final double FX_RANGE = 64;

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

	public static void ball(ServerLevel level, Vec3 from, Vec3 to, float seconds) {
		play(level, FireFxKind.BALL, from, to, seconds);
		level.playSound(null, from.x, from.y, from.z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.9f, 1.1f);
	}

	public static void burst(ServerLevel level, Vec3 at, float radius) {
		play(level, FireFxKind.BURST, at, Vec3.ZERO, radius);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.7f, 1.2f);
	}

	public static void flames(ServerLevel level, Vec3 center, double radius, float seconds) {
		play(level, FireFxKind.FLAMES, center, new Vec3(radius, 0, 0), seconds);
	}

	public static void arc(ServerLevel level, Vec3 from, Vec3 direction, float range) {
		play(level, FireFxKind.ARC, from, direction, range);
		level.playSound(null, from.x, from.y, from.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1f, 0.8f);
	}

	public static void jet(ServerLevel level, Entity entity, float seconds) {
		play(level, FireFxKind.JET, entity.position(), Vec3.ZERO, seconds, entity.getId());
		level.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1f, 0.7f);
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
	}

	public static void explosion(ServerLevel level, Vec3 at, float radius) {
		play(level, FireFxKind.EXPLOSION, at, Vec3.ZERO, radius);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.2f, 0.8f);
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
