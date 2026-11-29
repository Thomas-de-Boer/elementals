package com.elementals.test;

import com.elementals.ability.Abilities;
import com.elementals.bending.BendingAttachments;
import com.elementals.chi.Chi;
import com.elementals.client.ClientBending;
import com.elementals.client.ModKeys;
import com.elementals.client.screen.SkillBookScreen;
import com.elementals.item.ModComponents;
import com.elementals.item.ModItems;
import com.elementals.item.SkillBookItem;
import com.elementals.water.WaterPouch;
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
			sp.getConnection().waitForClientboundPackets();
			ctx.setScreen(() -> null);

			checkPouchSlot(ctx, sp, server);
			checkWaterWall(ctx, sp, server);
			checkWaterLooks(ctx, sp, server);
			checkSkillBook(ctx, sp, server);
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
		BlockPos[] wallBase = new BlockPos[1];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.setYRot(0); // face south, so the wall goes at z + 2
			p.setXRot(0);
			chiBefore[0] = Chi.get(p);
			wallBase[0] = p.blockPosition().south(2);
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
		// Fire and keep holding left click: the wall stays up.
		ctx.getInput().holdKey(options -> options.keyAttack);
		sp.getConnection().waitForServerboundPackets();
		ctx.waitTicks(12);
		ctx.takeScreenshot("elementals_water_wall_stream");

		float[] chiHeld = new float[1];
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			float used = chiBefore[0] - Chi.get(p);
			// 30 to raise plus about 0.6 s of holding at 5 per second (no regen while holding).
			if (used < Abilities.WATER_WALL.chiCost() + 1f || used > Abilities.WATER_WALL.chiCost() + 6f) {
				throw new AssertionError("Water Wall used " + used + " chi after holding about half a second");
			}
			if (walls(p).isEmpty()) throw new AssertionError("No held Water Wall entity");
			if (!p.level().getFluidState(wallBase[0].above()).isEmpty()) throw new AssertionError("Water blocks placed at " + wallBase[0].above());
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
			for (BlockPos pos : BlockPos.betweenClosed(wallBase[0].offset(-2, 0, -2), wallBase[0].offset(2, 3, 2))) {
				if (!p.level().getFluidState(pos).isEmpty()) throw new AssertionError("Water left behind at " + pos);
			}
		});
	}

	private static List<WaterWallEntity> walls(ServerPlayer p) {
		return p.level().getEntitiesOfClass(WaterWallEntity.class, p.getBoundingBox().inflate(8));
	}

	/** Screenshots of the other water looks: the water ball in flight and the spill wave. */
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
		ctx.waitTicks(2);
		ctx.takeScreenshot("elementals_water_ball");
		ctx.waitTicks(30);

		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			SpillWaveEntity wave = new SpillWaveEntity(ModEntities.SPILL_WAVE, p.level());
			wave.setPos(p.getX(), p.getY(), p.getZ() + 3);
			p.level().addFreshEntity(wave);
		});
		ctx.waitTicks(12);
		ctx.takeScreenshot("elementals_spill_wave");
		ctx.waitTicks(40);
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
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
