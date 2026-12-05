package com.elementals.client;

import com.elementals.bending.BendingAttachments;
import com.elementals.bending.BendingStyle;
import com.elementals.client.screen.SkillBookScreen;
import com.elementals.client.screen.StylePickerScreen;
import com.elementals.client.water.WaterRenderer;
import com.elementals.entity.ModEntities;
import com.elementals.item.BendingBasicsItem;
import com.elementals.item.ModItems;
import com.elementals.item.SkillBookItem;
import com.elementals.network.ModNetworking;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ElementalsClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ModKeys.init();
		ClientBending.init();
		ChiHud.init();

		// Water entities are drawn as water cubes by WaterRenderer, not by their entity renderers.
		WaterRenderer.init();
		PouchRenderer.init();
		// Earth Armor: a model on the player that moves with the body (like vanilla armor).
		net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry.registerModelLayer(com.elementals.client.earth.EarthArmorModel.LAYER, com.elementals.client.earth.EarthArmorModel::createLayer);
		// The open Glider Staff on a gliding airbender.
		net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry.registerModelLayer(com.elementals.client.air.GliderModel.LAYER, com.elementals.client.air.GliderModel::createLayer);
		GliderStaffClient.init();
		FireDaggersClient.init();
		net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof net.minecraft.client.renderer.entity.player.AvatarRenderer<?> avatar) {
				helper.register(new com.elementals.client.earth.EarthArmorLayer(avatar, context.getModelSet()));
				helper.register(new com.elementals.client.air.GliderLayer(avatar, context.getModelSet()));
			}
		});
		EntityRendererRegistry.register(ModEntities.WATER_BALL, NoopRenderer::new);
		EntityRendererRegistry.register(ModEntities.WATER_WALL, NoopRenderer::new);
		EntityRendererRegistry.register(ModEntities.SPILL_WAVE, NoopRenderer::new);
		EntityRendererRegistry.register(ModEntities.ICE_SHARD, ThrownItemRenderer::new);
		EntityRendererRegistry.register(ModEntities.ROCK, NoopRenderer::new);
		EntityRendererRegistry.register(ModEntities.EARTH_WALL, NoopRenderer::new);
		EntityRendererRegistry.register(ModEntities.EARTH_PILLAR, NoopRenderer::new);
		EntityRendererRegistry.register(ModEntities.EARTH_TRAP, NoopRenderer::new);
		EntityRendererRegistry.register(ModEntities.EARTH_ARMOR, NoopRenderer::new);
		EntityRendererRegistry.register(ModEntities.WATER_PUDDLE, NoopRenderer::new);
		EntityRendererRegistry.register(ModEntities.HELD_WATER, NoopRenderer::new);
		EntityRendererRegistry.register(ModEntities.TORNADO, NoopRenderer::new);
		EntityRendererRegistry.register(ModEntities.TORNADO_SHIELD, NoopRenderer::new);
		EntityRendererRegistry.register(ModEntities.FIRE_STREAM, NoopRenderer::new);
		EntityRendererRegistry.register(ModEntities.FIRE_COMET, NoopRenderer::new);
		EntityRendererRegistry.register(ModEntities.DANCING_DRAGON, NoopRenderer::new);

		BendingBasicsItem.openScreen = ElementalsClient::openBendingBasics;
		SkillBookItem.openScreen = (book, stack) -> Minecraft.getInstance().gui.setScreen(SkillBookScreen.open(book, stack));

		ClientPlayNetworking.registerGlobalReceiver(ModNetworking.OpenStylePicker.TYPE,
				(payload, context) -> context.client().gui.setScreen(new StylePickerScreen()));
	}

	/** The Bending Basics pages, plus the style tutorial (water, earth, air or fire). See docs/Items/Bending Basics.md. */
	private static void openBendingBasics() {
		Minecraft client = Minecraft.getInstance();
		List<Component> pages = new ArrayList<>();
		for (int i = 1; i <= ModItems.BENDING_BASICS_PAGES; i++) {
			pages.add(Component.translatable("book.elementals.bending_basics.page." + i));
		}
		if (client.player != null && BendingAttachments.get(client.player).style().equals(Optional.of(BendingStyle.WATER))) {
			for (int i = 1; i <= ModItems.BENDING_BASICS_WATER_PAGES; i++) {
				pages.add(Component.translatable("book.elementals.bending_basics.water.page." + i));
			}
		}
		if (client.player != null && BendingAttachments.get(client.player).style().equals(Optional.of(BendingStyle.EARTH))) {
			for (int i = 1; i <= ModItems.BENDING_BASICS_EARTH_PAGES; i++) {
				pages.add(Component.translatable("book.elementals.bending_basics.earth.page." + i));
			}
		}
		if (client.player != null && BendingAttachments.get(client.player).style().equals(Optional.of(BendingStyle.FIRE))) {
			for (int i = 1; i <= ModItems.BENDING_BASICS_FIRE_PAGES; i++) {
				pages.add(Component.translatable("book.elementals.bending_basics.fire.page." + i));
			}
		}
		if (client.player != null && BendingAttachments.get(client.player).style().equals(Optional.of(BendingStyle.AIR))) {
			for (int i = 1; i <= ModItems.BENDING_BASICS_AIR_PAGES; i++) {
				pages.add(Component.translatable("book.elementals.bending_basics.air.page." + i));
			}
		}
		client.gui.setScreen(new BookViewScreen(new BookViewScreen.BookAccess(pages)));
	}
}
