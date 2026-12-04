package com.elementals.client;

import com.elementals.item.GliderStaffItem;
import com.elementals.network.ModNetworking;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Client side of the Glider Staff: space while gliding asks for a boost, and a left click with the staff asks for its
 * air hit (the server checks everything). See docs/Items/Glider Staff.md.
 */
public final class GliderStaffClient {
	private static boolean jumpWasDown;
	/** Already gliding last tick: the space press that opens the glider isn't a boost. */
	private static boolean glidingLastTick;

	private GliderStaffClient() {
	}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(GliderStaffClient::tick);
	}

	private static void tick(Minecraft client) {
		LocalPlayer player = client.player;
		if (player == null) {
			jumpWasDown = glidingLastTick = false;
			return;
		}
		boolean down = client.options.keyJump.isDown();
		boolean pressed = down && !jumpWasDown;
		jumpWasDown = down;
		boolean gliding = player.isFallFlying();
		if (pressed && gliding && glidingLastTick && client.gui.screen() == null) {
			ItemStack staff = GliderStaffItem.heldStaff(player);
			if (!staff.isEmpty() && GliderStaffItem.isAirbender(player) && !player.getCooldowns().isOnCooldown(staff)) {
				ClientPlayNetworking.send(ModNetworking.GliderBoost.INSTANCE);
			}
		}
		glidingLastTick = gliding;
	}

	/** Left click (not used for bending): with the staff in the main hand, an airbender's swing is an air hit. */
	static void onSwing(Minecraft client) {
		if (client.player == null || !(client.player.getMainHandItem().getItem() instanceof GliderStaffItem)) return;
		if (!GliderStaffItem.isAirbender(client.player)) return;
		ClientPlayNetworking.send(ModNetworking.StaffSwing.INSTANCE);
	}
}
