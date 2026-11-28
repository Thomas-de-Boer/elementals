package com.elementals.client;

import com.elementals.client.screen.StylePickerScreen;
import com.elementals.item.BendingBasicsItem;
import com.elementals.item.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import com.elementals.network.ModNetworking;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public class ElementalsClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ModKeys.init();
		ClientBending.init();
		ChiHud.init();

		BendingBasicsItem.openScreen = () -> {
			List<Component> pages = new ArrayList<>();
			for (int i = 1; i <= ModItems.BENDING_BASICS_PAGES; i++) {
				pages.add(Component.translatable("book.elementals.bending_basics.page." + i));
			}
			Minecraft.getInstance().gui.setScreen(new BookViewScreen(new BookViewScreen.BookAccess(pages)));
		};

		ClientPlayNetworking.registerGlobalReceiver(ModNetworking.OpenStylePicker.TYPE,
				(payload, context) -> context.client().gui.setScreen(new StylePickerScreen()));
	}
}
