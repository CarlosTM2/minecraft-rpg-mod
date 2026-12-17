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

	private static long lastCombat;

	/** En combat : coup reçu, attaque en cours ou monstre hostile proche dans les 6 dernières secondes. */
	public static boolean inCombat() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return false;
		long now = System.currentTimeMillis();
		if (mc.player.hurtTime > 0 || mc.options.keyAttack.isDown()
				|| !mc.player.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, mc.player.getBoundingBox().inflate(10),
						m -> m instanceof net.minecraft.world.entity.monster.Enemy && m.isAlive()).isEmpty())
			lastCombat = now;
		return now - lastCombat < 6000;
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
			// Choix à faire : fenêtre, mais jamais en plein combat (elle attend la fin du combat).
			if (allowDialog && !payload.options().isEmpty()) {
				if (!inCombat() && (mc.gui.screen() == null || mc.gui.screen() instanceof com.carlostm2.rpgmod.client.screen.DialogScreen))
					mc.gui.setScreen(new com.carlostm2.rpgmod.client.screen.DialogScreen(payload));
				else {
					com.carlostm2.rpgmod.client.screen.DialogScreen.later(payload);
					LIVE.addLast(new Toast(Component.literal("Un choix t'attend : il s'ouvrira après le combat."), 0xFFD700, System.currentTimeMillis(), 4000, W));
				}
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
}
