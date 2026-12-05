package com.elementals.fire;

import com.elementals.ability.fire.FireFx;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Small flames on the ground where fire attacks land, for a few seconds (3 by default). Mobs (and you) standing in
 * them catch fire. They are voxels drawn by the client, not fire blocks: blocks never burn and nothing spreads.
 * Server side; not saved. See docs/Bending Styles/Fire/Fire Bending.md "Ground flames".
 */
public final class GroundFlames {
	public static final float SECONDS = 3f;
	/** How long things standing in them burn, refreshed while they stand there. */
	private static final float BURN_SECONDS = 3f;

	private record Patch(ServerLevel level, Vec3 center, double radius, long endTick) {
	}

	private static final List<Patch> PATCHES = new ArrayList<>();

	private GroundFlames() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(GroundFlames::tick);
	}

	/** Lights a patch of ground flames around {@code center} (on the ground) for the default time. */
	public static void light(ServerLevel level, Vec3 center, double radius) {
		light(level, center, radius, SECONDS);
	}

	public static void light(ServerLevel level, Vec3 center, double radius, float seconds) {
		PATCHES.add(new Patch(level, center, radius, level.getServer().getTickCount() + (long) (seconds * 20)));
		FireFx.flames(level, center, radius, seconds);
	}

	/** The top of the ground under {@code at} (up to 4 blocks down), or {@code at} itself if there is none. */
	public static Vec3 ground(ServerLevel level, Vec3 at) {
		net.minecraft.core.BlockPos.MutableBlockPos pos = net.minecraft.core.BlockPos.containing(at.x, at.y + 0.5, at.z).mutable();
		for (int i = 0; i < 6; i++) {
			if (level.getBlockState(pos).isSolid()) return new Vec3(at.x, pos.getY() + 1, at.z);
			pos.move(0, -1, 0);
		}
		return at;
	}

	/** True if any ground flames burn within {@code distance} blocks of {@code at} (for the tests). */
	public static boolean anyNear(ServerLevel level, Vec3 at, double distance) {
		for (Patch p : PATCHES) {
			if (p.level == level && p.center.distanceTo(at) <= distance + p.radius) return true;
		}
		return false;
	}

	/** True if {@code at} stands in any ground flames (for the tests). */
	public static boolean burningAt(ServerLevel level, Vec3 at) {
		for (Patch p : PATCHES) {
			if (p.level == level && inside(p, at)) return true;
		}
		return false;
	}

	private static boolean inside(Patch p, Vec3 at) {
		double dx = at.x - p.center.x, dz = at.z - p.center.z;
		return dx * dx + dz * dz <= p.radius * p.radius && at.y > p.center.y - 1.2 && at.y < p.center.y + 1.2;
	}

	private static void tick(MinecraftServer server) {
		if (PATCHES.isEmpty()) return;
		long now = server.getTickCount();
		PATCHES.removeIf(p -> now >= p.endTick);
		if (now % 5 != 0) return;
		for (Patch p : PATCHES) {
			AABB box = new AABB(p.center.x - p.radius, p.center.y - 1.2, p.center.z - p.radius, p.center.x + p.radius, p.center.y + 1.2, p.center.z + p.radius);
			for (LivingEntity e : p.level.getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && !e.isSpectator() && !e.fireImmune())) {
				if (inside(p, e.position()) && e.getRemainingFireTicks() < 20) e.igniteForSeconds(BURN_SECONDS);
			}
		}
	}
}
