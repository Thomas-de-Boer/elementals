package com.elementals.client;

import com.elementals.client.screen.StylePickerScreen;
import com.elementals.network.ModNetworking;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public class ElementalsClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ModKeys.init();
		ClientBending.init();
		ChiHud.init();

		ClientPlayNetworking.registerGlobalReceiver(ModNetworking.OpenStylePicker.TYPE,
				(payload, context) -> context.client().gui.setScreen(new StylePickerScreen()));
	}
}
