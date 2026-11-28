package com.elementals.item;

import com.elementals.Elementals;
import com.elementals.bending.BendingAttachments;
import com.elementals.bending.BendingData;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.function.Function;

public final class ModItems {
	public static final Item BENDING_BASICS = register("bending_basics", BendingBasicsItem::new, new Item.Properties().stacksTo(1));

	/** Number of pages in the Bending Basics book (book.elementals.bending_basics.page.1 ... N). */
	public static final int BENDING_BASICS_PAGES = 8;

	private ModItems() {
	}

	private static <T extends Item> T register(String name, Function<Item.Properties, T> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Elementals.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	public static void init() {
		// Loads the class so the items are registered.
	}

	public static void giveBendingBasics(ServerPlayer player) {
		ItemStack stack = new ItemStack(BENDING_BASICS);
		if (!player.getInventory().add(stack)) {
			player.drop(stack, false, Prediction.SERVER_ONLY);
		}
	}

	/** Gives the book once per world, after the first style is chosen. */
	public static void giveBendingBasicsOnce(ServerPlayer player) {
		BendingData data = BendingAttachments.get(player);
		if (data.receivedGuide()) return;
		giveBendingBasics(player);
		BendingAttachments.set(player, data.withReceivedGuide(true));
	}
}
