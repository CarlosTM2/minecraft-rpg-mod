package com.carlostm2.rpgmod.client.hud;

import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.world.MobLevels;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** En haut au centre : nom, niveau et PV du monstre visé. */
public final class TargetHud {
	private TargetHud() {
	}

	public static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		Entity e = mc.crosshairPickEntity;
		if (!(e instanceof LivingEntity le) || !le.isAlive()) return;
		int level = MobLevels.get(le);
		if (level <= 0) return;
		int sw = mc.getWindow().getGuiScaledWidth();
		int w = 120, x = sw / 2 - w / 2, y = 20;
		// Boss et élites de donjon ont déjà leur barre de boss en haut : on n'affiche que les résistances, juste dessous.
		boolean boss = le instanceof com.carlostm2.rpgmod.mob.Bosses.Boss
				|| le.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.SCALE) >= 2.0;
		int diff = level - RpgAttachments.get(mc.player).level();
		int color = diff >= 10 ? 0xFFE74C3C : diff >= 4 ? 0xFFF39C12 : diff <= -10 ? 0xFF95A5A6 : 0xFFFFFFFF;
		String name = le.getName().getString() + "  Niv. " + level;
		if (!boss) {
			g.fill(x - 2, y - 2, x + w + 2, y + 20, 0x88000000);
			g.centeredText(mc.font, name, sw / 2, y, color);
			float ratio = Math.max(0, Math.min(1, le.getHealth() / le.getMaxHealth()));
			g.fill(x, y + 11, x + w, y + 17, 0xFF222222);
			g.fill(x, y + 11, x + Math.round(w * ratio), y + 17, 0xFFC0392B);
		} else {
			y = 0; // barre de boss vanilla : nom à y=3, barre à y=12..17
		}
		// Nature élémentaire du monstre, et si ton élément est fort (▲) ou faible (▼) contre elle.
		com.carlostm2.rpgmod.rpg.Element nature = com.carlostm2.rpgmod.rpg.ElementStats.elementOf(le);
		if (nature != null) {
			int nx = boss ? sw / 2 - 110 : x - 16, ny = boss ? 6 : y + 2;
			g.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, com.carlostm2.rpgmod.RpgMod.id("spell/" + nature.icon), nx, ny, 12, 12);
			com.carlostm2.rpgmod.rpg.Element mine = RpgAttachments.element(mc.player).orElse(null);
			float wh = com.carlostm2.rpgmod.rpg.Element.wheel(mine, nature);
			if (wh > 1f) g.text(mc.font, "▲", nx - 8, ny + 2, 0xFFF4D03F, true);
			else if (wh < 1f) g.text(mc.font, "▼", nx - 8, ny + 2, 0xFFE74C3C, true);
		}
		// Faiblesses (rouge) et résistances (vert) élémentaires : icône + pourcentage.
		java.util.Map<com.carlostm2.rpgmod.rpg.Element, Integer> res = com.carlostm2.rpgmod.rpg.ElementStats.mobResAll(le.getType());
		if (!res.isEmpty()) {
			int total = res.size() * 34;
			int ix = sw / 2 - total / 2;
			for (var en : res.entrySet()) {
				g.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, com.carlostm2.rpgmod.RpgMod.id("spell/" + en.getKey().icon), ix, y + 20, 10, 10);
				String v = (en.getValue() > 0 ? "+" : "") + en.getValue() + "%";
				g.text(mc.font, v, ix + 11, y + 21, en.getValue() < 0 ? 0xFFFF6B5B : 0xFF7DCEA0, true);
				ix += 34;
			}
		}
	}
}
