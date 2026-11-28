package com.elementals.ability.water;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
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

/** Shared effects and aiming helpers for water abilities. Server side. */
final class WaterFx {
	private WaterFx() {
	}

	/** A line of water particles, e.g. water pulled from a source to the hand. */
	static void stream(ServerLevel level, Vec3 from, Vec3 to) {
		line(level, ParticleTypes.FALLING_WATER, from, to, 3);
	}

	/** Particles along a line, {@code perBlock} per block. */
	static void line(ServerLevel level, ParticleOptions particle, Vec3 from, Vec3 to, int perBlock) {
		Vec3 delta = to.subtract(from);
		int steps = Math.max(1, (int) (delta.length() * perBlock));
		for (int i = 0; i <= steps; i++) {
			Vec3 p = from.add(delta.scale((double) i / steps));
			level.sendParticles(particle, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0);
		}
	}

	static void splash(ServerLevel level, Vec3 at, int count) {
		level.sendParticles(ParticleTypes.SPLASH, at.x, at.y, at.z, count, 0.4, 0.3, 0.4, 0.1);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 0.6f, 1.2f);
	}

	/** The direction flattened to the ground (unit length). Falls back to the look direction if it points straight up or down. */
	static Vec3 flat(Vec3 direction, Entity source) {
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
	static Vec3 blockHit(Entity source, Vec3 from, Vec3 to) {
		HitResult hit = source.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, source));
		return hit.getType() == HitResult.Type.MISS ? to : hit.getLocation();
	}

	/** The first living entity (not {@code source}) along the ray, stopping at blocks. */
	static Optional<LivingEntity> firstEntity(Entity source, Vec3 from, Vec3 direction, double range) {
		Vec3 to = blockHit(source, from, from.add(direction.scale(range)));
		AABB area = new AABB(from, to).inflate(1);
		LivingEntity best = null;
		double bestDist = Double.MAX_VALUE;
		for (LivingEntity e : source.level().getEntitiesOfClass(LivingEntity.class, area, e -> e != source && e.isAlive() && !e.isSpectator())) {
			Optional<Vec3> hit = e.getBoundingBox().inflate(0.3).clip(from, to);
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
