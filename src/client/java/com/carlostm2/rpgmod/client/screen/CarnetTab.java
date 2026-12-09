package com.carlostm2.rpgmod.client.screen;

import com.carlostm2.rpgmod.event.Discoveries;
import com.carlostm2.rpgmod.event.Weekly;
import com.carlostm2.rpgmod.title.Titles;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Onglet Carnet : lieux découverts, carnet de chasse (espèces du mod abattues), défis de la semaine. */
final class CarnetTab {
	private static int section, page;
	private static final int PER_PAGE = 36;

	void init(int left, int top, int w, Consumer<Button> add, Runnable rebuild) {
		String[] names = {"Lieux", "Chasse", "Semaine"};
		for (int i = 0; i < names.length; i++) {
			final int k = i;
			add.accept(Button.builder(Component.literal(names[i]), b -> {
				section = k;
				page = 0;
				rebuild.run();
			}).bounds(left + 12 + i * 64, top + 30, 60, 14).build());
		}
		if (section == 1) {
			add.accept(Button.builder(Component.literal("<"), b -> {
				page = Math.max(0, page - 1);
				rebuild.run();
			}).bounds(left + w - 60, top + 30, 20, 14).build());
			add.accept(Button.builder(Component.literal(">"), b -> {
				page = Math.min(Math.max(0, (species().size() - 1) / PER_PAGE), page + 1);
				rebuild.run();
			}).bounds(left + w - 36, top + 30, 20, 14).build());
		}
	}

	/** Espèces hostiles du mod (ordre du registre). */
	static List<EntityType<?>> species() {
		List<EntityType<?>> out = new ArrayList<>();
		for (EntityType<?> t : BuiltInRegistries.ENTITY_TYPE) {
			var id = BuiltInRegistries.ENTITY_TYPE.getKey(t);
			if (id != null && id.getNamespace().equals(com.carlostm2.rpgmod.RpgMod.MOD_ID) && t.getCategory() == MobCategory.MONSTER) out.add(t);
		}
		return out;
	}

	void draw(RpgMenuScreen s, GuiGraphicsExtractor g, Font font, int left, int top, int w, int h, Player p) {
		var td = Titles.data(p);
		switch (section) {
			case 0 -> {
				int n = 0;
				for (String id : Discoveries.NAMES.keySet()) if (td.counter("decouverte_" + id) > 0) n++;
				s.panelPublic(g, left + 8, top + 48, left + w - 8, top + h - 8, "Lieux découverts — " + n + " / " + Discoveries.NAMES.size());
				int i = 0;
				for (var e : Discoveries.NAMES.entrySet()) {
					boolean ok = td.counter("decouverte_" + e.getKey()) > 0;
					int x = left + 16 + (i / 14) * 186, y = top + 66 + (i % 14) * 12;
					g.text(font, (ok ? "✔ " : "? ") + (ok ? e.getValue() : "Lieu inconnu"), x, y, ok ? 0xFF7DCEA0 : 0xFF6B6455, false);
					i++;
				}
			}
			case 1 -> {
				var all = species();
				int n = 0;
				for (var t : all) if (td.counter("chasse_" + BuiltInRegistries.ENTITY_TYPE.getKey(t).getPath()) > 0) n++;
				s.panelPublic(g, left + 8, top + 48, left + w - 8, top + h - 8, "Carnet de chasse — " + n + " / " + all.size() + " espèces");
				int from = page * PER_PAGE;
				for (int i = from; i < Math.min(all.size(), from + PER_PAGE); i++) {
					var t = all.get(i);
					int k = td.counter("chasse_" + BuiltInRegistries.ENTITY_TYPE.getKey(t).getPath());
					int j = i - from;
					int x = left + 16 + (j / 12) * 124, y = top + 66 + (j % 12) * 14;
					String name = k > 0 ? t.getDescription().getString() : "???";
					if (font.width(name) > 92) name = font.plainSubstrByWidth(name, 88) + "…";
					g.text(font, name, x, y, k > 0 ? 0xFFEDE6D6 : 0xFF6B6455, false);
					if (k > 0) g.text(font, "×" + k, x + 96, y, k >= 100 ? 0xFFF4D03F : 0xFF9A9384, false);
				}
				g.text(font, "Page " + (page + 1) + "/" + Math.max(1, (all.size() + PER_PAGE - 1) / PER_PAGE), left + w - 110, top + h - 20, 0xFF9A9384, false);
			}
			default -> {
				var cs = Weekly.current();
				s.panelPublic(g, left + 8, top + 48, left + w - 8, top + h - 8, "Défis de la semaine");
				for (int i = 0; i < cs.size(); i++) {
					var c = cs.get(i);
					int v = Weekly.progress(p, c.key());
					boolean ok = Weekly.done(p, i);
					int y = top + 68 + i * 34;
					g.text(font, (ok ? "✔ " : "• ") + c.text(), left + 18, y, ok ? 0xFF7DCEA0 : 0xFFEDE6D6, false);
					int bw = w - 60;
					g.fill(left + 18, y + 12, left + 18 + bw, y + 18, 0xFF2A241C);
					g.fill(left + 18, y + 12, left + 18 + Math.round(bw * Math.min(1f, v / (float) c.goal())), y + 18, ok ? 0xFF7DCEA0 : 0xFFD4AC0D);
					g.text(font, v + " / " + c.goal(), left + 18 + bw - 40, y + 21, 0xFF9A9384, false);
				}
				g.text(font, "Les trois faits : un coffret et le titre « Héros de la semaine ».", left + 18, top + 176, 0xFF9A9384, false);
				g.text(font, "Nouveaux défis chaque lundi. Titan des Éléments : toutes les 2 h sur son autel.", left + 18, top + 190, 0xFF9A9384, false);
			}
		}
	}
}
