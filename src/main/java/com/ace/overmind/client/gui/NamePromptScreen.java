package com.ace.overmind.client.gui;

import com.ace.overmind.chat.ChatService;
import com.ace.overmind.config.ConfigManager;
import com.ace.overmind.config.ModConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** First-run screen: asks the player's name and what they want to name the companion. */
public final class NamePromptScreen extends Screen {
	private EditBox playerName;
	private EditBox companionName;
	private int left;
	private int top;

	public NamePromptScreen() {
		super(Component.literal("OverMind"));
	}

	@Override
	protected void init() {
		ModConfig cfg = ConfigManager.get().config();
		left = Math.max(10, width / 2 - 110);
		top = height / 2 - 50;

		playerName = new EditBox(this.font, left, top, 220, 20, Component.literal("Your name"));
		playerName.setMaxLength(24);
		playerName.setValue(cfg.playerName == null ? "" : cfg.playerName);
		playerName.setHint(Component.literal("your name"));
		addRenderableWidget(playerName);

		companionName = new EditBox(this.font, left, top + 34, 220, 20, Component.literal("Companion name"));
		companionName.setMaxLength(24);
		companionName.setValue(cfg.companionName == null ? "" : cfg.companionName);
		companionName.setHint(Component.literal("name me (default OverMind)"));
		addRenderableWidget(companionName);

		addRenderableWidget(Button.builder(Component.literal("Start"), b -> finish())
				.bounds(left, top + 68, 220, 20).build());
	}

	private void finish() {
		ModConfig cfg = ConfigManager.get().config();
		String pn = playerName == null ? "" : playerName.getValue().trim();
		String cn = companionName == null ? "" : companionName.getValue().trim();
		cfg.playerName = pn.isEmpty() ? "boss" : pn;
		cfg.companionName = cn.isEmpty() ? "OverMind" : cn;
		cfg.onboarded = true;
		ConfigManager.get().save();
		if (minecraft != null) minecraft.gui.setScreen(null);
		ChatService.system("hello " + cfg.playerName + ". i'm " + cfg.companionName + ". /om turns me on, /om help lists commands.");
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		graphics.centeredText(this.font, Component.literal("Who am I talking to, and what should you call me?"), this.width / 2, top - 26, 0xFF7FE7FF);
		graphics.text(this.font, "Your name", left, top - 10, 0xFFE8F1FF, false);
		graphics.text(this.font, "My name (you pick it)", left, top + 24, 0xFFE8F1FF, false);
	}

	@Override
	public void onClose() {
		finish();
	}
}
