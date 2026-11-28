package com.elementals.client.mixin;

import com.elementals.water.PouchSlot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws the background of the Water Pouch slot in the survival inventory. See docs/Items/Water Pouch.md. */
@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin {
	private static final Identifier SLOT_SPRITE = Identifier.withDefaultNamespace("container/slot");

	@Inject(method = "extractBackground", at = @At("TAIL"))
	private void elementals$drawPouchSlot(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
		AbstractContainerScreenAccessor screen = (AbstractContainerScreenAccessor) this;
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SLOT_SPRITE,
				screen.elementals$leftPos() + PouchSlot.X - 1, screen.elementals$topPos() + PouchSlot.Y - 1, 18, 18);
	}
}
