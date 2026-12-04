package com.elementals.ability.earth;

import com.elementals.ability.BendKey;
import com.elementals.effect.ModEffects;
import com.elementals.earth.EarthMaterials;
import com.elementals.entity.EarthArmorEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Earth Armor: rock covers you for 30 seconds (15 when weak): +8 armor, 15% slower. Casting again starts the time
 * over. Learned from a skill book. See docs/Bending Styles/Earth Abilities/Earth Armor.md.
 */
public final class EarthArmorAbility extends EarthAbility {
	private static final int TICKS = 30 * 20;

	public EarthArmorAbility() {
		super("earth_armor", 40, List.of(BendKey.SECOND, BendKey.SECOND, BendKey.THIRD, BendKey.FIRST), true);
	}

	/** The pieces fly to your middle. */
	@Override
	protected Vec3 gatherTarget(ServerPlayer player) {
		return player.position().add(0, 1, 0);
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength, BlockState earth) {
		ServerLevel level = player.level();
		player.addEffect(new MobEffectInstance(ModEffects.EARTH_ARMOR, (int) Math.round(TICKS * strength * size(player)), 0, false, false, true));
		// Rocks circling you: a growing chance from level 25 to 30 in this ability, always from 30 (suggested).
		double chance = Math.max(0, Math.min(1, (level(player) - 25) / 5.0));
		boolean rocks = player.getRandom().nextDouble() < chance;
		EarthArmorEntity.cover(level, player, EarthMaterials.sample(level, player.blockPosition().below()), rocks);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.DEEPSLATE_PLACE, SoundSource.PLAYERS, 1.2f, 0.5f);
		EarthFx.thud(level, player.position(), 0.9f, earth, EarthFx.SHAKE_LIGHT);
	}
}
