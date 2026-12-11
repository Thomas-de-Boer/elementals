package com.elementals.earth;

import com.elementals.bending.BendingAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * Where an earthbender gets earth from: the nearest earth block that is open to the air, within range
 * (5 / 7 / 10 blocks by level; water's range grew in 2026-12, earth's didn't). It also works in the air: the earth
 * only has to be within range of you, and shapes look further down while you jump (see {@link #airGap}). Earth is never used up. See docs/Bending Styles/Earth Bending.md.
 */
public final class EarthSource {
	/** @param state the block the pieces come from (for their texture), {@code from} where they come from */
	public record Found(BlockState state, BlockPos pos, Vec3 from) {
	}

	private EarthSource() {
	}

	public static Optional<Found> find(ServerPlayer player) {
		ServerLevel level = player.level();
		int range = range(BendingAttachments.get(player).level());
		Vec3 feet = player.position();
		BlockPos center = player.blockPosition();
		double bestDist = range * range + 1;
		BlockPos best = null;
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-range, -range, -range), center.offset(range, range, range))) {
			double dist = pos.distToCenterSqr(feet);
			if (dist > range * range || dist >= bestDist) continue;
			if (!EarthBlocks.isEarth(level.getBlockState(pos)) || openFace(level, pos) == null) continue;
			bestDist = dist;
			best = pos.immutable();
		}
		if (best == null) return Optional.empty();
		Direction face = openFace(level, best);
		Vec3 from = Vec3.atCenterOf(best).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
		return Optional.of(new Found(level.getBlockState(best), best, from));
	}

	/** How close earth has to be, by bender level (5 / 7 / 10 blocks). */
	public static int range(int level) {
		if (level <= 20) return 5;
		if (level <= 40) return 7;
		return 10;
	}

	/** Most blocks you can be above the ground and still bend earth (a jump, a sprint jump). */
	public static final int AIR_REACH = 5;

	/**
	 * How many blocks you are above the ground (0 when standing, at most {@link #AIR_REACH}). Ground lookups in front
	 * of or under you add this, so earth bending works mid-jump (decided 2026-12-11).
	 */
	public static int airGap(ServerPlayer player) {
		if (player.onGround()) return 0;
		BlockPos.MutableBlockPos pos = player.blockPosition().mutable();
		for (int i = 0; i <= AIR_REACH; i++) {
			if (player.level().getBlockState(pos).isSolid()) return i;
			pos.move(Direction.DOWN);
		}
		return AIR_REACH;
	}

	/** A side of the block that isn't covered by a solid block (up first), or null. */
	private static Direction openFace(Level level, BlockPos pos) {
		if (!level.getBlockState(pos.above()).isSolid()) return Direction.UP;
		for (Direction d : Direction.values()) {
			if (!level.getBlockState(pos.relative(d)).isSolid()) return d;
		}
		return null;
	}

	/** The earth block under a spot (the first solid block at most {@code maxDown} blocks down), if it is earth. */
	public static Optional<BlockPos> groundBelow(Level level, Vec3 at, int maxDown) {
		BlockPos.MutableBlockPos pos = BlockPos.containing(at).mutable();
		for (int i = 0; i <= maxDown; i++) {
			BlockState state = level.getBlockState(pos);
			if (state.isSolid()) return Optional.of(pos.immutable());
			pos.move(Direction.DOWN);
		}
		return Optional.empty();
	}

	/** The ground under a spot, only if it is earth (sand and other blocks don't count: nothing rises from them). */
	public static Optional<BlockPos> earthBelow(Level level, Vec3 at, int maxDown) {
		return groundBelow(level, at, maxDown).filter(pos -> EarthBlocks.isEarth(level.getBlockState(pos)));
	}
}
