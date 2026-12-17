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
	private record Toast(Component text, int color, long born) {
	}

	private static final Deque<Toast> LIVE = new ArrayDeque<>();
	public static final List<Component> HISTORY = new ArrayList<>();
	private static final int W = 210, LIFE = 6000;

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
			// Choix à faire, ou texte long (dialogue) : fenêtre. Sinon : notification.
			if (allowDialog && (!payload.options().isEmpty() || plain.length() > 220)) {
				if (mc.gui.screen() == null || mc.gui.screen() instanceof com.carlostm2.rpgmod.client.screen.DialogScreen)
					mc.gui.setScreen(new com.carlostm2.rpgmod.client.screen.DialogScreen(payload));
				else com.carlostm2.rpgmod.client.screen.DialogScreen.later(payload);
				return;
			}
			LIVE.addLast(new Toast(payload.text(), payload.color(), System.currentTimeMillis()));
			while (LIVE.size() > 4) LIVE.removeFirst();
		}
	}

	public static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (LIVE.isEmpty()) return;
		long now = System.currentTimeMillis();
		LIVE.removeIf(t -> now - t.born() > LIFE);
		var font = mc.font;
		int y = mc.getWindow().getGuiScaledHeight() / 3;
		for (Toast t : LIVE) {
			List<FormattedCharSequence> lines = font.split(t.text(), W - 12);
			int h = lines.size() * 10 + 8;
			long age = now - t.born();
			int alpha = age > LIFE - 600 ? (int) (255 * (LIFE - age) / 600.0) : 255;
			alpha = Math.max(16, alpha);
			int a = alpha << 24;
			// Glisse depuis la gauche à l'apparition.
			int x = age < 200 ? (int) (-W + (W + 4) * age / 200.0) : 4;
			g.fill(x, y, x + W, y + h, (Math.min(alpha, 200) << 24) | 0x0E1420);
			g.fill(x, y, x + 2, y + h, a | (t.color() & 0xFFFFFF));
			int yy = y + 4;
			for (FormattedCharSequence l : lines) {
				g.text(font, l, x + 7, yy, a | 0xFFFFFF, false);
				yy += 10;
			}
			y += h + 3;
		}
	}
}
