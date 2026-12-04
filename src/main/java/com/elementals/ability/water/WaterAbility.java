package com.elementals.ability.water;

import com.elementals.Elementals;
import com.elementals.ability.Ability;
import com.elementals.ability.BendKey;
import com.elementals.ability.PendingCasts;
import com.elementals.bending.BendingAttachments;
import com.elementals.bending.BendingStyle;
import com.elementals.entity.HeldWaterEntity;
import com.elementals.entity.ModEntities;
import com.elementals.entity.SpillWaveEntity;
import com.elementals.water.WaterFxAnchor;
import com.elementals.water.WaterSource;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Base for water abilities. Every water ability needs a water source (see {@link WaterSource}); a held bucket is
 * emptied and the Water Pouch loses uses whenever chi is used. One rule for where the water comes from (see
 * docs/Bending Styles/Water Abilities.md "Where the water comes from"): the first typed key pulls the water to your
 * hands ({@link HeldWaterEntity}), and every attack leaves from your hands when you fire.
 * <p>
 * The wrong-sequence outcomes are shared: backfire hits you, miss is a harmless splash, random direction fires the
 * ability that way, spill sends a slowing wave of water out from you, weak is half strength.
 */
public abstract class WaterAbility extends Ability {
	/** Backfire damage when an ability doesn't define its own (1 heart). */
	protected static final float BACKFIRE_DAMAGE = 2f;
	protected static final float WEAK_STRENGTH = 0.5f;

	/** Without held water (fired in the same tick, or /elementals cast): how fast the water flies from its source. */
	private static final double WATER_SPEED = 20;
	private static final int MIN_TRAVEL_TICKS = 3;
	private static final int MAX_TRAVEL_TICKS = 10;

	/**
	 * Where the attack starts.
	 *
	 * @param at      the point (your hands: the bending point)
	 * @param follows true if it sticks to the bender (their bending point) while the attack plays
	 */
	public record Origin(Vec3 at, boolean follows) {
	}

	private final int pouchUses;
	/** Where the water for the cast that is happening right now comes from, when none was held (set in onChiUsed). */
	private final Map<UUID, Vec3> pulled = new HashMap<>();

	protected WaterAbility(String name, float chiCost, int pouchUses, List<BendKey> sequence, boolean requiresLearning) {
		super(Elementals.id(name), BendingStyle.WATER, chiCost, sequence, requiresLearning);
		this.pouchUses = pouchUses;
	}

	public int pouchUses() {
		return pouchUses;
	}

	/**
	 * Does the ability.
	 *
	 * @param direction unit vector to fire in (the look direction, or a random one)
	 * @param strength  1 normally, {@link #WEAK_STRENGTH} for the weak version (the level is applied by each ability)
	 * @param origin    where the attack starts (your hands)
	 */
	protected abstract void cast(ServerPlayer player, Vec3 direction, float strength, Origin origin);

	@Override
	protected boolean canFire(ServerPlayer player) {
		if (HeldWaterEntity.of(player).isPresent() || WaterSource.find(player, pouchUses).isPresent()) return true;
		player.sendOverlayMessage(Component.translatable("message.elementals.no_water"));
		return false;
	}

	// ---- the held water ----

	/**
	 * The first key of any sequence (the ability isn't known yet): the water is pulled from the nearest source to the
	 * hands. Bigger and faster with the bender level. No chi; a bucket or the pouch is only used when firing.
	 */
	public static void pullToHands(ServerPlayer player) {
		if (HeldWaterEntity.of(player).isPresent()) return;
		WaterSource.find(player, 1).ifPresent(found -> HeldWaterEntity.start(player, found, BendingAttachments.get(player).level()));
	}

	/** The sequence ended without an attack using the held water (burned, or nothing happened): it drops and splashes. */
	public static void dropHeld(ServerPlayer player) {
		HeldWaterEntity.of(player).ifPresent(HeldWaterEntity::drop);
	}

	// ---- where the attack starts ----

	/** What {@link #streamTarget} sticks to while the water is on its way (it follows the bender). */
	protected WaterFxAnchor streamAnchor() {
		return WaterFxAnchor.BENDING_POINT;
	}

	/** Where the water flies to from your hands before the attack: nowhere by default; the Water Wall's wall. */
	protected Vec3 streamTarget(ServerPlayer player) {
		return WaterSource.bendingPoint(player);
	}

	@Override
	protected void onChiUsed(ServerPlayer player) {
		// Held water: its source is used up now (a bucket or the pouch), the water is already here.
		Optional<HeldWaterEntity> held = HeldWaterEntity.of(player);
		if (held.isPresent()) {
			WaterSource.useUp(player, held.get().sourceKind(), pouchUses);
			return;
		}
		Optional<WaterSource.Found> source = WaterSource.find(player, pouchUses);
		if (source.isEmpty()) return;
		WaterSource.useUp(player, source.get().kind(), pouchUses);
		pulled.put(player.getUUID(), source.get().from());
	}

	/**
	 * Runs {@code action} when the water is in your hands: right away when it is held (after the rest of its flight if
	 * it is still on its way), otherwise after a stream from the source. The Water Wall first streams it on to the wall.
	 */
	private void whenWaterReady(ServerPlayer player, boolean attack, Consumer<ServerPlayer> action) {
		Optional<HeldWaterEntity> held = HeldWaterEntity.of(player);
		Vec3 from = pulled.remove(player.getUUID());
		Consumer<ServerPlayer> atHands = p -> {
			if (attack && streamAnchor() == WaterFxAnchor.WALL) {
				// From your hands on to the wall (not for failures: they happen at your hands).
				stream(p, WaterSource.bendingPoint(p), streamTarget(p), WaterFxAnchor.WALL, action);
			} else {
				action.accept(p);
			}
		};
		if (held.isPresent()) {
			int left = held.get().take();
			if (left <= 0) atHands.accept(player);
			else PendingCasts.schedule(player, left, atHands);
		} else if (from == null) {
			atHands.accept(player);
		} else {
			stream(player, from, WaterSource.bendingPoint(player), WaterFxAnchor.BENDING_POINT, atHands);
		}
	}

	private void stream(ServerPlayer player, Vec3 from, Vec3 target, WaterFxAnchor anchor, Consumer<ServerPlayer> action) {
		int ticks = Math.clamp(Math.round(from.distanceTo(target) / WATER_SPEED * 20), MIN_TRAVEL_TICKS, MAX_TRAVEL_TICKS);
		WaterFx.stream(player.level(), from, target, ticks / 20f, player, anchor);
		PendingCasts.schedule(player, ticks, action);
	}

	private static Origin hands(ServerPlayer player) {
		return new Origin(WaterSource.bendingPoint(player), true);
	}

	// Every outcome that used chi waits for the water. The look direction is read when it is ready.

	@Override
	protected final void onSuccess(ServerPlayer player) {
		whenWaterReady(player, true, p -> cast(p, p.getLookAngle(), 1f, hands(p)));
	}

	@Override
	protected final void onWeak(ServerPlayer player) {
		whenWaterReady(player, true, p -> cast(p, p.getLookAngle(), WEAK_STRENGTH, hands(p)));
	}

	@Override
	protected final void onRandomDirection(ServerPlayer player, Vec3 direction) {
		whenWaterReady(player, true, p -> cast(p, direction, 1f, hands(p)));
	}

	@Override
	protected final void onBackfire(ServerPlayer player) {
		whenWaterReady(player, false, this::backfire);
	}

	/** The backfire effect: it hits you. Abilities can change it (Freeze freezes you instead). */
	protected void backfire(ServerPlayer player) {
		ServerLevel level = player.level();
		player.hurtServer(level, player.damageSources().magic(), BACKFIRE_DAMAGE);
		WaterFx.splash(level, player.position().add(0, 1, 0), 30);
	}

	@Override
	protected final void onMiss(ServerPlayer player) {
		whenWaterReady(player, false, p -> {
			Vec3 at = p.getEyePosition().add(p.getLookAngle().scale(2));
			WaterFx.splash(p.level(), at, 15);
		});
	}

	@Override
	protected final void onSpill(ServerPlayer player) {
		whenWaterReady(player, false, p -> {
			ServerLevel level = p.level();
			SpillWaveEntity wave = new SpillWaveEntity(ModEntities.SPILL_WAVE, level);
			wave.setPos(p.getX(), p.getY(), p.getZ());
			level.addFreshEntity(wave);
			level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BUCKET_EMPTY, SoundSource.PLAYERS, 1f, 1f);
		});
	}

	@Override
	protected final void onFizzle(ServerPlayer player) {
		whenWaterReady(player, false, p -> WaterFx.drip(p.level(), WaterSource.bendingPoint(p)));
	}
}
