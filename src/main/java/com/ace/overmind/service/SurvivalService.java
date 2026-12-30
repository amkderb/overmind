package com.ace.overmind.service;

import com.ace.overmind.chat.ChatModeManager;
import com.ace.overmind.config.ConfigManager;
import com.ace.overmind.config.ModConfig;
import com.ace.overmind.manager.PlayerManager;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;

/** Looks after the character between orders: eats when hungry, fights back when attacked. */
public final class SurvivalService {
	private static boolean eating = false;
	private static boolean fighting = false;
	private static int eatTicks = 0;

	private SurvivalService() {}

	public static boolean busy() {
		return eating || fighting;
	}

	public static void tick() {
		eating = false;
		fighting = false;
		if (!PlayerManager.ready() || !ChatModeManager.isActive()) return;
		LocalPlayer p = PlayerManager.player();
		if (p == null) return;
		ModConfig cfg = ConfigManager.get().config();

		if (cfg.autoFight) {
			LivingEntity hostile = CombatService.nearestHostile(4.5);
			if (hostile != null) {
				NavigationService.stop();
				CombatService.attackTick(hostile);
				fighting = true;
				return;
			}
		}

		if (cfg.autoEat && p.getFoodData().getFoodLevel() <= 14) {
			int slot = PlayerManager.findFoodSlot();
			if (slot >= 0) {
				NavigationService.stop();
				PlayerManager.holdSlot(slot);
				InteractionService.useFood();
				eatTicks++;
				eating = true;
				return;
			}
		}
		eatTicks = 0;
	}
}
