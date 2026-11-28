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

/**
 * In-game checks for Phase 2: the pouch slot, a water ability end to end, bent water going away,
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
		});
		ctx.getInput().lookAt(0, 0);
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
		ctx.getInput().pressKey(options -> options.keyAttack);
		sp.getConnection().waitForServerboundPackets();
		ctx.waitTicks(2);

		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			float used = chiBefore[0] - Chi.get(p);
			if (Math.abs(used - Abilities.WATER_WALL.chiCost()) > 0.5f) {
				throw new AssertionError("Water Wall used " + used + " chi (pouch uses " + WaterPouch.uses(p)
						+ ", chi " + Chi.get(p) + "/" + Chi.max(p) + ")");
			}
			if (!p.level().getBlockState(wallBase[0].above()).is(Blocks.WATER)) {
				throw new AssertionError("No water wall at " + wallBase[0].above());
			}
		});
		ctx.takeScreenshot("elementals_water_wall");

		// Bent water is removed after 3 seconds and then drains.
		ctx.waitTicks(5 * 20);
		server.runOnServer(s -> {
			for (int y = 0; y < 3; y++) {
				if (player(s).level().getFluidState(wallBase[0].above(y)).isSource()) {
					throw new AssertionError("Bent water source still there at " + wallBase[0].above(y));
				}
			}
		});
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
