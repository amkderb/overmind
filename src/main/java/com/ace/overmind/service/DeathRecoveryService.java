package com.ace.overmind.service;

import com.ace.overmind.chat.ChatService;
import com.ace.overmind.chat.ChatModeManager;
import com.ace.overmind.data.OrderSpec;
import com.ace.overmind.data.OrderType;
import com.ace.overmind.manager.PlayerManager;
import com.ace.overmind.manager.TaskManager;
import com.ace.overmind.memory.DeathRecord;
import com.ace.overmind.memory.MemoryManager;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Remembers where the character died and its stuff, then queues a recovery after respawn. */
public final class DeathRecoveryService {
	private static boolean wasDead = false;

	private DeathRecoveryService() {}

	public static void tick() {
		LocalPlayer p = PlayerManager.player();
		if (p == null) {
			wasDead = false;
			return;
		}
		boolean dead = p.isDeadOrDying();
		if (dead) {
			if (!wasDead) recordDeath(p);
			wasDead = true;
			return;
		}
		if (wasDead) {
			wasDead = false;
			if (MemoryManager.get().data().death != null && ChatModeManager.isOn()) {
				ChatService.companion("i died... going back for our stuff");
				TaskManager.get().enqueue(List.of(new OrderSpec(OrderType.RECOVER_DROPS, "", 1)));
			}
		}
	}

	private static void recordDeath(LocalPlayer p) {
		DeathRecord rec = new DeathRecord();
		rec.x = p.getX();
		rec.y = p.getY();
		rec.z = p.getZ();
		rec.dimension = PlayerManager.dimension();
		rec.time = System.currentTimeMillis();
		for (int i = 0; i < 36; i++) {
			ItemStack s = p.getInventory().getItem(i);
			if (s.isEmpty()) continue;
			rec.items.add(PlayerManager.shortItemId(s) + " x" + s.getCount());
		}
		MemoryManager.get().setDeath(rec);
		MemoryManager.get().markDirty();
	}
}
