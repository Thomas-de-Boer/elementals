package com.elementals;

import com.elementals.ability.Abilities;
import com.elementals.ability.SequenceInput;
import com.elementals.bending.BendingAttachments;
import com.elementals.chi.ChiRegen;
import com.elementals.command.ElementalsCommands;
import com.elementals.item.ModItems;
import com.elementals.network.ModNetworking;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Elementals implements ModInitializer {
	public static final String MOD_ID = "elementals";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		BendingAttachments.init();
		ModItems.init();
		Abilities.init();
		ModNetworking.init();
		SequenceInput.init();
		ChiRegen.init();
		ElementalsCommands.init();
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
