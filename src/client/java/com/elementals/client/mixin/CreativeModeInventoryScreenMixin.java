package com.elementals.client.mixin;

import com.elementals.water.PouchSlot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Places the Water Pouch slot in the creative inventory tab (vanilla would put it on top of a hotbar slot)
 * and draws its background. See docs/Items/Water Pouch.md.
 */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeModeInventoryScreenMixin {
	private static final String SLOT_WRAPPER_INIT =
			"Lnet/minecraft/client/gui/screens/inventory/CreativeModeInventoryScreen$SlotWrapper;<init>(Lnet/minecraft/world/inventory/Slot;III)V";
	private static final Identifier SLOT_SPRITE = Identifier.withDefaultNamespace("container/slot");

	@Shadow
	private static CreativeModeTab selectedTab;

	@ModifyArg(method = "selectTab", at = @At(value = "INVOKE", target = SLOT_WRAPPER_INIT), index = 2)
	private int elementals$pouchSlotX(Slot target, int index, int x, int y) {
		return target instanceof PouchSlot ? PouchSlot.CREATIVE_X : x;
	}

	@ModifyArg(method = "selectTab", at = @At(value = "INVOKE", target = SLOT_WRAPPER_INIT), index = 3)
	private int elementals$pouchSlotY(Slot target, int index, int x, int y) {
		return target instanceof PouchSlot ? PouchSlot.CREATIVE_Y : y;
	}

	@Inject(method = "extractBackground", at = @At("TAIL"))
	private void elementals$drawPouchSlot(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
		if (selectedTab.getType() != CreativeModeTab.Type.INVENTORY) return;
		AbstractContainerScreenAccessor screen = (AbstractContainerScreenAccessor) this;
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SLOT_SPRITE,
				screen.elementals$leftPos() + PouchSlot.CREATIVE_X - 1, screen.elementals$topPos() + PouchSlot.CREATIVE_Y - 1, 18, 18);
	}
}
