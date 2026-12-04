package com.elementals.earth;

import com.elementals.Elementals;
import com.elementals.ability.earth.EarthFx;
import com.elementals.chi.Chi;
import com.elementals.entity.WaterWallEntity;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Tunnel: while a player holds left click, the earth in front of them opens (1 wide, 2 high, up to 2 blocks ahead).
 * The opened blocks close again once their digger is more than 3 blocks away and nobody stands in them, and no
 * blocks drop. They are saved with the world, so a crash or restart never leaves a hole.
 * See docs/Bending Styles/Earth Abilities/Tunnel.md.
 */
public final class Tunnels extends SavedData {
	/** Opened blocks close once their digger is farther away than this. */
	private static final double CLOSE_DISTANCE = 3.5;
	private static final float CHI_PER_SECOND = 3f;
	/** How far ahead it digs, in steps along the look direction. */
	private static final double[] STEPS = {0.5, 1.0, 1.5, 2.0};
	/** Looking up more than this (degrees) it reaches 3 blocks instead of 2 (suggested). */
	private static final float UP_PITCH = 30;
	private static final double[] UP_STEPS = {0.5, 1.0, 1.5, 2.0, 2.5, 3.0};
	/** Every this many ticks pieces fall off the earth in front while digging. */
	private static final int FALL_EVERY = 4;
	/** Night vision while digging, and how long it stays after. */
	private static final int SEE_TICKS = 220, SEE_AFTER_TICKS = 5 * 20;

	private record Opened(BlockPos pos, BlockState state, UUID digger) {
		static final Codec<Opened> CODEC = RecordCodecBuilder.create(i -> i.group(
				BlockPos.CODEC.fieldOf("pos").forGetter(Opened::pos),
				BlockState.CODEC.fieldOf("state").forGetter(Opened::state),
				UUIDUtil.CODEC.fieldOf("digger").forGetter(Opened::digger)
		).apply(i, Opened::new));
	}

	private static final Codec<Tunnels> CODEC = Opened.CODEC.listOf().xmap(Tunnels::new, t -> List.copyOf(t.opened.values()));
	private static final SavedDataType<Tunnels> TYPE = new SavedDataType<>(Elementals.id("tunnels"), Tunnels::new, CODEC, null);

	/** Players digging right now, with the ticks they have left. */
	private static final Map<UUID, Integer> DIGGING = new HashMap<>();

	private final Map<BlockPos, Opened> opened = new HashMap<>();

	private Tunnels() {
	}

	private Tunnels(List<Opened> list) {
		for (Opened o : list) opened.put(o.pos(), o);
	}

	public static Tunnels get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(TYPE);
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(Tunnels::tickDiggers);
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (level.getGameTime() % 5 == 0) get(level).closeBehind(level);
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> DIGGING.remove(handler.getPlayer().getUUID()));
	}

	/** Starts digging for at most {@code ticks}, while the player holds left click. */
	public static void start(ServerPlayer player, int ticks) {
		DIGGING.put(player.getUUID(), ticks);
	}

	/** True while the player is digging (chi doesn't refill then). */
	public static boolean isDigging(ServerPlayer player) {
		return DIGGING.containsKey(player.getUUID());
	}

	private static void tickDiggers(MinecraftServer server) {
		Iterator<Map.Entry<UUID, Integer>> it = DIGGING.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<UUID, Integer> e = it.next();
			ServerPlayer player = server.getPlayerList().getPlayer(e.getKey());
			int left = e.getValue() - 1;
			if (player == null || !player.isAlive() || left < 0 || !WaterWallEntity.holdsClick(player)
					|| !Chi.tryUse(player, CHI_PER_SECOND / 20f)) {
				it.remove();
				if (player != null) player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, SEE_AFTER_TICKS, 0, false, false, true));
				continue;
			}
			e.setValue(left);
			player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, SEE_TICKS, 0, false, false, true));
			get(player.level()).dig(player);
		}
	}

	/**
	 * Opens the earth in front of the player: a hole 3 wide and 3 high around the look direction, each of its 9 lines
	 * until a non-earth block. Looking up (more than 30 degrees) it reaches further, so the way up opens more than the
	 * way forward. Every few ticks pieces fall off the earth in front.
	 */
	private void dig(ServerPlayer player) {
		ServerLevel level = player.level();
		Vec3 look = player.getLookAngle();
		boolean up = player.getXRot() < -UP_PITCH;
		double[] steps = up ? UP_STEPS : STEPS;
		// The hole's cross-section: sideways (level) and "up" (square to the look and the sideways axis).
		double yaw = Math.toRadians(player.getYRot());
		Vec3 side = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
		Vec3 across = look.cross(side).normalize();
		if (across.y < 0) across = across.scale(-1);
		Vec3 center = player.position().add(0, 1.2, 0);
		for (int u = -1; u <= 1; u++) {
			for (int v = -1; v <= 1; v++) {
				Vec3 from = center.add(side.scale(u)).add(across.scale(v));
				for (double step : steps) {
					BlockPos pos = BlockPos.containing(from.add(look.scale(step)));
					BlockState state = level.getBlockState(pos);
					if (state.isAir() || opened.containsKey(pos)) continue;
					if (!EarthBlocks.isEarth(state)) break;
					opened.put(pos.immutable(), new Opened(pos.immutable(), state, player.getUUID()));
					level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
					EarthFx.crumble(level, Vec3.atCenterOf(pos), 4, state);
					setDirty();
				}
			}
		}
		// Pieces falling off the earth in front of you while you dig.
		if (player.tickCount % FALL_EVERY == 0) {
			for (double step = 0.5; step <= 4; step += 0.5) {
				Vec3 at = player.getEyePosition().add(look.scale(step));
				BlockState state = level.getBlockState(BlockPos.containing(at));
				if (state.isAir()) continue;
				if (EarthBlocks.isEarth(state)) EarthFx.crumble(level, at.subtract(look.scale(0.4)), 3, state);
				break;
			}
		}
	}

	/** Closes opened blocks whose digger is far enough away (or gone) and that nobody stands in. */
	private void closeBehind(ServerLevel level) {
		if (opened.isEmpty()) return;
		Iterator<Opened> it = opened.values().iterator();
		while (it.hasNext()) {
			Opened o = it.next();
			if (!level.isLoaded(o.pos())) continue;
			ServerPlayer digger = level.getServer().getPlayerList().getPlayer(o.digger());
			boolean near = digger != null && digger.level() == level && digger.position().distanceTo(Vec3.atCenterOf(o.pos())) <= CLOSE_DISTANCE;
			if (near) continue;
			if (!level.getEntitiesOfClass(Entity.class, new AABB(o.pos()), e -> !e.isSpectator() && !e.noPhysics).isEmpty()) continue;
			// Something else was put there meanwhile: leave it.
			if (level.getBlockState(o.pos()).isAir()) {
				level.setBlock(o.pos(), o.state(), Block.UPDATE_ALL);
				level.playSound(null, o.pos(), SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS, 0.5f, 0.8f);
			}
			it.remove();
			setDirty();
		}
	}

	/** Every block still open (for tests). */
	public List<BlockPos> openBlocks() {
		return new ArrayList<>(opened.keySet());
	}
}
