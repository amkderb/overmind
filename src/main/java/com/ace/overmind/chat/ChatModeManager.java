package com.ace.overmind.chat;

import com.ace.overmind.manager.TaskManager;

/** OFF -> nothing; ACTIVE -> listening and working; PAUSED -> listening but not acting until "continue". */
public final class ChatModeManager {
	public enum State { OFF, ACTIVE, PAUSED }

	private static State state = State.OFF;

	private ChatModeManager() {}

	public static State state() {
		return state;
	}

	public static boolean isOn() {
		return state != State.OFF;
	}

	public static boolean isActive() {
		return state == State.ACTIVE;
	}

	public static boolean isPaused() {
		return state == State.PAUSED;
	}

	/** /om — toggles on/off. */
	public static void toggle() {
		switch (state) {
			case OFF -> {
				state = State.ACTIVE;
				TaskManager.get().resumeAll();
				ChatService.system("active. chat is private now \u2014 I'm listening. P pauses me.");
			}
			case ACTIVE -> {
				state = State.OFF;
				TaskManager.get().pauseAll();
				ChatService.system("off. chat is public again.");
				notifyHud();
			}
			case PAUSED -> {
				state = State.OFF;
				TaskManager.get().pauseAll();
				ChatService.system("off. chat is public again.");
				notifyHud();
			}
		}
	}

	public static void activate() {
		if (state == State.OFF) {
			state = State.ACTIVE;
			TaskManager.get().resumeAll();
			notifyHud();
		}
	}

	public static void pause(String reason) {
		if (state != State.ACTIVE) return;
		state = State.PAUSED;
		TaskManager.get().pauseAll();
		ChatService.system("paused (" + reason + "). say continue when you want me back.");
		notifyHud();
	}

	public static void resume() {
		if (state == State.PAUSED) {
			state = State.ACTIVE;
			ChatService.system("back on it.");
			notifyHud();
		} else if (state == State.OFF) {
			state = State.ACTIVE;
			ChatService.system("active. chat is private now.");
			notifyHud();
		}
		TaskManager.get().resumeAll();
	}

	public static void turnOff() {
		state = State.OFF;
		TaskManager.get().pauseAll();
		notifyHud();
	}

	private static void notifyHud() {
		com.ace.overmind.hud.NotificationManager.setStatus(switch (state) {
			case ACTIVE -> TaskManager.get().statusLine();
			case PAUSED -> "paused";
			case OFF -> "";
		});
	}
}
