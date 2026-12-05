package com.elementals.client.water;

import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Iterator;

/**
 * Fire lights up the area around it: invisible light blocks are placed for a moment where the fire is, like a torch
 * moving with it. They are placed only in the client's own copy of the world (each player's game lights the fire it
 * sees), only in air, and taken away again a few ticks after the fire has moved on, so the real world never changes
 * and nothing is saved. See docs/Bending Styles/Fire/Fire Abilities.md "Look remake".
 * <p>
 * Every light block placed or taken away makes the game work out the light again and rebuild the nearby chunk meshes,
 * which costs frame rate. So the light is moved lazily: a request next to a light already there (one block off, as
 * bright or nearly) keeps that one; there are few spots; and only so many blocks change per tick.
 */
public final class FireLight {
	/** At most this many light spots at once, and how many ticks one stays after the fire stops asking for it. */
	private static final int MAX = 16, HOLD_TICKS = 5;
	/** Light blocks placed or taken away per tick at most; the rest wait for the next tick. */
	private static final int CHANGES_PER_TICK = 8;
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

	/** Light wanted this tick: block -> light level. */
	private static final Long2IntOpenHashMap WANT = new Long2IntOpenHashMap();
	/** The light blocks placed: block -> the tick it goes out. */
	private static final Long2LongOpenHashMap PLACED = new Long2LongOpenHashMap();
	private static ClientLevel placedIn;
	private static long lastTick = Long.MIN_VALUE;

	private FireLight() {
	}

	/** Asks for light {@code light} (0 to 15) at {@code at} this tick. */
	public static void request(Vec3 at, int light) {
		long key = BlockPos.asLong((int) Math.floor(at.x), (int) Math.floor(at.y), (int) Math.floor(at.z));
		if (WANT.size() >= MAX && !WANT.containsKey(key)) return;
		WANT.put(key, Math.max(WANT.getOrDefault(key, 0), Math.min(15, light)));
	}

	/** Places and removes the light blocks, once per tick. */
	static void apply(ClientLevel level) {
		if (level != placedIn) {
			// A new world (or dimension): the old one, with its light blocks, is gone.
			PLACED.clear();
			placedIn = level;
		}
		long tick = level.getGameTime();
		if (tick == lastTick) return;
		lastTick = tick;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int changes = 0;
		for (Long2IntMap.Entry e : WANT.long2IntEntrySet()) {
			int light = e.getIntValue();
			pos.set(BlockPos.getX(e.getLongKey()), BlockPos.getY(e.getLongKey()), BlockPos.getZ(e.getLongKey()));
			// A light already next to it, about as bright: keep that one (the light only moves when the fire has).
			long near = nearby(level, pos, light);
			if (near != Long.MIN_VALUE) {
				PLACED.put(near, tick + HOLD_TICKS);
				continue;
			}
			// In a block: try the one above (fire on the ground).
			if (!free(level, pos)) {
				pos.move(0, 1, 0);
				if (!free(level, pos)) continue;
			}
			long key = pos.asLong();
			BlockState now = level.getBlockState(pos);
			if (!now.is(Blocks.LIGHT) || now.getValue(LightBlock.LEVEL) != light) {
				if (changes >= CHANGES_PER_TICK) continue;
				changes++;
				level.setBlock(pos, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, light), FLAGS);
				VoxelStats.lightChanged();
			}
			PLACED.put(key, tick + HOLD_TICKS);
		}
		WANT.clear();
		Iterator<Long2LongMap.Entry> it = PLACED.long2LongEntrySet().iterator();
		while (it.hasNext()) {
			Long2LongMap.Entry e = it.next();
			if (e.getLongValue() > tick) continue;
			pos.set(BlockPos.getX(e.getLongKey()), BlockPos.getY(e.getLongKey()), BlockPos.getZ(e.getLongKey()));
			if (level.getBlockState(pos).is(Blocks.LIGHT)) {
				// Over the limit: it stays lit a tick longer.
				if (changes >= CHANGES_PER_TICK) continue;
				changes++;
				level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
				VoxelStats.lightChanged();
			}
			it.remove();
		}
	}

	/**
	 * One of our light blocks within one block of {@code pos} (also above, for fire on the ground) at least
	 * {@code light - 1} bright, or {@link Long#MIN_VALUE}.
	 */
	private static long nearby(ClientLevel level, BlockPos pos, int light) {
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = -1; dy <= 2; dy++) {
				for (int dz = -1; dz <= 1; dz++) {
					p.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
					long key = p.asLong();
					if (!PLACED.containsKey(key)) continue;
					BlockState state = level.getBlockState(p);
					if (state.is(Blocks.LIGHT) && state.getValue(LightBlock.LEVEL) >= light - 1) return key;
				}
			}
		}
		return Long.MIN_VALUE;
	}

	/** Air, or one of our own light blocks. */
	private static boolean free(ClientLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return state.isAir() || (state.is(Blocks.LIGHT) && PLACED.containsKey(pos.asLong()));
	}

	/** Leaving the world: forget everything (the client's world copy goes away with its light blocks). */
	static void clear() {
		WANT.clear();
		PLACED.clear();
		placedIn = null;
	}
}
