package com.elementals.ability;

import com.elementals.network.ModNetworking;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Server side: the ability each player selected and the keys they typed so far.
 * You type the sequence first, then left click to fire it. Until then it can be "burned" (lost).
 * Kept on the server so a modified client can't skip the burns. See docs/Mechanics/Controls.md.
 */
public final class SequenceInput {
	/** A typed sequence burns this long after the last key press (15 seconds). */
	public static final int BURN_TICKS = 15 * 20;

	public enum BurnReason {
		TIMEOUT, DAMAGE, DEATH, CLIENT
	}

	private static final class State {
		Identifier selected;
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

	/** Selecting a different ability burns the typed keys. */
	public static void select(ServerPlayer player, Optional<Identifier> ability) {
		State state = state(player);
		Identifier id = ability.orElse(null);
		if ((id == null || !id.equals(state.selected)) && !state.keys.isEmpty()) {
			state.keys.clear();
			ended(player, state.selected);
		}
		state.selected = id;
	}

	public static void press(ServerPlayer player, BendKey key) {
		State state = state(player);
		if (state.selected == null || state.keys.size() >= Ability.MAX_SEQUENCE_LENGTH) return;
		state.keys.add(key);
		state.lastKeyTick = player.level().getServer().getTickCount();
		if (state.keys.size() == 1) {
			Ability ability = Abilities.get(state.selected);
			if (ability != null && ability.isAvailableTo(com.elementals.bending.BendingAttachments.get(player))) ability.onTypingStarted(player);
		}
	}

	public static void fire(ServerPlayer player) {
		State state = state(player);
		if (state.selected == null || state.keys.isEmpty()) return;
		List<BendKey> keys = List.copyOf(state.keys);
		state.keys.clear();
		AbilityHandler.perform(player, state.selected, keys);
		ended(player, state.selected);
	}

	/** Loses the typed keys. The selected ability stays. Tells the client unless the client asked for it. */
	public static void burn(ServerPlayer player, BurnReason reason) {
		State state = STATES.get(player.getUUID());
		if (state == null || state.keys.isEmpty()) return;
		state.keys.clear();
		ended(player, state.selected);
		if (reason != BurnReason.CLIENT && ServerPlayNetworking.canSend(player, ModNetworking.SequenceBurned.TYPE)) {
			ServerPlayNetworking.send(player, new ModNetworking.SequenceBurned(reason));
		}
	}

	/** Tells the ability its typed sequence is over (what it picked up while typing is used or dropped). */
	private static void ended(ServerPlayer player, Identifier selected) {
		Ability ability = selected == null ? null : Abilities.get(selected);
		if (ability != null) ability.onTypingEnded(player);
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
