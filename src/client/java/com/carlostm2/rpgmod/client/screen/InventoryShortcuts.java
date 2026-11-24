package com.carlostm2.rpgmod.client.screen;

import com.carlostm2.rpgmod.mixin.ContainerScreenAccessor;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Trois onglets au-dessus de l'inventaire de base : Personnage, Sorts, Équipement. */
public final class InventoryShortcuts {
	private static final int W = 58, H = 18;

	private InventoryShortcuts() {
	}

	public static void init() {
		ScreenEvents.AFTER_INIT.register((mc, screen, width, height) -> {
			if (!(screen instanceof InventoryScreen inv)) return;
			List<Button> buttons = new ArrayList<>();
			RpgMenuScreen.Tab[] tabs = RpgMenuScreen.Tab.values();
			for (RpgMenuScreen.Tab tab : tabs) {
				Button b = Button.builder(Component.literal(tab.label), btn -> open(mc, tab))
						.bounds(0, 0, W, H)
						.tooltip(Tooltip.create(Component.literal("Ouvrir l'onglet " + tab.label + " du menu RPG")))
						.build();
				buttons.add(b);
				Screens.getWidgets(screen).add(b);
			}
			place(inv, buttons);
			// Le livre de recettes décale l'inventaire : on suit sa position.
			ScreenEvents.afterTick(screen).register(s -> place(inv, buttons));
		});
	}

	private static void place(InventoryScreen inv, List<Button> buttons) {
		ContainerScreenAccessor a = (ContainerScreenAccessor) inv;
		int x = a.rpgmod$left() + (176 - buttons.size() * W) / 2;
		int y = Math.max(0, a.rpgmod$top() - H - 2);
		for (int i = 0; i < buttons.size(); i++) {
			buttons.get(i).setPosition(x + i * W, y);
			buttons.get(i).visible = true;
		}
	}

	private static void open(Minecraft mc, RpgMenuScreen.Tab tab) {
		if (mc.player == null) return;
		if (RpgAttachments.get(mc.player).clazz().isEmpty()) {
			mc.gui.setScreen(new ClassSelectScreen());
			return;
		}
		mc.gui.setScreen(new RpgMenuScreen(tab));
	}
}
