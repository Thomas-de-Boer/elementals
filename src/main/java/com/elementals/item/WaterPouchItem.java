package com.elementals.item;

import com.elementals.water.BentBlocks;
import com.elementals.water.WaterPouch;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Water Pouch: a water source for waterbending, worn in its own inventory slot. Holds 50 uses.
 * Hold it and right click a water source block to fill it. See docs/Items/Water Pouch.md.
 */
public class WaterPouchItem extends Item {
	private static final int BAR_COLOR = 0x3F76E4;

	public WaterPouchItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (WaterPouch.uses(stack) >= WaterPouch.MAX_USES) return InteractionResult.PASS;

		BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
		if (hit.getType() != HitResult.Type.BLOCK) return InteractionResult.PASS;
		BlockPos pos = hit.getBlockPos();
		if (!level.getFluidState(pos).isSourceOfType(Fluids.WATER)) return InteractionResult.PASS;

		if (level instanceof ServerLevel server) {
			if (BentBlocks.get(server).isBent(pos)) return InteractionResult.PASS; // only world water
			stack.set(ModComponents.POUCH_USES, WaterPouch.MAX_USES);
		}
		level.playSound(player, player.getX(), player.getY(), player.getZ(), SoundEvents.BUCKET_FILL, SoundSource.PLAYERS, 1f, 1f);
		return InteractionResult.SUCCESS;
	}

	@Override
	public boolean isBarVisible(ItemStack stack) {
		return true;
	}

	@Override
	public int getBarWidth(ItemStack stack) {
		return Mth.clamp(Math.round(13f * WaterPouch.uses(stack) / WaterPouch.MAX_USES), 0, 13);
	}

	@Override
	public int getBarColor(ItemStack stack) {
		return BAR_COLOR;
	}
}
