package com.elementals.client.datagen;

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

		// Temporary test ability (remove in Phase 2)
		String test = Abilities.TEST_PULSE.translationKey();
		b.add(test, "Test Pulse");
		b.add(test + ".success", "Test Pulse: success!");
		b.add(test + ".backfire", "Test Pulse: backfire! You hit yourself.");
		b.add(test + ".miss", "Test Pulse: you missed.");
		b.add(test + ".random_direction", "Test Pulse: fired in a random direction (%s)");
		b.add(test + ".spill", "Test Pulse: the element spills around you!");
		b.add(test + ".fizzle", "Test Pulse: fizzled. Chi lost.");
		b.add(test + ".weak", "Test Pulse: came out weak.");
	}
}
