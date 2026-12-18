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
			// Colonne d'actions à gauche (inventaire de survie) et fiche du personnage à droite.
			List<Button> actions = new ArrayList<>();
			List<net.minecraft.client.gui.components.StringWidget> info = new ArrayList<>();
			if (!side) {
				String[][] acts = {
						{"⇅ Trier", "!trier", "Range ton inventaire (hors barre d'action) : regroupe et trie les objets"},
						{"♟ Groupe", "rpg groupe", "Membres, inviter un joueur proche, exclure, quitter"},
						{"⌂ Ville", "rpg ville", "Avancement de la ville proche et livraison"},
						{"☀ Du jour", "rpg quotidien", "Tes 3 quêtes du jour"},
						{"★ Semaine", "rpg hebdo", "Défis de la semaine"},
						{"✚ Effets", "rpg effets", "Bonus et effets actifs"},
						{"✉ Messages", "!notifs", "Les 50 dernières notifications (touche O)"}};
				for (String[] a : acts) {
					Button b = Button.builder(Component.literal(a[0]), btn -> {
						if (a[1].equals("!notifs")) mc.gui.setScreen(new HistoryScreen());
						else if (a[1].equals("!trier"))
							net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.carlostm2.rpgmod.net.ActionPayload("trier_inventaire", ""));
						else if (mc.player != null) {
							mc.gui.setScreen(null);
							mc.player.connection.sendCommand(a[1]);
						}
					}).bounds(0, 0, 70, H).tooltip(Tooltip.create(Component.literal(a[2]))).build();
					actions.add(b);
					Screens.getWidgets(screen).add(b);
				}
				for (int i = 0; i < 6; i++) {
					var w = new net.minecraft.client.gui.components.StringWidget(0, 0, 100, 10, Component.empty(), mc.font);
					info.add(w);
					Screens.getWidgets(screen).add(w);
				}
			}
			placeSides(mc, inv, actions, info);
			// Le livre de recettes décale l'inventaire : on suit sa position.
			ScreenEvents.afterTick(screen).register(s -> {
				place(inv, buttons, side);
				placeSides(mc, inv, actions, info);
			});
		});
	}

	/** Actions à gauche de l'inventaire, fiche du personnage à droite (masquées si l'écran est trop étroit). */
	private static void placeSides(Minecraft mc, AbstractContainerScreen<?> inv, List<Button> actions, List<net.minecraft.client.gui.components.StringWidget> info) {
		if (actions.isEmpty()) return;
		ContainerScreenAccessor a = (ContainerScreenAccessor) inv;
		boolean room = a.rpgmod$left() >= 74;
		for (int i = 0; i < actions.size(); i++) {
			actions.get(i).setPosition(a.rpgmod$left() - 72, a.rpgmod$top() + i * (H + 2));
			actions.get(i).visible = room;
		}
		var p = mc.player;
		boolean right = room && mc.getWindow().getGuiScaledWidth() - (a.rpgmod$left() + 176) >= 104;
		if (p == null) return;
		var d = com.carlostm2.rpgmod.rpg.RpgAttachments.get(p);
		String[] lines = {
				"§6" + d.clazz().map(c -> c.displayName).orElse("Sans classe") + (com.carlostm2.rpgmod.rpg.Myriade.is(p) ? " §d(Myriade)" : ""),
				"§fNiveau §e" + d.level(),
				"§fÉlément §b" + com.carlostm2.rpgmod.rpg.RpgAttachments.element(p).map(e -> e.displayName).orElse("aucun"),
				"§fPoints de stats §a" + d.points(),
				"§fBourse §6" + com.carlostm2.rpgmod.item.Economy.format(com.carlostm2.rpgmod.item.Economy.purse(p)),
				"§7Menu RPG : touche K"};
		for (int i = 0; i < info.size(); i++) {
			var w = info.get(i);
			w.setMessage(Component.literal(lines[i]));
			w.setPosition(a.rpgmod$left() + 176 + 4, a.rpgmod$top() + 4 + i * 12);
			w.visible = right;
		}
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
