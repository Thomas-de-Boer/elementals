package com.elementals.water;

import com.elementals.Elementals;
import com.elementals.item.ModComponents;
import com.elementals.item.ModItems;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import com.mojang.serialization.Codec;
import net.minecraft.network.codec.ByteBufCodecs;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * The Water Pouch worn in its own inventory slot. The worn pouch is saved on the player (server side);
 * the inventory screen shows it through {@link PouchContainer}. See docs/Items/Water Pouch.md.
 */
public final class WaterPouch {
	public static final int MAX_USES = 75; // was 50 (water buff 2026-12-11)

	/** The worn pouch. Not synced: the inventory menu sends the slot to the client like any other slot. */
	public static final AttachmentType<ItemStack> WORN = AttachmentRegistry.create(Elementals.id("worn_pouch"), b -> b
			.initializer(() -> ItemStack.EMPTY)
			.persistent(ItemStack.OPTIONAL_CODEC));

	/** Whether a pouch is worn, synced to everyone nearby so it can be drawn on the hip. Set on the server with {@link #setWorn}. */
	public static final AttachmentType<Boolean> SHOWN = AttachmentRegistry.create(Elementals.id("pouch_shown"), b -> b
			.initializer(() -> false)
			.persistent(Codec.BOOL)
			.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	private WaterPouch() {
	}

	public static void init() {
		// Dropped on death, unless keepInventory is on.
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (!(entity instanceof ServerPlayer player)) return;
			if (player.level().getGameRules().get(GameRules.KEEP_INVENTORY)) return;
			ItemStack worn = worn(player);
			if (worn.isEmpty()) return;
			setWorn(player, ItemStack.EMPTY);
			player.drop(worn, false, Prediction.SERVER_ONLY);
		});
		ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) -> setWorn(newPlayer, worn(oldPlayer)));
		// Older saves don't have the shown flag yet.
		net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> setWorn(handler.getPlayer(), worn(handler.getPlayer())));
	}

	/** True if this player wears a pouch (also known for other players, for drawing it). */
	public static boolean shown(Player player) {
		return Boolean.TRUE.equals(player.getAttached(SHOWN));
	}

	public static ItemStack worn(Player player) {
		ItemStack stack = player.getAttached(WORN);
		return stack != null ? stack : ItemStack.EMPTY;
	}

	public static void setWorn(Player player, ItemStack stack) {
		player.setAttached(WORN, stack.isEmpty() ? ItemStack.EMPTY : stack);
		if (!player.level().isClientSide()) player.setAttached(SHOWN, stack.is(ModItems.WATER_POUCH));
	}

	public static int uses(ItemStack stack) {
		return stack.is(ModItems.WATER_POUCH) ? stack.getOrDefault(ModComponents.POUCH_USES, 0) : 0;
	}

	/** Uses left in the worn pouch, 0 if none is worn. */
	public static int uses(Player player) {
		return uses(worn(player));
	}

	/** Debug (/elementals water): fills the worn pouch, putting one on if none is worn. */
	public static void fill(ServerPlayer player) {
		ItemStack stack = worn(player).is(ModItems.WATER_POUCH) ? worn(player).copy() : new ItemStack(ModItems.WATER_POUCH);
		stack.set(ModComponents.POUCH_USES, MAX_USES);
		setWorn(player, stack);
		player.inventoryMenu.broadcastChanges();
	}

	/** Takes uses from the worn pouch. */
	public static void use(ServerPlayer player, int amount) {
		ItemStack stack = worn(player).copy();
		if (!stack.is(ModItems.WATER_POUCH)) return;
		stack.set(ModComponents.POUCH_USES, Math.max(0, uses(stack) - amount));
		setWorn(player, stack);
		player.inventoryMenu.broadcastChanges();
	}

}
