package com.ace.overmind.util;

/** Fixed names, paths and defaults. */
public final class Constants {
	private Constants() {}

	public static final String MOD_ID = "overmind";
	public static final String DEFAULT_COMPANION = "OverMind";
	public static final String DEFAULT_ONLINE_URL = "https://openrouter.ai/api/v1";
	public static final String DEFAULT_ONLINE_MODEL = "z-ai/glm-5.3:free";
	/** Free ($0) OpenRouter models offered as fallbacks in /om config, default first. */
	public static final String[] FREE_FALLBACK_MODELS = {
			"z-ai/glm-5.3:free",
			"particle-ai/particle-1:free",
			"nvidia/nemotron-3.5-super-vl:free",
			"openrouter/free"
	};
	public static final String OPENROUTER_HOMEPAGE = "https://openrouter.ai";
	public static final String DEFAULT_LOCAL_URL = "http://localhost:11434";
	public static final String DEFAULT_LOCAL_MODEL = "llama3.2";
	public static final int MAX_HISTORY = 40;
	public static final int BLOCK_SEARCH_RADIUS = 24;
}
