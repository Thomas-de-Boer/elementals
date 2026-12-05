package com.elementals.fire;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/**
 * How strong fire is here and now (damage and range of every fire ability): day 100%, night 80%, the Nether 120%,
 * standing in rain 50%. Rain at night counts as rain (the lowest counts); the End counts as night.
 * See docs/Bending Styles/Fire/Fire Bending.md "Where fire works".
 */
public final class FireStrength {
	public static final double DAY = 1.0, NIGHT = 0.8, NETHER = 1.2, RAIN = 0.5;

	private FireStrength() {
	}

	public static double of(ServerPlayer player) {
		Level level = player.level();
		if (level.dimension() == Level.NETHER) return NETHER;
		if (level.isRainingAt(player.blockPosition().above())) return RAIN;
		if (level.dimension() == Level.END || level.isDarkOutside()) return NIGHT;
		return DAY;
	}
}
