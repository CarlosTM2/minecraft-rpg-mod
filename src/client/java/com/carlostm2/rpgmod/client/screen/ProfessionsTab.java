package com.carlostm2.rpgmod.client.screen;

import com.carlostm2.rpgmod.net.CraftPayload;
import com.carlostm2.rpgmod.prof.Crafting;
import com.carlostm2.rpgmod.prof.Profession;
import com.carlostm2.rpgmod.prof.ProfessionData;
import com.carlostm2.rpgmod.prof.Professions;
import com.carlostm2.rpgmod.prof.Recipe;
import com.carlostm2.rpgmod.prof.Recipes;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Onglet Métiers du menu : niveaux des 10 métiers à gauche, recettes du métier choisi à droite. */
final class ProfessionsTab {
	static Profession selected = Profession.FORGERON;
	private static final int ROW = 24, PER_PAGE = 7, PROF_ROW = 19;
	static int page = 0;

	private final List<Button> profButtons = new ArrayList<>();
	private final List<Button> craftButtons = new ArrayList<>();
	private List<Recipe> recipes = List.of();

	static ItemStack icon(Profession p) {
		return new ItemStack(switch (p) {
			case MINEUR -> Items.IRON_PICKAXE;
			case BUCHERON -> Items.IRON_AXE;
			case HERBORISTE -> Items.FERN;
			case FORGERON -> Items.ANVIL;
			case ARMURIER -> Items.SMITHING_TABLE;
			case JOAILLIER -> Items.STONECUTTER;
			case ALCHIMISTE -> Items.BREWING_STAND;
			case PECHEUR -> Items.FISHING_ROD;
			case FERMIER -> Items.IRON_HOE;
			case CUISINIER -> Items.SMOKER;
		});
	}

	void init(int left, int top, int w, Player p, Consumer<Button> add, Runnable rebuild) {
		profButtons.clear();
		craftButtons.clear();
		Profession[] all = Profession.values();
		for (int i = 0; i < all.length; i++) {
			Profession pr = all[i];
			Button b = Button.builder(Component.literal(pr.displayName), btn -> {
				selected = pr;
				page = 0;
				rebuild.run();
			}).bounds(left + 12, top + 44 + i * PROF_ROW, 124, PROF_ROW - 1).build();
			add.accept(b);
			profButtons.add(b);
		}
		List<Recipe> all2 = Recipes.visible(selected, p);
		int pages = Math.max(1, (all2.size() + PER_PAGE - 1) / PER_PAGE);
		page = Math.max(0, Math.min(page, pages - 1));
		recipes = all2.subList(page * PER_PAGE, Math.min(all2.size(), (page + 1) * PER_PAGE));
		int x = left + 146;
		if (pages > 1) {
			Button prev = Button.builder(Component.literal("◀"), btn -> {
				page--;
				rebuild.run();
			}).bounds(left + w - 8 - 50, top + 250 - 8 - 22, 20, 16).build();
			prev.active = page > 0;
			Button next = Button.builder(Component.literal("▶"), btn -> {
				page++;
				rebuild.run();
			}).bounds(left + w - 8 - 26, top + 250 - 8 - 22, 20, 16).build();
			next.active = page < pages - 1;
			add.accept(prev);
			add.accept(next);
		}
		for (int i = 0; i < recipes.size(); i++) {
			Recipe r = recipes.get(i);
			Button b = Button.builder(Component.literal("Créer"), btn -> ClientPlayNetworking.send(new CraftPayload(r.id())))
					.bounds(x + w - 146 - 8 - 46, top + 44 + i * ROW + 3, 40, 18).build();
			b.active = Professions.level(p, r.profession()) >= r.professionLevel() && Crafting.hasAll(p, r);
			add.accept(b);
			craftButtons.add(b);
		}
	}

	/** Fond : panneaux et recettes (sous les boutons « Créer »). */
	void drawBackground(RpgMenuScreen s, GuiGraphicsExtractor g, Font font, int left, int top, int w, int h, Player p, int mx, int my) {
		s.panelPublic(g, left + 8, top + 28, left + 140, top + h - 8, "Métiers");
		int x = left + 146, x2 = left + w - 8;
		s.panelPublic(g, x, top + 28, x2, top + h - 8, selected.crafting ? "Recettes — " + selected.displayName : selected.displayName);
		if (!selected.crafting) {
			int y = top + 46;
			g.textWithWordWrap(font, Component.literal("Métier de récolte : il monte en niveau en récoltant. Plus il est haut, plus "
					+ "tu trouves de matériaux rares" + (selected == Profession.PECHEUR ? " (et de beaux poissons)." : ".")), x + 6, y, x2 - x - 12, 0xFFD5D0C4);
			g.text(font, "Comment : " + selected.hint + ".", x + 6, y + 30, 0xFF7DCEA0, false);
			g.text(font, Professions.masteryText(selected, Professions.level(p, selected)), x + 6, y + 41, 0xFFC39BD3, false);
			g.text(font, "Matériaux :", x + 6, y + 58, 0xFFD4AC0D, false);
			int k = 0;
			for (com.carlostm2.rpgmod.item.Material m : com.carlostm2.rpgmod.item.Material.values()) {
				if (!m.source.toLowerCase().startsWith(switch (selected) {
					case MINEUR -> "minage";
					case BUCHERON -> "bûcheronnage";
					case PECHEUR -> "pêche";
					case FERMIER -> "récoltes";
					default -> "herboristerie";
				})) continue;
				int ix = x + 6 + (k % 6) * 36, iy = y + 72 + (k / 6) * 26;
				ItemStack st = new ItemStack(com.carlostm2.rpgmod.item.Materials.item(m));
				g.item(st, ix, iy);
				if (mx >= ix && mx < ix + 16 && my >= iy && my < iy + 16) g.setTooltipForNextFrame(font, st, mx, my);
				k++;
			}
			return;
		}
		boolean station = Crafting.nearStation(p, selected);
		g.text(font, station ? "Atelier à proximité ✔" : "Atelier requis : " + selected.hint.replaceFirst("^[^—]*— ", ""),
				x + 6, top + h - 20, station ? 0xFF7DCEA0 : 0xFFE6735C, false);
		int total = Recipes.visible(selected, p).size();
		if (total > PER_PAGE) {
			String pg = (page + 1) + "/" + ((total + PER_PAGE - 1) / PER_PAGE);
			g.text(font, pg, x2 - 56 - font.width(pg), top + h - 20, 0xFFB0A890, false);
		}
		int lvl = Professions.level(p, selected);
		for (int i = 0; i < recipes.size(); i++) {
			Recipe r = recipes.get(i);
			int y = top + 44 + i * ROW;
			g.fill(x + 3, y, x2 - 3, y + ROW - 1, i % 2 == 0 ? 0x33000000 : 0x18000000);
			ItemStack prev = r.preview().apply(p);
			g.item(prev, x + 6, y + 4);
			boolean ok = lvl >= r.professionLevel();
			g.text(font, trim(font, r.name(), 86), x + 26, y + 3, ok ? 0xFFEDE6D6 : 0xFF8C8577, false);
			g.text(font, "Métier niv. " + r.professionLevel(), x + 26, y + 13, ok ? 0xFF7F8C8D : 0xFFE6735C, false);
			if (mx >= x + 6 && mx < x + 22 && my >= y + 4 && my < y + 20) {
				g.setComponentTooltipForNextFrame(font, List.of(Component.literal(r.name()).withStyle(ChatFormatting.GOLD),
						Component.literal(r.profession() == Profession.ALCHIMISTE ? "Potion" : r.profession() == Profession.CUISINIER ? "Repas : bonus temporaires" : "Niveau et rareté tirés au hasard dans la tranche").withStyle(ChatFormatting.GRAY),
						Component.literal("Ton niveau de métier améliore les chances de rareté.").withStyle(ChatFormatting.DARK_GRAY)), mx, my);
			}
			int ix = x + 114;
			for (Recipe.Ingredient in : r.ingredients()) {
				ItemStack st = new ItemStack(in.item());
				g.item(st, ix, y + 4);
				int have = Crafting.count(p, in.item());
				String n = String.valueOf(in.count());
				g.text(font, n, ix + 17 - font.width(n), y + 13, have >= in.count() ? 0xFFFFFFFF : 0xFFFF6B5B, true);
				if (mx >= ix && mx < ix + 16 && my >= y + 4 && my < y + 20) {
					g.setComponentTooltipForNextFrame(font, List.of(st.getHoverName().copy(),
							Component.literal("Tu en as " + have + " / " + in.count()).withStyle(have >= in.count() ? ChatFormatting.GREEN : ChatFormatting.RED)), mx, my);
				}
				ix += 19;
			}
		}
	}

	/** Premier plan : la liste des métiers par-dessus ses boutons. */
	void drawForeground(GuiGraphicsExtractor g, Font font, Player p, int mx, int my) {
		ProfessionData data = Professions.get(p);
		Profession[] all = Profession.values();
		for (int i = 0; i < profButtons.size(); i++) {
			Button b = profButtons.get(i);
			Profession pr = all[i];
			int x = b.getX(), y = b.getY();
			boolean sel = pr == selected;
			int hh = PROF_ROW - 1;
			g.fill(x, y, x + 124, y + hh, sel ? 0xFF3D3420 : 0xFF221D16);
			g.outline(x, y, 124, hh, sel ? 0xFFD4AC0D : b.isHovered() ? 0xFF8C7A50 : 0xFF4A4438);
			g.item(icon(pr), x + 3, y + 1);
			int lvl = data.level(pr);
			g.text(font, pr.displayName, x + 22, y + 2, pr.crafting ? 0xFFEDE6D6 : 0xFFB8D8A8, false);
			String lv = "Niv. " + lvl;
			g.text(font, lv, x + 120 - font.width(lv), y + 2, 0xFFF7DC6F, false);
			float ratio = lvl >= Profession.MAX_LEVEL ? 1f : data.progress(pr) / (float) Profession.xpToNext(lvl);
			g.fill(x + 22, y + 12, x + 120, y + 15, 0xFF101010);
			g.fill(x + 22, y + 12, x + 22 + Math.round(98 * ratio), y + 15, pr.crafting ? 0xFFD4AC0D : 0xFF58D68D);
			if (b.isHovered()) {
				g.setComponentTooltipForNextFrame(font, List.of(Component.literal(pr.displayName + " — niveau " + lvl).withStyle(ChatFormatting.GOLD),
						Component.literal(pr.hint).withStyle(ChatFormatting.GRAY),
						Component.literal(Professions.masteryText(pr, lvl)).withStyle(ChatFormatting.LIGHT_PURPLE),
						Component.literal("Commandes du jour : accroupi + clic droit sur un villageois de ce métier").withStyle(ChatFormatting.YELLOW),
						Component.literal(data.progress(pr) + " / " + Profession.xpToNext(lvl) + " XP").withStyle(ChatFormatting.DARK_GRAY)), mx, my);
			}
		}
	}

	private static String trim(Font font, String s, int w) {
		if (font.width(s) <= w) return s;
		while (s.length() > 1 && font.width(s + "…") > w) s = s.substring(0, s.length() - 1);
		return s + "…";
	}
}
