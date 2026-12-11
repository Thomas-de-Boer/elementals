package com.elementals.ability.water;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import com.elementals.network.ModNetworking;
import com.elementals.water.WaterFxKind;
import com.elementals.entity.WaterWallEntity;
import com.elementals.water.WaterFxAnchor;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;
import java.util.function.Consumer;

/** Shared effects and aiming helpers for water abilities. Server side. Water effects are drawn by the client as water cubes. */
public final class WaterFx {
	private WaterFx() {
	}

	/** How far away players see bent-water effects. */
	private static final double FX_RANGE = 64;

	/** Asks the clients near {@code at} to play a bent-water effect (drawn as water cubes, see docs/Tech/Water Rendering.md). */
	public static void play(ServerLevel level, WaterFxKind kind, Vec3 at, Vec3 to, float extra) {
		play(level, kind, at, to, extra, -1, WaterFxAnchor.NONE);
	}

	/** Like {@link #play(ServerLevel, WaterFxKind, Vec3, Vec3, float)}, with one end sticking to entity {@code follow}. */
	public static void play(ServerLevel level, WaterFxKind kind, Vec3 at, Vec3 to, float extra, int follow, WaterFxAnchor anchor) {
		ModNetworking.PlayWaterFx payload = new ModNetworking.PlayWaterFx(kind, at, to, extra, follow, anchor);
		for (ServerPlayer p : PlayerLookup.around(level, at, FX_RANGE)) {
			if (ServerPlayNetworking.canSend(p, ModNetworking.PlayWaterFx.TYPE)) ServerPlayNetworking.send(p, payload);
		}
	}

	/** Water pulled from a source to where it is used, as one solid tube that arrives after {@code seconds}. */
	public static void stream(ServerLevel level, Vec3 from, Vec3 to, float seconds, Entity bender, WaterFxAnchor anchor) {
		play(level, WaterFxKind.STREAM, from, to, seconds, bender.getId(), anchor);
	}

	/** The Water Whip ({@code icy}: it turns to ice before it hits) lashing from a fixed point (straight from a source, or out of the circling water) to where it hits. */
	public static void whipFrom(ServerLevel level, Vec3 start, Vec3 end, boolean icy) {
		play(level, WaterFxKind.WHIP, start, end, icy ? 1 : 0, -1, WaterFxAnchor.NONE);
	}

	/** The Water Whip ({@code icy}: it turns to ice before it hits) lashing from the bender's bending point (it follows them) to where it hits. */
	public static void whip(ServerLevel level, Vec3 hand, Vec3 end, Entity bender, boolean icy) {
		play(level, WaterFxKind.WHIP, hand, end, icy ? 1 : 0, bender.getId(), WaterFxAnchor.BENDING_POINT);
	}

	/** The Push &amp; Pull surge along the ground. {@code direction} must be flat and unit length. */
	static void surge(ServerLevel level, Vec3 feet, Vec3 direction, double range) {
		play(level, WaterFxKind.SURGE, feet, direction, (float) range);
	}

	/** Loose ice cubes knocked off at a point (a hit on an Ice Wall). */
	public static void iceChips(ServerLevel level, Vec3 at, int count) {
		play(level, WaterFxKind.ICE_CHIPS, at, Vec3.ZERO, count);
	}

	/** A shell of ice around {@code entity} for {@code seconds}, following it, melting at the end (Freeze). */
	public static void encase(ServerLevel level, Entity entity, float seconds) {
		play(level, WaterFxKind.ENCASE, entity.position(), Vec3.ZERO, seconds, entity.getId(), WaterFxAnchor.NONE);
	}

	/** A few drops falling from the hand. */
	static void drip(ServerLevel level, Vec3 hand) {
		play(level, WaterFxKind.DRIP, hand, Vec3.ZERO, 0);
	}

	/** Particles along a line, {@code perBlock} per block. Used by the ice abilities, which keep particles for now. */
	static void line(ServerLevel level, ParticleOptions particle, Vec3 from, Vec3 to, int perBlock) {
		Vec3 delta = to.subtract(from);
		int steps = Math.max(1, (int) (delta.length() * perBlock));
		for (int i = 0; i <= steps; i++) {
			Vec3 p = from.add(delta.scale((double) i / steps));
			level.sendParticles(particle, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0);
		}
	}

	/** Loose water cubes bursting out, with a splash sound. */
	public static void splash(ServerLevel level, Vec3 at, int count) {
		play(level, WaterFxKind.SPLASH, at, Vec3.ZERO, count);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 0.6f, 1.2f);
	}

	/** The direction flattened to the ground (unit length). Falls back to the look direction if it points straight up or down. */
	public static Vec3 flat(Vec3 direction, Entity source) {
		Vec3 flat = new Vec3(direction.x, 0, direction.z);
		if (flat.lengthSqr() < 1.0E-4) flat = new Vec3(source.getLookAngle().x, 0, source.getLookAngle().z);
		if (flat.lengthSqr() < 1.0E-4) flat = new Vec3(0, 0, 1);
		return flat.normalize();
	}

	/** Calls {@code place} for each block of a 3-wide wall, 2 blocks in front of the player in {@code direction}. */
	static void wall(Entity player, Vec3 direction, int height, Consumer<BlockPos> place) {
		Direction facing = Direction.getApproximateNearest(flat(direction, player));
		Direction side = facing.getClockWise();
		BlockPos center = player.blockPosition().relative(facing, 2);
		for (int y = 0; y < height; y++) {
			for (int x = -1; x <= 1; x++) {
				place.accept(center.relative(side, x).above(y));
			}
		}
	}

	/** Where a ray from {@code from} hits the first block, or its end point. */
	public static Vec3 blockHit(Entity source, Vec3 from, Vec3 to) {
		HitResult hit = source.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, source));
		Vec3 end = hit.getType() == HitResult.Type.MISS ? to : hit.getLocation();
		// The front of someone's Water Wall stops it too (from behind it passes).
		return WaterWallEntity.frontHit(source.level(), from, end).orElse(end);
	}

	/** The first living entity (not {@code source}) along the ray, stopping at blocks. */
	public static Optional<LivingEntity> firstEntity(Entity source, Vec3 from, Vec3 direction, double range) {
		return firstEntity(source, from, direction, range, 0.3);
	}

	/** Like {@link #firstEntity(Entity, Vec3, Vec3, double)}, hitting anything within {@code width} blocks of the ray. */
	public static Optional<LivingEntity> firstEntity(Entity source, Vec3 from, Vec3 direction, double range, double width) {
		Vec3 to = blockHit(source, from, from.add(direction.scale(range)));
		AABB area = new AABB(from, to).inflate(Math.max(1, width + 0.5));
		LivingEntity best = null;
		double bestDist = Double.MAX_VALUE;
		for (LivingEntity e : source.level().getEntitiesOfClass(LivingEntity.class, area, e -> e != source && e.isAlive() && !e.isSpectator())) {
			Optional<Vec3> hit = e.getBoundingBox().inflate(width).clip(from, to);
			if (hit.isEmpty()) continue;
			double dist = hit.get().distanceToSqr(from);
			if (dist < bestDist) {
				bestDist = dist;
				best = e;
			}
		}
		return Optional.ofNullable(best);
	}
}
