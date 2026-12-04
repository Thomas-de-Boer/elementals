package com.elementals.ability;

import com.elementals.network.ModNetworking;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import com.elementals.ability.water.WaterAbility;
import com.elementals.bending.BendingAttachments;
import com.elementals.bending.BendingData;
import com.elementals.bending.BendingStyle;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Server side: the keys each player typed so far. You type the sequence first, then left click to fire it; the
 * sequence decides the ability (there is no wheel). The first key pulls water to a waterbender's hands. Until then it can be "burned" (lost).
 * Kept on the server so a modified client can't skip the burns. See docs/Mechanics/Controls.md.
 */
public final class SequenceInput {
	/** A typed sequence burns this long after the last key press (15 seconds). */
	public static final int BURN_TICKS = 15 * 20;

	public enum BurnReason {
		TIMEOUT, DAMAGE, DEATH, CLIENT
	}

	private static final class State {
		final List<BendKey> keys = new ArrayList<>();
		int lastKeyTick;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();

	private SequenceInput() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(SequenceInput::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> STATES.remove(handler.getPlayer().getUUID()));
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> {
			if (entity instanceof ServerPlayer player && damageTaken > 0) burn(player, BurnReason.DAMAGE);
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer player) burn(player, BurnReason.DEATH);
		});
	}

	private static State state(ServerPlayer player) {
		return STATES.computeIfAbsent(player.getUUID(), id -> new State());
	}

	public static void press(ServerPlayer player, BendKey key) {
		State state = state(player);
		BendingData data = BendingAttachments.get(player);
		if (data.style().isEmpty() || state.keys.size() >= Ability.MAX_SEQUENCE_LENGTH) return;
		state.keys.add(key);
		state.lastKeyTick = player.level().getServer().getTickCount();
		if (state.keys.size() == 1) {
			// Whatever is typed (right or wrong): water comes to a waterbender's hands.
			if (data.style().get() == BendingStyle.WATER) WaterAbility.pullToHands(player);
		}
	}

	public static void fire(ServerPlayer player) {
		State state = state(player);
		if (state.keys.isEmpty()) return;
		List<BendKey> keys = List.copyOf(state.keys);
		state.keys.clear();
		AbilityHandler.perform(player, keys);
		ended(player);
	}

	/** Loses the typed keys. Tells the client unless the client asked for it. */
	public static void burn(ServerPlayer player, BurnReason reason) {
		State state = STATES.get(player.getUUID());
		if (state == null || state.keys.isEmpty()) return;
		state.keys.clear();
		ended(player);
		if (reason != BurnReason.CLIENT && ServerPlayNetworking.canSend(player, ModNetworking.SequenceBurned.TYPE)) {
			ServerPlayNetworking.send(player, new ModNetworking.SequenceBurned(reason));
		}
	}

	/** The typed sequence is over: water still held (not used by an attack) drops. */
	private static void ended(ServerPlayer player) {
		WaterAbility.dropHeld(player);
	}

	private static void tick(MinecraftServer server) {
		int now = server.getTickCount();
		Iterator<Map.Entry<UUID, State>> it = STATES.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<UUID, State> entry = it.next();
			State state = entry.getValue();
			if (state.keys.isEmpty() || now - state.lastKeyTick < BURN_TICKS) continue;
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			if (player == null) {
				it.remove();
			} else {
				burn(player, BurnReason.TIMEOUT);
			}
		}
	}
}
