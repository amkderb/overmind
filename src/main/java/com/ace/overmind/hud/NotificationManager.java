package com.ace.overmind.hud;

/** Holds the live status lines the HUD panel shows. */
public final class NotificationManager {
	private static volatile String status = "";
	private static volatile boolean thinking = false;
	private static volatile String step = "";
	private static volatile String currentTask = "";
	private static volatile int queueCount = 0;
	private static volatile String provider = "offline";

	private NotificationManager() {}

	public static void setStatus(String s) {
		status = s == null ? "" : s;
	}

	public static String status() {
		return status;
	}

	public static void setThinking(boolean b) {
		thinking = b;
	}

	public static boolean thinking() {
		return thinking;
	}

	public static void setStep(String s) {
		step = s == null ? "" : s;
	}

	public static String step() {
		return step;
	}

	public static void setCurrentTask(String s) {
		currentTask = s == null ? "" : s;
	}

	public static String currentTask() {
		return currentTask;
	}

	public static void setQueue(int n) {
		queueCount = Math.max(0, n);
	}

	public static int queueCount() {
		return queueCount;
	}

	public static void setProvider(String p) {
		provider = p == null || p.isBlank() ? "offline" : p;
	}

	public static String provider() {
		return provider;
	}
}
