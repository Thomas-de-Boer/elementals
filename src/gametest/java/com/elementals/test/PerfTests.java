package com.elementals.test;

import com.elementals.client.water.VoxelStats;
import com.elementals.earth.EarthMaterials;
import com.elementals.entity.EarthShapeEntity;
import com.elementals.entity.EarthWallEntity;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Frame rate with many earth walls around you (ELEMENTALS_TEST=perf), at normal tick speed: walls raised one after
 * another (as a player would), all at once, then standing and walking. Logs the frame rate, the worst frame and the
 * bending cube numbers. Not a pass/fail check: it is for measuring (also with ELEMENTALS_JFR=1 for a profile).
 */
final class PerfTests {
	private PerfTests() {
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext sp, TestServerContext server) {
		server.runCommand("tick rate 20");
		server.runCommand("elementals style earth @a");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		ctx.getInput().lookAt(0, 10);
		sp.getConnection().waitForClientboundPackets();
		ctx.waitTicks(20);
		log(ctx, "no walls", 3);

		// One after another, one every 5 ticks (about as fast as a player can).
		List<double[]> spots = ring(server);
		ctx.runOnClient(mc -> VoxelStats.resetWorstFrame());
		for (int i = 0; i < spots.size(); i++) {
			double[] w = spots.get(i);
			server.runOnServer(s -> raise(s, w));
			ctx.waitTicks(5);
			if (i % 4 == 3) ctx.runOnClient(mc -> System.out.println("[perf] raising one by one: " + mc.getFps() + " fps, worst frame "
					+ String.format("%.1f", VoxelStats.resetWorstFrame()) + " ms, " + VoxelStats.summary()));
		}
		ctx.waitTicks(40);
		log(ctx, "walls, still", 4);

		// All of them again at once.
		server.runOnServer(s -> {
			for (EarthShapeEntity e : player(s).level().getEntitiesOfClass(EarthShapeEntity.class, player(s).getBoundingBox().inflate(30))) e.discard();
		});
		ctx.waitTicks(20);
		ctx.runOnClient(mc -> VoxelStats.resetWorstFrame());
		server.runOnServer(s -> {
			for (double[] w : spots) raise(s, w);
		});
		for (int i = 0; i < 6; i++) {
			ctx.waitTicks(5);
			ctx.runOnClient(mc -> System.out.println("[perf] all at once, +" + "ticks: " + mc.getFps() + " fps, worst frame "
					+ String.format("%.1f", VoxelStats.resetWorstFrame()) + " ms, " + VoxelStats.summary()));
		}
		ctx.waitTicks(20);
		log(ctx, "walls, still", 3);
		ctx.getInput().holdKey(options -> options.keyUp);
		log(ctx, "walls, walking", 3);
		ctx.getInput().releaseKey(options -> options.keyUp);
	}

	/** Spots for walls in 3 rings around the player: x, y, z, yaw. */
	private static List<double[]> ring(TestServerContext server) {
		List<double[]> spots = new ArrayList<>();
		server.runOnServer(s -> {
			Vec3 at = player(s).position();
			for (double r : new double[]{4, 7, 10}) {
				int n = (int) Math.round(2 * Math.PI * r / 3.2);
				for (int i = 0; i < n; i++) {
					double a = 2 * Math.PI * i / n;
					spots.add(new double[]{at.x + Math.cos(a) * r, at.y, at.z + Math.sin(a) * r, Math.toDegrees(Math.atan2(Math.cos(a), -Math.sin(a)))});
				}
			}
		});
		return spots;
	}

	private static void raise(MinecraftServer s, double[] w) {
		ServerPlayer p = player(s);
		p.level().addFreshEntity(EarthWallEntity.create(p.level(), new Vec3(w[0], w[1], w[2]), (float) w[3], 3, 20 * 600,
				EarthMaterials.of(Blocks.DIRT.defaultBlockState())));
	}

	private static ServerPlayer player(MinecraftServer s) {
		return s.getPlayerList().getPlayers().getFirst();
	}

	/** Logs the frame rate and cube numbers once a second for {@code seconds} seconds. */
	private static void log(ClientGameTestContext ctx, String what, int seconds) {
		for (int i = 0; i < seconds; i++) {
			ctx.waitTicks(20);
			ctx.runOnClient(mc -> System.out.println("[perf] " + what + ": " + mc.getFps() + " fps, " + VoxelStats.summary()));
		}
	}
}
