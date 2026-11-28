package com.elementals.item;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/**
 * The Bending Basics book. Right click to read it. The pages are text from the language file,
 * so it only opens a screen on the client. See docs/Items/Bending Basics.md.
 */
public class BendingBasicsItem extends Item {
	/** Set by the client entrypoint. Does nothing on a dedicated server. */
	public static Runnable openScreen = () -> {
	};

	public BendingBasicsItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide()) openScreen.run();
		return InteractionResult.SUCCESS;
	}
}
