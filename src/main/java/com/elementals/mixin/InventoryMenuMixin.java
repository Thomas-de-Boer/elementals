package com.elementals.mixin;

import com.elementals.water.PouchSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.InventoryMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds the Water Pouch slot to the player's inventory menu, after the offhand slot (slot index 46).
 * See docs/Items/Water Pouch.md "Wearing it".
 */
@Mixin(InventoryMenu.class)
public abstract class InventoryMenuMixin extends AbstractCraftingMenu {
	private InventoryMenuMixin() {
		super(null, 0, 2, 2);
	}

	@Inject(method = "<init>", at = @At("TAIL"))
	private void elementals$addPouchSlot(Inventory inventory, boolean active, Player owner, CallbackInfo ci) {
		this.addSlot(new PouchSlot(owner));
	}
}
