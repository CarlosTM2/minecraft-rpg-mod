package com.carlostm2.rpgmod.client.screen;

import com.carlostm2.rpgmod.card.CardData;
import com.carlostm2.rpgmod.card.Cards;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Onglet Cartes : la collection de cartes de monstres, leurs rangs (Bronze, Argent, Or) et les paliers de collection. */
final class CardsTab {
	private static final int CELL_W = 45, CELL_H = 26, COLS = 8, ROWS = 6, PER_PAGE = COLS * ROWS;
	static int page = 0;
	private int left, top, w, h;

	void init(int left, int top, int w, int h, Player p, Consumer<Button> add, Runnable rebuild) {
		this.left = left;
		this.top = top;
		this.w = w;
		this.h = h;
		int pages = Math.max(1, (Cards.all().size() + PER_PAGE - 1) / PER_PAGE);
		page = Math.max(0, Math.min(page, pages - 1));
		if (pages > 1) {
			Button prev = Button.builder(Component.literal("◀"), b -> {
				page--;
				rebuild.run();
			}).bounds(left + w - 58, top + h - 26, 20, 16).build();
			prev.active = page > 0;
			Button next = Button.builder(Component.literal("▶"), b -> {
				page++;
				rebuild.run();
			}).bounds(left + w - 34, top + h - 26, 20, 16).build();
			next.active = page < pages - 1;
			add.accept(prev);
			add.accept(next);
		}
	}

	void drawBackground(RpgMenuScreen s, GuiGraphicsExtractor g, Font font, int left, int top, int w, int h, Player p) {
		CardData d = Cards.data(p);
		int found = 0;
		for (Cards.Card c : Cards.all()) if (d.count(c.id()) > 0) found++;
		s.panelPublic(g, left + 8, top + 28, left + w - 8, top + h - 8, "Cartes de monstres — " + found + " / " + Cards.all().size());
	}

	private int[] cell(int i) {
		int k = i % PER_PAGE;
		return new int[]{left + 14 + (k % COLS) * (CELL_W + 2), top + 44 + (k / COLS) * (CELL_H + 2)};
	}

	private static String trim(Font font, String s, int max) {
		if (font.width(s) <= max) return s;
		while (s.length() > 1 && font.width(s + "…") > max) s = s.substring(0, s.length() - 1);
		return s + "…";
	}

	void drawForeground(GuiGraphicsExtractor g, Font font, Player p, int mx, int my) {
		CardData d = Cards.data(p);
		List<Cards.Card> all = Cards.all();
		int score = Cards.score(p), ms = Cards.milestones(score);
		int nextMs = ms < Cards.MILESTONES.length ? Cards.MILESTONES[ms] : -1;
		String head = "Score " + score + " · bonus +" + ms + " à toutes les caractéristiques"
				+ (nextMs > 0 ? " · prochain palier à " + nextMs : " · collection maîtrisée");
		g.text(font, head, left + 14, top + h - 22, 0xFFF7DC6F, false);
		Cards.Card hovered = null;
		for (int i = page * PER_PAGE; i < Math.min(all.size(), (page + 1) * PER_PAGE); i++) {
			Cards.Card c = all.get(i);
			int[] xy = cell(i);
			int x = xy[0], y = xy[1];
			int n = d.count(c.id()), tier = Cards.tier(n);
			boolean hover = mx >= x && mx < x + CELL_W && my >= y && my < y + CELL_H;
			if (hover) hovered = c;
			g.fill(x - 1, y - 1, x + CELL_W + 1, y + CELL_H + 1, Cards.tierColor(tier));
			g.fill(x, y, x + CELL_W, y + CELL_H, hover ? 0xFF2C261C : 0xFF16120E);
			g.fill(x, y, x + 2, y + CELL_H, n > 0 ? 0xFF000000 | c.rarity().color : 0xFF3A342A);
			String name = n > 0 ? c.name().getString() : "???";
			g.text(font, trim(font, name, CELL_W - 6), x + 4, y + 3, n > 0 ? 0xFF000000 | c.rarity().color : 0xFF6B6455, false);
			if (n > 0) {
				String t = switch (tier) {
					case 3 -> "★ Or";
					case 2 -> "Argent";
					default -> "Bronze";
				};
				g.text(font, t, x + 4, y + 14, Cards.tierColor(tier), false);
				String cnt = "×" + n;
				g.text(font, cnt, x + CELL_W - 2 - font.width(cnt), y + 14, 0xFFB0A890, false);
			}
		}
		if (hovered != null) {
			Cards.Card c = hovered;
			int n = d.count(c.id()), tier = Cards.tier(n);
			List<Component> tip = new ArrayList<>();
			tip.add(n > 0 ? c.name().copy().withStyle(st -> st.withColor(c.rarity().color).withBold(true))
					: Component.literal("Carte non découverte").withStyle(ChatFormatting.DARK_GRAY));
			tip.add(Component.literal("Carte " + c.rarity().displayName.toLowerCase() + " · " + n + " dans ta collection").withStyle(ChatFormatting.GRAY));
			tip.add(Component.literal("Rang : " + Cards.tierName(tier)).withStyle(st -> st.withColor(Cards.tierColor(tier) & 0xFFFFFF)));
			if (tier > 0) tip.add(Component.literal("+" + Cards.damagePct(tier) + " % de dégâts" + (Cards.lootPct(tier) > 0 ? ", +" + Cards.lootPct(tier) + " % de butin" : "")
					+ " contre ce monstre").withStyle(ChatFormatting.GREEN));
			if (tier < 3) {
				int need = tier == 0 ? Cards.BRONZE : tier == 1 ? Cards.ARGENT : Cards.OR;
				tip.add(Component.literal("Rang suivant (" + Cards.tierName(tier + 1) + ") : " + n + "/" + need + " → +" + Cards.damagePct(tier + 1) + " % de dégâts"
						+ (Cards.lootPct(tier + 1) > 0 ? ", +" + Cards.lootPct(tier + 1) + " % de butin" : "")).withStyle(ChatFormatting.DARK_GREEN));
			}
			tip.add(Component.literal("Sur ce monstre, dans les paquets ou chez le marchand").withStyle(ChatFormatting.DARK_GRAY));
			g.setComponentTooltipForNextFrame(font, tip, mx, my);
		}
	}
}
