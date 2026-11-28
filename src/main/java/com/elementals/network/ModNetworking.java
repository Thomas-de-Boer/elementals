package com.elementals.network;

import com.elementals.Elementals;
import com.elementals.ability.AbilityHandler;
import com.elementals.ability.BendKey;
import com.elementals.bending.BendingAttachments;
import com.elementals.bending.BendingData;
import com.elementals.bending.BendingStyle;
import com.elementals.chi.Chi;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Optional;

/** Client <-> server messages. All game logic stays on the server. */
public final class ModNetworking {
	private ModNetworking() {
	}

	/** Server -> client: open the first-join style picker. */
	public record OpenStylePicker() implements CustomPacketPayload {
		public static final OpenStylePicker INSTANCE = new OpenStylePicker();
		public static final Type<OpenStylePicker> TYPE = new Type<>(Elementals.id("open_style_picker"));
		public static final StreamCodec<ByteBuf, OpenStylePicker> CODEC = StreamCodec.unit(INSTANCE);

		@Override
		public Type<OpenStylePicker> type() {
			return TYPE;
		}
	}

	/** Client -> server: the style chosen on the first-join screen. */
	public record ChooseStyle(BendingStyle style) implements CustomPacketPayload {
		public static final Type<ChooseStyle> TYPE = new Type<>(Elementals.id("choose_style"));
		public static final StreamCodec<ByteBuf, ChooseStyle> CODEC =
				BendingStyle.STREAM_CODEC.map(ChooseStyle::new, ChooseStyle::style);

		@Override
		public Type<ChooseStyle> type() {
			return TYPE;
		}
	}

	/** Client -> server: the selected ability and the key sequence that was entered. */
	public record PerformAbility(Identifier ability, List<BendKey> keys) implements CustomPacketPayload {
		public static final Type<PerformAbility> TYPE = new Type<>(Elementals.id("perform_ability"));
		public static final StreamCodec<RegistryFriendlyByteBuf, PerformAbility> CODEC = StreamCodec.composite(
				Identifier.STREAM_CODEC, PerformAbility::ability,
				BendKey.STREAM_CODEC.apply(ByteBufCodecs.list(com.elementals.ability.Ability.MAX_SEQUENCE_LENGTH)), PerformAbility::keys,
				PerformAbility::new);

		@Override
		public Type<PerformAbility> type() {
			return TYPE;
		}
	}

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(OpenStylePicker.TYPE, OpenStylePicker.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ChooseStyle.TYPE, ChooseStyle.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(PerformAbility.TYPE, PerformAbility.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(ChooseStyle.TYPE, (payload, context) -> chooseFirstStyle(context.player(), payload.style()));
		ServerPlayNetworking.registerGlobalReceiver(PerformAbility.TYPE, (payload, context) ->
				AbilityHandler.perform(context.player(), payload.ability(), payload.keys()));

		// First join: a player without a style must choose one.
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> openPickerIfNeeded(handler.getPlayer()));
	}

	public static void openPickerIfNeeded(ServerPlayer player) {
		if (BendingAttachments.get(player).style().isEmpty() && ServerPlayNetworking.canSend(player, OpenStylePicker.TYPE)) {
			ServerPlayNetworking.send(player, OpenStylePicker.INSTANCE);
		}
	}

	/** Only for the first style. Switching styles after mastery is a later feature. */
	private static void chooseFirstStyle(ServerPlayer player, BendingStyle style) {
		BendingData data = BendingAttachments.get(player);
		if (data.style().isPresent()) return;
		BendingAttachments.set(player, data.withStyle(Optional.of(style)));
		Chi.fill(player);
	}
}
