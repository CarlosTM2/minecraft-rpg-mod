package com.carlostm2.rpgmod.item;

import com.carlostm2.rpgmod.rpg.Element;
import com.carlostm2.rpgmod.rpg.ElementStats;
import net.minecraft.util.RandomSource;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Profils de caractéristiques à la Dofus : chaque panoplie a ses lignes fixes (son identité), et chaque pièce les
 * tire dans une fourchette (« jet » minimum à maximum) qui dépend du niveau, de la rareté et de l'emplacement. Les
 * lignes aléatoires de rareté s'y ajoutent ensuite (« lignes exotiques »).
 * <p>
 * Caractéristiques secondaires propres aux équipements : critique (%), renvoi de dégâts (%) et prospection (butin).
 */
public final class ItemProfiles {
	private ItemProfiles() {
	}

	public static final String CRITIQUE = "CRITIQUE", RENVOI = "RENVOI", PROSPECTION = "PROSPECTION";
	/** Poids d'une ligne selon l'emplacement : casque, plastron, jambières, bottes. */
	static final double[] PIECE = {0.8, 1.2, 1.0, 0.8};

	private static final Map<ArmorSet, Map<String, Double>> PROFILES = new java.util.EnumMap<>(ArmorSet.class);

	private static Map<String, Double> p(Object... kv) {
		Map<String, Double> m = new LinkedHashMap<>();
		for (int i = 0; i < kv.length; i += 2) {
			Object k = kv[i];
			String key = k instanceof com.carlostm2.rpgmod.rpg.Stat s ? s.name() : k instanceof String str ? str : String.valueOf(k);
			m.put(key, ((Number) kv[i + 1]).doubleValue());
		}
		return m;
	}

	private static String d(Element e) {
		return ElementStats.dmgKey(e);
	}

	private static String r(Element e) {
		return ElementStats.resKey(e);
	}

	static {
		PROFILES.put(ArmorSet.VAGABOND, p(com.carlostm2.rpgmod.rpg.Stat.AGILITE, 0.5, com.carlostm2.rpgmod.rpg.Stat.VITALITE, 0.3, PROSPECTION, 0.4));
		PROFILES.put(ArmorSet.CHEVALIER, p(com.carlostm2.rpgmod.rpg.Stat.VITALITE, 0.5, com.carlostm2.rpgmod.rpg.Stat.FORCE, 0.3, RENVOI, 0.4, r(Element.TERRE), 0.3));
		PROFILES.put(ArmorSet.OMBRE, p(com.carlostm2.rpgmod.rpg.Stat.CHANCE, 0.4, com.carlostm2.rpgmod.rpg.Stat.AGILITE, 0.3, CRITIQUE, 0.5, d(Element.OMBRE), 0.3));
		PROFILES.put(ArmorSet.ARCANISTE, p(com.carlostm2.rpgmod.rpg.Stat.INTELLIGENCE, 0.5, com.carlostm2.rpgmod.rpg.Stat.SAGESSE, 0.3, d(Element.FOUDRE), 0.3, r(Element.LUMIERE), 0.3));
		PROFILES.put(ArmorSet.PELERIN, p(com.carlostm2.rpgmod.rpg.Stat.SAGESSE, 0.5, com.carlostm2.rpgmod.rpg.Stat.VITALITE, 0.3, r(Element.FEU), 0.3, PROSPECTION, 0.3));
		PROFILES.put(ArmorSet.INGENIEUR, p(com.carlostm2.rpgmod.rpg.Stat.FORCE, 0.4, com.carlostm2.rpgmod.rpg.Stat.INTELLIGENCE, 0.3, CRITIQUE, 0.3, d(Element.FOUDRE), 0.3));
		PROFILES.put(ArmorSet.TEMPETE, p(com.carlostm2.rpgmod.rpg.Stat.AGILITE, 0.4, com.carlostm2.rpgmod.rpg.Stat.INTELLIGENCE, 0.3, d(Element.VENT), 0.4, r(Element.FOUDRE), 0.3));
		PROFILES.put(ArmorSet.DRAGON, p(com.carlostm2.rpgmod.rpg.Stat.FORCE, 0.5, com.carlostm2.rpgmod.rpg.Stat.VITALITE, 0.3, d(Element.FEU), 0.4, r(Element.FEU), 0.3));
		PROFILES.put(ArmorSet.CELESTE, p(com.carlostm2.rpgmod.rpg.Stat.SAGESSE, 0.4, com.carlostm2.rpgmod.rpg.Stat.INTELLIGENCE, 0.3, d(Element.LUMIERE), 0.4, r(Element.OMBRE), 0.3));
		PROFILES.put(ArmorSet.ABYSSE, p(com.carlostm2.rpgmod.rpg.Stat.CHANCE, 0.4, com.carlostm2.rpgmod.rpg.Stat.FORCE, 0.3, d(Element.OMBRE), 0.4, RENVOI, 0.3));
		PROFILES.put(ArmorSet.EVEIL, p(com.carlostm2.rpgmod.rpg.Stat.VITALITE, 0.5, com.carlostm2.rpgmod.rpg.Stat.FORCE, 0.3, r(Element.TERRE), 0.3, RENVOI, 0.3));
		PROFILES.put(ArmorSet.ASTRAL, p(com.carlostm2.rpgmod.rpg.Stat.INTELLIGENCE, 0.5, com.carlostm2.rpgmod.rpg.Stat.SAGESSE, 0.3, d(Element.LUMIERE), 0.3, CRITIQUE, 0.3));
		PROFILES.put(ArmorSet.CHRONOS, p(com.carlostm2.rpgmod.rpg.Stat.AGILITE, 0.5, com.carlostm2.rpgmod.rpg.Stat.CHANCE, 0.3, d(Element.FOUDRE), 0.3, PROSPECTION, 0.3));
		PROFILES.put(ArmorSet.ECLIPSE, p(com.carlostm2.rpgmod.rpg.Stat.FORCE, 0.5, com.carlostm2.rpgmod.rpg.Stat.AGILITE, 0.2, d(Element.OMBRE), 0.3, CRITIQUE, 0.4));
		PROFILES.put(ArmorSet.SERAPHIN, p(com.carlostm2.rpgmod.rpg.Stat.SAGESSE, 0.4, com.carlostm2.rpgmod.rpg.Stat.VITALITE, 0.4, d(Element.LUMIERE), 0.3, r(Element.OMBRE), 0.3, PROSPECTION, 0.2));
	}

	/** Lignes fixes d'une panoplie (les petites panoplies : leur caractéristique, plus de la vitalité). */
	public static Map<String, Double> of(ArmorSet set) {
		Map<String, Double> m = PROFILES.get(set);
		if (m != null) return m;
		String main = set.bonus2Stat.name();
		String second = set.bonus2Stat == com.carlostm2.rpgmod.rpg.Stat.VITALITE ? com.carlostm2.rpgmod.rpg.Stat.FORCE.name() : com.carlostm2.rpgmod.rpg.Stat.VITALITE.name();
		Map<String, Double> def = new LinkedHashMap<>();
		def.put(main, 0.6);
		def.put(second, 0.4);
		return def;
	}

	/** Valeur de référence d'une ligne de poids 1 (avant rareté et emplacement). */
	static double unit(String key, int level) {
		if (key.equals(CRITIQUE)) return 1 + level / 40.0;
		if (key.equals(RENVOI)) return 1 + level / 50.0;
		if (key.equals(PROSPECTION)) return 2 + level / 10.0;
		if (key.startsWith("DEG_")) return 5 + level / 5.0;
		if (key.startsWith("RES_")) return 4 + level / 6.0;
		return 1 + level / 4.0;
	}

	/** Fourchette du jet : minimum et maximum de la ligne pour cette pièce. */
	public static int[] range(String key, double weight, int piece, int level, ItemRarity rarity) {
		double v = 1.6 * unit(key, level) * weight * PIECE[Math.max(0, Math.min(3, piece))] * rarity.power;
		return new int[]{Math.max(1, (int) Math.round(v * 0.8)), Math.max(1, (int) Math.round(v))};
	}

	/** Tire les lignes fixes d'une pièce. */
	public static void roll(Map<String, Integer> out, ArmorSet set, int piece, int level, ItemRarity rarity, RandomSource random) {
		for (var e : of(set).entrySet()) {
			int[] r = range(e.getKey(), e.getValue(), piece, level, rarity);
			int v = random == null ? r[1] : r[0] + random.nextInt(r[1] - r[0] + 1);
			out.merge(e.getKey(), v, Integer::sum);
		}
	}

	/** Ligne secondaire fixe de chaque gemme de bijou. */
	public static String gemLine(Jewel.Gem g) {
		return switch (g) {
			case RUBIS -> CRITIQUE;
			case EMERAUDE -> ElementStats.dmgKey(Element.VENT);
			case SAPHIR -> ElementStats.dmgKey(Element.EAU);
			case AMBRE -> RENVOI;
			case AMETHYSTE -> ElementStats.resKey(Element.OMBRE);
			case TOPAZE -> PROSPECTION;
		};
	}

	/** Lignes « naturelles » d'un équipement et leur fourchette (vide si l'objet n'en a pas). */
	public static Map<String, int[]> natural(net.minecraft.world.item.ItemStack st) {
		Map<String, int[]> out = new LinkedHashMap<>();
		RpgItemData d = st.get(RpgItems.DATA);
		if (d == null) return out;
		ArmorSet set = Equipment.setOf(st);
		var eq = st.get(net.minecraft.core.component.DataComponents.EQUIPPABLE);
		int piece = -1;
		if (eq != null) for (int k = 0; k < 4; k++) if (Equipment.ARMOR_SLOTS[k] == eq.slot()) piece = k;
		if (set != null && piece >= 0) {
			for (var e : of(set).entrySet()) out.put(e.getKey(), range(e.getKey(), e.getValue(), piece, d.level(), d.rarityEnum()));
			return out;
		}
		Jewel.Gem gem = Equipment.jewelGem(st);
		if (gem != null) {
			int main = Math.max(1, Math.round((2 + d.level() / 3f) * d.rarityEnum().power));
			out.put(gem.stat.name(), new int[]{(int) Math.round(main * 0.8), main});
			String sec = gemLine(gem);
			out.put(sec, range(sec, 0.5, 1, d.level(), d.rarityEnum()));
		}
		return out;
	}

	public static String label(String key) {
		return switch (key) {
			case CRITIQUE -> "% de critique";
			case RENVOI -> "% de renvoi de dégâts";
			case PROSPECTION -> "Prospection";
			default -> null;
		};
	}
}
