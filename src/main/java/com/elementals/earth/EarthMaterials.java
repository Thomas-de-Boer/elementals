package com.elementals.earth;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * What a bent earth shape is made of, taken from the ground around the bending spot: the surface material (and a
 * second one mixed in), grass on top in grassy areas, and the stone ripped up from below. Each cube of a shape picks
 * its material from its place in the shape, like a slice cut out of the ground: stone at the base, the surface
 * material above, grass on top. See docs/Bending Styles/Earth Abilities.md "Remake".
 *
 * @param top      the top of a shape: {@link Blocks#GRASS_BLOCK} means grass on top (drawn with the grass top and the
 *                 biome's grass colour), otherwise the same as {@code surface}
 * @param surface  the main surface material (grass shows as dirt)
 * @param surface2 a second surface material mixed in
 * @param stone    the stone from below
 * @param stone2   a second stone mixed in
 */
public record EarthMaterials(BlockState top, BlockState surface, BlockState surface2, BlockState stone, BlockState stone2) {
	/** Rock types found below the surface. */
	private static final Set<Block> STONES = Set.of(Blocks.STONE, Blocks.DEEPSLATE, Blocks.ANDESITE, Blocks.GRANITE, Blocks.DIORITE,
			Blocks.TUFF, Blocks.COBBLESTONE, Blocks.COBBLED_DEEPSLATE);
	/** The lowest part of a shape that is stone, and the share of stone patches above it. */
	public static final double STONE_BASE = 0.35, STONE_PATCHES = 0.15;
	/** How much of the second material is mixed in. */
	private static final double SECOND = 0.3;
	/** Grass on top only above this part of the height, and how much of the stone is cobblestone. */
	private static final double GRASS_FROM = 0.6, COBBLE = 0.2;
	/** Dirt with plain stone (when no ground is found). Below the sets it uses. */
	public static final EarthMaterials DEFAULT = of(Blocks.DIRT.defaultBlockState());

	/** One material for everything (with plain stone at the base). */
	public static EarthMaterials of(BlockState block) {
		BlockState looks = EarthBlocks.looks(block);
		BlockState stone = isStone(looks) ? looks : Blocks.STONE.defaultBlockState();
		return new EarthMaterials(block.is(Blocks.GRASS_BLOCK) ? block : looks, looks, looks, stone, stone);
	}

	public static boolean isStone(BlockState state) {
		return STONES.contains(state.getBlock());
	}

	/** True if the top is grass. */
	public boolean grassTop() {
		return top.is(Blocks.GRASS_BLOCK);
	}

	/**
	 * Samples the ground 1 to 7 blocks around {@code center}: the surface blocks there (most common first) and the
	 * stone 2 to 8 blocks below them. Plain stone if none is found.
	 */
	public static EarthMaterials sample(Level level, BlockPos center) {
		Map<BlockState, Integer> surfaces = new HashMap<>(), stones = new HashMap<>();
		int grass = 0, spots = 0;
		for (int i = 0; i < 24; i++) {
			double angle = i * 2.39996, dist = 1 + 6 * ((i * 7 % 24) / 23.0);
			BlockPos column = center.offset((int) Math.round(Math.cos(angle) * dist), 0, (int) Math.round(Math.sin(angle) * dist));
			BlockPos top = surface(level, column);
			if (top == null) continue;
			BlockState state = level.getBlockState(top);
			if (!EarthBlocks.isEarth(state)) continue;
			spots++;
			if (state.is(Blocks.GRASS_BLOCK)) grass++;
			surfaces.merge(EarthBlocks.looks(state), 1, Integer::sum);
			for (int d = 2; d <= 8; d++) {
				BlockState below = level.getBlockState(top.below(d));
				if (isStone(below)) {
					stones.merge(below, 1, Integer::sum);
					break;
				}
			}
		}
		if (spots == 0) return DEFAULT;
		BlockState[] s = best(surfaces, Blocks.DIRT.defaultBlockState());
		BlockState[] st = best(stones, Blocks.STONE.defaultBlockState());
		BlockState top = grass * 3 >= spots ? Blocks.GRASS_BLOCK.defaultBlockState() : s[0];
		return new EarthMaterials(top, s[0], s[1], st[0], st[1]);
	}

	/** The top solid block of a column near {@code at}'s height (3 up to 5 down), or null. */
	private static BlockPos surface(Level level, BlockPos at) {
		BlockPos.MutableBlockPos pos = at.mutable().move(0, 3, 0);
		for (int i = 0; i < 9; i++) {
			if (level.getBlockState(pos).isSolid() && !level.getBlockState(pos.above()).isSolid()) return pos.immutable();
			pos.move(0, -1, 0);
		}
		return null;
	}

	/** The most and second most common states (the first twice if there is only one). */
	private static BlockState[] best(Map<BlockState, Integer> counts, BlockState fallback) {
		var sorted = counts.entrySet().stream().sorted(Map.Entry.<BlockState, Integer>comparingByValue().reversed()).map(Map.Entry::getKey).toList();
		if (sorted.isEmpty()) return new BlockState[]{fallback, fallback};
		return new BlockState[]{sorted.get(0), sorted.size() > 1 ? sorted.get(1) : sorted.get(0)};
	}

	/**
	 * The material of one cube of a shape.
	 *
	 * @param height how high up the shape the cube is (0 = base, 1 = top)
	 * @param top    true for the top cube of its column
	 */
	public BlockState pick(int x, int y, int z, double height, boolean top) {
		double r = hash(x, y, z, 1);
		// Wide patches (2 by 2 cubes), so the materials make blotches rather than noise.
		double patch = hash(Math.floorDiv(x, 2), Math.floorDiv(y, 2), Math.floorDiv(z, 2), 2);
		// Grass only on the upper part: never on the stone part, also not where a sloping side ends low.
		if (top && grassTop() && height > GRASS_FROM && r < 0.85) return top();
		double line = STONE_BASE + (hash(Math.floorDiv(x, 3), 0, Math.floorDiv(z, 3), 3) - 0.5) * 0.16;
		if (height < line || patch < STONE_PATCHES) {
			// Some cobblestone sprinkled into the stone.
			if (hash(x, y, z, 4) < COBBLE) return cobble(patch < SECOND ? stone2 : stone);
			return patch < SECOND ? stone2 : stone;
		}
		return patch > 1 - SECOND ? surface2 : surface;
	}

	/** The cobbled version of a stone (cobbled deepslate for deepslate, cobblestone for the rest). */
	private static BlockState cobble(BlockState stone) {
		return stone.is(Blocks.DEEPSLATE) || stone.is(Blocks.COBBLED_DEEPSLATE) ? Blocks.COBBLED_DEEPSLATE.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState();
	}

	/** A stable pseudo-random number in [0, 1) for a cube. */
	public static double hash(int x, int y, int z, int salt) {
		double h = Math.sin(x * 127.1 + y * 311.7 + z * 74.7 + salt * 19.19) * 43758.5453;
		return h - Math.floor(h);
	}

	/** As 5 block ids, for syncing. */
	public int[] ids() {
		return new int[]{Block.getId(top), Block.getId(surface), Block.getId(surface2), Block.getId(stone), Block.getId(stone2)};
	}

	public static EarthMaterials fromIds(int top, int surface, int surface2, int stone, int stone2) {
		return new EarthMaterials(Block.stateById(top), Block.stateById(surface), Block.stateById(surface2), Block.stateById(stone), Block.stateById(stone2));
	}
}
