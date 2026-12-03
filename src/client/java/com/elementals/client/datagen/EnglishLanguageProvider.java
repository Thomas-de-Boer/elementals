package com.elementals.client.datagen;

import com.elementals.effect.ModEffects;
import com.elementals.ability.Abilities;
import com.elementals.bending.BendingStyle;
import com.elementals.item.ModItems;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricLanguageProvider;
import net.minecraft.core.HolderLookup;

import java.util.concurrent.CompletableFuture;

/** English translations. Run the runDatagen task after changing this. */
public class EnglishLanguageProvider extends FabricLanguageProvider {
	public EnglishLanguageProvider(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
		super(output, "en_us", registries);
	}

	@Override
	public void generateTranslations(HolderLookup.Provider registries, TranslationBuilder b) {
		// Styles
		b.add(BendingStyle.WATER.translationKey(), "Water Bending");
		b.add(BendingStyle.EARTH.translationKey(), "Earth Bending");
		b.add(BendingStyle.FIRE.translationKey(), "Fire Bending");
		b.add(BendingStyle.AIR.translationKey(), "Air Bending");
		b.add("bending_style.elementals.none", "None");

		// Level titles
		b.add("bending_title.elementals.beginner", "Beginner");
		b.add("bending_title.elementals.apprentice", "Apprentice");
		b.add("bending_title.elementals.skilled", "Skilled");
		b.add("bending_title.elementals.expert", "Expert");
		b.add("bending_title.elementals.master", "Master");

		// Keys
		b.add("key.category.elementals.bending", "Elementals: Bending");
		b.add("key.elementals.ability_wheel", "Ability Wheel (hold)");
		b.add("key.elementals.bend_1", "Bending Key 1");
		b.add("key.elementals.bend_2", "Bending Key 2");
		b.add("key.elementals.bend_3", "Bending Key 3");

		// Screens
		b.add("screen.elementals.style_picker", "Choose your bending style");
		b.add("screen.elementals.style_picker.hint", "You can learn another style once you master this one.");
		b.add("screen.elementals.ability_wheel", "Ability Wheel");
		b.add("screen.elementals.ability_wheel.empty", "No abilities yet");
		b.add("screen.elementals.ability_wheel.cost", "%s chi");
		b.add("hud.elementals.sequence_ready", "  (left click, %ss)");

		// Messages
		b.add("message.elementals.not_enough_chi", "Not enough chi");
		b.add("message.elementals.sequence_burned", "Sequence lost");
		b.add("message.elementals.wrong_sequence","Wrong sequence... nothing happened");
		b.add("message.elementals.no_ability_selected", "No ability selected. Hold %s to choose one.");
		b.add("commands.elementals.info", "%s: %s, level %s (%s), chi %s/%s");
		b.add("commands.elementals.unknown_ability", "Unknown ability: %s");

		// Bending Basics book (page count: ModItems.BENDING_BASICS_PAGES)
		b.add(ModItems.BENDING_BASICS, "Bending Basics");
		String page = "book.elementals.bending_basics.page.";
		b.add(page + 1, "Bending Basics\n\nThis book explains how bending works.\n\nAbilities are chosen on a wheel, typed as a key sequence, then fired. They use chi.");
		b.add(page + 2, "1. Choose\nHold R to open the ability wheel. Point at an ability and let go of R (or click).\n\n2. Type\nType its sequence with the bending keys Z, X and C. Only the order matters, not the speed.");
		b.add(page + 3, "3. Fire\nLeft click to fire. While a sequence is typed, left click only fires: it won't hit or mine.\n\nYou can type a sequence early and hold it ready for the right moment.");
		b.add(page + 4, "Burning\nA ready sequence is lost when:\n- 15 seconds pass without a key press\n- you open any screen\n- you switch ability\n- you take damage\n- you die\n\nBurning costs no chi.");
		b.add(page + 5, "Typos\nYou can type up to 5 keys. Extra keys make the sequence wrong, and nothing tells you how long it should be.\n\nKeys can be changed in Options > Controls.");
		b.add(page + 6, "Wrong Sequences\nA wrong sequence can go badly:\n20% Backfire\n10% Miss\n10% Random direction\n10% Element spills\n10% Fizzle (chi lost)\n10% Weak\n30% Nothing (no chi used)");
		b.add(page + 7, "Chi\nAbilities use chi, the bar above your XP bar. It refills slowly over time.\n\nYour max chi grows with your level and is never lost, even when you switch styles.");
		b.add(page + 8, "Resting\nMeditate: crouch and stand still to refill chi 3x faster.\n\nSleep through the night to refill it fully.\n\nEating gives a small boost: the more filling the food, the more chi.");

		// Bending Basics: water tutorial, only for waterbenders (page count: ModItems.BENDING_BASICS_WATER_PAGES)
		String water = "book.elementals.bending_basics.water.page.";
		b.add(water + 1, "Water Bending\n\nYou need water close by (5 blocks at first, more at higher levels), a water bucket in your hand, or a worn Water Pouch.\n\nWorld water is never used up. A bucket is emptied by each move.");
		b.add(water + 2, "Your First Moves\n\nPush & Pull: Z X\nA wave that pushes mobs back.\n\nWater Whip: Z Z X\nLash the target you look at.\n\nWater Ball: X C\nThrow a ball of water. Puts out fire.\n\nWater Wall: C C Z\nA wall that stops arrows.");
		b.add(water + 3, "More Moves\n\nFreeze, Ice Wall and Ice Spikes are taught by skill books. Look in igloos, ocean ruins and shipwrecks.\n\nBent water and ice don't last: they go away again after a while.");

		// Bending Basics: earth tutorial, only for earthbenders (page count: ModItems.BENDING_BASICS_EARTH_PAGES)
		String earth = "book.elementals.bending_basics.earth.page.";
		b.add(earth + 1, "Earth Bending\n\nYou need earth close by (5 blocks at first, more at higher levels): stone, dirt, gravel and the like. Not sand.\n\nEarth is never used up, and the ground stays as it is.");
		b.add(earth + 2, "Your First Moves\n\nRock Throw: Z C\nThrow a rock at what you look at.\n\nEarth Wall: C C X\nA wall of rock for 8 seconds.\n\nEarth Pillar: X X Z\nA pillar under a mob, or under you.\n\nShockwave: C X\nStomp: rock knocks mobs back.");
		b.add(earth + 3, "More Moves\n\nEarth Armor, Earth Trap and Tunnel are taught by skill books. Look in mineshafts, dungeons and strongholds.");

		// Water abilities. See docs/Bending Styles/Water Abilities.md.
		b.add(Abilities.PUSH_PULL.translationKey(), "Push & Pull");
		b.add(Abilities.WATER_WHIP.translationKey(), "Water Whip");
		b.add(Abilities.WATER_BALL.translationKey(), "Water Ball");
		b.add(Abilities.WATER_WALL.translationKey(), "Water Wall");
		b.add(Abilities.FREEZE.translationKey(), "Freeze");
		b.add(Abilities.ICE_WALL.translationKey(), "Ice Wall");
		b.add(Abilities.ICE_SPIKES.translationKey(), "Ice Spikes");
		b.add("message.elementals.no_water", "No water nearby");
		b.add("message.elementals.ability_level_up", "%s reached level %s");

		// Earth abilities. See docs/Bending Styles/Earth Abilities.md.
		b.add(Abilities.ROCK_THROW.translationKey(), "Rock Throw");
		b.add(Abilities.EARTH_WALL.translationKey(), "Earth Wall");
		b.add(Abilities.EARTH_PILLAR.translationKey(), "Earth Pillar");
		b.add(Abilities.SHOCKWAVE.translationKey(), "Shockwave");
		b.add("message.elementals.no_ground", "No ground there");
		b.add(Abilities.EARTH_ARMOR.translationKey(), "Earth Armor");
		b.add(Abilities.EARTH_TRAP.translationKey(), "Earth Trap");
		b.add(Abilities.TUNNEL.translationKey(), "Tunnel");
		b.add("message.elementals.no_earth", "No earth nearby");
		b.add(ModEffects.EARTH_ARMOR.value().getDescriptionId(), "Earth Armor");

		// Water Pouch
		b.add(ModItems.WATER_POUCH, "Water Pouch");

		// Skill books (text pages: SkillBookItem.TEXT_PAGES, then the hint page)
		b.add(ModItems.FREEZE_BOOK, "Skill Book: Freeze");
		b.add(ModItems.ICE_WALL_BOOK, "Skill Book: Ice Wall");
		b.add(ModItems.ICE_SPIKES_BOOK, "Skill Book: Ice Spikes");
		b.add(ModItems.FREEZE_BOOK.pageKey(1), "Freeze\n\nPull the warmth out of water and it turns to ice.\n\nAim at water and its surface freezes. Aim at a mob and it freezes in place for a few seconds.");
		b.add(ModItems.FREEZE_BOOK.pageKey(2), "When to use it\n\nMake a path of ice over a lake or river.\n\nStop an enemy that is chasing you, so you can get away or strike first.");
		b.add(ModItems.ICE_WALL_BOOK.pageKey(1), "Ice Wall\n\nFreeze your Water Wall. While you hold it up, right click: the water turns to ice and stays where it is, even when you let go.\n\nIt melts after 30 seconds.");
		b.add(ModItems.ICE_WALL_BOOK.pageKey(2), "When to use it\n\nBlock a doorway, a path or a group of mobs, and keep bending while it stands.\n\nStrong attacks crack the ice. Three hits and it breaks.");
		// The Ice Wall has no sequence, so this page replaces the key hint.
		b.add(ModItems.ICE_WALL_BOOK.pageKey(3), "How to do it\n\nRight click while holding a Water Wall to freeze it.\n\nRight click again and it turns back to water and flies to you. Hold left click to catch it, or it falls.\n\nThis also mends the cracks.");
		b.add(ModItems.ICE_SPIKES_BOOK.pageKey(1), "Ice Spikes\n\nShape water into sharp ice shards and shoot them forward, three at a time.");
		b.add(ModItems.ICE_SPIKES_BOOK.pageKey(2), "When to use it\n\nStrike mobs from a distance before they reach you.\n\nThe shards spread a little, so aim for groups.");
		b.add(ModItems.EARTH_ARMOR_BOOK, "Skill Book: Earth Armor");
		b.add(ModItems.EARTH_TRAP_BOOK, "Skill Book: Earth Trap");
		b.add(ModItems.TUNNEL_BOOK, "Skill Book: Tunnel");
		b.add(ModItems.EARTH_ARMOR_BOOK.pageKey(1), "Earth Armor\n\nPull the ground up onto your body as plates of rock.\n\nFor half a minute you take less damage, but you are slower.");
		b.add(ModItems.EARTH_ARMOR_BOOK.pageKey(2), "When to use it\n\nBefore a fight you can't run from.\n\nWhen arrows fly and there is no wall to hide behind.");
		b.add(ModItems.EARTH_TRAP_BOOK.pageKey(1), "Earth Trap\n\nMake the ground grab the feet of the mob you look at.\n\nFor a few seconds it can't walk or jump.");
		b.add(ModItems.EARTH_TRAP_BOOK.pageKey(2), "When to use it\n\nStop a mob that is chasing you, so you can get away or strike first.\n\nIt only works on mobs standing on the ground.");
		b.add(ModItems.TUNNEL_BOOK.pageKey(1), "Tunnel\n\nHold left click after firing and the earth in front of you opens up. Walk through.\n\nIt closes again behind you, and you can see in the dark while you dig.");
		b.add(ModItems.TUNNEL_BOOK.pageKey(2), "When to use it\n\nGet through a hill or down into a cave.\n\nOnly stone, dirt and gravel open up. Ores, sand and wood stop you.");
		b.add("book.elementals.hint.missing", "How to do it\n\nThe moves go something like this, but one is missing:\n\n%s\n\nKeep trying until it works.");
		b.add("book.elementals.hint.order", "How to do it\n\nThese are the moves, but not in the right order:\n\n%s\n\nKeep trying until it works.");
		b.add("book.elementals.hint.unknown", "How to do it\n\nThe page is blurry. Close the book and open it again.");
		b.add("message.elementals.learned", "You learned %s!");
		b.add("message.elementals.book_wrong_style", "You can only learn this with %s");
	}
}
