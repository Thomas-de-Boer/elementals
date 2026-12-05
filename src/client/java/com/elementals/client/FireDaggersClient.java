package com.elementals.client;

import com.elementals.ability.fire.FireDaggersAbility;
import com.elementals.network.ModNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Util;

/**
 * Client side of Fire Daggers: the darts you have, shown as small flame icons in a row under the crosshair. When you
 * get them, the flames light up one after the other with a few sparks; while you have them they flicker; a thrown
 * one puffs out in a bit of smoke. A left click with nothing typed throws one.
 * See docs/Bending Styles/Fire/Fire Abilities/Fire Daggers.md.
 */
public final class FireDaggersClient {
	private static final int SLOTS = 8;
	/** Milliseconds: between two flames lighting up (the server's pace), the light-up sparks, and the puff. */
	private static final long LIGHT_EVERY = FireDaggersAbility.IGNITE_EVERY * 50L, SPARK_MS = 220, PUFF_MS = 450;

	private static int darts;
	private static final long[] LIT_AT = new long[SLOTS];
	private static final long[] PUFF_AT = new long[SLOTS];

	private FireDaggersClient() {
	}

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(ModNetworking.DaggerAmmo.TYPE, (payload, context) -> set(payload.count()));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> darts = 0);
		HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, com.elementals.Elementals.id("fire_daggers"), FireDaggersClient::extract);
	}

	public static int darts() {
		return darts;
	}

	/** New dart count from the server: new darts light up one after the other, lost ones puff out. */
	private static void set(int count) {
		long now = Util.getMillis();
		count = Math.min(count, SLOTS);
		if (count > darts) {
			for (int i = darts; i < count; i++) LIT_AT[i] = now + (i - darts) * LIGHT_EVERY;
		} else {
			for (int i = count; i < darts; i++) PUFF_AT[i] = now;
		}
		darts = count;
	}

	/** Left click with nothing typed: throws a dart if you have one. True if it did (vanilla must not hit or mine). */
	static boolean onClick() {
		if (darts <= 0) return false;
		set(darts - 1);
		ClientPlayNetworking.send(ModNetworking.ThrowDagger.INSTANCE);
		return true;
	}

	/** The flames under the crosshair: lit ones for the darts you have, puffs of smoke for the ones just thrown. */
	private static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		long now = Util.getMillis();
		int shown = 0;
		for (int i = 0; i < SLOTS; i++) {
			if (i < darts || now - PUFF_AT[i] < PUFF_MS) shown = i + 1;
		}
		if (shown == 0) return;
		int total = Math.max(shown, 4), gap = 8;
		int cx = graphics.guiWidth() / 2, y = graphics.guiHeight() / 2 + 9;
		int x0 = cx - (total * gap) / 2 + 1;
		for (int i = 0; i < total; i++) {
			int x = x0 + i * gap;
			if (i < darts) {
				long lit = now - LIT_AT[i];
				if (lit < 0) ember(graphics, x, y);
				else flame(graphics, x, y, now, i, lit);
			} else if (now - PUFF_AT[i] < PUFF_MS) {
				puff(graphics, x, y, (now - PUFF_AT[i]) / (double) PUFF_MS);
			} else {
				ember(graphics, x, y);
			}
		}
	}

	/** An empty slot: a dim ember. */
	private static void ember(GuiGraphicsExtractor g, int x, int y) {
		g.fill(x + 2, y + 6, x + 4, y + 8, 0x60503020);
	}

	/**
	 * A flickering flame: red base, orange body, yellow core and a white-hot tip that licks up and sways. Just lit
	 * ({@code lit} ms ago), it grows up from the base and throws a few sparks.
	 */
	private static void flame(GuiGraphicsExtractor g, int x, int y, long now, int i, long lit) {
		double t = now / 1000.0;
		double grow = Math.min(1, lit / 120.0);
		int flick = (int) Math.round(Math.sin(t * 14 + i * 1.9) * Math.sin(t * 9.3 + i) * 1.4);
		int sway = (int) Math.round(Math.sin(t * 7 + i * 2.3) * 0.8);
		int tip = (int) Math.round((7 + flick) * grow);
		int bottom = y + 8;
		// Red base, orange body, yellow core, white tip.
		g.fill(x, bottom - Math.max(1, tip / 3), x + 6, bottom, 0xFFD02A14);
		g.fill(x + 1, bottom - Math.max(1, tip * 2 / 3), x + 5, bottom - 1, 0xFFFF7A1C);
		g.fill(x + 2 + sway, bottom - tip, x + 4 + sway, bottom - 1, 0xFFFFC93A);
		if (tip >= 5) g.fill(x + 2 + sway, bottom - tip, x + 3 + sway, bottom - tip + 2, 0xFFFFF4C0);
		// Lighting up: sparks fly out.
		if (lit < SPARK_MS) {
			double k = lit / (double) SPARK_MS;
			int a = (int) (255 * (1 - k));
			int spark = (a << 24) | 0xFFE070;
			for (int s = 0; s < 4; s++) {
				double ang = s * Math.PI / 2 + i + 0.6;
				int sx = x + 3 + (int) Math.round(Math.cos(ang) * (2 + 6 * k));
				int sy = bottom - 4 + (int) Math.round(Math.sin(ang) * (2 + 5 * k)) - (int) Math.round(3 * k);
				g.fill(sx, sy, sx + 1, sy + 1, spark);
			}
		}
	}

	/** A thrown dart's flame puffs out: a little grey smoke rising and fading, {@code k} from 0 to 1. */
	private static void puff(GuiGraphicsExtractor g, int x, int y, double k) {
		int a = (int) (170 * (1 - k));
		int smoke = (a << 24) | 0x5A5656;
		int rise = (int) Math.round(6 * k);
		int spread = (int) Math.round(2 * k);
		g.fill(x + 1 - spread, y + 4 - rise, x + 3 - spread, y + 6 - rise, smoke);
		g.fill(x + 3 + spread, y + 3 - rise, x + 5 + spread, y + 5 - rise, smoke);
		g.fill(x + 2, y + 1 - rise, x + 4, y + 3 - rise, smoke);
		if (k < 0.3) g.fill(x + 2, y + 6, x + 4, y + 8, ((int) (255 * (1 - k / 0.3)) << 24) | 0xFF7A1C);
	}
}
