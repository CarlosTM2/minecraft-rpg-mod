package com.carlostm2.rpgmod.client.screen;

import com.carlostm2.rpgmod.item.Economy;
import com.carlostm2.rpgmod.item.Shop;
import com.carlostm2.rpgmod.net.QuestPayload;
import com.carlostm2.rpgmod.quest.Quest;
import com.carlostm2.rpgmod.quest.QuestData;
import com.carlostm2.rpgmod.quest.Quests;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Onglet Quêtes : journal (en cours, disponibles), histoire, objectifs, récompenses. */
final class QuestsTab {
	static String selected;
	private static final int ROW = 13, LIST_W = 150;
	private final List<Button> rows = new ArrayList<>();
	private final List<Quest> shown = new ArrayList<>();
	private int doneCount;

	private static void send(String action, String id) {
		ClientPlayNetworking.send(new QuestPayload(action, id));
	}

	void init(int left, int top, int w, int h, Player p, Consumer<Button> add, Runnable rebuild) {
		rows.clear();
		shown.clear();
		QuestData d = Quests.data(p);
		int lvl = RpgAttachments.get(p).level();
		List<Quest> active = new ArrayList<>(), avail = new ArrayList<>(), locked = new ArrayList<>();
		for (Quest q : Quests.all()) {
			if (d.isActive(q.id())) active.add(q);
			else if (Quests.unlocked(p, q)) (q.level() <= lvl ? avail : locked).add(q);
		}
		doneCount = d.done().size();
		locked.sort((a, b) -> Integer.compare(a.level(), b.level()));
		shown.addAll(active);
		shown.addAll(avail);
		for (Quest q : locked) if (shown.size() < 15) shown.add(q);
		while (shown.size() > 15) shown.remove(shown.size() - 1);
		if (selected == null || Quests.get(selected) == null) selected = shown.isEmpty() ? null : shown.get(0).id();
		for (int i = 0; i < shown.size(); i++) {
			Quest q = shown.get(i);
			Button b = Button.builder(Component.literal(q.title()), btn -> {
				selected = q.id();
				rebuild.run();
			}).bounds(left + 12, top + 44 + i * ROW, LIST_W - 8, ROW - 1).build();
			add.accept(b);
			rows.add(b);
		}
		// L'Éveil est mis en avant tant qu'elle n'est pas terminée.
		if (selected == null && !d.isDone(Quests.FIRST)) selected = Quests.FIRST;
		Quest q = selected == null ? null : Quests.get(selected);
		if (q == null) return;
		int bx = left + LIST_W + 16, by = top + h - 30;
		boolean near = Shop.nearMerchant(p) || Quests.FIRST.equals(q.id());
		if (d.isActive(q.id())) {
			Button turn = Button.builder(Component.literal("Rendre"), btn -> send("turnin", q.id())).bounds(bx, by, 60, 18).build();
			turn.active = near && Quests.complete(p, q);
			add.accept(turn);
			add.accept(Button.builder(Component.literal(d.tracked().equals(q.id()) ? "Suivie ✔" : "Suivre"), btn -> {
				send("track", q.id());
				rebuild.run();
			}).bounds(bx + 64, by, 60, 18).build());
			add.accept(Button.builder(Component.literal("Abandonner"), btn -> send("abandon", q.id())).bounds(bx + 128, by, 74, 18).build());
		} else if (Quests.unlocked(p, q)) {
			Button acc = Button.builder(Component.literal("Accepter"), btn -> send("accept", q.id())).bounds(bx, by, 70, 18).build();
			acc.active = near && RpgAttachments.get(p).level() >= q.level();
			add.accept(acc);
		}
	}

	void drawBackground(RpgMenuScreen s, GuiGraphicsExtractor g, Font font, int left, int top, int w, int h, Player p, int mx, int my) {
		s.panelPublic(g, left + 8, top + 28, left + LIST_W + 8, top + h - 8, "Journal");
		g.text(font, doneCount + " quête(s) terminée(s)", left + 14, top + h - 20, 0xFF8A8475, false);
		int x = left + LIST_W + 12, x2 = left + w - 8;
		Quest q = selected == null ? null : Quests.get(selected);
		s.panelPublic(g, x, top + 28, x2, top + h - 8, q == null ? "Quête" : (q.main() ? "✦ Histoire — chapitre " + q.chapter() : "Quête secondaire"));
		if (q == null) {
			g.textWithWordWrap(font, Component.literal("Aucune quête pour l'instant. Parle aux villageois : ils ont toujours besoin d'un Éveillé."),
					x + 6, top + 46, x2 - x - 12, 0xFFD5D0C4);
			return;
		}
		int y = top + 44, tw = x2 - x - 12;
		g.text(font, q.title(), x + 6, y, q.main() ? 0xFFF4D03F : 0xFFEDE6D6, true);
		y += 11;
		g.text(font, "Niveau " + q.level() + " · " + q.giver(), x + 6, y, 0xFF8A8475, false);
		y += 12;
		List<FormattedCharSequence> lines = font.split(Component.literal(q.intro()), tw);
		int max = 12;
		for (int i = 0; i < Math.min(max, lines.size()); i++) {
			g.text(font, lines.get(i), x + 6, y, 0xFFC9C2B2, false);
			y += 9;
		}
		y += 4;
		QuestData d = Quests.data(p);
		boolean active = d.isActive(q.id());
		for (int i = 0; i < q.objectives().size(); i++) {
			Quest.Objective o = q.objectives().get(i);
			int prog = active ? Quests.progress(p, q, i) : 0;
			boolean ok = active && prog >= o.count();
			g.text(font, (ok ? "✔ " : "• ") + o.label() + (o.count() > 1 || active ? " : " + prog + "/" + o.count() : ""),
					x + 6, y, ok ? 0xFF7DCEA0 : 0xFFEDE6D6, false);
			y += 10;
		}
		y += 3;
		StringBuilder rew = new StringBuilder("Récompenses : " + q.xp() + " XP");
		if (q.copper() > 0) rew.append(", ").append(Economy.format(q.copper()));
		if (q.rewardText() != null) rew.append(", ").append(q.rewardText());
		for (FormattedCharSequence l : font.split(Component.literal(rew.toString()), tw)) {
			g.text(font, l, x + 6, y, 0xFFF0C040, false);
			y += 9;
		}
		if (!Shop.nearMerchant(p) && !Quests.FIRST.equals(q.id())) {
			g.text(font, "Va voir un villageois pour accepter ou rendre.", x + 6, top + h - 42, 0xFFE6735C, false);
		}
	}

	/** Liste des quêtes par-dessus ses boutons. */
	void drawForeground(GuiGraphicsExtractor g, Font font, Player p, int mx, int my) {
		QuestData d = Quests.data(p);
		int lvl = RpgAttachments.get(p).level();
		for (int i = 0; i < rows.size() && i < shown.size(); i++) {
			Button b = rows.get(i);
			Quest q = shown.get(i);
			int x = b.getX(), y = b.getY();
			boolean sel = q.id().equals(selected);
			g.fill(x, y, x + b.getWidth(), y + b.getHeight(), sel ? 0xFF3D3420 : b.isHovered() ? 0xFF2C261C : 0xFF1E1A14);
			String mark;
			int color;
			if (d.isActive(q.id())) {
				boolean done = Quests.complete(p, q);
				mark = done ? "✔" : "◆";
				color = done ? 0xFF7DCEA0 : 0xFFEDE6D6;
			} else if (q.level() <= lvl) {
				mark = "!";
				color = 0xFFF4D03F;
			} else {
				mark = "" + q.level();
				color = 0xFF6B6455;
			}
			g.text(font, mark, x + 3, y + 2, q.main() ? 0xFFF4D03F : color, false);
			String t = q.title();
			while (font.width(t) > b.getWidth() - 20 && t.length() > 3) t = t.substring(0, t.length() - 2);
			if (!t.equals(q.title())) t += "…";
			g.text(font, t, x + 16, y + 2, color, false);
		}
	}
}
