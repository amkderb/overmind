package com.ace.overmind.gametest;

import com.ace.overmind.chat.ChatModeManager;
import com.ace.overmind.chat.ChatRouter;
import com.ace.overmind.config.ConfigManager;
import com.ace.overmind.config.ModConfig;
import com.ace.overmind.data.BlockChange;
import com.ace.overmind.manager.PlayerManager;
import com.ace.overmind.manager.TaskManager;
import com.ace.overmind.memory.MemoryManager;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;

import java.util.List;

/**
 * End-to-end survival test: gather wood, craft a crafting table and a furnace, then build a small
 * wooden house, all driven through the mod's own chat orders, with screenshots along the way.
 * The test harness only sets the stage (places resource blocks, moves the camera); the mod itself
 * never uses commands.
 */
@SuppressWarnings("UnstableApiUsage")
public final class OverMindClientGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext sp = context.worldBuilder()
				.adjustSettings(state -> state.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL))
				.create()) {
			sp.getConnection().waitForChunksRender();
			context.waitTicks(30);

			context.runOnClient(mc -> {
				ModConfig cfg = ConfigManager.get().config();
				cfg.playerName = "Ace";
				cfg.companionName = "OverMind";
				cfg.onboarded = true;
				cfg.hudVisible = true;
				cfg.autoEat = true;
				cfg.autoFight = true;
				cfg.webLookupEnabled = false;
			});
			sp.getServer().runCommand("time set noon");

			BlockPos base = context.computeOnClient(mc -> mc.player.blockPosition());

			for (int i = 0; i < 24; i++) {
				int dx = 2 + (i % 4);
				int dz = -1 + ((i / 4) % 2);
				int dy = i / 8;
				sp.getServer().runCommand("setblock " + (base.getX() + dx) + " " + (base.getY() + dy) + " " + (base.getZ() + dz) + " minecraft:oak_log");
			}
			for (int i = 0; i < 12; i++) {
				int dx = -(2 + (i % 3));
				int dz = -1 + ((i / 3) % 2);
				int dy = i / 6;
				sp.getServer().runCommand("setblock " + (base.getX() + dx) + " " + (base.getY() + dy) + " " + (base.getZ() + dz) + " minecraft:stone");
			}
			context.waitTicks(15);

			context.runOnClient(mc -> ChatModeManager.toggle());
			context.waitTicks(10);

			sendOrder(context, "get 16 logs", 6000);
			sendOrder(context, "craft 1 crafting_table", 4000);
			sendOrder(context, "craft 1 furnace", 8000);

			int furnaces = context.computeOnClient(mc -> PlayerManager.countItem("furnace"));
			assertTrue(furnaces >= 1, "expected a furnace in the inventory, got " + furnaces);

			context.runOnClient(mc -> ChatRouter.onUserMessage("build a house"));
			context.waitTicks(10);
			boolean asked = context.computeOnClient(mc -> TaskManager.get().hasPendingPrompt());
			assertTrue(asked, "build a house should ask for confirmation first");
			context.runOnClient(mc -> ChatRouter.onUserMessage("yes"));

			context.waitFor(mc -> {
				var cur = TaskManager.get().currentTask();
				return cur != null && "BUILD".equals(cur.type) && cur.progress >= 8;
			}, 12000);
			context.takeScreenshot("overmind-mid-build-hud");
			waitIdle(context, 16000);

			List<BlockChange> changes = context.computeOnClient(mc -> MemoryManager.get().undoSnapshot());
			assertTrue(changes.size() >= 30, "expected ~31 placed house blocks, got " + changes.size());

			int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
			int maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
			for (BlockChange c : changes) {
				minX = Math.min(minX, c.x);
				minY = Math.min(minY, c.y);
				minZ = Math.min(minZ, c.z);
				maxX = Math.max(maxX, c.x);
				maxZ = Math.max(maxZ, c.z);
			}
			int centerX = (minX + maxX) / 2;
			int centerZ = (minZ + maxZ) / 2;

			sp.getServer().runCommand("tp @p " + (minX - 3) + " " + minY + " " + centerZ);
			context.waitTicks(25);
			context.getInput().lookAt(new BlockPos(centerX, minY + 1, centerZ));
			context.waitTicks(8);
			context.takeScreenshot("overmind-house-outside");

			sp.getServer().runCommand("tp @p " + centerX + " " + minY + " " + centerZ);
			context.waitTicks(15);
			context.getInput().lookAt(new BlockPos(centerX, minY + 1, minZ));
			context.waitTicks(8);
			context.takeScreenshot("overmind-house-inside");

			context.waitTicks(5);
			context.takeScreenshot("overmind-hud-after");

			sp.getServer().runCommand("tp @p " + base.getX() + " " + base.getY() + " " + base.getZ());
			context.waitTicks(15);
			context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
			context.waitTicks(8);
			context.takeScreenshot("overmind-inventory-after");
			context.setScreen(() -> null);
			context.waitTicks(5);

			context.runOnClient(mc -> ChatModeManager.turnOff());
			context.waitTicks(5);
		}
	}

	private static void sendOrder(ClientGameTestContext context, String message, int timeoutTicks) {
		context.runOnClient(mc -> ChatRouter.onUserMessage(message));
		context.waitTicks(5);
		waitIdle(context, timeoutTicks);
	}

	private static void waitIdle(ClientGameTestContext context, int timeoutTicks) {
		context.waitFor(mc -> TaskManager.get().isIdle(), timeoutTicks);
		context.waitTicks(5);
	}

	private static void assertTrue(boolean condition, String message) {
		if (!condition) throw new AssertionError(message);
	}
}
