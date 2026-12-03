package com.elementals.ability.earth;

import com.elementals.ability.BendKey;
import com.elementals.earth.Tunnels;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Tunnel: hold left click to dig through earth in front of you (20 seconds at most, 10 when weak, 3 chi per
 * second); it closes again 3 blocks behind you. Learned from a skill book. See {@link Tunnels} and
 * docs/Bending Styles/Earth Abilities/Tunnel.md.
 */
public final class TunnelAbility extends EarthAbility {
	private static final int TICKS = 20 * 20;

	public TunnelAbility() {
		super("tunnel", 30, List.of(BendKey.THIRD, BendKey.SECOND, BendKey.FIRST, BendKey.SECOND), true);
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength, BlockState earth) {
		Tunnels.start(player, (int) Math.round(TICKS * strength * size(player)));
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GRAVEL_BREAK, SoundSource.PLAYERS, 1f, 0.6f);
	}
}
