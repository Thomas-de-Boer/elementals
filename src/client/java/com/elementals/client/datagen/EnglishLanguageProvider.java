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
		b.add("key.elementals.bend_1", "Bending Key 1");
		b.add("key.elementals.bend_2", "Bending Key 2");
		b.add("key.elementals.bend_3", "Bending Key 3");

		// Screens
		b.add("screen.elementals.style_picker", "Choose your bending style");
		b.add("screen.elementals.style_picker.hint", "You can learn another style once you master this one.");
		b.add("hud.elementals.sequence_ready", "  (left click, %ss)");

		// Messages
		b.add("message.elementals.not_enough_chi", "Not enough chi");
		b.add("message.elementals.sequence_burned", "Sequence lost");
		b.add("message.elementals.wrong_sequence","Wrong sequence... nothing happened");
		b.add("commands.elementals.info", "%s: %s, level %s (%s), chi %s/%s");
		b.add("commands.elementals.unknown_ability", "Unknown ability: %s");

		// Bending Basics book (page count: ModItems.BENDING_BASICS_PAGES)
		b.add(ModItems.BENDING_BASICS, "Bending Basics");
		String page = "book.elementals.bending_basics.page.";
		b.add(page + 1, "Bending Basics\n\nThis book explains how bending works.\n\nAbilities are typed as a key sequence, then fired. The sequence decides which ability it is. They use chi.");
		b.add(page + 2, "1. Type\nType the sequence of the ability you want with the bending keys Z, X and C. No need to choose it first: the sequence decides. Only the order matters.\n\nWaterbenders: the first key pulls water to your hands.");
		b.add(page + 3, "2. Fire\nLeft click to fire. While a sequence is typed, left click only fires: it won't hit or mine.\n\nYou can type a sequence early and hold it ready for the right moment.");
		b.add(page + 4, "Burning\nA ready sequence is lost when:\n- 15 seconds pass without a key press\n- you open any screen\n- you take damage\n- you die\n\nBurning costs no chi.");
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
		b.add(earth + 3, "More Moves\n\nEarth Armor and Earth Trap are taught by skill books. Look in mineshafts, dungeons and strongholds.");

		// Bending Basics: air tutorial, only for airbenders (page count: ModItems.BENDING_BASICS_AIR_PAGES)
		String air = "book.elementals.bending_basics.air.page.";
		b.add(air + 1, "Air Bending\n\nAir is everywhere: you need nothing nearby. But you can't bend with your head underwater.\n\nYour Glider Staff: hold it and press space while falling to glide. Space while gliding gives a boost.");
		b.add(air + 2, "Your First Moves\n\nAir Blast: X Z\nA gust that knocks a mob back.\n\nAir Swipe: C Z\nA slicing arc in front of you.\n\nAir Jump: X X C\nLeap up and forward. No fall damage.");
		b.add(air + 3, "More Moves\n\nTornado, Air Suction and Tornado Shield are taught by skill books. Look in desert pyramids and jungle temples.\n\nLost your staff? Craft a new one from sticks and wool.");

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
		b.add("message.elementals.no_ground", "No earth there");
		b.add(Abilities.EARTH_ARMOR.translationKey(), "Earth Armor");
		b.add(Abilities.EARTH_TRAP.translationKey(), "Earth Trap");
		b.add("message.elementals.no_earth", "No earth nearby");
		b.add(ModEffects.EARTH_ARMOR.value().getDescriptionId(), "Earth Armor");

		// Air abilities. See docs/Bending Styles/Air Abilities.md.
		b.add(Abilities.AIR_BLAST.translationKey(), "Air Blast");
		b.add(Abilities.AIR_SWIPE.translationKey(), "Air Swipe");
		b.add(Abilities.AIR_JUMP.translationKey(), "Air Jump");
		b.add(Abilities.TORNADO.translationKey(), "Tornado");
		b.add(Abilities.AIR_SUCTION.translationKey(), "Air Suction");
		b.add(Abilities.TORNADO_SHIELD.translationKey(), "Tornado Shield");
		b.add("message.elementals.no_air", "No air to bend underwater");
		b.add("message.elementals.no_bending_gliding", "You can't bend while gliding");

		// Fire abilities. See docs/Bending Styles/Fire/Fire Abilities.md.
		b.add(Abilities.FIRE_BLAST.translationKey(), "Fire Blast");
		b.add(Abilities.FIRE_STREAM.translationKey(), "Fire Stream");
		b.add(Abilities.FIRE_ARC.translationKey(), "Fire Arc");
		b.add(Abilities.FIRE_JET.translationKey(), "Fire Jet");
		b.add(Abilities.DANCING_DRAGON.translationKey(), "Dancing Dragon");
		b.add(Abilities.FIRE_DAGGERS.translationKey(), "Fire Daggers");
		b.add(Abilities.FIRE_COMET.translationKey(), "Fire Comet");
		b.add("message.elementals.no_fire", "You can't make fire underwater");
		b.add(ModItems.DANCING_DRAGON_BOOK, "Skill Book: Dancing Dragon");
		b.add(ModItems.FIRE_DAGGERS_BOOK, "Skill Book: Fire Daggers");
		b.add(ModItems.FIRE_COMET_BOOK, "Skill Book: Fire Comet");
		b.add(ModItems.DANCING_DRAGON_BOOK.pageKey(1), "Dancing Dragon\n\nThe form of the Sun Warriors. Two dragons of fire spiral up out of your hands.\n\nThen they guard you, and strike at anything that comes close.");
		b.add(ModItems.DANCING_DRAGON_BOOK.pageKey(2), "When to use it\n\nWhen enemies come at you from all sides.\n\nThe dragons fight while you bend. They burn out after a while.");
		b.add(ModItems.FIRE_DAGGERS_BOOK.pageKey(1), "Fire Daggers\n\nShape four small darts of fire and keep them ready.\n\nEach left click throws one, fast and straight.");
		b.add(ModItems.FIRE_DAGGERS_BOOK.pageKey(2), "When to use it\n\nQuick hits from a distance, one after another.\n\nThey go out if you wait too long.");
		b.add(ModItems.FIRE_COMET_BOOK.pageKey(1), "Fire Comet\n\nThe Fire Lord's attack: gather a huge ball of fire and hurl it.\n\nIt flies slowly, and explodes where it lands.");
		b.add(ModItems.FIRE_COMET_BOOK.pageKey(2), "When to use it\n\nAgainst a group, or something big and slow.\n\nIt is slow: aim where they will be. Don't stand too close.");

		// Bending Basics: fire tutorial, only for firebenders (page count: ModItems.BENDING_BASICS_FIRE_PAGES)
		String fire = "book.elementals.bending_basics.fire.page.";
		b.add(fire + 1, "Fire Bending\n\nFire comes from your breath and chi: you need nothing nearby. But you can't make fire underwater.\n\nFire is strongest in the Nether, weaker at night, and weakest in the rain.");
		b.add(fire + 2, "Your First Moves\n\nFire Blast: Z Z\nA ball of fire.\n\nFire Stream: X C C\nHold left click: a flamethrower.\n\nFire Arc: C Z C\nA sweeping kick of fire.\n\nFire Jet: Z X C\nFire from your feet lifts you.");
		b.add(fire + 3, "More Moves\n\nDancing Dragon, Fire Daggers and Fire Comet are taught by skill books. Look in Nether fortresses and bastions.\n\nYour fire leaves flames on the ground for a moment. Don't stand in them.");

		// Water Pouch
		b.add(ModItems.WATER_POUCH, "Water Pouch");
		b.add(ModItems.GLIDER_STAFF, "Glider Staff");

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
		b.add(ModItems.EARTH_ARMOR_BOOK.pageKey(1), "Earth Armor\n\nPull the ground up onto your body as plates of rock.\n\nFor half a minute you take less damage, but you are slower.");
		b.add(ModItems.EARTH_ARMOR_BOOK.pageKey(2), "When to use it\n\nBefore a fight you can't run from.\n\nWhen arrows fly and there is no wall to hide behind.");
		b.add(ModItems.EARTH_TRAP_BOOK.pageKey(1), "Earth Trap\n\nMake the ground grab the feet of the mob you look at.\n\nFor a few seconds it can't walk or jump.");
		b.add(ModItems.EARTH_TRAP_BOOK.pageKey(2), "When to use it\n\nStop a mob that is chasing you, so you can get away or strike first.\n\nIt only works on mobs standing on the ground.");
		b.add(ModItems.TORNADO_BOOK, "Skill Book: Tornado");
		b.add(ModItems.AIR_SUCTION_BOOK, "Skill Book: Air Suction");
		b.add(ModItems.TORNADO_SHIELD_BOOK, "Skill Book: Tornado Shield");
		b.add(ModItems.TORNADO_BOOK.pageKey(1), "Tornado\n\nSpin the air into a small tornado that runs along the ground.\n\nIt goes where you look, picks up mobs, spins them and throws them out.");
		b.add(ModItems.TORNADO_BOOK.pageKey(2), "When to use it\n\nAgainst a group of mobs: steer it through them.\n\nA wall can't stop it: it goes around or over.");
		b.add(ModItems.AIR_SUCTION_BOOK.pageKey(1), "Air Suction\n\nPull the air towards you, and what you look at comes with it: a mob or an item on the ground.");
		b.add(ModItems.AIR_SUCTION_BOOK.pageKey(2), "When to use it\n\nGrab an item you can't reach.\n\nPull a mob off a ledge, or close enough to strike.");
		b.add(ModItems.TORNADO_SHIELD_BOOK.pageKey(1), "Tornado Shield\n\nSpin a tornado around yourself and hold it there.\n\nArrows and mobs that come close are spun up and thrown out.");
		b.add(ModItems.TORNADO_SHIELD_BOOK.pageKey(2), "When to use it\n\nWhen arrows fly at you from every side.\n\nHold left click to keep it up. It costs chi while it spins.");
		b.add("book.elementals.hint.missing", "How to do it\n\nThe moves go something like this, but one is missing:\n\n%s\n\nKeep trying until it works.");
		b.add("book.elementals.hint.order", "How to do it\n\nThese are the moves, but not in the right order:\n\n%s\n\nKeep trying until it works.");
		b.add("book.elementals.hint.unknown", "How to do it\n\nThe page is blurry. Close the book and open it again.");
		b.add("message.elementals.learned", "You learned %s!");
		b.add("message.elementals.book_wrong_style", "You can only learn this with %s");
	}
}
