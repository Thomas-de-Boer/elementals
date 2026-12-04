package com.elementals.air;

import net.minecraft.world.entity.Entity;

/** Sends a changed motion to everyone, including a pushed player themselves (players move on their own client). */
public final class Motion {
	private Motion() {
	}

	public static void sync(Entity e) {
		e.needsSync = true;
		// A player's own client only takes the new motion with this.
		e.syncVelocity = true;
	}
}
