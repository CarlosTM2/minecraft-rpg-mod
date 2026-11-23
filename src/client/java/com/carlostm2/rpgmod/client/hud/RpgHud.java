package com.carlostm2.rpgmod.client.hud;

import com.carlostm2.rpgmod.rpg.Progression;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.rpg.RpgData;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Petit panneau en haut à gauche : classe, niveau, PV, mana, XP. */
public final class RpgHud {
	private static final int W = 110;

	private RpgHud() {
	}

	public static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		RpgData d = RpgAttachments.get(mc.player);
		Font font = mc.font;
		int x = 4, y = 4;

		g.fill(x - 2, y - 2, x + W + 2, y + 44, 0x88000000);

		String title = d.clazz().map(c -> c.displayName).orElse("Sans classe") + "  Niv. " + d.level();
		int color = d.clazz().map(c -> c.color).orElse(0xFFFFFFFF);
		g.text(font, title, x, y, color | 0xFF000000, true);

		float hp = mc.player.getHealth(), maxHp = mc.player.getMaxHealth();
		bar(g, font, x, y + 11, hp / maxHp, 0xFFC0392B, Math.round(hp) + " / " + Math.round(maxHp) + " PV");

		float max = com.carlostm2.rpgmod.rpg.Stats.maxMana(mc.player);
		bar(g, font, x, y + 22, max > 0 ? d.mana() / max : 0, 0xFF2E86DE, Math.round(d.mana()) + " / " + Math.round(max) + " Mana");

		boolean maxed = d.level() >= Progression.MAX_LEVEL;
		float xpRatio = maxed ? 1f : (float) d.xp() / Progression.xpToNext(d.level());
		bar(g, font, x, y + 33, xpRatio, 0xFF27AE60, maxed ? "Niveau max" : d.xp() + " / " + Progression.xpToNext(d.level()) + " XP");

		if (d.points() > 0) {
			g.text(font, "+" + d.points() + " points (K)", x + W + 6, y, 0xFFFFD700, true);
		}
	}

	private static void bar(GuiGraphicsExtractor g, Font font, int x, int y, float ratio, int color, String label) {
		ratio = Math.max(0f, Math.min(1f, ratio));
		g.fill(x, y, x + W, y + 9, 0xFF222222);
		g.fill(x, y, x + Math.round(W * ratio), y + 9, color);
		g.centeredText(font, label, x + W / 2, y + 1, 0xFFFFFFFF);
	}
}
