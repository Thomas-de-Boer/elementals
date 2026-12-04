package com.elementals.ability.water;

import com.elementals.Elementals;
import com.elementals.ability.Ability;
import com.elementals.ability.BendKey;
import com.elementals.ability.PendingCasts;
import com.elementals.bending.AbilityLevels;
import com.elementals.bending.BendingStyle;
import com.elementals.entity.ModEntities;
import com.elementals.entity.SpillWaveEntity;
import com.elementals.entity.WaterOrbitEntity;
import com.elementals.water.WaterFxAnchor;
import com.elementals.water.WaterFxKind;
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
 * emptied and the Water Pouch loses uses whenever chi is used. Where the attack comes from depends on the player's
 * level in the ability (see docs/Bending Styles/Water Abilities.md "Where the water comes from"):
 * <ul>
 *     <li>below 25: 50/50 via you (source, then you, then the attack) or straight from the source;</li>
 *     <li>25 to 30: a growing chance the water circles you, picked up on the first typed key ({@link WaterOrbitEntity});</li>
 *     <li>from 30: it always circles you.</li>
 * </ul>
 * The wrong-sequence outcomes are shared: backfire hits you, miss is a harmless splash, random direction fires the
 * ability that way, spill sends a slowing wave of water out from you, weak is half strength.
 */
public abstract class WaterAbility extends Ability {
	/** Backfire damage when an ability doesn't define its own (1 heart). */
	protected static final float BACKFIRE_DAMAGE = 2f;
	protected static final float WEAK_STRENGTH = 0.5f;

	/** How fast the water flies from its source, in blocks per second, and the travel time limits in ticks. */
	private static final double WATER_SPEED = 20;
	private static final int MIN_TRAVEL_TICKS = 3;
	private static final int MAX_TRAVEL_TICKS = 10;
	/** Straight from the source: the water rises out of it for this long first. */
	private static final int RISE_TICKS = 4;

	/** Where an attack comes from. */
	public enum Route {
		/** From the source to you, then the attack starts from you. */
		VIA_YOU,
		/** The attack starts at the source. */
		DIRECT,
		/** The attack comes out of the water circling you. */
		ORBIT
	}

	/**
	 * Where the attack starts.
	 *
	 * @param at      the point
	 * @param route   how the water got there
	 * @param follows true if it sticks to the bender (their bending point) while the attack plays
	 */
	public record Origin(Vec3 at, Route route, boolean follows) {
	}

	/** Tests only: always use this route (null = the normal choice). */
	public static Route forcedRoute;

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
	 * @param strength  1 normally, {@link #WEAK_STRENGTH} for the weak version (the level is applied by each ability)
	 * @param origin    where the attack starts (the bending point, the source or the circling water)
	 */
	protected abstract void cast(ServerPlayer player, Vec3 direction, float strength, Origin origin);

	/** False if this cast doesn't pick up any water (Freeze aimed at water: it freezes where you aim). */
	protected boolean pullsWater(ServerPlayer player) {
		return true;
	}

	/** Where the water always flies straight to from the source (Freeze on a mob), or null for the normal routes. */
	protected Vec3 straightTo(ServerPlayer player) {
		return null;
	}

	/** False if this ability never uses circling water (Freeze). */
	/** How the circling water leaves the ring into this attack (see docs: Water Abilities, From the ring into the attack). */
	protected WaterOrbitEntity.Exit ringExit() {
		return WaterOrbitEntity.Exit.UNSPOOL;
	}

	protected boolean usesOrbit() {
		return true;
	}

	/** True if this ability always comes via you (Push &amp; Pull: the wave starts at your feet). */
	protected boolean alwaysViaYou() {
		return false;
	}

	@Override
	protected boolean canFire(ServerPlayer player) {
		if (!pullsWater(player) || WaterOrbitEntity.of(player).isPresent() || WaterSource.find(player, pouchUses).isPresent()) return true;
		player.sendOverlayMessage(Component.translatable("message.elementals.no_water"));
		return false;
	}

	// ---- the circling water ----

	/** The first key of a sequence: at a high enough level the water is picked up and starts circling you. */
	@Override
	public void onTypingStarted(ServerPlayer player) {
		if (!usesOrbit() || WaterOrbitEntity.of(player).isPresent()) return;
		double chance = AbilityLevels.circleChance(level(player));
		if (chance <= 0 || player.getRandom().nextDouble() >= chance) return;
		WaterSource.find(player, pouchUses).ifPresent(found -> WaterOrbitEntity.start(player, found, level(player)));
	}

	/** The sequence ended without using the circling water (burned, or nothing happened): it falls and splashes. */
	@Override
	public void onTypingEnded(ServerPlayer player) {
		WaterOrbitEntity.of(player).ifPresent(WaterOrbitEntity::drop);
	}

	// ---- where the water comes from ----

	/** What {@link #streamTarget} sticks to while the water is on its way (it follows the bender). */
	protected WaterFxAnchor streamAnchor() {
		return WaterFxAnchor.BENDING_POINT;
	}

	/**
	 * Where the water from the source flies to when it comes via you. Default: to you, at the bending point below
	 * your view. The Water Wall sends it straight to the wall.
	 */
	protected Vec3 streamTarget(ServerPlayer player) {
		return WaterSource.bendingPoint(player);
	}

	@Override
	protected void onChiUsed(ServerPlayer player) {
		if (!pullsWater(player)) return;
		// Circling water: its source is used up now (a bucket or the pouch), the water is already here.
		Optional<WaterOrbitEntity> orbit = WaterOrbitEntity.of(player);
		if (orbit.isPresent()) {
			WaterSource.useUp(player, orbit.get().sourceKind(), pouchUses);
			return;
		}
		Optional<WaterSource.Found> source = WaterSource.find(player, pouchUses);
		if (source.isEmpty()) return;
		WaterSource.useUp(player, source.get().kind(), pouchUses);
		pulled.put(player.getUUID(), source.get().from());
	}

	/**
	 * Runs {@code action} when the water is where the attack starts: right away out of the circling water, after a
	 * short spout straight from the source, or after the stream from the source to you (or the wall).
	 */
	private void whenWaterReady(ServerPlayer player, boolean allowDirect, Consumer<Origin> action) {
		ServerLevel level = player.level();
		// Abilities that don't use the circling water (Freeze): if there is some, it just drops.
		if (!usesOrbit()) WaterOrbitEntity.of(player).ifPresent(WaterOrbitEntity::drop);
		if (!pullsWater(player)) {
			// Nothing to pick up: it happens right where you aim.
			action.accept(new Origin(WaterSource.bendingPoint(player), Route.VIA_YOU, true));
			return;
		}
		Vec3 straight = straightTo(player);
		if (straight != null) {
			Vec3 src = pulled.remove(player.getUUID());
			if (src == null) {
				action.accept(new Origin(straight, Route.DIRECT, false));
			} else {
				stream(player, src, straight, WaterFxAnchor.NONE, p -> action.accept(new Origin(straight, Route.DIRECT, false)));
			}
			return;
		}
		Optional<WaterOrbitEntity> orbit = WaterOrbitEntity.of(player);
		Vec3 from = pulled.remove(player.getUUID());
		if (orbit.isPresent()) {
			Vec3 at = orbit.get().take(player.getLookAngle(), ringExit());
			if (streamAnchor() == WaterFxAnchor.WALL) {
				// From the circling water to the wall.
				stream(player, at, streamTarget(player), WaterFxAnchor.WALL, p -> action.accept(new Origin(at, Route.ORBIT, false)));
			} else {
				action.accept(new Origin(at, Route.ORBIT, false));
			}
			return;
		}
		if (from == null) {
			action.accept(new Origin(WaterSource.bendingPoint(player), Route.VIA_YOU, true));
			return;
		}
		if (streamAnchor() == WaterFxAnchor.WALL) {
			stream(player, from, streamTarget(player), WaterFxAnchor.WALL, p -> action.accept(new Origin(from, Route.DIRECT, false)));
			return;
		}
		boolean direct = forcedRoute != null ? forcedRoute == Route.DIRECT : player.getRandom().nextBoolean();
		if (allowDirect && !alwaysViaYou() && direct) {
			// Straight from the source: the water rises out of it, then the attack starts there.
			// About half a block above the water's surface (the source point is the middle of the water block).
			Vec3 at = from.add(0, 1.1, 0);
			WaterFx.play(level, WaterFxKind.RISE, from, at, RISE_TICKS / 20f);
			PendingCasts.schedule(player, RISE_TICKS, p -> action.accept(new Origin(at, Route.DIRECT, false)));
			return;
		}
		stream(player, from, streamTarget(player), streamAnchor(), p -> action.accept(new Origin(WaterSource.bendingPoint(p), Route.VIA_YOU, true)));
	}

	private void stream(ServerPlayer player, Vec3 from, Vec3 target, WaterFxAnchor anchor, Consumer<ServerPlayer> action) {
		int ticks = Math.clamp(Math.round(from.distanceTo(target) / WATER_SPEED * 20), MIN_TRAVEL_TICKS, MAX_TRAVEL_TICKS);
		WaterFx.stream(player.level(), from, target, ticks / 20f, player, anchor);
		PendingCasts.schedule(player, ticks, action);
	}

	// Every outcome that used chi waits for the water. The look direction is read when it is ready.

	@Override
	protected final void onSuccess(ServerPlayer player) {
		whenWaterReady(player, true, o -> cast(player, player.getLookAngle(), 1f, o));
	}

	@Override
	protected final void onWeak(ServerPlayer player) {
		whenWaterReady(player, true, o -> cast(player, player.getLookAngle(), WEAK_STRENGTH, o));
	}

	@Override
	protected final void onRandomDirection(ServerPlayer player, Vec3 direction) {
		whenWaterReady(player, true, o -> cast(player, direction, 1f, o));
	}

	/** Failures come to you (or out of the circling water). */
	private void toYouThen(ServerPlayer player, Consumer<ServerPlayer> action) {
		Optional<WaterOrbitEntity> orbit = WaterOrbitEntity.of(player);
		Vec3 from = pulled.remove(player.getUUID());
		if (orbit.isPresent()) {
			orbit.get().take(player.getLookAngle(), WaterOrbitEntity.Exit.UNSPOOL);
			action.accept(player);
		} else if (from == null) {
			action.accept(player);
		} else {
			stream(player, from, WaterSource.bendingPoint(player), WaterFxAnchor.BENDING_POINT, action);
		}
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
