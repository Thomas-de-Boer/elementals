package com.elementals.ability.air;

import com.elementals.ability.BendKey;
import com.elementals.air.Motion;
import com.elementals.air.SoftLanding;
import com.elementals.bending.AbilityLevels;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Air Jump: blast the ground under you to leap. Always a fixed arc, up and forward in the direction you face (not
 * where you look up or down): 4 blocks up and 5 forward at level 1, growing to a big jump of 10 up and 9 forward at
 * level 50. No fall damage from the landing right after. Starter ability.
 * See docs/Bending Styles/Air/Air Abilities/Air Jump.md.
 */
public final class AirJumpAbility extends AirAbility {
	/** Height and forward distance in blocks at level 1 and at level 50. */
	private static final double MIN_UP = 4, MAX_UP = 10, MIN_FORWARD = 5, MAX_FORWARD = 9;
	/** Minecraft's air physics per tick: gravity, vertical drag and horizontal drag. */
	private static final double GRAVITY = 0.08, DRAG_Y = 0.98, DRAG_XZ = 0.91;

	public AirJumpAbility() {
		super("air_jump", 20, List.of(BendKey.SECOND, BendKey.SECOND, BendKey.THIRD), false);
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength) {
		Vec3 flat = com.elementals.ability.water.WaterFx.flat(direction, player);
		double k = AbilityLevels.curve(level(player));
		double height = (MIN_UP + (MAX_UP - MIN_UP) * k) * strength;
		double distance = (MIN_FORWARD + (MAX_FORWARD - MIN_FORWARD) * k) * strength;
		double up = upSpeed(height);
		double forward = forwardSpeed(distance, airTicks(up));
		Vec3 now = player.getDeltaMovement();
		player.setDeltaMovement(flat.x * forward + now.x * 0.3, up, flat.z * forward + now.z * 0.3);
		Motion.sync(player);
		player.resetFallDistance();
		SoftLanding.add(player);
		// The launch: a big ring and a burst of dust from the ground, and wind streaks trailing behind you.
		net.minecraft.server.level.ServerLevel level = player.level();
		AirFx.ring(level, player.position().add(0, 0.2, 0), 3.5f);
		net.minecraft.world.level.block.state.BlockState ground = level.getBlockState(player.blockPosition().below());
		if (!ground.isAir()) com.elementals.ability.earth.EarthFx.dust(level, player.position(), 1.4f, ground);
		AirFx.trail(level, player, 1.4f);
	}

	/** The upward speed (blocks per tick) that reaches {@code height} blocks, with Minecraft's gravity and drag. */
	public static double upSpeed(double height) {
		double lo = 0, hi = 4;
		for (int i = 0; i < 40; i++) {
			double mid = (lo + hi) / 2;
			if (peak(mid) < height) lo = mid;
			else hi = mid;
		}
		return hi;
	}

	private static double peak(double vy) {
		double y = 0;
		while (vy > 0) {
			y += vy;
			vy = (vy - GRAVITY) * DRAG_Y;
		}
		return y;
	}

	/** Ticks in the air (up and back down to the same height) for an upward speed. */
	public static int airTicks(double vy) {
		double y = 0;
		int ticks = 0;
		do {
			y += vy;
			vy = (vy - GRAVITY) * DRAG_Y;
			ticks++;
		} while (y > 0 && ticks < 400);
		return ticks;
	}

	/** The forward speed that covers {@code distance} blocks in {@code ticks} ticks, with the air's drag. */
	public static double forwardSpeed(double distance, int ticks) {
		return distance * (1 - DRAG_XZ) / (1 - Math.pow(DRAG_XZ, ticks));
	}
}
