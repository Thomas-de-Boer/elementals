package com.elementals.chi;

import com.elementals.entity.WaterWallEntity;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Refills chi over time, 3x faster while meditating (crouching and standing still). No regen while holding a Water Wall.
 * Runs every {@link #INTERVAL} ticks so the client isn't sent an update every tick.
 */
public final class ChiRegen {
	private static final int INTERVAL = 10;
	/** Max movement (squared blocks) between checks that still counts as standing still. */
	private static final double STILL_DISTANCE_SQR = 0.01 * 0.01;

	private static final Map<UUID, Vec3> LAST_POSITION = new HashMap<>();
	private static int tickCounter;

	private ChiRegen() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(ChiRegen::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> LAST_POSITION.remove(handler.getPlayer().getUUID()));
	}

	private static void tick(MinecraftServer server) {
		if (++tickCounter < INTERVAL) return;
		tickCounter = 0;
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			Vec3 pos = player.position();
			Vec3 last = LAST_POSITION.put(player.getUUID(), pos);
			if (!player.isAlive() || WaterWallEntity.isHolding(player) || com.elementals.entity.TornadoShieldEntity.isHolding(player)
					|| com.elementals.entity.FireStreamEntity.isHolding(player)) continue; // no regen while holding a Water Wall, Tornado Shield or Fire Stream

			int max = Chi.max(player);
			if (Chi.get(player) >= max) continue;

			boolean still = last != null && last.distanceToSqr(pos) < STILL_DISTANCE_SQR;
			boolean meditating = player.isShiftKeyDown() && still;
			float perTick = (float) max / Chi.TICKS_EMPTY_TO_FULL;
			Chi.add(player, perTick * INTERVAL * (meditating ? Chi.MEDITATE_MULTIPLIER : 1f));
		}
	}
}
