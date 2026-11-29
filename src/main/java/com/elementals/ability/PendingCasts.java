package com.elementals.ability;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Ability effects that happen a few ticks after the click, e.g. once the water from a source has arrived.
 * Dropped if the player is gone or dead by then.
 */
public final class PendingCasts {
	private static final List<Entry> PENDING = new ArrayList<>();

	private PendingCasts() {
	}

	private static final class Entry {
		final UUID player;
		final Consumer<ServerPlayer> action;
		int ticksLeft;

		Entry(UUID player, int ticksLeft, Consumer<ServerPlayer> action) {
			this.player = player;
			this.ticksLeft = ticksLeft;
			this.action = action;
		}
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(PendingCasts::tick);
	}

	/** Runs {@code action} for the player after {@code ticks} ticks (right away if 0 or less). */
	public static void schedule(ServerPlayer player, int ticks, Consumer<ServerPlayer> action) {
		if (ticks <= 0) action.accept(player);
		else PENDING.add(new Entry(player.getUUID(), ticks, action));
	}

	private static void tick(MinecraftServer server) {
		if (PENDING.isEmpty()) return;
		List<Entry> due = new ArrayList<>();
		Iterator<Entry> it = PENDING.iterator();
		while (it.hasNext()) {
			Entry e = it.next();
			if (--e.ticksLeft > 0) continue;
			it.remove();
			due.add(e);
		}
		// Run after the loop: an action may schedule something new.
		for (Entry e : due) {
			ServerPlayer player = server.getPlayerList().getPlayer(e.player);
			if (player != null && player.isAlive()) e.action.accept(player);
		}
	}
}
