package com.elementals.network;

import com.elementals.Elementals;
import com.elementals.ability.Ability;
import com.elementals.ability.BendKey;
import com.elementals.item.SkillBookItem;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import com.elementals.ability.SequenceInput;
import com.elementals.bending.BendingAttachments;
import com.elementals.bending.BendingData;
import com.elementals.bending.BendingStyle;
import com.elementals.chi.Chi;
import com.elementals.item.ModItems;
import com.elementals.entity.WaterWallEntity;
import com.elementals.water.WaterFxKind;
import com.elementals.earth.EarthFxKind;
import com.elementals.air.AirFxKind;
import com.elementals.fire.FireFxKind;
import com.elementals.water.WaterFxAnchor;
import net.minecraft.world.phys.Vec3;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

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

	/** Server -> client: the typed sequence was burned (timeout, damage, death). */
	public record SequenceBurned(SequenceInput.BurnReason reason) implements CustomPacketPayload {
		public static final Type<SequenceBurned> TYPE = new Type<>(Elementals.id("sequence_burned"));
		public static final StreamCodec<ByteBuf, SequenceBurned> CODEC = ByteBufCodecs
				.idMapper(i -> SequenceInput.BurnReason.values()[i], SequenceInput.BurnReason::ordinal)
				.map(SequenceBurned::new, SequenceBurned::reason);

		@Override
		public Type<SequenceBurned> type() {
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

	/** Client -> server: a bending key was pressed. */
	public record PressBendKey(BendKey key) implements CustomPacketPayload {
		public static final Type<PressBendKey> TYPE = new Type<>(Elementals.id("press_bend_key"));
		public static final StreamCodec<ByteBuf, PressBendKey> CODEC = BendKey.STREAM_CODEC.map(PressBendKey::new, PressBendKey::key);

		@Override
		public Type<PressBendKey> type() {
			return TYPE;
		}
	}

	/** Client -> server: left click, fire the typed sequence. */
	public record FireAbility() implements CustomPacketPayload {
		public static final FireAbility INSTANCE = new FireAbility();
		public static final Type<FireAbility> TYPE = new Type<>(Elementals.id("fire_ability"));
		public static final StreamCodec<ByteBuf, FireAbility> CODEC = StreamCodec.unit(INSTANCE);

		@Override
		public Type<FireAbility> type() {
			return TYPE;
		}
	}

	/** Client -> server: the client burned the sequence (a screen was opened, e.g. Escape). */
	public record BurnSequence() implements CustomPacketPayload {
		public static final BurnSequence INSTANCE = new BurnSequence();
		public static final Type<BurnSequence> TYPE = new Type<>(Elementals.id("burn_sequence"));
		public static final StreamCodec<ByteBuf, BurnSequence> CODEC = StreamCodec.unit(INSTANCE);

		@Override
		public Type<BurnSequence> type() {
			return TYPE;
		}
	}

	/** Client -> server: the last page of a skill book was opened. See docs/Items/Skill Books.md. */
	public record ReadSkillBook(Identifier ability) implements CustomPacketPayload {
		public static final Type<ReadSkillBook> TYPE = new Type<>(Elementals.id("read_skill_book"));
		public static final StreamCodec<ByteBuf, ReadSkillBook> CODEC = Identifier.STREAM_CODEC.map(ReadSkillBook::new, ReadSkillBook::ability);

		@Override
		public Type<ReadSkillBook> type() {
			return TYPE;
		}
	}

	/** Server -> client: play a short bent-water effect. See docs/Tech/Water Rendering.md. */
	/** {@code follow}: entity id of the bender the effect sticks to ({@code anchor}), or -1. */
	public record PlayWaterFx(WaterFxKind kind, Vec3 from, Vec3 to, float extra, int follow, WaterFxAnchor anchor) implements CustomPacketPayload {
		public static final Type<PlayWaterFx> TYPE = new Type<>(Elementals.id("play_water_fx"));
		public static final StreamCodec<ByteBuf, PlayWaterFx> CODEC = StreamCodec.composite(
				ByteBufCodecs.idMapper(i -> WaterFxKind.values()[i], WaterFxKind::ordinal), PlayWaterFx::kind,
				Vec3.STREAM_CODEC, PlayWaterFx::from,
				Vec3.STREAM_CODEC, PlayWaterFx::to,
				ByteBufCodecs.FLOAT, PlayWaterFx::extra,
				ByteBufCodecs.VAR_INT, PlayWaterFx::follow,
				ByteBufCodecs.idMapper(i -> WaterFxAnchor.values()[i], WaterFxAnchor::ordinal), PlayWaterFx::anchor,
				PlayWaterFx::new);

		@Override
		public Type<PlayWaterFx> type() {
			return TYPE;
		}
	}

	/**
	 * Server -> client: play a short earth effect, drawn as rock cubes with the texture of block state {@code block}
	 * (a {@code Block.getId} id). {@code follow}: entity id of the bender a GATHER flies to (their bending point), or -1.
	 */
	public record PlayEarthFx(EarthFxKind kind, Vec3 from, Vec3 to, float extra, int block, int follow) implements CustomPacketPayload {
		public static final Type<PlayEarthFx> TYPE = new Type<>(Elementals.id("play_earth_fx"));
		public static final StreamCodec<ByteBuf, PlayEarthFx> CODEC = StreamCodec.composite(
				ByteBufCodecs.idMapper(i -> EarthFxKind.values()[i], EarthFxKind::ordinal), PlayEarthFx::kind,
				Vec3.STREAM_CODEC, PlayEarthFx::from,
				Vec3.STREAM_CODEC, PlayEarthFx::to,
				ByteBufCodecs.FLOAT, PlayEarthFx::extra,
				ByteBufCodecs.VAR_INT, PlayEarthFx::block,
				ByteBufCodecs.VAR_INT, PlayEarthFx::follow,
				PlayEarthFx::new);

		@Override
		public Type<PlayEarthFx> type() {
			return TYPE;
		}
	}

	/** Server -> client: play a short air effect (voxel wisps). See docs/Bending Styles/Air Abilities.md "Shared look". */
	/** {@code a}, {@code b}: entity ids an effect follows (-1 for none), see {@link AirFxKind}. */
	public record PlayAirFx(AirFxKind kind, Vec3 from, Vec3 to, float extra, int a, int b) implements CustomPacketPayload {
		public static final Type<PlayAirFx> TYPE = new Type<>(Elementals.id("play_air_fx"));
		public static final StreamCodec<ByteBuf, PlayAirFx> CODEC = StreamCodec.composite(
				ByteBufCodecs.idMapper(i -> AirFxKind.values()[i], AirFxKind::ordinal), PlayAirFx::kind,
				Vec3.STREAM_CODEC, PlayAirFx::from,
				Vec3.STREAM_CODEC, PlayAirFx::to,
				ByteBufCodecs.FLOAT, PlayAirFx::extra,
				ByteBufCodecs.VAR_INT, PlayAirFx::a,
				ByteBufCodecs.VAR_INT, PlayAirFx::b,
				PlayAirFx::new);

		@Override
		public Type<PlayAirFx> type() {
			return TYPE;
		}
	}

	/** Server -> client: play a short fire effect (fire voxels). {@code a}: an entity it follows, or -1. */
	public record PlayFireFx(FireFxKind kind, Vec3 from, Vec3 to, float extra, int a) implements CustomPacketPayload {
		public static final Type<PlayFireFx> TYPE = new Type<>(Elementals.id("play_fire_fx"));
		public static final StreamCodec<ByteBuf, PlayFireFx> CODEC = StreamCodec.composite(
				ByteBufCodecs.idMapper(i -> FireFxKind.values()[i], FireFxKind::ordinal), PlayFireFx::kind,
				Vec3.STREAM_CODEC, PlayFireFx::from,
				Vec3.STREAM_CODEC, PlayFireFx::to,
				ByteBufCodecs.FLOAT, PlayFireFx::extra,
				ByteBufCodecs.VAR_INT, PlayFireFx::a,
				PlayFireFx::new);

		@Override
		public Type<PlayFireFx> type() {
			return TYPE;
		}
	}

	/** Server -> client: how many Fire Daggers darts you have (for the HUD). */
	public record DaggerAmmo(int count) implements CustomPacketPayload {
		public static final Type<DaggerAmmo> TYPE = new Type<>(Elementals.id("dagger_ammo"));
		public static final StreamCodec<ByteBuf, DaggerAmmo> CODEC = ByteBufCodecs.VAR_INT.map(DaggerAmmo::new, DaggerAmmo::count);

		@Override
		public Type<DaggerAmmo> type() {
			return TYPE;
		}
	}

	/** Client -> server: left click with nothing typed while having Fire Daggers darts: throw one. */
	public record ThrowDagger() implements CustomPacketPayload {
		public static final ThrowDagger INSTANCE = new ThrowDagger();
		public static final Type<ThrowDagger> TYPE = new Type<>(Elementals.id("throw_dagger"));
		public static final StreamCodec<ByteBuf, ThrowDagger> CODEC = StreamCodec.unit(INSTANCE);

		@Override
		public Type<ThrowDagger> type() {
			return TYPE;
		}
	}

	/** Client -> server: left click was let go after firing. Ends held abilities (the Water Wall). */
	public record ReleaseFire() implements CustomPacketPayload {
		public static final ReleaseFire INSTANCE = new ReleaseFire();
		public static final Type<ReleaseFire> TYPE = new Type<>(Elementals.id("release_fire"));
		public static final StreamCodec<ByteBuf, ReleaseFire> CODEC = StreamCodec.unit(INSTANCE);

		@Override
		public Type<ReleaseFire> type() {
			return TYPE;
		}
	}

	/**
	 * Client -> server: right click while having a Water Wall: freeze it into an Ice Wall, or call the ice back.
	 * {@code holding}: left click is held right now, so a called-back wall is caught when it arrives.
	 */
	public record ToggleIce(boolean holding) implements CustomPacketPayload {
		public static final Type<ToggleIce> TYPE = new Type<>(Elementals.id("toggle_ice"));
		public static final StreamCodec<ByteBuf, ToggleIce> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, ToggleIce::holding, ToggleIce::new);

		@Override
		public Type<ToggleIce> type() {
			return TYPE;
		}
	}

	/** Server -> client: earth landing nearby shakes your camera ({@code strength} 0 to 1). */
	public record EarthShake(float strength) implements CustomPacketPayload {
		public static final Type<EarthShake> TYPE = new Type<>(Elementals.id("earth_shake"));
		public static final StreamCodec<ByteBuf, EarthShake> CODEC = ByteBufCodecs.FLOAT.map(EarthShake::new, EarthShake::strength);

		@Override
		public Type<EarthShake> type() {
			return TYPE;
		}
	}

	/** Client -> server: left click is held to catch a wall flying back (ends with {@link ReleaseFire}). */
	public record CatchWall() implements CustomPacketPayload {
		public static final CatchWall INSTANCE = new CatchWall();
		public static final Type<CatchWall> TYPE = new Type<>(Elementals.id("catch_wall"));
		public static final StreamCodec<ByteBuf, CatchWall> CODEC = StreamCodec.unit(INSTANCE);

		@Override
		public Type<CatchWall> type() {
			return TYPE;
		}
	}

	/** Client -> server: space while gliding with the Glider Staff: a boost. See docs/Items/Glider Staff.md. */
	public record GliderBoost() implements CustomPacketPayload {
		public static final GliderBoost INSTANCE = new GliderBoost();
		public static final Type<GliderBoost> TYPE = new Type<>(Elementals.id("glider_boost"));
		public static final StreamCodec<ByteBuf, GliderBoost> CODEC = StreamCodec.unit(INSTANCE);

		@Override
		public Type<GliderBoost> type() {
			return TYPE;
		}
	}

	/** Client -> server: left click with the Glider Staff (hitting something or not): the air hit in front. */
	public record StaffSwing() implements CustomPacketPayload {
		public static final StaffSwing INSTANCE = new StaffSwing();
		public static final Type<StaffSwing> TYPE = new Type<>(Elementals.id("staff_swing"));
		public static final StreamCodec<ByteBuf, StaffSwing> CODEC = StreamCodec.unit(INSTANCE);

		@Override
		public Type<StaffSwing> type() {
			return TYPE;
		}
	}

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(OpenStylePicker.TYPE, OpenStylePicker.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SequenceBurned.TYPE, SequenceBurned.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(PlayWaterFx.TYPE, PlayWaterFx.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(PlayEarthFx.TYPE, PlayEarthFx.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(EarthShake.TYPE, EarthShake.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(PlayAirFx.TYPE, PlayAirFx.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(PlayFireFx.TYPE, PlayFireFx.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(DaggerAmmo.TYPE, DaggerAmmo.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ThrowDagger.TYPE, ThrowDagger.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ChooseStyle.TYPE, ChooseStyle.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(PressBendKey.TYPE, PressBendKey.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(FireAbility.TYPE, FireAbility.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(BurnSequence.TYPE, BurnSequence.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ReadSkillBook.TYPE, ReadSkillBook.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ReleaseFire.TYPE, ReleaseFire.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ToggleIce.TYPE, ToggleIce.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(CatchWall.TYPE, CatchWall.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(GliderBoost.TYPE, GliderBoost.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(StaffSwing.TYPE, StaffSwing.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(ChooseStyle.TYPE, (payload, context) -> chooseFirstStyle(context.player(), payload.style()));
		ServerPlayNetworking.registerGlobalReceiver(PressBendKey.TYPE, (payload, context) -> SequenceInput.press(context.player(), payload.key()));
		ServerPlayNetworking.registerGlobalReceiver(FireAbility.TYPE, (payload, context) -> {
			WaterWallEntity.startHolding(context.player());
			SequenceInput.fire(context.player());
		});
		ServerPlayNetworking.registerGlobalReceiver(BurnSequence.TYPE, (payload, context) ->
				SequenceInput.burn(context.player(), SequenceInput.BurnReason.CLIENT));
		ServerPlayNetworking.registerGlobalReceiver(ReadSkillBook.TYPE, (payload, context) -> learnFromBook(context.player(), payload.ability()));
		ServerPlayNetworking.registerGlobalReceiver(ReleaseFire.TYPE, (payload, context) -> WaterWallEntity.stopHolding(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(ToggleIce.TYPE, (payload, context) -> {
			if (payload.holding()) WaterWallEntity.startHolding(context.player());
			WaterWallEntity.toggleIce(context.player());
		});
		ServerPlayNetworking.registerGlobalReceiver(CatchWall.TYPE, (payload, context) -> WaterWallEntity.startHolding(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(GliderBoost.TYPE, (payload, context) -> com.elementals.item.GliderStaffItem.boost(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(ThrowDagger.TYPE, (payload, context) -> com.elementals.fire.FireDaggers.throwDart(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(StaffSwing.TYPE, (payload, context) -> com.elementals.item.GliderStaffItem.swing(context.player()));

		// First join: a player without a style must choose one.
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> openPickerIfNeeded(handler.getPlayer()));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> WaterWallEntity.stopHolding(handler.getPlayer()));
	}

	public static void openPickerIfNeeded(ServerPlayer player) {
		if (BendingAttachments.get(player).style().isEmpty() && ServerPlayNetworking.canSend(player, OpenStylePicker.TYPE)) {
			ServerPlayNetworking.send(player, OpenStylePicker.INSTANCE);
		}
	}

	/**
	 * The player opened the last page of a skill book. Only works while holding that book, and only for the
	 * book's style. The book is not used up.
	 */
	private static void learnFromBook(ServerPlayer player, Identifier abilityId) {
		Ability ability = null;
		for (InteractionHand hand : InteractionHand.values()) {
			if (player.getItemInHand(hand).getItem() instanceof SkillBookItem book && book.ability().id().equals(abilityId)) {
				ability = book.ability();
			}
		}
		if (ability == null) return;

		BendingData data = BendingAttachments.get(player);
		if (data.style().isEmpty() || data.style().get() != ability.style()) {
			player.sendOverlayMessage(Component.translatable("message.elementals.book_wrong_style", ability.style().displayName()));
			return;
		}
		if (data.learnedSkills().contains(ability.id())) return;
		BendingAttachments.set(player, data.withLearnedSkill(ability.id(), true));
		player.sendOverlayMessage(Component.translatable("message.elementals.learned", ability.displayName()));
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6f, 1.2f);
	}

	/** Only for the first style. Switching styles after mastery is a later feature. */
	private static void chooseFirstStyle(ServerPlayer player, BendingStyle style) {
		BendingData data = BendingAttachments.get(player);
		if (data.style().isPresent()) return;
		BendingAttachments.set(player, data.withStyle(Optional.of(style)));
		Chi.fill(player);
		ModItems.giveBendingBasicsOnce(player);
		if (style == BendingStyle.AIR) com.elementals.item.GliderStaffItem.giveIfMissing(player);
	}
}
