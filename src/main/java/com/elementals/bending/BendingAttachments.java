package com.elementals.bending;

import com.elementals.Elementals;
import com.elementals.chi.ChiData;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.world.entity.player.Player;

/** Data attachments on the player. Saved, kept on death, and synced only to the player themselves. */
public final class BendingAttachments {
	public static final AttachmentType<BendingData> BENDING = AttachmentRegistry.create(Elementals.id("bending"), b -> b
			.initializer(() -> BendingData.DEFAULT)
			.persistent(BendingData.CODEC)
			.copyOnDeath()
			.syncWith(BendingData.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

	public static final AttachmentType<ChiData> CHI = AttachmentRegistry.create(Elementals.id("chi"), b -> b
			.initializer(() -> ChiData.FULL)
			.persistent(ChiData.CODEC)
			.copyOnDeath()
			.syncWith(ChiData.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

	private BendingAttachments() {
	}

	public static void init() {
		// Loads the class so the attachments are registered.
	}

	public static BendingData get(Player player) {
		BendingData data = player.getAttached(BENDING);
		return data != null ? data : BendingData.DEFAULT;
	}

	public static void set(Player player, BendingData data) {
		player.setAttached(BENDING, data);
	}
}
