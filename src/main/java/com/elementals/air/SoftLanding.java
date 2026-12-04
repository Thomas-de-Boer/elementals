package com.elementals.air;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Players who take no fall damage until they land (after an Air Jump). Their fall distance is kept at zero until they
 * have been back on the ground for a moment. See docs/Bending Styles/Air Abilities/Air Jump.md.
 */
public final class SoftLanding {
	/** Ticks after the launch before landing counts (so the take-off itself doesn't end it). */
	private static final int MIN_TICKS = 5;
	/** At most this long (30 s), so it can't last forever. */
	private static final int MAX_TICKS = 30 * 20;
	private static final Map<UUID, Integer> AGE = new HashMap<>();

	private SoftLanding() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(SoftLanding::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> AGE.remove(handler.getPlayer().getUUID()));
	}

	public static void add(ServerPlayer player) {
		AGE.put(player.getUUID(), 0);
	}

	public static boolean has(ServerPlayer player) {
		return AGE.containsKey(player.getUUID());
	}

	private static void tick(MinecraftServer server) {
		AGE.entrySet().removeIf(entry -> {
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			if (player == null || !player.isAlive()) return true;
			int age = entry.getValue() + 1;
			entry.setValue(age);
			player.resetFallDistance();
			// Landed (or in water): one more tick of safety, then it ends.
			return age > MAX_TICKS || (age > MIN_TICKS && (player.onGround() || player.isInWater()) && age > MIN_TICKS + 1);
		});
	}
}
