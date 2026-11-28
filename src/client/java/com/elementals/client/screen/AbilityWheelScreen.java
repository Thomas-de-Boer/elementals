package com.elementals.client.screen;

import com.elementals.ability.Ability;
import com.elementals.client.ClientBending;
import com.elementals.client.ModKeys;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Ability wheel: opens while the wheel key is held. Point the mouse at an ability, then release the key (or click)
 * to select it. See docs/Mechanics/Controls.md "Choose an ability".
 */
public class AbilityWheelScreen extends Screen {
	private static final int RADIUS = 70;
	/** Mouse must be at least this far from the center to point at an ability. */
	private static final int DEAD_ZONE = 12;
	private static final int PADDING = 4;

	private static final int BOX = 0xB0101018;
	private static final int BOX_HOVERED = 0xE02A6A78;
	private static final int BOX_SELECTED_BORDER = 0xFF5FD4E8;

	private final List<Ability> abilities;
	private int mouseX;
	private int mouseY;

	public AbilityWheelScreen(List<Ability> abilities) {
		super(Component.translatable("screen.elementals.ability_wheel"));
		this.abilities = List.copyOf(abilities);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		// No blur, so you can still see the world.
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
		this.mouseX = mouseX;
		this.mouseY = mouseY;
		int cx = width / 2;
		int cy = height / 2;

		if (abilities.isEmpty()) {
			graphics.centeredText(font, Component.translatable("screen.elementals.ability_wheel.empty"), cx, cy - 4, 0xFFFFFFFF);
			return;
		}

		int hovered = hoveredIndex(mouseX, mouseY);
		graphics.fill(cx - 1, cy - 1, cx + 2, cy + 2, 0xFFFFFFFF);

		for (int i = 0; i < abilities.size(); i++) {
			Ability ability = abilities.get(i);
			double angle = angleOf(i);
			int x = cx + (int) Math.round(Math.sin(angle) * RADIUS);
			int y = cy - (int) Math.round(Math.cos(angle) * RADIUS);

			Component name = ability.displayName();
			int w = font.width(name) + PADDING * 2;
			int h = font.lineHeight + PADDING * 2;
			int left = x - w / 2;
			int top = y - h / 2;

			if (ability == ClientBending.selected()) {
				graphics.fill(left - 1, top - 1, left + w + 1, top + h + 1, BOX_SELECTED_BORDER);
			}
			graphics.fill(left, top, left + w, top + h, i == hovered ? BOX_HOVERED : BOX);
			graphics.text(font, name, left + PADDING, top + PADDING + 1, 0xFFFFFFFF, true);
		}

		if (hovered >= 0) {
			Ability ability = abilities.get(hovered);
			Component cost = Component.translatable("screen.elementals.ability_wheel.cost", (int) ability.chiCost(), ability.sequence().size());
			graphics.centeredText(font, cost, cx, cy + RADIUS + 20, 0xFFA0E8F0);
		}
	}

	/** Index 0 is at the top, then clockwise. */
	private double angleOf(int index) {
		return 2 * Math.PI * index / abilities.size();
	}

	private int hoveredIndex(double mx, double my) {
		if (abilities.isEmpty()) return -1;
		double dx = mx - width / 2.0;
		double dy = my - height / 2.0;
		if (dx * dx + dy * dy < DEAD_ZONE * DEAD_ZONE) return -1;
		double angle = Math.atan2(dx, -dy); // 0 at the top, clockwise
		if (angle < 0) angle += 2 * Math.PI;
		double sector = 2 * Math.PI / abilities.size();
		return (int) Math.round(angle / sector) % abilities.size();
	}

	private void selectAndClose(double mx, double my) {
		int index = hoveredIndex(mx, my);
		if (index >= 0) ClientBending.select(abilities.get(index));
		onClose();
	}

	@Override
	public boolean keyReleased(KeyEvent event) {
		if (ModKeys.ABILITY_WHEEL.matches(event)) {
			selectAndClose(mouseX, mouseY);
			return true;
		}
		return super.keyReleased(event);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		selectAndClose(event.x(), event.y());
		return true;
	}
}
