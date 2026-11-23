package com.carlostm2.rpgmod.client;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.client.screen.ClassSelectScreen;
import com.carlostm2.rpgmod.client.screen.RpgMenuScreen;
import com.carlostm2.rpgmod.net.CastSpellPayload;
import com.carlostm2.rpgmod.net.ChooseClassPayload;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/**
 * Test du client (seulement avec -Drpgmod.clienttest=true) : une fois en jeu, ouvre chaque écran du mod,
 * choisit une classe et lance un sort. Un plantage fait échouer la CI.
 */
public final class ClientSelfTest {
	private static int ticks = -1;

	private ClientSelfTest() {
	}

	public static void init() {
		if (!Boolean.getBoolean("rpgmod.clienttest")) return;
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (mc.player == null || mc.level == null) return;
			ticks++;
			switch (ticks) {
				case 5 -> {
					RpgMod.LOGGER.info("CLIENTTEST écran de classe");
					mc.gui.setScreen(new ClassSelectScreen());
				}
				case 20 -> {
					mc.gui.setScreen(null);
					ClientPlayNetworking.send(new ChooseClassPayload("guerrier"));
				}
				case 30 -> {
					RpgMod.LOGGER.info("CLIENTTEST classe reçue : {}", RpgAttachments.get(mc.player).rpgClass());
					mc.gui.setScreen(new RpgMenuScreen(RpgMenuScreen.Tab.PERSONNAGE));
				}
				case 40 -> mc.gui.setScreen(new RpgMenuScreen(RpgMenuScreen.Tab.SORTS));
				case 50 -> mc.gui.setScreen(new RpgMenuScreen(RpgMenuScreen.Tab.EQUIPEMENT));
				case 60 -> {
					mc.gui.setScreen(null);
					ClientPlayNetworking.send(new CastSpellPayload(0));
				}
				case 70 -> RpgMod.LOGGER.info("CLIENTTEST FIN OK");
				default -> {
				}
			}
		});
	}
}
