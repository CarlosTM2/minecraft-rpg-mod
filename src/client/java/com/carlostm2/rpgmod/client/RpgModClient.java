package com.carlostm2.rpgmod.client;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.client.hud.RpgHud;
import com.carlostm2.rpgmod.client.screen.ClassSelectScreen;
import com.carlostm2.rpgmod.client.screen.StatsScreen;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;

public class RpgModClient implements ClientModInitializer {
	public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(RpgMod.id("rpg"));
	public static KeyMapping statsKey;

	@Override
	public void onInitializeClient() {
		statsKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.rpgmod.stats", 75 /* K */, CATEGORY));

		HudElementRegistry.addLast(RpgMod.id("hud"), RpgHud::extract);

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (statsKey.consumeClick()) {
				if (mc.player == null) continue;
				if (RpgAttachments.get(mc.player).hasClass()) {
					mc.gui.setScreen(new StatsScreen());
				} else {
					mc.gui.setScreen(new ClassSelectScreen());
				}
			}
		});
	}
}
