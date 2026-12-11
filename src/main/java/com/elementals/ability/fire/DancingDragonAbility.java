package com.elementals.ability.fire;

import com.elementals.ability.BendKey;
import com.elementals.entity.DancingDragonEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Dancing Dragon (the Sun Warriors' form): two flame dragons spiral up out of your hands, then guard you and lash out
 * at anything within 10 blocks: 1.5 hearts and fire. They stay 10 seconds at level 1 up to 20 at level 50, then spiral
 * up and explode high above you. 1x the size at level 1 up to 4x at level 50. Weak: one dragon. Book ability. See docs/Bending Styles/Fire/Fire Abilities/Dancing Dragon.md.
 */
public final class DancingDragonAbility extends FireAbility {
	private static final float DAMAGE = 3;

	public DancingDragonAbility() {
		super("dancing_dragon", 50, List.of(BendKey.THIRD, BendKey.SECOND, BendKey.THIRD, BendKey.SECOND), true);
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength) {
		DancingDragonEntity.summon(player, this, strength < 1 ? 1 : 2, (int) (byLevel(player, 10, 20) * 20),
				(float) (DAMAGE * power(player) * fire(player)), (float) byLevel(player, 1, 4));
		FireFx.burst(player.level(), hands(player), 0.7f);
	}
}
