package com.elementals.water;

import com.elementals.Elementals;
import com.elementals.entity.BendingProjectile;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import com.elementals.ability.water.WaterFx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.function.Predicate;
import java.util.List;
import java.util.Map;

/**
 * Blocks placed by bending, per dimension. Saved with the world so they still go away after a restart.
 * <ul>
 *     <li>Bent water: the source block is removed after {@link #WATER_TICKS}, then the flowing water drains like vanilla.</li>
 *     <li>Bent ice: melts into bent water after {@link #ICE_TICKS}.</li>
 *     <li>Frozen world water: melts back into normal water after {@link #ICE_TICKS}. World water is never used up.</li>
 * </ul>
 * See docs/Bending Styles/Water Bending.md "Bent water and ice".
 */
public final class BentBlocks extends SavedData {
	public static final int WATER_TICKS = 3 * 20;
	public static final int ICE_TICKS = 30 * 20;
	/** Melting ice cracks for this long first (the block-breaking cracks). */
	public static final int CRACK_TICKS = 2 * 20;

	public enum Kind implements StringRepresentable {
		WATER("water"), ICE("ice"), FROZEN_WORLD_WATER("frozen_world_water");

		public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);
		private final String name;

		Kind(String name) {
			this.name = name;
		}

		@Override
		public String getSerializedName() {
			return name;
		}
	}

	private record Entry(BlockPos pos, Kind kind, long expires) {
		static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
				BlockPos.CODEC.fieldOf("pos").forGetter(Entry::pos),
				Kind.CODEC.fieldOf("kind").forGetter(Entry::kind),
				Codec.LONG.fieldOf("expires").forGetter(Entry::expires)
		).apply(i, Entry::new));
	}

	private static final Codec<BentBlocks> CODEC = Entry.CODEC.listOf().xmap(BentBlocks::new, b -> List.copyOf(b.entries.values()));
	private static final SavedDataType<BentBlocks> TYPE = new SavedDataType<>(Elementals.id("bent_blocks"), BentBlocks::new, CODEC, null);

	private final Map<BlockPos, Entry> entries = new HashMap<>();

	private BentBlocks() {
	}

	private BentBlocks(List<Entry> list) {
		for (Entry e : list) entries.put(e.pos(), e);
	}

	public static BentBlocks get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(TYPE);
	}

	public static void init() {
		ServerTickEvents.END_LEVEL_TICK.register(level -> get(level).tick(level));
		// Breaking bent ice would leave a normal water block behind (vanilla ice does that). Remove it.
		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
			if (level instanceof ServerLevel server) get(server).onBroken(server, pos);
		});
	}

	/** True if this block was made by bending (so it doesn't count as a world water source). */
	public boolean isBent(BlockPos pos) {
		Entry e = entries.get(pos);
		return e != null && e.kind() != Kind.FROZEN_WORLD_WATER;
	}

	private static boolean canPlaceAt(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return (state.isAir() || state.canBeReplaced()) && state.getFluidState().isEmpty();
	}

	/** Places a bent water source block if there is room. Returns true if placed. */
	public boolean placeWater(ServerLevel level, BlockPos pos) {
		if (!canPlaceAt(level, pos)) return false;
		level.setBlock(pos, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
		track(level, pos.immutable(), Kind.WATER, WATER_TICKS);
		return true;
	}

	/** Places a bent ice block if there is room. Returns true if placed. */
	public boolean placeIce(ServerLevel level, BlockPos pos) {
		if (!canPlaceAt(level, pos)) return false;
		level.setBlock(pos, Blocks.ICE.defaultBlockState(), Block.UPDATE_ALL);
		track(level, pos.immutable(), Kind.ICE, ICE_TICKS);
		return true;
	}

	/** Freezes a water source block. Bent water becomes bent ice, world water comes back as world water. */
	public boolean freeze(ServerLevel level, BlockPos pos) {
		return freeze(level, pos, 0);
	}

	/** Like {@link #freeze(ServerLevel, BlockPos)}, melting {@code extraTicks} later (so a frozen area melts from the outside in). */
	public boolean freeze(ServerLevel level, BlockPos pos, int extraTicks) {
		if (!level.getFluidState(pos).isSourceOfType(Fluids.WATER) || !level.getBlockState(pos).is(Blocks.WATER)) return false;
		Entry old = entries.get(pos);
		Kind kind = old != null && old.kind() == Kind.WATER ? Kind.ICE : Kind.FROZEN_WORLD_WATER;
		level.setBlock(pos, Blocks.ICE.defaultBlockState(), Block.UPDATE_ALL);
		track(level, pos.immutable(), kind, ICE_TICKS + extraTicks);
		return true;
	}

	private void track(ServerLevel level, BlockPos pos, Kind kind, int ticks) {
		entries.put(pos, new Entry(pos, kind, level.getGameTime() + ticks));
		setDirty();
	}

	private void onBroken(ServerLevel level, BlockPos pos) {
		Entry e = entries.get(pos);
		if (e == null) return;
		if (e.kind() == Kind.ICE && level.getBlockState(pos).is(Blocks.WATER)) {
			level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		}
		entries.remove(pos);
		setDirty();
	}

	private void tick(ServerLevel level) {
		if (entries.isEmpty()) return;
		long now = level.getGameTime();
		List<Entry> retrack = new ArrayList<>();
		Iterator<Entry> it = entries.values().iterator();
		while (it.hasNext()) {
			Entry e = it.next();
			if (!level.isLoaded(e.pos())) continue;
			BlockState state = level.getBlockState(e.pos());
			if (e.kind() == Kind.WATER && state.is(Blocks.WATER)) stopProjectiles(level, new AABB(e.pos()));
			boolean ice = e.kind() != Kind.WATER && state.is(Blocks.ICE);
			if (ice && now < e.expires() && e.expires() - now <= CRACK_TICKS) {
				// Cracks first: a new stage every few ticks.
				int stage = crackStage(e.expires() - now);
				if (stage != crackStage(e.expires() - now + 1)) level.destroyBlockProgress(crackId(e.pos()), e.pos(), stage);
			}
			if (now < e.expires()) continue;

			if (ice) {
				level.destroyBlockProgress(crackId(e.pos()), e.pos(), -1);
				WaterFx.play(level, WaterFxKind.MELT, Vec3.atLowerCornerOf(e.pos()), Vec3.ZERO, 0);
			}
			it.remove();
			setDirty();
			switch (e.kind()) {
				case WATER -> {
					if (state.is(Blocks.WATER)) level.setBlock(e.pos(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
				}
				case ICE -> {
					// Melts into bent water, which then goes away like the rest.
					if (state.is(Blocks.ICE) || state.is(Blocks.WATER)) {
						level.setBlock(e.pos(), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
						retrack.add(new Entry(e.pos(), Kind.WATER, now + WATER_TICKS));
					}
				}
				case FROZEN_WORLD_WATER -> {
					if (state.is(Blocks.ICE)) level.setBlock(e.pos(), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
				}
			}
		}
		for (Entry e : retrack) entries.put(e.pos(), e);
	}

	/** The crack stage (0 to 9) with {@code left} ticks to go before melting. */
	private static int crackStage(long left) {
		return (int) Math.max(0, Math.min(9, (CRACK_TICKS - left) * 10 / CRACK_TICKS));
	}

	/** An id for the cracks on this block (negative, so it never matches an entity breaking a block). */
	private static int crackId(BlockPos pos) {
		return Long.hashCode(pos.asLong()) | 0x80000000;
	}

	/** Bent water (bent water blocks, the Water Wall) stops arrows and other projectiles that fly into it. */
	public static void stopProjectiles(ServerLevel level, AABB box) {
		stopProjectiles(level, box, at -> true);
	}

	/** Stops projectiles in {@code box} whose position passes {@code inside} (for shapes that aren't boxes, like the turning Water Wall). */
	public static void stopProjectiles(ServerLevel level, AABB box, Predicate<Vec3> inside) {
		for (Projectile p : level.getEntitiesOfClass(Projectile.class, box)) {
			if (p instanceof BendingProjectile || !inside.test(p.position())) continue;
			p.setDeltaMovement(new Vec3(0, -0.05, 0));
			p.needsSync = true;
		}
	}
}
