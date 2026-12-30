package com.ace.overmind.service;

import com.ace.overmind.chat.ChatService;
import com.ace.overmind.config.ConfigManager;
import com.ace.overmind.data.BlockChange;
import com.ace.overmind.data.BlockPlacement;
import com.ace.overmind.data.OrderSpec;
import com.ace.overmind.data.OrderType;
import com.ace.overmind.data.OvermindTask;
import com.ace.overmind.data.TargetSpec;
import com.ace.overmind.manager.InventoryManager;
import com.ace.overmind.manager.PlayerManager;
import com.ace.overmind.manager.TaskManager;
import com.ace.overmind.manager.WorldManager;
import com.ace.overmind.memory.DeathRecord;
import com.ace.overmind.memory.MemoryManager;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Runs one task at a time, one tick at a time, using only normal vanilla player actions. */
public final class TaskExecutor {
	public enum Result { RUNNING, DONE, FAILED }

	private CraftingService crafting = null;
	private SmeltingService smelting = null;
	private int buildWait = 0;
	private int buildStall = 0;
	private int undoIndex = -1;
	private int undoWait = 0;
	private BlockPos chestPos = null;
	private boolean chestOpened = false;
	private int chestWait = 0;
	private int huntQuiet = 0;
	private boolean huntedAny = false;

	public void begin(OvermindTask task) {
		crafting = null;
		smelting = null;
		buildWait = 0;
		buildStall = 0;
		undoIndex = -1;
		undoWait = 0;
		chestPos = null;
		chestOpened = false;
		chestWait = 0;
		huntQuiet = 0;
	}

	public void cancel() {
		if (crafting != null) crafting.abort();
		if (smelting != null) smelting.abort();
		crafting = null;
		smelting = null;
		MiningService.stop();
		NavigationService.stop();
		MovementService.releaseAll();
		LocalPlayer p = PlayerManager.player();
		if (p != null && InventoryManager.containerOpen(p)) {
			try {
				InventoryManager.closeContainer(p);
			} catch (Throwable ignored) {}
		}
	}

	public Result tick(OvermindTask t) {
		OrderType type = t.orderType();
		if (type == null) {
			t.failReason = "i don't know that order";
			return Result.FAILED;
		}
		if (t.depth > 5) {
			t.failReason = "missing too many things in a row";
			return Result.FAILED;
		}
		LocalPlayer p = PlayerManager.player();
		if (p == null || PlayerManager.mc().level == null) return Result.RUNNING;
		return switch (type) {
			case MINE -> tickMine(t, p);
			case CRAFT -> tickCraft(t, p);
			case SMELT -> tickSmelt(t, p);
			case GOTO -> tickGoto(t, p);
			case BUILD -> tickBuild(t, p);
			case EAT -> tickEat(t, p);
			case HUNT -> tickHunt(t, p);
			case CHEST_TAKE -> tickChest(t, p);
			case RECOVER_DROPS -> tickRecover(t, p);
			case UNDO -> tickUndo(t, p);
			case REMEMBER -> {
				MemoryManager.get().addNote(t.target);
				t.lastProgressReason = "noted";
				return Result.DONE;
			}
			case SET_BASE -> {
				BlockPos bp = p.blockPosition();
				MemoryManager.get().addBase(t.target.isBlank() ? "base" : t.target, bp.getX(), bp.getY(), bp.getZ(), PlayerManager.dimension());
				t.lastProgressReason = "base saved";
				return Result.DONE;
			}
			case STOP -> {
				return Result.DONE;
			}
		};
	}

	private static boolean matchesAny(String id, List<String> wanted) {
		if (id == null) return false;
		String cur = id.replace("minecraft:", "");
		for (String w : wanted) {
			if (cur.equals(w.replace("minecraft:", ""))) return true;
		}
		return false;
	}

	private static ItemEntity nearestItem(LocalPlayer p, double radius) {
		if (p == null || p.level() == null) return null;
		List<ItemEntity> list = p.level().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(radius), e -> e.isAlive());
		ItemEntity best = null;
		double bestD = Double.MAX_VALUE;
		for (ItemEntity it : list) {
			double dx = it.getX() - p.getX();
			double dy = it.getY() - p.getY();
			double dz = it.getZ() - p.getZ();
			double d = dx * dx + dy * dy + dz * dz;
			if (d < bestD) {
				bestD = d;
				best = it;
			}
		}
		return best;
	}

	private boolean collectNearby(OvermindTask t, LocalPlayer p) {
		ItemEntity it = nearestItem(p, 4.0);
		if (it == null) {
			t.hasPickup = false;
			t.timer = 0;
			return false;
		}
		double dx = it.getX() - p.getX();
		double dz = it.getZ() - p.getZ();
		if (dx * dx + dz * dz > 1.2 * 1.2) {
			NavigationService.walkDirect(new Vec3(it.getX(), it.getY(), it.getZ()), 0.6);
			t.timer++;
			if (t.timer > 80) {
				t.hasPickup = false;
				t.timer = 0;
			}
			return true;
		}
		t.timer++;
		if (t.timer > 40) {
			t.hasPickup = false;
			t.timer = 0;
			return false;
		}
		return true;
	}

	private static int pickaxeTierFor(String blockId) {
		String b = blockId.replace("minecraft:", "");
		if (b.contains("diamond_ore") || b.contains("gold_ore") || b.contains("redstone_ore") || b.contains("lapis_ore") || b.contains("emerald_ore")) return 3;
		if (b.contains("iron_ore") || b.contains("copper_ore")) return 2;
		if (b.equals("stone") || b.contains("cobblestone") || b.contains("deepslate") || b.contains("coal_ore")
				|| b.contains("andesite") || b.contains("diorite") || b.contains("granite") || b.contains("netherrack")) return 1;
		return 0;
	}

	private static int bestPickaxeTier() {
		if (PlayerManager.hasItem("netherite_pickaxe") || PlayerManager.hasItem("diamond_pickaxe")) return 4;
		if (PlayerManager.hasItem("iron_pickaxe")) return 3;
		if (PlayerManager.hasItem("stone_pickaxe")) return 2;
		if (PlayerManager.hasItem("wooden_pickaxe") || PlayerManager.hasItem("golden_pickaxe")) return 1;
		return 0;
	}

	private static String toolNeededFor(TargetSpec spec) {
		int need = 0;
		for (String b : spec.blockIds) need = Math.max(need, pickaxeTierFor(b));
		if (need == 0) return null;
		int have = bestPickaxeTier();
		if (have >= need) return null;
		if (have == 0) return "wooden_pickaxe";
		if (have < 2 && need >= 2) return "stone_pickaxe";
		if (have < 3 && need >= 3) return "iron_pickaxe";
		return null;
	}

	private static void requestSub(OvermindTask t, List<OrderSpec> subs) {
		TaskManager.get().runSubOrders(t, subs);
	}

	private Result tickMine(OvermindTask t, LocalPlayer p) {
		TargetSpec spec = TargetSpec.of(t.target);
		int have = PlayerManager.countTarget(t.target);
		t.progress = have;
		if (have >= t.count) {
			t.hasPos = false;
			t.hasPickup = false;
			MiningService.stop();
			NavigationService.stop();
			return Result.DONE;
		}
		if (t.hasPickup) {
			if (collectNearby(t, p)) return Result.RUNNING;
			t.progress = PlayerManager.countTarget(t.target);
		}

		String needTool = toolNeededFor(spec);
		if (needTool != null) {
			t.lastProgressReason = "need a " + needTool.replace('_', ' ');
			MiningService.stop();
			requestSub(t, List.of(new OrderSpec(OrderType.CRAFT, needTool, 1)));
			return Result.RUNNING;
		}

		if (t.hasPos) {
			BlockPos pos = new BlockPos(t.tx, t.ty, t.tz);
			String cur = WorldManager.blockIdAt(pos);
			if (matchesAny(cur, spec.blockIds)) {
				double dx = pos.getX() + 0.5 - p.getX();
				double dy = pos.getY() + 0.5 - p.getEyeY();
				double dz = pos.getZ() + 0.5 - p.getZ();
				double distSq = dx * dx + dy * dy + dz * dz;
				if (distSq <= 4.6 * 4.6) {
					NavigationService.stop();
					boolean gone = MiningService.mine(pos);
					t.lastProgressReason = "mining " + cur + " at " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
					if (gone) {
						t.hasPos = false;
						t.hasPickup = true;
						t.timer = 0;
						t.px = pos.getX();
						t.py = pos.getY();
						t.pz = pos.getZ();
					}
					return Result.RUNNING;
				}
				MiningService.stop();
				NavigationService.goTo(pos, 1.8);
				t.lastProgressReason = "walking to " + cur;
				return Result.RUNNING;
			}
			t.hasPos = false;
			MiningService.stop();
		}

		if (t.timer > 0) {
			t.timer--;
			return Result.RUNNING;
		}

		BlockPos origin = p.blockPosition();
		BlockPos target = WorldManager.findNearest(spec.blockIds, origin, com.ace.overmind.util.Constants.BLOCK_SEARCH_RADIUS);
		if (target != null) {
			t.tx = target.getX();
			t.ty = target.getY();
			t.tz = target.getZ();
			t.hasPos = true;
			t.lastProgressReason = "found " + WorldManager.blockIdAt(target);
			return Result.RUNNING;
		}

		if (!t.hintSent) {
			t.hintSent = true;
			String hint = WebLookupService.yHint(t.target);
			if (ConfigManager.get().config().webLookupEnabled && hint != null && !hint.isBlank()) {
				ChatService.system("looking for " + t.target + ": " + hint);
			}
			String url = SeedCrackerService.seedMapUrl();
			if (ConfigManager.get().config().webLookupEnabled && url != null) {
				ChatService.system("seed map: " + url);
			}
		}

		if (t.exploreCount >= 6) {
			t.failReason = "couldn't find " + t.target + " around here";
			return Result.FAILED;
		}
		t.exploreCount++;
		int[] dirsX = {16, 0, -16, 0};
		int[] dirsZ = {0, 16, 0, -16};
		int i = (t.exploreCount - 1) % 4;
		BlockPos explore = origin.offset(dirsX[i], 0, dirsZ[i]);
		NavigationService.goTo(explore, 1.5);
		t.timer = 60;
		t.lastProgressReason = "searching further for " + t.target;
		return Result.RUNNING;
	}

	private Result tickCraft(OvermindTask t, LocalPlayer p) {
		String target = CraftingService.normalize(t.target);
		int have = CraftingService.countTarget(target);
		t.progress = have;
		if (have >= t.count) {
			crafting = null;
			return Result.DONE;
		}
		CraftingService.Recipe recipe = CraftingService.recipeFor(target);
		if (recipe == null) {
			t.failReason = "i don't know a recipe for " + target.replace('_', ' ');
			return Result.FAILED;
		}
		int remaining = t.count - have;
		int cycles = (int) Math.ceil(remaining / (double) recipe.outputCount);
		List<OrderSpec> subs = subOrdersForRecipe(recipe, cycles);
		if (!subs.isEmpty()) {
			t.lastProgressReason = "gathering materials for " + target.replace('_', ' ');
			requestSub(t, subs);
			return Result.RUNNING;
		}

		BlockPos station = null;
		if (recipe.needsTable) {
			station = BuildingService.findCraftingTable(p, 5);
			if (station == null) {
				if (PlayerManager.hasItem("crafting_table")) {
					BlockPos spot = BuildingService.findPlaceSpot(p);
					if (spot == null) {
						t.failReason = "no room to put a crafting table";
						return Result.FAILED;
					}
					InteractionService.placeBlock(spot, "crafting_table");
					t.timer = 4;
					t.lastProgressReason = "placing a crafting table";
					return Result.RUNNING;
				}
				int tables = PlayerManager.countItem("crafting_table");
				t.lastProgressReason = "crafting a crafting table first";
				requestSub(t, List.of(new OrderSpec(OrderType.CRAFT, "crafting_table", tables + 1)));
				return Result.RUNNING;
			}
			double dx = station.getX() + 0.5 - p.getX();
			double dy = station.getY() + 0.5 - p.getY();
			double dz = station.getZ() + 0.5 - p.getZ();
			if (dx * dx + dy * dy + dz * dz > 4.0 * 4.0) {
				NavigationService.goTo(station, 1.5);
				t.lastProgressReason = "walking to the crafting table";
				return Result.RUNNING;
			}
			NavigationService.stop();
		}

		if (crafting == null) {
			crafting = new CraftingService(target, remaining, station);
		}
		CraftingService.Status st = crafting.tick();
		switch (st) {
			case WORKING -> {
				t.lastProgressReason = crafting.progressText();
				return Result.RUNNING;
			}
			case DONE -> {
				crafting = null;
				t.progress = CraftingService.countTarget(target);
				t.lastProgressReason = "crafted " + target.replace('_', ' ');
				return Result.DONE;
			}
			case NEEDS_TABLE -> {
				crafting = null;
				t.lastProgressReason = "need a crafting table";
				requestSub(t, List.of(new OrderSpec(OrderType.CRAFT, "crafting_table", PlayerManager.countItem("crafting_table") + 1)));
				return Result.RUNNING;
			}
			case MISSING -> {
				crafting = null;
				t.lastProgressReason = "gathering missing ingredients";
				return Result.RUNNING;
			}
			case FAILED -> {
				t.failReason = crafting == null || crafting.lastError().isBlank() ? "crafting failed" : crafting.lastError();
				crafting = null;
				return Result.FAILED;
			}
		}
		return Result.RUNNING;
	}

	private List<OrderSpec> subOrdersForRecipe(CraftingService.Recipe recipe, int cycles) {
		Map<Character, Integer> deficits = CraftingService.deficits(recipe, cycles);
		List<OrderSpec> subs = new ArrayList<>();
		if (deficits.isEmpty()) return subs;
		for (Map.Entry<Character, Integer> e : deficits.entrySet()) {
			char key = e.getKey();
			int missing = e.getValue();
			switch (key) {
				case 'L' -> subs.add(new OrderSpec(OrderType.MINE, "logs", CraftingService.countGroup('L') + missing));
				case 'P' -> subs.add(new OrderSpec(OrderType.CRAFT, "planks", CraftingService.countGroup('P') + missing));
				case 'S' -> subs.add(new OrderSpec(OrderType.CRAFT, "stick", CraftingService.countGroup('S') + missing));
				case 'C' -> subs.add(new OrderSpec(OrderType.MINE, "cobblestone", CraftingService.countGroup('C') + missing));
				case 'O' -> subs.add(new OrderSpec(OrderType.MINE, "coal", CraftingService.countGroup('O') + missing));
				case 'I' -> {
					int raw = PlayerManager.countItem("raw_iron");
					if (raw >= missing) {
						subs.add(new OrderSpec(OrderType.SMELT, "iron_ingot", CraftingService.countGroup('I') + missing));
					} else {
						subs.add(new OrderSpec(OrderType.MINE, "raw_iron", raw + missing));
					}
				}
				default -> { }
			}
			break;
		}
		return subs;
	}

	private Result tickSmelt(OvermindTask t, LocalPlayer p) {
		String out = CraftingService.normalize(t.target);
		if (out.equals("iron") || out.equals("iron_ore")) out = "iron_ingot";
		if (out.equals("gold")) out = "gold_ingot";
		if (out.equals("copper")) out = "copper_ingot";
		String input = SmeltingService.inputFor(out);
		if (input == null) {
			t.failReason = "i don't know how to smelt " + out.replace('_', ' ');
			return Result.FAILED;
		}
		int have = PlayerManager.countItem(out);
		t.progress = have;
		if (have >= t.count) {
			smelting = null;
			return Result.DONE;
		}
		int need = t.count - have;

		BlockPos furnace = BuildingService.findFurnace(p, 5);
		if (furnace == null) {
			if (PlayerManager.hasItem("furnace")) {
				BlockPos spot = BuildingService.findPlaceSpot(p);
				if (spot == null) {
					t.failReason = "no room to put the furnace";
					return Result.FAILED;
				}
				InteractionService.placeBlock(spot, "furnace");
				t.timer = 4;
				t.lastProgressReason = "placing the furnace";
				return Result.RUNNING;
			}
			t.lastProgressReason = "crafting a furnace first";
			requestSub(t, List.of(new OrderSpec(OrderType.CRAFT, "furnace", PlayerManager.countItem("furnace") + 1)));
			return Result.RUNNING;
		}

		if (smelting == null) {
			int haveInput = PlayerManager.countItem(input);
			if (haveInput < need) {
				t.lastProgressReason = "getting " + input.replace('_', ' ');
				requestSub(t, List.of(new OrderSpec(OrderType.MINE, input, haveInput + need)));
				return Result.RUNNING;
			}
			if (!SmeltingService.hasFuel(p)) {
				t.lastProgressReason = "getting fuel";
				requestSub(t, List.of(new OrderSpec(OrderType.MINE, "coal", 1)));
				return Result.RUNNING;
			}
			double dx = furnace.getX() + 0.5 - p.getX();
			double dy = furnace.getY() + 0.5 - p.getY();
			double dz = furnace.getZ() + 0.5 - p.getZ();
			if (dx * dx + dy * dy + dz * dz > 4.0 * 4.0) {
				NavigationService.goTo(furnace, 1.5);
				t.lastProgressReason = "walking to the furnace";
				return Result.RUNNING;
			}
			NavigationService.stop();
			smelting = new SmeltingService(furnace, out, need);
		}

		SmeltingService.Status st = smelting.tick();
		switch (st) {
			case WORKING -> {
				t.lastProgressReason = smelting.progressText();
				t.progress = PlayerManager.countItem(out);
				return Result.RUNNING;
			}
			case DONE -> {
				smelting = null;
				t.progress = PlayerManager.countItem(out);
				return Result.DONE;
			}
			case NEEDS_INPUT -> {
				smelting = null;
				int haveInput = PlayerManager.countItem(input);
				requestSub(t, List.of(new OrderSpec(OrderType.MINE, input, haveInput + Math.max(1, t.count - PlayerManager.countItem(out)))));
				return Result.RUNNING;
			}
			case NEEDS_FUEL -> {
				smelting = null;
				requestSub(t, List.of(new OrderSpec(OrderType.MINE, "coal", 1)));
				return Result.RUNNING;
			}
			case NEEDS_FURNACE -> {
				smelting = null;
				requestSub(t, List.of(new OrderSpec(OrderType.CRAFT, "furnace", 1)));
				return Result.RUNNING;
			}
			case FAILED -> {
				t.failReason = smelting == null || smelting.lastError().isBlank() ? "smelting failed" : smelting.lastError();
				smelting = null;
				return Result.FAILED;
			}
		}
		return Result.RUNNING;
	}

	private Result tickGoto(OvermindTask t, LocalPlayer p) {
		if (t.x == null || t.y == null || t.z == null) {
			t.failReason = "no destination";
			return Result.FAILED;
		}
		BlockPos goal = new BlockPos(t.x, t.y, t.z);
		double dx = goal.getX() + 0.5 - p.getX();
		double dy = goal.getY() - p.getY();
		double dz = goal.getZ() + 0.5 - p.getZ();
		double dist = Math.sqrt(dx * dx + dz * dz);
		t.progress = (int) Math.max(0, 1000 - dist);
		t.lastProgressReason = "walking (" + (int) dist + " blocks left)";
		if (dist <= 2.0 && Math.abs(dy) <= 2.5) {
			NavigationService.stop();
			return Result.DONE;
		}
		NavigationService.goTo(goal, 1.5);
		return Result.RUNNING;
	}

	private Result tickBuild(OvermindTask t, LocalPlayer p) {
		if (t.plan == null) {
			BlockPos center = BuildingService.anchorCenter(p, t.structure);
			t.plan = BuildingService.plan(t.structure, center, p.getDirection());
			t.tx = center.getX();
			t.ty = center.getY();
			t.tz = center.getZ();
			t.hasPos = true;
			MemoryManager.get().clearBuildChanges();
			t.progress = 0;
		}
		List<BlockPlacement> plan = t.plan;
		int doneCount = 0;
		int next = -1;
		for (int i = 0; i < plan.size(); i++) {
			BlockPlacement e = plan.get(i);
			BlockPos pos = new BlockPos(e.x, e.y, e.z);
			String cur = WorldManager.blockIdAt(pos);
			if (BuildingService.matches(cur, e.block)) {
				doneCount++;
				continue;
			}
			if (next < 0 && InteractionService.isReplaceable(pos) && InteractionService.hitFor(pos) != null) next = i;
		}
		t.progress = doneCount;
		if (doneCount >= plan.size()) {
			NavigationService.stop();
			t.progress = plan.size();
			t.lastProgressReason = "build finished";
			return Result.DONE;
		}
		if (buildWait > 0) {
			buildWait--;
			return Result.RUNNING;
		}
		if (next < 0) {
			buildStall++;
			if (buildStall > 80) {
				t.failReason = "the build got blocked";
				return Result.FAILED;
			}
			return Result.RUNNING;
		}
		buildStall = 0;

		String plank = BuildingService.heldPlank(p);
		if (plank == null) {
			t.lastProgressReason = "crafting planks for the build";
			int need = plan.size() - doneCount;
			requestSub(t, List.of(new OrderSpec(OrderType.CRAFT, "planks", CraftingService.countTarget("planks") + need)));
			return Result.RUNNING;
		}

		BlockPlacement e = plan.get(next);
		BlockPos target = new BlockPos(e.x, e.y, e.z);
		BlockPos center = new BlockPos(t.tx, t.ty, t.tz);
		double dx = target.getX() + 0.5 - p.getX();
		double dy = target.getY() + 0.5 - p.getEyeY();
		double dz = target.getZ() + 0.5 - p.getZ();
		double distSq = dx * dx + dy * dy + dz * dz;
		if (distSq > 4.3 * 4.3) {
			BlockPos approach = BuildingService.approachPoint(target, center);
			NavigationService.goTo(approach, 1.2);
			t.lastProgressReason = "walking to place blocks (" + doneCount + "/" + plan.size() + ")";
			return Result.RUNNING;
		}
		NavigationService.stop();
		String oldId = WorldManager.blockIdAt(target);
		boolean ok = InteractionService.placeBlock(target, plank);
		if (ok) {
			MemoryManager.get().addBuildChange(new BlockChange(target.getX(), target.getY(), target.getZ(), oldId, plank));
			buildWait = 1;
			t.progress = doneCount + 1;
		} else {
			buildWait = 2;
		}
		t.lastProgressReason = "placing " + plank + " (" + doneCount + "/" + plan.size() + ")";
		return Result.RUNNING;
	}

	private Result tickEat(OvermindTask t, LocalPlayer p) {
		if (p.getFoodData().getFoodLevel() >= 18) {
			NavigationService.stop();
			return Result.DONE;
		}
		int slot = PlayerManager.findFoodSlot();
		if (slot < 0) {
			t.failReason = "no food in the inventory";
			return Result.FAILED;
		}
		NavigationService.stop();
		PlayerManager.holdSlot(slot);
		InteractionService.useFood();
		t.timer++;
		t.progress = p.getFoodData().getFoodLevel();
		t.lastProgressReason = "eating (food " + p.getFoodData().getFoodLevel() + "/20)";
		if (t.timer > 400) {
			t.failReason = "eating didn't seem to work";
			return Result.FAILED;
		}
		return Result.RUNNING;
	}

	private Result tickHunt(OvermindTask t, LocalPlayer p) {
		LivingEntity target = CombatService.nearestHostile(16.0);
		if (target == null) {
			huntQuiet++;
			if (huntQuiet > 60) {
				t.progress++;
				NavigationService.stop();
				return Result.DONE;
			}
			return Result.RUNNING;
		}
		huntQuiet = 0;
		huntedAny = true;
		CombatService.attackTick(target);
		t.progress = 1;
		t.lastProgressReason = "fighting " + target.getName().getString();
		return Result.RUNNING;
	}

	private Result tickChest(OvermindTask t, LocalPlayer p) {
		TargetSpec spec = TargetSpec.of(t.target);
		if (chestPos == null || !isChestBlock(WorldManager.blockIdAt(chestPos))) {
			chestPos = BuildingService.findChest(p, 12);
			chestOpened = false;
			chestWait = 0;
			if (chestPos == null) {
				t.failReason = "no chest nearby";
				return Result.FAILED;
			}
		}
		if (!chestOpened) {
			double dx = chestPos.getX() + 0.5 - p.getX();
			double dy = chestPos.getY() + 0.5 - p.getY();
			double dz = chestPos.getZ() + 0.5 - p.getZ();
			if (dx * dx + dy * dy + dz * dz > 4.0 * 4.0) {
				NavigationService.goTo(chestPos, 1.5);
				t.lastProgressReason = "walking to the chest";
				return Result.RUNNING;
			}
			NavigationService.stop();
			if (chestWait > 0) {
				chestWait--;
				if (InventoryManager.containerOpen(p)) {
					chestOpened = true;
				} else if (chestWait == 0) {
					t.retries++;
					if (t.retries > 4) {
						t.failReason = "couldn't open the chest";
						return Result.FAILED;
					}
					InteractionService.useOn(chestPos);
					chestWait = 6;
				}
				return Result.RUNNING;
			}
			InteractionService.useOn(chestPos);
			chestWait = 6;
			return Result.RUNNING;
		}
		int size = p.containerMenu.slots.size();
		int station = Math.max(0, size - 36);
		int moved = 0;
		for (int i = 0; i < station && moved < t.count; i++) {
			ItemStack s = InventoryManager.slotItem(p, i);
			if (s.isEmpty()) continue;
			String id = PlayerManager.shortItemId(s);
			if (matchesAny(id, spec.itemIds)) {
				int n = s.getCount();
				if (p.containerMenu.getCarried().isEmpty()) {
					PlayerManager.mc().gameMode.handleContainerInput(p.containerMenu.containerId, i, 0, net.minecraft.world.inventory.ContainerInput.QUICK_MOVE, p);
					moved += n;
				}
			}
		}
		InventoryManager.closeContainer(p);
		chestPos = null;
		chestOpened = false;
		t.progress = moved;
		if (moved == 0) {
			t.failReason = "the chest didn't have " + t.target.replace('_', ' ');
			return Result.FAILED;
		}
		return Result.DONE;
	}

	private static boolean isChestBlock(String id) {
		return id.equals("chest") || id.equals("trapped_chest") || id.equals("barrel");
	}

	private Result tickRecover(OvermindTask t, LocalPlayer p) {
		DeathRecord rec = MemoryManager.get().data().death;
		if (rec == null) return Result.DONE;
		if (rec.dimension != null && !rec.dimension.isBlank() && !rec.dimension.equals(PlayerManager.dimension())) {
			t.failReason = "my stuff is in another dimension (" + rec.dimension + ")";
			return Result.FAILED;
		}
		double dx = rec.x - p.getX();
		double dy = rec.y - p.getY();
		double dz = rec.z - p.getZ();
		double distSq = dx * dx + dz * dz;
		if (distSq > 3.0 * 3.0 || Math.abs(dy) > 4.0) {
			BlockPos deathPos = BlockPos.containing(rec.x, rec.y, rec.z);
			NavigationService.goTo(deathPos, 2.0);
			t.lastProgressReason = "walking back to where i died";
			t.progress = (int) Math.max(0, 1000 - Math.sqrt(distSq));
			return Result.RUNNING;
		}
		ItemEntity it = nearestItem(p, 8.0);
		if (it != null) {
			double ix = it.getX() - p.getX();
			double iz = it.getZ() - p.getZ();
			if (ix * ix + iz * iz > 1.0) {
				NavigationService.walkDirect(new Vec3(it.getX(), it.getY(), it.getZ()), 0.6);
			}
			t.timer++;
			if (t.timer < 400) {
				t.lastProgressReason = "picking up dropped stuff";
				return Result.RUNNING;
			}
		}
		NavigationService.stop();
		MemoryManager.get().clearDeath();
		t.lastProgressReason = "recovered " + rec.items.size() + " stacks";
		return Result.DONE;
	}

	private Result tickUndo(OvermindTask t, LocalPlayer p) {
		List<BlockChange> changes = MemoryManager.get().undoSnapshot();
		if (changes.isEmpty()) {
			t.failReason = "nothing to undo";
			return Result.FAILED;
		}
		if (undoWait > 0) {
			undoWait--;
			return Result.RUNNING;
		}
		if (undoIndex < 0) undoIndex = changes.size() - 1;
		while (undoIndex >= 0) {
			BlockChange c = changes.get(undoIndex);
			BlockPos pos = new BlockPos(c.x, c.y, c.z);
			String cur = WorldManager.blockIdAt(pos);
			if (cur.equals("air")) {
				undoIndex--;
				continue;
			}
			if (!BuildingService.matches(cur, c.newBlock)) {
				undoIndex--;
				continue;
			}
			double dx = pos.getX() + 0.5 - p.getX();
			double dy = pos.getY() + 0.5 - p.getEyeY();
			double dz = pos.getZ() + 0.5 - p.getZ();
			if (dx * dx + dy * dy + dz * dz > 4.3 * 4.3) {
				NavigationService.goTo(pos, 1.5);
				t.lastProgressReason = "walking back to undo";
				return Result.RUNNING;
			}
			NavigationService.stop();
			boolean oldIsAir = c.oldBlock == null || c.oldBlock.isBlank() || c.oldBlock.equals("air");
			if (oldIsAir) {
				boolean gone = MiningService.mine(pos);
				if (gone) {
					undoIndex--;
					undoWait = 2;
					t.progress++;
				}
				t.lastProgressReason = "removing " + cur;
				return Result.RUNNING;
			}
			if (!WorldManager.isAir(pos)) {
				MiningService.mine(pos);
				return Result.RUNNING;
			}
			MiningService.stop();
			InteractionService.placeBlock(pos, c.oldBlock);
			undoIndex--;
			undoWait = 3;
			t.progress++;
			return Result.RUNNING;
		}
		MemoryManager.get().clearBuildChanges();
		NavigationService.stop();
		return Result.DONE;
	}
}
