package com.carlostm2.rpgmod.client.screen;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

import com.carlostm2.rpgmod.net.UiPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Fenêtre de dialogue : texte (PNJ, choix, explications) et gros boutons. Remplace les liens cliquables du chat. */
public class DialogScreen extends Screen {
	private static final Deque<UiPayload> PENDING = new ArrayDeque<>();
	private final UiPayload data;
	private List<FormattedCharSequence> lines = List.of();
	private static final int W = 300;

	public DialogScreen(UiPayload data) {
		super(Component.literal("Dialogue"));
		this.data = data;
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

	private int top() {
		int bh = Math.max(1, data.options().size());
		return Math.max(8, (height - (lines.size() * 10 + 30 + ((bh + 1) / 2) * 24)) / 2);
	}

	@Override
	protected void init() {
		lines = font.split(data.text(), W - 20);
		var opts = data.options().isEmpty() ? List.of(new UiPayload.Option("OK", "", "")) : data.options();
		int x = (width - W) / 2, y = top() + lines.size() * 10 + 22;
		int col = opts.size() == 1 ? 1 : 2, bw = (W - 20 - (col - 1) * 6) / col;
		for (int i = 0; i < opts.size(); i++) {
			UiPayload.Option o = opts.get(i);
			int bx = x + 10 + (i % col) * (bw + 6), by = y + (i / col) * 24;
			Button b = Button.builder(Component.literal(o.label()), btn -> {
				onClose();
				String cmd = o.command().startsWith("/") ? o.command().substring(1) : o.command();
				if (!cmd.isEmpty() && minecraft.player != null) minecraft.player.connection.sendCommand(cmd);
			}).bounds(bx, by, bw, 20).build();
			if (!o.hover().isEmpty()) b.setTooltip(Tooltip.create(Component.literal(o.hover())));
			addRenderableWidget(b);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		int x = (width - W) / 2, y = top();
		int rows = ((Math.max(1, data.options().size()) + 1) / 2);
		int h = lines.size() * 10 + 30 + rows * 24;
		g.fill(x, y, x + W, y + h, 0xE8101018);
		g.fill(x, y, x + W, y + 2, 0xFF000000 | (data.color() == 0xFFFFFF ? 0xFFD700 : data.color()));
		int yy = y + 10;
		for (FormattedCharSequence l : lines) {
			g.text(font, l, x + 10, yy, 0xFFFFFFFF, false);
			yy += 10;
		}
		super.extractRenderState(g, mouseX, mouseY, partialTick);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
