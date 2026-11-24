package com.carlostm2.rpgmod.prof;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.item.ArmorSet;
import com.carlostm2.rpgmod.item.Equipment;
import com.carlostm2.rpgmod.item.ItemRarity;
import com.carlostm2.rpgmod.item.Loot;
import com.carlostm2.rpgmod.item.Material;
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

/** Toutes les recettes des 4 métiers d'artisanat, par palier de niveau (1, 15, 30, 45, 60, 75, 90). */
public final class Recipes {
	public static final int[] TIERS = {1, 15, 30, 45, 60, 75, 90};
	private static final Map<String, Recipe> ALL = new LinkedHashMap<>();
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
			default -> new Object[]{Items.NETHERITE_INGOT, Material.CORNE_DE_YETI, Material.FRAGMENT_ABYSSAL, Material.CRISTAL_DRACONIQUE};
		};
	}

	private static Recipe.Ingredient ing(Object o, int n) {
		return new Recipe.Ingredient(o instanceof Material m ? Materials.item(m) : (Item) o, n);
	}

	private static void add(Recipe r) {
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
		return Loot.rollRarity(r, level, Professions.level(p, prof) * 4.0);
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
			int maxL = i + 1 < TIERS.length ? TIERS[i + 1] - 1 : 100;
			int prof = Math.max(1, L / 2);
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
		potion("elixir_de_force", "Élixir de force", RpgPotionItem.Kind.FORCE, 0.2f, "+20 % de dégâts pendant 3 minutes", 20, 10, 1,
				List.of(ing(Items.GLASS_BOTTLE, 1), ing(Material.LAME_EBRECHEE, 1), ing(Material.SPORE_EXPLOSIVE, 2), ing(Material.HERBE_MEDICINALE, 2)));
		potion("elixir_de_vitesse", "Élixir de vitesse", RpgPotionItem.Kind.VITESSE, 1f, "+40 % de vitesse pendant 3 minutes", 20, 10, 1,
				List.of(ing(Items.GLASS_BOTTLE, 1), ing(Material.PLUME_SYLVESTRE, 2), ing(Material.HERBE_MEDICINALE, 2)));
		potion("potion_soin", "Potion de soin", RpgPotionItem.Kind.SOIN, 0.4f, "Rend 40 % des PV max", 30, 15, 2,
				List.of(ing(Items.GLASS_BOTTLE, 1), ing(Material.HERBE_MEDICINALE, 4), ing(Material.FLEUR_DE_LUNE, 1)));
		potion("potion_mana", "Potion de mana", RpgPotionItem.Kind.MANA, 0.5f, "Rend 50 % du mana max", 30, 15, 2,
				List.of(ing(Items.GLASS_BOTTLE, 1), ing(Material.CHAMPIGNON_LUMINEUX, 2), ing(Material.FLEUR_DE_LUNE, 1)));
		potion("potion_soin_majeure", "Potion de soin majeure", RpgPotionItem.Kind.SOIN, 0.6f, "Rend 60 % des PV max", 60, 30, 2,
				List.of(ing(Items.GLASS_BOTTLE, 1), ing(Material.HERBE_MEDICINALE, 6), ing(Material.FLEUR_DE_LUNE, 2), ing(Material.COEUR_DE_GOULE, 1)));
		potion("potion_mana_majeure", "Potion de mana majeure", RpgPotionItem.Kind.MANA, 0.8f, "Rend 80 % du mana max", 60, 30, 2,
				List.of(ing(Items.GLASS_BOTTLE, 1), ing(Material.CHAMPIGNON_LUMINEUX, 4), ing(Material.FLEUR_DE_LUNE, 2), ing(Material.ESSENCE_DE_GIVRE, 1)));
		potion("potion_regeneration", "Potion de régénération", RpgPotionItem.Kind.REGEN, 1f, "Régénération II pendant 30 secondes", 25, 12, 2,
				List.of(ing(Items.GLASS_BOTTLE, 1), ing(Material.GELEE_TOXIQUE, 2), ing(Material.HERBE_MEDICINALE, 3)));
		potion("elixir_de_chance", "Élixir de chance", RpgPotionItem.Kind.CHANCE, 1f, "Plus de butin pendant 5 minutes", 35, 18, 1,
				List.of(ing(Items.GLASS_BOTTLE, 1), ing(Material.MANDRAGORE, 1), ing(Material.FIOLE_TROUBLE, 2), ing(Material.FLEUR_DE_LUNE, 1)));
		potion("elixir_de_protection", "Élixir de protection", RpgPotionItem.Kind.PROTECTION, 0f, "-20 % de dégâts subis pendant 3 minutes", 45, 22, 1,
				List.of(ing(Items.GLASS_BOTTLE, 1), ing(Material.ACIER_MAUDIT, 1), ing(Material.ECORCE_ANCIENNE, 1), ing(Material.HERBE_MEDICINALE, 2)));
		potion("potion_soin_supreme", "Potion de soin suprême", RpgPotionItem.Kind.SOIN, 0.9f, "Rend 90 % des PV max", 85, 42, 2,
				List.of(ing(Items.GLASS_BOTTLE, 1), ing(Material.COEUR_DE_BRAISE, 1), ing(Material.FLEUR_DE_LUNE, 3), ing(Material.HERBE_MEDICINALE, 6)));
		potion("potion_mana_supreme", "Potion de mana suprême", RpgPotionItem.Kind.MANA, 1f, "Rend tout le mana", 85, 42, 2,
				List.of(ing(Items.GLASS_BOTTLE, 1), ing(Material.OEIL_DU_NEANT, 1), ing(Material.CHAMPIGNON_LUMINEUX, 4)));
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
