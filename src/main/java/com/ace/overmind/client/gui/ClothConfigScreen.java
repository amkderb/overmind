package com.ace.overmind.client.gui;

import com.ace.overmind.config.ConfigManager;
import com.ace.overmind.config.Defaults;
import com.ace.overmind.config.ModConfig;
import com.ace.overmind.util.Constants;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Optional Cloth Config screen; only loaded when the Cloth Config mod is installed. */
public final class ClothConfigScreen {
	private ClothConfigScreen() {}

	public static Screen create(Screen parent) {
		ModConfig cfg = ConfigManager.get().config();
		ConfigBuilder builder = ConfigBuilder.create()
				.setParentScreen(parent)
				.setTitle(Component.literal("OverMind Settings"));
		ConfigEntryBuilder eb = builder.entryBuilder();

		ConfigCategory ai = builder.getOrCreateCategory(Component.literal("AI Brain"));
		ai.addEntry(eb.startStrField(Component.literal("Provider (online = OpenRouter, or local)"), cfg.provider)
				.setDefaultValue(Defaults.PROVIDER)
				.setSaveConsumer(v -> cfg.provider = v == null || v.isBlank() ? Defaults.PROVIDER : v.trim())
				.build());
		ai.addEntry(eb.startStrField(Component.literal("OpenRouter API key"), cfg.apiKey == null ? "" : cfg.apiKey)
				.setDefaultValue("")
				.setSaveConsumer(v -> cfg.apiKey = v == null ? "" : v.trim())
				.build());
		ai.addEntry(eb.startTextDescription(Component.literal("Free $0 OpenRouter models: " + String.join(" -> ", Constants.FREE_FALLBACK_MODELS))).build());
		ai.addEntry(eb.startStrField(Component.literal("OpenRouter model"), cfg.onlineModel == null ? "" : cfg.onlineModel)
				.setDefaultValue(Defaults.ONLINE_MODEL)
				.setSaveConsumer(v -> cfg.onlineModel = v == null || v.isBlank() ? Defaults.ONLINE_MODEL : v.trim())
				.build());
		ai.addEntry(eb.startStrField(Component.literal("Local model URL"), cfg.localUrl == null ? "" : cfg.localUrl)
				.setDefaultValue(Defaults.LOCAL_URL)
				.setSaveConsumer(v -> cfg.localUrl = v == null || v.isBlank() ? Defaults.LOCAL_URL : v.trim())
				.build());
		ai.addEntry(eb.startStrField(Component.literal("Local model name"), cfg.localModel == null ? "" : cfg.localModel)
				.setDefaultValue(Defaults.LOCAL_MODEL)
				.setSaveConsumer(v -> cfg.localModel = v == null || v.isBlank() ? Defaults.LOCAL_MODEL : v.trim())
				.build());

		ConfigCategory general = builder.getOrCreateCategory(Component.literal("Gameplay"));
		general.addEntry(eb.startStrField(Component.literal("Your name"), cfg.playerName == null ? "" : cfg.playerName)
				.setDefaultValue("")
				.setSaveConsumer(v -> cfg.playerName = v == null ? "" : v.trim())
				.build());
		general.addEntry(eb.startStrField(Component.literal("Companion name"), cfg.companionName == null ? "" : cfg.companionName)
				.setDefaultValue("")
				.setSaveConsumer(v -> cfg.companionName = v == null ? "" : v.trim())
				.build());
		general.addEntry(eb.startBooleanToggle(Component.literal("Show HUD panel"), cfg.hudVisible)
				.setDefaultValue(false)
				.setSaveConsumer(v -> cfg.hudVisible = v)
				.build());
		general.addEntry(eb.startBooleanToggle(Component.literal("Voice lines (optional)"), cfg.voiceEnabled)
				.setDefaultValue(false)
				.setSaveConsumer(v -> cfg.voiceEnabled = v)
				.build());
		general.addEntry(eb.startBooleanToggle(Component.literal("Web hints and seed-map links"), cfg.webLookupEnabled)
				.setDefaultValue(true)
				.setSaveConsumer(v -> cfg.webLookupEnabled = v)
				.build());
		general.addEntry(eb.startBooleanToggle(Component.literal("Auto-eat when hungry"), cfg.autoEat)
				.setDefaultValue(true)
				.setSaveConsumer(v -> cfg.autoEat = v)
				.build());
		general.addEntry(eb.startBooleanToggle(Component.literal("Fight back when attacked"), cfg.autoFight)
				.setDefaultValue(true)
				.setSaveConsumer(v -> cfg.autoFight = v)
				.build());

		builder.setSavingRunnable(() -> ConfigManager.get().save());
		return builder.build();
	}
}
