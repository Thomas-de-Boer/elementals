package com.elementals.earth;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Short-lived cracks (the block-breaking cracks) on ground blocks where earth bursts up, cleared again after a moment.
 * Only the look: the blocks don't change. See docs/Bending Styles/Earth Abilities.md "Remake".
 */
public final class Cracks {
	private record Crack(ResourceKey<Level> level, BlockPos pos) {
	}

	/** Each crack and the server tick it is cleared at. */
	private static final Map<Crack, Integer> CRACKS = new HashMap<>();

	private Cracks() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(Cracks::tick);
	}

	/** Cracks {@code pos} for {@code ticks}. */
	public static void crack(ServerLevel level, BlockPos pos, int ticks) {
		level.destroyBlockProgress(id(pos), pos, 6);
		CRACKS.put(new Crack(level.dimension(), pos.immutable()), level.getServer().getTickCount() + ticks);
	}

	private static void tick(MinecraftServer server) {
		if (CRACKS.isEmpty()) return;
		int now = server.getTickCount();
		Iterator<Map.Entry<Crack, Integer>> it = CRACKS.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<Crack, Integer> e = it.next();
			if (now < e.getValue()) continue;
			ServerLevel level = server.getLevel(e.getKey().level());
			if (level != null) level.destroyBlockProgress(id(e.getKey().pos()), e.getKey().pos(), -1);
			it.remove();
		}
	}

	/** A breaker id of its own per block (apart from players' and the melting ice's). */
	private static int id(BlockPos pos) {
		return 0x50000000 | (pos.hashCode() & 0x0FFFFFFF);
	}
}
