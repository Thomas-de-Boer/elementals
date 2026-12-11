package com.elementals.ability.earth;

import com.elementals.ability.BendKey;
import com.elementals.ability.water.WaterFx;
import com.elementals.earth.Cracks;
import com.elementals.earth.EarthMaterials;
import com.elementals.earth.EarthSource;
import com.elementals.entity.RockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

/**
 * Rock Throw: on the click a boulder pops up out of the ground in front of you (cracks and dust there), rises to chest
 * height and is thrown right after where you aim: a quick pop-and-punch. Made of the ground it came from, and bigger at
 * a higher level. See docs/Bending Styles/Earth Abilities/Rock Throw.md.
 */
public final class RockThrowAbility extends EarthAbility {
	private static final float DAMAGE = 6f;
	/** Blocks per tick (30 blocks per second). */
	private static final float SPEED = 1.5f;
	private static final double AIM_RANGE = 64;
	/** Where it pops up (blocks in front of you), and how long it takes to rise (suggested 0.25 s). */
	private static final double POP_DISTANCE = 2;
	private static final int POP_TICKS = 5;
	/** Its radius: 0.45 blocks at level 0, 0.85 at level 50, about 0.6 at level 10 and 0.76 at 25 (suggested). */
	private static final double MIN_RADIUS = 0.45, MAX_RADIUS = 0.85;

	public RockThrowAbility() {
		super("rock_throw", 15, List.of(BendKey.FIRST, BendKey.THIRD), false);
	}

	/** The earth block the boulder pops out of, in front of you (only earth: not sand). */
	private static Optional<BlockPos> popGround(ServerPlayer player, Vec3 direction) {
		Vec3 spot = player.position().add(WaterFx.flat(direction, player).scale(POP_DISTANCE));
		return EarthSource.earthBelow(player.level(), new Vec3(spot.x, player.getY() + 1, spot.z), 4 + EarthSource.airGap(player));
	}

	@Override
	protected boolean canFire(ServerPlayer player) {
		if (!super.canFire(player)) return false;
		if (popGround(player, player.getLookAngle()).isPresent()) return true;
		player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.elementals.no_ground"));
		return false;
	}

	/** Nothing is gathered first: the boulder pops up on the click. */
	@Override
	protected boolean gathers() {
		return false;
	}

	@Override
	protected void cast(ServerPlayer player, Vec3 direction, float strength, BlockState earth) {
		ServerLevel level = player.level();
		Vec3 flat = WaterFx.flat(direction, player);
		Vec3 spot = player.position().add(flat.scale(POP_DISTANCE));
		Optional<BlockPos> ground = popGround(player, direction);
		double groundY = ground.map(g -> g.getY() + 1.0).orElse(player.getY());
		EarthMaterials materials = ground.map(g -> EarthMaterials.sample(level, g)).orElse(EarthMaterials.of(earth));
		// Fast at the first levels, slower later (the same curve as the strength, see AbilityLevels).
		double radius = MIN_RADIUS + (MAX_RADIUS - MIN_RADIUS) * com.elementals.bending.AbilityLevels.curve(level(player));

		RockEntity rock = new RockEntity(player, level, (float) (DAMAGE * strength * power(player)), materials, radius);
		rock.fromAbility(this);
		Vec3 from = new Vec3(spot.x, groundY - radius, spot.z);
		Vec3 to = new Vec3(spot.x, player.getEyeY() - 0.5, spot.z);
		// A random direction (a failure) keeps its direction; otherwise it flies where you aim when it is up.
		boolean aimed = direction.dot(player.getLookAngle()) > 0.99;
		rock.pop(from, to, POP_TICKS, r -> throwRock(player, r, aimed ? player.getLookAngle() : direction));
		level.addFreshEntity(rock);

		Vec3 hole = new Vec3(spot.x, groundY, spot.z);
		ground.ifPresent(g -> Cracks.crack(level, g, 12));
		EarthFx.dust(level, hole, 0.7f, materials.surface());
		EarthFx.rumble(level, hole);
		EarthFx.shake(level, hole, EarthFx.SHAKE_LIGHT);
	}

	/** Throws the rock (now up at chest height) at what {@code direction} aims at. */
	private static void throwRock(ServerPlayer player, RockEntity rock, Vec3 direction) {
		Vec3 eye = player.getEyePosition();
		Vec3 aim = WaterFx.firstEntity(player, eye, direction, AIM_RANGE)
				.map(LivingEntity::getBoundingBox).map(box -> box.getCenter())
				.orElseGet(() -> WaterFx.blockHit(player, eye, eye.add(direction.scale(AIM_RANGE))));
		Vec3 start = rock.position().add(0, rock.getBbHeight() / 2, 0);
		Vec3 toAim = aim.subtract(start);
		Vec3 shot = toAim.lengthSqr() < 1.0E-4 ? direction : toAim.normalize();
		rock.shoot(shot.x, shot.y, shot.z, SPEED, 0.5f);
		player.level().playSound(null, start.x, start.y, start.z, SoundEvents.STONE_BREAK, SoundSource.PLAYERS, 1f, 0.6f);
	}
}
