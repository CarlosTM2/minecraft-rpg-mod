package com.carlostm2.rpgmod.client.screen;

import com.carlostm2.rpgmod.net.ActionPayload;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.rpg.Talents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import java.util.function.Consumer;

/** Onglet Talents : 7 talents de la classe principale, rangs, points restants. */
final class TalentsTab {
	private static final int ROW = 28;

	void init(int left, int top, int w, Player p, Consumer<Button> add) {
		var c = RpgAttachments.get(p).clazz().orElse(null);
		var tree = Talents.tree(c);
		for (int i = 0; i < tree.size(); i++) {
			var t = tree.get(i);
			Button b = Button.builder(Component.literal("+"), btn -> ClientPlayNetworking.send(new ActionPayload("talent", t.id())))
					.bounds(left + w - 34, top + 44 + i * ROW, 20, 20).build();
			add.accept(b);
		}
		add.accept(Button.builder(Component.literal("Réinitialiser"), btn -> ClientPlayNetworking.send(new ActionPayload("talent_reset", "")))
				.bounds(left + w - 92, top + 30, 80, 12).build());
	}

	void draw(RpgMenuScreen s, GuiGraphicsExtractor g, Font font, int left, int top, int w, int h, Player p) {
		var c = RpgAttachments.get(p).clazz().orElse(null);
		int points = Talents.points(p), spent = Talents.spent(p);
		s.panelPublic(g, left + 8, top + 28, left + w - 8, top + h - 8,
				"Talents — " + (points - spent) + " point(s) libre(s) sur " + points);
		if (c == null) {
			g.text(font, "Choisis d'abord une classe.", left + 16, top + 48, 0xFF9A9384, false);
			return;
		}
		var tree = Talents.tree(c);
		for (int i = 0; i < tree.size(); i++) {
			var t = tree.get(i);
			int y = top + 44 + i * ROW;
			int rank = Talents.rank(p, t.id());
			boolean key = t.kind() == Talents.Kind.CLE;
			g.fill(left + 14, y - 2, left + w - 40, y + 24, key ? 0x55402A10 : 0x33000000);
			g.text(font, t.name(), left + 18, y + 1, key ? 0xFFF4D03F : 0xFFEDE6D6, false);
			for (int r = 0; r < t.maxRank(); r++) {
				int px = left + w - 52 - (t.maxRank() - r) * 10;
				g.fill(px, y + 2, px + 7, y + 9, r < rank ? 0xFFD4AC0D : 0xFF4A4438);
			}
			g.text(font, t.desc(), left + 18, y + 12, 0xFF9A9384, false);
		}
		g.text(font, "1 point tous les " + Talents.LEVELS_PER_POINT + " niveaux. Réinitialisation gratuite.", left + 16, top + h - 20, 0xFF6B6455, false);
	}
}
