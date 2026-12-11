package com.elementals.water;

import com.elementals.bending.BendingAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * Where a waterbender gets water from. World water is free and never used up. A water bucket only counts when held
 * (main or off hand) and is emptied by the cast. The Water Pouch, worn on the hip, is only used when there is nothing else. See docs/Bending Styles/Water Bending.md "Water sources".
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
		// Raised by 2 blocks (2026-12-11, water buff; was 5 / 7 / 10).
		if (level <= 20) return 7;
		if (level <= 40) return 9;
		return 12;
	}

	/** Finds a water source, or empty if there is none. {@code pouchUses} is what the pouch must still hold. */
	public static Optional<Found> find(ServerPlayer player, int pouchUses) {
		Optional<Vec3> world = nearestWorldWater(player);
		if (world.isPresent()) return Optional.of(new Found(Kind.WORLD, world.get()));
		InteractionHand hand = bucketHand(player);
		if (hand != null) return Optional.of(new Found(Kind.BUCKET, handPosition(player, hand)));
		if (WaterPouch.uses(player) >= pouchUses) return Optional.of(new Found(Kind.POUCH, pouchPosition(player, 1)));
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

	/** Where a held item is: in front of you, low, to the side of that hand. */
	public static Vec3 handPosition(ServerPlayer player, InteractionHand hand) {
		boolean right = (hand == InteractionHand.MAIN_HAND) == (player.getMainArm() == HumanoidArm.RIGHT);
		double yaw = Math.toRadians(player.getYRot());
		double rx = -Math.cos(yaw), rz = -Math.sin(yaw);
		double side = right ? 0.35 : -0.35;
		return player.getEyePosition().add(player.getLookAngle().scale(0.5)).add(rx * side, -0.55, rz * side);
	}

	/** The hand holding a water bucket (main first), or null. Only a held bucket counts. */
	public static InteractionHand bucketHand(Player player) {
		if (player.getMainHandItem().is(Items.WATER_BUCKET)) return InteractionHand.MAIN_HAND;
		if (player.getOffhandItem().is(Items.WATER_BUCKET)) return InteractionHand.OFF_HAND;
		return null;
	}

	/** Where the worn pouch hangs: on the right hip, turning with the body. Used for the water flying out of it and for drawing it. */
	public static Vec3 pouchPosition(LivingEntity player, float partialTick) {
		double yaw = Math.toRadians(Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot));
		double fx = -Math.sin(yaw), fz = Math.cos(yaw);
		double rx = -fz, rz = fx;
		return player.getPosition(partialTick).add(rx * 0.3 + fx * 0.02, 0.78, rz * 0.3 + fz * 0.02);
	}

	/** Uses up what a cast took: a held bucket becomes an empty bucket, the pouch loses uses. World water stays. */
	public static void useUp(ServerPlayer player, Kind kind, int pouchUses) {
		switch (kind) {
			case BUCKET -> {
				InteractionHand hand = bucketHand(player);
				if (hand != null && !player.getAbilities().instabuild) player.setItemInHand(hand, new ItemStack(Items.BUCKET));
			}
			case POUCH -> WaterPouch.use(player, pouchUses);
			case WORLD -> {
			}
		}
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
