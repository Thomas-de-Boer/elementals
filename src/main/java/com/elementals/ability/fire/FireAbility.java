package com.elementals.ability.fire;

import com.elementals.Elementals;
import com.elementals.ability.Ability;
import com.elementals.ability.BendKey;
import com.elementals.bending.AbilityLevels;
import com.elementals.bending.BendingStyle;
import com.elementals.fire.FireStrength;
import com.elementals.fire.GroundFlames;
import com.elementals.water.WaterSource;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Base for fire abilities. Fire needs no source (firebenders make it from breath and chi), but can't be bent
 * underwater, and is stronger or weaker with the time and place (see {@link FireStrength}). Nothing shows at your
 * hands while typing. The wrong-sequence outcomes are shared: backfire burns you, miss is a puff of smoke, random
 * direction fires the ability that way, spill is a ring of ground flames that sets everyone close on fire (you too),
 * fizzle is a few sparks, weak is half strength. See docs/Bending Styles/Fire/Fire Abilities.md.
 */
public abstract class FireAbility extends Ability {
	protected static final float WEAK_STRENGTH = 0.5f;
	private static final float BACKFIRE_DAMAGE = 2f, BACKFIRE_BURN = 3f;
	private static final double SPILL_RADIUS = 3;

	protected FireAbility(String name, float chiCost, List<BendKey> sequence, boolean requiresLearning) {
		super(Elementals.id(name), BendingStyle.FIRE, chiCost, sequence, requiresLearning);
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
		if (!player.isUnderWater()) return true;
		player.sendOverlayMessage(Component.translatable("message.elementals.no_fire"));
		return false;
	}

	/** How strong fire is here and now: day 1, night 0.8, Nether 1.2, rain 0.5. Applies to damage and range. */
	protected static double fire(ServerPlayer player) {
		return FireStrength.of(player);
	}

	/** {@code min} at ability level 1 up to {@code max} at level 50, fast at first and slower later. */
	protected double byLevel(ServerPlayer player, double min, double max) {
		return min + (max - min) * AbilityLevels.curve(level(player));
	}

	/** Where fire leaves your hands (a bit below your view). */
	protected static Vec3 hands(ServerPlayer player) {
		return WaterSource.bendingPoint(player);
	}

	@Override
	protected final void onSuccess(ServerPlayer player) {
		cast(player, player.getLookAngle(), 1f);
	}

	@Override
	protected final void onWeak(ServerPlayer player) {
		cast(player, player.getLookAngle(), WEAK_STRENGTH);
	}

	@Override
	protected final void onRandomDirection(ServerPlayer player, Vec3 direction) {
		cast(player, direction, 1f);
	}

	/** The fire hits you: a little damage and you burn. */
	@Override
	protected void onBackfire(ServerPlayer player) {
		ServerLevel level = player.level();
		player.hurtServer(level, player.damageSources().magic(), BACKFIRE_DAMAGE);
		player.igniteForSeconds(BACKFIRE_BURN);
		FireFx.burst(level, player.position().add(0, 1.1, 0), 0.6f);
	}

	@Override
	protected void onMiss(ServerPlayer player) {
		FireFx.smoke(player.level(), player.getEyePosition().add(player.getLookAngle().scale(1.5)), 10);
	}

	/** A ring of ground flames bursts out around you: everyone in it catches fire, you too. */
	@Override
	protected final void onSpill(ServerPlayer player) {
		ServerLevel level = player.level();
		Vec3 ground = GroundFlames.ground(level, player.position());
		GroundFlames.light(level, ground, SPILL_RADIUS);
		FireFx.burst(level, ground.add(0, 0.3, 0), (float) SPILL_RADIUS);
		AABB area = player.getBoundingBox().inflate(SPILL_RADIUS, 1.5, SPILL_RADIUS);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area, e -> e.isAlive() && !e.isSpectator())) {
			if (e.position().subtract(ground).horizontalDistance() <= SPILL_RADIUS) e.igniteForSeconds(BACKFIRE_BURN);
		}
	}

	@Override
	protected final void onFizzle(ServerPlayer player) {
		FireFx.sparks(player.level(), hands(player), 6);
	}
}
