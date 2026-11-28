package com.elementals.client;

import com.elementals.Elementals;
import com.elementals.ability.Ability;
import com.elementals.ability.BendKey;
import com.elementals.bending.BendingAttachments;
import com.elementals.chi.Chi;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudStatusBarHeightRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

/**
 * A thin chi bar above the XP bar, in the middle. Hearts and food move up to make room.
 * Also shows the selected ability and the keys entered so far, right of the hotbar.
 * See docs/Mechanics/Chi.md "HUD".
 */
public final class ChiHud {
	private static final Identifier ID = Elementals.id("chi_bar");
	private static final int BAR_WIDTH = 182;
	private static final int BAR_HEIGHT = 3;
	/** Bar plus 1px gap. */
	private static final int SLOT_HEIGHT = BAR_HEIGHT + 1;

	private static final int BACKGROUND = 0xC0101018;
	private static final int FILL = 0xFF5FD4E8;

	private ChiHud() {
	}

	public static void init() {
		HudElementRegistry.attachElementAfter(VanillaHudElements.INFO_BAR, ID, ChiHud::extract);
		HudStatusBarHeightRegistry.addLeft(ID, ChiHud::height);
		HudStatusBarHeightRegistry.addRight(ID, ChiHud::height);
	}

	private static boolean visible(Player player) {
		return player != null && !player.isSpectator() && BendingAttachments.get(player).style().isPresent();
	}

	private static int height(Player player) {
		return visible(player) ? SLOT_HEIGHT : 0;
	}

	private static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft client = Minecraft.getInstance();
		Player player = client.player;
		if (height(player) == 0) return;

		int max = Chi.max(player);
		float chi = Chi.get(player);
		int left = graphics.guiWidth() / 2 - BAR_WIDTH / 2;
		int top = graphics.guiHeight() - HudStatusBarHeightRegistry.getHeight(ID);
		int filled = Math.round(BAR_WIDTH * (max > 0 ? chi / max : 0));

		graphics.fill(left, top, left + BAR_WIDTH, top + BAR_HEIGHT, BACKGROUND);
		if (filled > 0) graphics.fill(left, top, left + filled, top + BAR_HEIGHT, FILL);

		extractSelection(graphics, client, left + BAR_WIDTH + 8);
	}

	private static void extractSelection(GuiGraphicsExtractor graphics, Minecraft client, int x) {
		Ability selected = ClientBending.selected();
		if (selected == null) return;

		int y = graphics.guiHeight() - 20;
		graphics.text(client.font, selected.displayName(), x, y, 0xFFFFFFFF, true);

		// Only the typed keys: the length doesn't show, so you can't spot a typo by it.
		var typed = ClientBending.typed();
		if (typed.isEmpty()) return;
		MutableComponent keys = Component.empty();
		for (int i = 0; i < typed.size(); i++) {
			if (i > 0) keys.append(" ");
			keys.append(keyName(typed.get(i)));
		}
		keys.append(Component.translatable("hud.elementals.sequence_ready", ClientBending.secondsLeft()));
		graphics.text(client.font, keys, x, y + client.font.lineHeight + 1, 0xFFA0E8F0, true);
	}

	private static Component keyName(BendKey key) {
		return ModKeys.forBendKey(key).getTranslatedKeyMessage();
	}
}
