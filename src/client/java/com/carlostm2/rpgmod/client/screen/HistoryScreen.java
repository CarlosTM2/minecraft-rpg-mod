package com.carlostm2.rpgmod.client.screen;

import java.util.ArrayList;
import java.util.List;

import com.carlostm2.rpgmod.client.hud.Toasts;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Historique des 50 dernières notifications du mod (molette pour défiler). */
public class HistoryScreen extends Screen {
	private static final int W = 320;
	private final List<FormattedCharSequence> lines = new ArrayList<>();
	private int scroll;

	public HistoryScreen() {
		super(Component.literal("Notifications"));
	}

	@Override
	protected void init() {
		lines.clear();
		for (Component c : Toasts.HISTORY) {
			lines.addAll(font.split(c, W - 20));
			lines.add(FormattedCharSequence.EMPTY);
		}
	}

	@Override
	public boolean mouseScrolled(double x, double y, double dx, double dy) {
		scroll = Math.max(0, Math.min(Math.max(0, lines.size() - visible()), scroll - (int) Math.signum(dy) * 3));
		return true;
	}

	private int visible() {
		return (height - 60) / 10;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		int x = (width - W) / 2;
		g.fill(x, 20, x + W, height - 20, 0xE8101018);
		g.fill(x, 20, x + W, 22, 0xFFFFD700);
		g.centeredText(font, Component.literal("Notifications récentes"), width / 2, 28, 0xFFFFD700);
		if (lines.isEmpty()) g.centeredText(font, Component.literal("Rien pour l'instant."), width / 2, 50, 0xFF999999);
		int y = 44;
		for (int i = scroll; i < lines.size() && i < scroll + visible(); i++) {
			g.text(font, lines.get(i), x + 10, y, 0xFFE0E0E0, false);
			y += 10;
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
