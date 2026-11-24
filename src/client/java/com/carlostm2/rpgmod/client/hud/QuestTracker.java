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
		QuestData d = Quests.data(mc.player);
		if (d.tracked().isEmpty() || !d.isActive(d.tracked())) return;
		Quest q = Quests.get(d.tracked());
		if (q == null) return;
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
		if (Quests.complete(mc.player, q)) g.text(font, "→ Rends-la à un villageois", x + 6, yy, 0xFF7DCEA0, false);
	}
}
