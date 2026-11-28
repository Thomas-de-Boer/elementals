package com.elementals.water;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** One-slot container that reads and writes the worn pouch saved on the player. Server side only. */
final class PouchContainer implements Container {
	private final Player player;

	PouchContainer(Player player) {
		this.player = player;
	}

	@Override
	public int getContainerSize() {
		return 1;
	}

	@Override
	public boolean isEmpty() {
		return WaterPouch.worn(player).isEmpty();
	}

	@Override
	public ItemStack getItem(int slot) {
		return slot == 0 ? WaterPouch.worn(player) : ItemStack.EMPTY;
	}

	@Override
	public ItemStack removeItem(int slot, int count) {
		ItemStack worn = WaterPouch.worn(player);
		if (slot != 0 || worn.isEmpty() || count <= 0) return ItemStack.EMPTY;
		ItemStack copy = worn.copy();
		ItemStack taken = copy.split(count);
		WaterPouch.setWorn(player, copy);
		return taken;
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		ItemStack worn = WaterPouch.worn(player);
		if (slot != 0) return ItemStack.EMPTY;
		WaterPouch.setWorn(player, ItemStack.EMPTY);
		return worn;
	}

	@Override
	public void setItem(int slot, ItemStack itemStack) {
		if (slot == 0) WaterPouch.setWorn(player, itemStack);
	}

	@Override
	public int getMaxStackSize() {
		return 1;
	}

	@Override
	public void setChanged() {
		// Saving happens through the attachment.
	}

	@Override
	public boolean stillValid(Player player) {
		return true;
	}

	@Override
	public void clearContent() {
		WaterPouch.setWorn(player, ItemStack.EMPTY);
	}
}
