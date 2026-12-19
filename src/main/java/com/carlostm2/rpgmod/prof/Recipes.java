package com.carlostm2.rpgmod.prof;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.item.ArmorSet;
import com.carlostm2.rpgmod.item.Equipment;
import com.carlostm2.rpgmod.item.ItemRarity;
import com.carlostm2.rpgmod.item.Loot;
import com.carlostm2.rpgmod.item.Material;
import com.carlostm2.rpgmod.item.MealItem;
import com.carlostm2.rpgmod.item.Materials;
import com.carlostm2.rpgmod.item.RpgItems;
import com.carlostm2.rpgmod.item.RpgPotionItem;
import com.carlostm2.rpgmod.item.WeaponKind;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.rpg.RpgClass;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Toutes les recettes des 4 métiers d'artisanat, par palier de niveau (de 1 à 193, un palier par matériau d'arme). */
public final class Recipes {
	public static final int[] TIERS = {1, 14, 29, 43, 58, 76, 89, 112, 131, 153, 174, 193};
	private static final Map<String, Recipe> ALL = new LinkedHashMap<>();
	private static final java.util.Map<String, RpgClass> CLASS_RECIPES = new java.util.HashMap<>();
	public static final List<Item> POTIONS = new ArrayList<>();

	private Recipes() {
	}

	/** Matériaux de chaque palier : métal, matériau A, matériau B, catalyseur. */
	private static Object[] tier(int i) {
		return switch (i) {
			case 0 -> new Object[]{Items.IRON_INGOT, Material.CHAIR_PUTRIDE, Material.SOIE_TISSEUSE, Material.BOIS_ANCIEN};
			case 1 -> new Object[]{Items.IRON_INGOT, Material.INSIGNE_DE_BRIGAND, Material.SPORE_EXPLOSIVE, Material.MINERAI_DE_MITHRIL};
			case 2 -> new Object[]{Items.GOLD_INGOT, Material.PLUME_SYLVESTRE, Material.GLANDE_VENIMEUSE, Material.SEVE_DOREE};
			case 3 -> new Object[]{Items.DIAMOND, Material.CROC_DE_RODEUR, Material.ECORCE_ANCIENNE, Material.ECLAT_D_OBSIDIENNE};
			case 4 -> new Object[]{Items.DIAMOND, Material.BANDELETTES, Material.ESSENCE_DE_GIVRE, Material.ECLAT_RUNIQUE};
			case 5 -> new Object[]{Items.NETHERITE_SCRAP, Material.FOURRURE_DE_YETI, Material.PLUME_CELESTE, Material.GEMME_BRUTE};
			case 6 -> new Object[]{Items.NETHERITE_INGOT, Material.CORNE_DE_YETI, Material.FRAGMENT_ABYSSAL, Material.CRISTAL_DRACONIQUE};
			case 7 -> new Object[]{Items.NETHERITE_INGOT, Material.FRAGMENT_ABYSSAL, Material.ECLAT_PRIMORDIAL, Material.CRISTAL_DRACONIQUE};
			case 8 -> new Object[]{Items.NETHERITE_INGOT, Material.ECLAT_PRIMORDIAL, Material.POUSSIERE_D_ETOILE, Material.CRISTAL_ELEMENTAIRE};
			case 9 -> new Object[]{Items.NETHERITE_INGOT, Material.POUSSIERE_D_ETOILE, Material.SABLE_DU_TEMPS, Material.CRISTAL_ELEMENTAIRE};
			case 10 -> new Object[]{Items.NETHERITE_INGOT, Material.SABLE_DU_TEMPS, Material.CENDRE_D_ECLIPSE, Material.ETOILE_DU_NEANT};
			default -> new Object[]{Items.NETHERITE_INGOT, Material.CENDRE_D_ECLIPSE, Material.LARME_DIVINE, Material.ETOILE_DU_NEANT};
		};
	}

	private static Recipe.Ingredient ing(Object o, int n) {
		return new Recipe.Ingredient(o instanceof Material m ? Materials.item(m) : (Item) o, n);
	}

	private static void add(Recipe r) {
		// Métiers sur 200 : les seuils de recette (pensés sur 100) sont doublés.
		r = new Recipe(r.id(), r.profession(), r.name(), r.itemLevel(), r.professionLevel() <= 1 ? 1 : Math.min(Profession.MAX_LEVEL, r.professionLevel() * 2),
				r.ingredients(), r.preview(), r.result());
		ALL.put(r.id(), r);
	}

	public static List<Recipe> of(Profession p) {
		List<Recipe> out = new ArrayList<>();
		for (Recipe r : ALL.values()) if (r.profession() == p) out.add(r);
		return out;
	}

	public static Recipe get(String id) {
		return ALL.get(id);
	}

	/** Arme principale de la classe du joueur. */
	public static WeaponKind classWeapon(Player p) {
		RpgClass c = RpgAttachments.get(p).clazz().orElse(RpgClass.GUERRIER);
		WeaponKind k = RpgItems.kindOf(RpgItems.starter(c)[0]);
		return k == null ? WeaponKind.EPEE : k;
	}

	static ItemRarity roll(net.minecraft.util.RandomSource r, int level, Player p, Profession prof) {
		return Loot.rollRarity(r, level, Professions.level100(p, prof) * 4.0);
	}

	private static ArmorSet setFor(int level, net.minecraft.util.RandomSource r) {
		return Loot.randomSet(level, r, s -> !s.armorPieces().isEmpty());
	}

	private static ArmorSet previewSet(int level) {
		ArmorSet best = ArmorSet.VAGABOND;
		for (ArmorSet s : ArmorSet.values()) if (s.minLevel <= level && s.minLevel >= best.minLevel) best = s;
		return best == ArmorSet.VAGABOND && level >= 15 ? ArmorSet.CHEVALIER : best;
	}

	/** Niveau tiré dans la tranche du palier (on peut tout avoir : 17, 23, 41…). */
	static int band(net.minecraft.util.RandomSource r, int min, int max) {
		return min + r.nextInt(max - min + 1);
	}

	static void init() {
		for (int i = 0; i < TIERS.length; i++) {
			int L = TIERS[i];
			int ti = i;
			int maxL = i + 1 < TIERS.length ? TIERS[i + 1] - 1 : com.carlostm2.rpgmod.rpg.Progression.MAX_LEVEL;
			int prof = Math.min(100, Math.max(1, L / 2));
			Object[] t = tier(i);
			add(new Recipe("forge_" + L, Profession.FORGERON, "Arme niv. " + L + "-" + maxL, L, prof,
					List.of(ing(t[0], 3), ing(t[1], 4), ing(t[3], 1)),
					p -> RpgItems.create(classWeapon(p), L, ItemRarity.COMMUN, null),
					(p, r) -> { int lv = band(r, L, maxL); ItemStack w = RpgItems.create(classWeapon(p), lv, roll(r, lv, p, Profession.FORGERON), r);
						if (r.nextFloat() < 0.25f) Equipment.makeSetPiece(w, Loot.randomSet(lv, r, ArmorSet::hasWeapon), classWeapon(p).displayName);
						return w; }));
			add(new Recipe("armure_" + L, Profession.ARMURIER, "Armure niv. " + L + "-" + maxL, L, prof,
					List.of(ing(t[0], 4), ing(t[1], 2), ing(t[2], 3)),
					p -> new ItemStack(Equipment.armor(previewSet(L), 1)),
					(p, r) -> {
						int lv = band(r, L, maxL);
						ArmorSet set = setFor(lv, r);
						List<Integer> pcs = set.armorPieces();
						return Equipment.createArmor(set, pcs.get(r.nextInt(pcs.size())), lv, roll(r, lv, p, Profession.ARMURIER), r); }));
			add(new Recipe("bijou_" + L, Profession.JOAILLIER, "Bijou niv. " + L + "-" + maxL, L, prof,
					List.of(ing(Items.GOLD_INGOT, 2), ing(t[2], 2), ing(t[3], 1)),
					p -> new ItemStack(Equipment.allJewels().get(ti * 2 % Equipment.allJewels().size())),
					(p, r) -> {
						List<Item> jewels = Equipment.allJewels();
						int lv = band(r, L, maxL);
						if (r.nextFloat() < 0.35f) return Equipment.createSetJewel(Loot.randomSet(lv, r, s -> s.jewelCount() > 0), r.nextInt(4), lv, roll(r, lv, p, Profession.JOAILLIER), r);
						return Equipment.createJewel(jewels.get(r.nextInt(jewels.size())), lv, roll(r, lv, p, Profession.JOAILLIER), r);
					}));
		}
		potion("potion_soin_mineure", "Potion de soin mineure", RpgPotionItem.Kind.SOIN, 0.25f, "Rend 25 % des PV max", 1, 1, 2,
				List.of(ing(Items.GLASS_BOTTLE, 1), ing(Material.HERBE_MEDICINALE, 3)));
		potion("potion_mana_mineure", "Potion de mana mineure", RpgPotionItem.Kind.MANA, 0.3f, "Rend 30 % du mana max", 1, 1, 2,
				List.of(ing(Items.GLASS_BOTTLE, 1), ing(Material.CHAMPIGNON_LUMINEUX, 1), ing(Material.HERBE_MEDICINALE, 1)));
		potion("elixir_de_force", "Élixir de force", RpgPotionItem.Kind.FORCE, 0.2f, "+20 % de dégâts pendant 3 minutes", 19, 9, 1,
				List.of(ing(Items.GLASS_BOTTLE, 1), ing(Material.LAME_EBRECHEE, 1), ing(Material.SPORE_EXPLOSIVE, 2), ing(Material.HERBE_MEDICINALE, 2)));
		potion("elixir_de_vitesse", "Élixir de vitesse", RpgPotionItem.Kind.VITESSE, 1f, "+40 % de vitesse pendant 3 minutes", 21, 10, 1,
				List.of(ing(Items.GLASS_BOTTLE, 1), ing(Material.PLUME_SYLVESTRE, 2), ing(Material.HERBE_MEDICINALE, 2)));
		potion("potion_soin", "Potion de soin", RpgPotionItem.Kind.SOIN, 0.4f, "Rend 40 % des PV max", 32, 16, 2,
				List.of(ing(Items.GLASS_BOTTLE, 1), ing(Material.HERBE_MEDICINALE, 4), ing(Material.FLEUR_DE_LUNE, 1)));
		potion("potion_mana", "Potion de mana", RpgPotionItem.Kind.MANA, 0.5f, "Rend 50 % du mana max", 31, 15, 2,
				List.of(ing(Items.GLASS_BOTTLE, 1), ing(Material.CHAMPIGNON_LUMINEUX, 2), ing(Material.FLEUR_DE_LUNE, 1)));
		potion("potion_soin_majeure", "Potion de soin majeure", RpgPotionItem.Kind.SOIN, 0.6f, "Rend 60 % des PV max", 61, 30, 2,
				List.of(ing(Items.GLASS_BOTTLE, 1), ing(Material.HERBE_MEDICINALE, 6), ing(Material.FLEUR_DE_LUNE, 2), ing(Material.COEUR_DE_GOULE, 1)));
		potion("potion_mana_majeure", "Potion de mana majeure", RpgPotionItem.Kind.MANA, 0.8f, "Rend 80 % du mana max", 59, 29, 2,
				List.of(ing(Items.GLASS_BOTTLE, 1), ing(Material.CHAMPIGNON_LUMINEUX, 4), ing(Material.FLEUR_DE_LUNE, 2), ing(Material.ESSENCE_DE_GIVRE, 1)));
		potion("potion_regeneration", "Potion de régénération", RpgPotionItem.Kind.REGEN, 1f, "Régénération II pendant 30 secondes", 24, 12, 2,
				List.of(ing(Items.GLASS_BOTTLE, 1), ing(Material.GELEE_TOXIQUE, 2), ing(Material.HERBE_MEDICINALE, 3)));
		potion("elixir_de_chance", "Élixir de chance", RpgPotionItem.Kind.CHANCE, 1f, "Plus de butin pendant 5 minutes", 36, 18, 1,
				List.of(ing(Items.GLASS_BOTTLE, 1), ing(Material.MANDRAGORE, 1), ing(Material.FIOLE_TROUBLE, 2), ing(Material.FLEUR_DE_LUNE, 1)));
		potion("elixir_de_protection", "Élixir de protection", RpgPotionItem.Kind.PROTECTION, 0f, "-20 % de dégâts subis pendant 3 minutes", 46, 23, 1,
				List.of(ing(Items.GLASS_BOTTLE, 1), ing(Material.ACIER_MAUDIT, 1), ing(Material.ECORCE_ANCIENNE, 1), ing(Material.HERBE_MEDICINALE, 2)));
		potion("potion_soin_supreme", "Potion de soin suprême", RpgPotionItem.Kind.SOIN, 0.9f, "Rend 90 % des PV max", 86, 43, 2,
				List.of(ing(Items.GLASS_BOTTLE, 1), ing(Material.COEUR_DE_BRAISE, 1), ing(Material.FLEUR_DE_LUNE, 3), ing(Material.HERBE_MEDICINALE, 6)));
		potion("potion_mana_supreme", "Potion de mana suprême", RpgPotionItem.Kind.MANA, 1f, "Rend tout le mana", 84, 42, 2,
				List.of(ing(Items.GLASS_BOTTLE, 1), ing(Material.OEIL_DU_NEANT, 1), ing(Material.CHAMPIGNON_LUMINEUX, 4)));
		meals();
		metals();
		setForges();
		mealsV3();
		masterForges();
		runes();
		potionsV3();
		primordialTools();
		// Rune de purification : retire les malus élémentaires (Forgemagie).
		add(new Recipe("rune_de_purification", Profession.JOAILLIER, "Rune de purification", 60, 40,
				List.of(ing(Material.RUNE_DE_FORGEMAGIE, 3), ing(Material.CRISTAL_ELEMENTAIRE, 1)),
				p -> new ItemStack(com.carlostm2.rpgmod.item.Materials.item(Material.RUNE_DE_PURIFICATION)),
				(p, r) -> new ItemStack(com.carlostm2.rpgmod.item.Materials.item(Material.RUNE_DE_PURIFICATION))));
		// Lanterne de mineur : plan débloqué par la première victoire dans la Mine abandonnée.
		add(new Recipe("lanterne_de_mineur", Profession.FORGERON, "Lanterne de mineur (x2) — plan de la Mine", 1, 1,
				List.of(ing(Items.IRON_INGOT, 1), ing(Items.TORCH, 1), ing(Items.COAL, 2)),
				p -> new ItemStack(com.carlostm2.rpgmod.world.RpgBlocks.LANTERNE), (p, r) -> new ItemStack(com.carlostm2.rpgmod.world.RpgBlocks.LANTERNE, 2)));
	}

	// ------------------------------------------------------------------ métaux rares (nouveaux gisements + ingrédients de monstres)

	private static ItemRarity atLeast(ItemRarity r, ItemRarity min) {
		return r.ordinal() < min.ordinal() ? min : r;
	}

	private static Item log(String id) {
		for (var w : com.carlostm2.rpgmod.world.RpgBlocks.WOOD_LIST) if (w.id().equals(id)) return w.log().asItem();
		return Items.OAK_LOG;
	}

	private static void metal(String id, String metal, int L, int maxL, ItemRarity min, List<Recipe.Ingredient> forge, List<Recipe.Ingredient> armor,
							  List<Recipe.Ingredient> jewel) {
		int prof = L / 2 + 5;
		String range = " (niv. " + L + "-" + maxL + ")";
		add(new Recipe("forge_" + id, Profession.FORGERON, "Arme en " + metal + range, L, prof, forge,
				p -> RpgItems.create(classWeapon(p), L, min, null),
				(p, r) -> { int lv = band(r, L, maxL); ItemStack w = RpgItems.create(classWeapon(p), lv, atLeast(roll(r, lv, p, Profession.FORGERON), min), r);
					if (r.nextFloat() < 0.35f) Equipment.makeSetPiece(w, Loot.randomSet(lv, r, ArmorSet::hasWeapon), classWeapon(p).displayName);
					return w; }));
		add(new Recipe("armure_" + id, Profession.ARMURIER, "Armure en " + metal + range, L, prof, armor,
				p -> new ItemStack(Equipment.armor(previewSet(L), 1)),
				(p, r) -> {
					int lv = band(r, L, maxL);
					ArmorSet set = setFor(lv, r);
					List<Integer> pcs = set.armorPieces();
					return Equipment.createArmor(set, pcs.get(r.nextInt(pcs.size())), lv, atLeast(roll(r, lv, p, Profession.ARMURIER), min), r); }));
		add(new Recipe("bijou_" + id, Profession.JOAILLIER, "Bijou en " + metal + range, L, prof, jewel,
				p -> new ItemStack(Equipment.allJewels().get(Math.min(Equipment.allJewels().size() - 1, L / 10))),
				(p, r) -> {
					List<Item> jewels = Equipment.allJewels();
					int lv = band(r, L, maxL);
					ItemRarity ra = atLeast(roll(r, lv, p, Profession.JOAILLIER), min);
					if (r.nextFloat() < 0.4f) return Equipment.createSetJewel(Loot.randomSet(lv, r, s -> s.jewelCount() > 0), r.nextInt(4), lv, ra, r);
					return Equipment.createJewel(jewels.get(r.nextInt(jewels.size())), lv, ra, r);
				}));
	}

	private static void metals() {
		ItemRarity R = ItemRarity.RARE, E = ItemRarity.EPIQUE;
		metal("lumicite", "lumicite", 12, 26, R,
				List.of(ing(Material.CRISTAL_DE_LUMICITE, 4), ing(log("argent"), 3), ing(Material.CHAIR_RANCE, 3)),
				List.of(ing(Material.CRISTAL_DE_LUMICITE, 5), ing(Material.PATTE_D_ARAIGNEE, 3), ing(Material.OS_POLI, 3)),
				List.of(ing(Material.CRISTAL_DE_LUMICITE, 6), ing(Material.POUDRE_INSTABLE, 2), ing(Material.GELEE_ELASTIQUE, 2)));
		metal("orichalque", "orichalque", 27, 42, R,
				List.of(ing(Material.ORICHALQUE_BRUT, 5), ing(log("sang"), 3), ing(Material.CERVELLE_PUTREFIEE, 1), ing(Material.INSIGNE_D_ILLAGEOIS, 3)),
				List.of(ing(Material.ORICHALQUE_BRUT, 6), ing(Material.MEMBRANE_DECHIREE, 3), ing(Material.OEIL_A_FACETTES, 1)),
				List.of(ing(Material.ORICHALQUE_BRUT, 3), ing(Material.CRISTAL_DE_LUMICITE, 3), ing(Material.PERLE_FISSUREE, 2), ing(Material.HERBE_MAUDITE, 3)));
		metal("adamantite", "adamantite", 43, 63, R,
				List.of(ing(Material.ADAMANTITE_BRUTE, 5), ing(log("givre"), 3), ing(Material.MOELLE_SPECTRALE, 2), ing(Material.HACHE_RUNIQUE, 1)),
				List.of(ing(Material.ADAMANTITE_BRUTE, 6), ing(Material.NOYAU_D_ETINCELLES, 2), ing(Material.ECAILLE_PRISMARINE, 2), ing(Material.NOYAU_DE_GELEE, 2)),
				List.of(ing(Material.ADAMANTITE_BRUTE, 3), ing(Material.CRISTAL_DU_VIDE, 2), ing(Material.FIOLE_DE_MALEFICE, 2), ing(Material.ECAILLE_NOCTURNE, 1)));
		metal("infernite", "infernite", 64, 85, E,
				List.of(ing(Material.INFERNITE_BRUTE, 6), ing(log("celeste"), 3), ing(Material.COEUR_DE_BLAZE, 1), ing(Material.CRANE_DE_LICHE, 1), ing(Material.OS_CARBONISE, 4)),
				List.of(ing(Material.INFERNITE_BRUTE, 6), ing(Material.MAGMA_CONDENSE, 1), ing(Material.COEUR_DE_REVENANT, 1), ing(Material.PEPITE_DE_BASTION, 3)),
				List.of(ing(Material.INFERNITE_BRUTE, 4), ing(Material.CENDRE_DE_BLAZE, 3), ing(Material.SOIE_DE_REINE, 1), ing(Material.GRIMOIRE_DECHIRE, 1)));
		metal("astralite", "astralite", 86, 100, E,
				List.of(ing(Material.ASTRALITE_BRUTE, 6), ing(log("celeste"), 4), ing(Material.ESSENCE_D_ENDER, 1), ing(Material.DEFENSE_DE_HOGLIN, 1), ing(Material.RUNE_ANTIQUE, 1)),
				List.of(ing(Material.ASTRALITE_BRUTE, 7), ing(Material.AILE_DU_CAUCHEMAR, 1), ing(Material.TOTEM_BRISE, 1), ing(Material.OEIL_DU_GARDIEN, 1), ing(Material.LARME_DE_L_ABYSSE, 1)),
				List.of(ing(Material.ASTRALITE_BRUTE, 5), ing(Material.COEUR_DETONANT, 1), ing(Material.ESSENCE_D_ENDER, 1), ing(Material.RUNE_ANTIQUE, 1)));
	}
	/** Panoplies des minerais du Nether et de l'End : une pièce au hasard de la panoplie, à l'Armurier. */
	private static void setForges() {
		setForge(ArmorSet.BRASIER, 105, List.of(ing(Material.PYROLITHE_BRUTE, 4), ing(Material.COEUR_DE_MAGMA, 2), ing(Items.NETHERITE_SCRAP, 1)));
		setForge(ArmorSet.SANG_NOIR, 120, List.of(ing(Material.SANGUINITE, 4), ing(Material.COEUR_DE_MAGMA, 2), ing(Items.NETHERITE_SCRAP, 1)));
		setForge(ArmorSet.NEANT, 160, List.of(ing(Material.NEANTITE_BRUTE, 4), ing(Material.ECAILLE_D_OMBRE, 2), ing(Items.SHULKER_SHELL, 1)));
		// Panoplies de classe : une recette par pièce (on choisit), plus un bijou chez le Joaillier.
		// Visibles seulement pour la classe concernée (principale ou deuxième).
		for (var c : com.carlostm2.rpgmod.rpg.RpgClass.values()) {
			ArmorSet cs = com.carlostm2.rpgmod.item.ItemProfiles.classSet(c);
			if (cs != null) classForge(c, cs);
		}
		setForge(ArmorSet.GLACIER, 98, List.of(ing(Material.GLACITE_BRUTE, 4), ing(Items.BLUE_ICE, 2), ing(Items.DIAMOND, 1)));
		setForge(ArmorSet.TITAN, 140, List.of(ing(Material.TITANITE_BRUTE, 4), ing(Material.COEUR_DE_MAGMA, 2), ing(Items.NETHERITE_SCRAP, 1)));
		setForge(ArmorSet.SPECTRE, 165, List.of(ing(Material.SPECTRITE, 4), ing(Material.ECAILLE_D_OMBRE, 2), ing(Items.PHANTOM_MEMBRANE, 2)));
		setForge(ArmorSet.TONNERRE, 186, List.of(ing(Material.FULGURITE, 4), ing(Material.ECAILLE_D_OMBRE, 1), ing(Items.COPPER_INGOT, 4)));
		setForge(ArmorSet.ASCENDANT, 197, List.of(ing(Material.ASCENDIUM, 3), ing(Material.ETHERIUM, 2), ing(Items.NETHER_STAR, 1)));
		setForge(ArmorSet.ETHER, 180, List.of(ing(Material.ETHERIUM, 3), ing(Material.ECAILLE_D_OMBRE, 2), ing(Material.PETALE_D_ETHER, 1)));
	}

	private static final int CLASS_L = 130;

	/** Classe à laquelle une recette est réservée, ou null. */
	public static RpgClass classOf(Recipe r) {
		return CLASS_RECIPES.get(r.id());
	}

	/** Recettes d'un métier que ce joueur peut voir (celles des autres classes sont masquées). */
	public static List<Recipe> visible(Profession p, Player pl) {
		var d = RpgAttachments.get(pl);
		RpgClass c1 = d.clazz().orElse(null), c2 = RpgAttachments.secondClass(pl).orElse(null);
		List<Recipe> out = new ArrayList<>();
		for (Recipe r : of(p)) {
			RpgClass rc = classOf(r);
			if (rc == null || rc == c1 || rc == c2) out.add(r);
		}
		return out;
	}

	private static void classForge(RpgClass c, ArmorSet set) {
		int prof = Math.min(com.carlostm2.rpgmod.prof.Profession.MAX_LEVEL, CLASS_L / 2 + 5);
		Material em = Material.emblem(c);
		int[] cost = {3, 4, 4, 3};
		for (int pc : set.armorPieces()) {
			String id = "classe_" + set.id + "_" + pc;
			add(new Recipe(id, Profession.ARMURIER, Equipment.PIECE_NAMES[pc] + " " + set.of() + " (niv. " + CLASS_L + "-" + (CLASS_L + 10) + ")", CLASS_L, prof,
					List.of(ing(em, cost[pc]), ing(Material.SANGUINITE, 3), ing(Items.DIAMOND, 2)),
					p -> new ItemStack(Equipment.armor(set, pc)),
					(p, r) -> {
						int lv = Math.min(com.carlostm2.rpgmod.rpg.Progression.MAX_LEVEL, CLASS_L + r.nextInt(11));
						return Equipment.createArmor(set, pc, lv, atLeast(roll(r, lv, p, Profession.ARMURIER), ItemRarity.EPIQUE), r);
					}));
			CLASS_RECIPES.put(id, c);
		}
		if (set.jewelCount() > 0) {
			String id = "classe_" + set.id + "_bijou";
			add(new Recipe(id, Profession.JOAILLIER, "Bijou " + set.of() + " (niv. " + CLASS_L + "-" + (CLASS_L + 10) + ")", CLASS_L, prof,
					List.of(ing(em, 2), ing(Items.GOLD_INGOT, 4), ing(Items.EMERALD, 2)),
					p -> new ItemStack(Equipment.allJewels().get(c.ordinal() % Equipment.allJewels().size())),
					(p, r) -> {
						int lv = Math.min(com.carlostm2.rpgmod.rpg.Progression.MAX_LEVEL, CLASS_L + r.nextInt(11));
						return Equipment.createSetJewel(set, r.nextInt(4), lv, atLeast(roll(r, lv, p, Profession.JOAILLIER), ItemRarity.EPIQUE), r);
					}));
			CLASS_RECIPES.put(id, c);
		}
	}

	private static void setForge(ArmorSet set, int L, List<Recipe.Ingredient> ings) {
		int prof = Math.min(com.carlostm2.rpgmod.prof.Profession.MAX_LEVEL, L / 2 + 5);
		add(new Recipe("panoplie_" + set.id, Profession.ARMURIER, "Pièce " + set.of() + " (niv. " + L + "-" + (L + 10) + ")", L, prof, ings,
				p -> new ItemStack(Equipment.armor(set, 1)),
				(p, r) -> {
					int lv = Math.min(com.carlostm2.rpgmod.rpg.Progression.MAX_LEVEL, L + r.nextInt(11));
					List<Integer> pcs = set.armorPieces();
					return Equipment.createArmor(set, pcs.get(r.nextInt(pcs.size())), lv, atLeast(roll(r, lv, p, Profession.ARMURIER), ItemRarity.EPIQUE), r);
				}));
	}


	// ------------------------------------------------------------------ cuisine

	private static MealItem.Buff fx(net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> e, int amp) {
		return new MealItem.Buff(e, amp);
	}

	private static void meals() {
		meal("brochettes_de_gibier", "Brochettes de gibier", 1, 1, 2, 6, 0.6f, 8, 0, 0, List.of(fx(net.minecraft.world.effect.MobEffects.REGENERATION, 0)),
				"Régénération I pendant 8 min", List.of(ing(Material.VIANDE_DE_BETE, 2), ing(Items.CARROT, 1)));
		meal("ragout_du_chasseur", "Ragoût du chasseur", 9, 7, 2, 8, 0.8f, 10, 0.08f, 0, List.of(),
				"+8 % de dégâts pendant 10 min", List.of(ing(Material.VIANDE_DE_BETE, 3), ing(Items.POTATO, 2), ing(Material.BLE_DORE, 1)));
		meal("soupe_des_marais", "Soupe des marais", 16, 13, 2, 6, 0.6f, 10, 0, 0, List.of(fx(net.minecraft.world.effect.MobEffects.RESISTANCE, 0)),
				"-20 % de dégâts subis pendant 10 min", List.of(ing(Items.BOWL, 1), ing(Material.HERBE_MEDICINALE, 2), ing(Material.CHAMPIGNON_LUMINEUX, 2)));
		meal("tourte_de_l_aventurier", "Tourte de l'aventurier", 23, 19, 2, 10, 1f, 15, 0, 0,
				List.of(fx(net.minecraft.world.effect.MobEffects.SPEED, 0), fx(net.minecraft.world.effect.MobEffects.HASTE, 0)),
				"Vitesse I et Célérité I pendant 15 min", List.of(ing(Material.BLE_DORE, 3), ing(Items.EGG, 1), ing(Material.VIANDE_DE_BETE, 2)));
		meal("poisson_grille_aux_epices", "Poisson grillé aux épices", 31, 27, 2, 8, 0.8f, 12, 0.12f, 0, List.of(fx(net.minecraft.world.effect.MobEffects.NIGHT_VISION, 0)),
				"+12 % de dégâts et vision nocturne pendant 12 min", List.of(ing(Items.COD, 2), ing(Material.EPICE_SOLAIRE, 1), ing(Material.ECAILLE_IRISEE, 2)));
		meal("bouillon_de_mana", "Bouillon de mana", 38, 34, 2, 6, 0.6f, 10, 0, 1f, List.of(fx(net.minecraft.world.effect.MobEffects.HASTE, 1)),
				"Rend tout le mana, Célérité II pendant 10 min", List.of(ing(Items.BOWL, 1), ing(Material.POISSON_LUNE, 1), ing(Material.FLEUR_DE_LUNE, 1)));
		meal("gateau_de_miel_dore", "Gâteau au miel doré", 54, 47, 2, 10, 1f, 15, 0, 0,
				List.of(fx(net.minecraft.world.effect.MobEffects.ABSORPTION, 1), fx(net.minecraft.world.effect.MobEffects.REGENERATION, 0)),
				"Absorption II et Régénération I pendant 15 min", List.of(ing(Material.MIEL_ROYAL, 1), ing(Material.BLE_DORE, 3), ing(Items.SUGAR, 2), ing(Items.EGG, 1)));
		meal("festin_royal", "Festin royal", 72, 63, 1, 20, 1.2f, 20, 0.15f, 0,
				List.of(fx(net.minecraft.world.effect.MobEffects.RESISTANCE, 0), fx(net.minecraft.world.effect.MobEffects.REGENERATION, 0)),
				"+15 % de dégâts, -20 % de dégâts subis et Régénération I pendant 20 min",
				List.of(ing(Material.VIANDE_DE_BETE, 4), ing(Material.EPICE_SOLAIRE, 2), ing(Material.MIEL_ROYAL, 1), ing(Material.RACINE_DE_SANG, 2)));
		meal("sashimi_des_abysses", "Sashimi des abysses", 87, 79, 1, 12, 1.2f, 20, 0.20f, 0.3f,
				List.of(fx(net.minecraft.world.effect.MobEffects.SPEED, 0), fx(net.minecraft.world.effect.MobEffects.WATER_BREATHING, 0),
						fx(net.minecraft.world.effect.MobEffects.NIGHT_VISION, 0)),
				"+20 % de dégâts, Vitesse I, respiration aquatique pendant 20 min",
				List.of(ing(Material.ANGUILLE_ABYSSALE, 1), ing(Material.PERLE_DES_PROFONDEURS, 1), ing(Material.EPICE_SOLAIRE, 2)));
		// Nouveaux ingrédients : du monde au bout de l'End.
		meal("confiture_de_baies", "Confiture de baies sauvages", 6, 5, 3, 5, 0.5f, 8, 0, 0.2f, List.of(fx(net.minecraft.world.effect.MobEffects.SPEED, 0)),
				"Vitesse I et +20 % de régénération de mana pendant 8 min",
				List.of(ing(Material.BAIE_SAUVAGE, 4), ing(Items.SUGAR, 1)));
		meal("soupe_de_varech_luminescent", "Soupe de varech luminescent", 24, 20, 2, 8, 0.8f, 12, 0.05f, 0,
				List.of(fx(net.minecraft.world.effect.MobEffects.WATER_BREATHING, 0), fx(net.minecraft.world.effect.MobEffects.NIGHT_VISION, 0)),
				"+5 % de dégâts, respiration aquatique et vision nocturne pendant 12 min",
				List.of(ing(Material.VARECH_LUMINESCENT, 3), ing(Material.HERBE_MEDICINALE, 2), ing(Items.BOWL, 1)));
		meal("roti_des_braises", "Rôti des braises", 100, 58, 2, 14, 1.2f, 20, 0.22f, 0,
				List.of(fx(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, 0), fx(net.minecraft.world.effect.MobEffects.STRENGTH, 0)),
				"+22 % de dégâts, Résistance au feu et Force I pendant 20 min",
				List.of(ing(Material.TRUFFE_DES_BRAISES, 2), ing(Material.COEUR_DE_MAGMA, 1), ing(Material.VIANDE_DE_BETE, 3), ing(Material.EPICE_SOLAIRE, 2)));
		meal("tarte_au_fruit_du_vide", "Tarte au fruit du vide", 150, 78, 2, 14, 1.2f, 20, 0.25f, 0.4f,
				List.of(fx(net.minecraft.world.effect.MobEffects.SLOW_FALLING, 0), fx(net.minecraft.world.effect.MobEffects.REGENERATION, 0)),
				"+25 % de dégâts, +40 % de mana, chute lente et Régénération I pendant 20 min",
				List.of(ing(Material.FRUIT_DU_VIDE, 3), ing(Material.BLE_DORE, 3), ing(Material.MIEL_ROYAL, 1), ing(Material.ECAILLE_D_OMBRE, 1)));
		meal("nectar_d_ether", "Nectar d'éther", 175, 92, 1, 10, 1.4f, 30, 0.30f, 0.6f,
				List.of(fx(net.minecraft.world.effect.MobEffects.REGENERATION, 1), fx(net.minecraft.world.effect.MobEffects.SPEED, 0),
						fx(net.minecraft.world.effect.MobEffects.RESISTANCE, 0)),
				"+30 % de dégâts, +60 % de mana, Régénération II, Vitesse I et Résistance I pendant 30 min",
				List.of(ing(Material.PETALE_D_ETHER, 2), ing(Material.FRUIT_DU_VIDE, 2), ing(Material.ETHERIUM, 1), ing(Material.MIEL_ROYAL, 1)));
	}

	// ------------------------------------------------------------------ métiers v3

	private static void mealsV3() {
		meal("friture_de_goujons", "Friture de goujons", 4, 3, 3, 5, 0.5f, 8, 0.03f, 0, List.of(fx(net.minecraft.world.effect.MobEffects.SPEED, 0)),
				"+3 % de dégâts et Vitesse I pendant 8 min", List.of(ing(Material.GOUJON_ARGENTE, 3), ing(Items.WHEAT, 1)));
		meal("puree_violette", "Purée violette", 12, 9, 2, 8, 0.8f, 10, 0, 0, List.of(fx(net.minecraft.world.effect.MobEffects.REGENERATION, 0), fx(net.minecraft.world.effect.MobEffects.ABSORPTION, 0)),
				"Régénération I et Absorption I pendant 10 min", List.of(ing(Material.POMME_DE_TERRE_VIOLETTE, 3), ing(Material.VIANDE_DE_BETE, 1)));
		meal("tisane_de_sauge", "Tisane de sauge", 14, 10, 2, 4, 0.4f, 10, 0, 0.3f, List.of(fx(net.minecraft.world.effect.MobEffects.HASTE, 0)),
				"+30 % de mana et Célérité I pendant 10 min", List.of(ing(Items.BOWL, 1), ing(Material.SAUGE_DES_COLLINES, 3)));
		meal("truite_meuniere", "Truite meunière", 42, 30, 2, 10, 1f, 15, 0.12f, 0, List.of(fx(net.minecraft.world.effect.MobEffects.SPEED, 0)),
				"+12 % de dégâts et Vitesse I pendant 15 min", List.of(ing(Material.TRUITE_ARC_EN_CIEL, 2), ing(Material.BLE_DORE, 2), ing(Material.CAROTTE_DES_FEES, 1)));
		meal("pain_d_argent", "Pain d'argent", 60, 40, 3, 10, 1f, 15, 0.1f, 0, List.of(fx(net.minecraft.world.effect.MobEffects.ABSORPTION, 1)),
				"+10 % de dégâts et Absorption II pendant 15 min", List.of(ing(Material.BLE_D_ARGENT, 3), ing(Material.MOUSSE_DES_CAVERNES, 1)));
		meal("veloute_lunaire", "Velouté lunaire", 90, 50, 2, 12, 1.2f, 20, 0.18f, 0.3f, List.of(fx(net.minecraft.world.effect.MobEffects.NIGHT_VISION, 0)),
				"+18 % de dégâts, +30 % de mana et vision nocturne pendant 20 min",
				List.of(ing(Items.BOWL, 1), ing(Material.CITROUILLE_LUNAIRE, 2), ing(Material.ORCHIDEE_NOIRE, 1)));
		meal("steak_d_espadon", "Steak d'espadon", 98, 55, 2, 14, 1.2f, 20, 0.2f, 0, List.of(fx(net.minecraft.world.effect.MobEffects.STRENGTH, 0)),
				"+20 % de dégâts et Force I pendant 20 min", List.of(ing(Material.ESPADON_DES_TEMPETES, 1), ing(Material.EPICE_SOLAIRE, 2), ing(Material.BOIS_DE_JADE, 1)));
		meal("calamars_du_kraken", "Calamars du kraken", 134, 70, 2, 14, 1.2f, 25, 0.24f, 0.2f,
				List.of(fx(net.minecraft.world.effect.MobEffects.WATER_BREATHING, 0), fx(net.minecraft.world.effect.MobEffects.RESISTANCE, 0)),
				"+24 % de dégâts, +20 % de mana, respiration aquatique et Résistance I pendant 25 min",
				List.of(ing(Material.TENTACULE_DE_KRAKEN, 2), ing(Material.VERRUE_INFERNALE, 1), ing(Material.EPICE_SOLAIRE, 2)));
		meal("pain_celeste", "Pain céleste", 166, 85, 2, 16, 1.4f, 30, 0.27f, 0.4f, List.of(fx(net.minecraft.world.effect.MobEffects.REGENERATION, 0), fx(net.minecraft.world.effect.MobEffects.SLOW_FALLING, 0)),
				"+27 % de dégâts, +40 % de mana, Régénération I et chute lente pendant 30 min",
				List.of(ing(Material.BLE_CELESTE, 3), ing(Material.FLEUR_DE_SEUIL, 1), ing(Material.POISSON_SPECTRAL, 1)));
		meal("ambroisie", "Ambroisie", 197, 100, 1, 20, 2f, 40, 0.35f, 0.7f,
				List.of(fx(net.minecraft.world.effect.MobEffects.REGENERATION, 1), fx(net.minecraft.world.effect.MobEffects.RESISTANCE, 0), fx(net.minecraft.world.effect.MobEffects.SPEED, 0)),
				"+35 % de dégâts, +70 % de mana, Régénération II, Résistance I et Vitesse I pendant 40 min",
				List.of(ing(Material.GRAIN_D_AMBROISIE, 2), ing(Material.CARPE_DIVINE, 1), ing(Material.PETALE_D_ETHER, 1), ing(Material.COEUR_D_ARBRE_MONDE, 1)));
	}

	/** Matériaux de récolte de chaque palier pour les recettes « de maître » (minerai, bois). */
	private static Object[] gathered(int i) {
		return switch (i) {
			case 0 -> new Object[]{Material.CHARBON_ARDENT, Material.BOIS_DE_FRENE};
			case 1 -> new Object[]{Material.CUIVRE_ROUGE, Material.BOIS_DE_FRENE};
			case 2 -> new Object[]{Material.ORICHALQUE_BRUT, Material.SEVE_DOREE};
			case 3 -> new Object[]{Material.ADAMANTITE_BRUTE, Material.BOIS_D_EBENE};
			case 4 -> new Object[]{Material.QUARTZ_CHANTANT, Material.BOIS_D_EBENE};
			case 5 -> new Object[]{Material.INFERNITE_BRUTE, Material.BOIS_DE_JADE};
			case 6 -> new Object[]{Material.ASTRALITE_BRUTE, Material.BOIS_DE_JADE};
			case 7 -> new Object[]{Material.PYROLITHE_BRUTE, Material.BOIS_DE_SANG};
			case 8 -> new Object[]{Material.SANGUINITE, Material.BOIS_DE_SANG};
			case 9 -> new Object[]{Material.NEANTITE_BRUTE, Material.BOIS_SPECTRAL};
			case 10 -> new Object[]{Material.SPECTRITE, Material.BOIS_SPECTRAL};
			default -> new Object[]{Material.ASCENDIUM, Material.COEUR_D_ARBRE_MONDE};
		};
	}

	/** Recettes de maître : plus chères, mais rareté minimale garantie (Rare, Épique puis Légendaire). */
	private static void masterForges() {
		for (int i = 0; i < TIERS.length; i++) {
			int L = TIERS[i];
			int maxL = i + 1 < TIERS.length ? TIERS[i + 1] - 1 : com.carlostm2.rpgmod.rpg.Progression.MAX_LEVEL;
			int prof = Math.min(100, L / 2 + 10), ti = i;
			ItemRarity min = i <= 2 ? ItemRarity.RARE : i <= 6 ? ItemRarity.EPIQUE : ItemRarity.LEGENDAIRE;
			String tag = " de maître (" + min.displayName.toLowerCase() + " min.)";
			Object[] t = tier(i), g = gathered(i);
			add(new Recipe("forge_maitre_" + L, Profession.FORGERON, "Arme niv. " + L + "-" + maxL + tag, L, prof,
					List.of(ing(t[0], 4), ing(t[1], 4), ing(g[0], 3), ing(g[1], 2)),
					p -> RpgItems.create(classWeapon(p), L, min, null),
					(p, r) -> { int lv = band(r, L, maxL); return RpgItems.create(classWeapon(p), lv, atLeast(roll(r, lv, p, Profession.FORGERON), min), r); }));
			add(new Recipe("armure_maitre_" + L, Profession.ARMURIER, "Armure niv. " + L + "-" + maxL + tag, L, prof,
					List.of(ing(t[0], 5), ing(t[2], 3), ing(g[0], 3), ing(g[1], 2)),
					p -> new ItemStack(Equipment.armor(previewSet(L), 2)),
					(p, r) -> {
						int lv = band(r, L, maxL);
						ArmorSet set = setFor(lv, r);
						List<Integer> pcs = set.armorPieces();
						return Equipment.createArmor(set, pcs.get(r.nextInt(pcs.size())), lv, atLeast(roll(r, lv, p, Profession.ARMURIER), min), r); }));
			add(new Recipe("bijou_maitre_" + L, Profession.JOAILLIER, "Bijou niv. " + L + "-" + maxL + tag, L, prof,
					List.of(ing(Items.GOLD_INGOT, 3), ing(t[3], 1), ing(g[0], 2), ing(g[1], 1)),
					p -> new ItemStack(Equipment.allJewels().get((ti * 2 + 1) % Equipment.allJewels().size())),
					(p, r) -> {
						List<Item> jewels = Equipment.allJewels();
						int lv = band(r, L, maxL);
						return Equipment.createJewel(jewels.get(r.nextInt(jewels.size())), lv, atLeast(roll(r, lv, p, Profession.JOAILLIER), min), r); }));
		}
	}

	private static void runeRecipe(String id, String name, int L, int prof, Material out, List<Recipe.Ingredient> ings) {
		add(new Recipe(id, Profession.JOAILLIER, name, L, prof, ings,
				p -> new ItemStack(com.carlostm2.rpgmod.item.Materials.item(out)), (p, r) -> new ItemStack(com.carlostm2.rpgmod.item.Materials.item(out))));
	}

	/** Forgemagie : les runes se fabriquent aussi, de la rune simple à la transcendance. */
	private static void runes() {
		runeRecipe("rune_de_forgemagie_fabriquee", "Rune de forgemagie", 30, 20, Material.RUNE_DE_FORGEMAGIE,
				List.of(ing(Material.FRAGMENT_D_AME, 3), ing(Material.CUIVRE_ROUGE, 3), ing(Material.MOUSSE_DES_CAVERNES, 1)));
		runeRecipe("rune_pa", "Rune de forgemagie Pa", 90, 45, Material.RUNE_PA,
				List.of(ing(Material.RUNE_DE_FORGEMAGIE, 3), ing(Material.QUARTZ_CHANTANT, 3), ing(Material.GEMME_BRUTE, 1)));
		runeRecipe("rune_ra", "Rune de forgemagie Ra", 150, 75, Material.RUNE_RA,
				List.of(ing(Material.RUNE_PA, 3), ing(Material.BOIS_SPECTRAL, 2), ing(Material.NEANTITE_BRUTE, 1)));
		runeRecipe("rune_de_transcendance", "Rune de transcendance", 195, 100, Material.RUNE_DE_TRANSCENDANCE,
				List.of(ing(Material.RUNE_RA, 3), ing(Material.ASCENDIUM, 1), ing(Material.COEUR_D_ARBRE_MONDE, 1), ing(Material.GRAIN_D_AMBROISIE, 1)));
	}

	/** Alchimiste : potions des nouveaux ingrédients, du niveau 8 au niveau 198 (ajoutées à la fin de POTIONS). */
	private static void potionsV3() {
		potion("tonique_de_sauge", "Tonique de sauge", RpgPotionItem.Kind.REGEN, 0f, "Régénération I pendant 30 secondes", 8, 5, 2,
				List.of(ing(Items.GLASS_BOTTLE, 1), ing(Material.SAUGE_DES_COLLINES, 3)));
		potion("potion_mana_des_cavernes", "Potion de mana des cavernes", RpgPotionItem.Kind.MANA, 0.6f, "Rend 60 % du mana max", 40, 22, 2,
				List.of(ing(Items.GLASS_BOTTLE, 1), ing(Material.MOUSSE_DES_CAVERNES, 2), ing(Material.CHAMPIGNON_LUMINEUX, 1)));
		potion("elixir_de_l_orchidee", "Élixir de l'orchidée", RpgPotionItem.Kind.CHANCE, 1f, "Plus de butin pendant 5 minutes", 56, 30, 2,
				List.of(ing(Items.GLASS_BOTTLE, 1), ing(Material.ORCHIDEE_NOIRE, 2), ing(Material.FLEUR_DE_LUNE, 1)));
		potion("potion_soin_lunaire", "Potion de soin lunaire", RpgPotionItem.Kind.SOIN, 0.75f, "Rend 75 % des PV max", 92, 48, 2,
				List.of(ing(Items.GLASS_BOTTLE, 1), ing(Material.CITROUILLE_LUNAIRE, 1), ing(Material.HERBE_MEDICINALE, 4)));
		potion("elixir_des_tempetes", "Élixir des tempêtes", RpgPotionItem.Kind.VITESSE, 1f, "Vitesse II pendant 3 minutes", 100, 52, 2,
				List.of(ing(Items.GLASS_BOTTLE, 1), ing(Material.ESPADON_DES_TEMPETES, 1), ing(Material.PLUME_CELESTE, 1)));
		potion("elixir_de_force_infernal", "Élixir de force infernal", RpgPotionItem.Kind.FORCE, 0.3f, "+30 % de dégâts pendant 3 minutes", 120, 58, 1,
				List.of(ing(Items.GLASS_BOTTLE, 1), ing(Material.VERRUE_INFERNALE, 2), ing(Material.BOIS_DE_SANG, 1)));
		potion("elixir_de_rempart", "Élixir de rempart", RpgPotionItem.Kind.PROTECTION, 1f, "Résistance II pendant 3 minutes", 140, 70, 1,
				List.of(ing(Items.GLASS_BOTTLE, 1), ing(Material.TENTACULE_DE_KRAKEN, 1), ing(Material.QUARTZ_CHANTANT, 2)));
		potion("potion_soin_celeste", "Potion de soin céleste", RpgPotionItem.Kind.SOIN, 1f, "Rend tous les PV", 165, 85, 2,
				List.of(ing(Items.GLASS_BOTTLE, 1), ing(Material.FLEUR_DE_SEUIL, 1), ing(Material.BLE_CELESTE, 1)));
		potion("potion_mana_celeste", "Potion de mana céleste", RpgPotionItem.Kind.MANA, 1f, "Rend tout le mana", 168, 86, 2,
				List.of(ing(Items.GLASS_BOTTLE, 1), ing(Material.POISSON_SPECTRAL, 1), ing(Material.FLEUR_DE_SEUIL, 1)));
		potion("panacee_divine", "Panacée divine", RpgPotionItem.Kind.SOIN, 1f, "Rend tous les PV (x3)", 198, 100, 3,
				List.of(ing(Items.GLASS_BOTTLE, 1), ing(Material.GRAIN_D_AMBROISIE, 1), ing(Material.CARPE_DIVINE, 1), ing(Material.PETALE_D_ETHER, 1)));
	}

	/** Outils primordiaux (bonus de récolte +140 %) : forgés à partir de l'outil divin. */
	private static void primordialTools() {
		Object[][] extra = {
				{Profession.MINEUR, Material.ASCENDIUM, 2, Material.CHARBON_ARDENT, 8},
				{Profession.BUCHERON, Material.COEUR_D_ARBRE_MONDE, 1, Material.BOIS_SPECTRAL, 4},
				{Profession.FERMIER, Material.GRAIN_D_AMBROISIE, 1, Material.BLE_CELESTE, 4},
				{Profession.PECHEUR, Material.CARPE_DIVINE, 1, Material.POISSON_SPECTRAL, 3},
				{Profession.HERBORISTE, Material.PETALE_D_ETHER, 1, Material.FLEUR_DE_SEUIL, 4},
				{Profession.FORGERON, Material.ASCENDIUM, 2, Material.TITANITE_BRUTE, 3},
				{Profession.ARMURIER, Material.ASCENDIUM, 1, Material.SPECTRITE, 3},
				{Profession.JOAILLIER, Material.ETHERIUM, 1, Material.QUARTZ_CHANTANT, 6},
				{Profession.ALCHIMISTE, Material.PETALE_D_ETHER, 2, Material.FLEUR_DE_SEUIL, 3},
				{Profession.CUISINIER, Material.GRAIN_D_AMBROISIE, 1, Material.CARPE_DIVINE, 1}};
		for (Object[] e : extra) {
			Profession pr = (Profession) e[0];
			Item divin = null, prim = null;
			for (var t : Tools.ALL)
				if (t.prof() == pr) {
					if (t.tier() == Tools.Tier.DIVIN) divin = t.item();
					if (t.tier() == Tools.Tier.PRIMORDIAL) prim = t.item();
				}
			Item out = prim;
			add(new Recipe("outil_primordial_" + pr.name().toLowerCase(), Profession.FORGERON, "Outil primordial de " + pr.displayName.toLowerCase(), 190, 95,
					List.of(ing(divin, 1), ing(Items.NETHERITE_INGOT, 2), ing(e[1], (Integer) e[2]), ing(e[3], (Integer) e[4])),
					p -> new ItemStack(out), (p, r) -> new ItemStack(out)));
		}
	}

	public static final List<Item> MEALS = new ArrayList<>();

	private static void meal(String id, String name, int level, int prof, int count, int food, float sat, int minutes, float dmg, float mana,
							 List<MealItem.Buff> buffs, String text, List<Recipe.Ingredient> ingredients) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, RpgMod.id("repas_" + id));
		Item item = Registry.register(BuiltInRegistries.ITEM, key, new MealItem(new Item.Properties().setId(key).stacksTo(16)
				.component(DataComponents.TOOLTIP_STYLE, (level >= 54 ? ItemRarity.EPIQUE : level >= 23 ? ItemRarity.RARE : ItemRarity.COMMUN).tooltipStyle()),
				food, sat, minutes * 1200, dmg, mana, buffs, text));
		MEALS.add(item);
		add(new Recipe("repas_" + id, Profession.CUISINIER, name + (count > 1 ? " (x" + count + ")" : ""), level, prof, ingredients,
				p -> new ItemStack(item), (p, r) -> new ItemStack(item, count)));
	}

	/** Enregistre l'objet potion (au démarrage, avec les autres objets) et sa recette. */
	private static void potion(String id, String name, RpgPotionItem.Kind kind, float power, String text, int level, int prof, int count,
							   List<Recipe.Ingredient> ingredients) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, RpgMod.id(id));
		Item item = Registry.register(BuiltInRegistries.ITEM, key, new RpgPotionItem(new Item.Properties().setId(key).stacksTo(16)
				.component(DataComponents.TOOLTIP_STYLE, ItemRarity.RARE.tooltipStyle()), kind, power, text));
		POTIONS.add(item);
		add(new Recipe(id, Profession.ALCHIMISTE, name + (count > 1 ? " (x" + count + ")" : ""), level, prof, ingredients,
				p -> new ItemStack(item), (p, r) -> new ItemStack(item, count)));
	}
}
