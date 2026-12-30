package com.ace.overmind.command;

import com.ace.overmind.chat.ChatModeManager;
import com.ace.overmind.chat.ChatService;
import com.ace.overmind.client.gui.ConfigScreenProvider;
import com.ace.overmind.config.ConfigManager;
import com.ace.overmind.data.OrderSpec;
import com.ace.overmind.data.OrderType;
import com.ace.overmind.manager.TaskManager;
import com.ace.overmind.memory.MemoryManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.minecraft.client.Minecraft;

import java.util.List;

/** /om and its subcommands (client-side only; nothing is sent to the server). */
public final class OverMindCommand {
	private OverMindCommand() {}

	public static void register() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(
				ClientCommands.literal("om")
						.executes(ctx -> {
							ChatModeManager.toggle();
							return 1;
						})
						.then(ClientCommands.literal("config").executes(ctx -> {
							Minecraft mc = Minecraft.getInstance();
							mc.execute(() -> mc.gui.setScreen(ConfigScreenProvider.get(mc.gui.screen())));
							return 1;
						}))
						.then(ClientCommands.literal("hud").executes(ctx -> {
							var cfg = ConfigManager.get().config();
							cfg.hudVisible = !cfg.hudVisible;
							ConfigManager.get().save();
							ChatService.system("hud " + (cfg.hudVisible ? "on" : "off"));
							return 1;
						}))
						.then(ClientCommands.literal("continue").executes(ctx -> {
							ChatModeManager.resume();
							return 1;
						}))
						.then(ClientCommands.literal("stop").executes(ctx -> {
							TaskManager.get().stopAll(true);
							ChatService.companion("stopped. everything's off the list");
							return 1;
						}))
						.then(ClientCommands.literal("status").executes(ctx -> {
							ChatService.system(TaskManager.get().statusDetails());
							return 1;
						}))
						.then(ClientCommands.literal("help").executes(ctx -> {
							ChatService.system("/om \u2014 turn on/off \u00b7 /om config \u2014 settings screen \u00b7 /om hud \u2014 toggle this panel \u00b7 /om continue \u2014 resume after a pause \u00b7 /om stop \u2014 cancel the current job and queue \u00b7 /om status \u2014 what i'm doing \u00b7 /om explain \u2014 why i did the last thing \u00b7 /om undo \u2014 roll back the last build");
							ChatService.system("in private chat just tell me what to do: \"get 32 iron, then build a house\", \"craft a furnace\", \"smelt 8 iron\"");
							return 1;
						}))
						.then(ClientCommands.literal("explain").executes(ctx -> {
							ChatService.system("why: " + MemoryManager.get().lastExplain());
							String plan = MemoryManager.get().data().lastPlan;
							ChatService.system("plan: " + (plan == null || plan.isBlank() ? "none yet" : plan));
							return 1;
						}))
						.then(ClientCommands.literal("undo").executes(ctx -> {
							TaskManager.get().enqueue(List.of(new OrderSpec(OrderType.UNDO, "", 1)));
							ChatService.companion("rolling back the last build");
							return 1;
						}))
		));
	}
}
