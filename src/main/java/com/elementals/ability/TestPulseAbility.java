package com.elementals.ability;

import com.elementals.Elementals;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

/**
 * TEMPORARY debug ability for Phase 1: tests the wheel, key sequences, chi use and failure outcomes.
 * Works for every style. It only prints what happened. Remove in Phase 2.
 */
final class TestPulseAbility extends Ability {
	private static final float BACKFIRE_DAMAGE = 2f;

	TestPulseAbility() {
		super(Elementals.id("test_pulse"), Optional.empty(), 10f, List.of(BendKey.FIRST, BendKey.SECOND, BendKey.THIRD));
	}

	private static void say(ServerPlayer player, String outcome, Object... args) {
		player.sendOverlayMessage(Component.translatable("ability.elementals.test_pulse." + outcome, args));
	}

	@Override
	protected void onSuccess(ServerPlayer player) {
		say(player, "success");
	}

	@Override
	protected void onBackfire(ServerPlayer player) {
		player.hurtServer(player.level(), player.damageSources().magic(), BACKFIRE_DAMAGE);
		say(player, "backfire");
	}

	@Override
	protected void onMiss(ServerPlayer player) {
		say(player, "miss");
	}

	@Override
	protected void onRandomDirection(ServerPlayer player, Vec3 direction) {
		say(player, "random_direction", String.format("%.2f, %.2f, %.2f", direction.x, direction.y, direction.z));
	}

	@Override
	protected void onSpill(ServerPlayer player) {
		say(player, "spill");
	}

	@Override
	protected void onFizzle(ServerPlayer player) {
		say(player, "fizzle");
	}

	@Override
	protected void onWeak(ServerPlayer player) {
		say(player, "weak");
	}
}
