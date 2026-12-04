package com.elementals.ability.air;

import com.elementals.Elementals;
import com.elementals.ability.Ability;
import com.elementals.ability.BendKey;
import com.elementals.bending.BendingStyle;
import com.elementals.water.WaterSource;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Base for air abilities. Air needs no source (it is everywhere), but you can't bend underwater. Nothing shows at your
 * hands while you type: the attack comes out of your hands on the click. The wrong-sequence outcomes are shared:
 * backfire is a gust hitting you, miss is a harmless puff, random direction fires the ability that way, spill is a
 * gust ring that knocks everyone back and you up, fizzle is a few wisps, weak is half strength.
 * See docs/Bending Styles/Air Abilities.md.
 */
public abstract class AirAbility extends Ability {
	protected static final float WEAK_STRENGTH = 0.5f;
	private static final float BACKFIRE_DAMAGE = 2f;
	/** Gust ring (spill): radius and push (suggested). */
	private static final double SPILL_RADIUS = 5, SPILL_PUSH = 1.2;

	protected AirAbility(String name, float chiCost, List<BendKey> sequence, boolean requiresLearning) {
		super(Elementals.id(name), BendingStyle.AIR, chiCost, sequence, requiresLearning);
	}

	/**
	 * Does the ability.
	 *
	 * @param direction unit vector to fire in (the look direction, or a random one)
	 * @param strength  1 normally, {@link #WEAK_STRENGTH} for the weak version
	 */
	protected abstract void cast(ServerPlayer player, Vec3 direction, float strength);

	/** No air to bend with your head in water. */
	@Override
	protected boolean canFire(ServerPlayer player) {
		if (!underwater(player)) return true;
		player.sendOverlayMessage(Component.translatable("message.elementals.no_air"));
		return false;
	}

	public static boolean underwater(ServerPlayer player) {
		return player.isUnderWater();
	}

	/** Where air attacks leave from: your hands (the bending point, a bit below your view). */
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

	/** The gust hits you: a little damage and a push backwards. */
	@Override
	protected void onBackfire(ServerPlayer player) {
		ServerLevel level = player.level();
		player.hurtServer(level, player.damageSources().magic(), BACKFIRE_DAMAGE);
		Vec3 back = player.getLookAngle().scale(-1);
		player.push(back.x * 0.8, 0.3, back.z * 0.8);
		com.elementals.air.Motion.sync(player);
		AirFx.puff(level, player.getEyePosition(), 14);
	}

	@Override
	protected final void onMiss(ServerPlayer player) {
		AirFx.puff(player.level(), player.getEyePosition().add(player.getLookAngle().scale(2)), 10);
	}

	/** The gust ring: everyone close is knocked back, and you are knocked up and off your feet too. */
	@Override
	protected final void onSpill(ServerPlayer player) {
		ServerLevel level = player.level();
		Vec3 center = player.position();
		AirFx.ring(level, center.add(0, 0.3, 0), (float) SPILL_RADIUS);
		AABB area = player.getBoundingBox().inflate(SPILL_RADIUS, 2, SPILL_RADIUS);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area, e -> e.isAlive() && !e.isSpectator())) {
			if (e == player) {
				var r = player.getRandom();
				player.push((r.nextDouble() - 0.5) * 0.6, 0.9, (r.nextDouble() - 0.5) * 0.6);
			} else {
				Vec3 rel = e.position().subtract(center);
				double d = rel.horizontalDistance();
				if (d > SPILL_RADIUS) continue;
				Vec3 away = d < 1.0E-3 ? new Vec3(1, 0, 0) : new Vec3(rel.x / d, 0, rel.z / d);
				double push = SPILL_PUSH * (1 - 0.5 * d / SPILL_RADIUS);
				e.push(away.x * push, 0.4, away.z * push);
			}
			com.elementals.air.Motion.sync(e);
		}
	}

	@Override
	protected final void onFizzle(ServerPlayer player) {
		AirFx.puff(player.level(), hands(player), 4);
	}
}
