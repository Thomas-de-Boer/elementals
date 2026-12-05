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

	/** Glider Staff: given to airbenders, glides and hits with air. See docs/Items/Glider Staff.md. */
	public static final Item GLIDER_STAFF = register("glider_staff", GliderStaffItem::new, new Item.Properties().stacksTo(1));

	/** Skill books, one per book ability. See docs/Items/Skill Books.md. */
	public static final SkillBookItem FREEZE_BOOK = skillBook(Abilities.FREEZE);
	public static final SkillBookItem ICE_WALL_BOOK = skillBook(Abilities.ICE_WALL);
	public static final SkillBookItem ICE_SPIKES_BOOK = skillBook(Abilities.ICE_SPIKES);
	public static final SkillBookItem EARTH_ARMOR_BOOK = skillBook(Abilities.EARTH_ARMOR);
	public static final SkillBookItem EARTH_TRAP_BOOK = skillBook(Abilities.EARTH_TRAP);
	public static final SkillBookItem TORNADO_BOOK = skillBook(Abilities.TORNADO);
	public static final SkillBookItem AIR_SUCTION_BOOK = skillBook(Abilities.AIR_SUCTION);
	public static final SkillBookItem TORNADO_SHIELD_BOOK = skillBook(Abilities.TORNADO_SHIELD);
	public static final SkillBookItem DANCING_DRAGON_BOOK = skillBook(Abilities.DANCING_DRAGON);
	public static final SkillBookItem FIRE_DAGGERS_BOOK = skillBook(Abilities.FIRE_DAGGERS);
	public static final SkillBookItem FIRE_COMET_BOOK = skillBook(Abilities.FIRE_COMET);
	public static final List<SkillBookItem> SKILL_BOOKS = List.of(FREEZE_BOOK, ICE_WALL_BOOK, ICE_SPIKES_BOOK,
			EARTH_ARMOR_BOOK, EARTH_TRAP_BOOK, TORNADO_BOOK, AIR_SUCTION_BOOK, TORNADO_SHIELD_BOOK,
			DANCING_DRAGON_BOOK, FIRE_DAGGERS_BOOK, FIRE_COMET_BOOK);

	/** Number of pages in the Bending Basics book (book.elementals.bending_basics.page.1 ... N). */
	public static final int BENDING_BASICS_PAGES = 8;
	/** Extra Bending Basics pages for waterbenders (book.elementals.bending_basics.water.page.1 ... N). */
	public static final int BENDING_BASICS_WATER_PAGES = 3;
	/** Extra Bending Basics pages for earthbenders (book.elementals.bending_basics.earth.page.1 ... N). */
	public static final int BENDING_BASICS_EARTH_PAGES = 3;
	/** Extra Bending Basics pages for airbenders (book.elementals.bending_basics.air.page.1 ... N). */
	public static final int BENDING_BASICS_AIR_PAGES = 3;
	/** Extra Bending Basics pages for firebenders (book.elementals.bending_basics.fire.page.1 ... N). */
	public static final int BENDING_BASICS_FIRE_PAGES = 3;

	/** Chance for each skill book to be in one of these vanilla chests. */
	private static final float BOOK_CHANCE = 0.1f;
	/** Water books: igloos, ocean ruins and shipwrecks. */
	private static final Set<ResourceKey<LootTable>> WATER_BOOK_CHESTS = Set.of(
			BuiltInLootTables.IGLOO_CHEST,
			BuiltInLootTables.UNDERWATER_RUIN_SMALL,
			BuiltInLootTables.UNDERWATER_RUIN_BIG,
			BuiltInLootTables.SHIPWRECK_SUPPLY);
	/** Earth books: mineshafts, dungeons and stronghold corridors. */
	private static final Set<ResourceKey<LootTable>> EARTH_BOOK_CHESTS = Set.of(
			BuiltInLootTables.ABANDONED_MINESHAFT,
			BuiltInLootTables.SIMPLE_DUNGEON,
			BuiltInLootTables.STRONGHOLD_CORRIDOR);

	/** Air books: desert pyramids and jungle temples. */
	private static final Set<ResourceKey<LootTable>> AIR_BOOK_CHESTS = Set.of(
			BuiltInLootTables.DESERT_PYRAMID,
			BuiltInLootTables.JUNGLE_TEMPLE);

	/** Fire books: Nether fortresses and bastion remnants. */
	private static final Set<ResourceKey<LootTable>> FIRE_BOOK_CHESTS = Set.of(
			BuiltInLootTables.NETHER_BRIDGE,
			BuiltInLootTables.BASTION_TREASURE,
			BuiltInLootTables.BASTION_OTHER,
			BuiltInLootTables.BASTION_BRIDGE,
			BuiltInLootTables.BASTION_HOGLIN_STABLE);

	/** The chests a book can be found in, by its style. */
	private static Set<ResourceKey<LootTable>> bookChests(SkillBookItem book) {
		return switch (book.ability().style()) {
			case WATER -> WATER_BOOK_CHESTS;
			case EARTH -> EARTH_BOOK_CHESTS;
			case AIR -> AIR_BOOK_CHESTS;
			case FIRE -> FIRE_BOOK_CHESTS;
			default -> Set.of();
		};
	}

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
			if (!source.isBuiltin()) return;
			for (SkillBookItem book : SKILL_BOOKS) {
				if (!bookChests(book).contains(key)) continue;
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
