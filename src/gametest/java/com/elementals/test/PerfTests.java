package com.elementals.test;

import com.elementals.client.water.VoxelStats;
import com.elementals.earth.EarthMaterials;
import com.elementals.entity.EarthShapeEntity;
import com.elementals.entity.EarthWallEntity;
import com.elementals.entity.WaterWallEntity;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Frame rate with a lot of bending around you (ELEMENTALS_TEST=perf), at normal tick speed. Scenarios: earth walls
 * (one by one, all at once, standing, walking), a held fire stream, a crowd of fire (blasts, comets, dragons cast from
 * spots around you, as NPC benders would), tornadoes, water balls and thrown rocks. Each logs the frame rate, the worst
 * frame and the bending cube numbers, and a summary line at the end ("[perf] SUMMARY"). Not a pass/fail check: it is
 * for measuring (also with ELEMENTALS_JFR=1 for a profile). PERF_ONLY=walls,fire,... runs only some scenarios.
 */
final class PerfTests {
	private static final List<String> SUMMARY = new ArrayList<>();
	private static Vec3 center;

	private PerfTests() {
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext sp, TestServerContext server) {
		server.runCommand("tick rate 20");
		server.runCommand("elementals chi infinite @a");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		ctx.getInput().lookAt(0, 10);
		sp.getConnection().waitForClientboundPackets();
		ctx.waitTicks(20);
		server.runOnServer(s -> center = player(s).position());
		measure(ctx, "nothing", 3);

		if (wanted("walls")) walls(ctx, sp, server);
		if (wanted("fire")) fire(ctx, sp, server);
		if (wanted("air")) air(ctx, sp, server);
		if (wanted("water")) water(ctx, sp, server);
		if (wanted("rocks")) rocks(ctx, sp, server);
		if (wanted("ice")) ice(ctx, sp, server);
		if (wanted("mobs")) mobs(ctx, sp, server);

		System.out.println("[perf] SUMMARY");
		for (String line : SUMMARY) System.out.println("[perf] SUMMARY " + line);
	}

	private static boolean wanted(String scenario) {
		String only = System.getenv("PERF_ONLY");
		return only == null || List.of(only.split(",")).contains(scenario);
	}

	// ---- scenarios ----

	private static void walls(ClientGameTestContext ctx, TestSingleplayerContext sp, TestServerContext server) {
		style(ctx, sp, server, "earth");
		List<double[]> spots = wallRing();
		resetWorst(ctx);
		for (double[] w : spots) {
			server.runOnServer(s -> raise(s, w));
			ctx.waitTicks(5);
		}
		measure(ctx, "walls raised one by one (worst over the raising)", 0);
		ctx.waitTicks(40);
		measure(ctx, "42 walls standing", 4);
		ctx.takeScreenshot("elementals_perf_walls_standing");

		clear(server, EarthShapeEntity.class);
		ctx.waitTicks(20);
		resetWorst(ctx);
		server.runOnServer(s -> {
			for (double[] w : spots) raise(s, w);
		});
		measure(ctx, "42 walls raised at once", 2);
		ctx.getInput().holdKey(options -> options.keyUp);
		measure(ctx, "42 walls, walking", 2);
		ctx.getInput().releaseKey(options -> options.keyUp);
		clear(server, EarthShapeEntity.class);
		home(server);
	}

	private static void fire(ClientGameTestContext ctx, TestSingleplayerContext sp, TestServerContext server) {
		style(ctx, sp, server, "fire");
		resetWorst(ctx);
		server.runOnServer(s -> WaterWallEntity.startHolding(player(s)));
		server.runCommand("elementals cast fire_stream @a");
		ctx.waitTicks(10);
		measure(ctx, "fire stream held", 3);
		server.runOnServer(s -> WaterWallEntity.stopHolding(player(s)));
		ctx.waitTicks(20);

		// A crowd: 8 benders around you throwing fire at the middle.
		resetWorst(ctx);
		for (int round = 0; round < 3; round++) {
			for (int i = 0; i < 8; i++) {
				castFrom(ctx, server, i, 8, 10, i % 2 == 0 ? "fire_blast" : "fire_comet");
			}
			home(server);
			ctx.waitTicks(10);
		}
		measure(ctx, "fire crowd: 8 benders, blasts and comets", 3);
		ctx.waitTicks(40);
		resetWorst(ctx);
		for (int round = 0; round < 3; round++) {
			for (int i = 0; i < 8; i++) castFrom(ctx, server, i, 8, 40, i % 2 == 0 ? "fire_blast" : "fire_comet");
			home(server);
			ctx.waitTicks(10);
		}
		measure(ctx, "far fire crowd: 8 benders 40 blocks away", 3);
		for (int i = 0; i < 2; i++) castFrom(ctx, server, i, 2, 6, "dancing_dragon");
		home(server);
		measure(ctx, "fire: 2 dancing dragons", 4);
		ctx.waitTicks(60);
	}

	private static void air(ClientGameTestContext ctx, TestSingleplayerContext sp, TestServerContext server) {
		style(ctx, sp, server, "air");
		resetWorst(ctx);
		for (int i = 0; i < 4; i++) castFrom(ctx, server, i, 4, 8, "tornado");
		home(server);
		measure(ctx, "air: 4 tornadoes", 4);
		for (int i = 0; i < 8; i++) castFrom(ctx, server, i, 8, 8, "air_blast");
		home(server);
		measure(ctx, "air: 8 blasts", 2);
		ctx.waitTicks(60);
	}

	private static void water(ClientGameTestContext ctx, TestSingleplayerContext sp, TestServerContext server) {
		style(ctx, sp, server, "water");
		resetWorst(ctx);
		for (int round = 0; round < 2; round++) {
			for (int i = 0; i < 6; i++) {
				bucket(server);
				castFrom(ctx, server, i, 6, 8, "water_ball");
			}
		}
		home(server);
		measure(ctx, "water: 12 water balls", 3);
		for (int i = 0; i < 4; i++) {
			bucket(server);
			castFrom(ctx, server, i, 4, 8, "push_pull");
		}
		home(server);
		measure(ctx, "water: 4 push & pull waves", 3);
		ctx.waitTicks(40);
	}

	private static void rocks(ClientGameTestContext ctx, TestSingleplayerContext sp, TestServerContext server) {
		style(ctx, sp, server, "earth");
		resetWorst(ctx);
		for (int round = 0; round < 2; round++) {
			for (int i = 0; i < 8; i++) castFrom(ctx, server, i, 8, 9, "rock_throw");
		}
		home(server);
		measure(ctx, "earth: 16 thrown rocks", 3);
		ctx.waitTicks(40);
	}

	private static void ice(ClientGameTestContext ctx, TestSingleplayerContext sp, TestServerContext server) {
		style(ctx, sp, server, "water");
		server.runCommand("elementals learn ice_wall @a");
		sp.getConnection().waitForClientboundPackets();
		// 6 ice walls around you: raised and frozen the way a player does it, each from its own spot.
		for (int i = 0; i < 6; i++) {
			double a = 2 * Math.PI * i / 6;
			double x = center.x + Math.cos(a) * 3, z = center.z + Math.sin(a) * 3;
			server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f facing %.2f %.2f %.2f", x, center.y, z,
					center.x + Math.cos(a) * 9, center.y + 1, center.z + Math.sin(a) * 9));
			bucket(server);
			sp.getConnection().waitForClientboundPackets();
			ctx.waitTick();
			ctx.getInput().pressKey(com.elementals.client.ModKeys.BEND_3);
			ctx.getInput().pressKey(com.elementals.client.ModKeys.BEND_3);
			ctx.getInput().pressKey(com.elementals.client.ModKeys.BEND_1);
			ctx.waitTick();
			ctx.getInput().holdKey(options -> options.keyAttack);
			sp.getConnection().waitForServerboundPackets();
			ctx.waitTicks(14);
			if (i == 0) {
				resetWorst(ctx);
				measure(ctx, "water: 1 held water wall", 2);
			}
			ctx.getInput().pressKey(options -> options.keyUse);
			sp.getConnection().waitForServerboundPackets();
			ctx.waitTicks(2);
			ctx.getInput().releaseKey(options -> options.keyAttack);
			ctx.waitTicks(5);
		}
		home(server);
		ctx.waitTicks(20);
		resetWorst(ctx);
		measure(ctx, "ice: 6 frozen ice walls", 3);
		server.runOnServer(s -> System.out.println("[perf] ice walls standing: "
				+ player(s).level().getEntitiesOfClass(WaterWallEntity.class, player(s).getBoundingBox().inflate(30)).size()));
		clear(server, WaterWallEntity.class);
	}

	/** Server tick time with 80 cows walking around, without and then among 42 earth walls (their collisions). */
	private static void mobs(ClientGameTestContext ctx, TestSingleplayerContext sp, TestServerContext server) {
		style(ctx, sp, server, "earth");
		server.runOnServer(s -> {
			var level = player(s).level();
			java.util.Random random = new java.util.Random(7);
			for (int i = 0; i < 80; i++) {
				var cow = net.minecraft.world.entity.EntityTypes.COW.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
				if (cow == null) continue;
				double a = random.nextDouble() * Math.PI * 2, r = 2 + random.nextDouble() * 10;
				cow.setPos(center.x + Math.cos(a) * r, center.y, center.z + Math.sin(a) * r);
				level.addFreshEntity(cow);
			}
		});
		ctx.waitTicks(40);
		tickTime(ctx, server, "mobs: 80 cows, no walls");
		server.runOnServer(s -> {
			for (double[] w : wallRing()) raise(s, w);
		});
		ctx.waitTicks(40);
		tickTime(ctx, server, "mobs: 80 cows among 42 walls");
		clear(server, EarthShapeEntity.class);
		clear(server, net.minecraft.world.entity.animal.cow.Cow.class);
	}

	/** Logs the server's average tick time over 5 seconds (and the frame rate). */
	private static void tickTime(ClientGameTestContext ctx, TestServerContext server, String what) {
		long[] sum = new long[2];
		int[] frames = new int[1];
		ctx.runOnClient(mc -> frames[0] = VoxelStats.frames());
		long start = System.nanoTime();
		for (int i = 0; i < 10; i++) {
			ctx.waitTicks(10);
			server.runOnServer(s -> {
				sum[0] += s.getAverageTickTimeNanos();
				sum[1]++;
			});
		}
		ctx.runOnClient(mc -> {
			String line = String.format(Locale.ROOT, "%-46s %5.0f fps, server tick %5.2f ms", what,
					(VoxelStats.frames() - frames[0]) / ((System.nanoTime() - start) / 1.0E9), sum[0] / (double) sum[1] / 1.0E6);
			System.out.println("[perf] " + line);
			SUMMARY.add(line);
		});
	}

	// ---- helpers ----

	private static void style(ClientGameTestContext ctx, TestSingleplayerContext sp, TestServerContext server, String style) {
		home(server);
		server.runCommand("elementals style " + style + " @a");
		server.runCommand("elementals level 20 @a");
		sp.getConnection().waitForClientboundPackets();
		ctx.waitTicks(5);
	}

	/** Casts {@code ability} from spot {@code i} of {@code n} on a ring {@code r} around the middle, aimed at the middle. */
	private static void castFrom(ClientGameTestContext ctx, TestServerContext server, int i, int n, double r, String ability) {
		double a = 2 * Math.PI * i / n;
		double x = center.x + Math.cos(a) * r, z = center.z + Math.sin(a) * r;
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f facing %.2f %.2f %.2f", x, center.y, z, center.x, center.y + 1, center.z));
		ctx.waitTicks(1);
		server.runCommand("elementals cast " + ability + " @a");
		ctx.waitTicks(1);
	}

	/** Back in the middle, looking along the ring. */
	private static void home(TestServerContext server) {
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f facing %.2f %.2f %.2f", center.x, center.y, center.z, center.x, center.y + 1, center.z + 10));
	}

	/** A water bucket in hand (water abilities take their water from it). */
	private static void bucket(TestServerContext server) {
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.getInventory().setItem(p.getInventory().getSelectedSlot(), new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.WATER_BUCKET));
		});
	}

	private static void clear(TestServerContext server, Class<? extends Entity> type) {
		server.runOnServer(s -> {
			for (Entity e : player(s).level().getEntitiesOfClass(type, player(s).getBoundingBox().inflate(40))) e.discard();
		});
	}

	/** Spots for walls in 3 rings around the middle: x, y, z, yaw. */
	private static List<double[]> wallRing() {
		List<double[]> spots = new ArrayList<>();
		for (double r : new double[]{4, 7, 10}) {
			int n = (int) Math.round(2 * Math.PI * r / 3.2);
			for (int i = 0; i < n; i++) {
				double a = 2 * Math.PI * i / n;
				spots.add(new double[]{center.x + Math.cos(a) * r, center.y, center.z + Math.sin(a) * r, Math.toDegrees(Math.atan2(Math.cos(a), -Math.sin(a)))});
			}
		}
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

	private static void resetWorst(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> VoxelStats.resetWorstFrame());
	}

	/**
	 * Waits {@code seconds} seconds, then logs the frame rate over them, the worst frame since the last reset and the
	 * cube numbers; adds a line to the summary.
	 */
	private static void measure(ClientGameTestContext ctx, String what, int seconds) {
		int[] frames = new int[1];
		ctx.runOnClient(mc -> frames[0] = VoxelStats.frames());
		long start = System.nanoTime();
		if (seconds > 0) ctx.waitTicks(seconds * 20);
		ctx.runOnClient(mc -> {
			double s = (System.nanoTime() - start) / 1.0E9;
			String peaks = VoxelStats.peaks();
			String line = String.format(Locale.ROOT, "%-46s %5.0f fps, worst frame %6.1f ms, %s | build %s", what,
					seconds > 0 ? (VoxelStats.frames() - frames[0]) / s : Double.NaN, VoxelStats.resetWorstFrame(), peaks,
					VoxelStats.summary().replaceAll("^.*build ", "").replaceAll(", worst frame.*$", ""));
			System.out.println("[perf] " + line);
			SUMMARY.add(line);
		});
	}
}
