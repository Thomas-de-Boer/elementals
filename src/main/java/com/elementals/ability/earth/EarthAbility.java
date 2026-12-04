package com.elementals.ability.earth;

import com.elementals.Elementals;
import com.elementals.ability.Ability;
import com.elementals.ability.BendKey;
import com.elementals.ability.PendingCasts;
import com.elementals.bending.BendingStyle;
import com.elementals.earth.EarthMaterials;
import com.elementals.earth.EarthSource;
import net.minecraft.core.BlockPos;
import com.elementals.water.WaterSource;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Base for earth abilities. Every earth ability needs an earth block close by (see {@link EarthSource}); earth is
 * never used up. Pieces scraped off the ground fly to where they are used, and the attack happens when they arrive.
 * The wrong-sequence outcomes are shared: backfire hits you with a rock, miss crumbles in front of you, random
 * direction fires the ability that way, spill is a rubble burst that hurts everyone close (you too), fizzle drops a
 * few pieces, weak is half strength. See docs/Bending Styles/Earth Abilities.md.
 */
public abstract class EarthAbility extends Ability {
	protected static final float BACKFIRE_DAMAGE = 2f;
	protected static final float WEAK_STRENGTH = 0.5f;
	/** Rubble burst (spill): radius and damage. */
	private static final float SPILL_RADIUS = 4f;
	private static final float SPILL_DAMAGE = 2f;

	/** How fast the pieces fly from the ground, in blocks per second, and the travel time limits in ticks (as water). */
	private static final double EARTH_SPEED = 20;
	private static final int MIN_TRAVEL_TICKS = 3;
	private static final int MAX_TRAVEL_TICKS = 10;

	/** The earth for the cast that is happening right now (set in onChiUsed). */
	private final Map<UUID, EarthSource.Found> pulled = new HashMap<>();

	protected EarthAbility(String name, float chiCost, List<BendKey> sequence, boolean requiresLearning) {
		super(Elementals.id(name), BendingStyle.EARTH, chiCost, sequence, requiresLearning);
	}

	/**
	 * Does the ability.
	 *
	 * @param direction unit vector to fire in (the look direction, or a random one)
	 * @param strength  1 normally, {@link #WEAK_STRENGTH} for the weak version
	 * @param earth     the block the pieces came from (for the look)
	 */
	protected abstract void cast(ServerPlayer player, Vec3 direction, float strength, BlockState earth);

	@Override
	protected boolean canFire(ServerPlayer player) {
		if (EarthSource.find(player).isPresent()) return true;
		player.sendOverlayMessage(Component.translatable("message.elementals.no_earth"));
		return false;
	}

	/** Where the pieces fly to on a successful (or weak, or random direction) cast. Default: your bending point. */
	protected Vec3 gatherTarget(ServerPlayer player) {
		return WaterSource.bendingPoint(player);
	}

	/** False if the earth isn't gathered first (Rock Throw: the boulder pops up out of the ground on the click). */
	protected boolean gathers() {
		return true;
	}

	/** True if the pieces stick to you (they fly to your bending point while you move). */
	protected boolean gatherToYou() {
		return true;
	}

	@Override
	protected void onChiUsed(ServerPlayer player) {
		EarthSource.find(player).ifPresent(found -> pulled.put(player.getUUID(), found));
	}

	/** Sends the pieces from the ground to {@code target} and runs {@code action} with their block when they arrive. */
	private void whenEarthArrives(ServerPlayer player, Vec3 target, boolean toYou, Consumer<BlockState> action) {
		EarthSource.Found found = pulled.remove(player.getUUID());
		if (!gathers()) {
			action.accept(found == null ? Blocks.DIRT.defaultBlockState() : found.state());
			return;
		}
		if (found == null) {
			action.accept(Blocks.DIRT.defaultBlockState());
			return;
		}
		int ticks = Math.clamp(Math.round(found.from().distanceTo(target) / EARTH_SPEED * 20), MIN_TRAVEL_TICKS, MAX_TRAVEL_TICKS);
		if (toYou) {
			EarthFx.gather(player.level(), found.from(), target, ticks / 20f, found.state(), player);
		} else {
			// A shape: the earth is ripped up from the ground 1 to 7 blocks around where it rises.
			ticks = Math.max(ticks, 6);
			EarthFx.gatherAround(player.level(), target.add(0, -1, 0), target, ticks / 20f,
					EarthMaterials.sample(player.level(), BlockPos.containing(target).below()));
			EarthFx.rumble(player.level(), target);
		}
		BlockState state = found.state();
		PendingCasts.schedule(player, ticks, p -> action.accept(state));
	}

	private void toYouThen(ServerPlayer player, Consumer<BlockState> action) {
		whenEarthArrives(player, WaterSource.bendingPoint(player), true, action);
	}

	// Every outcome that used chi waits for the pieces. The look direction is read when they arrive.

	@Override
	protected final void onSuccess(ServerPlayer player) {
		whenEarthArrives(player, gatherTarget(player), gatherToYou(), s -> cast(player, player.getLookAngle(), 1f, s));
	}

	@Override
	protected final void onWeak(ServerPlayer player) {
		whenEarthArrives(player, gatherTarget(player), gatherToYou(), s -> cast(player, player.getLookAngle(), WEAK_STRENGTH, s));
	}

	@Override
	protected final void onRandomDirection(ServerPlayer player, Vec3 direction) {
		whenEarthArrives(player, gatherTarget(player), gatherToYou(), s -> cast(player, direction, 1f, s));
	}

	@Override
	protected final void onBackfire(ServerPlayer player) {
		toYouThen(player, s -> backfire(player, s));
	}

	/** The backfire effect: a rock hits you. Abilities can change it (Earth Trap traps you instead). */
	protected void backfire(ServerPlayer player, BlockState earth) {
		ServerLevel level = player.level();
		player.hurtServer(level, player.damageSources().magic(), BACKFIRE_DAMAGE);
		EarthMaterials m = EarthMaterials.sample(level, player.blockPosition().below());
		EarthFx.breakRock(level, player.position().add(0, 1.2, 0), 6, m.surface());
		EarthFx.breakRock(level, player.position().add(0, 1.2, 0), 4, m.stone());
	}

	@Override
	protected final void onMiss(ServerPlayer player) {
		toYouThen(player, s -> EarthFx.crumble(player.level(), player.getEyePosition().add(player.getLookAngle().scale(2)), 8, s));
	}

	@Override
	protected final void onSpill(ServerPlayer player) {
		toYouThen(player, s -> {
			ServerLevel level = player.level();
			// Rubble of the ground around you: the surface material and the stone from below.
			EarthMaterials m = EarthMaterials.sample(level, player.blockPosition().below());
			EarthFx.burst(level, player.position(), SPILL_RADIUS, m.surface());
			EarthFx.burst(level, player.position(), SPILL_RADIUS * 0.7f, m.stone());
			EarthFx.shake(level, player.position(), EarthFx.SHAKE_MEDIUM);
			AABB area = player.getBoundingBox().inflate(SPILL_RADIUS, 1, SPILL_RADIUS);
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area, e -> e.isAlive() && !e.isSpectator())) {
				if (e.distanceTo(player) <= SPILL_RADIUS) e.hurtServer(level, player.damageSources().magic(), SPILL_DAMAGE);
			}
		});
	}

	@Override
	protected final void onFizzle(ServerPlayer player) {
		toYouThen(player, s -> EarthFx.crumble(player.level(), player.position().add(0, 0.3, 0), 4, s));
	}
}
