package com.elementals.client.earth;

import com.elementals.network.ModNetworking;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

/**
 * Earth landing nearby shakes the camera: a short, fast wobble that dies out over about half a second, stronger for
 * bigger casts and closer by (the server works out the strength). See docs/Bending Styles/Earth Abilities.md "Remake".
 */
public final class CameraShake {
	/** How long a shake lasts (seconds) and how far the view turns at full strength (degrees). */
	private static final double SECONDS = 0.5, DEGREES = 2.2;

	private static double start = -1, strength;

	private CameraShake() {
	}

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(ModNetworking.EarthShake.TYPE, (payload, context) -> {
			double now = now();
			// A new shake takes over if it is stronger than what is left of the old one.
			if (payload.strength() >= left(now)) {
				start = now;
				strength = Math.min(1, payload.strength());
			}
		});
	}

	private static double now() {
		return System.nanoTime() / 1.0E9;
	}

	private static double left(double now) {
		if (start < 0) return 0;
		double t = (now - start) / SECONDS;
		return t >= 1 ? 0 : strength * (1 - t) * (1 - t);
	}

	/** Called while the camera is set up: turns the view a little (does nothing when there is no shake). */
	public static void apply(PoseStack poseStack) {
		double now = now();
		double s = left(now);
		if (s <= 0 || Minecraft.getInstance().options.screenEffectScale().get() <= 0) return;
		double t = now - start;
		poseStack.rotateDegrees(Axis.ZP, (float) (Math.sin(t * 47) * DEGREES * s));
		poseStack.rotateDegrees(Axis.XP, (float) (Math.sin(t * 61 + 1.3) * DEGREES * 0.7 * s));
	}
}
