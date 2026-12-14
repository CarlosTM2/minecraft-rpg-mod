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

	public static final String PUISSANCE = "PUISSANCE";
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

	private static String pt(Element e) {
		return ElementStats.ptsKey(e);
	}

	private static String r(Element e) {
		return ElementStats.resKey(e);
	}

	static {
		PROFILES.put(ArmorSet.VAGABOND, p(com.carlostm2.rpgmod.rpg.Stat.AGILITE, 0.5, com.carlostm2.rpgmod.rpg.Stat.VITALITE, 0.3, PROSPECTION, 0.4));
		PROFILES.put(ArmorSet.CHEVALIER, p(com.carlostm2.rpgmod.rpg.Stat.VITALITE, 0.5, com.carlostm2.rpgmod.rpg.Stat.FORCE, 0.3, RENVOI, 0.4, r(Element.TERRE), 0.3));
		PROFILES.put(ArmorSet.OMBRE, p(com.carlostm2.rpgmod.rpg.Stat.CHANCE, 0.4, com.carlostm2.rpgmod.rpg.Stat.AGILITE, 0.3, CRITIQUE, 0.5, d(Element.OMBRE), 0.3, pt(Element.OMBRE), 0.3));
		PROFILES.put(ArmorSet.ARCANISTE, p(com.carlostm2.rpgmod.rpg.Stat.INTELLIGENCE, 0.5, com.carlostm2.rpgmod.rpg.Stat.SAGESSE, 0.3, d(Element.FOUDRE), 0.3, r(Element.LUMIERE), 0.3));
		PROFILES.put(ArmorSet.PELERIN, p(com.carlostm2.rpgmod.rpg.Stat.SAGESSE, 0.5, com.carlostm2.rpgmod.rpg.Stat.VITALITE, 0.3, r(Element.FEU), 0.3, PROSPECTION, 0.3));
		PROFILES.put(ArmorSet.INGENIEUR, p(com.carlostm2.rpgmod.rpg.Stat.FORCE, 0.4, com.carlostm2.rpgmod.rpg.Stat.INTELLIGENCE, 0.3, CRITIQUE, 0.3, d(Element.FOUDRE), 0.3));
		PROFILES.put(ArmorSet.TEMPETE, p(com.carlostm2.rpgmod.rpg.Stat.AGILITE, 0.4, com.carlostm2.rpgmod.rpg.Stat.INTELLIGENCE, 0.3, d(Element.VENT), 0.4, r(Element.FOUDRE), 0.3, pt(Element.VENT), 0.3));
		PROFILES.put(ArmorSet.GLACIER, p(com.carlostm2.rpgmod.rpg.Stat.CHANCE, 0.5, com.carlostm2.rpgmod.rpg.Stat.VITALITE, 0.3, d(Element.EAU), 0.4, pt(Element.EAU), 0.4, r(Element.EAU), 0.3));
		PROFILES.put(ArmorSet.TITAN, p(com.carlostm2.rpgmod.rpg.Stat.FORCE, 0.5, com.carlostm2.rpgmod.rpg.Stat.VITALITE, 0.4, pt(Element.TERRE), 0.4, PUISSANCE, 0.3, r(Element.TERRE), 0.3));
		PROFILES.put(ArmorSet.SPECTRE, p(com.carlostm2.rpgmod.rpg.Stat.VITALITE, 0.5, com.carlostm2.rpgmod.rpg.Stat.SAGESSE, 0.3, d(Element.OMBRE), 0.4, pt(Element.OMBRE), 0.4));
		PROFILES.put(ArmorSet.TONNERRE, p(com.carlostm2.rpgmod.rpg.Stat.DEXTERITE, 0.5, com.carlostm2.rpgmod.rpg.Stat.AGILITE, 0.3, d(Element.FOUDRE), 0.4, pt(Element.FOUDRE), 0.4, CRITIQUE, 0.3));
		PROFILES.put(ArmorSet.ASCENDANT, p(com.carlostm2.rpgmod.rpg.Stat.SAGESSE, 0.4, com.carlostm2.rpgmod.rpg.Stat.INTELLIGENCE, 0.4, PUISSANCE, 0.5, r(Element.LUMIERE), 0.3));
		PROFILES.put(ArmorSet.DRAGON, p(com.carlostm2.rpgmod.rpg.Stat.FORCE, 0.5, com.carlostm2.rpgmod.rpg.Stat.VITALITE, 0.3, d(Element.FEU), 0.4, r(Element.FEU), 0.3, pt(Element.FEU), 0.3));
		PROFILES.put(ArmorSet.CELESTE, p(com.carlostm2.rpgmod.rpg.Stat.SAGESSE, 0.4, com.carlostm2.rpgmod.rpg.Stat.INTELLIGENCE, 0.3, d(Element.LUMIERE), 0.4, r(Element.OMBRE), 0.3));
		PROFILES.put(ArmorSet.ABYSSE, p(com.carlostm2.rpgmod.rpg.Stat.CHANCE, 0.4, com.carlostm2.rpgmod.rpg.Stat.FORCE, 0.3, d(Element.OMBRE), 0.4, RENVOI, 0.3));
		PROFILES.put(ArmorSet.EVEIL, p(com.carlostm2.rpgmod.rpg.Stat.VITALITE, 0.5, com.carlostm2.rpgmod.rpg.Stat.FORCE, 0.3, r(Element.TERRE), 0.3, RENVOI, 0.3));
		PROFILES.put(ArmorSet.ASTRAL, p(com.carlostm2.rpgmod.rpg.Stat.INTELLIGENCE, 0.5, com.carlostm2.rpgmod.rpg.Stat.SAGESSE, 0.3, d(Element.LUMIERE), 0.3, CRITIQUE, 0.3));
		PROFILES.put(ArmorSet.CHRONOS, p(com.carlostm2.rpgmod.rpg.Stat.AGILITE, 0.5, com.carlostm2.rpgmod.rpg.Stat.CHANCE, 0.3, d(Element.FOUDRE), 0.3, PROSPECTION, 0.3));
		PROFILES.put(ArmorSet.ECLIPSE, p(com.carlostm2.rpgmod.rpg.Stat.FORCE, 0.5, com.carlostm2.rpgmod.rpg.Stat.AGILITE, 0.2, d(Element.OMBRE), 0.3, CRITIQUE, 0.4));
		PROFILES.put(ArmorSet.BRASIER, p(com.carlostm2.rpgmod.rpg.Stat.FORCE, 0.5, com.carlostm2.rpgmod.rpg.Stat.VITALITE, 0.3, d(Element.FEU), 0.4, r(Element.FEU), 0.3));
		PROFILES.put(ArmorSet.SANG_NOIR, p(com.carlostm2.rpgmod.rpg.Stat.VITALITE, 0.5, com.carlostm2.rpgmod.rpg.Stat.FORCE, 0.3, RENVOI, 0.4, r(Element.OMBRE), 0.3));
		PROFILES.put(ArmorSet.NEANT, p(com.carlostm2.rpgmod.rpg.Stat.INTELLIGENCE, 0.5, com.carlostm2.rpgmod.rpg.Stat.SAGESSE, 0.3, d(Element.OMBRE), 0.4, CRITIQUE, 0.2));
		PROFILES.put(ArmorSet.ETHER, p(com.carlostm2.rpgmod.rpg.Stat.AGILITE, 0.5, com.carlostm2.rpgmod.rpg.Stat.CHANCE, 0.3, d(Element.VENT), 0.3, CRITIQUE, 0.4));
		PROFILES.put(ArmorSet.CORSAIRE, p(com.carlostm2.rpgmod.rpg.Stat.AGILITE, 0.5, com.carlostm2.rpgmod.rpg.Stat.CHANCE, 0.3, PROSPECTION, 0.5));
		PROFILES.put(ArmorSet.DRUIDE, p(com.carlostm2.rpgmod.rpg.Stat.SAGESSE, 0.5, com.carlostm2.rpgmod.rpg.Stat.VITALITE, 0.3, r(Element.TERRE), 0.4));
		PROFILES.put(ArmorSet.SAMOURAI, p(com.carlostm2.rpgmod.rpg.Stat.FORCE, 0.5, com.carlostm2.rpgmod.rpg.Stat.AGILITE, 0.3, CRITIQUE, 0.4));
		PROFILES.put(ArmorSet.NECROMANCIEN, p(com.carlostm2.rpgmod.rpg.Stat.INTELLIGENCE, 0.5, com.carlostm2.rpgmod.rpg.Stat.VITALITE, 0.3, d(Element.OMBRE), 0.4));
		PROFILES.put(ArmorSet.FORGERON, p(com.carlostm2.rpgmod.rpg.Stat.VITALITE, 0.5, com.carlostm2.rpgmod.rpg.Stat.FORCE, 0.3, RENVOI, 0.3));
		PROFILES.put(ArmorSet.SEIGNEUR_DE_GUERRE, p(com.carlostm2.rpgmod.rpg.Stat.FORCE, 0.6, com.carlostm2.rpgmod.rpg.Stat.VITALITE, 0.3, CRITIQUE, 0.2));
		PROFILES.put(ArmorSet.BASTION, p(com.carlostm2.rpgmod.rpg.Stat.VITALITE, 0.6, com.carlostm2.rpgmod.rpg.Stat.FORCE, 0.2, RENVOI, 0.4));
		PROFILES.put(ArmorSet.LAME_NUIT, p(com.carlostm2.rpgmod.rpg.Stat.AGILITE, 0.6, com.carlostm2.rpgmod.rpg.Stat.CHANCE, 0.2, CRITIQUE, 0.4));
		PROFILES.put(ArmorSet.MAITRE_DU_TEMPLE, p(com.carlostm2.rpgmod.rpg.Stat.SAGESSE, 0.5, com.carlostm2.rpgmod.rpg.Stat.AGILITE, 0.3, com.carlostm2.rpgmod.rpg.Stat.VITALITE, 0.2));
		PROFILES.put(ArmorSet.TRAQUEUR, p(com.carlostm2.rpgmod.rpg.Stat.AGILITE, 0.6, CRITIQUE, 0.3, PROSPECTION, 0.2));
		PROFILES.put(ArmorSet.ARCHIMAGE, p(com.carlostm2.rpgmod.rpg.Stat.INTELLIGENCE, 0.6, com.carlostm2.rpgmod.rpg.Stat.SAGESSE, 0.3, CRITIQUE, 0.2));
		PROFILES.put(ArmorSet.HOPLITE, p(com.carlostm2.rpgmod.rpg.Stat.FORCE, 0.5, com.carlostm2.rpgmod.rpg.Stat.AGILITE, 0.3, com.carlostm2.rpgmod.rpg.Stat.VITALITE, 0.2));
		PROFILES.put(ArmorSet.MOISSONNEUR, p(com.carlostm2.rpgmod.rpg.Stat.CHANCE, 0.5, com.carlostm2.rpgmod.rpg.Stat.FORCE, 0.3, d(Element.OMBRE), 0.3));
		PROFILES.put(ArmorSet.CHAMAN, p(com.carlostm2.rpgmod.rpg.Stat.SAGESSE, 0.5, com.carlostm2.rpgmod.rpg.Stat.INTELLIGENCE, 0.3, d(Element.TERRE), 0.3));
		PROFILES.put(ArmorSet.ARTIFICIER, p(com.carlostm2.rpgmod.rpg.Stat.INTELLIGENCE, 0.5, com.carlostm2.rpgmod.rpg.Stat.FORCE, 0.3, d(Element.FOUDRE), 0.3));
		PROFILES.put(ArmorSet.SERAPHIN, p(com.carlostm2.rpgmod.rpg.Stat.SAGESSE, 0.4, com.carlostm2.rpgmod.rpg.Stat.VITALITE, 0.4, d(Element.LUMIERE), 0.3, r(Element.OMBRE), 0.3, PROSPECTION, 0.2));
	}

	private static final Map<WeaponKind, Map<String, Double>> WEAPONS = new java.util.EnumMap<>(WeaponKind.class);

	static {
		var F = com.carlostm2.rpgmod.rpg.Stat.FORCE;
		var A = com.carlostm2.rpgmod.rpg.Stat.AGILITE;
		var I = com.carlostm2.rpgmod.rpg.Stat.INTELLIGENCE;
		var V = com.carlostm2.rpgmod.rpg.Stat.VITALITE;
		var W = com.carlostm2.rpgmod.rpg.Stat.SAGESSE;
		var C = com.carlostm2.rpgmod.rpg.Stat.CHANCE;
		WEAPONS.put(WeaponKind.EPEE, p(F, 0.5, CRITIQUE, 0.3));
		WEAPONS.put(WeaponKind.KATANA, p(A, 0.4, CRITIQUE, 0.5));
		WEAPONS.put(WeaponKind.HACHE, p(F, 0.6, V, 0.3));
		WEAPONS.put(WeaponKind.MASSE, p(V, 0.5, RENVOI, 0.3));
		WEAPONS.put(WeaponKind.BOUCLIER, p(V, 0.6, RENVOI, 0.4));
		WEAPONS.put(WeaponKind.DAGUES, p(A, 0.5, CRITIQUE, 0.4));
		WEAPONS.put(WeaponKind.GANTELETS, p(A, 0.4, F, 0.3, CRITIQUE, 0.2));
		WEAPONS.put(WeaponKind.BATON_COMBAT, p(W, 0.4, A, 0.3));
		WEAPONS.put(WeaponKind.ARC, p(A, 0.5, PROSPECTION, 0.3));
		WEAPONS.put(WeaponKind.ARBALETE, p(A, 0.4, CRITIQUE, 0.4));
		WEAPONS.put(WeaponKind.BATON_MAGE, p(I, 0.6, W, 0.3));
		WEAPONS.put(WeaponKind.GRIMOIRE, p(I, 0.5, W, 0.4));
		WEAPONS.put(WeaponKind.LANCE, p(F, 0.4, A, 0.3));
		WEAPONS.put(WeaponKind.HALLEBARDE, p(F, 0.6, r(Element.TERRE), 0.3));
		WEAPONS.put(WeaponKind.FAUX, p(F, 0.4, C, 0.4));
		WEAPONS.put(WeaponKind.ORBE, p(I, 0.5, C, 0.3));
		WEAPONS.put(WeaponKind.TOTEM, p(W, 0.5, V, 0.3));
		WEAPONS.put(WeaponKind.PISTOLET, p(I, 0.4, CRITIQUE, 0.4));
		WEAPONS.put(WeaponKind.CLE_MARTEAU, p(F, 0.5, RENVOI, 0.3));
		WEAPONS.put(WeaponKind.CLAYMORE, p(F, 0.7, V, 0.2));
		WEAPONS.put(WeaponKind.RAPIERE, p(A, 0.4, C, 0.2, CRITIQUE, 0.4));
		WEAPONS.put(WeaponKind.SCEPTRE, p(I, 0.5, W, 0.2, d(Element.LUMIERE), 0.3));
		WEAPONS.put(WeaponKind.MARTEAU, p(V, 0.4, F, 0.3, RENVOI, 0.3));
		WEAPONS.put(WeaponKind.TRIDENT, p(F, 0.4, C, 0.3, d(Element.EAU), 0.3, pt(Element.EAU), 0.3));
		WEAPONS.put(WeaponKind.FLEAU, p(V, 0.4, F, 0.4, RENVOI, 0.2));
		WEAPONS.put(WeaponKind.CIMETERRE, p(A, 0.5, C, 0.3, PROSPECTION, 0.3));
		WEAPONS.put(WeaponKind.KUSARIGAMA, p(F, 0.3, com.carlostm2.rpgmod.rpg.Stat.DEXTERITE, 0.4, CRITIQUE, 0.3, pt(Element.FOUDRE), 0.2));
	}

	/** Lignes fixes d'un type d'arme (comme les armes de Dofus : chaque arme a ses caractéristiques propres). */
	public static Map<String, Double> of(WeaponKind k) {
		return WEAPONS.getOrDefault(k, Map.of());
	}

	/** Tire les lignes fixes d'une arme (poids d'emplacement du plastron). */
	public static void rollWeapon(Map<String, Integer> out, WeaponKind k, int level, ItemRarity rarity, RandomSource random) {
		for (var e : of(k).entrySet()) {
			int[] r = range(e.getKey(), e.getValue(), 1, level, rarity);
			out.merge(e.getKey(), random == null ? r[1] : r[0] + random.nextInt(r[1] - r[0] + 1), Integer::sum);
		}
	}

	// ------------------------------------------------------------------ panoplies de classe

	private static final Map<ArmorSet, com.carlostm2.rpgmod.rpg.RpgClass> CLASS_SETS = new java.util.EnumMap<>(ArmorSet.class);

	static {
		CLASS_SETS.put(ArmorSet.SEIGNEUR_DE_GUERRE, com.carlostm2.rpgmod.rpg.RpgClass.GUERRIER);
		CLASS_SETS.put(ArmorSet.BASTION, com.carlostm2.rpgmod.rpg.RpgClass.GARDIEN);
		CLASS_SETS.put(ArmorSet.LAME_NUIT, com.carlostm2.rpgmod.rpg.RpgClass.VOLEUR);
		CLASS_SETS.put(ArmorSet.MAITRE_DU_TEMPLE, com.carlostm2.rpgmod.rpg.RpgClass.MOINE);
		CLASS_SETS.put(ArmorSet.TRAQUEUR, com.carlostm2.rpgmod.rpg.RpgClass.CHASSEUR);
		CLASS_SETS.put(ArmorSet.ARCHIMAGE, com.carlostm2.rpgmod.rpg.RpgClass.MAGE);
		CLASS_SETS.put(ArmorSet.HOPLITE, com.carlostm2.rpgmod.rpg.RpgClass.LANCIER);
		CLASS_SETS.put(ArmorSet.MOISSONNEUR, com.carlostm2.rpgmod.rpg.RpgClass.FAUCHEUR);
		CLASS_SETS.put(ArmorSet.CHAMAN, com.carlostm2.rpgmod.rpg.RpgClass.INVOCATEUR);
		CLASS_SETS.put(ArmorSet.ARTIFICIER, com.carlostm2.rpgmod.rpg.RpgClass.MECANICIEN);
	}

	/** Classe d'une panoplie de classe, ou null. */
	public static com.carlostm2.rpgmod.rpg.RpgClass classOf(ArmorSet s) {
		return s == null ? null : CLASS_SETS.get(s);
	}

	public static ArmorSet classSet(com.carlostm2.rpgmod.rpg.RpgClass c) {
		for (var e : CLASS_SETS.entrySet()) if (e.getValue() == c) return e.getKey();
		return null;
	}

	/** Le bonus de panoplie s'applique-t-il à ce joueur ? (classe principale ou deuxième classe) */
	public static boolean setAppliesTo(net.minecraft.world.entity.player.Player p, ArmorSet s) {
		var c = classOf(s);
		if (c == null) return true;
		var d = com.carlostm2.rpgmod.rpg.RpgAttachments.get(p);
		return d.clazz().orElse(null) == c || com.carlostm2.rpgmod.rpg.RpgAttachments.secondClass(p).orElse(null) == c;
	}

	/**
	 * Ligne de sort fixe d'une pièce de panoplie de classe : chaque emplacement vise un sort différent de la classe,
	 * en alternant recharge et dégâts. {@code slot} : 0-3 pour les armures, 4 et plus pour les bijoux.
	 */
	public static void classSpellLine(Map<String, Integer> out, ArmorSet set, int slot, ItemRarity rarity) {
		var c = classOf(set);
		if (c == null) return;
		var spells = new java.util.ArrayList<>(com.carlostm2.rpgmod.spell.Spells.of(c));
		spells.removeIf(com.carlostm2.rpgmod.spell.kit.UtilitySpells::isUtility);
		if (spells.isEmpty()) return;
		var sp = spells.get(Math.floorMod(slot * 2 + 1, spells.size()));
		int bonus = Math.max(0, rarity.ordinal() - ItemRarity.RARE.ordinal());
		boolean cd = slot % 2 == 0 || sp.baseDamage() <= 0;
		if (cd) out.merge(SORT_CD + sp.id(), 12 + 2 * bonus, Integer::sum);
		else out.merge(SORT_DMG + sp.id(), 15 + 3 * bonus, Integer::sum);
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
			case JASPE -> ElementStats.dmgKey(Element.FOUDRE);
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
		WeaponKind wk = RpgItems.kindOf(st);
		if (wk != null && !of(wk).isEmpty()) {
			for (var e : of(wk).entrySet()) out.put(e.getKey(), range(e.getKey(), e.getValue(), 1, d.level(), d.rarityEnum()));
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

	// ------------------------------------------------------------------ lignes de sort (objets de classe à la Dofus)

	public static final String SORT_CD = "SORT_CD:", SORT_DMG = "SORT_DMG:";

	/**
	 * Ligne de sort : à partir d'épique, 30 % des armures et bijoux reçoivent une ligne qui renforce un sort précis
	 * d'une classe (moins de recharge ou plus de dégâts), comme les objets de classe de Dofus.
	 */
	public static void maybeSpellLine(Map<String, Integer> out, int level, ItemRarity rarity, RandomSource random) {
		if (random == null || rarity.ordinal() < ItemRarity.EPIQUE.ordinal() || random.nextFloat() >= 0.3f) return;
		var classes = com.carlostm2.rpgmod.rpg.RpgClass.values();
		var cls = classes[random.nextInt(classes.length)];
		java.util.List<com.carlostm2.rpgmod.spell.Spell> pool = new java.util.ArrayList<>();
		for (var s : com.carlostm2.rpgmod.spell.Spells.of(cls)) if (!s.ultimate() && s.level() <= Math.max(1, level)) pool.add(s);
		if (pool.isEmpty()) return;
		var sp = pool.get(random.nextInt(pool.size()));
		int bonus = rarity.ordinal() - ItemRarity.EPIQUE.ordinal();
		boolean cd = sp.baseDamage() <= 0 || random.nextBoolean();
		if (cd) out.put(SORT_CD + sp.id(), 8 + 2 * bonus + random.nextInt(6));
		else out.put(SORT_DMG + sp.id(), 10 + 3 * bonus + random.nextInt(9));
	}

	/** Somme d'une ligne de sort sur l'équipement porté (en %). */
	public static int spellBonus(net.minecraft.world.entity.player.Player p, String prefix, String spellId) {
		return ElementStats.gear(p, prefix + spellId);
	}

	/** Texte d'une ligne de sort, ou null si la clé n'en est pas une. */
	public static String spellLine(String key, int v) {
		boolean cd = key.startsWith(SORT_CD);
		if (!cd && !key.startsWith(SORT_DMG)) return null;
		var sp = com.carlostm2.rpgmod.spell.Spells.get(key.substring(key.indexOf(':') + 1));
		if (sp == null) return null;
		return sp.name() + " : " + (cd ? "-" + v + " % de recharge" : "+" + v + " % de dégâts") + " (" + sp.clazz().displayName + ")";
	}

	public static String label(String key) {
		return switch (key) {
			case CRITIQUE -> "% de critique";
			case RENVOI -> "% de renvoi de dégâts";
			case PROSPECTION -> "Prospection";
			case PUISSANCE -> "Puissance (tous les éléments)";
			default -> null;
		};
	}
}
