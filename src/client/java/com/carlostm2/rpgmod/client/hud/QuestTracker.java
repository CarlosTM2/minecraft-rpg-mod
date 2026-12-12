package com.carlostm2.rpgmod.client.hud;

import com.carlostm2.rpgmod.quest.Quest;
import com.carlostm2.rpgmod.quest.QuestData;
import com.carlostm2.rpgmod.quest.Quests;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Quête suivie, en haut à droite : titre et objectifs. */
public final class QuestTracker {
	private QuestTracker() {
	}

	public static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		int bottom = quest(g, mc);
		daily(g, mc, bottom + 4);
	}

	/** Quêtes quotidiennes du Système, sous la quête suivie (tant qu'elles ne sont pas finies). */
	private static void daily(GuiGraphicsExtractor g, Minecraft mc, int y) {
		var d = com.carlostm2.rpgmod.event.Daily.data(mc.player);
		if (d.tasks().isEmpty() || d.claimed()) return;
		Font font = mc.font;
		int sw = mc.getWindow().getGuiScaledWidth();
		int w = 170;
		// Texte en entier, sur plusieurs lignes si besoin.
		java.util.List<java.util.List<net.minecraft.util.FormattedCharSequence>> rows = new java.util.ArrayList<>();
		int h = 14;
		for (int i = 0; i < d.tasks().size(); i++) {
			var t = com.carlostm2.rpgmod.event.Daily.Task.byId(d.tasks().get(i));
			int prog = d.progress().get(i), goal = d.goals().get(i);
			String line = (prog >= goal ? "✔ " : "□ ") + t.text(goal) + " " + prog + "/" + goal;
			var split = font.split(net.minecraft.network.chat.Component.literal(line), w - 10);
			rows.add(split);
			h += split.size() * 10;
		}
		int x = sw - w - 4;
		g.fill(x, y, x + w, y + h, 0xAA0A1A2A);
		g.fill(x, y, x + w, y + 1, 0xFF5DADE2);
		g.fill(x, y + h - 1, x + w, y + h, 0xFF5DADE2);
		g.text(font, "[ SYSTÈME ] Quêtes du jour", x + 5, y + 3, 0xFF8FD3FF, true);
		int yy = y + 14;
		for (int i = 0; i < rows.size(); i++) {
			boolean ok = d.progress().get(i) >= d.goals().get(i);
			for (var seq : rows.get(i)) {
				g.text(font, seq, x + 5, yy, ok ? 0xFF7DCEA0 : 0xFFB8D8EE, false);
				yy += 10;
			}
		}
	}

	/** Dessine la quête suivie ; renvoie le bas du cadre (ou 0). */
	private static int quest(GuiGraphicsExtractor g, Minecraft mc) {
		QuestData d = Quests.data(mc.player);
		if (d.tracked().isEmpty() || !d.isActive(d.tracked())) return 0;
		Quest q = Quests.get(d.tracked());
		if (q == null) return 0;
		Font font = mc.font;
		int sw = mc.getWindow().getGuiScaledWidth();
		int w = font.width(q.title()) + 12;
		for (int i = 0; i < q.objectives().size(); i++) {
			Quest.Objective o = q.objectives().get(i);
			w = Math.max(w, font.width("• " + o.label() + " 00/00") + 12);
		}
		w = Math.min(w, 190);
		int h = 14 + q.objectives().size() * 10 + (Quests.complete(mc.player, q) ? 10 : 0);
		int x = sw - w - 4, y = 4;
		g.fill(x, y, x + w, y + h, 0x88000000);
		g.fill(x, y, x + 2, y + h, q.main() ? 0xFFF4D03F : 0xFFD5D0C4);
		g.text(font, q.title(), x + 6, y + 3, q.main() ? 0xFFF4D03F : 0xFFEDE6D6, true);
		int yy = y + 14;
		for (int i = 0; i < q.objectives().size(); i++) {
			Quest.Objective o = q.objectives().get(i);
			int prog = Quests.progress(mc.player, q, i);
			boolean ok = prog >= o.count();
			String label = o.label();
			while (font.width("• " + label + " 00/00") > w - 8 && label.length() > 4) label = label.substring(0, label.length() - 2);
			g.text(font, (ok ? "✔ " : "• ") + label + " " + prog + "/" + o.count(), x + 6, yy, ok ? 0xFF7DCEA0 : 0xFFC9C2B2, false);
			yy += 10;
		}
		if (Quests.complete(mc.player, q)) g.text(font, Quests.FIRST.equals(q.id()) ? "→ Rends-la : menu, onglet Quêtes" : "→ Rends-la à un villageois", x + 6, yy, 0xFF7DCEA0, false);
		return y + h;
	}
}
