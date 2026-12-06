package com.carlostm2.rpgmod.client.screen;

import com.carlostm2.rpgmod.net.TitlePayload;
import com.carlostm2.rpgmod.title.Title;
import com.carlostm2.rpgmod.title.TitleData;
import com.carlostm2.rpgmod.title.Titles;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Onglet Titres : collection (secrets cachés), bonus, titre affiché. */
final class TitlesTab {
	private static final int ROW = 15, COL_W = 122, PER_COL = 13, PER_PAGE = 3 * PER_COL;
	private final List<Button> rows = new ArrayList<>();
	/** Page affichée (les titres dépassent la place d'un écran depuis l'Ascension). */
	private static int page;
	private int offset;

	private int[] pos(int left, int top, int i) {
		return new int[]{left + 12 + (i / PER_COL) * (COL_W + 4), top + 42 + (i % PER_COL) * ROW};
	}

	void init(int left, int top, Player p, Consumer<Button> add, Runnable rebuild) {
		rows.clear();
		List<Title> all = Titles.all();
		int pages = Math.max(1, (all.size() + PER_PAGE - 1) / PER_PAGE);
		page = Math.max(0, Math.min(page, pages - 1));
		offset = page * PER_PAGE;
		if (pages > 1) {
			add.accept(Button.builder(Component.literal("<"), btn -> {
				page = (page + pages - 1) % pages;
				rebuild.run();
			}).bounds(left + 400 - 70, top + 29, 16, 12).build());
			add.accept(Button.builder(Component.literal(">"), btn -> {
				page = (page + 1) % pages;
				rebuild.run();
			}).bounds(left + 400 - 30, top + 29, 16, 12).build());
		}
		for (int i = offset; i < Math.min(all.size(), offset + PER_PAGE); i++) {
			Title t = all.get(i);
			int[] xy = pos(left, top, i - offset);
			Button b = Button.builder(Component.literal(t.name()), btn -> {
				TitleData d = Titles.data(p);
				if (!d.has(t.id())) return;
				ClientPlayNetworking.send(new TitlePayload(d.shown().equals(t.id()) ? "" : t.id()));
			}).bounds(xy[0], xy[1], COL_W, ROW - 2).build();
			add.accept(b);
			rows.add(b);
		}
	}

	void drawBackground(RpgMenuScreen s, GuiGraphicsExtractor g, Font font, int left, int top, int w, int h, Player p) {
		TitleData d = Titles.data(p);
		s.panelPublic(g, left + 8, top + 28, left + w - 8, top + h - 8, "Titres — " + d.unlocked().size() + " / " + Titles.all().size());
		int pages = Math.max(1, (Titles.all().size() + PER_PAGE - 1) / PER_PAGE);
		if (pages > 1) g.text(font, (page + 1) + "/" + pages, left + w - 52, top + 31, 0xFFD5D0C4, false);
	}

	void drawForeground(GuiGraphicsExtractor g, Font font, Player p, int mx, int my) {
		TitleData d = Titles.data(p);
		List<Title> all = Titles.all();
		for (int i = 0; i < rows.size(); i++) {
			Button b = rows.get(i);
			Title t = all.get(i + offset);
			boolean has = d.has(t.id()), first = d.first(t.id()), shown = d.shown().equals(t.id());
			int x = b.getX(), y = b.getY();
			int color = t.rarity().color | 0xFF000000;
			g.fill(x, y, x + COL_W, y + ROW - 2, shown ? 0xFF3D3420 : b.isHovered() && has ? 0xFF2C261C : 0xFF1A1612);
			g.fill(x, y, x + 2, y + ROW - 2, has ? color : 0xFF3A342A);
			String name = has || !t.hidden() ? t.name() : "???";
			g.text(font, name, x + 6, y + 3, has ? color : 0xFF6B6455, false);
			if (first) g.text(font, "★", x + COL_W - 10, y + 3, 0xFFFFD700, true);
			if (shown) g.text(font, "✔", x + COL_W - 20, y + 3, 0xFF7DCEA0, false);
			if (b.isHovered()) {
				List<Component> tip = new ArrayList<>();
				tip.add(Component.literal(name).withStyle(st -> st.withColor(t.rarity().color).withBold(true)));
				tip.add(Component.literal("Titre " + t.rarity().displayName.toLowerCase() + (t.hidden() ? " · secret" : "")).withStyle(ChatFormatting.DARK_GRAY));
				tip.add(Component.literal(has || !t.hidden() ? t.condition() : "Condition secrète…").withStyle(ChatFormatting.GRAY));
				tip.add(Component.literal("Bonus : " + t.bonusText(first)).withStyle(has ? ChatFormatting.GREEN : ChatFormatting.DARK_GREEN));
				tip.add(Component.literal("Premier du monde : " + t.bonusText(true)).withStyle(first ? ChatFormatting.GOLD : ChatFormatting.DARK_GRAY));
				if (first) tip.add(Component.literal("★ Tu as été le premier à l'obtenir !").withStyle(ChatFormatting.GOLD));
				if (has) tip.add(Component.literal(shown ? "Clique pour ne plus l'afficher" : "Clique pour l'afficher").withStyle(ChatFormatting.AQUA));
				g.setComponentTooltipForNextFrame(font, tip, mx, my);
			}
		}
	}
}
