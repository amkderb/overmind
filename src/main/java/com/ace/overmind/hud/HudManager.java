package com.ace.overmind.hud;

import com.ace.overmind.chat.ChatModeManager;
import com.ace.overmind.config.ConfigManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

/** The private HUD panel (hidden by default) plus the always-on status indicator. */
public final class HudManager {
	private HudManager() {}

	public static void register() {
		net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(
				Identifier.fromNamespaceAndPath("overmind", "hud"),
				(graphics, deltaTracker) -> render(graphics));
	}

	private static void render(GuiGraphicsExtractor graphics) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.font == null) return;
		StatusIcon.draw(graphics);
		if (!ConfigManager.get().config().hudVisible) return;
		if (ChatModeManager.state() == ChatModeManager.State.OFF) return;

		List<String> lines = panelLines();
		int w = 0;
		for (String line : lines) w = Math.max(w, mc.font.width(line));
		int x = 5, y = 5;
		int padded = w + 8;
		int boxH = lines.size() * (mc.font.lineHeight + 2) + 6;
		graphics.fill(x, y, x + padded, y + boxH, 0xAA0B1220);
		graphics.fill(x, y, x + padded, y + 1, 0xFF3FD0FF);
		int ly = y + 3;
		for (int i = 0; i < lines.size(); i++) {
			int color = i == 0 ? 0xFF7FE7FF : 0xFFE8F1FF;
			graphics.text(mc.font, lines.get(i), x + 4, ly, color, true);
			ly += mc.font.lineHeight + 2;
		}
	}

	private static List<String> panelLines() {
		List<String> lines = new ArrayList<>();
		String companion = ConfigManager.get().companionName();
		String state = switch (ChatModeManager.state()) {
			case ACTIVE -> "active";
			case PAUSED -> "paused";
			default -> "off";
		};
		lines.add(companion + " \u00b7 " + state);
		String task = NotificationManager.currentTask();
		lines.add("task: " + (task.isBlank() ? "idle" : task));
		String stepText = NotificationManager.step();
		if (!stepText.isBlank()) lines.add("step: " + stepText);
		if (NotificationManager.thinking()) lines.add("brain: thinking...");
		lines.add("queue: " + NotificationManager.queueCount() + " \u00b7 brain: " + NotificationManager.provider());
		return lines;
	}
}
