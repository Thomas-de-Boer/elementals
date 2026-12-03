package com.elementals.ability.earth;

import com.elementals.ability.BendKey;
import com.elementals.ability.water.WaterFx;
import com.elementals.entity.RockEntity;
import com.elementals.water.WaterSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Rock Throw: lift a chunk of rock and throw it at the crosshair, 3 hearts. Starter ability. See docs/Bending Styles/Earth Abilities/Rock Throw.md. */
public final class RockThrowAbility extends EarthAbility {
	private static final float DAMAGE = 6f;
	/** Blocks per tick (30 blocks per second). */
	private static final float SPEED = 1.5f;
	private static final double AIM_RANGE = 64;

	public RockThrowAbility() {
		super("rock_throw", 15, List.of(BendKey.FIRST, BendKey.THIRD), false);
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength, BlockState earth) {
		ServerLevel level = player.level();
		Vec3 eye = player.getEyePosition();
		Vec3 aim = WaterFx.firstEntity(player, eye, direction, AIM_RANGE)
				.map(LivingEntity::getBoundingBox).map(box -> box.getCenter())
				.orElseGet(() -> WaterFx.blockHit(player, eye, eye.add(direction.scale(AIM_RANGE))));
		Vec3 start = WaterSource.bendingPoint(player);
		Vec3 toAim = aim.subtract(start);
		Vec3 shot = toAim.lengthSqr() < 1.0E-4 ? direction : toAim.normalize();

		RockEntity rock = new RockEntity(player, level, (float) (DAMAGE * strength * power(player)), earth);
		rock.fromAbility(this);
		rock.setPos(start.x, start.y - rock.getBbHeight() / 2, start.z);
		rock.shoot(shot.x, shot.y, shot.z, SPEED, 0.5f);
		level.addFreshEntity(rock);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.STONE_PLACE, SoundSource.PLAYERS, 1f, 0.8f);
	}
}
