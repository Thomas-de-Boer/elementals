package com.elementals;

import com.elementals.ability.Abilities;
import com.elementals.ability.PendingCasts;
import com.elementals.command.DebugDummies;
import com.elementals.ability.SequenceInput;
import com.elementals.bending.BendingAttachments;
import com.elementals.chi.ChiRegen;
import com.elementals.command.ElementalsCommands;
import com.elementals.entity.ModEntities;
import com.elementals.item.ModComponents;
import com.elementals.item.ModItems;
import com.elementals.network.ModNetworking;
import com.elementals.water.BentBlocks;
import com.elementals.water.WaterPouch;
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
		ModComponents.init();
		com.elementals.effect.ModEffects.init();
		Abilities.init();
		ModItems.init();
		ModEntities.init();
		WaterPouch.init();
		BentBlocks.init();
		com.elementals.earth.Cracks.init();
		ModNetworking.init();
		SequenceInput.init();
		ChiRegen.init();
		PendingCasts.init();
		com.elementals.air.SoftLanding.init();
		com.elementals.item.GliderStaffItem.init();
		com.elementals.entity.TornadoShieldEntity.init();
		com.elementals.entity.FireStreamEntity.init();
		com.elementals.fire.GroundFlames.init();
		com.elementals.fire.FireDaggers.init();
		DebugDummies.init();
		ElementalsCommands.init();
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
