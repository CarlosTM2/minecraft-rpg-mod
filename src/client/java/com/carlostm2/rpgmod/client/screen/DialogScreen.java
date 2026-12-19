package com.carlostm2.rpgmod.client.screen;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import com.carlostm2.rpgmod.net.UiPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * Fenêtre de dialogue façon RPG : boîte de texte en bas de l'écran (bords arrondis, texte qui s'écrit), choix empilés à
 * droite avec un curseur ▶, description du choix survolé dans la boîte, et barre d'aide en dessous. Souris, flèches ou
 * Tab pour choisir, Entrée / Espace / clic pour valider.
 */
public class DialogScreen extends Screen {
	private static final Deque<UiPayload> PENDING = new ArrayDeque<>();
	private final UiPayload data;
	private final List<UiPayload.Option> opts;
	private final List<Button> buttons = new ArrayList<>();
	private List<FormattedCharSequence> lines = List.of();
	private int ticks, selected;
	private static final int ROW = 18;

	public DialogScreen(UiPayload data) {
		super(Component.literal("Dialogue"));
		this.data = data;
		this.opts = data.options().isEmpty() ? List.of(new UiPayload.Option("Continuer", "", "")) : data.options();
	}

	/** Une fenêtre arrive alors qu'un autre écran est ouvert : elle s'affichera à sa fermeture. */
	public static void later(UiPayload p) {
		PENDING.addLast(p);
		while (PENDING.size() > 5) PENDING.removeFirst();
	}

	/** Appelé chaque tick client : ouvre la fenêtre en attente dès qu'aucun écran n'est ouvert. */
	public static void tick(Minecraft mc) {
		if (!PENDING.isEmpty() && mc.gui.screen() == null && mc.player != null && !com.carlostm2.rpgmod.client.hud.Toasts.inCombat())
			mc.gui.setScreen(new DialogScreen(PENDING.removeFirst()));
	}

	private int boxW() {
		return Math.min(440, width - 40);
	}

	private int boxX() {
		return (width - boxW()) / 2;
	}

	private int boxH() {
		return Math.max(48, Math.min(lines.size(), 8) * 11 + 34);
	}

	private int boxY() {
		return height - boxH() - 30;
	}

	private int optW() {
		int w = 120;
		for (UiPayload.Option o : opts) w = Math.max(w, font.width(o.label()) + 26);
		return Math.min(w, boxW() / 2 + 40);
	}

	/** Position du choix i : une colonne à droite, ou deux si la liste ne tient pas au-dessus de la boîte. */
	private int[] pos(int i) {
		int ow = optW(), n = opts.size();
		int cols = n * ROW > boxY() - 12 ? 2 : 1, rows = (n + cols - 1) / cols;
		int col = i / rows, row = i % rows;
		int ox = boxX() + boxW() - 4 - (cols - col) * (ow + 12) + 12;
		int oy = boxY() - 8 - rows * ROW + row * ROW;
		return new int[]{ox, Math.max(2, oy)};
	}

	@Override
	protected void init() {
		lines = font.split(data.text(), boxW() - 32);
		buttons.clear();
		int ow = optW();
		for (int i = 0; i < opts.size(); i++) {
			UiPayload.Option o = opts.get(i);
			int[] q = pos(i);
			Button b = Button.builder(Component.empty(), btn -> choose(o)).bounds(q[0], q[1], ow, ROW - 3).build();
			b.setAlpha(0f);
			buttons.add(addRenderableWidget(b));
		}
		if (!buttons.isEmpty()) setInitialFocus(buttons.get(0));
	}

	private void choose(UiPayload.Option o) {
		onClose();
		String cmd = o.command().startsWith("/") ? o.command().substring(1) : o.command();
		if (!cmd.isEmpty() && minecraft.player != null) minecraft.player.connection.sendCommand(cmd);
	}

	@Override
	public void tick() {
		ticks++;
	}

	/** Cadre à coins arrondis (1 px coupé à chaque coin) avec liseré clair. */
	private static void frame(GuiGraphicsExtractor g, int x, int y, int w, int h, int fill, int border) {
		g.fill(x + 1, y, x + w - 1, y + h, border);
		g.fill(x, y + 1, x + w, y + h - 1, border);
		g.fill(x + 2, y + 1, x + w - 2, y + h - 1, fill);
		g.fill(x + 1, y + 2, x + w - 1, y + h - 2, fill);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		// Choix survolé (souris) sinon choix ayant le focus (clavier).
		for (int i = 0; i < buttons.size(); i++) if (buttons.get(i).isHovered()) selected = i;
		if (getFocused() instanceof Button fb && buttons.contains(fb) && !buttons.get(selected).isHovered()) selected = buttons.indexOf(fb);
		int bx = boxX(), by = boxY(), bw = boxW(), bh = boxH();
		int accent = 0xFF000000 | (data.color() == 0xFFFFFF ? 0xC8C8D0 : data.color());
		// Boîte de texte.
		frame(g, bx, by, bw, bh, 0xE6141418, 0xFFB8B8C0);
		g.fill(bx + 3, by + 2, bx + bw - 3, by + 3, accent);
		int shown = Math.min(lines.size(), 8);
		// Le texte s'écrit ligne après ligne (une toutes les 2 images de jeu), comme une bulle de dialogue.
		int reveal = Math.min(shown, 1 + ticks / 2);
		for (int i = 0; i < reveal; i++) g.text(font, lines.get(i), bx + 16, by + 12 + i * 11, 0xFFF2F2F2, false);
		// Description du choix sélectionné, sous le texte.
		String hover = opts.get(Math.min(selected, opts.size() - 1)).hover();
		if (!hover.isEmpty() && reveal >= shown) {
			String h = font.plainSubstrByWidth(hover, bw - 40);
			g.text(font, Component.literal("» " + h).withStyle(ChatFormatting.ITALIC), bx + 16, by + bh - 14, 0xFF9AA0B0, false);
		}
		// Choix à droite, au-dessus de la boîte.
		int ow = optW();
		for (int i = 0; i < opts.size(); i++) {
			boolean sel = i == selected;
			int[] q = pos(i);
			int ox = q[0], ry = q[1];
			frame(g, ox, ry, ow, ROW - 3, sel ? 0xF0202028 : 0xD0141418, sel ? 0xFFFFFFFF : 0xFF6A6A78);
			g.text(font, opts.get(i).label(), ox + 10, ry + 4, sel ? 0xFFFFFFFF : 0xFFB8B8C0, false);
			if (sel) g.text(font, "▶", ox - 9 + (int) (Math.sin(ticks / 3.0) * 1.5), ry + 4, 0xFFFFFFFF, false);
		}
		// Barre d'aide sous la boîte.
		int fy = by + bh + 4;
		String k1 = "ENTRÉE";
		String t1 = opts.size() > 1 ? " pour valider" : " pour continuer";
		String k2 = "↑↓ / SOURIS", t2 = " pour choisir";
		int wa = font.width(k1) + 8 + font.width(t1), wb = opts.size() > 1 ? 14 + font.width(k2) + 8 + font.width(t2) : 0;
		int fx = bx + (bw - wa - wb) / 2;
		frame(g, fx - 6, fy, wa + wb + 12, 16, 0xE6141418, 0xFF6A6A78);
		frame(g, fx, fy + 3, font.width(k1) + 6, 11, 0xFFC0503A, 0xFFE07058);
		g.text(font, k1, fx + 3, fy + 5, 0xFFFFFFFF, false);
		g.text(font, t1, fx + font.width(k1) + 8, fy + 5, 0xFFE8E8E8, false);
		if (wb > 0) {
			int x2 = fx + wa + 14;
			frame(g, x2, fy + 3, font.width(k2) + 6, 11, 0xFF505868, 0xFF8890A0);
			g.text(font, k2, x2 + 3, fy + 5, 0xFFFFFFFF, false);
			g.text(font, t2, x2 + font.width(k2) + 8, fy + 5, 0xFFE8E8E8, false);
		}
		super.extractRenderState(g, mouseX, mouseY, partialTick);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
