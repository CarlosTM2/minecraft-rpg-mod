package com.carlostm2.rpgmod.client.hud;

import com.carlostm2.rpgmod.RpgMod;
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
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** Barre de sorts au-dessus des barres de vie et de mana : icônes, touches, recharge. */
public final class SpellHud {
	private static final int SIZE = 22;
	private static final int GAP = 2;
	private static final Identifier SLOT = RpgMod.id("hud/slot");
	private static final Identifier SLOT_ULT = RpgMod.id("hud/slot_ult");

	private SpellHud() {
	}

	public static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null || mc.options.hideGui) return;
		RpgData d = RpgAttachments.get(mc.player);
		RpgClass clazz = d.clazz().orElse(null);
		if (clazz == null) return;
		SpellData sd = SpellEngine.spells(mc.player);
		Font font = mc.font;
		int sw = mc.getWindow().getGuiScaledWidth();
		int sh = mc.getWindow().getGuiScaledHeight();
		int total = SpellData.SLOTS * (SIZE + GAP) + 6;
		int x0 = sw / 2 - total / 2;
		int y = sh - 42 - SIZE - (RpgHud.survival(mc) ? 4 : -12);
		long now = mc.level.getGameTime();

		for (int i = 0; i < SpellData.SLOTS; i++) {
			boolean ult = i == SpellData.ULT_SLOT;
			int x = x0 + i * (SIZE + GAP) + (ult ? 6 : 0);
			Spell s = Spells.get(sd.slot(i));
			g.blitSprite(RenderPipelines.GUI_TEXTURED, ult ? SLOT_ULT : SLOT, x, y, SIZE, SIZE);
			if (s != null) {
				g.fill(x + 2, y + 2, x + SIZE - 2, y + SIZE - 2, (clazz.color & 0x00FFFFFF) | 0x55000000);
				SpellIcons.draw(g, s, x + 3, y + 3, 16);
				if (d.mana() < s.mana()) g.fill(x + 2, y + 2, x + SIZE - 2, y + SIZE - 2, 0x99102050);
				long end = sd.cooldownEnd(s.id());
				if (end > now) {
					float ratio = Math.min(1f, (end - now) / (float) Math.max(1, s.cooldown()));
					int h = Math.round((SIZE - 4) * ratio);
					g.fill(x + 2, y + SIZE - 2 - h, x + SIZE - 2, y + SIZE - 2, 0xB0000000);
					long secs = (end - now + 19) / 20;
					g.centeredText(font, String.valueOf(secs), x + SIZE / 2, y + 7, 0xFFFFD700);
				}
			}
			String key = RpgModClient.spellKeyLabel(i);
			key = key.length() > 1 ? key.substring(0, 1) : key;
			g.text(font, key, x + SIZE - font.width(key) - 1, y + SIZE - 8, ult ? 0xFFFFD700 : 0xFFEDE6D6, true);
		}

		// Ressource de classe.
		int res = sd.resource();
		if (clazz == RpgClass.FAUCHEUR || clazz == RpgClass.MOINE) {
			String label = clazz == RpgClass.FAUCHEUR ? "Âmes " + res + "/10" : "Combo " + res + "/10";
			int color = clazz == RpgClass.FAUCHEUR ? 0xFFBB8FCE : 0xFFF0B27A;
			g.text(font, label, x0 - font.width(label) - 6, y + 7, color, true);
		}
	}
}
