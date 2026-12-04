package com.elementals.ability.earth;

import com.elementals.ability.BendKey;
import com.elementals.ability.PendingCasts;
import com.elementals.ability.water.WaterFx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Shockwave: stomp, and rock bursts forward along the ground in a 60-degree wedge, 8 blocks long. Each mob is hit
 * when the wave reaches it (15 blocks per second): 1.5 hearts and a knockback. Walls don't stop it. Starter ability.
 * See docs/Bending Styles/Earth Abilities/Shockwave.md.
 */
public final class ShockwaveAbility extends EarthAbility {
	private static final double RANGE = 8;
	private static final double HALF_ANGLE = Math.toRadians(30);
	private static final float DAMAGE = 3f;
	private static final double PUSH = 1.0, LIFT = 0.4;
	/** How fast the wave moves, in blocks per second. The client draws it at the same speed. */
	public static final double SPEED = 15;

	public ShockwaveAbility() {
		super("shockwave", 20, List.of(BendKey.THIRD, BendKey.SECOND), false);
	}

	/** The pieces gather at your feet: a stomp. */
	@Override
	protected Vec3 gatherTarget(ServerPlayer player) {
		return player.position();
	}

	@Override
	protected boolean gatherToYou() {
		return false;
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength, BlockState earth) {
		ServerLevel level = player.level();
		Vec3 dir = WaterFx.flat(direction, player);
		double range = RANGE * strength * size(player);
		double power = power(player);
		Vec3 origin = player.position();

		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(range + 1, 2.5, range + 1),
				e -> e != player && e.isAlive() && !e.isSpectator())) {
			Vec3 rel = e.position().subtract(origin);
			double along = rel.x * dir.x + rel.z * dir.z;
			double lateral = Math.abs(rel.x * dir.z - rel.z * dir.x);
			if (along < 0.3 || Math.hypot(along, lateral) > range || Math.atan2(lateral, along) > HALF_ANGLE || Math.abs(rel.y) > 2.5) continue;
			// The ridge only rolls through earth: a mob on sand (or another non-earth block) isn't hit.
			if (com.elementals.earth.EarthSource.earthBelow(level, e.position().add(0, -0.05, 0), 2).isEmpty()) continue;
			int delay = (int) Math.round(along / SPEED * 20);
			PendingCasts.schedule(player, delay, p -> {
				if (!e.isAlive() || e.level() != level) return;
				e.hurtServer(level, p.damageSources().playerAttack(p), (float) (DAMAGE * strength * power));
				Vec3 away = new Vec3(rel.x, 0, rel.z).normalize();
				e.push(away.x * PUSH * strength * power, LIFT * strength * power, away.z * PUSH * strength * power);
				com.elementals.bending.AbilityLevels.hit(p, this);
				e.needsSync = true;
			});
		}

		EarthFx.shockwave(level, origin, dir, (float) range, earth);
		// The stomp: a heavy slam, dust around your feet and a strong shake, and a deep rumble as the ridge rolls out.
		EarthFx.thud(level, origin, 1.2f, earth, EarthFx.SHAKE_STRONG);
		EarthFx.rumble(level, origin.add(dir.scale(range / 2)));
	}
}
