package com.ace.overmind.manager;

import com.ace.overmind.api.APIManager;
import com.ace.overmind.chat.ChatModeManager;
import com.ace.overmind.chat.ChatService;
import com.ace.overmind.config.ConfigManager;
import com.ace.overmind.config.ModConfig;
import com.ace.overmind.data.OrderSpec;
import com.ace.overmind.data.OrderType;
import com.ace.overmind.data.OvermindTask;
import com.ace.overmind.hud.NotificationManager;
import com.ace.overmind.memory.MemoryManager;
import com.ace.overmind.service.MiningService;
import com.ace.overmind.service.NavigationService;
import com.ace.overmind.service.SurvivalService;
import com.ace.overmind.service.TaskExecutor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Owns the order queue, the confirmation prompt, the running task and task progress for the HUD. */
public final class TaskManager {
	private static final TaskManager INSTANCE = new TaskManager();

	private final ArrayDeque<OvermindTask> queue = new ArrayDeque<>();
	private final TaskExecutor executor = new TaskExecutor();
	private OvermindTask current = null;
	private boolean paused = false;
	private List<OrderSpec> pendingOrders = null;
	private String pendingPlan = "";
	private int lastProgress = -1;
	private final APIManager api = new APIManager();

	private TaskManager() {}

	public static TaskManager get() {
		return INSTANCE;
	}

	public void enqueue(List<OrderSpec> orders) {
		if (orders == null) return;
		for (OrderSpec s : orders) {
			if (s == null || s.orderType() == null || s.orderType() == OrderType.STOP) continue;
			queue.addLast(new OvermindTask(s));
		}
		refreshHud();
	}

	public void propose(List<OrderSpec> orders, String plan) {
		pendingOrders = orders == null ? null : new ArrayList<>(orders);
		pendingPlan = plan == null ? "" : plan;
		MemoryManager.get().setLastPlan(pendingPlan);
		refreshHud();
	}

	public boolean hasPendingPrompt() {
		return pendingOrders != null && !pendingOrders.isEmpty();
	}

	public void confirmPending() {
		if (pendingOrders == null) return;
		List<OrderSpec> list = pendingOrders;
		pendingOrders = null;
		MemoryManager.get().logExplain("player confirmed plan: " + pendingPlan);
		enqueue(list);
	}

	public void denyPending() {
		pendingOrders = null;
		pendingPlan = "";
		MemoryManager.get().setLastPlan("");
		refreshHud();
	}

	public void pauseAll() {
		paused = true;
		executor.cancel();
		refreshHud();
	}

	public void resumeAll() {
		paused = false;
		refreshHud();
	}

	public void stopAll(boolean announce) {
		queue.clear();
		current = null;
		pendingOrders = null;
		pendingPlan = "";
		executor.cancel();
		MemoryManager.get().setLastPlan("");
		NotificationManager.setCurrentTask("");
		NotificationManager.setStep("");
		NotificationManager.setQueue(0);
		NotificationManager.setStatus("idle");
		if (announce) MemoryManager.get().logExplain("player said stop: cleared the queue");
		refreshHud();
	}

	/** Pushes the current task back behind a set of prerequisites. */
	public void runSubOrders(OvermindTask parent, List<OrderSpec> subs) {
		if (parent == null || subs == null || subs.isEmpty()) return;
		executor.cancel();
		parent.depth++;
		parent.step = 0;
		parent.timer = 0;
		parent.stuckTicks = 0;
		queue.addFirst(parent);
		for (int i = subs.size() - 1; i >= 0; i--) {
			OvermindTask sub = new OvermindTask(subs.get(i));
			sub.depth = parent.depth;
			queue.addFirst(sub);
		}
		current = null;
		lastProgress = -1;
		NotificationManager.setStep("getting ready: " + subs.get(0).type.toLowerCase() + " " + subs.get(0).target);
		refreshHud();
	}

	public boolean isIdle() {
		return current == null && queue.isEmpty() && !hasPendingPrompt();
	}

	public boolean isBusy() {
		return current != null || !queue.isEmpty();
	}

	public OvermindTask currentTask() {
		return current;
	}

	public int progress() {
		return current == null ? -1 : current.progress;
	}

	public int queueSize() {
		return queue.size();
	}

	public void tick() {
		if (paused || !ChatModeManager.isActive() || !PlayerManager.ready()) return;
		if (current == null) {
			if (queue.isEmpty()) {
				refreshHud();
				NotificationManager.setStatus("idle");
				return;
			}
			current = queue.pollFirst();
			lastProgress = -1;
			executor.begin(current);
			NotificationManager.setCurrentTask(current.label());
			NotificationManager.setStep("starting");
		}

		OrderType type = current.orderType();
		if (SurvivalService.busy() && type != OrderType.EAT && type != OrderType.HUNT) {
			NotificationManager.setStep("handling danger/food");
			return;
		}

		TaskExecutor.Result result = executor.tick(current);
		if (result == TaskExecutor.Result.RUNNING) {
			if (current.progress != lastProgress) {
				lastProgress = current.progress;
				current.stuckTicks = 0;
			} else {
				current.stuckTicks++;
			}
			if (current.stuckTicks > 1800) {
				current.stuckTicks = 0;
				current.retries++;
				NavigationService.stop();
				MiningService.stop();
				executor.cancel();
				if (current.retries > 4) {
					result = TaskExecutor.Result.FAILED;
					current.failReason = "i got stuck on " + current.label();
				}
			}
		}
		if (result == TaskExecutor.Result.RUNNING) {
			NotificationManager.setStep(current.lastProgressReason == null ? "" : current.lastProgressReason);
			refreshHud();
			return;
		}
		if (result == TaskExecutor.Result.DONE) finishCurrent(current, true);
		else finishCurrent(current, false);
		refreshHud();
	}

	private void finishCurrent(OvermindTask task, boolean ok) {
		executor.cancel();
		if (ok) {
			MemoryManager.get().data().relationship.ordersCompleted++;
			MemoryManager.get().data().relationship.affinity++;
			MemoryManager.get().markDirty();
			MemoryManager.get().logExplain("finished " + task.label() + (task.lastProgressReason.isBlank() ? "" : " (" + task.lastProgressReason + ")"));
			ChatService.companion(taskDoneLine(task));
		} else {
			String reason = task.failReason == null || task.failReason.isBlank() ? "something went wrong" : task.failReason;
			MemoryManager.get().logExplain("couldn't finish " + task.label() + ": " + reason);
			ChatService.companion("couldn't finish " + task.label() + ": " + reason);
			if (!queue.isEmpty()) {
				queue.clear();
				ChatService.system("cleared the rest of the queue because that step failed");
			}
		}
		NotificationManager.setCurrentTask("");
		NotificationManager.setStep("");
		NotificationManager.setStatus(queue.isEmpty() ? "idle" : "queued: " + queue.size());
		current = null;
		lastProgress = -1;
		MemoryManager.get().save();
	}

	private static String taskDoneLine(OvermindTask task) {
		OrderType t = task.orderType();
		if (t == null) return "done";
		return switch (t) {
			case MINE -> "mined " + task.count + " " + task.target.replace('_', ' ');
			case CRAFT -> "crafted " + task.target.replace('_', ' ');
			case SMELT -> "smelted " + task.target.replace('_', ' ');
			case GOTO -> "made it there";
			case BUILD -> "build's done";
			case EAT -> "ate something";
			case HUNT -> "all clear";
			case CHEST_TAKE -> "took it from the chest";
			case RECOVER_DROPS -> "got my stuff back";
			case UNDO -> "undone";
			case REMEMBER -> "noted";
			case SET_BASE -> "base saved";
			default -> "done";
		};
	}

	public String statusLine() {
		if (NotificationManager.thinking()) return "thinking...";
		if (current != null) return "working: " + current.label();
		if (!queue.isEmpty()) return "queued: " + queue.size();
		if (hasPendingPrompt()) return "waiting for your yes";
		return "idle";
	}

	public String statusDetails() {
		StringBuilder sb = new StringBuilder();
		if (current != null) {
			sb.append("doing: ").append(current.label());
			if (current.lastProgressReason != null && !current.lastProgressReason.isBlank()) sb.append(" (").append(current.lastProgressReason).append(")");
		} else {
			sb.append("nothing running right now");
		}
		if (!queue.isEmpty()) {
			sb.append(" | queued: ").append(queue.size());
			OvermindTask next = queue.peekFirst();
			if (next != null) sb.append(" (next: ").append(next.label()).append(")");
		}
		if (hasPendingPrompt()) sb.append(" | waiting for a yes/no on a plan");
		if (paused) sb.append(" | paused");
		sb.append(" | brain: ").append(brainSummary());
		return sb.toString();
	}

	private String brainSummary() {
		ModConfig cfg = ConfigManager.get().config();
		if (!api.hasBrain(cfg)) return "offline (no key set, rule parser only)";
		if ("local".equalsIgnoreCase(cfg.provider)) return "local: " + cfg.localModel;
		return "OpenRouter: " + cfg.onlineModel;
	}

	private void refreshHud() {
		NotificationManager.setQueue(queue.size());
		NotificationManager.setProvider(brainSummary());
		if (ChatModeManager.isActive() && !NotificationManager.thinking()) {
			NotificationManager.setStatus(statusLine());
		}
	}
}
