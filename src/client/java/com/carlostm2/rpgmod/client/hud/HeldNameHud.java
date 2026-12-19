package com.carlostm2.rpgmod.client.hud;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/** Nom de l'objet en main, affiché au-dessus de la barre de sorts (l'emplacement vanilla est caché par elle). */
public final class HeldNameHud {
	private static ItemStack last = ItemStack.EMPTY;
	private static long shownAt;

	private HeldNameHud() {
	}

	public static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) return;
		ItemStack st = mc.player.getMainHandItem();
		long now = mc.level.getGameTime();
		if (!ItemStack.isSameItemSameComponents(st, last)) {
			last = st.copy();
			shownAt = st.isEmpty() ? 0 : now;
		}
		long age = now - shownAt;
		if (shownAt == 0 || age > 50) return;
		int alpha = age < 35 ? 255 : (int) (255 * (50 - age) / 15.0);
		if (alpha < 8) return;
		int sw = mc.getWindow().getGuiScaledWidth(), sh = mc.getWindow().getGuiScaledHeight();
		int y = sh - 42 - 22 - (RpgHud.survival(mc) ? 4 : -12) - 12;
		var name = st.getHoverName();
		int w = mc.font.width(name);
		g.fill(sw / 2 - w / 2 - 3, y - 2, sw / 2 + w / 2 + 3, y + 10, (alpha / 2) << 24);
		g.centeredText(mc.font, name, sw / 2, y, (alpha << 24) | 0xFFFFFF);
	}
}
