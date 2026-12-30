package com.ace.overmind.service;

import com.ace.overmind.manager.InventoryManager;
import com.ace.overmind.manager.PlayerManager;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;

/** Smelts raw ore into ingots in a furnace (slots: 0 input, 1 fuel, 2 output). */
public final class SmeltingService {
	public enum Status { WORKING, DONE, NEEDS_FURNACE, NEEDS_INPUT, NEEDS_FUEL, FAILED }

	private final BlockPos furnace;
	private final String output;
	private final String input;
	private final int count;
	private int phase = 0;
	private int timer = 0;
	private int produced = 0;
	private int totalTicks = 0;
	private int retries = 0;
	private String lastError = "";

	public SmeltingService(BlockPos furnace, String output, int count) {
		this.furnace = furnace;
		this.output = CraftingService.normalize(output);
		this.input = inputFor(this.output);
		this.count = Math.max(1, count);
	}

	public static String inputFor(String output) {
		return switch (CraftingService.normalize(output)) {
			case "iron_ingot" -> "raw_iron";
			case "gold_ingot" -> "raw_gold";
			case "copper_ingot" -> "raw_copper";
			case "glass" -> "sand";
			case "stone" -> "cobblestone";
			case "charcoal" -> "oak_log";
			default -> null;
		};
	}

	public static boolean hasFuel(LocalPlayer p) {
		if (p == null) return false;
		for (int i = 0; i < 36; i++) {
			ItemStack s = p.getInventory().getItem(i);
			if (s.isEmpty()) continue;
			String id = PlayerManager.shortItemId(s);
			if (id.equals("coal") || id.equals("charcoal") || id.endsWith("_planks") || id.endsWith("_log") || id.equals("stick")) return true;
		}
		return false;
	}

	public String lastError() {
		return lastError;
	}

	public String progressText() {
		return "smelting " + output + " (" + produced + "/" + count + ")";
	}

	private static void click(LocalPlayer p, int slot, int button, ContainerInput in) {
		MultiPlayerGameMode gm = PlayerManager.mc().gameMode;
		if (gm == null || p == null) return;
		gm.handleContainerInput(p.containerMenu.containerId, slot, button, in, p);
	}

	private int countSlot(LocalPlayer p, int slot) {
		return InventoryManager.slotItem(p, slot).getCount();
	}

	private int findInv(LocalPlayer p, String... ids) {
		for (String want : ids) {
			for (int i = 0; i < 36; i++) {
				ItemStack s = p.getInventory().getItem(i);
				if (!s.isEmpty() && PlayerManager.shortItemId(s).equals(want)) return i;
			}
		}
		return -1;
	}

	private int findInvPlanksOrLogs(LocalPlayer p) {
		for (int i = 0; i < 36; i++) {
			ItemStack s = p.getInventory().getItem(i);
			if (s.isEmpty()) continue;
			String id = PlayerManager.shortItemId(s);
			if (id.equals("coal") || id.equals("charcoal") || id.endsWith("_planks") || id.endsWith("_log") || id.equals("stick")) return i;
		}
		return -1;
	}

	/** Right-click n items from a player inventory slot into a furnace slot. Returns how many placed. */
	private int placeInto(LocalPlayer p, int invSlot, int furnaceSlot, int n) {
		if (invSlot < 0 || n <= 0) return 0;
		int src = InventoryManager.menuSlotForInv(p, invSlot);
		click(p, src, 0, ContainerInput.PICKUP);
		int placed = 0;
		for (int i = 0; i < n; i++) {
			int have = countSlot(p, furnaceSlot);
			if (have >= 64) break;
			click(p, furnaceSlot, 1, ContainerInput.PICKUP);
			placed++;
		}
		click(p, src, 0, ContainerInput.PICKUP);
		return placed;
	}

	public void abort() {
		LocalPlayer p = PlayerManager.player();
		if (p != null && InventoryManager.containerOpen(p)) {
			try {
				InventoryManager.closeContainer(p);
			} catch (Throwable ignored) {}
		}
	}

	public Status tick() {
		LocalPlayer p = PlayerManager.player();
		if (p == null || PlayerManager.mc().gameMode == null) {
			lastError = "no player";
			return Status.FAILED;
		}
		if (input == null) {
			lastError = "i don't know how to smelt " + output;
			return Status.FAILED;
		}
		totalTicks++;
		switch (phase) {
			case 0 -> {
				if (!InventoryManager.containerOpen(p)) {
					if (furnace == null) return Status.NEEDS_FURNACE;
					if (p.getEyePosition().distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(furnace)) > 5.0 * 5.0) {
						lastError = "too far from the furnace";
						return Status.FAILED;
					}
					InteractionService.useOn(furnace);
					phase = 1;
					timer = 6;
				} else {
					phase = 2;
				}
				return Status.WORKING;
			}
			case 1 -> {
				if (--timer > 0) return Status.WORKING;
				if (!InventoryManager.containerOpen(p)) {
					retries++;
					if (retries > 4) {
						lastError = "couldn't open the furnace";
						return finish(Status.FAILED);
					}
					if (furnace != null) InteractionService.useOn(furnace);
					timer = 6;
					return Status.WORKING;
				}
				phase = 2;
				return Status.WORKING;
			}
			case 2 -> {
				int remaining = count - produced;
				int inSlot = countSlot(p, 0);
				if (inSlot < remaining) {
					int src = findInv(p, input);
					if (src < 0 && inSlot == 0) return finish(Status.NEEDS_INPUT);
					if (src >= 0) placeInto(p, src, 0, Math.min(remaining - inSlot, 64));
				}
				if (countSlot(p, 1) == 0) {
					int fuelSlot = findInv(p, "coal", "charcoal");
					int amount;
					if (fuelSlot < 0) {
						fuelSlot = findInvPlanksOrLogs(p);
						amount = Math.min(8, Math.max(1, (int) Math.ceil(remaining * 2.0 / 3.0)));
					} else {
						amount = Math.min(4, (int) Math.ceil(remaining / 8.0));
					}
					if (fuelSlot < 0) return finish(Status.NEEDS_FUEL);
					placeInto(p, fuelSlot, 1, amount);
				}
				phase = 3;
				timer = 4;
				return Status.WORKING;
			}
			case 3 -> {
				if (timer > 0) timer--;
				if (countSlot(p, 2) > 0) {
					int moved = countSlot(p, 2);
					click(p, 2, 0, ContainerInput.QUICK_MOVE);
					produced += moved;
					timer = 2;
				}
				if (produced >= count) return finish(Status.DONE);
				if (timer == 0 && countSlot(p, 0) == 0 && produced < count) {
					int src = findInv(p, input);
					if (src >= 0) placeInto(p, src, 0, Math.min(count - produced, 64));
					if (countSlot(p, 1) == 0) {
						int fuelSlot = findInv(p, "coal", "charcoal");
						if (fuelSlot < 0) fuelSlot = findInvPlanksOrLogs(p);
						if (fuelSlot >= 0) placeInto(p, fuelSlot, 1, 2);
					}
				}
				if (totalTicks > 400 + count * 240) {
					lastError = "the furnace didn't finish in time";
					return finish(Status.FAILED);
				}
				return Status.WORKING;
			}
			default -> {
				return Status.WORKING;
			}
		}
	}

	private Status finish(Status s) {
		LocalPlayer p = PlayerManager.player();
		if (p != null && InventoryManager.containerOpen(p)) {
			try {
				InventoryManager.closeContainer(p);
			} catch (Throwable ignored) {}
		}
		return s;
	}
}
