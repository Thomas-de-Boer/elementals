package com.elementals.water;

import com.elementals.bending.BendingAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * Where a waterbender gets water from. World water and a bucket in the hotbar are free and never used up.
 * The Water Pouch is only used when there is nothing else. See docs/Bending Styles/Water Bending.md "Water sources".
 */
public final class WaterSource {
	public enum Kind {
		WORLD, BUCKET, POUCH
	}

	/** @param from where the water comes from, for the effects */
	public record Found(Kind kind, Vec3 from) {
	}

	private WaterSource() {
	}

	/** How close world water must be: 1-20: 5 blocks, 21-40: 7 blocks, 41-50: 10 blocks. */
	public static int range(int level) {
		if (level <= 20) return 5;
		if (level <= 40) return 7;
		return 10;
	}

	/** Finds a water source, or empty if there is none. {@code pouchUses} is what the pouch must still hold. */
	public static Optional<Found> find(ServerPlayer player, int pouchUses) {
		Optional<Vec3> world = nearestWorldWater(player);
		if (world.isPresent()) return Optional.of(new Found(Kind.WORLD, world.get()));
		if (hasWaterBucket(player)) return Optional.of(new Found(Kind.BUCKET, handPosition(player)));
		if (WaterPouch.uses(player) >= pouchUses) return Optional.of(new Found(Kind.POUCH, player.position().add(0, 0.9, 0)));
		return Optional.empty();
	}

	/**
	 * Where water gathers and where the whip and ball start: a bit below your eyes, in front of you and slightly to
	 * the right, so it doesn't block your view. See docs/Bending Styles/Water Abilities.md "Shared look".
	 */
	public static Vec3 bendingPoint(Player player) {
		return bendingPoint(player, 1);
	}

	/** The bending point at a partial tick (smooth between ticks, for drawing). */
	public static Vec3 bendingPoint(Entity player, float partialTick) {
		double yaw = Math.toRadians(player.getViewYRot(partialTick));
		double fx = -Math.sin(yaw), fz = Math.cos(yaw);
		double rx = -fz, rz = fx; // to the right of the look direction
		return player.getEyePosition(partialTick).add(fx * 0.7 + rx * 0.25, -0.65, fz * 0.7 + rz * 0.25);
	}

	public static Vec3 handPosition(ServerPlayer player) {
		return player.getEyePosition().add(player.getLookAngle().scale(0.6)).add(0, -0.4, 0);
	}

	private static boolean hasWaterBucket(ServerPlayer player) {
		Inventory inv = player.getInventory();
		for (int i = 0; i < Inventory.getSelectionSize(); i++) {
			if (inv.getItem(i).is(Items.WATER_BUCKET)) return true;
		}
		return player.getOffhandItem().is(Items.WATER_BUCKET);
	}

	private static Optional<Vec3> nearestWorldWater(ServerPlayer player) {
		ServerLevel level = player.level();
		BentBlocks bent = BentBlocks.get(level);
		int range = range(BendingAttachments.get(player).level());
		Vec3 eye = player.getEyePosition();
		BlockPos center = BlockPos.containing(eye);
		double bestDist = range * range + 1;
		BlockPos best = null;
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-range, -range, -range), center.offset(range, range, range))) {
			double dist = pos.distToCenterSqr(eye);
			if (dist > range * range || dist >= bestDist) continue;
			if (!level.getFluidState(pos).isSourceOfType(Fluids.WATER) || bent.isBent(pos)) continue;
			bestDist = dist;
			best = pos.immutable();
		}
		return Optional.ofNullable(best).map(Vec3::atCenterOf);
	}
}
