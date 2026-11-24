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
	private static final int ROW = 17, COL_W = 186, PER_COL = 12;
	private final List<Button> rows = new ArrayList<>();

	private int[] pos(int left, int top, int i) {
		return new int[]{left + 12 + (i / PER_COL) * (COL_W + 6), top + 44 + (i % PER_COL) * ROW};
	}

	void init(int left, int top, Player p, Consumer<Button> add, Runnable rebuild) {
		rows.clear();
		List<Title> all = Titles.all();
		for (int i = 0; i < all.size(); i++) {
			Title t = all.get(i);
			int[] xy = pos(left, top, i);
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
	}

	void drawForeground(GuiGraphicsExtractor g, Font font, Player p, int mx, int my) {
		TitleData d = Titles.data(p);
		List<Title> all = Titles.all();
		for (int i = 0; i < rows.size(); i++) {
			Button b = rows.get(i);
			Title t = all.get(i);
			boolean has = d.has(t.id()), first = d.first(t.id()), shown = d.shown().equals(t.id());
			int x = b.getX(), y = b.getY();
			int color = t.rarity().color | 0xFF000000;
			g.fill(x, y, x + COL_W, y + ROW - 2, shown ? 0xFF3D3420 : b.isHovered() && has ? 0xFF2C261C : 0xFF1A1612);
			g.fill(x, y, x + 2, y + ROW - 2, has ? color : 0xFF3A342A);
			String name = has || !t.hidden() ? t.name() : "???";
			g.text(font, name, x + 6, y + 3, has ? color : 0xFF6B6455, false);
			if (first) g.text(font, "★", x + COL_W - 10, y + 3, 0xFFFFD700, true);
			if (shown) g.text(font, "affiché", x + COL_W - 52, y + 3, 0xFF7DCEA0, false);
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
