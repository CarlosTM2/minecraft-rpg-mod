package com.carlostm2.rpgmod.client.screen;

import com.carlostm2.rpgmod.item.ItemProfiles;
import com.carlostm2.rpgmod.item.Material;
import com.carlostm2.rpgmod.item.Materials;
import com.carlostm2.rpgmod.item.RpgItemData;
import com.carlostm2.rpgmod.item.RpgItems;
import com.carlostm2.rpgmod.prof.Forgemagie;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.Map;

/**
 * Établi de forgemagie : montre l'objet tenu en main gauche, ses lignes naturelles avec leur fourchette, la ligne que
 * la rune visera, et les chances de chaque résultat (meilleures à l'établi), avant de forger.
 */
public class ForgeScreen extends Screen {
	private static final int W = 300, H = 210, GOLD = 0xFFD4AC0D, TEXT = 0xFFE8E0D0, MUTED = 0xFF8A8475, PANEL = 0xEE1A1610;
	private int left, top;
	private Button forge;

	public ForgeScreen() {
		super(Component.literal("Établi de forgemagie"));
	}

	@Override
	protected void init() {
		left = (width - W) / 2;
		top = (height - H) / 2;
		forge = addRenderableWidget(Button.builder(Component.literal("Forger"), b -> ClientPlayNetworking.send(new com.carlostm2.rpgmod.net.ForgePayload()))
				.bounds(left + W - 110, top + H - 28, 100, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Fermer"), b -> onClose()).bounds(left + 10, top + H - 28, 70, 20).build());
	}

	private static String name(String key) {
		String l = ItemProfiles.label(key);
		if (l != null) return l;
		for (var s : com.carlostm2.rpgmod.rpg.Stat.values()) if (s.name().equals(key)) return s.displayName;
		for (var e : com.carlostm2.rpgmod.rpg.Element.values()) {
			if (key.equals(com.carlostm2.rpgmod.rpg.ElementStats.dmgKey(e))) return "% dégâts " + e.displayName;
			if (key.equals(com.carlostm2.rpgmod.rpg.ElementStats.resKey(e))) return "% résistance " + e.displayName;
		}
		return key;
	}

	private static String pct(float f) {
		return Math.round(f * 100) + " %";
	}

	/** Fond : le panneau seul. */
	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float pt) {
		super.extractBackground(g, mx, my, pt);
		g.fill(left, top, left + W, top + H, PANEL);
		g.outline(left, top, W, H, GOLD);
	}

	/** Premier plan : boutons, puis objet, lignes et chances. */
	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float pt) {
		{
			Material mm = Materials.of(minecraft.player.getMainHandItem());
			forge.active = mm == Material.RUNE_DE_PURIFICATION ? Forgemagie.worstMalus(minecraft.player.getOffhandItem()) != null
					: Forgemagie.isRune(mm) && !ItemProfiles.natural(minecraft.player.getOffhandItem()).isEmpty();
		}
		super.extractRenderState(g, mx, my, pt);
		g.centeredText(font, "✦ Établi de forgemagie ✦", left + W / 2, top + 8, GOLD);
		Player p = minecraft.player;
		ItemStack target = p.getOffhandItem(), rune = p.getMainHandItem();
		Material m = Materials.of(rune);
		boolean hasRune = Forgemagie.isRune(m);
		Map<String, int[]> nat = ItemProfiles.natural(target);
		RpgItemData d = target.get(RpgItems.DATA);
		// objet
		g.fill(left + 10, top + 24, left + 30, top + 44, 0xFF14110D);
		g.outline(left + 10, top + 24, 20, 20, 0xFF5A5040);
		if (!target.isEmpty()) g.item(target, left + 12, top + 26);
		g.text(font, target.isEmpty() ? "Main gauche : l'équipement à forger" : target.getHoverName().getString(), left + 36, top + 30,
				target.isEmpty() ? MUTED : TEXT, false);
		// rune
		g.fill(left + W - 30, top + 24, left + W - 10, top + 44, 0xFF14110D);
		g.outline(left + W - 30, top + 24, 20, 20, 0xFF5A5040);
		if (hasRune) g.item(rune, left + W - 28, top + 26);
		int y = top + 52;
		if (m == Material.RUNE_DE_PURIFICATION && d != null) {
			String worst = Forgemagie.worstMalus(target);
			int shown = 0;
			for (var e : d.affixes().entrySet()) {
				if (e.getValue() >= 0) continue;
				g.text(font, (e.getKey().equals(worst) ? "▶ " : "  ") + name(e.getKey()) + " : " + e.getValue() + " (malus)", left + 12, y,
						e.getKey().equals(worst) ? GOLD : 0xFFE05A4A, false);
				y += 12;
				shown++;
			}
			if (shown == 0) {
				g.text(font, "Aucun malus sur cet objet : rien à purifier.", left + 12, y, MUTED, false);
				forge.active = false;
				return;
			}
			float[] od = Forgemagie.purifyOdds(true);
			y += 6;
			g.text(font, "Rune de purification — vise le pire malus ▶", left + 12, y, GOLD, false);
			g.text(font, "Parfaite " + pct(od[0]) + " : le malus disparaît", left + 12, y + 12, 0xFF7FE3FF, false);
			g.text(font, "Réussite " + pct(od[1]) + " : le malus est divisé par deux", left + 12, y + 24, 0xFF7DCEA0, false);
			g.text(font, "Échec " + pct(od[2]) + " : ta meilleure ligne élémentaire perd 1/8", left + 12, y + 36, 0xFFE05A4A, false);
			forge.active = true;
			g.text(font, "Chances de l'établi (meilleures qu'à la main)", left + 90, top + H - 40, MUTED, false);
			return;
		}
		if (nat.isEmpty() || d == null) {
			g.text(font, "Cet objet n'a pas de lignes naturelles.", left + 12, y, MUTED, false);
			g.text(font, "Armures, armes et bijoux du mod peuvent être forgés.", left + 12, y + 12, MUTED, false);
			forge.active = false;
			return;
		}
		String aim = m == Material.RUNE_DE_FORGEMAGIE ? Forgemagie.target(target) : null;
		for (var e : nat.entrySet()) {
			int v = d.affixes().getOrDefault(e.getKey(), 0);
			int lo = e.getValue()[0], hi = e.getValue()[1];
			boolean over = v > hi;
			String line = (e.getKey().equals(aim) ? "▶ " : "  ") + name(e.getKey()) + " : " + v + "  (" + lo + " à " + hi + ")";
			g.text(font, line, left + 12, y, e.getKey().equals(aim) ? GOLD : over ? 0xFF7FE3FF : TEXT, false);
			// barre de qualité du jet
			int bx = left + W - 92, bw = 80;
			g.fill(bx, y + 2, bx + bw, y + 6, 0xFF2A241C);
			double q = Math.max(0, Math.min(1.1, (v - lo) / (double) Math.max(1, hi - lo)));
			g.fill(bx, y + 2, bx + (int) (bw * Math.min(1, q)), y + 6, over ? 0xFF7FE3FF : q > 0.7 ? 0xFF7DCEA0 : q > 0.3 ? 0xFFE8C25A : 0xFFE05A4A);
			y += 12;
		}
		y += 6;
		boolean bench = true;
		if (!hasRune) {
			g.text(font, "Main droite : rune de forgemagie, exotique ou de purification.", left + 12, y, MUTED, false);
			forge.active = false;
		} else if (m == Material.RUNE_DE_FORGEMAGIE) {
			float[] od = Forgemagie.odds(bench);
			g.text(font, "Rune de forgemagie — vise la ligne marquée ▶", left + 12, y, GOLD, false);
			g.text(font, "Réussite critique " + pct(od[0]) + " : au-delà du maximum (+10 %)", left + 12, y + 12, 0xFF7FE3FF, false);
			g.text(font, "Réussite " + pct(od[1]) + " : la ligne monte vers son maximum", left + 12, y + 24, 0xFF7DCEA0, false);
			g.text(font, "Échec " + pct(od[2]) + " : une autre ligne perd des points (le puits)", left + 12, y + 36, 0xFFE05A4A, false);
			forge.active = true;
		} else {
			g.text(font, "Rune exotique", left + 12, y, GOLD, false);
			g.text(font, "Réussite " + pct(Forgemagie.exoticOdds(bench)) + " : ajoute critique, renvoi ou prospection", left + 12, y + 12, 0xFF7DCEA0, false);
			g.text(font, "Échec " + pct(1 - Forgemagie.exoticOdds(bench)) + " : toutes les lignes perdent 10 %", left + 12, y + 24, 0xFFE05A4A, false);
			forge.active = true;
		}
		g.text(font, "Chances de l'établi (meilleures qu'à la main)", left + 90, top + H - 40, MUTED, false);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
