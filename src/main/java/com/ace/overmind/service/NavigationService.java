package com.ace.overmind.service;

import com.ace.overmind.manager.PlayerManager;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** Picks Baritone when available, otherwise the simple built-in walker. */
public final class NavigationService {
	private static BlockPos goal = null;
	private static boolean usingBaritone = false;
	private static int repathTimer = 0;

	private NavigationService() {}

	/** Walks toward pos; returns true while still navigating. */
	public static boolean goTo(BlockPos pos, double stopDistance) {
		LocalPlayer p = PlayerManager.player();
		if (p == null || pos == null) return false;
		double dx = pos.getX() + 0.5 - p.getX();
		double dy = pos.getY() - p.getY();
		double dz = pos.getZ() + 0.5 - p.getZ();
		double distSq = dx * dx + dy * dy + dz * dz;
		if (distSq <= stopDistance * stopDistance) {
			stop();
			return false;
		}

		boolean changed = goal == null || !goal.equals(pos);
		goal = pos;

		boolean forceWalker = Boolean.getBoolean("overmind.builtinWalker");
		if (!forceWalker && BaritoneBridge.available()) {
			usingBaritone = true;
			MovementService.stop();
			if (changed || (!BaritoneBridge.isPathing() && repathTimer <= 0)) {
				BaritoneBridge.gotoNear(pos);
				repathTimer = 20;
			}
			if (repathTimer > 0) repathTimer--;
			if (repathTimer == 0 && !BaritoneBridge.isPathing()) repathTimer = 5;
			return true;
		}

		usingBaritone = false;
		MovementService.walkToward(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, stopDistance);
		return true;
	}

	/** Walks toward a point (entity etc.) with the built-in walker even if Baritone is installed. */
	public static boolean walkDirect(Vec3 point, double stopDistance) {
		LocalPlayer p = PlayerManager.player();
		if (p == null) return false;
		double dx = point.x - p.getX();
		double dz = point.z - p.getZ();
		if (dx * dx + dz * dz <= stopDistance * stopDistance) {
			MovementService.stop();
			return false;
		}
		MovementService.walkToward(point.x, point.y, point.z, stopDistance);
		return true;
	}

	public static void stop() {
		goal = null;
		if (usingBaritone) {
			BaritoneBridge.cancelAll();
			usingBaritone = false;
		}
		MovementService.stop();
	}

	public static boolean isNavigating() {
		return goal != null || MovementService.isWalking();
	}

	public static boolean arrived(BlockPos pos, double within) {
		LocalPlayer p = PlayerManager.player();
		if (p == null || pos == null) return false;
		double dx = pos.getX() + 0.5 - p.getX();
		double dz = pos.getZ() + 0.5 - p.getZ();
		return dx * dx + dz * dz <= within * within;
	}
}
