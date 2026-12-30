package com.ace.overmind.hud;

import com.ace.overmind.chat.ChatModeManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Top-right indicator: green tick when active, amber pause mark when paused, nothing when off. */
public final class StatusIcon {
	private StatusIcon() {}

	public static void draw(GuiGraphicsExtractor graphics) {
		ChatModeManager.State state = ChatModeManager.state();
		if (state == ChatModeManager.State.OFF) return;
		Minecraft mc = Minecraft.getInstance();
		int width = mc.getWindow().getGuiScaledWidth();
		int x = width - 18;
		int y = 6;
		if (state == ChatModeManager.State.ACTIVE) {
			graphics.fill(x, y, x + 11, y + 11, 0x88103020);
			int c = 0xFF35E06A;
			graphics.fill(x + 1, y + 5, x + 3, y + 7, c);
			graphics.fill(x + 3, y + 6, x + 5, y + 8, c);
			graphics.fill(x + 5, y + 4, x + 7, y + 6, c);
			graphics.fill(x + 7, y + 2, x + 10, y + 5, c);
		} else if (state == ChatModeManager.State.PAUSED) {
			graphics.fill(x, y, x + 11, y + 11, 0x88201805);
			int c = 0xFFFFB300;
			graphics.fill(x + 3, y + 2, x + 5, y + 9, c);
			graphics.fill(x + 6, y + 2, x + 8, y + 9, c);
		}
	}
}
