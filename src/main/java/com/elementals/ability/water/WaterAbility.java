package com.elementals.ability.water;

import com.elementals.Elementals;
import com.elementals.ability.Ability;
import com.elementals.ability.BendKey;
import com.elementals.bending.BendingStyle;
import com.elementals.water.BentBlocks;
import com.elementals.water.WaterPouch;
import com.elementals.water.WaterSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

/**
 * Base for water abilities. Every water ability needs a water source (see {@link WaterSource}); the Water Pouch
 * loses uses whenever chi is used. The wrong-sequence outcomes are shared:
 * backfire hits you, miss is a harmless splash, random direction fires the ability that way,
 * spill puts bent water around you, weak is half strength.
 * See docs/Bending Styles/Water Abilities.md.
 */
public abstract class WaterAbility extends Ability {
	/** Backfire damage when an ability doesn't define its own (1 heart). */
	protected static final float BACKFIRE_DAMAGE = 2f;
	protected static final float WEAK_STRENGTH = 0.5f;

	private final int pouchUses;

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

	@Override
	protected void onChiUsed(ServerPlayer player) {
		Optional<WaterSource.Found> source = WaterSource.find(player, pouchUses);
		if (source.isEmpty()) return;
		if (source.get().kind() == WaterSource.Kind.POUCH) WaterPouch.use(player, pouchUses);
		// Show the water being pulled from its source to the hand.
		WaterFx.stream(player.level(), source.get().from(), WaterSource.handPosition(player));
	}

	@Override
	protected void onSuccess(ServerPlayer player) {
		cast(player, player.getLookAngle(), 1f);
	}

	@Override
	protected void onWeak(ServerPlayer player) {
		cast(player, player.getLookAngle(), WEAK_STRENGTH);
	}

	@Override
	protected void onRandomDirection(ServerPlayer player, Vec3 direction) {
		cast(player, direction, 1f);
	}

	@Override
	protected void onBackfire(ServerPlayer player) {
		ServerLevel level = player.level();
		player.hurtServer(level, player.damageSources().magic(), BACKFIRE_DAMAGE);
		WaterFx.splash(level, player.position().add(0, 1, 0), 30);
	}

	@Override
	protected void onMiss(ServerPlayer player) {
		Vec3 at = player.getEyePosition().add(player.getLookAngle().scale(2));
		WaterFx.splash(player.level(), at, 15);
	}

	@Override
	protected void onSpill(ServerPlayer player) {
		ServerLevel level = player.level();
		BentBlocks bent = BentBlocks.get(level);
		BlockPos feet = player.blockPosition();
		var random = player.getRandom();
		for (int i = 0; i < 6; i++) {
			BlockPos pos = feet.offset(random.nextInt(5) - 2, random.nextInt(2), random.nextInt(5) - 2);
			if (!pos.equals(feet) && !pos.equals(feet.above())) bent.placeWater(level, pos);
		}
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BUCKET_EMPTY, SoundSource.PLAYERS, 1f, 1f);
		WaterFx.splash(level, player.position(), 30);
	}

	@Override
	protected void onFizzle(ServerPlayer player) {
		ServerLevel level = player.level();
		Vec3 hand = WaterSource.handPosition(player);
		level.sendParticles(ParticleTypes.DRIPPING_WATER, hand.x, hand.y, hand.z, 8, 0.2, 0.1, 0.2, 0);
	}
}
