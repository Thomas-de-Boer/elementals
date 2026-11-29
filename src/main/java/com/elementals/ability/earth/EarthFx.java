package com.elementals.ability.earth;

import com.elementals.earth.EarthBlocks;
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
}
