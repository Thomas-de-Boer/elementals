package com.elementals.water;

import com.elementals.item.ModItems;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The extra inventory slot for the Water Pouch. Added to the player's inventory menu by {@code InventoryMenuMixin}.
 * On the server it is backed by the pouch saved on the player; on the client by a plain container that the
 * menu fills in. See docs/Items/Water Pouch.md "Wearing it".
 */
public class PouchSlot extends Slot {
	/** Position in the survival inventory screen, right of the player, above the offhand slot. */
	public static final int X = 77;
	public static final int Y = 44;
	/** Position in the creative inventory tab, right of the armor. */
	public static final int CREATIVE_X = 127;
	public static final int CREATIVE_Y = 20;

	public PouchSlot(Player owner) {
		super(owner.level().isClientSide() ? new SimpleContainer(1) : new PouchContainer(owner), 0, X, Y);
	}

	@Override
	public boolean mayPlace(ItemStack itemStack) {
		return itemStack.is(ModItems.WATER_POUCH);
	}

	@Override
	public int getMaxStackSize() {
		return 1;
	}
}
