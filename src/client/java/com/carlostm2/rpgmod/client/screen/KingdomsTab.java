package com.carlostm2.rpgmod.client.screen;

import com.carlostm2.rpgmod.kingdom.Kingdom;
import com.carlostm2.rpgmod.kingdom.Kingdoms;
import com.carlostm2.rpgmod.kingdom.ReputationData;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;

/** Onglet Royaumes : réputation auprès des six royaumes, capitales et prime en cours. */
final class KingdomsTab {
	void draw(RpgMenuScreen s, GuiGraphicsExtractor g, Font font, int left, int top, int w, int h, Player p) {
		ReputationData d = Kingdoms.data(p);
		s.panelPublic(g, left + 8, top + 28, left + w - 8, top + h - 8, "Royaumes");
		int y = top + 44;
		for (Kingdom k : Kingdom.values()) {
			int rep = d.of(k);
			Kingdom.Tier t = Kingdom.Tier.of(rep);
			Kingdom.Tier next = t.next();
			int color = k.color | 0xFF000000;
			g.fill(left + 14, y - 2, left + 16, y + 26, color);
			g.text(font, k.name, left + 20, y, color, true);
			g.text(font, k.people + " · " + k.ruler, left + 20 + font.width(k.name) + 6, y, 0xFF9A9080, false);
			Long cap = d.capitals().get(k.id);
			String where = cap == null ? "capitale inconnue" : "capitale : " + BlockPos.of(cap).getX() + " " + BlockPos.of(cap).getZ();
			g.text(font, where, left + w - 16 - font.width(where), y, 0xFFBBBBBB, false);
			// Barre de réputation vers le palier suivant.
			int bx = left + 20, by = y + 12, bw = 220;
			float ratio = next == null ? 1f : (rep - t.min) / (float) (next.min - t.min);
			g.fill(bx, by, bx + bw, by + 6, 0xFF2A241C);
			g.fill(bx, by, bx + Math.round(bw * Math.max(0, Math.min(1, ratio))), by + 6, color);
			String label = t.label + (next == null ? " (max)" : "  " + rep + " / " + next.min);
			g.text(font, label, bx + bw + 8, by - 1, 0xFFE0D8C8, false);
			if (t.discount > 0) g.text(font, "-" + Math.round(t.discount * 100) + " %", left + w - 16 - font.width("-20 %"), by - 1, 0xFF7DCEA0, false);
			y += 30;
		}
		if (!d.bounty().isEmpty()) {
			Kingdom k = Kingdom.byId(d.bounty());
			String txt = "Prime de " + (k == null ? "?" : k.name) + " : " + d.progress() + " / " + d.goal() + " monstres"
					+ (d.progress() >= d.goal() ? " — retourne voir le héraut !" : "");
			g.text(font, txt, left + 14, top + h - 22, 0xFFFFD27F, false);
		} else {
			g.text(font, "Héraut d'une capitale : primes. Tuer sur les terres d'un royaume : réputation.",
					left + 14, top + h - 22, 0xFF8A8070, false);
		}
	}
}
