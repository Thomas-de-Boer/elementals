package com.elementals.client;

import com.elementals.ability.Abilities;
import com.elementals.ability.Ability;
import com.elementals.ability.BendKey;
import com.elementals.bending.BendingAttachments;
import com.elementals.bending.BendingData;
import com.elementals.client.screen.AbilityWheelScreen;
import com.elementals.network.ModNetworking;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Client-side input state: the ability picked on the wheel and the keys entered so far.
 * When as many keys are entered as the ability's sequence has, they are sent to the server, which decides what happens.
 * There is no time limit, only the order matters.
 */
public final class ClientBending {
	private static Ability selected;
	private static final List<BendKey> entered = new ArrayList<>();

	private ClientBending() {
	}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(ClientBending::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> select(null));
	}

	public static Ability selected() {
		return selected;
	}

	public static List<BendKey> entered() {
		return Collections.unmodifiableList(entered);
	}

	public static void select(Ability ability) {
		selected = ability;
		entered.clear();
	}

	private static void tick(Minecraft client) {
		if (client.player == null) return;
		BendingData data = BendingAttachments.get(client.player);

		// Drop the selection if it isn't available anymore (style changed).
		if (selected != null && !selected.isAvailableTo(data)) select(null);

		if (client.gui.screen() == null && ModKeys.ABILITY_WHEEL.isDown() && data.style().isPresent()) {
			client.gui.setScreen(new AbilityWheelScreen(Abilities.availableTo(data)));
			return;
		}

		for (BendKey key : BendKey.values()) {
			while (ModKeys.forBendKey(key).consumeClick()) {
				press(client, key);
			}
		}
	}

	private static void press(Minecraft client, BendKey key) {
		if (selected == null) {
			client.player.sendOverlayMessage(Component.translatable("message.elementals.no_ability_selected",
					ModKeys.ABILITY_WHEEL.getTranslatedKeyMessage()));
			return;
		}
		entered.add(key);
		if (entered.size() >= selected.sequence().size()) {
			ClientPlayNetworking.send(new ModNetworking.PerformAbility(selected.id(), List.copyOf(entered)));
			entered.clear();
		}
	}
}
