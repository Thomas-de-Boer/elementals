package com.elementals.ability.air;

import com.elementals.ability.BendKey;
import com.elementals.air.SoftLanding;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Air Jump: blast the ground under you to leap. Always a fixed arc, up and forward in the direction you face (not
 * where you look up or down): about 5 blocks up and 6 forward. No fall damage from the landing right after.
 * Starter ability. See docs/Bending Styles/Air Abilities/Air Jump.md.
 */
public final class AirJumpAbility extends AirAbility {
	/** Launch speed in blocks per tick: about 5 up and 6 forward (suggested). */
	private static final double UP = 1.0, FORWARD = 0.6;

	public AirJumpAbility() {
		super("air_jump", 20, List.of(BendKey.SECOND, BendKey.SECOND, BendKey.THIRD), false);
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength) {
		Vec3 flat = com.elementals.ability.water.WaterFx.flat(direction, player);
		double size = size(player);
		// Height grows less than the distance: v² grows with height, so scale the speed by the square root.
		double up = UP * Math.sqrt(strength * size), forward = FORWARD * strength * size;
		Vec3 now = player.getDeltaMovement();
		player.setDeltaMovement(flat.x * forward + now.x * 0.3, Math.max(up, now.y + up * 0.5), flat.z * forward + now.z * 0.3);
		com.elementals.air.Motion.sync(player);
		player.resetFallDistance();
		SoftLanding.add(player);
		AirFx.ring(player.level(), player.position().add(0, 0.2, 0), 2.5f);
	}
}
