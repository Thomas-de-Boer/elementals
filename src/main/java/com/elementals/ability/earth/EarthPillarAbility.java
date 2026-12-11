package com.elementals.ability.earth;

import com.elementals.ability.BendKey;
import com.elementals.ability.water.WaterFx;
import com.elementals.earth.EarthBlocks;
import com.elementals.earth.EarthMaterials;
import com.elementals.earth.EarthSource;
import com.elementals.entity.EarthPillarEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

/**
 * Earth Pillar: a 3-high column shoots up under the mob in your crosshair (it is thrown up and takes fall damage),
 * under you when you look down at your feet (you stand on top), or where you look. Starter ability.
 * See docs/Bending Styles/Earth Abilities/Earth Pillar.md.
 */
public final class EarthPillarAbility extends EarthAbility {
	private static final double RANGE = 15;
	/** Full height (4 blocks since 2026-12-04; the weak version is 2). */
	private static final float HEIGHT = 4;
	private static final float DAMAGE = 2f;
	/** Looking at the ground this close to your feet makes the pillar rise under you. */
	private static final double SELF_RADIUS = 2;
	/** How much higher than the pillar's top a mob is thrown. */
	private static final double THROW_ABOVE = 1.5;

	public EarthPillarAbility() {
		super("earth_pillar", 25, List.of(BendKey.SECOND, BendKey.SECOND, BendKey.FIRST), false);
	}

	/** What the pillar rises under: a mob (or null), and the ground block. */
	private record Target(LivingEntity mob, BlockPos ground) {
	}

	private static Optional<Target> target(ServerPlayer player, Vec3 direction) {
		ServerLevel level = player.level();
		Vec3 eye = player.getEyePosition();
		Optional<LivingEntity> mob = WaterFx.firstEntity(player, eye, direction, RANGE);
		if (mob.isPresent()) {
			return EarthSource.earthBelow(level, mob.get().position().add(0, 0.1, 0), 3).map(g -> new Target(mob.get(), g));
		}
		BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(direction.scale(RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		if (hit.getType() != HitResult.Type.BLOCK) return Optional.empty();
		Vec3 at = hit.getLocation();
		// Looking down at your own feet: it rises under you.
		if (Math.hypot(at.x - player.getX(), at.z - player.getZ()) <= SELF_RADIUS && at.y <= player.getY() + 0.1) {
			return EarthSource.earthBelow(level, player.position().add(0, 0.1, 0), 3 + EarthSource.airGap(player)).map(g -> new Target(null, g));
		}
		return EarthSource.earthBelow(level, at.add(0, 0.1, 0), 3).map(g -> new Target(null, g));
	}

	@Override
	protected boolean canFire(ServerPlayer player) {
		if (!super.canFire(player)) return false;
		if (target(player, player.getLookAngle()).isPresent()) return true;
		player.sendOverlayMessage(Component.translatable("message.elementals.no_ground"));
		return false;
	}

	/** The pieces fly to where the pillar will rise. */
	@Override
	protected Vec3 gatherTarget(ServerPlayer player) {
		return target(player, player.getLookAngle()).map(t -> Vec3.atBottomCenterOf(t.ground().above())).orElse(player.position());
	}

	@Override
	protected boolean gatherToYou() {
		return false;
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength, BlockState earth) {
		ServerLevel level = player.level();
		Optional<Target> target = target(player, direction);
		if (target.isEmpty()) {
			EarthFx.crumble(level, player.getEyePosition().add(direction.scale(2)), 8, earth);
			return;
		}
		BlockPos ground = target.get().ground();
		float height = strength >= 1 ? HEIGHT : 2;
		EarthMaterials materials = EarthMaterials.sample(level, ground);
		level.addFreshEntity(EarthPillarEntity.create(level, ground, height, materials));
		Vec3 base = Vec3.atBottomCenterOf(ground.above());
		EarthFx.burst(level, base, 1f, materials.stone());
		EarthFx.rumble(level, base);

		LivingEntity mob = target.get().mob();
		if (mob != null) {
			mob.hurtServer(level, player.damageSources().playerAttack(player), (float) (DAMAGE * strength * power(player)));
			com.elementals.bending.AbilityLevels.hit(player, this);
			// Thrown to a bit above the pillar's top (the drag of the air eats some of the speed, hence the extra).
			double rise = height + THROW_ABOVE * size(player) + (base.y - mob.getY());
			double speed = Math.sqrt(2 * 0.08 * Math.max(1, rise)) * 1.15;
			mob.setDeltaMovement(mob.getDeltaMovement().x * 0.2, speed, mob.getDeltaMovement().z * 0.2);
			mob.needsSync = true;
		}
	}
}
