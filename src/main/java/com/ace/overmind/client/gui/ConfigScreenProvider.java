package com.ace.overmind.client.gui;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;

/** Opens the Cloth Config screen when Cloth Config is installed, else OverMind's own screen. */
public final class ConfigScreenProvider {
	private ConfigScreenProvider() {}

	public static Screen get(Screen parent) {
		boolean cloth = FabricLoader.getInstance().isModLoaded("cloth-config") || FabricLoader.getInstance().isModLoaded("cloth-config2");
		if (cloth) {
			try {
				Screen s = ClothConfigScreen.create(parent);
				if (s != null) return s;
			} catch (Throwable ignored) {
				// fall through to our own screen
			}
		}
		return new OverMindConfigScreen(parent);
	}
}
