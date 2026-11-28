package com.elementals.client.datagen;

import com.elementals.ability.Abilities;
import com.elementals.bending.BendingStyle;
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
