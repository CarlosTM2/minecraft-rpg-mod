package com.carlostm2.rpgmod.client.hud;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import com.carlostm2.rpgmod.net.UiPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * Notifications du mod à l'écran (à gauche, au tiers de la hauteur) au lieu du chat. Chacune reste 6 s puis
 * s'efface ; 4 au maximum à la fois. Les 50 dernières restent consultables (historique).
 */
public final class Toasts {
	private record Toast(Component text, int color, long born, int life, int width) {
	}

	/** En combat : en donjon, raid ou Tour, ou frappé par un monstre ou un joueur dans les 8 dernières secondes. */
	public static boolean inCombat() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) return false;
		var t = (net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) mc.player;
		return t.getAttachedOrElse(com.carlostm2.rpgmod.net.Ui.IN_INSTANCE, false)
				|| mc.level.getGameTime() < t.getAttachedOrElse(com.carlostm2.rpgmod.net.Ui.COMBAT_UNTIL, 0L);
	}

	/** En combat : petites notifications à droite, façon « succès » (2 lignes au plus ; le reste dans l'historique). */
	private record Achievement(Component text, int color, long born) {
	}

	private static final Deque<Achievement> ACH = new ArrayDeque<>();

	private static final Deque<Toast> LIVE = new ArrayDeque<>();
	public static final List<Component> HISTORY = new ArrayList<>();
	private static final int W = 210, LIFE = 6000;

	/** Efface les notifications affichées (l'historique reste). */
	public static void clear() {
		LIVE.clear();
		ACH.clear();
	}

	private Toasts() {
	}

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(UiPayload.TYPE, (payload, ctx) -> ctx.client().execute(() -> handle(payload, !Boolean.getBoolean("rpgmod.clienttest"))));
	}

	public static void handle(UiPayload payload, boolean allowDialog) {
		{
			Minecraft mc = Minecraft.getInstance();
			String plain = payload.text().getString();
			HISTORY.add(0, payload.text());
			if (HISTORY.size() > 50) HISTORY.remove(HISTORY.size() - 1);
			// Choix à faire : fenêtre, mais jamais en plein combat (elle attend la fin du combat).
			if (allowDialog && !payload.options().isEmpty()) {
				if (!inCombat() && (mc.gui.screen() == null || mc.gui.screen() instanceof com.carlostm2.rpgmod.client.screen.DialogScreen))
					mc.gui.setScreen(new com.carlostm2.rpgmod.client.screen.DialogScreen(payload));
				else {
					com.carlostm2.rpgmod.client.screen.DialogScreen.later(payload);
					ACH.addLast(new Achievement(Component.literal("Un choix t'attend après le combat"), 0xFFD700, System.currentTimeMillis()));
				}
				return;
			}
			if (inCombat()) {
				ACH.addLast(new Achievement(payload.text(), payload.color(), System.currentTimeMillis()));
				while (ACH.size() > 3) ACH.removeFirst();
				return;
			}
			// Texte long (dialogue, explication) : grand panneau temporaire, sans clic ; il reste plus longtemps.
			boolean big = plain.length() > 140;
			int life = big ? Math.min(20000, 6000 + plain.length() * 45) : LIFE;
			LIVE.addLast(new Toast(payload.text(), payload.color(), System.currentTimeMillis(), life, big ? 300 : W));
			while (LIVE.size() > 4) LIVE.removeFirst();
		}
	}

	public static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		achievements(g, mc);
		if (LIVE.isEmpty()) return;
		long now = System.currentTimeMillis();
		LIVE.removeIf(t -> now - t.born() > t.life());
		var font = mc.font;
		int y = mc.getWindow().getGuiScaledHeight() / 3;
		for (Toast t : LIVE) {
			int w = t.width();
			List<FormattedCharSequence> lines = font.split(t.text(), w - 12);
			int h = lines.size() * 10 + 8;
			long age = now - t.born();
			int alpha = age > t.life() - 600 ? (int) (255 * (t.life() - age) / 600.0) : 255;
			alpha = Math.max(16, alpha);
			int a = alpha << 24;
			// Glisse depuis la gauche à l'apparition.
			int x = age < 200 ? (int) (-w + (w + 4) * age / 200.0) : 4;
			g.fill(x, y, x + w, y + h, (Math.min(alpha, 200) << 24) | 0x0E1420);
			g.fill(x, y, x + 2, y + h, a | (t.color() & 0xFFFFFF));
			int yy = y + 4;
			for (FormattedCharSequence l : lines) {
				g.text(font, l, x + 7, yy, a | 0xFFFFFF, false);
				yy += 10;
			}
			y += h + 3;
		}
	}

	private static void achievements(GuiGraphicsExtractor g, Minecraft mc) {
		if (ACH.isEmpty()) return;
		long now = System.currentTimeMillis();
		ACH.removeIf(a -> now - a.born() > 4500);
		int sw = mc.getWindow().getGuiScaledWidth();
		int y = (int) (mc.getWindow().getGuiScaledHeight() * 0.28);
		var font = mc.font;
		for (Achievement a : ACH) {
			List<FormattedCharSequence> lines = font.split(a.text(), 150);
			if (lines.size() > 2) lines = lines.subList(0, 2);
			int w = 160, h = 10 + lines.size() * 10;
			long age = now - a.born();
			// Glisse depuis la droite, comme un succès.
			int x = age < 250 ? (int) (sw - (w + 4) * age / 250.0) : sw - w - 4;
			if (age > 4000) x = (int) (sw - w - 4 + (w + 4) * (age - 4000) / 500.0);
			g.fill(x, y, x + w, y + h, 0xE0202020);
			g.fill(x, y, x + w, y + 1, 0xFF000000 | (a.color() & 0xFFFFFF));
			g.fill(x, y + h - 1, x + w, y + h, 0xFF000000 | (a.color() & 0xFFFFFF));
			g.fill(x, y, x + 1, y + h, 0xFF000000 | (a.color() & 0xFFFFFF));
			g.fill(x + w - 1, y, x + w, y + h, 0xFF000000 | (a.color() & 0xFFFFFF));
			int yy = y + 5;
			for (FormattedCharSequence l : lines) {
				g.text(font, l, x + 6, yy, 0xFFFFFFFF, false);
				yy += 10;
			}
			y += h + 3;
		}
	}
}
