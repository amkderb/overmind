package com.ace.overmind.manager;

import com.ace.overmind.util.Logger;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;

/**
 * Inventory manipulation through the same container-click path the vanilla client uses
 * (no commands, works on real servers in survival).
 */
public final class InventoryManager {
	private InventoryManager() {}

	/** Menu slot index for a player Inventory slot (0-8 hotbar, 9-35 main). */
	public static int menuSlotForInventorySlot(int invSlot) {
		if (invSlot < 9) return 36 + invSlot;
		return invSlot;
	}

	public static int inventorySlotForMenuSlot(int menuSlot) {
		if (menuSlot >= 36 && menuSlot <= 44) return menuSlot - 36;
		if (menuSlot >= 9 && menuSlot <= 35) return menuSlot;
		return -1;
	}

	/**
	 * Menu slot index for a player inventory slot (0-8 hotbar, 9-35 main) in whatever menu is
	 * currently open: the inventory 2x2 menu, a crafting table, a furnace or any container.
	 */
	public static int menuSlotForInv(LocalPlayer p, int invSlot) {
		if (p.containerMenu == p.inventoryMenu) {
			return invSlot < 9 ? 36 + invSlot : invSlot;
		}
		int size = p.containerMenu.slots.size();
		if (size >= 46) {
			// crafting table: result 0, grid 1-9, inventory 10-45 (main 10-36, hotbar 37-45)
			return invSlot < 9 ? 37 + invSlot : 10 + (invSlot - 9);
		}
		if (size >= 39 && size < 46) {
			// furnace: input 0, fuel 1, output 2, inventory 3-38 (main 3-29, hotbar 30-38)
			return invSlot < 9 ? 30 + invSlot : 3 + (invSlot - 9);
		}
		int base = Math.max(0, size - 36);
		return invSlot < 9 ? base + 27 + invSlot : base + (invSlot - 9);
	}

	/** True when a container (not the player's own 2x2 inventory) is open. */
	public static boolean containerOpen(LocalPlayer p) {
		return p != null && p.containerMenu != null && p.containerMenu != p.inventoryMenu;
	}

	public static ItemStack slotItem(LocalPlayer p, int menuSlot) {
		if (p == null || p.containerMenu == null) return ItemStack.EMPTY;
		if (menuSlot < 0 || menuSlot >= p.containerMenu.slots.size()) return ItemStack.EMPTY;
		return p.containerMenu.slots.get(menuSlot).getItem();
	}

	private static void click(LocalPlayer p, int containerId, int slot, int button, ContainerInput input) {
		PlayerManager.mc().gameMode.handleContainerInput(containerId, slot, button, input, p);
	}

	/** Swaps a main-inventory item into the currently selected hotbar slot (or the first free hotbar slot). */
	public static boolean swapToHotbar(int invSlot) {
		LocalPlayer p = PlayerManager.player();
		if (p == null || PlayerManager.mc().gameMode == null) return false;
		if (invSlot < 0 || invSlot > 35) return false;
		if (invSlot < 9) {
			p.getInventory().setSelectedSlot(invSlot);
			return true;
		}
		InventoryMenu menu = p.inventoryMenu;
		int containerId = menu.containerId;
		int sourceMenuSlot = menuSlotForInventorySlot(invSlot);
		int hotbarInvSlot = p.getInventory().getSelectedSlot();
		if (hotbarInvSlot < 0 || hotbarInvSlot > 8) hotbarInvSlot = 0;
		int targetMenuSlot = 36 + hotbarInvSlot;

		click(p, containerId, sourceMenuSlot, 0, ContainerInput.PICKUP);
		if (!menu.getCarried().isEmpty()) {
			click(p, containerId, targetMenuSlot, 0, ContainerInput.PICKUP);
			if (!menu.getCarried().isEmpty()) {
				click(p, containerId, sourceMenuSlot, 0, ContainerInput.PICKUP);
			}
		}
		p.getInventory().setSelectedSlot(hotbarInvSlot);
		return true;
	}

	/** Moves up to count items of a type out of a container slot to the player's inventory. */
	public static void quickMove(LocalPlayer p, int menuSlot) {
		if (p == null || PlayerManager.mc().gameMode == null) return;
		click(p, p.containerMenu.containerId, menuSlot, 0, ContainerInput.QUICK_MOVE);
	}

	/** Picks up one item from a menu slot (left click) and drops it on another menu slot. */
	public static void moveOne(LocalPlayer p, int fromMenuSlot, int toMenuSlot) {
		if (p == null || PlayerManager.mc().gameMode == null) return;
		int cid = p.containerMenu.containerId;
		click(p, cid, fromMenuSlot, 0, ContainerInput.PICKUP);
		if (!p.containerMenu.getCarried().isEmpty()) {
			click(p, cid, toMenuSlot, 1, ContainerInput.PICKUP);
			if (!p.containerMenu.getCarried().isEmpty()) {
				click(p, cid, fromMenuSlot, 0, ContainerInput.PICKUP);
			}
		}
	}

	/** Left-click a slot once (picks the whole stack on the cursor). */
	public static void pickUp(LocalPlayer p, int menuSlot) {
		if (p == null || PlayerManager.mc().gameMode == null) return;
		click(p, p.containerMenu.containerId, menuSlot, 0, ContainerInput.PICKUP);
	}

	/** Left-click a slot again (places what's on the cursor). */
	public static void place(LocalPlayer p, int menuSlot) {
		pickUp(p, menuSlot);
	}

	public static void closeContainer(LocalPlayer p) {
		if (p == null) return;
		try {
			if (p.hasContainerOpen()) p.closeContainer();
		} catch (Throwable t) {
			Logger.warn("closeContainer: " + t.getMessage());
		}
		if (PlayerManager.mc().gui.screen() != null && !(PlayerManager.mc().gui.screen() instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen)) {
			PlayerManager.mc().gui.setScreen(null);
		}
	}

	public static ItemStack carried(LocalPlayer p) {
		return p == null ? ItemStack.EMPTY : p.containerMenu.getCarried();
	}
}
