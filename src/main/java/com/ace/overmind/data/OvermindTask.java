package com.ace.overmind.data;

import java.util.ArrayList;
import java.util.List;

/** A runnable order with its own little state machine. */
public final class OvermindTask {
	public String type;
	public String target = "";
	public int count = 1;
	public Integer x, y, z;
	public String structure = "";

	// runtime state
	public int depth = 0;
	public int step = 0;
	public int progress = 0;
	public int timer = 0;
	public int retries = 0;
	public int stuckTicks = 0;
	public long startedAt = System.currentTimeMillis();

	// transient scratch used while running
	public transient int tx, ty, tz;
	public transient boolean hasPos = false;
	public transient List<BlockPlacement> plan = null;
	public transient String failReason = "";
	public transient int exploreCount = 0;
	public transient boolean hintSent = false;
	public transient boolean lookupSent = false;
	public transient int px, py, pz;
	public transient boolean hasPickup = false;
	public transient String lastProgressReason = "";

	public OvermindTask() {}

	public OvermindTask(OrderSpec spec) {
		this.type = spec.type;
		this.target = spec.target;
		this.count = Math.max(1, spec.count);
		this.x = spec.x;
		this.y = spec.y;
		this.z = spec.z;
		this.structure = spec.structure;
	}

	public OrderType orderType() {
		return OrderType.parse(type);
	}

	public String label() {
		OrderType t = orderType();
		if (t == null) return type;
		return switch (t) {
			case MINE -> "mine " + count + " " + target;
			case CRAFT -> "craft " + count + " " + target;
			case SMELT -> "smelt " + count + " " + target;
			case GOTO -> "go to " + x + " " + y + " " + z;
			case BUILD -> "build " + (structure.isBlank() ? "house" : structure) + " (" + (plan == null ? "?" : plan.size()) + " blocks)";
			case EAT -> "eat something";
			case HUNT -> "hunt " + (target.isBlank() ? "hostiles" : target);
			case CHEST_TAKE -> "take " + count + " " + target + " from chest";
			case RECOVER_DROPS -> "recover my stuff";
			case UNDO -> "undo last build";
			case REMEMBER -> "remember: " + target;
			case SET_BASE -> "set base: " + target;
			case STOP -> "stop";
		};
	}

	public List<BlockPlacement> planOrEmpty() {
		if (plan == null) plan = new ArrayList<>();
		return plan;
	}
}
