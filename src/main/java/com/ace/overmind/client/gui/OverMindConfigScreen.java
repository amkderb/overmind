package com.ace.overmind.client.gui;

import com.ace.overmind.config.ConfigManager;
import com.ace.overmind.config.ModConfig;
import com.ace.overmind.util.Constants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** In-game settings screen: two compact columns so it fits on any GUI scale. */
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
	private Button freeBtn;
	private int col1;
	private int col2;
	private int top;

	public OverMindConfigScreen(Screen parent) {
		super(Component.literal("OverMind Settings"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		ModConfig cfg = ConfigManager.get().config();
		col1 = Math.max(6, width / 2 - 162);
		col2 = col1 + 170;
		top = 36;

		playerName = new EditBox(this.font, col1, top, 154, 20, Component.literal("Your name"));
		playerName.setMaxLength(24);
		playerName.setValue(cfg.playerName == null ? "" : cfg.playerName);
		playerName.setHint(Component.literal("your name, e.g. Ace"));
		addRenderableWidget(playerName);

		companionName = new EditBox(this.font, col1, top + 28, 154, 20, Component.literal("Companion name"));
		companionName.setMaxLength(24);
		companionName.setValue(cfg.companionName == null ? "" : cfg.companionName);
		companionName.setHint(Component.literal("default OverMind"));
		addRenderableWidget(companionName);

		apiKey = new EditBox(this.font, col1, top + 56, 154, 20, Component.literal("OpenRouter API key"));
		apiKey.setMaxLength(200);
		apiKey.setValue(cfg.apiKey == null ? "" : cfg.apiKey);
		apiKey.setHint(Component.literal("sk-or-... from openrouter.ai"));
		addRenderableWidget(apiKey);

		model = new EditBox(this.font, col1, top + 84, 154, 20, Component.literal("OpenRouter model"));
		model.setMaxLength(100);
		model.setValue(cfg.onlineModel == null ? "" : cfg.onlineModel);
		model.setHint(Component.literal(Constants.DEFAULT_ONLINE_MODEL));
		addRenderableWidget(model);

		localUrl = new EditBox(this.font, col1, top + 112, 154, 20, Component.literal("Local model URL"));
		localUrl.setMaxLength(200);
		localUrl.setValue(cfg.localUrl == null ? "" : cfg.localUrl);
		localUrl.setHint(Component.literal("http://localhost:11434"));
		addRenderableWidget(localUrl);

		localModel = new EditBox(this.font, col1, top + 140, 154, 20, Component.literal("Local model name"));
		localModel.setMaxLength(100);
		localModel.setValue(cfg.localModel == null ? "" : cfg.localModel);
		localModel.setHint(Component.literal("llama3.2"));
		addRenderableWidget(localModel);

		providerBtn = Button.builder(providerLabel(cfg), b -> {
			ModConfig c = ConfigManager.get().config();
			c.provider = "local".equalsIgnoreCase(c.provider) ? "online" : "local";
			providerBtn.setMessage(providerLabel(c));
		}).bounds(col2, top, 154, 20).build();
		addRenderableWidget(providerBtn);

		hudBtn = Button.builder(hudLabel(cfg), b -> {
			ModConfig c = ConfigManager.get().config();
			c.hudVisible = !c.hudVisible;
			hudBtn.setMessage(hudLabel(c));
		}).bounds(col2, top + 28, 154, 20).build();
		addRenderableWidget(hudBtn);

		voiceBtn = Button.builder(voiceLabel(cfg), b -> {
			ModConfig c = ConfigManager.get().config();
			c.voiceEnabled = !c.voiceEnabled;
			voiceBtn.setMessage(voiceLabel(c));
		}).bounds(col2, top + 56, 154, 20).build();
		addRenderableWidget(voiceBtn);

		webBtn = Button.builder(webLabel(cfg), b -> {
			ModConfig c = ConfigManager.get().config();
			c.webLookupEnabled = !c.webLookupEnabled;
			webBtn.setMessage(webLabel(c));
		}).bounds(col2, top + 84, 154, 20).build();
		addRenderableWidget(webBtn);

		eatBtn = Button.builder(eatLabel(cfg), b -> {
			ModConfig c = ConfigManager.get().config();
			c.autoEat = !c.autoEat;
			eatBtn.setMessage(eatLabel(c));
		}).bounds(col2, top + 112, 154, 20).build();
		addRenderableWidget(eatBtn);

		fightBtn = Button.builder(fightLabel(cfg), b -> {
			ModConfig c = ConfigManager.get().config();
			c.autoFight = !c.autoFight;
			fightBtn.setMessage(fightLabel(c));
		}).bounds(col2, top + 140, 154, 20).build();
		addRenderableWidget(fightBtn);

		freeBtn = Button.builder(Component.literal("Next free model"), b -> {
			String cur = model.getValue() == null ? "" : model.getValue().trim();
			int idx = -1;
			for (int i = 0; i < Constants.FREE_FALLBACK_MODELS.length; i++) {
				if (Constants.FREE_FALLBACK_MODELS[i].equals(cur)) idx = i;
			}
			model.setValue(Constants.FREE_FALLBACK_MODELS[(idx + 1) % Constants.FREE_FALLBACK_MODELS.length]);
		}).bounds(col1, top + 174, 154, 20).build();
		addRenderableWidget(freeBtn);

		addRenderableWidget(Button.builder(Component.literal("Save"), b -> onClose())
				.bounds(col2, top + 174, 74, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> {
			if (minecraft != null) minecraft.gui.setScreen(parent);
		}).bounds(col2 + 80, top + 174, 74, 20).build());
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
		graphics.centeredText(this.font, this.title, this.width / 2, 10, 0xFF7FE7FF);
		int c = 0xFFE8F1FF;
		graphics.text(this.font, "Your name", col1, top - 9, c, false);
		graphics.text(this.font, "Companion name", col1, top + 19, c, false);
		graphics.text(this.font, "OpenRouter API key (stored in config/overmind/config.json)", col1, top + 47, c, false);
		graphics.text(this.font, "OpenRouter model (free $0 list: Next free model)", col1, top + 75, c, false);
		graphics.text(this.font, "Local model URL (when Brain = Local)", col1, top + 103, c, false);
		graphics.text(this.font, "Local model name", col1, top + 131, c, false);
		graphics.text(this.font, "Free models: z-ai/glm-5.3:free (default) -> particle-ai/particle-1:free -> nvidia/nemotron-3.5-super-vl:free -> openrouter/free", col1, top + 204, 0xFF9FC3FF, false);
	}

	@Override
	public void onClose() {
		ModConfig cfg = ConfigManager.get().config();
		cfg.playerName = safe(playerName == null ? "" : playerName.getValue(), "");
		cfg.companionName = safe(companionName == null ? "" : companionName.getValue(), "");
		cfg.apiKey = safe(apiKey == null ? "" : apiKey.getValue(), "");
		String m = safe(model == null ? "" : model.getValue(), "");
		cfg.onlineModel = m.isBlank() ? Constants.DEFAULT_ONLINE_MODEL : m;
		String lu = safe(localUrl == null ? "" : localUrl.getValue(), "");
		cfg.localUrl = lu.isBlank() ? Constants.DEFAULT_LOCAL_URL : lu;
		String lm = safe(localModel == null ? "" : localModel.getValue(), "");
		cfg.localModel = lm.isBlank() ? Constants.DEFAULT_LOCAL_MODEL : lm;
		ConfigManager.get().save();
		if (minecraft != null) minecraft.gui.setScreen(parent);
	}

	private static String safe(String s, String def) {
		return s == null ? def : s.trim();
	}
}
