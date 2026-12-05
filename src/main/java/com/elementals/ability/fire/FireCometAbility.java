package com.elementals.ability.fire;

import com.elementals.ability.BendKey;
import com.elementals.ability.water.WaterFx;
import com.elementals.entity.FireCometEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Fire Comet (Ozai's move): a huge ball of fire thrown up into a high arc that comes down on the spot you look at (up
 * to 30 blocks away), fast but high enough to dodge. It explodes where it lands: 3 blocks around at level 1 up to 6 at
 * level 50, 4 hearts in the middle. Backfire: it explodes on you. Book ability.
 * See docs/Bending Styles/Fire/Fire Abilities/Fire Comet.md.
 */
public final class FireCometAbility extends FireAbility {
	private static final float DAMAGE = 8;

	public FireCometAbility() {
		super("fire_comet", 50, List.of(BendKey.FIRST, BendKey.FIRST, BendKey.THIRD, BendKey.SECOND), true);
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength) {
		double fire = fire(player);
		Vec3 eye = player.getEyePosition();
		// Aimed where the crosshair points (so it lands there), thrown from in front of you.
		Vec3 aim = WaterFx.firstEntity(player, eye, direction, FireCometEntity.MAX_DISTANCE)
				.map(e -> e.getBoundingBox().getCenter())
				.orElseGet(() -> WaterFx.blockHit(player, eye, eye.add(direction.scale(FireCometEntity.MAX_DISTANCE))));
		Vec3 from = eye.add(direction.scale(1.6)).add(0, -0.2, 0);
		FireCometEntity.launch(player, this, from, aim, byLevel(player, 3, 6) * fire * strength,
				(float) (DAMAGE * strength * power(player) * fire));
		FireFx.burst(player.level(), from, 0.8f);
	}

	/** Backfire: it explodes on you. */
	@Override
	protected void onBackfire(ServerPlayer player) {
		FireCometEntity.explode(player.level(), null, null, player.position().add(0, 1, 0), byLevel(player, 3, 6) * 0.6, 6);
	}
}
