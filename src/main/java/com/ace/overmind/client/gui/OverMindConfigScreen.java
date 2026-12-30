package com.ace.overmind.client.gui;

import com.ace.overmind.config.ConfigManager;
import com.ace.overmind.config.ModConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** In-game settings screen for people who don't want to touch a config file. */
public final class OverMindConfigScreen extends Screen {
	private final Screen parent;
	private EditBox playerName;
	private EditBox companionName;
	private EditBox apiKey;
	private EditBox model;
	private EditBox localUrl;
	private EditBox localModel;
	private Button providerBtn;
	private Button hudBtn;
	private Button voiceBtn;
	private Button webBtn;
	private Button eatBtn;
	private Button fightBtn;
	private int left;
	private int top;

	public OverMindConfigScreen(Screen parent) {
		super(Component.literal("OverMind Settings"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		ModConfig cfg = ConfigManager.get().config();
		left = Math.max(10, width / 2 - 160);
		top = 34;

		playerName = new EditBox(this.font, left, top, 310, 20, Component.literal("Your name"));
		playerName.setMaxLength(24);
		playerName.setValue(cfg.playerName == null ? "" : cfg.playerName);
		playerName.setHint(Component.literal("your name, e.g. Ace"));
		addRenderableWidget(playerName);

		companionName = new EditBox(this.font, left, top + 30, 310, 20, Component.literal("Companion name"));
		companionName.setMaxLength(24);
		companionName.setValue(cfg.companionName == null ? "" : cfg.companionName);
		companionName.setHint(Component.literal("what you call it (default OverMind)"));
		addRenderableWidget(companionName);

		providerBtn = Button.builder(providerLabel(cfg), b -> {
			ModConfig c = ConfigManager.get().config();
			c.provider = "local".equalsIgnoreCase(c.provider) ? "online" : "local";
			providerBtn.setMessage(providerLabel(c));
		}).bounds(left, top + 60, 150, 20).build();
		addRenderableWidget(providerBtn);

		hudBtn = Button.builder(hudLabel(cfg), b -> {
			ModConfig c = ConfigManager.get().config();
			c.hudVisible = !c.hudVisible;
			hudBtn.setMessage(hudLabel(c));
		}).bounds(left + 160, top + 60, 150, 20).build();
		addRenderableWidget(hudBtn);

		apiKey = new EditBox(this.font, left, top + 90, 310, 20, Component.literal("OpenRouter API key"));
		apiKey.setMaxLength(200);
		apiKey.setValue(cfg.apiKey == null ? "" : cfg.apiKey);
		apiKey.setHint(Component.literal("sk-or-... key from https://openrouter.ai"));
		addRenderableWidget(apiKey);

		model = new EditBox(this.font, left, top + 120, 310, 20, Component.literal("OpenRouter model"));
		model.setMaxLength(100);
		model.setValue(cfg.onlineModel == null ? "" : cfg.onlineModel);
		model.setHint(Component.literal("e.g. openrouter/auto, openai/gpt-4o-mini"));
		addRenderableWidget(model);

		localUrl = new EditBox(this.font, left, top + 150, 310, 20, Component.literal("Local model URL"));
		localUrl.setMaxLength(200);
		localUrl.setValue(cfg.localUrl == null ? "" : cfg.localUrl);
		localUrl.setHint(Component.literal("http://localhost:11434 (Ollama) or .../v1"));
		addRenderableWidget(localUrl);

		localModel = new EditBox(this.font, left, top + 180, 310, 20, Component.literal("Local model name"));
		localModel.setMaxLength(100);
		localModel.setValue(cfg.localModel == null ? "" : cfg.localModel);
		localModel.setHint(Component.literal("llama3.2"));
		addRenderableWidget(localModel);

		voiceBtn = Button.builder(voiceLabel(cfg), b -> {
			ModConfig c = ConfigManager.get().config();
			c.voiceEnabled = !c.voiceEnabled;
			voiceBtn.setMessage(voiceLabel(c));
		}).bounds(left, top + 210, 150, 20).build();
		addRenderableWidget(voiceBtn);

		webBtn = Button.builder(webLabel(cfg), b -> {
			ModConfig c = ConfigManager.get().config();
			c.webLookupEnabled = !c.webLookupEnabled;
			webBtn.setMessage(webLabel(c));
		}).bounds(left + 160, top + 210, 150, 20).build();
		addRenderableWidget(webBtn);

		eatBtn = Button.builder(eatLabel(cfg), b -> {
			ModConfig c = ConfigManager.get().config();
			c.autoEat = !c.autoEat;
			eatBtn.setMessage(eatLabel(c));
		}).bounds(left, top + 234, 150, 20).build();
		addRenderableWidget(eatBtn);

		fightBtn = Button.builder(fightLabel(cfg), b -> {
			ModConfig c = ConfigManager.get().config();
			c.autoFight = !c.autoFight;
			fightBtn.setMessage(fightLabel(c));
		}).bounds(left + 160, top + 234, 150, 20).build();
		addRenderableWidget(fightBtn);

		addRenderableWidget(Button.builder(Component.literal("Save"), b -> onClose())
				.bounds(left, top + 264, 150, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> {
			if (minecraft != null) minecraft.gui.setScreen(parent);
		}).bounds(left + 160, top + 264, 150, 20).build());
	}

	private static Component providerLabel(ModConfig c) {
		return Component.literal("Brain: " + ("local".equalsIgnoreCase(c.provider) ? "Local model" : "OpenRouter"));
	}

	private static Component hudLabel(ModConfig c) {
		return Component.literal("HUD: " + (c.hudVisible ? "On" : "Off"));
	}

	private static Component voiceLabel(ModConfig c) {
		return Component.literal("Voice: " + (c.voiceEnabled ? "On" : "Off"));
	}

	private static Component webLabel(ModConfig c) {
		return Component.literal("Web hints: " + (c.webLookupEnabled ? "On" : "Off"));
	}

	private static Component eatLabel(ModConfig c) {
		return Component.literal("Auto-eat: " + (c.autoEat ? "On" : "Off"));
	}

	private static Component fightLabel(ModConfig c) {
		return Component.literal("Fight back: " + (c.autoFight ? "On" : "Off"));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		graphics.centeredText(this.font, this.title, this.width / 2, 12, 0xFF7FE7FF);
		int c = 0xFFE8F1FF;
		graphics.text(this.font, "Your name", left, top - 10, c, false);
		graphics.text(this.font, "Companion name", left, top + 20, c, false);
		graphics.text(this.font, "OpenRouter API key (stored in config/overmind/config.json)", left, top + 80, c, false);
		graphics.text(this.font, "OpenRouter model (any model id)", left, top + 110, c, false);
		graphics.text(this.font, "Local model URL (used when Brain = Local)", left, top + 140, c, false);
		graphics.text(this.font, "Local model name", left, top + 170, c, false);
	}

	@Override
	public void onClose() {
		ModConfig cfg = ConfigManager.get().config();
		cfg.playerName = safe(playerName == null ? "" : playerName.getValue(), "");
		cfg.companionName = safe(companionName == null ? "" : companionName.getValue(), "");
		cfg.apiKey = safe(apiKey == null ? "" : apiKey.getValue(), "");
		String m = safe(model == null ? "" : model.getValue(), "");
		cfg.onlineModel = m.isBlank() ? com.ace.overmind.config.Defaults.ONLINE_MODEL : m;
		String lu = safe(localUrl == null ? "" : localUrl.getValue(), "");
		cfg.localUrl = lu.isBlank() ? com.ace.overmind.config.Defaults.LOCAL_URL : lu;
		String lm = safe(localModel == null ? "" : localModel.getValue(), "");
		cfg.localModel = lm.isBlank() ? com.ace.overmind.config.Defaults.LOCAL_MODEL : lm;
		ConfigManager.get().save();
		if (minecraft != null) minecraft.gui.setScreen(parent);
	}

	private static String safe(String s, String def) {
		return s == null ? def : s.trim();
	}
}
