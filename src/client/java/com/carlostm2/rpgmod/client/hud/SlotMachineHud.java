package com.carlostm2.rpgmod.client.hud;

import com.carlostm2.rpgmod.item.SlotMachine;
import com.carlostm2.rpgmod.net.SlotRollPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Machine à sous à l'écran : un rouleau par objet. Chaque rouleau défile vite, ralentit, puis s'arrête sur l'objet
 * gagné, avec un halo de la couleur de sa rareté. Le joueur garde la main pendant l'animation.
 */
public final class SlotMachineHud {
	private static final int CELL = 22;
	private static final int HOLD_MS = 2600;

	private static List<ItemStack> items = List.of();
	private static List<Integer> colors = List.of();
	private static final List<List<ItemStack>> reels = new ArrayList<>();
	private static String title = "";
	private static long start;

	private SlotMachineHud() {
	}

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(SlotRollPayload.TYPE, (payload, ctx) -> ctx.client().execute(() -> start(payload)));
	}

	private static void start(SlotRollPayload p) {
		items = p.items();
		colors = p.colors();
		title = p.title();
		start = System.currentTimeMillis();
		// Objets de défilement : des objets du mod pris au hasard, plus les gains eux-mêmes pour brouiller les pistes.
		List<Item> pool = new ArrayList<>();
		for (Item it : BuiltInRegistries.ITEM) {
			if (BuiltInRegistries.ITEM.getKey(it).getNamespace().equals("rpgmod")) pool.add(it);
		}
		Random r = new Random();
		reels.clear();
		for (int i = 0; i < items.size(); i++) {
			List<ItemStack> reel = new ArrayList<>();
			for (int k = 0; k < 24; k++) {
				if (!items.isEmpty() && r.nextInt(5) == 0) reel.add(items.get(r.nextInt(items.size())));
				else if (!pool.isEmpty()) reel.add(new ItemStack(pool.get(r.nextInt(pool.size()))));
			}
			reels.add(reel);
		}
	}

	private static long stopMs(int i) {
		return (SlotMachine.FIRST_STOP + (long) SlotMachine.STEP * i) * 50L;
	}

	public static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
		if (items.isEmpty()) return;
		Minecraft mc = Minecraft.getInstance();
		long t = System.currentTimeMillis() - start;
		int n = items.size();
		if (t > stopMs(n - 1) + HOLD_MS) {
			items = List.of();
			return;
		}
		int sw = mc.getWindow().getGuiScaledWidth(), sh = mc.getWindow().getGuiScaledHeight();
		int w = n * (CELL + 4) + 16, h = CELL + 34;
		int x0 = sw / 2 - w / 2, y0 = sh / 2 - h - 30;
		// Cadre doré façon machine à sous.
		g.fill(x0 - 2, y0 - 2, x0 + w + 2, y0 + h + 2, 0xFFB8860B);
		g.fill(x0, y0, x0 + w, y0 + h, 0xF0141018);
		g.centeredText(mc.font, title, sw / 2, y0 + 5, 0xFFF7DC6F);
		boolean allStopped = t >= stopMs(n - 1);
		for (int i = 0; i < n; i++) {
			int cx = x0 + 8 + i * (CELL + 4), cy = y0 + 18;
			long stop = stopMs(i);
			boolean stopped = t >= stop;
			int border = stopped ? (0xFF000000 | colors.get(i)) : 0xFF5A5040;
			g.fill(cx - 1, cy - 1, cx + CELL + 1, cy + CELL + 1, border);
			g.fill(cx, cy, cx + CELL, cy + CELL, stopped ? 0xFF000000 | darken(colors.get(i)) : 0xFF0C0A08);
			if (stopped) {
				// Petit « rebond » à l'arrêt, puis halo qui pulse pour les belles prises.
				long since = t - stop;
				int bounce = since < 120 ? (int) (3 * Math.sin(since / 120.0 * Math.PI)) : 0;
				ItemStack s = items.get(i);
				g.item(s, cx + 3, cy + 3 - bounce);
				if (s.getCount() > 1) {
					String c = String.valueOf(s.getCount());
					g.text(mc.font, c, cx + CELL - 1 - mc.font.width(c), cy + CELL - 9, 0xFFFFFFFF, true);
				}
			} else {
				// Défilement : rapide au début, il ralentit en approchant de l'arrêt.
				double remaining = (stop - t) / (double) stop;
				double speed = 0.04 + 0.5 * remaining;
				double pos = t * speed;
				List<ItemStack> reel = reels.get(i);
				int idx = (int) (pos / CELL);
				int off = (int) (pos % CELL);
				g.enableScissor(cx, cy, cx + CELL, cy + CELL);
				g.item(reel.get(idx % reel.size()), cx + 3, cy + 3 + off);
				g.item(reel.get((idx + 1) % reel.size()), cx + 3, cy + 3 + off - CELL);
				g.disableScissor();
			}
		}
		// Ligne de gain.
		g.fill(x0 + 4, y0 + 18 + CELL / 2, x0 + 7, y0 + 19 + CELL / 2, 0xFFE74C3C);
		g.fill(x0 + w - 7, y0 + 18 + CELL / 2, x0 + w - 4, y0 + 19 + CELL / 2, 0xFFE74C3C);
		if (allStopped) {
			ItemStack best = items.get(n - 1);
			g.centeredText(mc.font, best.getHoverName(), sw / 2, y0 + h - 12, 0xFF000000 | colors.get(n - 1));
		}
	}

	private static int darken(int rgb) {
		int r = (rgb >> 16) & 0xFF, gg = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
		return ((r / 4) << 16) | ((gg / 4) << 8) | (b / 4);
	}
}
