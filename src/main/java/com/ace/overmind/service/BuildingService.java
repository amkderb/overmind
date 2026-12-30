package com.ace.overmind.service;

import com.ace.overmind.data.BlockPlacement;
import com.ace.overmind.manager.PlayerManager;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Generates build plans (house, tower, castle) made of whatever planks the player has. */
public final class BuildingService {
	private BuildingService() {}

	/** A planks item the player is actually carrying (for placing), or null. */
	public static String heldPlank(LocalPlayer p) {
		if (p == null) return null;
		for (int i = 0; i < 36; i++) {
			ItemStack s = p.getInventory().getItem(i);
			if (!s.isEmpty()) {
				String id = PlayerManager.shortItemId(s);
				if (id.endsWith("_planks")) return id;
			}
		}
		return null;
	}

	/** Best guess at the wood type we'll end up with: carried planks, else planks from carried logs. */
	public static String pickPlank(LocalPlayer p) {
		String held = heldPlank(p);
		if (held != null) return held;
		if (p == null) return null;
		for (int i = 0; i < 36; i++) {
			ItemStack s = p.getInventory().getItem(i);
			if (!s.isEmpty()) {
				String id = PlayerManager.shortItemId(s);
				if (id.endsWith("_log")) return id.substring(0, id.length() - 4) + "_planks";
			}
		}
		return null;
	}

	/** Number of blocks the plan for this structure needs. */
	public static int planSize(String structure) {
		String s = normalizeStructure(structure);
		return switch (s) {
			case "tower" -> 55;
			case "castle" -> 143;
			default -> 31;
		};
	}

	public static String normalizeStructure(String structure) {
		String s = structure == null ? "" : structure.trim().toLowerCase();
		if (s.isEmpty()) return "house";
		if (s.equals("shelter") || s.equals("hut")) return "house";
		return s;
	}

	/** The center of the footprint: a couple of blocks ahead of the player, at their feet height. */
	public static BlockPos anchorCenter(LocalPlayer p, String structure) {
		Direction dir = p.getDirection();
		int ahead = normalizeStructure(structure).equals("castle") ? 5 : 2;
		BlockPos base = p.blockPosition();
		return new BlockPos(base.getX() + dir.getStepX() * ahead, base.getY(), base.getZ() + dir.getStepZ() * ahead);
	}

	/** Plan entries use the placeholder block id "planks"; the actual wood type is picked when placing. */
	public static List<BlockPlacement> plan(String structure, BlockPos center, Direction facing) {
		String s = normalizeStructure(structure);
		return switch (s) {
			case "tower" -> boxPlan(center, 1, 6, facing, true);
			case "castle" -> boxPlan(center, 3, 4, facing, true);
			default -> boxPlan(center, 1, 3, facing, true);
		};
	}

	/** Square box centered on center with half-width radius (1 = 3x3, 3 = 7x7), walls wallHeight high + roof, door gap toward the player. */
	private static List<BlockPlacement> boxPlan(BlockPos center, int radius, int wallHeight, Direction facing, boolean roof) {
		List<BlockPlacement> out = new ArrayList<>();
		int cx = center.getX(), cy = center.getY(), cz = center.getZ();
		int doorX = cx - facing.getStepX() * radius;
		int doorZ = cz - facing.getStepZ() * radius;

		for (int y = 0; y < wallHeight; y++) {
			for (int dx = -radius; dx <= radius; dx++) {
				for (int dz = -radius; dz <= radius; dz++) {
					boolean perimeter = Math.abs(dx) == radius || Math.abs(dz) == radius;
					if (!perimeter) continue;
					int x = cx + dx, z = cz + dz;
					if (x == doorX && z == doorZ && y < 2) continue; // door gap, 2 high
					out.add(new BlockPlacement(x, cy + y, z, "planks"));
				}
			}
		}
		if (roof) {
			int ry = cy + wallHeight;
			for (int dx = -radius; dx <= radius; dx++) {
				for (int dz = -radius; dz <= radius; dz++) {
					out.add(new BlockPlacement(cx + dx, ry, cz + dz, "planks"));
				}
			}
		}
		out.sort(Comparator.comparingInt((BlockPlacement b) -> b.y)
				.thenComparingInt(b -> -(Math.abs(b.x - cx) + Math.abs(b.z - cz))));
		return out;
	}

	/** Where to stand while placing a plan cell: two blocks out from the footprint edge nearest it. */
	public static BlockPos approachPoint(BlockPos target, BlockPos center) {
		int dx = Integer.signum(target.getX() - center.getX());
		int dz = Integer.signum(target.getZ() - center.getZ());
		if (dx == 0 && dz == 0) { dx = 1; dz = 1; }
		int ax = target.getX() + dx * 2;
		int az = target.getZ() + dz * 2;
		return new BlockPos(ax, center.getY(), az);
	}

	/** True when a world block id satisfies a plan entry ("planks" matches any wood planks). */
	public static boolean matches(String worldBlockId, String wanted) {
		if (worldBlockId == null || wanted == null) return false;
		String w = worldBlockId.replace("minecraft:", "");
		String want = wanted.replace("minecraft:", "");
		if (want.equals("planks")) return w.endsWith("_planks");
		return w.equals(want);
	}

	public static BlockPos findCraftingTable(LocalPlayer p, int radius) {
		return findBlock(p, radius, "crafting_table");
	}

	public static BlockPos findFurnace(LocalPlayer p, int radius) {
		BlockPos f = findBlock(p, radius, "furnace");
		if (f != null) return f;
		return findBlock(p, radius, "blast_furnace");
	}

	public static BlockPos findChest(LocalPlayer p, int radius) {
		BlockPos c = findBlock(p, radius, "chest");
		if (c != null) return c;
		c = findBlock(p, radius, "trapped_chest");
		if (c != null) return c;
		return findBlock(p, radius, "barrel");
	}

	public static BlockPos findBlock(LocalPlayer p, int radius, String blockId) {
		if (p == null) return null;
		BlockPos origin = p.blockPosition();
		BlockPos best = null;
		double bestD = Double.MAX_VALUE;
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dy = -3; dy <= 3; dy++) {
				for (int dz = -radius; dz <= radius; dz++) {
					m.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
					String id = com.ace.overmind.manager.WorldManager.blockIdAt(m);
					if (id.equals(blockId)) {
						double d = m.distSqr(origin);
						if (d < bestD) {
							bestD = d;
							best = m.immutable();
						}
					}
				}
			}
		}
		return best;
	}

	/** A free ground-level spot next to the player where a station block can go. */
	public static BlockPos findPlaceSpot(LocalPlayer p) {
		if (p == null) return null;
		BlockPos base = p.blockPosition();
		Direction facing = p.getDirection();
		// sides and behind first so station blocks don't sit where a build ahead of the player goes
		Direction[] dirs = {facing.getClockWise(), facing.getCounterClockWise(), facing.getOpposite(), facing, Direction.UP};
		for (Direction d : dirs) {
			BlockPos pos = base.relative(d);
			if (com.ace.overmind.manager.WorldManager.isAir(pos) && com.ace.overmind.manager.WorldManager.isAir(pos.above())) return pos;
		}
		return null;
	}
}
