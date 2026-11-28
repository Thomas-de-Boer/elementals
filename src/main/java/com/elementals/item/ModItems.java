package com.elementals.item;

import com.elementals.Elementals;
import com.elementals.ability.Abilities;
import com.elementals.ability.Ability;
import com.elementals.bending.BendingAttachments;
import com.elementals.bending.BendingData;
import com.elementals.water.WaterPouch;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;

import java.util.List;
import java.util.Set;
import java.util.function.Function;

public final class ModItems {
	public static final Item BENDING_BASICS = register("bending_basics", BendingBasicsItem::new, new Item.Properties().stacksTo(1));

	/** Water Pouch: worn water source with 50 uses. See docs/Items/Water Pouch.md. */
	public static final Item WATER_POUCH = register("water_pouch", WaterPouchItem::new,
			new Item.Properties().stacksTo(1).component(ModComponents.POUCH_USES, WaterPouch.MAX_USES));

	/** Skill books, one per book ability. See docs/Items/Skill Books.md. */
	public static final SkillBookItem FREEZE_BOOK = skillBook(Abilities.FREEZE);
	public static final SkillBookItem ICE_WALL_BOOK = skillBook(Abilities.ICE_WALL);
	public static final SkillBookItem ICE_SPIKES_BOOK = skillBook(Abilities.ICE_SPIKES);
	public static final List<SkillBookItem> SKILL_BOOKS = List.of(FREEZE_BOOK, ICE_WALL_BOOK, ICE_SPIKES_BOOK);

	/** Number of pages in the Bending Basics book (book.elementals.bending_basics.page.1 ... N). */
	public static final int BENDING_BASICS_PAGES = 8;
	/** Extra Bending Basics pages for waterbenders (book.elementals.bending_basics.water.page.1 ... N). */
	public static final int BENDING_BASICS_WATER_PAGES = 3;

	/** Chance for each skill book to be in one of these vanilla chests. */
	private static final float BOOK_CHANCE = 0.1f;
	private static final Set<ResourceKey<LootTable>> BOOK_CHESTS = Set.of(
			BuiltInLootTables.IGLOO_CHEST,
			BuiltInLootTables.UNDERWATER_RUIN_SMALL,
			BuiltInLootTables.UNDERWATER_RUIN_BIG,
			BuiltInLootTables.SHIPWRECK_SUPPLY);

	private ModItems() {
	}

	private static <T extends Item> T register(String name, Function<Item.Properties, T> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Elementals.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	private static SkillBookItem skillBook(Ability ability) {
		return register(ability.id().getPath() + "_book", p -> new SkillBookItem(ability, p), new Item.Properties().stacksTo(1));
	}

	public static void init() {
		LootTableEvents.MODIFY.register((key, tableBuilder, source, registries) -> {
			if (!source.isBuiltin() || !BOOK_CHESTS.contains(key)) return;
			for (SkillBookItem book : SKILL_BOOKS) {
				tableBuilder.withPool(LootPool.lootPool()
						.when(LootItemRandomChanceCondition.randomChance(BOOK_CHANCE))
						.add(LootItem.lootTableItem(book)));
			}
		});
	}

	public static void give(ServerPlayer player, ItemStack stack) {
		if (!player.getInventory().add(stack)) {
			player.drop(stack, false, Prediction.SERVER_ONLY);
		}
	}

	public static void giveBendingBasics(ServerPlayer player) {
		give(player, new ItemStack(BENDING_BASICS));
	}

	/** Gives every skill book (debug command). */
	public static void giveSkillBooks(ServerPlayer player) {
		for (SkillBookItem book : SKILL_BOOKS) give(player, new ItemStack(book));
	}

	/** Gives the book once per world, after the first style is chosen. */
	public static void giveBendingBasicsOnce(ServerPlayer player) {
		BendingData data = BendingAttachments.get(player);
		if (data.receivedGuide()) return;
		giveBendingBasics(player);
		BendingAttachments.set(player, data.withReceivedGuide(true));
	}
}
