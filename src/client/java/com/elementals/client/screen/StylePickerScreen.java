package com.elementals.client.screen;

import com.elementals.bending.BendingStyle;
import com.elementals.network.ModNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * First-join screen: choose your first bending style. It can't be closed without choosing.
 * See docs/Progression.md.
 */
public class StylePickerScreen extends Screen {
	private static final int BUTTON_WIDTH = 120;
	private static final int BUTTON_HEIGHT = 20;
	private static final int GAP = 8;

	public StylePickerScreen() {
		super(Component.translatable("screen.elementals.style_picker"));
	}

	@Override
	protected void init() {
		BendingStyle[] styles = BendingStyle.values();
		int gridWidth = BUTTON_WIDTH * 2 + GAP;
		int left = width / 2 - gridWidth / 2;
		int top = height / 2 - BUTTON_HEIGHT;

		for (int i = 0; i < styles.length; i++) {
			BendingStyle style = styles[i];
			int x = left + (i % 2) * (BUTTON_WIDTH + GAP);
			int y = top + (i / 2) * (BUTTON_HEIGHT + GAP);
			addRenderableWidget(Button.builder(style.displayName(), b -> choose(style))
					.bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT)
					.build());
		}
	}

	private void choose(BendingStyle style) {
		ClientPlayNetworking.send(new ModNetworking.ChooseStyle(style));
		onClose();
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
		graphics.centeredText(font, title, width / 2, height / 2 - BUTTON_HEIGHT - 30, 0xFFFFFFFF);
		graphics.centeredText(font, Component.translatable("screen.elementals.style_picker.hint"),
				width / 2, height / 2 - BUTTON_HEIGHT - 16, 0xFFB0B0B0);
	}
}
