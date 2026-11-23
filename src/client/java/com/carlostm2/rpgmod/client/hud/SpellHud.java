package com.carlostm2.rpgmod.client.hud;

import com.carlostm2.rpgmod.client.RpgModClient;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.rpg.RpgClass;
import com.carlostm2.rpgmod.rpg.RpgData;
import com.carlostm2.rpgmod.spell.Spell;
import com.carlostm2.rpgmod.spell.SpellData;
import com.carlostm2.rpgmod.spell.SpellEngine;
import com.carlostm2.rpgmod.spell.Spells;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Barre de sorts à droite de la barre d'objets : 5 sorts + ultime, avec la recharge. */
public final class SpellHud {
	private static final int SIZE = 18;
	private static final int GAP = 2;

	private SpellHud() {
	}

	public static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) return;
		RpgData d = RpgAttachments.get(mc.player);
		RpgClass clazz = d.clazz().orElse(null);
		if (clazz == null) return;
		SpellData sd = SpellEngine.spells(mc.player);
		Font font = mc.font;
		int sw = mc.getWindow().getGuiScaledWidth();
		int sh = mc.getWindow().getGuiScaledHeight();
		// Barre centrée au-dessus des cœurs et de l'armure, comme une barre de sorts de MMO.
		int total = SpellData.SLOTS * (SIZE + GAP) + 4;
		int x0 = sw / 2 - total / 2;
		int y = sh - 72;
		long now = mc.level.getGameTime();

		for (int i = 0; i < SpellData.SLOTS; i++) {
			int x = x0 + i * (SIZE + GAP) + (i == SpellData.ULT_SLOT ? 4 : 0);
			Spell s = Spells.get(sd.slot(i));
			boolean ult = i == SpellData.ULT_SLOT;
			g.fill(x - 1, y - 1, x + SIZE + 1, y + SIZE + 1, ult ? 0xFFD4AC0D : 0xFF555555);
			g.fill(x, y, x + SIZE, y + SIZE, 0xCC111111);
			if (s != null) {
				boolean enoughMana = d.mana() >= s.mana();
				g.fill(x + 1, y + 1, x + SIZE - 1, y + SIZE - 1, (clazz.color & 0x00FFFFFF) | 0x66000000);
				g.centeredText(font, s.shortName(), x + SIZE / 2 + 2, y + 6, enoughMana ? 0xFFFFFFFF : 0xFF7FB3D5);
				long end = sd.cooldownEnd(s.id());
				if (end > now) {
					float ratio = Math.min(1f, (end - now) / (float) Math.max(1, s.cooldown()));
					int h = Math.round(SIZE * ratio);
					g.fill(x, y + SIZE - h, x + SIZE, y + SIZE, 0xAA000000);
					long secs = (end - now + 19) / 20;
					g.centeredText(font, String.valueOf(secs), x + SIZE / 2, y + 5, 0xFFFFD700);
				}
			}
			String key = RpgModClient.spellKeyLabel(i);
			g.text(font, key.length() > 1 ? key.substring(0, 1) : key, x + 1, y + 1, 0xFFFFD700, true);
		}

		// Ressource de classe.
		int res = sd.resource();
		if (clazz == RpgClass.FAUCHEUR || clazz == RpgClass.MOINE) {
			String label = clazz == RpgClass.FAUCHEUR ? "Âmes " + res + "/10" : "Combo " + res + "/10";
			int color = clazz == RpgClass.FAUCHEUR ? 0xFFBB8FCE : 0xFFF0B27A;
			g.text(font, label, x0 - font.width(label) - 6, y + 5, color, true);
		}
	}
}
