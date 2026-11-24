package com.carlostm2.rpgmod.client.screen;

import com.carlostm2.rpgmod.mixin.ContainerScreenAccessor;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Trois onglets au-dessus de l'inventaire de base : Personnage, Sorts, Équipement. */
public final class InventoryShortcuts {
	private static final int W = 50, H = 18;

	private InventoryShortcuts() {
	}

	public static void init() {
		ScreenEvents.AFTER_INIT.register((mc, screen, width, height) -> {
			if (screen instanceof net.minecraft.client.gui.screens.inventory.CraftingScreen craft) {
				// Établi : accès direct aux recettes des métiers (armes, armures, bijoux, potions).
				Button b = Button.builder(Component.literal("Recettes RPG"), btn -> open(mc, RpgMenuScreen.Tab.METIERS))
						.bounds(0, 0, 80, H)
						.tooltip(Tooltip.create(Component.literal("Les recettes du mod se font avec les métiers (atelier + matériaux). Ouvre l'onglet Métiers.")))
						.build();
				Screens.getWidgets(screen).add(b);
				ContainerScreenAccessor a = (ContainerScreenAccessor) craft;
				b.setPosition(a.rpgmod$left() + 176 - 80, Math.max(0, a.rpgmod$top() - H - 2));
				ScreenEvents.afterTick(screen).register(s2 -> b.setPosition(a.rpgmod$left() + 176 - 80, Math.max(0, a.rpgmod$top() - H - 2)));
				return;
			}
			if (!(screen instanceof InventoryScreen) && !(screen instanceof CreativeModeInventoryScreen)) return;
			AbstractContainerScreen<?> inv = (AbstractContainerScreen<?>) screen;
			boolean side = screen instanceof CreativeModeInventoryScreen;
			List<Button> buttons = new ArrayList<>();
			RpgMenuScreen.Tab[] tabs = {RpgMenuScreen.Tab.PERSONNAGE, RpgMenuScreen.Tab.SORTS, RpgMenuScreen.Tab.EQUIPEMENT,
					RpgMenuScreen.Tab.METIERS, RpgMenuScreen.Tab.QUETES};
			for (RpgMenuScreen.Tab tab : tabs) {
				Button b = Button.builder(Component.literal(tab.label), btn -> open(mc, tab))
						.bounds(0, 0, W, H)
						.tooltip(Tooltip.create(Component.literal("Ouvrir l'onglet " + tab.label + " du menu RPG")))
						.build();
				buttons.add(b);
				Screens.getWidgets(screen).add(b);
			}
			place(inv, buttons, side);
			// Le livre de recettes décale l'inventaire : on suit sa position.
			ScreenEvents.afterTick(screen).register(s -> place(inv, buttons, side));
		});
	}

	private static void place(AbstractContainerScreen<?> inv, List<Button> buttons, boolean side) {
		ContainerScreenAccessor a = (ContainerScreenAccessor) inv;
		if (side) {
			// Créatif : les onglets vanilla occupent le haut et le bas, on se met à droite.
			for (int i = 0; i < buttons.size(); i++) {
				buttons.get(i).setPosition(a.rpgmod$left() + 195 + 4, a.rpgmod$top() + 4 + i * (H + 2));
			}
			return;
		}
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
