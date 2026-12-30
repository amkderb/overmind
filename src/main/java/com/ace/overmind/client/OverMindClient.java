package com.ace.overmind.client;

import com.ace.overmind.chat.ChatInterceptor;
import com.ace.overmind.chat.ChatModeManager;
import com.ace.overmind.chat.ChatService;
import com.ace.overmind.client.gui.NamePromptScreen;
import com.ace.overmind.command.OverMindCommand;
import com.ace.overmind.config.ConfigManager;
import com.ace.overmind.config.ModConfig;
import com.ace.overmind.hud.HudManager;
import com.ace.overmind.manager.TaskManager;
import com.ace.overmind.memory.MemoryManager;
import com.ace.overmind.service.DeathRecoveryService;
import com.ace.overmind.service.MovementService;
import com.ace.overmind.service.SurvivalService;
import com.ace.overmind.util.Logger;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;

/** Client wiring: keys, HUD, chat interception, tick loop (tasks, survival, death, autosave). */
public final class OverMindClient implements ClientModInitializer {
	private static KeyMapping pauseKey;
	private static KeyMapping hudKey;
	private static boolean promptShown = false;
	private static int saveTicks = 0;
	private static float lastYaw = 0f;
	private static float lastPitch = 0f;
	private static boolean haveLook = false;

	@Override
	public void onInitializeClient() {
		ConfigManager.get().load();
		MemoryManager.get().load();

		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("overmind", "overmind"));
		pauseKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.overmind.pause", InputConstants.Type.KEYSYM, org.lwjgl.glfw.GLFW.GLFW_KEY_P, category));
		hudKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.overmind.hud", InputConstants.Type.KEYSYM, org.lwjgl.glfw.GLFW.GLFW_KEY_H, category));

		ChatInterceptor.register();
		OverMindCommand.register();
		HudManager.register();

		ClientTickEvents.END_CLIENT_TICK.register(this::tick);
		Logger.info("OverMind client ready (default brain: OpenRouter " + com.ace.overmind.util.Constants.DEFAULT_ONLINE_MODEL + ")");
	}

	private void tick(Minecraft mc) {
		if (mc == null) return;
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null) {
			haveLook = false;
			return;
		}

		while (pauseKey.consumeClick()) {
			if (ChatModeManager.isActive()) ChatModeManager.pause("pause key");
			else ChatModeManager.resume();
		}
		while (hudKey.consumeClick()) {
			ModConfig cfg = ConfigManager.get().config();
			cfg.hudVisible = !cfg.hudVisible;
			ConfigManager.get().save();
			ChatService.system("hud " + (cfg.hudVisible ? "on" : "off"));
		}

		maybeOnboard(mc);

		if (ChatModeManager.isActive() && !TaskManager.get().isBusy() && !MovementService.isWalking()) {
			boolean moving = mc.options.keyUp.isDown() || mc.options.keyDown.isDown() || mc.options.keyLeft.isDown()
					|| mc.options.keyRight.isDown() || mc.options.keyJump.isDown();
			if (moving) {
				ChatModeManager.pause("you moved");
			} else if (haveLook) {
				float dyaw = Math.abs(wrapDegrees(p.getYRot() - lastYaw));
				float dpitch = Math.abs(p.getXRot() - lastPitch);
				if (dyaw > 4.0f || dpitch > 4.0f) ChatModeManager.pause("you moved");
			}
		}
		if (!MovementService.isWalking() && !TaskManager.get().isBusy()) {
			lastYaw = p.getYRot();
			lastPitch = p.getXRot();
			haveLook = true;
		} else {
			haveLook = false;
		}

		DeathRecoveryService.tick();
		if (ChatModeManager.isActive()) {
			SurvivalService.tick();
			TaskManager.get().tick();
		}

		if (++saveTicks >= 1200) {
			saveTicks = 0;
			MemoryManager.get().save();
		}
	}

	private static float wrapDegrees(float deg) {
		while (deg >= 180f) deg -= 360f;
		while (deg < -180f) deg += 360f;
		return deg;
	}

	private void maybeOnboard(Minecraft mc) {
		if (promptShown || Boolean.getBoolean("overmind.gametest")) return;
		ModConfig cfg = ConfigManager.get().config();
		if (cfg.onboarded) return;
		if (mc.gui.screen() != null) return;
		if (ChatModeManager.isOn() || TaskManager.get().isBusy()) return;
		promptShown = true;
		mc.gui.setScreen(new NamePromptScreen());
	}
}
