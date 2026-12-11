package com.elementals.ability.water;

import com.elementals.ability.BendKey;
import com.elementals.entity.WaterBallEntity;
import com.elementals.water.WaterSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Water Ball: a thrown ball of water (1.5 hearts) that puts out fire and burning mobs. Starter ability.
 * Thrown from the bending point (below your view) towards what the crosshair points at.
 * See docs/Bending Styles/Water Abilities/Water Ball.md.
 */
public final class WaterBallAbility extends WaterAbility {
	private static final float DAMAGE = 4.5f; // water buff 2026-12-11: about x1.5 damage, x1.3 speed and size
	private static final float SPEED = 1.95f;
	/** From this ability level the ball turns to ice right before it hits, for {@link #ICE_BONUS} more damage. */
	public static final int ICE_LEVEL = 40;
	public static final float ICE_BONUS = 2f;
	/** How far to look for what the crosshair points at. */
	private static final double AIM_RANGE = 64;

	public WaterBallAbility() {
		super("water_ball", 15, 1, List.of(BendKey.SECOND, BendKey.THIRD), false);
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength, Origin origin) {
		ServerLevel level = player.level();
		Vec3 eye = player.getEyePosition();
		Vec3 aim = WaterFx.firstEntity(player, eye, direction, AIM_RANGE)
				.map(LivingEntity::getBoundingBox).map(box -> box.getCenter())
				.orElseGet(() -> WaterFx.blockHit(player, eye, eye.add(direction.scale(AIM_RANGE))));
		Vec3 start = origin.at();
		Vec3 toAim = aim.subtract(start);
		Vec3 shot = toAim.lengthSqr() < 1.0E-4 ? direction : toAim.normalize();

		boolean icy = level(player) >= ICE_LEVEL;
		WaterBallEntity ball = new WaterBallEntity(player, level, (float) (DAMAGE * strength * power(player) + (icy ? ICE_BONUS : 0)));
		ball.setIcy(icy);
		ball.fromAbility(this);
		ball.setPos(start.x, start.y - ball.getBbHeight() / 2, start.z);
		ball.shoot(shot.x, shot.y, shot.z, SPEED, 0.5f);
		level.addFreshEntity(ball);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GENERIC_SWIM, SoundSource.PLAYERS, 0.8f, 1.2f);
	}
}
