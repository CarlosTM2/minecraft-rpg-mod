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
public final class CarnetTab {
	private static int section, page;

	/** Ouvre directement une section (0 Lieux, 1 Chasse, 2 Semaine, 3 Guide, 4 Mondes). */
	public static void showSection(int s) {
		section = s;
		page = 0;
	}
	private static final int PER_PAGE = 36;

	void init(int left, int top, int w, Consumer<Button> add, Runnable rebuild) {
		String[] names = {"Lieux", "Chasse", "Semaine", "Guide", "Mondes"};
		for (int i = 0; i < names.length; i++) {
			final int k = i;
			add.accept(Button.builder(Component.literal(names[i]), b -> {
				section = k;
				page = 0;
				rebuild.run();
			}).bounds(left + 12 + i * 64, top + 30, 60, 14).build());
		}
		if (section == 1 || section == 3) {
			add.accept(Button.builder(Component.literal("<"), b -> {
				page = Math.max(0, page - 1);
				rebuild.run();
			}).bounds(left + w - 60, top + 30, 20, 14).build());
			add.accept(Button.builder(Component.literal(">"), b -> {
				int max = section == 3 ? GUIDE.length - 1 : Math.max(0, (species().size() - 1) / PER_PAGE);
				page = Math.min(max, page + 1);
				rebuild.run();
			}).bounds(left + w - 36, top + 30, 20, 14).build());
		}
	}

	/** Guide du joueur : une page par système (titre, lignes). */
	static final String[][] GUIDE = {
			{"Éléments (l'essentiel)", "1. Au niveau 50, tu choisis UN élément (menu Personnage, en bas à droite).",
					"2. C'est ta spécialité : tous tes sorts frappent avec, et font +15 % de dégâts.",
					"3. Le cycle : Feu > Vent > Terre > Foudre > Eau > Feu. Lumière et Ombre se battent.",
					"   Frapper un monstre que ton élément bat : +25 % (« FAIBLE ! »).",
					"   Frapper un monstre qui bat ton élément : -20 % (« résiste »).",
					"4. L'icône à côté du nom d'un monstre montre son élément (▲ bon choix, ▼ mauvais).",
					"5. Chaque élément a SA stat, comme sur Dofus : Terre = Force, Feu = Intelligence,",
					"   Eau = Chance, Vent et Foudre = Agilité, Lumière = Sagesse, Ombre = Vitalité.",
					"   Tous tes dégâts (sorts et arme) : +1 % par point. Équipement du même élément renforcé.",
					"6. Niveau 150 : 2e emplacement, facultatif. Un 2e élément (+8 %) OU",
					"   un élément caché (Temps, Espace) gagné sur un Gardien. Pris ? Tu reçois sa rune.",
					"   Pierre de réharmonisation accroupi : vide le 2e emplacement (la rune revient)."},
			{"Équipement élémentaire", "Les objets peuvent avoir des lignes « dégâts X » et « résistance X ».",
					"Une arme à ligne élémentaire ajoute cet élément à tes coups d'arme.",
					"Certaines lignes ont un malus (en rouge) en échange d'un bonus plus fort :",
					"la rune de purification les efface (Forgemagie).",
					"Panoplies élémentaires (niv. 150) : 4 pièces = gros bonus dans un élément."},
			{"Résistances", "Chaque élément a sa résistance (chiffre sous son icône).", "Ton élément : +15 % contre lui-même, -10 % contre celui qui le bat.",
					"Donjons élémentaires : leurs créatures résistent à leur élément", "(+40 %) et craignent celui qui le bat (-30 %).",
					"L'élément du donjon est écrit sur sa clé."},
			{"Talents", "1 point tous les 15 niveaux (onglet Talents).", "Maîtrise et Célérité visent un sort précis de ta classe.",
					"Économie, Harmonie (+dégâts élémentaires), Polyvalence et Ultime touchent tous tes sorts.", "La clé de voûte (dernière ligne) demande 6 points dépensés :",
					"c'est l'effet propre à ta classe.", "Réinitialisation gratuite à tout moment."},
			{"Fin de jeu", "Titan des Éléments : toutes les 2 h sur son autel (annoncé 5 min avant).",
					"Fais au moins 3 % de ses dégâts pour ta part de butin.", "Raid du Sanctuaire : sors des cercles, et perce les boucliers",
					"avec l'élément qui bat celui du boss (il change toutes les 12 s).", "Panoplies élémentaires (niv. 150) : 4 pièces = gros bonus",
					"dans un élément, malus contre celui qui le bat.", "Défis de la semaine : onglet Carnet, section Semaine."},
			{"Villes et social", "Clic droit sur un habitant de parcelle (★ dans son nom) :",
					"avec les ressources, il améliore son bâtiment ; sinon il te", "donne la production du jour. Accroupi : le détail.",
					"Guildes : /rpg guilde creer <nom>, banque commune, +5 à +10 % d'XP", "quand un membre est proche. /rpg g pour parler à ta guilde.",
					"Hôtel des ventes : /rpg hdv vendre <prix> (objet en main),", "puis onglet Ventes pour acheter."}};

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
			case 4 -> {
				int lvl = com.carlostm2.rpgmod.rpg.RpgAttachments.get(p).level();
				s.panelPublic(g, left + 8, top + 48, left + w - 8, top + h - 8, "Atlas des mondes — ta progression jusqu'au niveau 200");
				String[][] W = {
						{"1", "Monde et royaumes", "1-58", "Partout", "Seigneurs de zone, Titan des Éléments"},
						{"58", "Archipel céleste", "58-82", "Boussole céleste (marchand)", "Le Seigneur des tempêtes"},
						{"90", "Abysses", "90-100", "Après la Tour", "Le Dévoreur des Abysses"},
						{"100", "Plan élémentaire", "100-150", "Orbe élémentaire (120 000)", "Avatar élémentaire"},
						{"150", "Royaume des Ombres", "150-185", "Clé du crépuscule (quête Seuil 2)", "Roi des Ombres"},
						{"185", "Abysses profondes", "185-200", "Sceau des profondeurs (quête Seuil 4)", "L'Engloutisseur"}};
				int y = top + 64;
				for (String[] z : W) {
					boolean open = lvl >= Integer.parseInt(z[0]);
					int c = open ? 0xFFEDE6D6 : 0xFF6B6455;
					g.text(font, (open ? "◆ " : "◇ ") + z[1], left + 18, y, open ? 0xFFF4D03F : 0xFF6B6455, false);
					g.text(font, "niv. " + z[2], left + 170, y, c, false);
					g.text(font, "Boss : " + z[4], left + 230, y, c, false);
					g.text(font, "Entrée : " + z[3], left + 30, y + 11, open ? 0xFF9A9384 : 0xFF6B6455, false);
					y += 25;
				}
				g.text(font, "Quêtes « Les Seuils » (dès le niveau 104) : chaque boss vaincu donne la clé du monde suivant.",
						left + 18, top + h - 22, 0xFF9A9384, false);
			}
			case 3 -> {
				String[] pg = GUIDE[Math.min(page, GUIDE.length - 1)];
				s.panelPublic(g, left + 8, top + 48, left + w - 8, top + h - 8, "Guide — " + pg[0] + " (" + (page + 1) + "/" + GUIDE.length + ")");
				int gap = Math.min(15, (h - 76) / pg.length);
				for (int i = 1; i < pg.length; i++) g.text(font, pg[i], left + 18, top + 56 + i * gap, 0xFFEDE6D6, false);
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
