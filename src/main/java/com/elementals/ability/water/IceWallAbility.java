package com.elementals.ability.water;

import com.elementals.ability.BendKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Ice Wall, learned from a skill book. It has no sequence and isn't on the wheel: knowing it lets you freeze your
 * held Water Wall with right click, and call the ice back with right click again (see WaterWallEntity#toggleIce).
 * See docs/Bending Styles/Water Abilities/Ice Wall.md.
 */
public final class IceWallAbility extends WaterAbility {
	public IceWallAbility() {
		super("ice_wall", 0, 0, List.<BendKey>of(), true);
	}

	/** Never fired: there is no sequence (see {@link #hasSequence()}). */
	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength, Origin origin) {
	}
}
