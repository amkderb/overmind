package com.ace.overmind.manager;

import com.ace.overmind.data.TargetSpec;
import com.ace.overmind.util.TextUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/** Everything the mod needs to know about the player and their inventory. */
public final class PlayerManager {
	private PlayerManager() {}

	public static Minecraft mc() {
		return Minecraft.getInstance();
	}

	public static LocalPlayer player() {
		return mc().player;
	}

	public static boolean ready() {
		return mc().player != null && mc().level != null && mc().gameMode != null;
	}

	public static String posString() {
		LocalPlayer p = player();
		if (p == null) return "unknown";
		return TextUtil.pos(p.blockPosition().getX(), p.blockPosition().getY(), p.blockPosition().getZ());
	}

	public static String dimension() {
		LocalPlayer p = player();
		if (p == null || p.level() == null) return "unknown";
		return p.level().dimension().identifier().toString();
	}

	public static int health() {
		LocalPlayer p = player();
		return p == null ? 0 : Math.round(p.getHealth());
	}

	public static int food() {
		LocalPlayer p = player();
		return p == null ? 0 : p.getFoodData().getFoodLevel();
	}

	public static String inventorySummary(int maxKinds) {
		LocalPlayer p = player();
		if (p == null) return "none";
		List<String> parts = new ArrayList<>();
		Inventory inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize() && parts.size() < maxKinds; i++) {
			ItemStack s = inv.getItem(i);
			if (s.isEmpty()) continue;
			parts.add(itemId(s.getItem()).replace("minecraft:", "") + " x" + s.getCount());
		}
		return parts.isEmpty() ? "empty" : String.join(", ", parts);
	}

	public static String itemId(Item item) {
		Identifier id = BuiltInRegistries.ITEM.getKey(item);
		return id == null ? "unknown" : id.toString();
	}

	public static String blockId(BlockState state) {
		Identifier id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
		return id == null ? "unknown" : id.toString();
	}

	public static String blockId(Block block) {
		Identifier id = BuiltInRegistries.BLOCK.getKey(block);
		return id == null ? "unknown" : id.toString();
	}

	public static Identifier id(String path) {
		if (path == null) path = "air";
		int colon = path.indexOf(':');
		if (colon > 0) return Identifier.fromNamespaceAndPath(path.substring(0, colon), path.substring(colon + 1));
		return Identifier.withDefaultNamespace(path);
	}

	public static Item item(String path) {
		return BuiltInRegistries.ITEM.getValue(id(path));
	}

	public static Block block(String path) {
		return BuiltInRegistries.BLOCK.getValue(id(path));
	}

	/** Count of items the player is carrying that satisfy the target. */
	public static int countTarget(String target) {
		TargetSpec spec = TargetSpec.of(target);
		int total = 0;
		LocalPlayer p = player();
		if (p == null) return 0;
		Inventory inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (s.isEmpty()) continue;
			String id = itemId(s.getItem());
			String shortId = id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
			if (spec.itemIds.contains(shortId)) total += s.getCount();
		}
		if (total == 0 && "iron_ingot".equals(spec.display)) {
		}
		return total;
	}

	public static int countItem(String itemIdPath) {
		String want = itemIdPath.contains(":") ? itemIdPath : "minecraft:" + itemIdPath;
		LocalPlayer p = player();
		if (p == null) return 0;
		int total = 0;
		Inventory inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (!s.isEmpty() && itemId(s.getItem()).equals(want)) total += s.getCount();
		}
		return total;
	}

	public static boolean hasItem(String itemIdPath) {
		return countItem(itemIdPath) > 0;
	}

	public static int findSlot(String itemIdPath) {
		String want = itemIdPath.contains(":") ? itemIdPath : "minecraft:" + itemIdPath;
		LocalPlayer p = player();
		if (p == null) return -1;
		Inventory inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (!s.isEmpty() && itemId(s.getItem()).equals(want)) return i;
		}
		return -1;
	}

	public static int findSlotAny(List<String> itemIds) {
		LocalPlayer p = player();
		if (p == null) return -1;
		Inventory inv = p.getInventory();
		for (String raw : itemIds) {
			String want = raw.contains(":") ? raw : "minecraft:" + raw;
			for (int i = 0; i < inv.getContainerSize(); i++) {
				ItemStack s = inv.getItem(i);
				if (!s.isEmpty() && itemId(s.getItem()).equals(want)) return i;
			}
		}
		return -1;
	}

	/**
	 * Makes the matching item the held item. Items in the main inventory are swapped into the
	 * hotbar using normal container clicks (same packet path as a player dragging it).
	 */
	public static boolean ensureHeld(String itemIdPath) {
		LocalPlayer p = player();
		if (p == null) return false;
		int slot = findSlot(itemIdPath);
		if (slot < 0) return false;
		if (slot < 9) {
			p.getInventory().setSelectedSlot(slot);
			return true;
		}
		return InventoryManager.swapToHotbar(slot);
	}

	/** Makes a specific player inventory slot (0-35) the held item. */
	public static boolean holdSlot(int invSlot) {
		LocalPlayer p = player();
		if (p == null || invSlot < 0 || invSlot > 35) return false;
		if (invSlot < 9) {
			p.getInventory().setSelectedSlot(invSlot);
			return true;
		}
		return InventoryManager.swapToHotbar(invSlot);
	}

	/** Short item path ("oak_log") for a stack. */
	public static String shortItemId(ItemStack stack) {
		if (stack == null || stack.isEmpty()) return "";
		String id = itemId(stack.getItem());
		return id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
	}

	/** Picks the best tool in the inventory for a given block and holds it. */
	public static boolean ensureBestToolFor(BlockState state) {
		LocalPlayer p = player();
		if (p == null) return false;
		String bid = blockId(state);
		List<String> preferences = new ArrayList<>();
		if (bid.contains("log") || bid.contains("plank") || bid.contains("wood") || bid.contains("fence") || bid.contains("door")) {
			preferences.add("netherite_axe"); preferences.add("diamond_axe"); preferences.add("iron_axe"); preferences.add("stone_axe"); preferences.add("wooden_axe"); preferences.add("golden_axe");
		} else if (bid.contains("dirt") || bid.contains("grass") || bid.contains("sand") || bid.contains("gravel") || bid.contains("clay")) {
			preferences.add("netherite_shovel"); preferences.add("diamond_shovel"); preferences.add("iron_shovel"); preferences.add("stone_shovel"); preferences.add("wooden_shovel"); preferences.add("golden_shovel");
		} else if (bid.contains("stone") || bid.contains("ore") || bid.contains("deepslate") || bid.contains("cobble") || bid.contains("andesite") || bid.contains("diorite") || bid.contains("granite")) {
			preferences.add("netherite_pickaxe"); preferences.add("diamond_pickaxe"); preferences.add("iron_pickaxe"); preferences.add("stone_pickaxe"); preferences.add("wooden_pickaxe"); preferences.add("golden_pickaxe");
		}
		for (String id : preferences) {
			if (hasItem(id)) return ensureHeld(id);
		}
		for (String id : new String[]{"diamond_pickaxe", "iron_pickaxe", "stone_pickaxe", "wooden_pickaxe", "golden_pickaxe", "netherite_pickaxe"}) {
			if (hasItem(id)) return ensureHeld(id);
		}
		return false;
	}

	public static boolean ensureBestWeapon() {
		for (String id : new String[]{"netherite_sword", "diamond_sword", "iron_sword", "stone_sword", "golden_sword", "wooden_sword",
				"netherite_axe", "diamond_axe", "iron_axe", "stone_axe", "wooden_axe"}) {
			if (hasItem(id)) return ensureHeld(id);
		}
		return false;
	}

	/** Finds a food item in the inventory (slot index) sorted by nutrition-ish preference. */
	public static int findFoodSlot() {
		LocalPlayer p = player();
		if (p == null) return -1;
		String[] foods = {"cooked_beef", "cooked_porkchop", "cooked_mutton", "cooked_chicken", "cooked_cod", "cooked_salmon", "bread",
				"baked_potato", "golden_carrot", "carrot", "apple", "melon_slice", "sweet_berries", "beetroot", "cookie", "pumpkin_pie",
				"beef", "porkchop", "mutton", "chicken", "cod", "salmon", "potato", "dried_kelp", "rotten_flesh"};
		for (String f : foods) {
			int slot = findSlot(f);
			if (slot >= 0) return slot;
		}
		return -1;
	}

	/** First item stack matching a block id (for placing). */
	public static ItemStack stackForBlock(String blockIdPath) {
		LocalPlayer p = player();
		if (p == null) return ItemStack.EMPTY;
		String want = blockIdPath.contains(":") ? blockIdPath : "minecraft:" + blockIdPath;
		Inventory inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (s.isEmpty()) continue;
			if (itemId(s.getItem()).equals(want)) return s;
		}
		return ItemStack.EMPTY;
	}

	public static Block blockForItem(Item item) {
		BlockItem bi = item instanceof BlockItem b ? b : null;
		return bi == null ? null : bi.getBlock();
	}

	public static List<ItemStack> allStacks() {
		List<ItemStack> out = new ArrayList<>();
		LocalPlayer p = player();
		if (p == null) return out;
		Inventory inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (!s.isEmpty()) out.add(s);
		}
		return out;
	}

	public static boolean isHoldingFood() {
		LocalPlayer p = player();
		return p != null && p.getMainHandItem().getItem().isEdible();
	}

	public static BlockPos feet() {
		LocalPlayer p = player();
		return p == null ? BlockPos.ZERO : p.blockPosition();
	}
}
