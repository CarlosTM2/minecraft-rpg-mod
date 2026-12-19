package com.carlostm2.rpgmod.client.hud;

import com.carlostm2.rpgmod.rpg.Myriade;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Au-dessus de la barre, à droite : forme de Shinra Tengen en main, ultime choisi et sa recharge (touches Y, U, J). */
public final class MyriadeHud {
	private MyriadeHud() {
	}

	public static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null || !Myriade.is(mc.player)) return;
		var st = mc.player.getMainHandItem();
		if (Myriade.formIndex(st) < 0) return;
		var kind = com.carlostm2.rpgmod.item.RpgItems.kindOf(st);
		String ult = switch (((AttachmentTarget) mc.player).getAttachedOrElse(Myriade.ULT_CHOICE, "mille_coups")) {
			case "enso" -> "Ensō";
			case "eclat" -> "Éclat originel";
			default -> "Mille Coups";
		};
		long left = ((AttachmentTarget) mc.player).getAttachedOrElse(Myriade.ULT_AT, 0L) - mc.level.getGameTime();
		int sw = mc.getWindow().getGuiScaledWidth(), sh = mc.getWindow().getGuiScaledHeight();
		int x = sw / 2 + 98, y = sh - 42;
		String l1 = "✦ " + (kind == null ? "Forme" : kind.displayName) + "  [Y]";
		String l2 = ult + (left > 0 ? "  " + (left / 20 + 1) + " s" : "  prêt") + "  [U/J]";
		int w = Math.max(mc.font.width(l1), mc.font.width(l2)) + 6;
		g.fill(x - 3, y - 3, x + w, y + 19, 0x88000000);
		g.text(mc.font, l1, x, y, 0xFFC39BD3, false);
		g.text(mc.font, l2, x, y + 10, left > 0 ? 0xFF9A9384 : 0xFFF4D03F, false);
	}
}
