package com.elementals.test;

import com.elementals.chi.Chi;
import com.elementals.entity.TornadoShieldEntity;
import com.elementals.entity.WaterWallEntity;
import com.elementals.item.GliderStaffItem;
import com.elementals.item.ModItems;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * The air abilities and the Glider Staff, on flat ground away from the other checks. Run alone with
 * ELEMENTALS_TEST=air. See docs/Bending Styles/Air Abilities.md and docs/Items/Glider Staff.md.
 */
final class AirTests {
	private AirTests() {
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static int cow(ServerLevel level, double x, double y, double z) {
		Cow cow = EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
		// Not NoAI: a NoAI mob ignores all motion. Slowed right down so it stands still, but can still be pushed.
		cow.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, 20 * 600, 9, false, false));
		cow.setPos(x, y, z);
		level.addFreshEntity(cow);
		return cow.getId();
	}

	private static Cow cowById(ServerPlayer p, int id) {
		return (Cow) p.level().getEntity(id);
	}

	private static void fail(String message) {
		throw new AssertionError(message);
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext sp, TestServerContext server) {
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.teleportTo(p.getX() + 120, p.getY(), p.getZ());
			p.getInventory().clearContent();
		});
		server.runCommand("elementals style air @a");
		server.runCommand("gamemode survival @a");
		server.runCommand("elementals chi infinite @a");
		server.runCommand("elementals level 20 @a");
		sp.getConnection().waitForClientboundPackets();
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		ctx.getInput().lookAt(0, 0);
		ctx.waitTicks(2);
		double[] start = new double[3];
		int[] ids = new int[2];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			start[0] = p.getX();
			start[1] = p.getY();
			start[2] = p.getZ();
			// Choosing air gives the Glider Staff.
			if (!p.getInventory().contains(st -> st.getItem() instanceof GliderStaffItem)) fail("No Glider Staff after choosing air");
		});

		// Air Blast: the cow in the crosshair is hit and pushed away.
		server.runOnServer(s -> ids[0] = cow(player(s).level(), start[0], start[1], start[2] + 8));
		ctx.waitTicks(2);
		server.runCommand("elementals cast air_blast @a");
		ctx.waitTicks(3);
		ctx.takeScreenshot("elementals_air_blast");
		ctx.waitTicks(10);
		server.runOnServer(s -> {
			Cow cow = cowById(player(s), ids[0]);
			if (cow == null || cow.getHealth() >= cow.getMaxHealth()) fail("Air Blast didn't hit the cow");
			if (cow.getZ() < start[2] + 9) fail("Air Blast didn't push the cow away: z " + (cow.getZ() - start[2]));
			cow.discard();
		});

		// Air Swipe: a cow in front (a bit to the side) is hit, a cow behind isn't.
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ids[0] = cow(p.level(), start[0] + 2, start[1], start[2] + 4);
			ids[1] = cow(p.level(), start[0], start[1], start[2] - 4);
		});
		ctx.waitTicks(2);
		server.runCommand("elementals cast air_swipe @a");
		ctx.waitTicks(3);
		ctx.takeScreenshot("elementals_air_swipe");
		ctx.waitTicks(10);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			Cow front = cowById(p, ids[0]), back = cowById(p, ids[1]);
			if (front == null || front.getHealth() >= front.getMaxHealth()) fail("Air Swipe missed the cow in front");
			if (back == null || back.getHealth() < back.getMaxHealth()) fail("Air Swipe hit the cow behind");
			front.discard();
			back.discard();
		});

		// Air Jump: up and forward, and no fall damage on the landing.
		server.runOnServer(s -> player(s).setHealth(player(s).getMaxHealth()));
		server.runCommand("elementals cast air_jump @a");
		ctx.waitTicks(8);
		ctx.takeScreenshot("elementals_air_jump");
		server.runOnServer(s -> {
			double up = player(s).getY() - start[1];
			if (up < 2.5) fail("Air Jump only went " + up + " blocks up");
		});
		ctx.waitTicks(60);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			if (p.getZ() - start[2] < 3) fail("Air Jump only went " + (p.getZ() - start[2]) + " blocks forward");
			if (p.getHealth() < p.getMaxHealth()) fail("Fall damage after an Air Jump: " + p.getHealth());
			p.teleportTo(start[0], start[1], start[2]);
		});
		ctx.waitTicks(3);

		server.runCommand("elementals learn tornado @a");
		server.runCommand("elementals learn air_suction @a");
		server.runCommand("elementals learn tornado_shield @a");

		// Tornado: picks up the cow in front, spins it and throws it out (with damage).
		server.runOnServer(s -> ids[0] = cow(player(s).level(), start[0], start[1], start[2] + 6));
		// Aimed at the ground about 8 blocks out, so the tornado runs through the cow.
		ctx.getInput().lookAt(0, 11);
		ctx.waitTicks(2);
		server.runCommand("elementals cast tornado @a");
		double[] highest = {0};
		for (int i = 0; i < 12; i++) {
			ctx.waitTicks(4);
			if (i == 5) ctx.takeScreenshot("elementals_tornado");
			server.runOnServer(s -> {
				Cow cow = cowById(player(s), ids[0]);
				if (cow != null) highest[0] = Math.max(highest[0], cow.getY() - start[1]);
			});
		}
		// Bending anything else makes the tornado disappear.
		server.runCommand("elementals cast air_blast @a");
		ctx.waitTicks(2);
		server.runOnServer(s -> {
			if (!player(s).level().getEntitiesOfClass(com.elementals.entity.TornadoEntity.class, player(s).getBoundingBox().inflate(40)).isEmpty()) fail("The tornado stayed after bending something else");
		});
		ctx.waitTicks(80);
		server.runOnServer(s -> {
			Cow cow = cowById(player(s), ids[0]);
			if (highest[0] < 1.5) fail("Tornado didn't lift the cow: highest " + highest[0]);
			if (cow != null && cow.getHealth() >= cow.getMaxHealth()) fail("Tornado didn't hurt the cow");
			if (cow != null) cow.discard();
		});
		ctx.getInput().lookAt(0, 0);

		// Air Suction: pulls a dropped item to you.
		int[] item = new int[1];
		server.runOnServer(s -> player(s).teleportTo(start[0], start[1], start[2]));
		ctx.waitTicks(10);
		// 10 blocks in front of where you really stand (you may have drifted a little), aimed at its middle.
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ItemEntity drop = new ItemEntity(p.level(), p.getX(), p.getY(), p.getZ() + 10, new ItemStack(Items.DIAMOND));
			drop.setPickUpDelay(200);
			drop.setDeltaMovement(0, 0, 0);
			p.level().addFreshEntity(drop);
			item[0] = drop.getId();
		});
		ctx.getInput().lookAt(0, (float) Math.toDegrees(Math.atan((1.62 - 0.12) / 10)));
		ctx.waitTicks(10);
		server.runCommand("elementals cast air_suction @a");
		ctx.waitTicks(12);
		ctx.takeScreenshot("elementals_air_suction");
		ctx.waitTicks(28);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			// Pulled all the way and picked up.
			Entity drop = p.level().getEntity(item[0]);
			if (!p.getInventory().contains(st -> st.is(Items.DIAMOND))) fail("Air Suction didn't pick up the item: "
					+ (drop == null ? "gone" : drop.position().subtract(p.position()) + " alive " + drop.isAlive()));
			if (drop != null) drop.discard();
		});
		ctx.getInput().lookAt(0, 0);

		// Tornado Shield: held up, an arrow shot at you is spun up and flung out, and you aren't hit.
		int[] arrow = new int[1];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.setHealth(p.getMaxHealth());
			WaterWallEntity.startHolding(p);
		});
		server.runCommand("elementals cast tornado_shield @a");
		ctx.waitTicks(8);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			if (!TornadoShieldEntity.isHolding(p)) fail("No Tornado Shield while holding");
			if (!p.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS)) fail("No slowness with the Tornado Shield up");
			Arrow a = new Arrow(p.level(), start[0], p.getEyeY() - 0.3, start[2] + 9, new ItemStack(Items.ARROW), null);
			a.shoot(0, 0, -1, 1.6f, 0);
			p.level().addFreshEntity(a);
			arrow[0] = a.getId();
		});
		ctx.waitTicks(10);
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		ctx.waitTicks(2);
		ctx.takeScreenshot("elementals_tornado_shield");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		ctx.waitTicks(30);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			if (p.getHealth() < p.getMaxHealth()) fail("The arrow hit you through the Tornado Shield");
			Entity a = p.level().getEntity(arrow[0]);
			if (a != null && a.distanceTo(p) < 2.5 && a.getDeltaMovement().lengthSqr() < 0.01) fail("The arrow wasn't flung out");
			if (a != null) a.discard();
			WaterWallEntity.stopHolding(p);
		});
		ctx.waitTicks(3);
		server.runOnServer(s -> {
			if (TornadoShieldEntity.isHolding(player(s))) fail("Tornado Shield stayed after letting go");
		});

		// No air bending underwater: no chi used.
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			// Free chi off (the command is a toggle, and earlier checks may have left it either way).
			if (Chi.toggleInfinite(p)) Chi.toggleInfinite(p);
			Chi.fill(p);
			BlockPos feet = p.blockPosition();
			p.level().setBlock(feet, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
			p.level().setBlock(feet.above(), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
		});
		ctx.waitTicks(5);
		float[] chi = new float[1];
		server.runOnServer(s -> chi[0] = Chi.get(player(s)));
		server.runCommand("elementals cast air_blast @a");
		ctx.waitTicks(2);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			if (Chi.get(p) < chi[0]) fail("Air Blast worked underwater");
			BlockPos feet = BlockPos.containing(start[0], start[1], start[2]);
			p.level().setBlock(feet, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
			p.level().setBlock(feet.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
			p.teleportTo(start[0], start[1], start[2]);
		});
		ctx.waitTicks(5);

		checkStaff(ctx, sp, server, start);
		server.runCommand("elementals style water @a");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
	}

	/** The Glider Staff: an airbender glides with it, others don't; the boost uses chi with a cooldown; the hit. */
	private static void checkStaff(ClientGameTestContext ctx, TestSingleplayerContext sp, TestServerContext server, double[] start) {
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.GLIDER_STAFF));
			Chi.fill(p);
		});
		sp.getConnection().waitForClientboundPackets();

		// Staff hit: two cows in front are both hit and pushed; low damage.
		int[] ids = new int[2];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ids[0] = cow(p.level(), start[0] - 0.4, start[1], start[2] + 2.5);
			ids[1] = cow(p.level(), start[0] + 0.5, start[1], start[2] + 5.3);
		});
		ctx.getInput().lookAt(0, 15);
		ctx.waitTicks(3);
		// A real left click, the way a player does it.
		ctx.getInput().holdKey(options -> options.keyAttack);
		ctx.waitTicks(1);
		ctx.getInput().releaseKey(options -> options.keyAttack);
		ctx.waitTicks(10);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			for (int id : ids) {
				Cow cow = cowById(p, id);
				if (cow == null || cow.getHealth() >= cow.getMaxHealth()) fail("The staff hit missed a cow");
				if (cow.getMaxHealth() - cow.getHealth() > 1.01f) fail("The staff hit too hard: " + (cow.getMaxHealth() - cow.getHealth()));
				cow.discard();
			}
		});

		// A pig (small and low) 4 blocks ahead, looking straight ahead: the air still hits it.
		int[] pig = new int[1];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			net.minecraft.world.entity.animal.pig.Pig e = EntityTypes.PIG.create(p.level(), EntitySpawnReason.COMMAND);
			e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, 20 * 600, 9, false, false));
			e.setPos(start[0], start[1], start[2] + 4);
			p.level().addFreshEntity(e);
			pig[0] = e.getId();
		});
		ctx.getInput().lookAt(0, 0);
		ctx.waitTicks(15);
		ctx.getInput().holdKey(options -> options.keyAttack);
		ctx.waitTicks(1);
		ctx.getInput().releaseKey(options -> options.keyAttack);
		ctx.waitTicks(10);
		server.runOnServer(s -> {
			Entity e = player(s).level().getEntity(pig[0]);
			if (!(e instanceof net.minecraft.world.entity.LivingEntity l) || l.getHealth() >= l.getMaxHealth()) fail("The staff hit missed the pig");
			e.discard();
		});

		// Gliding: jump off high up, press space while falling.
		glideFrom(ctx, server, start);
		server.runOnServer(s -> {
			if (!player(s).isFallFlying()) fail("An airbender with the staff doesn't glide");
		});
		ctx.waitTicks(4);
		ctx.takeScreenshot("elementals_glider");
		// Boost: chi and a cooldown.
		float[] chi = new float[1];
		server.runOnServer(s -> chi[0] = Chi.get(player(s)));
		pressJump(ctx);
		ctx.waitTicks(3);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			// Chi refills in steps of a few points every 10 ticks, so allow one refill.
			if (Chi.get(p) > chi[0] - GliderStaffItem.BOOST_CHI + 4f) fail("The boost didn't use chi: " + (chi[0] - Chi.get(p)));
			if (!p.getCooldowns().isOnCooldown(p.getMainHandItem())) fail("No cooldown after the boost");
			chi[0] = Chi.get(p);
		});
		pressJump(ctx);
		ctx.waitTicks(3);
		server.runOnServer(s -> {
			if (Chi.get(player(s)) < chi[0] - 0.5f) fail("Boosted again during the cooldown");
			// No offhand while gliding on the staff: a firework there isn't used.
			ServerPlayer fp = player(s);
			fp.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.FIREWORK_ROCKET, 3));
			fp.gameMode.useItem(fp, fp.level(), fp.getOffhandItem(), InteractionHand.OFF_HAND);
			if (fp.getOffhandItem().getCount() != 3) fail("Used the offhand while gliding: " + fp.getOffhandItem().getCount() + " fireworks left");
			fp.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
			// No bending while gliding: firing a correct sequence does nothing.
			ServerPlayer p = player(s);
			float before = Chi.get(p);
			com.elementals.ability.AbilityHandler.perform(p, com.elementals.ability.Abilities.AIR_BLAST.sequence());
			if (Chi.get(p) < before - 0.5f) fail("Bent while gliding");
		});
		ctx.waitTicks(60);

		// The staff only works in the main hand: in the offhand it doesn't glide.
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.GLIDER_STAFF));
		});
		sp.getConnection().waitForClientboundPackets();
		glideFrom(ctx, server, start);
		server.runOnServer(s -> {
			if (player(s).isFallFlying()) fail("Glides with the staff in the offhand");
			player(s).setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
			// Caught before the long fall (or later checks would find you dead).
			player(s).teleportTo(start[0], start[1], start[2]);
			player(s).resetFallDistance();
		});
		ctx.waitTicks(60);

		// Not an airbender: just a stick.
		server.runCommand("elementals style water @a");
		server.runOnServer(s -> player(s).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.GLIDER_STAFF)));
		sp.getConnection().waitForClientboundPackets();
		glideFrom(ctx, server, start);
		server.runOnServer(s -> {
			if (player(s).isFallFlying()) fail("A non-airbender glides with the staff");
			player(s).teleportTo(start[0], start[1], start[2]);
			player(s).resetFallDistance();
		});
		ctx.waitTicks(60);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.setHealth(p.getMaxHealth());
			p.teleportTo(start[0], start[1], start[2]);
		});
	}

	private static void glideFrom(ClientGameTestContext ctx, TestServerContext server, double[] start) {
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.teleportTo(start[0], start[1] + 30, start[2]);
			p.setDeltaMovement(0, 0, 0);
		});
		ctx.getInput().lookAt(0, 10);
		ctx.waitTicks(8);
		pressJump(ctx);
		ctx.waitTicks(3);
	}

	private static void pressJump(ClientGameTestContext ctx) {
		ctx.getInput().holdKey(options -> options.keyJump);
		ctx.waitTicks(1);
		ctx.getInput().releaseKey(options -> options.keyJump);
	}
}
