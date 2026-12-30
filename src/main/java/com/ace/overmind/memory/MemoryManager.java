package com.ace.overmind.memory;

import com.ace.overmind.config.ConfigManager;
import com.ace.overmind.data.BlockChange;
import com.ace.overmind.util.JsonUtil;
import com.ace.overmind.util.Logger;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Persistent memory: conversation, world, relationship, death recovery and the "why" log.
 * Saved to config/overmind/overmind.json.
 */
public final class MemoryManager {
	private static final MemoryManager INSTANCE = new MemoryManager();
	private MemoryFile data = new MemoryFile();
	private boolean loaded = false;
	private int dirtyCounter = 0;

	private MemoryManager() {}

	public static MemoryManager get() {
		return INSTANCE;
	}

	private Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve("overmind").resolve("overmind.json");
	}

	public MemoryFile data() {
		if (!loaded) load();
		return data;
	}

	public void load() {
		loaded = true;
		try {
			MemoryFile read = JsonUtil.read(path(), MemoryFile.class);
			if (read != null) data = read;
			normalize();
			Logger.info("Memory loaded (" + data.conversation.messages.size() + " messages, " + data.world.notes.size() + " notes)");
		} catch (Exception e) {
			Logger.error("Memory load failed", e);
			data = new MemoryFile();
			normalize();
		}
	}

	private void normalize() {
		if (data.conversation == null) data.conversation = new ConversationMemory();
		if (data.conversation.messages == null) data.conversation.messages = new ArrayList<>();
		if (data.world == null) data.world = new WorldMemory();
		if (data.world.bases == null) data.world.bases = new ArrayList<>();
		if (data.world.notes == null) data.world.notes = new ArrayList<>();
		if (data.world.chests == null) data.world.chests = new ArrayList<>();
		if (data.world.lastBuildChanges == null) data.world.lastBuildChanges = new ArrayList<>();
		if (data.relationship == null) data.relationship = new RelationshipMemory();
		if (data.explainLog == null) data.explainLog = new ArrayList<>();
	}

	public void save() {
		normalize();
		data.relationship.companionName = ConfigManager.get().companionName();
		data.relationship.playerName = ConfigManager.get().playerName();
		JsonUtil.write(path(), data);
		dirtyCounter = 0;
	}

	public void markDirty() {
		dirtyCounter++;
	}

	public boolean shouldAutosave() {
		return dirtyCounter > 0;
	}

	public void addConversation(String role, String content) {
		data().conversation.add(role, content);
		markDirty();
	}

	public void addNote(String note) {
		data().world.addNote(note);
		markDirty();
	}

	public void addBase(String name, int x, int y, int z, String dimension) {
		data().world.addBase(new BaseRecord(name, x, y, z, dimension));
		markDirty();
	}

	public void addBuildChange(BlockChange change) {
		if (change == null) return;
		data().world.lastBuildChanges.add(change);
		markDirty();
	}

	public void setLastBuildChanges(List<BlockChange> changes) {
		data().world.lastBuildChanges = changes == null ? new ArrayList<>() : new ArrayList<>(changes);
		markDirty();
	}

	public List<BlockChange> undoSnapshot() {
		return new ArrayList<>(data().world.lastBuildChanges);
	}

	public void clearBuildChanges() {
		data().world.lastBuildChanges = new ArrayList<>();
		markDirty();
	}

	public void setDeath(DeathRecord record) {
		data().death = record;
		markDirty();
	}

	public void clearDeath() {
		data().death = null;
		markDirty();
	}

	public void logExplain(String text) {
		if (text == null || text.isBlank()) return;
		data().explainLog.add(System.currentTimeMillis() + " | " + text);
		while (data().explainLog.size() > 12) data().explainLog.remove(0);
		markDirty();
	}

	public List<String> recentExplains(int n) {
		List<String> log = data().explainLog;
		if (log.size() <= n) return new ArrayList<>(log);
		return new ArrayList<>(log.subList(log.size() - n, log.size()));
	}

	public String lastExplain() {
		List<String> log = data().explainLog;
		return log.isEmpty() ? "nothing yet" : log.get(log.size() - 1);
	}

	public void setLastPlan(String plan) {
		data().lastPlan = plan == null ? "" : plan;
		markDirty();
	}
}
