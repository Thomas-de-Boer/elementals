package com.elementals.test;

import com.elementals.ability.Abilities;
import com.elementals.ability.AbilityHandler;
import com.elementals.ability.FailureOutcome;
import com.elementals.chi.Chi;
import com.elementals.entity.FireStreamEntity;
import com.elementals.entity.WaterWallEntity;
import com.elementals.fire.FireStrength;
import com.elementals.fire.GroundFlames;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * The fire abilities, on flat ground away from the other checks. Run alone with ELEMENTALS_TEST=fire.
 * See docs/Bending Styles/Fire/Fire Abilities.md.
 */
final class FireTests {
	private FireTests() {
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	/** A cow that stands still but can be pushed and set on fire. */
	static int cow(ServerLevel level, double x, double y, double z) {
		Cow cow = EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
		cow.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20 * 600, 9, false, false));
		cow.setPos(x, y, z);
		level.addFreshEntity(cow);
		return cow.getId();
	}

	static Cow cowById(ServerPlayer p, int id) {
		return (Cow) p.level().getEntity(id);
	}

	static void fail(String message) {
		throw new AssertionError(message);
	}

	/** How many light blocks are within {@code r} blocks of {@code center} in a world copy. */
	static int lights(net.minecraft.world.level.Level level, BlockPos center, int r) {
		int n = 0;
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -r, -r), center.offset(r, r, r))) {
			if (level.getBlockState(pos).is(Blocks.LIGHT)) n++;
		}
		return n;
	}

	/** The book abilities: Fire Comet, Fire Daggers (with real clicks) and Dancing Dragon. Free chi is on. */
	private static void books(ClientGameTestContext ctx, TestSingleplayerContext sp, TestServerContext server, double[] start) {
		server.runCommand("elementals learn fire_comet @a");
		server.runCommand("elementals learn fire_daggers @a");
		server.runCommand("elementals learn dancing_dragon @a");
		int[] ids = new int[1];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.clearFire();
			p.setHealth(p.getMaxHealth());
			p.teleportTo(start[0], start[1], start[2]);
		});
		ctx.getInput().lookAt(0, 0);
		ctx.waitTicks(3);

		// Fire Comet: a slow ball that explodes at the cow, hurting it and setting it on fire.
		server.runOnServer(s -> ids[0] = cow(player(s).level(), start[0], start[1], start[2] + 10));
		ctx.waitTicks(2);
		server.runCommand("elementals cast fire_comet @a");
		ctx.getInput().lookAt(-60, -10);
		ctx.waitTicks(10);
		ctx.takeScreenshot("elementals_fire_comet");
		ctx.getInput().lookAt(-40, 10);
		ctx.waitTicks(14);
		ctx.takeScreenshot("elementals_fire_comet_falling");
		ctx.waitTicks(16);
		ctx.takeScreenshot("elementals_fire_comet_explosion");
		ctx.getInput().lookAt(0, 0);
		server.runOnServer(s -> {
			Cow cow = cowById(player(s), ids[0]);
			if (cow != null && (cow.getHealth() >= cow.getMaxHealth() || !cow.isOnFire())) fail("Fire Comet didn't hit the cow");
			if (cow != null) cow.discard();
			if (player(s).getHealth() < player(s).getMaxHealth()) fail("Fire Comet hurt you from 10 blocks");
		});
		ctx.waitTicks(70);

		// Fire Daggers: 4 darts; a plain left click throws one at the cow.
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		ctx.getInput().lookAt(0, 6);
		ctx.waitTicks(2);
		server.runCommand("elementals cast fire_daggers @a");
		ctx.waitTicks(4);
		ctx.takeScreenshot("elementals_fire_daggers_ignite");
		sp.getConnection().waitForClientboundPackets();
		server.runOnServer(s -> {
			if (com.elementals.fire.FireDaggers.count(player(s)) != 4) fail("Fire Daggers didn't give 4 darts");
			ids[0] = cow(player(s).level(), start[0], start[1], start[2] + 8);
		});
		ctx.getInput().lookAt(0, 6);
		ctx.waitTicks(5);
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		ctx.waitTicks(2);
		ctx.takeScreenshot("elementals_fire_daggers_hud");
		ctx.getInput().holdKey(options -> options.keyAttack);
		ctx.waitTicks(1);
		ctx.getInput().releaseKey(options -> options.keyAttack);
		ctx.waitTicks(8);
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		server.runOnServer(s -> {
			if (com.elementals.fire.FireDaggers.count(player(s)) != 3) fail("A click didn't throw a dart: " + com.elementals.fire.FireDaggers.count(player(s)) + " left");
			Cow cow = cowById(player(s), ids[0]);
			if (cow == null || cow.getHealth() >= cow.getMaxHealth() || !cow.isOnFire()) fail("The fire dart missed the cow");
			cow.discard();
		});
		ctx.getInput().lookAt(0, 0);
		ctx.waitTicks(3);

		// Dancing Dragon: the dragons rise, then lash the cow that comes close.
		server.runCommand("elementals cast dancing_dragon @a");
		ctx.waitTicks(15);
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		ctx.takeScreenshot("elementals_dancing_dragon_rise");
		ctx.waitTicks(25);
		server.runOnServer(s -> ids[0] = cow(player(s).level(), start[0] + 3, start[1], start[2] + 4));
		ctx.waitTicks(8);
		ctx.takeScreenshot("elementals_dancing_dragon");
		ctx.waitTicks(30);
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		server.runOnServer(s -> {
			Cow cow = cowById(player(s), ids[0]);
			if (cow == null || cow.getHealth() >= cow.getMaxHealth() || !cow.isOnFire()) fail("The dragons didn't lash the cow");
			cow.discard();
			if (player(s).getHealth() < player(s).getMaxHealth()) fail("The dragons hurt you");
			// End the guard now: they spiral up and explode high above.
			player(s).level().getEntitiesOfClass(com.elementals.entity.DancingDragonEntity.class, player(s).getBoundingBox().inflate(10)).forEach(com.elementals.entity.DancingDragonEntity::finish);
		});
		ctx.getInput().lookAt(0, -40);
		ctx.waitTicks(25);
		ctx.takeScreenshot("elementals_dancing_dragon_end");
		ctx.waitTicks(com.elementals.entity.DancingDragonEntity.END_TICKS - 25 + 2);
		ctx.takeScreenshot("elementals_dancing_dragon_explosion");
		ctx.waitTicks(3);
		server.runOnServer(s -> {
			if (!player(s).level().getEntitiesOfClass(com.elementals.entity.DancingDragonEntity.class, player(s).getBoundingBox().inflate(30)).isEmpty()) fail("The dragons didn't end");
			if (player(s).getHealth() < player(s).getMaxHealth()) fail("The dragons' explosion hurt you");
		});
		ctx.getInput().lookAt(0, 0);
		ctx.waitTicks(70);
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext sp, TestServerContext server) {
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.teleportTo(p.getX() - 120, p.getY(), p.getZ() + 60);
		});
		server.runCommand("elementals style fire @a");
		server.runCommand("gamemode survival @a");
		server.runCommand("time set day");
		server.runCommand("weather clear");
		server.runCommand("elementals level 20 @a");
		sp.getConnection().waitForChunksRender();
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		ctx.getInput().lookAt(0, 0);
		ctx.waitTicks(5);
		double[] start = new double[3];
		int[] ids = new int[2];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			start[0] = p.getX();
			start[1] = p.getY();
			start[2] = p.getZ();
			Chi.toggleInfinite(p);
			if (!Chi.toggleInfinite(p)) Chi.toggleInfinite(p); // make sure free chi is on
			// Strength: day, night, rain.
			if (FireStrength.of(p) != FireStrength.DAY) fail("Fire not at full strength by day");
		});
		server.runCommand("time set midnight");
		ctx.waitTicks(3);
		server.runOnServer(s -> {
			if (FireStrength.of(player(s)) != FireStrength.NIGHT) fail("Fire not at 80% at night");
		});
		server.runCommand("weather rain");
		// Rain fades in: it only counts once it is about 20% in.
		ctx.waitTicks(40);
		server.runOnServer(s -> {
			if (FireStrength.of(player(s)) != FireStrength.RAIN) fail("Fire not at 50% in rain at night: " + FireStrength.of(player(s)));
		});
		server.runCommand("weather clear");
		server.runCommand("time set day");
		ctx.waitTicks(40);

		// Fire Blast: hits the cow in the crosshair, sets it on fire, leaves ground flames.
		server.runOnServer(s -> ids[0] = cow(player(s).level(), start[0], start[1], start[2] + 8));
		ctx.waitTicks(2);
		server.runCommand("elementals cast fire_blast @a");
		// Turn after the cast, so the camera sees the path from the side (the cast is already on its way).
		ctx.getInput().lookAt(-55, 15);
		ctx.waitTicks(4);
		ctx.takeScreenshot("elementals_fire_blast");
		ctx.waitTicks(4);
		ctx.takeScreenshot("elementals_fire_flames");
		ctx.getInput().lookAt(0, 0);
		server.runOnServer(s -> {
			Cow cow = cowById(player(s), ids[0]);
			if (cow == null || cow.getHealth() >= cow.getMaxHealth()) fail("Fire Blast didn't hit the cow: cow " + (cow == null ? "gone" : cow.position().subtract(player(s).position())) + ", player y " + (player(s).getY() - start[1]) + " look " + player(s).getXRot() + "/" + player(s).getYRot() + " fire " + player(s).getRemainingFireTicks() + " chi " + Chi.get(player(s)));
			if (!cow.isOnFire()) fail("Fire Blast didn't set the cow on fire");
			if (!GroundFlames.anyNear(player(s).level(), cow.position(), 2)) fail("No ground flames where Fire Blast landed");
			cow.discard();
		});
		ctx.waitTicks(70);

		// Fire Blast with nothing in the way explodes at its full length (15.4 blocks at level 20): a cow just past the
		// end isn't in the cone, but the explosion reaches it.
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.clearFire();
			p.setHealth(p.getMaxHealth());
			ids[0] = cow(p.level(), start[0], start[1], start[2] + 16.3);
		});
		ctx.waitTicks(2);
		server.runCommand("elementals cast fire_blast @a");
		ctx.getInput().lookAt(-35, 5);
		ctx.waitTicks(7);
		ctx.takeScreenshot("elementals_fire_blast_cone");
		ctx.waitTicks(4);
		ctx.takeScreenshot("elementals_fire_blast_explosion");
		ctx.waitTicks(4);
		ctx.getInput().lookAt(0, 0);
		server.runOnServer(s -> {
			Cow cow = cowById(player(s), ids[0]);
			if (cow == null || cow.getHealth() >= cow.getMaxHealth() || !cow.isOnFire()) fail("Fire Blast's explosion at full length didn't reach the cow");
			cow.discard();
		});
		ctx.waitTicks(70);

		// Fire Arc: a ring all round: a cow in front and one behind are hit and burn, one far away isn't.
		int[] far = new int[1];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ids[0] = cow(p.level(), start[0] + 2.5, start[1], start[2] + 3);
			ids[1] = cow(p.level(), start[0], start[1], start[2] - 3.5);
			far[0] = cow(p.level(), start[0] - 9, start[1], start[2]);
		});
		ctx.waitTicks(2);
		server.runCommand("elementals cast fire_arc @a");
		ctx.getInput().lookAt(0, 55);
		ctx.waitTicks(3);
		ctx.takeScreenshot("elementals_fire_arc");
		ctx.waitTicks(3);
		ctx.takeScreenshot("elementals_fire_arc_ring");
		ctx.waitTicks(5);
		ctx.getInput().lookAt(0, 0);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			Cow front = cowById(p, ids[0]), back = cowById(p, ids[1]), away = cowById(p, far[0]);
			if (front == null || front.getHealth() >= front.getMaxHealth() || !front.isOnFire()) fail("Fire Arc missed the cow in front");
			if (back == null || back.getHealth() >= back.getMaxHealth() || !back.isOnFire()) fail("Fire Arc's ring missed the cow behind");
			if (away == null || away.getHealth() < away.getMaxHealth()) fail("Fire Arc hit the cow 9 blocks away");
			front.discard();
			back.discard();
			away.discard();
		});
		ctx.waitTicks(70);

		// Fire Stream: held, it burns the cow in front; it ends when you let go.
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ids[0] = cow(p.level(), start[0], start[1], start[2] + 4);
			WaterWallEntity.startHolding(p);
		});
		ctx.getInput().lookAt(0, 12);
		ctx.waitTicks(2);
		server.runCommand("elementals cast fire_stream @a");
		ctx.waitTicks(15);
		ctx.takeScreenshot("elementals_fire_stream");
		ctx.waitTicks(10);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			if (!FireStreamEntity.isHolding(p)) fail("No Fire Stream while holding");
			Cow cow = cowById(p, ids[0]);
			if (cow == null || cow.getHealth() >= cow.getMaxHealth() || !cow.isOnFire()) fail("Fire Stream didn't burn the cow");
			if (lights(p.level(), p.blockPosition(), 8) > 0) fail("The fire's light changed the real (server) world");
		});
		ctx.runOnClient(mc -> {
			if (lights(mc.level, mc.player.blockPosition(), 8) == 0) fail("The Fire Stream gives no light");
		});
		server.runOnServer(s -> WaterWallEntity.stopHolding(player(s)));
		ctx.waitTicks(3);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			if (FireStreamEntity.isHolding(p)) fail("Fire Stream stayed after letting go");
			Cow cow = cowById(p, ids[0]);
			if (cow != null) cow.discard();
		});
		ctx.getInput().lookAt(0, 0);
		ctx.waitTicks(70);

		// Fire Jet: up and forward, no fall damage.
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.clearFire();
			p.setHealth(p.getMaxHealth());
			p.teleportTo(start[0], start[1], start[2]);
		});
		ctx.waitTicks(2);
		server.runCommand("elementals cast fire_jet @a");
		ctx.waitTicks(5);
		ctx.takeScreenshot("elementals_fire_jet");
		server.runOnServer(s -> {
			double up = player(s).getY() - start[1];
			if (up < 1.5) fail("Fire Jet only went " + up + " blocks up");
		});
		ctx.waitTicks(50);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			if (p.getZ() - start[2] < 2.5) fail("Fire Jet only went " + (p.getZ() - start[2]) + " blocks forward");
			if (p.getHealth() < p.getMaxHealth()) fail("Hurt after a Fire Jet: " + p.getHealth());
			p.teleportTo(start[0], start[1], start[2]);
		});
		ctx.waitTicks(3);

		// Spill: a ring of ground flames that sets you on fire too.
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			AbilityHandler.forceOutcome(p, Abilities.FIRE_BLAST, FailureOutcome.SPILL);
			if (!p.isOnFire()) fail("The fire spill didn't set you on fire");
			p.clearFire();
		});
		ctx.waitTicks(3);
		ctx.takeScreenshot("elementals_fire_spill");
		ctx.waitTicks(70);

		books(ctx, sp, server, start);

		// No fire underwater: no chi used.
		float[] chi = new float[1];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			if (Chi.toggleInfinite(p)) Chi.toggleInfinite(p); // free chi off
			Chi.fill(p);
			BlockPos feet = p.blockPosition();
			p.level().setBlock(feet, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
			p.level().setBlock(feet.above(), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
		});
		ctx.waitTicks(5);
		server.runOnServer(s -> chi[0] = Chi.get(player(s)));
		server.runCommand("elementals cast fire_blast @a");
		ctx.waitTicks(2);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			if (Chi.get(p) < chi[0]) fail("Fire Blast worked underwater");
			BlockPos feet = BlockPos.containing(start[0], start[1], start[2]);
			p.level().setBlock(feet, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
			p.level().setBlock(feet.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		});
		ctx.waitTicks(3);

		// All the fire is out: no light blocks left behind.
		ctx.waitTicks(80);
		ctx.runOnClient(mc -> {
			int left = lights(mc.level, BlockPos.containing(start[0], start[1], start[2]), 24);
			if (left > 0) fail(left + " fire light blocks were left behind");
		});

		server.runCommand("elementals style water @a");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
	}
}
