package com.elementals.client;

import com.elementals.network.ModNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Client side of Fire Daggers: the darts you have, shown as small flame icons in a row under the crosshair (one goes
 * out per throw), and a left click with nothing typed throws one. See docs/Bending Styles/Fire/Fire Abilities/Fire Daggers.md.
 */
public final class FireDaggersClient {
	private static int darts;

	private FireDaggersClient() {
	}

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(ModNetworking.DaggerAmmo.TYPE, (payload, context) -> darts = payload.count());
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> darts = 0);
		HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, com.elementals.Elementals.id("fire_daggers"), FireDaggersClient::extract);
	}

	public static int darts() {
		return darts;
	}

	/** Left click with nothing typed: throws a dart if you have one. True if it did (vanilla must not hit or mine). */
	static boolean onClick() {
		if (darts <= 0) return false;
		darts--;
		ClientPlayNetworking.send(ModNetworking.ThrowDagger.INSTANCE);
		return true;
	}

	/** 4 small flames under the crosshair: lit ones for the darts you have. */
	private static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		if (darts <= 0) return;
		int cx = graphics.guiWidth() / 2, y = graphics.guiHeight() / 2 + 9;
		int total = Math.max(darts, 4), gap = 7;
		int x0 = cx - (total * gap) / 2 + 1;
		for (int i = 0; i < total; i++) {
			int x = x0 + i * gap;
			if (i >= darts) {
				graphics.fill(x + 1, y + 3, x + 4, y + 6, 0x60404040);
				continue;
			}
			// A tiny flame: red base, orange middle, yellow tip.
			graphics.fill(x, y + 3, x + 5, y + 6, 0xFFD02A14);
			graphics.fill(x + 1, y + 1, x + 4, y + 5, 0xFFFF7A1C);
			graphics.fill(x + 2, y, x + 3, y + 4, 0xFFFFE070);
		}
	}
}
