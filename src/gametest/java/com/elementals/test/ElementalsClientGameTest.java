package com.elementals.test;

import com.elementals.ability.Abilities;
import com.elementals.ability.Ability;
import com.elementals.bending.BendingAttachments;
import com.elementals.chi.Chi;
import com.elementals.client.ClientBending;
import com.elementals.client.ModKeys;
import com.elementals.client.screen.SkillBookScreen;
import com.elementals.item.ModComponents;
import com.elementals.item.ModItems;
import com.elementals.item.SkillBookItem;
import com.elementals.water.WaterPouch;
import com.elementals.water.BentBlocks;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;

import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.client.CameraType;
import com.elementals.entity.ModEntities;
import com.elementals.entity.SpillWaveEntity;
import com.elementals.entity.WaterWallEntity;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Items;
import com.elementals.entity.IceShardEntity;
import com.elementals.entity.WaterBallEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.phys.Vec3;

/**
 * In-game checks: the pouch slot, the held Water Wall end to end (no water left behind), screenshots of the
 * water cube look,
 * and learning from a skill book. Run with ./gradlew runClientGameTest. Screenshots land in the run folder.
 */
public class ElementalsClientGameTest implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext ctx) {
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			TestServerContext server = sp.getServer();
			server.runCommand("elementals style water @a");
			server.runCommand("gamemode survival @a");
			server.runCommand("time set day");
			// The older checks expect the water via you and no circling water: level 20, and the route fixed.
			server.runCommand("elementals level 20 @a");
			com.elementals.ability.water.WaterAbility.forcedRoute = com.elementals.ability.water.WaterAbility.Route.VIA_YOU;
			sp.getConnection().waitForClientboundPackets();
			ctx.setScreen(() -> null);

			// ELEMENTALS_TEST=push_pull runs only that part (quicker when working on one thing).
			String only = System.getenv("ELEMENTALS_TEST");
			if ("orbit".equals(only)) {
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					p.level().setBlock(p.blockPosition().north(3).below(), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
				});
				com.elementals.ability.water.WaterAbility.forcedRoute = null;
				ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
				ctx.waitTicks(3);
				checkOrbitLook(ctx, sp, server);
				return;
			}
			if ("push_pull".equals(System.getenv("ELEMENTALS_TEST"))) {
				// A water source behind you (the full run has water from the earlier checks).
				server.runOnServer(s -> {
					ServerPlayer p = player(s);
					p.level().setBlock(p.blockPosition().north(3).below(), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
				});
				ctx.getInput().lookAt(0, 0);
				ctx.waitTicks(3);
				checkPushPull(ctx, sp, server);
				return;
			}

			checkPouchSlot(ctx, sp, server);
			checkWaterWall(ctx, sp, server);
			checkIceWall(ctx, sp, server);
			checkWaterWhip(ctx, sp, server);
			checkWaterLooks(ctx, sp, server);
			checkWaterLevels(ctx, sp, server);
			checkSkillBook(ctx, sp, server);
			checkEarthStarters(ctx, sp, server);
		}
	}

	/** Calls a non-public method (dev environment, so the names are the readable ones). */
	private static void callPrivate(Object target, Class<?> owner, String name, Class<?>[] types, Object... args) {
		try {
			Method method = owner.getDeclaredMethod(name, types);
			method.setAccessible(true);
			method.invoke(target, args);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError("Could not call " + name, e);
		}
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void checkPouchSlot(ClientGameTestContext ctx, TestSingleplayerContext sp, TestServerContext server) {
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			WaterPouch.setWorn(p, new ItemStack(ModItems.WATER_POUCH));
			p.inventoryMenu.broadcastChanges();
		});
		ctx.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
		ctx.waitTicks(5);
		ctx.runOnClient(mc -> {
			ItemStack shown = mc.player.inventoryMenu.getSlot(46).getItem();
			if (!shown.is(ModItems.WATER_POUCH)) throw new AssertionError("Pouch slot shows " + shown);
		});
		ctx.takeScreenshot("elementals_pouch_slot");

		// Creative inventory: the mixin that moves the slot must apply.
		ctx.setScreen(() -> null);
		server.runCommand("gamemode creative @a");
		sp.getConnection().waitForClientboundPackets();
		ctx.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
		ctx.waitTicks(5);
		// Switch to the "Survival Inventory" tab (simulated clicks don't reach screens in the test).
		ctx.runOnClient(mc -> callPrivate(mc.gui.screen(), CreativeModeInventoryScreen.class, "selectTab",
				new Class<?>[]{CreativeModeTab.class}, BuiltInRegistries.CREATIVE_MODE_TAB.getValue(CreativeModeTabs.INVENTORY)));
		ctx.waitTicks(3);
		ctx.takeScreenshot("elementals_creative_inventory");
		ctx.setScreen(() -> null);
		server.runCommand("gamemode survival @a");
		sp.getConnection().waitForClientboundPackets();
	}

	private static void checkWaterWall(ClientGameTestContext ctx, TestSingleplayerContext sp, TestServerContext server) {
		server.runCommand("elementals chi fill @a");
		sp.getConnection().waitForClientboundPackets();
		float[] chiBefore = new float[1];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			chiBefore[0] = Chi.get(p);
			// A water source to the side, so the stream from the source shows up.
			p.level().setBlock(p.blockPosition().east(4).below(), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
		});
		ctx.getInput().lookAt(0, 15);
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		ctx.runOnClient(mc -> ClientBending.select(Abilities.WATER_WALL));
		ctx.waitTick();
		ctx.getInput().pressKey(ModKeys.BEND_3);
		ctx.getInput().pressKey(ModKeys.BEND_3);
		ctx.getInput().pressKey(ModKeys.BEND_1);
		ctx.waitTick();
		ctx.runOnClient(mc -> {
			if (ClientBending.selected() != Abilities.WATER_WALL) throw new AssertionError("Selected " + ClientBending.selected());
			if (ClientBending.typed().size() != 3) throw new AssertionError("Typed " + ClientBending.typed());
		});
		// Fire and keep holding left click.
		ctx.getInput().holdKey(options -> options.keyAttack);
		sp.getConnection().waitForServerboundPackets();
		// The wall waits for the water from the source.
		server.runOnServer(s -> {
			if (!walls(player(s)).isEmpty()) throw new AssertionError("Wall rose before the water arrived");
		});
		ctx.waitTicks(2);
		ctx.takeScreenshot("elementals_water_wall_stream");
		ctx.waitTicks(12);

		float[] chiHeld = new float[1];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			float used = chiBefore[0] - Chi.get(p);
			// A little slack: chi still refills a bit while the water flies to the wall (before holding pauses it).
			if (used < Abilities.WATER_WALL.chiCost() - 1f || used > Abilities.WATER_WALL.chiCost() + 6f) {
				throw new AssertionError("Water Wall used " + used + " chi after holding a moment");
			}
			if (walls(p).isEmpty()) throw new AssertionError("No held Water Wall entity");
			chiHeld[0] = Chi.get(p);
		});
		ctx.waitTicks(20);
		ctx.takeScreenshot("elementals_water_wall_held");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			if (walls(p).isEmpty()) throw new AssertionError("Wall dropped while still holding");
			float drained = chiHeld[0] - Chi.get(p);
			// 5 per second, no regen while holding.
			if (drained < 4f || drained > 6f) throw new AssertionError("Holding for 1 s drained " + drained + " chi, expected 5");
			checkWallInFront(p);
		});

		// Attacks from the front: the arrow and the water ball are stopped, the ice shard breaks through.
		int[] shots = new int[3];
		float[] healthBefore = new float[1];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = p.level();
			healthBefore[0] = p.getHealth();
			Vec3 eye = p.getEyePosition();
			Vec3 from = eye.add(new Vec3(p.getLookAngle().x, 0, p.getLookAngle().z).normalize().scale(7));
			Vec3 dir = eye.subtract(from).normalize();
			Arrow arrow = new Arrow(level, from.x, from.y, from.z, new ItemStack(Items.ARROW), null);
			arrow.shoot(dir.x, dir.y, dir.z, 1.6f, 0);
			level.addFreshEntity(arrow);
			WaterBallEntity ball = new WaterBallEntity(ModEntities.WATER_BALL, level);
			ball.setPos(from.x + 0.5, from.y, from.z);
			ball.shoot(dir.x, dir.y, dir.z, 1.5f, 0);
			level.addFreshEntity(ball);
			shots[0] = arrow.getId();
			shots[1] = ball.getId();
		});
		ctx.waitTicks(12);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			Entity arrow = p.level().getEntity(shots[0]);
			if (arrow != null && walls(p).getFirst().pose().local(arrow.position()).z < 0) {
				throw new AssertionError("Arrow went through the front of the wall");
			}
			Entity ball = p.level().getEntity(shots[1]);
			if (ball != null && !ball.isRemoved()) throw new AssertionError("Water ball not stopped by the wall");
			if (p.getHealth() < healthBefore[0]) throw new AssertionError("Hurt through the wall");
			if (arrow != null) arrow.discard();

			// Ice breaks through.
			ServerLevel level = p.level();
			Vec3 eye = p.getEyePosition();
			Vec3 from = eye.add(new Vec3(p.getLookAngle().x, 0, p.getLookAngle().z).normalize().scale(7));
			Vec3 dir = eye.subtract(from).normalize();
			LivingEntity shooter = (LivingEntity) level.getEntity(cow(level, from.x, from.y - 1.5, from.z));
			IceShardEntity shard = new IceShardEntity(shooter, level, 4f);
			healthBefore[0] = p.getHealth();
			shard.setPos(from.x, from.y, from.z);
			shard.shoot(dir.x, dir.y, dir.z, 2f, 0);
			level.addFreshEntity(shard);
			shots[2] = shard.getId();
		});
		ctx.waitTicks(12);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			Entity shard = p.level().getEntity(shots[2]);
			if (shard != null && !shard.isRemoved()) throw new AssertionError("Ice shard didn't get through to the player");
			float lost = healthBefore[0] - p.getHealth();
			if (Math.abs(lost - 2f) > 0.5f) throw new AssertionError("Ice shard through the wall did " + lost + " damage, expected half (2)");
			p.level().getEntitiesOfClass(Cow.class, p.getBoundingBox().inflate(12)).forEach(Entity::discard);
			p.setHealth(p.getMaxHealth());
		});

		// Turn and tilt: the wall follows.
		ctx.getInput().lookAt(90, 45);
		ctx.waitTicks(5);
		ctx.takeScreenshot("elementals_water_wall_turned");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			checkWallInFront(p);
			WaterWallEntity wall = walls(p).getFirst();
			if (wall.getY() > p.getEyeY() - 1) throw new AssertionError("Wall not tilted down: wall y " + wall.getY() + ", eye y " + p.getEyeY());
		});

		// Under a low ceiling: the wall squishes against it instead of poking out on top.
		BlockPos[] ceiling = new BlockPos[1];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ceiling[0] = BlockPos.containing(p.getX(), p.getEyeY() + 1, p.getZ());
			for (int x = -5; x <= -1; x++) {
				for (int z = -3; z <= 3; z++) {
					p.level().setBlock(ceiling[0].offset(x, 0, z), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
				}
			}
		});
		ctx.getInput().lookAt(90, 0);
		ctx.waitTicks(5);
		ctx.takeScreenshot("elementals_water_wall_ceiling");
		server.runOnServer(s -> {
			for (int x = -5; x <= -1; x++) {
				for (int z = -3; z <= 3; z++) {
					player(s).level().setBlock(ceiling[0].offset(x, 0, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
				}
			}
		});

		// Looking straight at a block close by: the wall presses against it instead of vanishing inside it.
		BlockPos[] facing = new BlockPos[1];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			facing[0] = BlockPos.containing(p.getX() - 2, p.getEyeY(), p.getZ());
			for (int y = -1; y <= 1; y++) {
				for (int z = -2; z <= 2; z++) {
					p.level().setBlock(facing[0].offset(0, y, z), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
				}
			}
		});
		ctx.getInput().lookAt(90, 0);
		ctx.waitTicks(5);
		ctx.takeScreenshot("elementals_water_wall_at_block");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			WaterWallEntity wall = walls(p).getFirst();
			if (!p.level().getBlockState(BlockPos.containing(wall.position())).isAir()) {
				throw new AssertionError("Wall middle is inside a block at " + wall.position());
			}
			for (int y = -1; y <= 1; y++) {
				for (int z = -2; z <= 2; z++) {
					p.level().setBlock(facing[0].offset(0, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
				}
			}
		});

		// Let go: the wall falls and is gone, with no water left behind.
		ctx.getInput().releaseKey(options -> options.keyAttack);
		sp.getConnection().waitForServerboundPackets();
		ctx.waitTicks(4);
		ctx.takeScreenshot("elementals_water_wall_drop");
		ctx.waitTicks(20);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			if (!walls(p).isEmpty()) throw new AssertionError("Wall still there after letting go");
			BlockPos feet = p.blockPosition();
			for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-3, 0, -3), feet.offset(3, 3, 3))) {
				if (!p.level().getFluidState(pos).isEmpty()) throw new AssertionError("Water left behind at " + pos);
			}
		});
		ctx.getInput().lookAt(0, 15);

		// A quick click (no holding): the wall rises when the water arrives and falls right away.
		server.runCommand("elementals chi fill @a");
		sp.getConnection().waitForClientboundPackets();
		ctx.getInput().pressKey(ModKeys.BEND_3);
		ctx.getInput().pressKey(ModKeys.BEND_3);
		ctx.getInput().pressKey(ModKeys.BEND_1);
		ctx.waitTick();
		ctx.getInput().pressKey(options -> options.keyAttack);
		sp.getConnection().waitForServerboundPackets();
		ctx.waitTicks(30);
		server.runOnServer(s -> {
			if (!walls(player(s)).isEmpty()) throw new AssertionError("Wall stayed up after a quick click");
		});
	}

	/** The held wall must sit where the player is looking. */
	private static void checkWallInFront(ServerPlayer p) {
		WaterWallEntity wall = walls(p).getFirst();
		Vec3 expected = WaterWallEntity.poseFor(p, 1).center();
		if (wall.position().distanceTo(expected) > 0.6) {
			throw new AssertionError("Wall at " + wall.position() + ", expected in front of the player at " + expected);
		}
	}

	private static List<WaterWallEntity> walls(ServerPlayer p) {
		return p.level().getEntitiesOfClass(WaterWallEntity.class, p.getBoundingBox().inflate(8));
	}

	/** The whip hits a few ticks after the click, once the water has arrived. Screenshot of it below the view. */
	private static void checkWaterWhip(ClientGameTestContext ctx, TestSingleplayerContext sp, TestServerContext server) {
		server.runCommand("elementals chi fill @a");
		int[] target = new int[1];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			target[0] = cow(p.level(), p.getX(), p.getY(), p.getZ() + 4);
		});
		sp.getConnection().waitForClientboundPackets();
		ctx.getInput().lookAt(0, 12);
		ctx.runOnClient(mc -> ClientBending.select(Abilities.WATER_WHIP));
		ctx.waitTick();
		ctx.getInput().pressKey(ModKeys.BEND_1);
		ctx.getInput().pressKey(ModKeys.BEND_1);
		ctx.getInput().pressKey(ModKeys.BEND_2);
		ctx.waitTick();
		ctx.getInput().pressKey(options -> options.keyAttack);
		sp.getConnection().waitForServerboundPackets();
		server.runOnServer(s -> {
			LivingEntity cow = (LivingEntity) player(s).level().getEntity(target[0]);
			if (cow.getHealth() < cow.getMaxHealth()) throw new AssertionError("Whip hit before the water arrived");
		});
		ctx.waitTicks(14);
		ctx.takeScreenshot("elementals_water_whip");
		server.runOnServer(s -> {
			LivingEntity cow = (LivingEntity) player(s).level().getEntity(target[0]);
			if (cow.getHealth() >= cow.getMaxHealth()) throw new AssertionError("Whip never hit the cow");
			cow.discard();
		});
		ctx.waitTicks(20);

		// The debug command runs a failure outcome on purpose: a backfire hurts you once the water arrives.
		float[] health = new float[1];
		server.runOnServer(s -> health[0] = player(s).getHealth());
		server.runCommand("elementals fail water_whip backfire @a");
		ctx.waitTicks(15);
		server.runOnServer(s -> {
			if (player(s).getHealth() >= health[0]) throw new AssertionError("/elementals fail water_whip backfire did nothing");
			player(s).setHealth(player(s).getMaxHealth());
		});

		// Debug dummies: a target, and a turret whose water balls hit you without damage.
		server.runCommand("elementals dummy @a");
		server.runCommand("elementals dummy turret water_ball @a");
		server.runOnServer(s -> health[0] = player(s).getHealth());
		ctx.waitTicks(70);
		ctx.takeScreenshot("elementals_dummies");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			long dummies = p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(16),
					e -> e.entityTags().contains("elementals_dummy")).size();
			if (dummies != 2) throw new AssertionError("Expected 2 dummies, found " + dummies);
			if (p.getHealth() < health[0]) throw new AssertionError("The turret's water ball did damage");
		});
		server.runCommand("elementals dummy remove @a");
		ctx.waitTicks(2);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			if (!p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(16),
					e -> e.entityTags().contains("elementals_dummy")).isEmpty()) throw new AssertionError("Dummies not removed");
		});

		// Turret shots really hit (knockback, no bouncing off) but do no damage.
		for (String shot : new String[] {"arrow", "water_ball"}) {
			double[] start = new double[2];
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				p.setHealth(p.getMaxHealth());
				start[0] = p.getX();
				start[1] = p.getZ();
			});
			server.runCommand("elementals dummy turret " + shot + " @a");
			ctx.waitTicks(75);
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				if (p.getHealth() < p.getMaxHealth()) throw new AssertionError("The turret's " + shot + " did damage");
				double moved = Math.hypot(p.getX() - start[0], p.getZ() - start[1]);
				if (moved < 0.3) throw new AssertionError("The turret's " + shot + " did not knock the player back (moved " + moved + ")");
				p.teleportTo(start[0], p.getY(), start[1]);
			});
			server.runCommand("elementals dummy remove @a");
			ctx.waitTicks(2);
		}

		// Whip again and move while the water is on its way: the stream should follow the player.
		server.runCommand("elementals chi fill @a");
		sp.getConnection().waitForClientboundPackets();
		ctx.getInput().pressKey(ModKeys.BEND_1);
		ctx.getInput().pressKey(ModKeys.BEND_1);
		ctx.getInput().pressKey(ModKeys.BEND_2);
		ctx.waitTick();
		ctx.getInput().pressKey(options -> options.keyAttack);
		sp.getConnection().waitForServerboundPackets();
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.teleportTo(p.getX() - 2, p.getY(), p.getZ());
		});
		sp.getConnection().waitForClientboundPackets();
		ctx.waitTick();
		ctx.takeScreenshot("elementals_water_follows_player");
		ctx.waitTicks(20);
	}

	private static com.elementals.bending.BendingData data(ServerPlayer p) {
		return BendingAttachments.get(p);
	}

	/**
	 * Ability levels and where the water comes from: XP and spillover, the bender level, weaker at level 1,
	 * straight from the source, the circling water, the held bucket, and the pouch on the hip.
	 */
	private static void checkWaterLevels(ClientGameTestContext ctx, TestSingleplayerContext sp, TestServerContext server) {
		Vec3[] source = new Vec3[1];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.teleportTo(p.getX() + 40, p.getY(), p.getZ());
			BlockPos water = p.blockPosition().east(4).below();
			p.level().setBlock(water, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
			source[0] = Vec3.atCenterOf(water);
		});
		server.runCommand("elementals chi infinite @a");
		ctx.getInput().lookAt(0, 0);
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		ctx.waitTicks(3);

		// XP: a correct cast gives the ability 10, the other water abilities 2.
		int[] before = new int[2];
		server.runOnServer(s -> {
			before[0] = data(player(s)).xp(Abilities.PUSH_PULL.id());
			before[1] = data(player(s)).xp(Abilities.WATER_WHIP.id());
		});
		server.runCommand("elementals cast push_pull @a");
		ctx.waitTicks(20);
		server.runOnServer(s -> {
			int gained = data(player(s)).xp(Abilities.PUSH_PULL.id()) - before[0];
			int spill = data(player(s)).xp(Abilities.WATER_WHIP.id()) - before[1];
			if (gained != 10) throw new AssertionError("Push & Pull got " + gained + " XP for a cast, expected 10");
			if (spill != 2) throw new AssertionError("Water Whip got " + spill + " XP from a Push & Pull cast, expected 2");
		});

		// Bender level: the average of the best 5.
		server.runCommand("elementals level 10 @a");
		server.runCommand("elementals level water_whip 35 @a");
		server.runOnServer(s -> {
			int level = data(player(s)).level();
			// Known here: Push & Pull, Whip, Water Wall + Ice Wall (one shared level), Ball: 35, three 10s and an empty slot (1).
			if (level != 13) throw new AssertionError("Bender level " + level + ", expected 13 (35, three 10s and an empty slot)");
		});

		// Water Wall and Ice Wall share one level.
		server.runCommand("elementals level ice_wall 22 @a");
		server.runOnServer(s -> {
			int wall = data(player(s)).abilityLevel(Abilities.WATER_WALL.id());
			if (wall != 22) throw new AssertionError("Water Wall level " + wall + " after setting Ice Wall to 22, expected the shared 22");
		});
		server.runCommand("elementals level water_wall 10 @a");

		// Level 1 is much weaker than level 50: the same Push & Pull at a cow.
		float[] lost = new float[2];
		for (int i = 0; i < 2; i++) {
			int level = i == 0 ? 1 : 50;
			int slot = i;
			int[] cow = new int[1];
			server.runCommand("elementals level push_pull " + level + " @a");
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				cow[0] = cow(p.level(), p.getX(), p.getY(), p.getZ() + 3);
			});
			server.runCommand("elementals cast push_pull @a");
			ctx.waitTicks(25);
			server.runOnServer(s -> {
				Cow c = cowById(player(s), cow[0]);
				lost[slot] = c.getMaxHealth() - c.getHealth();
				c.discard();
			});
		}
		if (!(lost[0] > 0 && lost[0] < lost[1] * 0.6)) throw new AssertionError("Level 1 did " + lost[0] + " damage, level 50 did " + lost[1]);

		// Straight from the source: the ball starts at the water, not at you.
		com.elementals.ability.water.WaterAbility.forcedRoute = com.elementals.ability.water.WaterAbility.Route.DIRECT;
		server.runCommand("elementals level 10 @a");
		server.runCommand("elementals cast water_ball @a");
		ctx.waitTicks(6);
		ctx.takeScreenshot("elementals_water_direct");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			List<WaterBallEntity> balls = p.level().getEntitiesOfClass(WaterBallEntity.class, p.getBoundingBox().inflate(20));
			if (balls.isEmpty()) throw new AssertionError("No water ball from the source");
			WaterBallEntity ball = balls.getFirst();
			if (ball.distanceToSqr(source[0]) >= ball.distanceToSqr(p.getEyePosition())) throw new AssertionError("Water ball didn't come from the source");
		});
		com.elementals.ability.water.WaterAbility.forcedRoute = com.elementals.ability.water.WaterAbility.Route.VIA_YOU;
		ctx.waitTicks(20);

		// Circling water at level 30: picked up on the first key, used when firing, dropped when switching away.
		server.runCommand("elementals level water_whip 30 @a");
		sp.getConnection().waitForClientboundPackets();
		ctx.runOnClient(mc -> ClientBending.select(Abilities.WATER_WHIP));
		ctx.waitTick();
		ctx.getInput().pressKey(ModKeys.BEND_1);
		sp.getConnection().waitForServerboundPackets();
		ctx.waitTicks(12);
		ctx.takeScreenshot("elementals_water_orbit");
		server.runOnServer(s -> {
			if (com.elementals.entity.WaterOrbitEntity.of(player(s)).isEmpty()) throw new AssertionError("No circling water after the first key at level 30");
		});
		ctx.getInput().pressKey(ModKeys.BEND_1);
		ctx.getInput().pressKey(ModKeys.BEND_2);
		ctx.waitTick();
		ctx.getInput().pressKey(options -> options.keyAttack);
		sp.getConnection().waitForServerboundPackets();
		ctx.waitTicks(3);
		server.runOnServer(s -> {
			if (com.elementals.entity.WaterOrbitEntity.of(player(s)).isPresent()) throw new AssertionError("Circling water still there after firing");
		});
		ctx.waitTicks(15);
		ctx.getInput().pressKey(ModKeys.BEND_1);
		sp.getConnection().waitForServerboundPackets();
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> ClientBending.select(Abilities.WATER_BALL));
		sp.getConnection().waitForServerboundPackets();
		ctx.waitTicks(3);
		server.runOnServer(s -> {
			if (com.elementals.entity.WaterOrbitEntity.of(player(s)).isPresent()) throw new AssertionError("Circling water stayed after switching ability");
		});
		checkOrbitLook(ctx, sp, server);

		// The bucket only counts in your hand, and the cast empties it. Far from any water, no pouch.
		ItemStack[] pouch = new ItemStack[1];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.teleportTo(p.getX() + 40, p.getY(), p.getZ());
			pouch[0] = WaterPouch.worn(p);
			WaterPouch.setWorn(p, ItemStack.EMPTY);
			p.getInventory().setItem(0, ItemStack.EMPTY);
			p.getInventory().setItem(1, new ItemStack(Items.WATER_BUCKET));
			p.getInventory().setSelectedSlot(0);
		});
		sp.getConnection().waitForClientboundPackets();
		ctx.waitTicks(3);
		server.runCommand("elementals cast water_ball @a");
		ctx.waitTicks(15);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			if (!p.level().getEntitiesOfClass(WaterBallEntity.class, p.getBoundingBox().inflate(30)).isEmpty()) throw new AssertionError("A bucket in the hotbar still worked");
			p.getInventory().setSelectedSlot(1);
		});
		sp.getConnection().waitForClientboundPackets();
		ctx.waitTicks(3);
		server.runCommand("elementals cast water_ball @a");
		ctx.waitTicks(12);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			if (!p.getMainHandItem().is(Items.BUCKET)) throw new AssertionError("Held bucket not emptied, holding " + p.getMainHandItem());
			p.getInventory().setItem(1, ItemStack.EMPTY);
			p.getInventory().setSelectedSlot(0);
			WaterPouch.setWorn(p, pouch[0].isEmpty() ? new ItemStack(ModItems.WATER_POUCH) : pouch[0]);
		});
		sp.getConnection().waitForClientboundPackets();
		ctx.waitTicks(5);

		// The pouch on the hip.
		ctx.runOnClient(mc -> {
			if (!WaterPouch.shown(mc.player)) throw new AssertionError("Worn pouch isn't known on the client");
			mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
		});
		ctx.waitTicks(3);
		ctx.takeScreenshot("elementals_pouch_on_hip");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));

		// Freeze on water: frozen right where you aim, at once (nothing is picked up first).
		server.runCommand("elementals learn freeze @a");
		server.runCommand("elementals level freeze 20 @a");
		BlockPos[] pool = new BlockPos[1];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			pool[0] = p.blockPosition().south(5).below();
			for (int x = -1; x <= 1; x++) {
				for (int z = 0; z <= 2; z++) p.level().setBlock(pool[0].offset(x, 0, z), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
			}
		});
		ctx.getInput().lookAt(0, 15);
		ctx.waitTicks(3);
		server.runCommand("elementals cast freeze @a");
		ctx.waitTick();
		server.runOnServer(s -> {
			if (!player(s).level().getBlockState(pool[0].south(1)).is(Blocks.ICE)) throw new AssertionError("Freeze didn't freeze the water right away");
		});
		// Freeze on a mob: the water flies straight from the source to it and it is encased.
		int[] cow = new int[1];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			cow[0] = cow(p.level(), p.getX() + 0.5, p.getY(), p.getZ() - 4);
			cowById(p, cow[0]).setNoAi(false);
			p.level().setBlock(p.blockPosition().east(3).below(), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
		});
		ctx.getInput().lookAt(180, 15);
		ctx.waitTicks(3);
		server.runCommand("elementals cast freeze @a");
		ctx.waitTicks(14);
		ctx.takeScreenshot("elementals_freeze_mob");
		server.runOnServer(s -> {
			Cow c = cowById(player(s), cow[0]);
			if (!c.hasEffect(MobEffects.SLOWNESS)) throw new AssertionError("Freeze didn't freeze the cow");
			c.discard();
		});
		server.runCommand("elementals forget freeze @a");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		server.runCommand("elementals level 20 @a");
		server.runCommand("elementals chi infinite @a");
		ctx.waitTicks(3);
	}


	/**
	 * The circling ring at level 50 (a double ring, 3 blocks out, crossing in front) and how it unspools into a whip,
	 * and drops into Push &amp; Pull. Needs water nearby and the camera behind you.
	 */
	private static void checkOrbitLook(ClientGameTestContext ctx, TestSingleplayerContext sp, TestServerContext server) {
		// Put the levels back afterwards: the rest of the test expects them.
		int[] levels = new int[2];
		server.runOnServer(s -> {
			levels[0] = data(player(s)).abilityLevel(Abilities.WATER_WHIP.id());
			levels[1] = data(player(s)).abilityLevel(Abilities.PUSH_PULL.id());
		});
		server.runCommand("elementals chi infinite @a");
		ctx.getInput().lookAt(0, 25);
		for (Ability ability : new Ability[] {Abilities.WATER_WHIP, Abilities.PUSH_PULL}) {
			String name = ability.id().getPath();
			server.runCommand("elementals level " + name + " 50 @a");
			sp.getConnection().waitForClientboundPackets();
			ctx.runOnClient(mc -> ClientBending.select(ability));
			ctx.waitTick();
			ctx.getInput().pressKey(ModKeys.BEND_1);
			sp.getConnection().waitForServerboundPackets();
			if (ability == Abilities.WATER_WHIP) {
				// The water flies to the ring and spools in.
				for (int i = 0; i < 4; i++) {
					ctx.waitTicks(3);
					ctx.takeScreenshot("elementals_orbit_in_" + i);
				}
				ctx.waitTicks(20);
				ctx.takeScreenshot("elementals_orbit_50");
			} else {
				ctx.waitTicks(20);
			}
			for (int i = 1; i < ability.sequence().size(); i++) ctx.getInput().pressKey(ModKeys.forBendKey(ability.sequence().get(i)));
			ctx.waitTick();
			ctx.getInput().pressKey(options -> options.keyAttack);
			sp.getConnection().waitForServerboundPackets();
			for (int i = 0; i < 3; i++) {
				ctx.waitTicks(2);
				ctx.takeScreenshot("elementals_orbit_" + name + "_" + i);
			}
			ctx.waitTicks(20);
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				if (!p.level().getEntitiesOfClass(com.elementals.entity.WaterOrbitEntity.class, p.getBoundingBox().inflate(10)).isEmpty()) {
					throw new AssertionError("The ring is still there after unspooling into " + name);
				}
			});
		}
		ctx.getInput().lookAt(0, 0);
		server.runCommand("elementals level water_whip " + levels[0] + " @a");
		server.runCommand("elementals level push_pull " + levels[1] + " @a");
	}

	/** Screenshots of the water ball, and the spill wave running over a step up (stops) and into a trench (splashes, no puddle). */
	private static void checkWaterLooks(ClientGameTestContext ctx, TestSingleplayerContext sp, TestServerContext server) {
		server.runCommand("elementals chi fill @a");
		sp.getConnection().waitForClientboundPackets();
		ctx.runOnClient(mc -> ClientBending.select(Abilities.WATER_BALL));
		ctx.waitTick();
		ctx.getInput().pressKey(ModKeys.BEND_2);
		ctx.getInput().pressKey(ModKeys.BEND_3);
		ctx.waitTick();
		ctx.getInput().pressKey(options -> options.keyAttack);
		sp.getConnection().waitForServerboundPackets();
		ctx.waitTicks(7);
		ctx.takeScreenshot("elementals_water_ball");
		ctx.waitTicks(30);

		checkPushPull(ctx, sp, server);


		// A step up 3 blocks to the east, and a 1-deep trench 2 blocks to the west.
		int[] cows = new int[2];
		Vec3[] center = new Vec3[1];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			BlockPos feet = p.blockPosition().north(10);
			p.teleportTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
			ServerLevel level = p.level();
			for (int z = -6; z <= 6; z++) {
				level.setBlock(feet.offset(3, 0, z), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
				level.setBlock(feet.offset(-2, -1, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
			}
			cows[0] = cow(level, feet.getX() + 4.5, feet.getY(), feet.getZ() + 0.5);
			cows[1] = cow(level, feet.getX() - 1.5, feet.getY() - 1, feet.getZ() + 0.5);
			center[0] = new Vec3(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
		});
		sp.getConnection().waitForClientboundPackets();
		ctx.getInput().lookAt(0, 60);
		ctx.waitTicks(5);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			SpillWaveEntity wave = new SpillWaveEntity(ModEntities.SPILL_WAVE, p.level());
			wave.setPos(center[0]);
			p.level().addFreshEntity(wave);
		});
		boolean[] trenchSlowed = new boolean[1];
		for (int i = 0; i < 34; i++) {
			ctx.waitTick();
			server.runOnServer(s -> {
				ServerLevel level = player(s).level();
				LivingEntity behindStep = (LivingEntity) level.getEntity(cows[0]);
				LivingEntity inTrench = (LivingEntity) level.getEntity(cows[1]);
				if (behindStep.hasEffect(MobEffects.SLOWNESS)) throw new AssertionError("The wave went up the step");
				if (inTrench.hasEffect(MobEffects.SLOWNESS)) trenchSlowed[0] = true;
			});
			if (i == 18) ctx.takeScreenshot("elementals_spill_wave");
		}
		if (!trenchSlowed[0]) throw new AssertionError("The wave never reached the cow in the trench");
		server.runOnServer(s -> {
			ServerLevel level = player(s).level();
			for (int id : cows) level.getEntity(id).discard();
		});
		ctx.waitTicks(20);
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
	}

	/** Push & Pull: the big wave, a 2-high wall that stops it, and a wide 1-block step crossed straight and diagonally. */
	private static void checkPushPull(ClientGameTestContext ctx, TestSingleplayerContext sp, TestServerContext server) {
		// Push & Pull: the big wave, from behind, early and halfway; a cow at the side of the wider end is hit too.
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		int[] sideCow = new int[1];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			Vec3 flat = new Vec3(p.getLookAngle().x, 0, p.getLookAngle().z).normalize();
			Vec3 at = p.position().add(flat.scale(10)).add(new Vec3(-flat.z, 0, flat.x).scale(2.2));
			sideCow[0] = cow(p.level(), at.x, p.getY(), at.z);
		});
		server.runCommand("elementals chi fill @a");
		server.runCommand("elementals cast push_pull @a");
		ctx.waitTicks(9);
		ctx.takeScreenshot("elementals_push_pull");
		ctx.waitTicks(6);
		ctx.takeScreenshot("elementals_push_pull_far");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			if (p.level().getEntitiesOfClass(com.elementals.entity.WaterPuddleEntity.class, p.getBoundingBox().inflate(20)).isEmpty()) {
				throw new AssertionError("Push & Pull left no puddles");
			}
		});
		ctx.waitTicks(20);
		server.runOnServer(s -> {
			Entity cow = player(s).level().getEntity(sideCow[0]);
			if (!(cow instanceof Cow c) || c.getHealth() >= c.getMaxHealth()) throw new AssertionError("Push & Pull missed a cow inside the wider end of the wave");
			cow.discard();
		});

		// A wall 2 blocks high stops the wave (the cow behind it is safe); a 1-block step only makes it smaller.
		BlockPos[] wallAt = new BlockPos[1];
		int[] waveCows = new int[2];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			Vec3 flat = new Vec3(p.getLookAngle().x, 0, p.getLookAngle().z).normalize();
			Vec3 side = new Vec3(-flat.z, 0, flat.x);
			for (int w = -4; w <= 4; w++) {
				for (int y = 0; y < 2; y++) {
					BlockPos pos = BlockPos.containing(p.position().add(flat.scale(5)).add(side.scale(w * 0.5))).above(y);
					p.level().setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
				}
			}
			wallAt[0] = BlockPos.containing(p.position().add(flat.scale(5)));
			Vec3 at = p.position().add(flat.scale(8));
			waveCows[0] = cow(p.level(), at.x, p.getY(), at.z);
		});
		server.runCommand("elementals chi fill @a");
		server.runCommand("elementals cast push_pull @a");
		ctx.waitTicks(14);
		ctx.takeScreenshot("elementals_push_pull_wall");
		ctx.waitTicks(20);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			Cow c = cowById(p, waveCows[0]);
			if (c == null || c.getHealth() < c.getMaxHealth()) throw new AssertionError("Push & Pull went over a 2-high wall");
			c.discard();
			// Lower the wall to a 1-block step running on to the end, with a cow on top.
			Vec3 flat = new Vec3(p.getLookAngle().x, 0, p.getLookAngle().z).normalize();
			Vec3 side = new Vec3(-flat.z, 0, flat.x);
			for (int w = -24; w <= 24; w++) {
				BlockPos top = BlockPos.containing(p.position().add(flat.scale(5)).add(side.scale(w * 0.5))).above(1);
				p.level().setBlock(top, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
				// Wide (12 blocks), so the diagonal wave also runs up it.
				for (int d = 5; d <= 9; d++) {
					p.level().setBlock(BlockPos.containing(p.position().add(flat.scale(d)).add(side.scale(w * 0.5))), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
				}
			}
			Vec3 at = p.position().add(flat.scale(8));
			waveCows[1] = cow(p.level(), at.x, p.getY() + 1, at.z);
		});
		// Looking down a bit, so the screenshots show the wave going up the step over your head.
		ctx.getInput().lookAt(0, 40);
		ctx.waitTicks(2);
		server.runCommand("elementals chi fill @a");
		server.runCommand("elementals cast push_pull @a");
		ctx.waitTicks(5);
		for (int i = 0; i < 5; i++) {
			ctx.waitTicks(2);
			ctx.takeScreenshot("elementals_push_pull_step_" + i);
		}
		ctx.waitTicks(20);
		// The same step, crossed diagonally: the wave gets lower over the block corners, no strips cut out.
		ctx.getInput().lookAt(35, 40);
		ctx.waitTicks(2);
		server.runCommand("elementals chi fill @a");
		server.runCommand("elementals cast push_pull @a");
		ctx.waitTicks(5);
		for (int i = 0; i < 5; i++) {
			ctx.waitTicks(2);
			ctx.takeScreenshot("elementals_push_pull_diagonal_" + i);
		}
		ctx.getInput().lookAt(0, 0);
		ctx.waitTicks(20);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			Cow c = cowById(p, waveCows[1]);
			if (c == null || c.getHealth() >= c.getMaxHealth()) throw new AssertionError("Push & Pull didn't get up a 1-block step");
			c.discard();
			Vec3 flat = new Vec3(p.getLookAngle().x, 0, p.getLookAngle().z).normalize();
			Vec3 side = new Vec3(-flat.z, 0, flat.x);
			for (int w = -24; w <= 24; w++) {
				for (int d = 5; d <= 9; d++) {
					p.level().setBlock(BlockPos.containing(p.position().add(flat.scale(d)).add(side.scale(w * 0.5))), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
				}
			}
		});
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
	}

	/**
	 * Frozen water melts from the outside in: it cracks first, then each block melts on its own, and it is all water
	 * again in the end. The melt times are moved up (by reflection) so the test doesn't wait 30 seconds.
	 */
	private static void checkFreezeMelting(ClientGameTestContext ctx, TestSingleplayerContext sp, TestServerContext server) {
		BlockPos[] pool = new BlockPos[1];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = p.level();
			pool[0] = p.blockPosition().offset(-2, -1, 3);
			BentBlocks bent = BentBlocks.get(level);
			for (int x = 0; x < 5; x++) {
				for (int z = 0; z < 5; z++) {
					BlockPos pos = pool[0].offset(x, 0, z);
					level.setBlock(pos, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
					double dist = Math.hypot(x - 2, z - 2);
					bent.freeze(level, pos, (int) Math.round((1 - dist / 3) * 50));
				}
			}
			try {
				// Melt in about 2.5 seconds instead of 30, keeping the outside-in order.
				var field = BentBlocks.class.getDeclaredField("entries");
				field.setAccessible(true);
				@SuppressWarnings("unchecked") var entries = (java.util.Map<BlockPos, Object>) field.get(bent);
				Class<?> entryClass = entries.values().iterator().next().getClass();
				var ctor = entryClass.getDeclaredConstructors()[0];
				ctor.setAccessible(true);
				var kind = entryClass.getDeclaredMethod("kind");
				var expires = entryClass.getDeclaredMethod("expires");
				kind.setAccessible(true);
				expires.setAccessible(true);
				long shift = BentBlocks.ICE_TICKS - 50;
				for (var e : List.copyOf(entries.entrySet())) {
					entries.put(e.getKey(), ctor.newInstance(e.getKey(), kind.invoke(e.getValue()), (long) expires.invoke(e.getValue()) - shift));
				}
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
		ctx.getInput().lookAt(0, 40);
		ctx.waitTicks(62);
		ctx.takeScreenshot("elementals_freeze_melting");
		ctx.waitTicks(80);
		server.runOnServer(s -> {
			ServerLevel level = player(s).level();
			for (int x = 0; x < 5; x++) {
				for (int z = 0; z < 5; z++) {
					BlockPos pos = pool[0].offset(x, 0, z);
					if (!level.getBlockState(pos).is(Blocks.WATER)) throw new AssertionError("Frozen water didn't melt back at " + pos);
					level.setBlock(pos, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
				}
			}
		});
		ctx.waitTicks(5);
	}

	/** Types Water Wall and fires it, holding left click, and waits for the water to arrive. */
	private static void raiseWall(ClientGameTestContext ctx, TestSingleplayerContext sp, TestServerContext server) {
		server.runCommand("elementals chi fill @a");
		sp.getConnection().waitForClientboundPackets();
		ctx.runOnClient(mc -> ClientBending.select(Abilities.WATER_WALL));
		ctx.waitTick();
		ctx.getInput().pressKey(ModKeys.BEND_3);
		ctx.getInput().pressKey(ModKeys.BEND_3);
		ctx.getInput().pressKey(ModKeys.BEND_1);
		ctx.waitTick();
		ctx.getInput().holdKey(options -> options.keyAttack);
		sp.getConnection().waitForServerboundPackets();
		ctx.waitTicks(14);
	}

	/** Right click, the way a player does it. */
	private static void rightClick(ClientGameTestContext ctx, TestSingleplayerContext sp) {
		ctx.getInput().pressKey(options -> options.keyUse);
		sp.getConnection().waitForServerboundPackets();
		ctx.waitTicks(2);
	}

	private static WaterWallEntity onlyWall(ServerPlayer p) {
		List<WaterWallEntity> list = walls(p);
		if (list.size() != 1) throw new AssertionError("Expected one wall, found " + list.size());
		return list.getFirst();
	}

	/** Shoots at the wall from its front (side +1) or from behind it, the owner's side (side -1). */
	private static void shootAtWall(ServerLevel level, WaterWallEntity wall, int side, boolean shard) {
		WaterWallEntity.Pose pose = wall.frozenPose();
		// Level shots (the wall's forward points down a little, which would start them underground).
		Vec3 flat = new Vec3(pose.forward().x, 0, pose.forward().z).normalize();
		Vec3 from = pose.center().add(flat.scale(side * (side > 0 ? 5 : 1.4)));
		Vec3 dir = flat.scale(-side);
		if (shard) {
			LivingEntity shooter = (LivingEntity) level.getEntity(cow(level, from.x, from.y - 30, from.z));
			IceShardEntity s = new IceShardEntity(shooter, level, 0);
			s.setPos(from.x, from.y, from.z);
			s.shoot(dir.x, dir.y, dir.z, 2f, 0);
			level.addFreshEntity(s);
		} else {
			Arrow arrow = new Arrow(level, from.x, from.y, from.z, new ItemStack(Items.ARROW), null);
			arrow.setBaseDamage(0);
			arrow.shoot(dir.x, dir.y, dir.z, 1.6f, 0);
			level.addFreshEntity(arrow);
		}
	}

	/** Ice Wall: right click freezes the held Water Wall; it stays, is solid, cracks, breaks, and comes back on right click. */
	private static void checkIceWall(ClientGameTestContext ctx, TestSingleplayerContext sp, TestServerContext server) {
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		ctx.getInput().lookAt(0, 15);

		// Without the book, right click does nothing to the wall.
		server.runCommand("elementals forget ice_wall @a");
		raiseWall(ctx, sp, server);
		rightClick(ctx, sp);
		server.runOnServer(s -> {
			if (onlyWall(player(s)).state() != WaterWallEntity.State.HELD) throw new AssertionError("Froze without the Ice Wall book");
		});
		ctx.getInput().releaseKey(options -> options.keyAttack);
		ctx.waitTicks(15);

		// With the book: freeze, let go, and it stays where it is.
		server.runCommand("elementals learn ice_wall @a");
		sp.getConnection().waitForClientboundPackets();
		raiseWall(ctx, sp, server);
		rightClick(ctx, sp);
		ctx.getInput().releaseKey(options -> options.keyAttack);
		sp.getConnection().waitForServerboundPackets();
		ctx.waitTicks(5);
		Vec3[] frozenAt = new Vec3[1];
		server.runOnServer(s -> {
			WaterWallEntity wall = onlyWall(player(s));
			if (wall.state() != WaterWallEntity.State.FROZEN) throw new AssertionError("Wall not frozen, but " + wall.state());
			frozenAt[0] = wall.position();
		});
		server.runCommand("elementals chi 10 @a");
		ctx.getInput().lookAt(90, -10);
		ctx.waitTicks(40);
		ctx.getInput().lookAt(0, 15);
		ctx.waitTicks(3);
		ctx.takeScreenshot("elementals_ice_wall");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			WaterWallEntity wall = onlyWall(p);
			if (wall.state() != WaterWallEntity.State.FROZEN) throw new AssertionError("Ice wall gone after letting go: " + wall.state());
			if (wall.position().distanceTo(frozenAt[0]) > 1.0E-3) throw new AssertionError("Ice wall moved with the player");
			if (Chi.get(p) <= 10) throw new AssertionError("Chi doesn't refill while the ice wall stands");
		});

		// Solid: walking into it stops you on your side.
		ctx.getInput().holdKey(options -> options.keyUp);
		ctx.waitTicks(30);
		ctx.getInput().releaseKey(options -> options.keyUp);
		ctx.waitTicks(3);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			double z = onlyWall(p).frozenPose().local(p.position()).z;
			if (z > -WaterWallEntity.HALF_DEPTH + 0.05) throw new AssertionError("Walked into or through the ice wall (local z " + z + ")");
		});

		// Hits: an ice shard from behind is stopped too (a full hit), arrows from the front are a third each.
		server.runOnServer(s -> shootAtWall(player(s).level(), onlyWall(player(s)), -1, true));
		ctx.waitTicks(10);
		for (int i = 0; i < 3; i++) {
			server.runOnServer(s -> shootAtWall(player(s).level(), onlyWall(player(s)), 1, false));
			ctx.waitTicks(8);
		}
		ctx.takeScreenshot("elementals_ice_wall_cracked");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			WaterWallEntity wall = onlyWall(p);
			if (wall.damage() != WaterWallEntity.BIG_HIT + 3 * WaterWallEntity.SMALL_HIT) {
				throw new AssertionError("Ice wall damage " + wall.damage() + " after a shard and 3 arrows");
			}
			if (wall.state() != WaterWallEntity.State.FROZEN) throw new AssertionError("Ice wall broke too early");
			p.level().getEntitiesOfClass(Cow.class, p.getBoundingBox().inflate(48)).forEach(Entity::discard);
			p.level().getEntitiesOfClass(Arrow.class, p.getBoundingBox().inflate(16)).forEach(Entity::discard);
		});

		// Call it back while holding left click: caught, held again, and the cracks are gone once it freezes again.
		server.runCommand("elementals chi fill @a");
		ctx.getInput().holdKey(options -> options.keyAttack);
		ctx.waitTick();
		rightClick(ctx, sp);
		server.runOnServer(s -> {
			WaterWallEntity.State state = onlyWall(player(s)).state();
			// A short flight may already be over.
			if (state != WaterWallEntity.State.RETURNING && state != WaterWallEntity.State.HELD) throw new AssertionError("Not flying back after right click: " + state);
		});
		ctx.waitTicks(10);
		ctx.takeScreenshot("elementals_ice_wall_recall");
		ctx.waitTicks(20);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			if (onlyWall(p).state() != WaterWallEntity.State.HELD) throw new AssertionError("Not caught: " + onlyWall(p).state());
			checkWallInFront(p);
		});
		rightClick(ctx, sp);
		ctx.getInput().releaseKey(options -> options.keyAttack);
		sp.getConnection().waitForServerboundPackets();
		ctx.waitTicks(3);
		server.runOnServer(s -> {
			WaterWallEntity wall = onlyWall(player(s));
			if (wall.state() != WaterWallEntity.State.FROZEN || wall.damage() != 0) throw new AssertionError("Not repaired: " + wall.state() + ", damage " + wall.damage());
		});

		// Nearly built while flying back: a right click already freezes it.
		ctx.getInput().holdKey(options -> options.keyAttack);
		ctx.waitTick();
		rightClick(ctx, sp);
		int[] total = new int[1];
		server.runOnServer(s -> total[0] = onlyWall(player(s)).returnTicks());
		ctx.waitTicks(Math.max(0, total[0] - 6));
		rightClick(ctx, sp);
		server.runOnServer(s -> {
			WaterWallEntity wall = onlyWall(player(s));
			if (wall.state() != WaterWallEntity.State.FROZEN) throw new AssertionError("Couldn't freeze the nearly built wall: " + wall.state());
		});
		ctx.getInput().releaseKey(options -> options.keyAttack);
		sp.getConnection().waitForServerboundPackets();
		ctx.waitTicks(3);

		// Three ice shards break it.
		for (int i = 0; i < 3; i++) {
			server.runOnServer(s -> shootAtWall(player(s).level(), onlyWall(player(s)), 1, true));
			ctx.waitTicks(8);
		}
		ctx.waitTicks(2);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			for (WaterWallEntity w : walls(p)) {
				if (w.state() == WaterWallEntity.State.FROZEN) throw new AssertionError("Ice wall still standing after 3 shards");
			}
			p.level().getEntitiesOfClass(Cow.class, p.getBoundingBox().inflate(48)).forEach(Entity::discard);
		});
		ctx.waitTicks(20);

		// Call it back without holding: it flies back and drops.
		raiseWall(ctx, sp, server);
		rightClick(ctx, sp);
		ctx.getInput().releaseKey(options -> options.keyAttack);
		sp.getConnection().waitForServerboundPackets();
		ctx.waitTicks(3);
		rightClick(ctx, sp);
		ctx.waitTicks(50);
		server.runOnServer(s -> {
			if (!walls(player(s)).isEmpty()) throw new AssertionError("Called-back wall didn't drop without holding");
		});

		// Pushed into the ground, then frozen: the ice keeps the squished shape. Then it melts after its time.
		ctx.getInput().lookAt(0, 55);
		raiseWall(ctx, sp, server);
		rightClick(ctx, sp);
		ctx.getInput().releaseKey(options -> options.keyAttack);
		sp.getConnection().waitForServerboundPackets();
		ctx.waitTicks(5);
		ctx.getInput().lookAt(0, 20);
		ctx.waitTicks(2);
		ctx.takeScreenshot("elementals_ice_wall_ground");
		server.runOnServer(s -> {
			WaterWallEntity wall = onlyWall(player(s));
			if (wall.state() != WaterWallEntity.State.FROZEN) throw new AssertionError("Ground wall not frozen");
			try {
				var field = WaterWallEntity.class.getDeclaredField("stateTicks");
				field.setAccessible(true);
				field.setInt(wall, WaterWallEntity.ICE_TICKS);
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
		ctx.waitTicks(2);
		server.runOnServer(s -> {
			for (WaterWallEntity w : walls(player(s))) {
				if (w.state() == WaterWallEntity.State.FROZEN) throw new AssertionError("Ice wall didn't melt after its time");
			}
		});
		ctx.waitTicks(18);
		ctx.takeScreenshot("elementals_ice_wall_melting");
		ctx.waitTicks(30);
		server.runOnServer(s -> {
			if (!walls(player(s)).isEmpty()) throw new AssertionError("Melting ice wall still there after melting");
		});

		checkFreezeMelting(ctx, sp, server);

		// Raising a new Water Wall melts the old ice wall.
		ctx.getInput().lookAt(0, 15);
		raiseWall(ctx, sp, server);
		rightClick(ctx, sp);
		ctx.getInput().releaseKey(options -> options.keyAttack);
		sp.getConnection().waitForServerboundPackets();
		ctx.waitTicks(3);
		ctx.getInput().lookAt(180, 15);
		raiseWall(ctx, sp, server);
		server.runOnServer(s -> {
			for (WaterWallEntity w : walls(player(s))) {
				if (w.state() == WaterWallEntity.State.FROZEN) throw new AssertionError("Old ice wall still stands after raising a new wall");
			}
		});
		ctx.getInput().releaseKey(options -> options.keyAttack);
		ctx.waitTicks(20);
		ctx.getInput().lookAt(0, 15);
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
	}

	private static int cow(ServerLevel level, double x, double y, double z) {
		Cow cow = EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
		cow.setNoAi(true);
		cow.setPos(x, y, z);
		level.addFreshEntity(cow);
		return cow.getId();
	}

	private static Cow cowById(ServerPlayer p, int id) {
		return (Cow) p.level().getEntity(id);
	}

	/** The earth starter abilities, cast with the debug command on flat grass. */
	private static void checkEarthStarters(ClientGameTestContext ctx, TestSingleplayerContext sp, TestServerContext server) {
		server.runCommand("elementals style earth @a");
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
		});

		// Rock Throw hits the cow in the crosshair.
		server.runOnServer(s -> ids[0] = cow(player(s).level(), start[0], start[1], start[2] + 8));
		ctx.waitTicks(2);
		server.runCommand("elementals cast rock_throw @a");
		ctx.waitTicks(7);
		ctx.takeScreenshot("elementals_rock_throw");
		ctx.waitTicks(20);
		server.runOnServer(s -> {
			Cow cow = cowById(player(s), ids[0]);
			if (cow == null || cow.getHealth() >= cow.getMaxHealth()) throw new AssertionError("Rock Throw didn't hit the cow");
			cow.discard();
		});

		// Earth Wall: rises in front, stops an arrow, is solid.
		server.runCommand("elementals cast earth_wall @a");
		ctx.waitTicks(15);
		ctx.takeScreenshot("elementals_earth_wall");
		int[] arrow = new int[1];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			List<com.elementals.entity.EarthWallEntity> walls = p.level().getEntitiesOfClass(com.elementals.entity.EarthWallEntity.class, p.getBoundingBox().inflate(8));
			if (walls.size() != 1) throw new AssertionError("Expected one Earth Wall, found " + walls.size());
			Arrow a = new Arrow(p.level(), start[0], p.getEyeY(), start[2] + 7, new ItemStack(Items.ARROW), null);
			a.setBaseDamage(0);
			a.shoot(0, 0, -1, 1.6f, 0);
			p.level().addFreshEntity(a);
			arrow[0] = a.getId();
		});
		ctx.waitTicks(10);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			Entity a = p.level().getEntity(arrow[0]);
			if (a != null && a.getZ() < start[2] + 2.0) throw new AssertionError("Arrow went through the Earth Wall: z " + (a.getZ() - start[2]));
			if (a != null) a.discard();
		});
		ctx.getInput().holdKey(options -> options.keyUp);
		ctx.waitTicks(25);
		ctx.getInput().releaseKey(options -> options.keyUp);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			if (p.getZ() > start[2] + 2.0) throw new AssertionError("Walked through the Earth Wall: z " + (p.getZ() - start[2]));
			p.level().getEntitiesOfClass(com.elementals.entity.EarthWallEntity.class, p.getBoundingBox().inflate(8)).forEach(Entity::discard);
			p.teleportTo(start[0], start[1], start[2]);
		});
		ctx.waitTicks(3);

		// Earth Pillar under a cow: it is thrown up.
		server.runOnServer(s -> ids[0] = cow(player(s).level(), start[0], start[1], start[2] + 6));
		ctx.getInput().lookAt(0, 10);
		ctx.waitTicks(2);
		server.runCommand("elementals cast earth_pillar @a");
		ctx.waitTicks(10);
		ctx.takeScreenshot("elementals_earth_pillar");
		server.runOnServer(s -> {
			Cow cow = cowById(player(s), ids[0]);
			if (cow == null || cow.getY() < start[1] + 2) throw new AssertionError("Cow not thrown up by the pillar: y " + (cow == null ? "gone" : cow.getY() - start[1]));
		});
		ctx.waitTicks(40);
		server.runOnServer(s -> {
			Cow cow = cowById(player(s), ids[0]);
			if (cow != null) cow.discard();
		});

		// Earth Pillar under yourself: you end up on top.
		ctx.getInput().lookAt(0, 90);
		ctx.waitTicks(2);
		server.runCommand("elementals cast earth_pillar @a");
		ctx.waitTicks(15);
		ctx.takeScreenshot("elementals_earth_pillar_self");
		server.runOnServer(s -> {
			double up = player(s).getY() - start[1];
			if (up < 2.5) throw new AssertionError("Not standing on the pillar: " + up + " blocks up");
		});
		ctx.waitTicks(120);
		server.runOnServer(s -> {
			if (player(s).getY() - start[1] > 0.5) throw new AssertionError("Pillar didn't sink back");
		});

		// Shockwave: a cow in front is hit, a cow to the side isn't.
		ctx.getInput().lookAt(0, 0);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.teleportTo(start[0], start[1], start[2]);
			ids[0] = cow(p.level(), start[0], start[1], start[2] + 4);
			ids[1] = cow(p.level(), start[0] + 4, start[1], start[2]);
		});
		ctx.waitTicks(2);
		server.runCommand("elementals cast shockwave @a");
		ctx.waitTicks(6);
		ctx.takeScreenshot("elementals_shockwave");
		ctx.waitTicks(15);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			Cow front = cowById(p, ids[0]), side = cowById(p, ids[1]);
			if (front == null || front.getHealth() >= front.getMaxHealth()) throw new AssertionError("Shockwave missed the cow in front");
			if (side == null || side.getHealth() < side.getMaxHealth()) throw new AssertionError("Shockwave hit the cow to the side");
			front.discard();
			side.discard();
		});

		checkEarthBooks(ctx, sp, server, start);

		server.runCommand("elementals chi infinite @a");
		server.runCommand("elementals style water @a");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
	}

	/** Earth Armor, Earth Trap and Tunnel (the earth book abilities). Free chi is on. */
	private static void checkEarthBooks(ClientGameTestContext ctx, TestSingleplayerContext sp, TestServerContext server, double[] start) {
		server.runCommand("elementals learn earth_armor @a");
		server.runCommand("elementals learn earth_trap @a");
		server.runCommand("elementals learn tunnel @a");
		server.runOnServer(s -> player(s).teleportTo(start[0], start[1], start[2]));
		sp.getConnection().waitForClientboundPackets();
		ctx.getInput().lookAt(0, 0);
		ctx.waitTicks(2);

		// Earth Armor: the effect, with its armor, and the plates on you.
		server.runCommand("elementals cast earth_armor @a");
		ctx.waitTicks(15);
		ctx.takeScreenshot("elementals_earth_armor");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			if (!p.hasEffect(com.elementals.effect.ModEffects.EARTH_ARMOR)) throw new AssertionError("No Earth Armor effect");
			if (p.getArmorValue() < 8) throw new AssertionError("Earth Armor gives " + p.getArmorValue() + " armor, expected 8");
			if (p.level().getEntitiesOfClass(com.elementals.entity.EarthArmorEntity.class, p.getBoundingBox().inflate(2)).isEmpty()) {
				throw new AssertionError("No Earth Armor plates");
			}
			p.removeEffect(com.elementals.effect.ModEffects.EARTH_ARMOR);
		});
		ctx.waitTicks(5);

		// Earth Trap: the cow in the crosshair can't move.
		int[] cow = new int[1];
		double[] cowStart = new double[3];
		server.runOnServer(s -> {
			cow[0] = cow(player(s).level(), start[0], start[1], start[2] + 6);
			cowById(player(s), cow[0]).setNoAi(false);
		});
		ctx.waitTicks(2);
		server.runCommand("elementals cast earth_trap @a");
		ctx.waitTicks(12);
		ctx.takeScreenshot("elementals_earth_trap");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			Cow c = cowById(p, cow[0]);
			if (p.level().getEntitiesOfClass(com.elementals.entity.EarthTrapEntity.class, c.getBoundingBox().inflate(1)).isEmpty()) {
				throw new AssertionError("No Earth Trap at the cow");
			}
			cowStart[0] = c.getX();
			cowStart[2] = c.getZ();
			c.push(0.8, 0, 0);
		});
		ctx.waitTicks(10);
		server.runOnServer(s -> {
			Cow c = cowById(player(s), cow[0]);
			double moved = Math.hypot(c.getX() - cowStart[0], c.getZ() - cowStart[2]);
			if (moved > 0.3) throw new AssertionError("Trapped cow moved " + moved);
			c.discard();
		});

		// Tunnel: hold left click and walk into a stone hill; it opens, closes behind, and is all back afterwards.
		BlockPos[] hill = new BlockPos[1];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			hill[0] = BlockPos.containing(start[0], start[1], start[2] + 2);
			for (int x = -1; x <= 1; x++) {
				for (int y = 0; y <= 2; y++) {
					for (int z = 0; z < 8; z++) p.level().setBlock(hill[0].offset(x, y, z), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
				}
			}
		});
		ctx.runOnClient(mc -> ClientBending.select(Abilities.TUNNEL));
		ctx.waitTick();
		ctx.getInput().pressKey(ModKeys.BEND_3);
		ctx.getInput().pressKey(ModKeys.BEND_2);
		ctx.getInput().pressKey(ModKeys.BEND_1);
		ctx.getInput().pressKey(ModKeys.BEND_2);
		ctx.waitTick();
		ctx.getInput().holdKey(options -> options.keyAttack);
		sp.getConnection().waitForServerboundPackets();
		ctx.waitTicks(12);
		ctx.getInput().holdKey(options -> options.keyUp);
		ctx.waitTicks(40);
		ctx.takeScreenshot("elementals_tunnel");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			if (p.getZ() < hill[0].getZ() + 3) throw new AssertionError("Didn't get into the hill: z " + (p.getZ() - hill[0].getZ()));
			if (!p.hasEffect(MobEffects.NIGHT_VISION)) throw new AssertionError("No night vision while tunneling");
			// Closed again more than 3 blocks behind.
			if (p.level().getBlockState(hill[0]).isAir() && p.getZ() > hill[0].getZ() + 5) throw new AssertionError("Tunnel entrance didn't close behind");
		});
		ctx.getInput().releaseKey(options -> options.keyUp);
		ctx.getInput().releaseKey(options -> options.keyAttack);
		sp.getConnection().waitForServerboundPackets();
		server.runOnServer(s -> player(s).teleportTo(start[0], start[1], start[2] - 6));
		ctx.waitTicks(15);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			if (!com.elementals.earth.Tunnels.get(p.level()).openBlocks().isEmpty()) throw new AssertionError("Tunnel blocks still open");
			for (int x = -1; x <= 1; x++) {
				for (int y = 0; y <= 2; y++) {
					for (int z = 0; z < 8; z++) {
						BlockPos pos = hill[0].offset(x, y, z);
						if (!p.level().getBlockState(pos).is(Blocks.STONE)) throw new AssertionError("Hill not restored at " + pos);
						p.level().setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
					}
				}
			}
			p.teleportTo(start[0], start[1], start[2]);
		});
		ctx.waitTicks(3);
	}

	private static void checkSkillBook(ClientGameTestContext ctx, TestSingleplayerContext sp, TestServerContext server) {
		server.runCommand("clear @a");
		server.runCommand("elementals books @a");
		ctx.waitTicks(5);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			int books = 0;
			for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
				ItemStack stack = p.getInventory().getItem(i);
				if (!(stack.getItem() instanceof SkillBookItem)) continue;
				books++;
				if (!stack.has(ModComponents.BOOK_HINT)) throw new AssertionError("No hint rolled on " + stack);
			}
			if (books != ModItems.SKILL_BOOKS.size()) throw new AssertionError("Got " + books + " skill books");
			if (Abilities.FREEZE.isAvailableTo(BendingAttachments.get(p))) throw new AssertionError("Freeze known before reading");
			// Hold the Freeze book.
			for (int i = 0; i < 9; i++) {
				if (p.getInventory().getItem(i).is(ModItems.FREEZE_BOOK)) p.getInventory().setSelectedSlot(i);
			}
		});
		sp.getConnection().waitForClientboundPackets();

		ctx.setScreen(() -> SkillBookScreen.open(ModItems.FREEZE_BOOK, Minecraft.getInstance().player.getMainHandItem()));
		ctx.waitTicks(2);
		// Turn to the last page (simulated key presses don't reach screens in the test).
		ctx.runOnClient(mc -> {
			callPrivate(mc.gui.screen(), SkillBookScreen.class, "pageForward", new Class<?>[0]);
			callPrivate(mc.gui.screen(), SkillBookScreen.class, "pageForward", new Class<?>[0]);
		});
		ctx.waitTicks(2);
		ctx.takeScreenshot("elementals_book_hint");
		sp.getConnection().waitForServerboundPackets();
		ctx.waitTicks(2);
		server.runOnServer(s -> {
			if (!Abilities.FREEZE.isAvailableTo(BendingAttachments.get(player(s)))) {
				throw new AssertionError("Freeze not learned after the last page");
			}
		});
		ctx.setScreen(() -> null);
	}
}
