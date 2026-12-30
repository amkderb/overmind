package com.ace.overmind.service;

import com.ace.overmind.manager.WorldManager;

/**
 * Seed-map helpers: in singleplayer the world seed is readable, so we can point the player at a
 * Chunk Base seed map for structures (shipwrecks, bastions...) in the browser.
 */
public final class SeedCrackerService {
	private SeedCrackerService() {}

	public static long seed() {
		return WorldManager.singleplayerSeed();
	}

	/** Chunk Base seed-map link, or null on a server where the seed isn't known. */
	public static String seedMapUrl() {
		long seed = seed();
		if (seed == 0L) return null;
		return "https://www.chunkbase.com/apps/seed-map#seed=" + seed;
	}

	/** Text hint for a structure search. On a server the seed is unknown. */
	public static String structureHint(String structure) {
		String s = structure == null || structure.isBlank() ? "structures" : structure.trim();
		String url = seedMapUrl();
		if (url == null) {
			return "this is a server world, so i can't read the seed to locate a " + s + " online";
		}
		return "open the seed map and enable " + s + ": " + url;
	}

	/** Enchantment seed cracking is not part of v1 yet. */
	public static String enchantStatus() {
		return "enchant seed cracking isn't in v1 yet";
	}
}
