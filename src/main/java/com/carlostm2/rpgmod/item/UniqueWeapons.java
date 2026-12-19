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
		ItemRarity R = ItemRarity.RARE, E = ItemRarity.EPIQUE, L = ItemRarity.LEGENDAIRE, M = ItemRarity.MYTHIQUE;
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
