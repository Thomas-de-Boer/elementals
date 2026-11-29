package com.elementals.ability.water;

import com.elementals.Elementals;
import com.elementals.ability.Ability;
import com.elementals.ability.BendKey;
import com.elementals.ability.PendingCasts;
import com.elementals.bending.BendingStyle;
import com.elementals.entity.ModEntities;
import com.elementals.entity.SpillWaveEntity;
import com.elementals.water.WaterPouch;
import com.elementals.water.WaterSource;
import com.elementals.water.WaterFxAnchor;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.Optional;

/**
 * Base for water abilities. Every water ability needs a water source (see {@link WaterSource}); the Water Pouch
 * loses uses whenever chi is used. The wrong-sequence outcomes are shared:
 * backfire hits you, miss is a harmless splash, random direction fires the ability that way,
 * spill sends a slowing wave of water out from you, weak is half strength.
 * See docs/Bending Styles/Water Abilities.md.
 */
public abstract class WaterAbility extends Ability {
	/** Backfire damage when an ability doesn't define its own (1 heart). */
	protected static final float BACKFIRE_DAMAGE = 2f;
	protected static final float WEAK_STRENGTH = 0.5f;

	/** How fast the water flies from its source, in blocks per second, and the travel time limits in ticks. */
	private static final double WATER_SPEED = 20;
	private static final int MIN_TRAVEL_TICKS = 3;
	private static final int MAX_TRAVEL_TICKS = 10;

	private final int pouchUses;
	/** Where the water for the cast that is happening right now comes from (set in onChiUsed). */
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
	 * @param strength  1 normally, {@link #WEAK_STRENGTH} for the weak version
	 */
	protected abstract void cast(ServerPlayer player, Vec3 direction, float strength);

	@Override
	protected boolean canFire(ServerPlayer player) {
		if (WaterSource.find(player, pouchUses).isPresent()) return true;
		player.sendOverlayMessage(Component.translatable("message.elementals.no_water"));
		return false;
	}

	/** What {@link #streamTarget} sticks to while the water is on its way (it follows the bender). */
	protected WaterFxAnchor streamAnchor() {
		return WaterFxAnchor.BENDING_POINT;
	}

	/**
	 * Where the water from the source flies to on a successful (or weak, or random direction) cast.
	 * Default: to you, at the bending point below your view. The Water Wall sends it straight to the wall.
	 */
	protected Vec3 streamTarget(ServerPlayer player) {
		return WaterSource.bendingPoint(player);
	}

	@Override
	protected void onChiUsed(ServerPlayer player) {
		Optional<WaterSource.Found> source = WaterSource.find(player, pouchUses);
		if (source.isEmpty()) return;
		if (source.get().kind() == WaterSource.Kind.POUCH) WaterPouch.use(player, pouchUses);
		pulled.put(player.getUUID(), source.get().from());
	}

	/**
	 * Sends the water from its source (found in {@link #onChiUsed}) to {@code target} and runs {@code action}
	 * when it arrives. See docs/Bending Styles/Water Abilities.md "Shared look".
	 */
	private void whenWaterArrives(ServerPlayer player, Vec3 target, WaterFxAnchor anchor, Consumer<ServerPlayer> action) {
		Vec3 from = pulled.remove(player.getUUID());
		if (from == null) {
			action.accept(player);
			return;
		}
		int ticks = Math.clamp(Math.round(from.distanceTo(target) / WATER_SPEED * 20), MIN_TRAVEL_TICKS, MAX_TRAVEL_TICKS);
		WaterFx.stream(player.level(), from, target, ticks / 20f, player, anchor);
		PendingCasts.schedule(player, ticks, action);
	}

	private void toYouThen(ServerPlayer player, Consumer<ServerPlayer> action) {
		whenWaterArrives(player, WaterSource.bendingPoint(player), WaterFxAnchor.BENDING_POINT, action);
	}

	// Every outcome that used chi waits for the water. The look direction is read when the water arrives.

	@Override
	protected final void onSuccess(ServerPlayer player) {
		whenWaterArrives(player, streamTarget(player), streamAnchor(), p -> cast(p, p.getLookAngle(), 1f));
	}

	@Override
	protected final void onWeak(ServerPlayer player) {
		whenWaterArrives(player, streamTarget(player), streamAnchor(), p -> cast(p, p.getLookAngle(), WEAK_STRENGTH));
	}

	@Override
	protected final void onRandomDirection(ServerPlayer player, Vec3 direction) {
		whenWaterArrives(player, streamTarget(player), streamAnchor(), p -> cast(p, direction, 1f));
	}

	@Override
	protected final void onBackfire(ServerPlayer player) {
		toYouThen(player, this::backfire);
	}

	/** The backfire effect: it hits you. Abilities can change it (Freeze freezes you instead). */
	protected void backfire(ServerPlayer player) {
		ServerLevel level = player.level();
		player.hurtServer(level, player.damageSources().magic(), BACKFIRE_DAMAGE);
		WaterFx.splash(level, player.position().add(0, 1, 0), 30);
	}

	@Override
	protected final void onMiss(ServerPlayer player) {
		toYouThen(player, p -> {
			Vec3 at = p.getEyePosition().add(p.getLookAngle().scale(2));
			WaterFx.splash(p.level(), at, 15);
		});
	}

	@Override
	protected final void onSpill(ServerPlayer player) {
		toYouThen(player, p -> {
			ServerLevel level = p.level();
			SpillWaveEntity wave = new SpillWaveEntity(ModEntities.SPILL_WAVE, level);
			wave.setPos(p.getX(), p.getY(), p.getZ());
			level.addFreshEntity(wave);
			level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BUCKET_EMPTY, SoundSource.PLAYERS, 1f, 1f);
		});
	}

	@Override
	protected final void onFizzle(ServerPlayer player) {
		toYouThen(player, p -> WaterFx.drip(p.level(), WaterSource.bendingPoint(p)));
	}
}
