package com.ace.overmind.service;

import com.ace.overmind.manager.InventoryManager;
import com.ace.overmind.manager.PlayerManager;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Crafts an item through the vanilla container-click path (no commands): the player's 2x2
 * inventory grid for small recipes, or a crafting table's 3x3 grid for the rest.
 */
public final class CraftingService {
	public enum Status { WORKING, DONE, NEEDS_TABLE, MISSING, FAILED }

	/** One recipe: pattern of 3 rows max; chars are ingredient groups (L log, P planks, S stick, C cobblestone, O coal, I iron). */
	public static final class Recipe {
		public final String output; // item id path, or "planks" (any wood)
		public final int outputCount;
		public final String[] pattern;
		public final boolean needsTable;

		Recipe(String output, int outputCount, String[] pattern, boolean needsTable) {
			this.output = output;
			this.outputCount = outputCount;
			this.pattern = pattern;
			this.needsTable = needsTable;
		}

		public int rows() {
			return pattern.length;
		}

		public int cols() {
			int c = 0;
			for (String r : pattern) c = Math.max(c, r.length());
			return c;
		}
	}

	private static final Map<String, Recipe> RECIPES = new LinkedHashMap<>();

	static {
		RECIPES.put("planks", new Recipe("planks", 4, new String[]{"L"}, false));
		RECIPES.put("stick", new Recipe("stick", 4, new String[]{"P", "P"}, false));
		RECIPES.put("crafting_table", new Recipe("crafting_table", 1, new String[]{"PP", "PP"}, false));
		RECIPES.put("torch", new Recipe("torch", 4, new String[]{"O", "S"}, false));
		RECIPES.put("chest", new Recipe("chest", 1, new String[]{"PPP", "P P", "PPP"}, true));
		RECIPES.put("furnace", new Recipe("furnace", 1, new String[]{"CCC", "C C", "CCC"}, true));
		RECIPES.put("wooden_pickaxe", new Recipe("wooden_pickaxe", 1, new String[]{"PPP", " S ", " S "}, true));
		RECIPES.put("stone_pickaxe", new Recipe("stone_pickaxe", 1, new String[]{"CCC", " S ", " S "}, true));
		RECIPES.put("iron_pickaxe", new Recipe("iron_pickaxe", 1, new String[]{"III", " S ", " S "}, true));
		RECIPES.put("wooden_axe", new Recipe("wooden_axe", 1, new String[]{"PP", "PS", " S"}, true));
		RECIPES.put("stone_axe", new Recipe("stone_axe", 1, new String[]{"CC", "CS", " S"}, true));
		RECIPES.put("wooden_sword", new Recipe("wooden_sword", 1, new String[]{"P", "P", "S"}, false));
		RECIPES.put("stone_sword", new Recipe("stone_sword", 1, new String[]{"C", "C", "S"}, false));
		RECIPES.put("iron_sword", new Recipe("iron_sword", 1, new String[]{"I", "I", "S"}, true));
	}

	private final Recipe recipe;
	private final int targetCount; // how many output items to add
	private final int cyclesNeeded;
	private final BlockPos station;
	private int cyclesDone = 0;
	private int phase = 0; // 0 check, 2 verify, 3 after take, 4 after cleanup, 5 waiting for table screen
	private int timer = 0;
	private int retries = 0;
	private String lastError = "";

	public CraftingService(String item, int count, BlockPos station) {
		String key = normalize(item);
		this.recipe = recipeFor(key);
		this.targetCount = Math.max(1, count);
		this.cyclesNeeded = recipe == null ? 0 : (int) Math.ceil(targetCount / (double) recipe.outputCount);
		this.station = station;
	}

	public static String normalize(String raw) {
		String t = raw == null ? "" : raw.trim().toLowerCase().replace("minecraft:", "").replace(' ', '_');
		while (t.endsWith("_")) t = t.substring(0, t.length() - 1);
		return t;
	}

	public static Recipe recipeFor(String raw) {
		String t = normalize(raw);
		if (t.endsWith("_planks") || t.endsWith("_log") || t.equals("logs") || t.equals("log")) t = "planks";
		if (t.equals("sticks")) t = "stick";
		if (t.endsWith("_pickaxe")) {
			if (t.startsWith("netherite") || t.startsWith("diamond")) return null;
		}
		return RECIPES.get(t);
	}

	public static boolean itemMatches(char key, String itemPath) {
		if (itemPath == null) return false;
		switch (key) {
			case 'L':
				return itemPath.endsWith("_log");
			case 'P':
				return itemPath.endsWith("_planks");
			case 'S':
				return itemPath.equals("stick");
			case 'C':
				return itemPath.equals("cobblestone");
			case 'O':
				return itemPath.equals("coal") || itemPath.equals("charcoal");
			case 'I':
				return itemPath.equals("iron_ingot");
			default:
				return false;
		}
	}

	/** How many of each ingredient group the pattern needs per craft. */
	public static Map<Character, Integer> ingredients(Recipe r) {
		Map<Character, Integer> out = new LinkedHashMap<>();
		for (String row : r.pattern) {
			for (int i = 0; i < row.length(); i++) {
				char c = row.charAt(i);
				if (c == ' ') continue;
				out.merge(c, 1, Integer::sum);
			}
		}
		return out;
	}

	public static String groupDisplay(char key) {
		return switch (key) {
			case 'L' -> "logs";
			case 'P' -> "planks";
			case 'S' -> "sticks";
			case 'C' -> "cobblestone";
			case 'O' -> "coal";
			case 'I' -> "iron_ingot";
			default -> String.valueOf(key);
		};
	}

	/** Total count in the player's inventory (slots 0-35) matching an ingredient group. */
	public static int countGroup(char key) {
		LocalPlayer p = PlayerManager.player();
		if (p == null) return 0;
		int total = 0;
		for (int i = 0; i < 36; i++) {
			ItemStack s = p.getInventory().getItem(i);
			if (!s.isEmpty() && itemMatches(key, PlayerManager.shortItemId(s))) total += s.getCount();
		}
		return total;
	}

	/** How many of each group is still missing (negative = covered). */
	public static Map<Character, Integer> deficits(Recipe r, int cycles) {
		Map<Character, Integer> need = ingredients(r);
		Map<Character, Integer> out = new LinkedHashMap<>();
		for (Map.Entry<Character, Integer> e : need.entrySet()) {
			int required = e.getValue() * Math.max(1, cycles);
			int have = countGroup(e.getKey());
			if (have < required) out.put(e.getKey(), required - have);
		}
		return out;
	}

	/** Counts what the CRAFT task target already has in the inventory. "planks" counts any wood. */
	public static int countTarget(String raw) {
		String t = normalize(raw);
		LocalPlayer p = PlayerManager.player();
		if (p == null) return 0;
		int total = 0;
		for (int i = 0; i < 36; i++) {
			ItemStack s = p.getInventory().getItem(i);
			if (s.isEmpty()) continue;
			String id = PlayerManager.shortItemId(s);
			if (t.endsWith("_planks") || t.equals("planks")) {
				if (id.endsWith("_planks")) total += s.getCount();
			} else if (t.endsWith("_log") || t.equals("logs") || t.equals("log")) {
				if (id.endsWith("_log")) total += s.getCount();
			} else if (t.equals("stick") || t.equals("sticks")) {
				if (id.equals("stick")) total += s.getCount();
			} else if (id.equals(t)) {
				total += s.getCount();
			}
		}
		return total;
	}

	public int targetCount() {
		return targetCount;
	}

	public Recipe recipe() {
		return recipe;
	}

	public String lastError() {
		return lastError;
	}

	public String progressText() {
		if (recipe == null) return "no recipe";
		return "crafting " + recipe.output + " (" + Math.min(cyclesDone * recipe.outputCount, targetCount) + "/" + targetCount + ")";
	}

	public void abort() {
		LocalPlayer p = PlayerManager.player();
		if (p != null) {
			if (InventoryManager.containerOpen(p)) {
				cleanupGrid(p);
				try {
					InventoryManager.closeContainer(p);
				} catch (Throwable ignored) {}
			}
		}
	}

	private static void click(LocalPlayer p, int slot, int button, ContainerInput input) {
		MultiPlayerGameMode gm = PlayerManager.mc().gameMode;
		if (gm == null || p == null) return;
		gm.handleContainerInput(p.containerMenu.containerId, slot, button, input, p);
	}

	private boolean useTable() {
		return recipe != null && recipe.needsTable;
	}

	private int gridSize(LocalPlayer p) {
		return p.containerMenu == p.inventoryMenu ? 4 : 9;
	}

	private int gridSlotFor(LocalPlayer p, int row, int col) {
		if (p.containerMenu == p.inventoryMenu) return 1 + row * 2 + col;
		return 1 + row * 3 + col;
	}

	private boolean gridDirty(LocalPlayer p) {
		int n = gridSize(p);
		for (int i = 1; i <= n; i++) {
			if (!InventoryManager.slotItem(p, i).isEmpty()) return true;
		}
		return false;
	}

	private void cleanupGrid(LocalPlayer p) {
		int n = gridSize(p);
		for (int i = 1; i <= n; i++) {
			if (!InventoryManager.slotItem(p, i).isEmpty()) click(p, i, 0, ContainerInput.QUICK_MOVE);
		}
	}

	private int findInvWith(LocalPlayer p, char key) {
		for (int i = 0; i < 36; i++) {
			ItemStack s = p.getInventory().getItem(i);
			if (!s.isEmpty() && itemMatches(key, PlayerManager.shortItemId(s))) return i;
		}
		return -1;
	}

	private boolean placeOne(LocalPlayer p, int gridSlot, char key) {
		int invSlot = findInvWith(p, key);
		if (invSlot < 0) return false;
		int src = InventoryManager.menuSlotForInv(p, invSlot);
		click(p, src, 0, ContainerInput.PICKUP);      // pick the stack up
		click(p, gridSlot, 1, ContainerInput.PICKUP); // right-click drops one into the grid
		click(p, src, 0, ContainerInput.PICKUP);      // put the rest back
		return true;
	}

	private boolean placeIngredients(LocalPlayer p) {
		if (p.containerMenu == null) return false;
		boolean twoByTwo = p.containerMenu == p.inventoryMenu;
		if (!twoByTwo && useTable()) {
			// 3x3 table grid
			for (int row = 0; row < recipe.pattern.length; row++) {
				String prow = recipe.pattern[row];
				for (int col = 0; col < prow.length(); col++) {
					char c = prow.charAt(col);
					if (c == ' ') continue;
					if (!placeOne(p, gridSlotFor(p, row, col), c)) return false;
				}
			}
			return true;
		}
		// 2x2 inventory grid: only patterns up to 2x2 fit
		if (recipe.rows() > 2 || recipe.cols() > 2) return false;
		for (int row = 0; row < recipe.pattern.length; row++) {
			String prow = recipe.pattern[row];
			for (int col = 0; col < prow.length(); col++) {
				char c = prow.charAt(col);
				if (c == ' ') continue;
				if (!placeOne(p, gridSlotFor(p, row, col), c)) return false;
			}
		}
		return true;
	}

	private boolean resultReady(LocalPlayer p) {
		return !InventoryManager.slotItem(p, 0).isEmpty();
	}

	public Status tick() {
		LocalPlayer p = PlayerManager.player();
		if (p == null || PlayerManager.mc().gameMode == null) {
			lastError = "no player";
			return Status.FAILED;
		}
		if (recipe == null) {
			lastError = "no recipe";
			return Status.FAILED;
		}
		switch (phase) {
			case 0 -> {
				if (cyclesDone >= cyclesNeeded) return finish(Status.DONE);
				if (useTable()) {
					if (!InventoryManager.containerOpen(p)) {
						if (station == null) return Status.NEEDS_TABLE;
						if (p.getEyePosition().distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(station)) > 5.0 * 5.0) {
							lastError = "too far from the crafting table";
							return Status.FAILED;
						}
						InteractionService.useOn(station);
						phase = 5;
						timer = 6;
						return Status.WORKING;
					}
				} else if (InventoryManager.containerOpen(p)) {
					InventoryManager.closeContainer(p);
					timer = 3;
					return Status.WORKING;
				}
				if (gridDirty(p)) {
					cleanupGrid(p);
					phase = 4;
					timer = 3;
					return Status.WORKING;
				}
				if (!placeIngredients(p)) {
					lastError = "missing ingredients for " + recipe.output;
					return finish(Status.MISSING);
				}
				phase = 2;
				timer = 4;
				return Status.WORKING;
			}
			case 5 -> {
				if (--timer > 0) return Status.WORKING;
				if (!InventoryManager.containerOpen(p)) {
					retries++;
					if (retries > 4) {
						lastError = "couldn't open the crafting table";
						return finish(Status.FAILED);
					}
					if (station != null) InteractionService.useOn(station);
					timer = 6;
					return Status.WORKING;
				}
				phase = 0;
				return Status.WORKING;
			}
			case 2 -> {
				if (--timer > 0) return Status.WORKING;
				if (resultReady(p)) {
					click(p, 0, 0, ContainerInput.QUICK_MOVE);
					cyclesDone++;
					phase = 3;
					timer = 4;
				} else {
					retries++;
					if (retries > 12) {
						lastError = "the grid didn't make " + recipe.output;
						return finish(Status.FAILED);
					}
					phase = 0;
					timer = 1;
				}
				return Status.WORKING;
			}
			case 3 -> {
				if (--timer > 0) return Status.WORKING;
				phase = 0;
				return Status.WORKING;
			}
			case 4 -> {
				if (--timer > 0) return Status.WORKING;
				phase = 0;
				return Status.WORKING;
			}
			default -> {
				return Status.WORKING;
			}
		}
	}

	private Status finish(Status status) {
		LocalPlayer p = PlayerManager.player();
		if (p != null && InventoryManager.containerOpen(p)) {
			if (gridDirty(p)) cleanupGrid(p);
			try {
				InventoryManager.closeContainer(p);
			} catch (Throwable ignored) {}
		}
		return status;
	}
}
