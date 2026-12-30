package com.ace.overmind;

import com.ace.overmind.util.Logger;
import net.fabricmc.api.ModInitializer;

/**
 * Common entrypoint. OverMind is a client-side mod in v1; this only boots the logger.
 */
public final class OverMind implements ModInitializer {
	public static final String MOD_ID = "overmind";

	@Override
	public void onInitialize() {
		Logger.init();
		Logger.info("OverMind common init");
	}
}
