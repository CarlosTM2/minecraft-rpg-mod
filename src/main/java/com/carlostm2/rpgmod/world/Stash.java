package com.carlostm2.rpgmod.world;

import com.carlostm2.rpgmod.item.Economy;
import com.carlostm2.rpgmod.item.Equipment;
import com.carlostm2.rpgmod.item.FreeGear;
import com.carlostm2.rpgmod.item.ItemRarity;
import com.carlostm2.rpgmod.item.Loot;
import com.carlostm2.rpgmod.item.LootBags;
import com.carlostm2.rpgmod.item.Material;
import com.carlostm2.rpgmod.item.Materials;
import com.carlostm2.rpgmod.item.RpgItems;
import com.carlostm2.rpgmod.item.WeaponKind;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Caches : le contenu des tonneaux et coffres posés par les constructions, selon le lieu. Une maison contient ce
 * qu'on trouve dans une maison (pain, pommes, un peu de monnaie), une forge du métal et parfois une arme, un camp de
 * brigands le fruit de leurs pillages, une crypte des offrandes et de l'équipement ancien, une salle du trésor le
 * meilleur. Le niveau suit la zone. Les caches riches sont « scellées » : leur contenu est révélé par la machine à
 * sous à la première ouverture (mécanisme des ruines). Les caches ordinaires s'ouvrent normalement.
 */
public final class Stash {
	private Stash() {
	}

	/** Thème et richesse (0 ordinaire … 3 trésor). */
	public enum Theme {
		MAISON(0), CUISINE(0), TAVERNE(0), FORGE(1), BIBLIOTHEQUE(1), BOUTIQUE(1), EXPLORATEUR(2), BRIGANDS(2), CRYPTE(2), TRESOR(3);

		final int rich;

		Theme(int rich) {
			this.rich = rich;
		}
	}

	/** Remplit la cache en {@code pos} (si c'est un conteneur) ; {@code chance} : probabilité qu'elle ne soit pas vide. */
	public static void fill(ServerLevel l, BlockPos pos, Theme t, float chance) {
		BlockEntity be = l.getBlockEntity(pos);
		if (!(be instanceof Container c)) return;
		RandomSource r = RandomSource.create(pos.asLong() * 31 + t.ordinal());
		if (r.nextFloat() > chance) return;
		int level = Math.max(1, Math.min(com.carlostm2.rpgmod.rpg.Progression.MAX_LEVEL, MobLevels.zoneLevel(l, pos)));
		List<ItemStack> loot = roll(t, level, r);
		List<Integer> slots = new ArrayList<>();
		for (int i = 0; i < c.getContainerSize(); i++) slots.add(i);
		Collections.shuffle(slots, new java.util.Random(r.nextLong()));
		for (int i = 0; i < loot.size() && i < slots.size(); i++) c.setItem(slots.get(i), loot.get(i));
		be.setChanged();
		if (t.rich >= 2) Ruins.markChest(l, pos);
	}

	public static List<ItemStack> roll(Theme t, int level, RandomSource r) {
		List<ItemStack> out = new ArrayList<>();
		// Monnaie : quelques pièces de cuivre dans une maison, une bourse dans un trésor.
		float coin = switch (t.rich) {
			case 0 -> 0.15f;
			case 1 -> 0.35f;
			case 2 -> 0.8f;
			default -> 1.6f;
		};
		if (r.nextFloat() < 0.5f + 0.2f * t.rich) out.addAll(Economy.coins(Math.max(1, Math.round((10 + level * level / 3f) * coin * (0.5f + r.nextFloat())))));
		switch (t) {
			case MAISON -> {
				add(out, r, 0.7f, Items.BREAD, 1, 4);
				add(out, r, 0.5f, Items.APPLE, 1, 5);
				add(out, r, 0.3f, Items.CANDLE, 1, 3);
				add(out, r, 0.3f, Items.STRING, 1, 4);
				add(out, r, 0.25f, Items.TORCH, 2, 8);
				add(out, r, 0.2f, Items.PAPER, 1, 5);
				material(out, r, level, 0.3f, Material.BLE_DORE, Material.VIANDE_DE_BETE);
			}
			case CUISINE -> {
				add(out, r, 0.8f, Items.BREAD, 2, 6);
				add(out, r, 0.6f, Items.POTATO, 2, 8);
				add(out, r, 0.6f, Items.CARROT, 2, 8);
				add(out, r, 0.4f, Items.WHEAT, 2, 10);
				add(out, r, 0.3f, Items.HONEY_BOTTLE, 1, 2);
				add(out, r, 0.3f, Items.COOKED_PORKCHOP, 1, 3);
				material(out, r, level, 0.5f, Material.BLE_DORE, Material.EPICE_SOLAIRE, Material.VIANDE_DE_BETE);
				meal(out, r, level, 0.3f);
			}
			case TAVERNE -> {
				add(out, r, 0.6f, Items.BREAD, 2, 6);
				add(out, r, 0.5f, Items.COOKED_BEEF, 1, 4);
				add(out, r, 0.4f, Items.HONEY_BOTTLE, 1, 3);
				add(out, r, 0.3f, Items.GLASS_BOTTLE, 1, 4);
				meal(out, r, level, 0.5f);
				potion(out, r, level, 0.3f);
			}
			case FORGE -> {
				add(out, r, 0.7f, Items.COAL, 3, 12);
				add(out, r, 0.6f, Items.IRON_INGOT, 1, 5);
				add(out, r, 0.4f, Items.IRON_NUGGET, 3, 12);
				add(out, r, 0.2f, Items.GOLD_INGOT, 1, 2);
				add(out, r, 0.15f, Items.DIAMOND, 1, 1);
				gear(out, r, level, 0.35f, true, 0);
			}
			case BIBLIOTHEQUE -> {
				add(out, r, 0.7f, Items.BOOK, 1, 4);
				add(out, r, 0.5f, Items.PAPER, 2, 8);
				add(out, r, 0.3f, Items.INK_SAC, 1, 3);
				add(out, r, 0.3f, Items.FEATHER, 1, 4);
				add(out, r, 0.08f, Items.EXPERIENCE_BOTTLE, 1, 3);
				material(out, r, level, 0.25f, Material.PARCHEMIN_INTERDIT);
				potion(out, r, level, 0.3f);
			}
			case BOUTIQUE -> {
				add(out, r, 0.5f, Items.EMERALD, 1, 4);
				add(out, r, 0.4f, Items.LEATHER, 1, 5);
				add(out, r, 0.3f, Items.ARROW, 4, 16);
				potion(out, r, level, 0.4f);
				anyMaterial(out, r, level, 2);
			}
			case EXPLORATEUR -> {
				add(out, r, 0.6f, Items.TORCH, 4, 16);
				add(out, r, 0.5f, Items.COOKED_COD, 2, 5);
				add(out, r, 0.4f, Items.STRING, 2, 6);
				add(out, r, 0.3f, Items.COMPASS, 1, 1);
				add(out, r, 0.4f, Items.AMETHYST_SHARD, 2, 6);
				potion(out, r, level, 0.6f);
				anyMaterial(out, r, level, 2);
				gear(out, r, level, 0.4f, false, 10);
				bag(out, r, 0.15f, LootBags.Tier.SAC);
			}
			case BRIGANDS -> {
				add(out, r, 0.5f, Items.EMERALD, 2, 7);
				add(out, r, 0.5f, Items.ARROW, 6, 20);
				add(out, r, 0.3f, Items.GOLD_NUGGET, 3, 12);
				add(out, r, 0.4f, Items.COOKED_MUTTON, 1, 4);
				material(out, r, level, 0.7f, Material.INSIGNE_DE_BRIGAND, Material.LAME_EBRECHEE);
				gear(out, r, level, 0.5f, true, 15);
				bag(out, r, 0.15f, LootBags.Tier.SAC);
			}
			case CRYPTE -> {
				add(out, r, 0.6f, Items.BONE, 2, 8);
				add(out, r, 0.4f, Items.CANDLE, 1, 4);
				add(out, r, 0.3f, Items.GOLD_INGOT, 1, 3);
				add(out, r, 0.1f, Items.GOLDEN_APPLE, 1, 1);
				material(out, r, level, 0.6f, Material.BANDELETTES, Material.CHAIR_PUTRIDE, Material.COEUR_DE_GOULE);
				gear(out, r, level, 0.6f, false, 25);
				bag(out, r, 0.2f, LootBags.Tier.SAC);
			}
			case TRESOR -> {
				add(out, r, 0.8f, Items.GOLD_INGOT, 2, 6);
				add(out, r, 0.4f, Items.DIAMOND, 1, 3);
				add(out, r, 0.4f, Items.EMERALD, 3, 10);
				gear(out, r, level, 1f, false, 60);
				gear(out, r, level, 0.4f, false, 60);
				bag(out, r, 0.4f, LootBags.Tier.COFFRET);
				if (r.nextFloat() < 0.15f) {
					ItemStack u = FreeGear.randomUnique(level, r);
					if (!u.isEmpty()) out.add(u);
				}
			}
		}
		return out;
	}

	private static void add(List<ItemStack> out, RandomSource r, float p, Item item, int min, int max) {
		if (r.nextFloat() < p) out.add(new ItemStack(item, min + r.nextInt(max - min + 1)));
	}

	/** Un des matériaux donnés (s'ils sont de la tranche de niveau, ou communs). */
	private static void material(List<ItemStack> out, RandomSource r, int level, float p, Material... mats) {
		if (r.nextFloat() >= p) return;
		List<Material> ok = new ArrayList<>();
		for (Material m : mats) if (m.level <= level + 5 || m.rarity == ItemRarity.COMMUN) ok.add(m);
		if (ok.isEmpty()) return;
		Material m = ok.get(r.nextInt(ok.size()));
		out.add(new ItemStack(Materials.item(m), 1 + (m.rarity == ItemRarity.COMMUN ? r.nextInt(4) : 0)));
	}

	/** {@code n} matériaux au hasard de la tranche de niveau. */
	private static void anyMaterial(List<ItemStack> out, RandomSource r, int level, int n) {
		List<Material> mats = new ArrayList<>();
		for (Material m : Material.values()) if (m.level <= level && m.level >= level - 30 && m.rarity.ordinal() <= ItemRarity.RARE.ordinal()) mats.add(m);
		for (int k = 0; k < n && !mats.isEmpty(); k++) {
			Material m = mats.get(r.nextInt(mats.size()));
			out.add(new ItemStack(Materials.item(m), 1 + (m.rarity == ItemRarity.COMMUN ? r.nextInt(3) : 0)));
		}
	}

	private static void potion(List<ItemStack> out, RandomSource r, int level, float p) {
		var pots = com.carlostm2.rpgmod.prof.Recipes.POTIONS;
		if (!pots.isEmpty() && r.nextFloat() < p) out.add(new ItemStack(pots.get(r.nextInt(Math.min(pots.size(), 2 + level / 15))), 1 + r.nextInt(2)));
	}

	private static void meal(List<ItemStack> out, RandomSource r, int level, float p) {
		var meals = com.carlostm2.rpgmod.prof.Recipes.MEALS;
		if (!meals.isEmpty() && r.nextFloat() < p) out.add(new ItemStack(meals.get(r.nextInt(Math.min(meals.size(), 1 + level / 12))), 1 + r.nextInt(2)));
	}

	private static void bag(List<ItemStack> out, RandomSource r, float p, LootBags.Tier tier) {
		if (r.nextFloat() < p) out.add(LootBags.stack(tier));
	}

	/** Un équipement avec rareté tirée (bonus de chance {@code luck}) ; {@code weapon} : arme seulement. */
	private static void gear(List<ItemStack> out, RandomSource r, int level, float p, boolean weapon, int luck) {
		if (r.nextFloat() >= p) return;
		ItemRarity rarity = Loot.rollRarity(r, level, luck);
		int lv = Math.max(1, Math.min(com.carlostm2.rpgmod.rpg.Progression.MAX_LEVEL, level + r.nextInt(4) - 2));
		float f = weapon ? 1f : r.nextFloat();
		ItemStack st;
		if (f < 0.3f) st = FreeGear.armor(r.nextInt(4), lv, rarity, r);
		else if (f < 0.5f) {
			var jewels = Equipment.allJewels();
			st = Equipment.createJewel(jewels.get(r.nextInt(jewels.size())), lv, rarity, r);
		} else {
			WeaponKind[] kinds = WeaponKind.values();
			st = RpgItems.create(kinds[r.nextInt(kinds.length)], lv, rarity, r);
		}
		if (!st.isEmpty()) out.add(st);
	}
}
