package com.carlostm2.rpgmod.item;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.carlostm2.rpgmod.rpg.Element;
import com.carlostm2.rpgmod.rpg.ElementStats;
import com.carlostm2.rpgmod.rpg.Stat;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

/**
 * Armes uniques, hors panoplie : une par palier, du niveau 8 au niveau 200, toutes classes. Elles ont les dégâts d'une
 * arme de leur niveau et de leur rareté, plus des lignes fixes (stat principale, élément) et une phrase d'histoire.
 * Lâchées rarement par les monstres de leur niveau, et une chance sur huit dans le coffre de fin de donjon.
 */
public final class UniqueWeapons {
	public record U(String id, String name, WeaponKind kind, ItemRarity rarity, int level, Map<String, Integer> bonus, String lore) {
	}

	private static final List<U> ALL = new ArrayList<>();

	private UniqueWeapons() {
	}

	private static void u(String id, String name, WeaponKind k, ItemRarity r, int level, String lore, Object... kv) {
		Map<String, Integer> m = new LinkedHashMap<>();
		for (int i = 0; i + 1 < kv.length; i += 2)
			m.put(kv[i] instanceof Stat s ? s.name() : ElementStats.dmgKey((Element) kv[i]), (Integer) kv[i + 1]);
		ALL.add(new U(id, name, k, r, level, m, lore));
	}

	static {
		ItemRarity C = ItemRarity.COMMUN, R = ItemRarity.RARE, E = ItemRarity.EPIQUE, L = ItemRarity.LEGENDAIRE, M = ItemRarity.MYTHIQUE;
		u("crocs_du_loup", "Crocs du loup gris", WeaponKind.DAGUES, R, 8, "Deux crocs, une seule morsure.", Stat.AGILITE, 4, Element.VENT, 8);
		u("serpe_du_jardinier", "Serpe du jardinier fou", WeaponKind.FAUX, R, 15, "Il taillait les haies. Puis il a taillé autre chose.", Stat.FORCE, 5, Element.TERRE, 9);
		u("baguette_d_apprenti", "Baguette de l'apprenti distrait", WeaponKind.BATON_MAGE, R, 20, "Elle a déjà transformé trois chats en théière.", Stat.INTELLIGENCE, 6, Element.FEU, 10);
		u("arc_du_braconnier", "Arc du braconnier", WeaponKind.ARC, E, 27, "Jamais vu, jamais pris.", Stat.AGILITE, 7, Stat.CHANCE, 4);
		u("marteau_de_la_forge", "Marteau de la forge ardente", WeaponKind.MARTEAU, E, 35, "Encore chaud des mille épées qu'il a battues.", Stat.FORCE, 8, Element.FEU, 12);
		u("grimoire_des_marees", "Grimoire des marées", WeaponKind.GRIMOIRE, E, 42, "Ses pages sont toujours mouillées.", Stat.SAGESSE, 8, Element.EAU, 13);
		u("lance_du_dernier_garde", "Lance du dernier garde", WeaponKind.LANCE, E, 50, "Il a tenu le pont seul. Le pont a tenu aussi.", Stat.VITALITE, 7, Stat.FORCE, 6);
		u("katana_de_la_brume", "Katana de la brume", WeaponKind.KATANA, L, 60, "On ne voit la lame qu'après la coupe.", Stat.AGILITE, 11, Element.VENT, 16);
		u("orbe_des_ames_perdues", "Orbe des âmes perdues", WeaponKind.ORBE, L, 70, "Chaque âme qu'il garde murmure un conseil.", Stat.INTELLIGENCE, 12, Element.OMBRE, 17);
		u("pistolet_du_capitaine", "Pistolet du capitaine Rouille", WeaponKind.PISTOLET, L, 80, "Il ne rate jamais. Il s'enraye souvent.", Stat.CHANCE, 12, Element.FOUDRE, 18);
		u("claymore_du_roi_dechu", "Claymore du roi déchu", WeaponKind.CLAYMORE, L, 92, "Trop lourde pour un roi. Parfaite pour un héros.", Stat.FORCE, 14, Stat.VITALITE, 8);
		u("rapiere_d_argent_vif", "Rapière d'argent vif", WeaponKind.RAPIERE, L, 105, "Plus rapide que la pensée de celui qui la tient.", Stat.AGILITE, 16, Element.LUMIERE, 20);
		u("sceptre_des_quatre_vents", "Sceptre des quatre vents", WeaponKind.SCEPTRE, L, 120, "Il ne montre jamais le nord.", Stat.INTELLIGENCE, 17, Element.VENT, 22);
		u("trident_des_abysses", "Trident des abysses", WeaponKind.TRIDENT, L, 135, "Il réclame la mer, même dans le désert.", Stat.FORCE, 17, Element.EAU, 23);
		u("faux_du_crepuscule", "Faux du crépuscule", WeaponKind.FAUX, M, 150, "Elle ne fauche que ce qui devait tomber.", Stat.FORCE, 20, Element.OMBRE, 26);
		u("hallebarde_de_l_aube", "Hallebarde de l'aube", WeaponKind.HALLEBARDE, M, 165, "Sa pointe se lève avec le soleil.", Stat.VITALITE, 16, Stat.FORCE, 14, Element.LUMIERE, 22);
		u("arc_du_ciel_fendu", "Arc du ciel fendu", WeaponKind.ARC, M, 180, "La flèche part. Le ciel se referme derrière elle.", Stat.AGILITE, 24, Element.FOUDRE, 28);
		// v2 : armes uniques de toutes raretés, du niveau 3 au niveau 197.
		u("baton_de_berger", "Bâton du berger", WeaponKind.BATON_COMBAT, C, 3, "Il a chassé plus de loups que de moutons.", Stat.VITALITE, 3, Stat.SAGESSE, 1);
		u("epee_de_bois_flotte", "Épée de bois flotté", WeaponKind.EPEE, C, 5, "Trouvée sur la plage. Elle a fait ses preuves.", Stat.FORCE, 3, Stat.CHANCE, 1);
		u("arbalete_du_guetteur", "Arbalète du guetteur", WeaponKind.ARBALETE, C, 12, "Elle n'a jamais quitté la tour. Jusqu'à toi.", Stat.AGILITE, 3, Stat.VITALITE, 2);
		u("gantelets_du_lutteur", "Gantelets du lutteur de foire", WeaponKind.GANTELETS, R, 18, "Invaincu trois saisons. La quatrième, il a pris sa retraite.", Stat.FORCE, 5, Stat.AGILITE, 3, Element.TERRE, 8);
		u("cle_marteau_du_bricoleur", "Clé-marteau du bricoleur", WeaponKind.CLE_MARTEAU, C, 22, "Elle répare tout. Surtout ce qu'elle a cassé.", Stat.INTELLIGENCE, 4, Stat.CHANCE, 2);
		u("totem_du_chaman_des_steppes", "Totem du chaman des steppes", WeaponKind.TOTEM, R, 31, "Les esprits répondent. Parfois trop.", Stat.SAGESSE, 7, Stat.INTELLIGENCE, 4, Element.VENT, 9);
		u("cimeterre_des_dunes", "Cimeterre des dunes", WeaponKind.CIMETERRE, R, 38, "Sa lame chante quand le vent tourne.", Stat.AGILITE, 7, Stat.FORCE, 4, Element.FEU, 9);
		u("fleau_du_moine_errant", "Fléau du moine errant", WeaponKind.FLEAU, E, 46, "Une prière à chaque tour de chaîne.", Stat.VITALITE, 10, Stat.SAGESSE, 6, Element.LUMIERE, 13);
		u("kusarigama_de_l_ombre", "Kusarigama de l'ombre", WeaponKind.KUSARIGAMA, E, 57, "La chaîne arrive avant le bruit.", Stat.AGILITE, 12, Stat.CHANCE, 7, Element.OMBRE, 14);
		u("masse_du_juge", "Masse du juge de pierre", WeaponKind.MASSE, R, 64, "Le verdict tombe toujours une fois.", Stat.FORCE, 10, Stat.VITALITE, 6, Element.TERRE, 12);
		u("bouclier_du_rempart", "Bouclier du dernier rempart", WeaponKind.BOUCLIER, E, 74, "Il porte encore les marques de cent sièges.", Stat.VITALITE, 14, Stat.FORCE, 8, Element.TERRE, 15);
		u("hache_du_bucheron_geant", "Hache du bûcheron géant", WeaponKind.HACHE, R, 86, "Elle a abattu un arbre qui parlait.", Stat.FORCE, 13, Stat.CHANCE, 7, Element.TERRE, 13);
		u("dagues_du_voleur_de_lune", "Dagues du voleur de lune", WeaponKind.DAGUES, E, 98, "Il a volé la lune. Elle l'a laissé faire.", Stat.AGILITE, 18, Stat.CHANCE, 10, Element.LUMIERE, 18);
		u("baton_du_mage_des_iles", "Bâton du mage des îles", WeaponKind.BATON_MAGE, E, 112, "Il flotte un peu au-dessus de la main.", Stat.INTELLIGENCE, 20, Stat.SAGESSE, 11, Element.VENT, 19);
		u("katana_de_cendre", "Katana de cendre", WeaponKind.KATANA, R, 126, "Une lame grise, un tranchant rouge.", Stat.AGILITE, 17, Stat.FORCE, 10, Element.FEU, 16);
		u("pistolet_des_ombres", "Pistolet du contrebandier des Ombres", WeaponKind.PISTOLET, E, 142, "Il tire dans le noir, et il touche.", Stat.CHANCE, 24, Stat.AGILITE, 13, Element.OMBRE, 22);
		u("grimoire_des_ames", "Grimoire des âmes chuchotantes", WeaponKind.GRIMOIRE, L, 158, "Chaque page est une voix.", Stat.SAGESSE, 31, Stat.INTELLIGENCE, 18, Element.OMBRE, 29);
		u("orbe_de_givre_eternel", "Orbe de givre éternel", WeaponKind.ORBE, E, 170, "Il gèle le temps autour de lui.", Stat.INTELLIGENCE, 28, Stat.VITALITE, 16, Element.EAU, 25);
		u("marteau_de_l_abime", "Marteau de l'abîme", WeaponKind.MARTEAU, L, 184, "Chaque coup résonne jusqu'au fond du monde.", Stat.FORCE, 36, Stat.VITALITE, 20, Element.TERRE, 32);
		u("lance_de_l_aube_eternelle", "Lance de l'aube éternelle", WeaponKind.LANCE, M, 192, "Sa pointe est le premier rayon du jour.", Stat.FORCE, 45, Stat.SAGESSE, 25, Element.LUMIERE, 39);
		u("sceptre_du_seuil", "Sceptre du dernier Seuil", WeaponKind.SCEPTRE, M, 197, "Il ouvre ce qui devrait rester fermé.", Stat.INTELLIGENCE, 46, Stat.CHANCE, 26, Element.FOUDRE, 40);
		u("lame_des_mondes", "Lame des Mondes", WeaponKind.EPEE, M, 200, "Forgée au-delà du dernier Seuil, dans le métal de trois mondes.",
				Stat.FORCE, 24, Stat.AGILITE, 16, Element.FEU, 18, Element.OMBRE, 18);
	}

	public static List<U> all() {
		return List.copyOf(ALL);
	}

	public static U byId(String id) {
		for (U u : ALL) if (u.id().equals(id)) return u;
		return null;
	}

	public static ItemStack create(U u, RandomSource r) {
		ItemStack st = RpgItems.create(u.kind(), u.level(), u.rarity(), r);
		RpgItemData d = st.get(RpgItems.DATA);
		Map<String, Integer> aff = new java.util.HashMap<>(d == null ? Map.of() : d.affixes());
		u.bonus().forEach((k, v) -> aff.merge(k, v, Integer::sum));
		st.set(RpgItems.DATA, new RpgItemData(u.rarity().name(), u.level(), aff));
		st.set(DataComponents.CUSTOM_NAME, Component.literal(u.name()).withStyle(s -> s.withColor(u.rarity().color).withItalic(false).withBold(true)));
		st.set(DataComponents.LORE, new ItemLore(List.of(
				Component.literal("Arme unique · " + u.kind().displayName).withStyle(s -> s.withColor(u.rarity().color).withItalic(false)),
				Component.literal(u.lore()).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC))));
		st.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		return st;
	}

	/** Arme unique proche de ce niveau (−15 / +3), ou vide. */
	public static ItemStack random(int level, RandomSource r) {
		List<U> ok = new ArrayList<>();
		for (U u : ALL) if (u.level() <= level + 3 && u.level() >= level - 15) ok.add(u);
		return ok.isEmpty() ? ItemStack.EMPTY : create(ok.get(r.nextInt(ok.size())), r);
	}
}
