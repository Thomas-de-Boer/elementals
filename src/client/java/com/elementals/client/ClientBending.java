package com.elementals.client;

import com.elementals.ability.Abilities;
import com.elementals.ability.Ability;
import com.elementals.ability.BendKey;
import com.elementals.ability.SequenceInput;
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
import java.util.Optional;

/**
 * Client copy of the input state, for the HUD. The server keeps the real state (see {@link SequenceInput}).
 * <ol>
 *     <li>Pick an ability on the wheel.</li>
 *     <li>Type the sequence with the bending keys (up to 5 keys).</li>
 *     <li>Left click to fire it. Until then, left click does nothing else.</li>
 * </ol>
 * The typed keys burn after 15 seconds without a key press, when a screen opens (Escape, inventory, chat...),
 * when switching ability, when taking damage or when dying. See docs/Mechanics/Controls.md.
 */
public final class ClientBending {
	private static Ability selected;
	private static final List<BendKey> typed = new ArrayList<>();
	private static int ticksSinceLastKey;
	/** Left click is still held after firing: don't mine until it's released. */
	private static boolean holdAfterFire;

	private ClientBending() {
	}

	public static void init() {
		ClientTickEvents.START_CLIENT_TICK.register(ClientBending::releaseCheck);
		ClientTickEvents.END_CLIENT_TICK.register(ClientBending::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			selected = null;
			typed.clear();
		});
		ClientPlayNetworking.registerGlobalReceiver(ModNetworking.SequenceBurned.TYPE, (payload, context) -> {
			if (typed.isEmpty()) return;
			typed.clear();
			if (payload.reason() != SequenceInput.BurnReason.DEATH) burnedMessage(context.client());
		});
	}

	public static Ability selected() {
		return selected;
	}

	public static List<BendKey> typed() {
		return Collections.unmodifiableList(typed);
	}

	/** Seconds left before the typed keys burn. */
	public static int secondsLeft() {
		return Math.max(0, (SequenceInput.BURN_TICKS - ticksSinceLastKey + 19) / 20);
	}

	/** Called by the wheel. Switching to a different ability burns the typed keys. */
	public static void select(Ability ability) {
		if (ability == selected) return;
		selected = ability;
		typed.clear();
		ClientPlayNetworking.send(new ModNetworking.SelectAbility(Optional.ofNullable(ability).map(Ability::id)));
	}

	/**
	 * Called by {@code MinecraftAttackMixin} when vanilla would start an attack (left click).
	 * Returns true if the click fired the typed sequence, so vanilla must not hit or mine.
	 */
	public static boolean onAttackClick() {
		if (typed.isEmpty()) return holdAfterFire;
		typed.clear();
		holdAfterFire = true;
		ClientPlayNetworking.send(ModNetworking.FireAbility.INSTANCE);
		return true;
	}

	/** True while a sequence is typed, or while left click is still held after firing. */
	public static boolean blocksMining() {
		return !typed.isEmpty() || holdAfterFire;
	}

	/** Once left click is released after firing: mining works again, and the server ends held abilities. */
	private static void releaseCheck(Minecraft client) {
		if (holdAfterFire && !client.options.keyAttack.isDown()) {
			holdAfterFire = false;
			// Ends held abilities (the Water Wall).
			if (client.getConnection() != null) ClientPlayNetworking.send(ModNetworking.ReleaseFire.INSTANCE);
		}
	}

	private static void tick(Minecraft client) {
		if (client.player == null) return;
		BendingData data = BendingAttachments.get(client.player);

		// Drop the selection if it isn't available anymore (style changed).
		if (selected != null && !selected.isAvailableTo(data)) select(null);

		if (!typed.isEmpty()) {
			ticksSinceLastKey++;
			boolean screenOpen = client.gui.screen() != null && !(client.gui.screen() instanceof AbilityWheelScreen);
			if (screenOpen) {
				burnLocally();
				return;
			}
			if (ticksSinceLastKey >= SequenceInput.BURN_TICKS) {
				typed.clear(); // the server burns it too and tells us
			}
		}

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

	private static void burnLocally() {
		typed.clear();
		ClientPlayNetworking.send(ModNetworking.BurnSequence.INSTANCE);
	}

	private static void burnedMessage(Minecraft client) {
		if (client.player != null) client.player.sendOverlayMessage(Component.translatable("message.elementals.sequence_burned"));
	}

	private static void press(Minecraft client, BendKey key) {
		if (selected == null) {
			client.player.sendOverlayMessage(Component.translatable("message.elementals.no_ability_selected",
					ModKeys.ABILITY_WHEEL.getTranslatedKeyMessage()));
			return;
		}
		if (typed.size() >= Ability.MAX_SEQUENCE_LENGTH) return;
		typed.add(key);
		ticksSinceLastKey = 0;
		ClientPlayNetworking.send(new ModNetworking.PressBendKey(key));
	}
}
