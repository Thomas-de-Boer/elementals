package com.elementals.ability.fire;

import com.elementals.ability.BendKey;
import com.elementals.ability.air.AirJumpAbility;
import com.elementals.ability.water.WaterFx;
import com.elementals.air.Motion;
import com.elementals.air.SoftLanding;
import com.elementals.fire.GroundFlames;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Fire Jet: one burst of fire from your feet pushes you up and forward (in the direction you face): 3 high and 4
 * forward at level 1, 6 high and 7 forward at level 50. No fall damage on the landing; ground flames where you
 * launched. Starter ability. See docs/Bending Styles/Fire/Fire Abilities/Fire Jet.md.
 */
public final class FireJetAbility extends FireAbility {
	public FireJetAbility() {
		super("fire_jet", 20, List.of(BendKey.FIRST, BendKey.SECOND, BendKey.THIRD), false);
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength) {
		ServerLevel level = player.level();
		Vec3 flat = WaterFx.flat(direction, player);
		double height = byLevel(player, 3, 6) * strength;
		double distance = byLevel(player, 4, 7) * strength;
		double up = AirJumpAbility.upSpeed(height);
		double forward = AirJumpAbility.forwardSpeed(distance, AirJumpAbility.airTicks(up));
		Vec3 now = player.getDeltaMovement();
		player.setDeltaMovement(flat.x * forward + now.x * 0.3, up, flat.z * forward + now.z * 0.3);
		Motion.sync(player);
		player.resetFallDistance();
		SoftLanding.add(player);
		// The launch spot burns once you are up and away from it, so you don't catch fire yourself.
		Vec3 spot = GroundFlames.ground(level, player.position());
		com.elementals.ability.PendingCasts.schedule(player, 4, p -> GroundFlames.light(level, spot, 0.8));
		FireFx.jet(level, player, 0.5f);
		FireFx.smoke(level, player.position().add(0, 0.2, 0), 12);
	}
}
