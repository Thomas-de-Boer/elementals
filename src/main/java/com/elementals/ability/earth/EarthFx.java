package com.elementals.ability.earth;

import com.elementals.earth.Cracks;
import com.elementals.earth.EarthBlocks;
import com.elementals.earth.EarthMaterials;
import com.elementals.earth.EarthSource;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import com.elementals.earth.EarthFxKind;
import com.elementals.network.ModNetworking;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Sends short earth effects to nearby players (drawn as rock cubes). Server side. See docs/Bending Styles/Earth Abilities.md. */
public final class EarthFx {
	private static final double FX_RANGE = 64;

	private EarthFx() {
	}

	public static void play(ServerLevel level, EarthFxKind kind, Vec3 at, Vec3 to, float extra, BlockState block, int follow) {
		ModNetworking.PlayEarthFx payload = new ModNetworking.PlayEarthFx(kind, at, to, extra, Block.getId(EarthBlocks.looks(block)), follow);
		for (ServerPlayer p : PlayerLookup.around(level, at, FX_RANGE)) {
			if (ServerPlayNetworking.canSend(p, ModNetworking.PlayEarthFx.TYPE)) ServerPlayNetworking.send(p, payload);
		}
	}

	/** Pieces scraped off the ground at {@code from} flying to {@code to} in {@code seconds} (sticking to the bender if given). */
	public static void gather(ServerLevel level, Vec3 from, Vec3 to, float seconds, BlockState block, Entity bender) {
		play(level, EarthFxKind.GATHER, from, to, seconds, block, bender == null ? -1 : bender.getId());
	}

	/** Rubble bursting up around {@code at} within {@code radius}. */
	public static void burst(ServerLevel level, Vec3 at, float radius, BlockState block) {
		play(level, EarthFxKind.BURST, at, Vec3.ZERO, radius, block, -1);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.4f, 1.6f);
	}

	/** A few pieces falling. */
	public static void crumble(ServerLevel level, Vec3 at, int count, BlockState block) {
		play(level, EarthFxKind.CRUMBLE, at, Vec3.ZERO, count, block, -1);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GRAVEL_BREAK, SoundSource.PLAYERS, 0.6f, 1f);
	}

	/** A rock breaking into bouncing pieces. */
	public static void breakRock(ServerLevel level, Vec3 at, int count, BlockState block) {
		play(level, EarthFxKind.BREAK, at, Vec3.ZERO, count, block, -1);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.STONE_BREAK, SoundSource.PLAYERS, 1f, 0.8f);
	}

	/** Shockwave rows along the ground. {@code direction} must be flat and unit length. */
	public static void shockwave(ServerLevel level, Vec3 feet, Vec3 direction, float range, BlockState block) {
		play(level, EarthFxKind.SHOCKWAVE, feet, direction, range, block, -1);
	}

	// ---- weight: dust, thuds, rumbles and camera shake ----

	/** People within this many blocks feel the camera shake (weaker further away). */
	private static final double SHAKE_RANGE = 16;
	/** Shake strengths: wall and shockwave strong, pillar medium, a rock pop light. */
	public static final float SHAKE_STRONG = 1f, SHAKE_MEDIUM = 0.6f, SHAKE_LIGHT = 0.25f;

	/** A ring of dust and block bits around {@code at} (on the ground). */
	public static void dust(ServerLevel level, Vec3 at, float radius, BlockState block) {
		BlockParticleOption bits = new BlockParticleOption(ParticleTypes.BLOCK, EarthBlocks.looks(block));
		int n = Math.max(8, Math.round(radius * 14));
		for (int i = 0; i < n; i++) {
			double a = i * Math.PI * 2 / n;
			double x = at.x + Math.cos(a) * radius, z = at.z + Math.sin(a) * radius;
			level.sendParticles(bits, x, at.y + 0.1, z, 2, 0.1, 0.05, 0.1, 0.15);
			if (i % 2 == 0) level.sendParticles(ParticleTypes.DUST_PLUME, x, at.y + 0.1, z, 1, 0.05, 0.02, 0.05, 0.01);
		}
	}

	/** A deep crunch when earth starts to move. */
	public static void rumble(ServerLevel level, Vec3 at) {
		level.playSound(null, at.x, at.y, at.z, SoundEvents.DEEPSLATE_BREAK, SoundSource.PLAYERS, 1.2f, 0.5f);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GRAVEL_BREAK, SoundSource.PLAYERS, 1f, 0.55f);
	}

	/** A heavy slam when earth lands or settles: the sound, dust at the base and the camera shake. */
	public static void thud(ServerLevel level, Vec3 at, float dustRadius, BlockState block, float shake) {
		level.playSound(null, at.x, at.y, at.z, SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 0.9f, 0.6f);
		dust(level, at, dustRadius, block);
		if (shake > 0) shake(level, at, shake);
	}

	/** Shakes the camera of everyone close, weaker further away. */
	public static void shake(ServerLevel level, Vec3 at, float strength) {
		for (ServerPlayer p : level.players()) {
			double d = p.position().distanceTo(at);
			if (d > SHAKE_RANGE) continue;
			float s = (float) (strength * (1 - d / SHAKE_RANGE));
			if (s > 0.02f && ServerPlayNetworking.canSend(p, ModNetworking.EarthShake.TYPE)) ServerPlayNetworking.send(p, new ModNetworking.EarthShake(s));
		}
	}

	/**
	 * The earth for a shape is ripped up from around the spot: bursts of pieces from ground spots 1 to 7 blocks around
	 * {@code center}, each cracking as the pieces burst up through it, flying to {@code to} in {@code seconds}.
	 */
	public static void gatherAround(ServerLevel level, Vec3 center, Vec3 to, float seconds, EarthMaterials materials) {
		net.minecraft.util.RandomSource random = level.getRandom();
		for (int i = 0; i < 6; i++) {
			double a = random.nextDouble() * Math.PI * 2, d = 1 + random.nextDouble() * 6;
			Vec3 spot = new Vec3(center.x + Math.cos(a) * d, center.y + 1, center.z + Math.sin(a) * d);
			java.util.Optional<net.minecraft.core.BlockPos> ground = EarthSource.groundBelow(level, spot, 4);
			if (ground.isEmpty()) continue;
			BlockState state = level.getBlockState(ground.get());
			if (!EarthBlocks.isEarth(state)) state = materials.surface();
			Vec3 from = Vec3.atBottomCenterOf(ground.get().above());
			Cracks.crack(level, ground.get(), 10);
			play(level, EarthFxKind.GATHER, from, to, seconds, i % 3 == 0 ? materials.stone() : state, -1);
		}
	}
}
