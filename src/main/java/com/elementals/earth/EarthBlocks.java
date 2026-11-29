package com.elementals.earth;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Set;

/**
 * The blocks an earthbender can bend: stone types, dirt types and gravel. Sand and sandstone don't count (that is
 * Sand Bending). See docs/Bending Styles/Earth Bending.md "Earth blocks".
 */
public final class EarthBlocks {
	private static final Set<Block> EARTH = Set.of(
			// Stone types
			Blocks.STONE, Blocks.COBBLESTONE, Blocks.DEEPSLATE, Blocks.COBBLED_DEEPSLATE, Blocks.ANDESITE, Blocks.GRANITE,
			Blocks.DIORITE, Blocks.TUFF,
			// Dirt types
			Blocks.DIRT, Blocks.GRASS_BLOCK, Blocks.COARSE_DIRT, Blocks.MUD, Blocks.CLAY,
			// Gravel
			Blocks.GRAVEL);

	private EarthBlocks() {
	}

	public static boolean isEarth(BlockState state) {
		return EARTH.contains(state.getBlock());
	}

	/** The block whose texture bent pieces of {@code state} show: grass shows as dirt, since the pieces come from below. */
	public static BlockState looks(BlockState state) {
		return state.is(Blocks.GRASS_BLOCK) ? Blocks.DIRT.defaultBlockState() : state;
	}
}
