package com.carlostm2.rpgmod.item;

import com.carlostm2.rpgmod.rpg.Stat;

import java.util.ArrayList;
import java.util.List;

/**
 * Panoplies de 2 à 9 pièces. Chaque panoplie a sa composition (masque) parmi les 9 emplacements :
 * casque, plastron, jambières, bottes, collier, anneau, anneau, bracelet, arme.
 * Bonus : stat à 2 pièces, effet à min(4, taille) pièces, stat doublée à 6 et bonus « complète » (7+ pièces).
 */
public enum ArmorSet {
	// Panoplies complètes de 9 pièces.
	VAGABOND("vagabond", "Vagabond", 0xC8A26E, new int[]{1, 3, 2, 1}, Stat.AGILITE, 5, "+10 % de vitesse de déplacement", 1, FULL(), Effect.NONE, 0),
	CHEVALIER("chevalier", "Chevalier", 0xC8CDD7, new int[]{3, 7, 6, 3}, Stat.VITALITE, 10, "-10 % de dégâts reçus", 1, FULL(), Effect.NONE, 0),
	OMBRE("ombre", "Ombre", 0x9650C8, new int[]{2, 5, 4, 2}, Stat.CHANCE, 5, "+10 % de chances de critique", 1, FULL(), Effect.NONE, 0),
	ARCANISTE("arcaniste", "Arcaniste", 0x5A64C8, new int[]{1, 4, 3, 1}, Stat.INTELLIGENCE, 10, "Sorts : -15 % de mana", 1, FULL(), Effect.NONE, 0),
	PELERIN("pelerin", "Pèlerin", 0xF08C32, new int[]{2, 5, 4, 2}, Stat.SAGESSE, 8, "Régénère 1 PV toutes les 3 secondes", 1, FULL(), Effect.NONE, 0),
	INGENIEUR("ingenieur", "Ingénieur", 0xB48C3C, new int[]{2, 6, 5, 2}, Stat.FORCE, 6, "Sorts : -15 % de recharge", 1, FULL(), Effect.NONE, 0),
	TEMPETE("tempete", "Tempête", 0x7FB3D5, new int[]{2, 5, 4, 2}, Stat.AGILITE, 12, "Sorts : +10 % de dégâts", 58, FULL(), Effect.NONE, 0),
	DRAGON("dragon", "Dragon", 0xC0392B, new int[]{4, 8, 7, 4}, Stat.FORCE, 15, "+10 % de dégâts physiques", 71, FULL(), Effect.NONE, 0),
	CELESTE("celeste", "Céleste", 0xF4F6F7, new int[]{3, 6, 5, 3}, Stat.SAGESSE, 15, "+30 % de régénération de mana", 79, FULL(), Effect.NONE, 0),
	ABYSSE("abysse", "Abysse", 0x6C3483, new int[]{3, 7, 6, 3}, Stat.CHANCE, 12, "Vol de vie : 5 % des dégâts infligés", 92, FULL(), Effect.NONE, 0),
	// Ascension (niveaux 100 à 200) : une panoplie complète par matériau d'arme.
	EVEIL("eveil", "Éveil", 0x35A067, new int[]{4, 8, 7, 4}, Stat.VITALITE, 16, null, 112, FULL(), Effect.DEFENSE, 14),
	ASTRAL("astral", "Astral", 0x3C58D8, new int[]{3, 7, 6, 3}, Stat.INTELLIGENCE, 18, null, 131, FULL(), Effect.SORTS, 16),
	CHRONOS("chronos", "Chronos", 0xD8B04A, new int[]{4, 8, 7, 4}, Stat.AGILITE, 18, null, 153, FULL(), Effect.VITESSE, 18),
	ECLIPSE("eclipse", "Éclipse", 0xCF5B1C, new int[]{5, 9, 8, 4}, Stat.FORCE, 22, null, 174, FULL(), Effect.DEGATS, 18),
	SERAPHIN("seraphin", "Séraphin", 0xF2DEA0, new int[]{5, 10, 8, 5}, Stat.SAGESSE, 24, null, 193, FULL(), Effect.VOL_DE_VIE, 7),
	// Panoplies qui comblent les trous de la progression (98, 140, 165, 186, 197).
	GLACIER("glacier", "Glacier", 0x5AA8D4, new int[]{4, 8, 7, 4}, Stat.CHANCE, 14, null, 98, FULL(), Effect.DEFENSE, 12),
	TITAN("titan", "Titan", 0x9A7038, new int[]{5, 9, 8, 4}, Stat.FORCE, 18, null, 140, FULL(), Effect.DEGATS, 16),
	SPECTRE("spectre", "Spectre", 0x8C74B4, new int[]{4, 8, 7, 4}, Stat.VITALITE, 20, null, 165, FULL(), Effect.VOL_DE_VIE, 5),
	TONNERRE("tonnerre", "Tonnerre", 0xB09A22, new int[]{4, 9, 7, 4}, Stat.DEXTERITE, 22, null, 186, FULL(), Effect.CRIT, 14),
	ASCENDANT("ascendant", "Ascendant", 0xE0BC5C, new int[]{5, 10, 8, 5}, Stat.SAGESSE, 26, null, 197, FULL(), Effect.SORTS, 20),
	// Nether et End : panoplies des nouveaux minerais.
	BRASIER("brasier", "Brasier", 0xE8631C, new int[]{4, 8, 7, 4}, Stat.FORCE, 18, null, 105, FULL(), Effect.DEGATS, 14),
	SANG_NOIR("sang_noir", "Sang noir", 0xA01830, new int[]{4, 8, 7, 4}, Stat.VITALITE, 18, null, 120, FULL(), Effect.VOL_DE_VIE, 5),
	NEANT("neant", "Néant", 0x4A2AB0, new int[]{4, 9, 8, 4}, Stat.INTELLIGENCE, 20, null, 160, FULL(), Effect.SORTS, 16),
	ETHER("ether", "Éther", 0x30D0C8, new int[]{5, 9, 8, 5}, Stat.AGILITE, 22, null, 180, FULL(), Effect.CRIT, 10),
	// Panoplies thématiques.
	FORGERON("forgeron", "Forgeron", 0x7E7E86, new int[]{2, 6, 5, 2}, Stat.VITALITE, 6, null, 14, mask(0, 1, 2, 3), Effect.DEFENSE, 6),
	CORSAIRE("corsaire", "Corsaire", 0xA82828, new int[]{2, 4, 3, 2}, Stat.AGILITE, 8, null, 30, mask(0, 1, 3, 5, 8), Effect.VITESSE, 10),
	DRUIDE("druide", "Druide", 0x5A8034, new int[]{1, 4, 3, 1}, Stat.SAGESSE, 10, null, 45, mask(0, 1, 2, 4, 7), Effect.MANA, 25),
	SAMOURAI("samourai", "Samouraï", 0x9A2020, new int[]{3, 6, 5, 3}, Stat.FORCE, 12, null, 62, mask(0, 1, 2, 3, 8), Effect.CRIT, 10),
	NECROMANCIEN("necromancien", "Nécromancien", 0x58C060, new int[]{2, 6, 5, 2}, Stat.INTELLIGENCE, 14, null, 88, mask(0, 1, 2, 3, 4, 5), Effect.VOL_DE_VIE, 5),
	// Panoplies de classe (niveau 130, à la Dofus) : chaque pièce renforce un sort précis de la classe, et le bonus de
	// panoplie ne s'applique qu'à cette classe (ou en deuxième classe).
	SEIGNEUR_DE_GUERRE("seigneur_de_guerre", "Seigneur de guerre", 0xC0392B, new int[]{4, 9, 8, 4}, Stat.FORCE, 18, null, 130, FULL(), Effect.DEGATS, 12),
	BASTION("bastion", "Bastion", 0x95A5A6, new int[]{5, 10, 9, 5}, Stat.VITALITE, 18, null, 130, FULL(), Effect.DEFENSE, 14),
	LAME_NUIT("lame_nuit", "Lame-nuit", 0x2C3E50, new int[]{3, 7, 6, 3}, Stat.AGILITE, 18, null, 130, FULL(), Effect.CRIT, 12),
	MAITRE_DU_TEMPLE("maitre_du_temple", "Maître du temple", 0xE67E22, new int[]{3, 7, 6, 3}, Stat.SAGESSE, 18, null, 130, FULL(), Effect.VITESSE, 14),
	TRAQUEUR("traqueur", "Traqueur", 0x27AE60, new int[]{3, 7, 6, 3}, Stat.AGILITE, 18, null, 130, FULL(), Effect.DEGATS, 12),
	ARCHIMAGE("archimage", "Archimage", 0x2980B9, new int[]{2, 6, 5, 2}, Stat.INTELLIGENCE, 20, null, 130, FULL(), Effect.SORTS, 15),
	HOPLITE("hoplite", "Hoplite", 0xF1C40F, new int[]{4, 8, 7, 4}, Stat.FORCE, 18, null, 130, FULL(), Effect.DEGATS, 12),
	MOISSONNEUR("moissonneur", "Moissonneur", 0x8E44AD, new int[]{3, 7, 6, 3}, Stat.CHANCE, 18, null, 130, FULL(), Effect.VOL_DE_VIE, 6),
	CHAMAN("chaman", "Chaman", 0x1ABC9C, new int[]{2, 6, 5, 2}, Stat.SAGESSE, 20, null, 130, FULL(), Effect.SORTS, 15),
	ARTIFICIER("artificier", "Artificier", 0x7F8C8D, new int[]{3, 7, 6, 3}, Stat.INTELLIGENCE, 18, null, 130, FULL(), Effect.SORTS, 12),
	// Panoplies élémentaires (niveau 150) : bonus fort dans un élément, malus contre l'élément qui le bat.
	FOURNAISE("fournaise", "Fournaise", 0xE0461C, new int[]{4, 8, 7, 4}, Stat.INTELLIGENCE, 20, "élémentaire", 150, mask(0, 1, 2, 3, 4, 5, 7), Effect.NONE, 0),
	MAREE("maree", "Marée", 0x2A80C8, new int[]{4, 8, 7, 4}, Stat.CHANCE, 20, "élémentaire", 150, mask(0, 1, 2, 3, 4, 5, 7), Effect.NONE, 0),
	ZEPHYR("zephyr", "Zéphyr", 0x56B4A0, new int[]{3, 7, 6, 3}, Stat.AGILITE, 20, "élémentaire", 150, mask(0, 1, 2, 3, 4, 5, 7), Effect.NONE, 0),
	TELLURIQUE("tellurique", "Tellurique", 0x8A5A2C, new int[]{5, 10, 9, 5}, Stat.FORCE, 20, "élémentaire", 150, mask(0, 1, 2, 3, 4, 5, 7), Effect.NONE, 0),
	ORAGE("orage", "Orage", 0xF0D010, new int[]{3, 7, 6, 3}, Stat.AGILITE, 20, "élémentaire", 150, mask(0, 1, 2, 3, 4, 5, 7), Effect.NONE, 0),
	AURORE("aurore", "Aurore", 0xECDCA8, new int[]{4, 8, 7, 4}, Stat.SAGESSE, 20, "élémentaire", 150, mask(0, 1, 2, 3, 4, 5, 7), Effect.NONE, 0),
	CREPUSCULE("crepuscule", "Crépuscule", 0x4A3070, new int[]{4, 8, 7, 4}, Stat.VITALITE, 20, "élémentaire", 150, mask(0, 1, 2, 3, 4, 5, 7), Effect.NONE, 0),
	// Petites et moyennes panoplies.
	DUELLISTE("duelliste", "Duelliste", 0xD35400, new int[]{2, 5, 4, 2}, Stat.FORCE, 5, null, 9, mask(5, 8), Effect.DEGATS, 8),
	VOYAGEUR("voyageur", "Voyageur", 0x48C9B0, new int[]{1, 3, 2, 2}, Stat.AGILITE, 6, null, 4, mask(3, 7, 5), Effect.VITESSE, 8),
	SENTINELLE("sentinelle", "Sentinelle", 0x85929E, new int[]{3, 7, 5, 3}, Stat.VITALITE, 8, null, 19, mask(0, 1, 4), Effect.DEFENSE, 8),
	SAGE("sage", "Sage", 0xA569BD, new int[]{1, 3, 2, 1}, Stat.SAGESSE, 8, null, 24, mask(4, 5, 6, 7), Effect.MANA, 25),
	PREDATEUR("predateur", "Prédateur", 0x7D6608, new int[]{2, 6, 5, 2}, Stat.CHANCE, 8, null, 37, mask(0, 1, 2, 3, 8), Effect.CRIT, 8),
	VAMPIRE("vampire", "Vampire", 0x78281F, new int[]{3, 7, 6, 3}, Stat.FORCE, 10, null, 52, mask(0, 1, 2, 3, 4, 8), Effect.VOL_DE_VIE, 4),
	PRIMORDIAL("primordial", "Primordial", 0x1ABC9C, new int[]{3, 6, 5, 3}, Stat.INTELLIGENCE, 12, null, 66, mask(0, 1, 2, 3, 4, 7, 8), Effect.SORTS, 12),
	ROYAL("royal", "Royal", 0xF1C40F, new int[]{4, 8, 7, 4}, Stat.VITALITE, 14, null, 84, mask(0, 1, 2, 3, 4, 5, 6, 7), Effect.DEFENSE, 12);

	/** Effets génériques des petites panoplies (les grandes ont leur effet codé à part). */
	public enum Effect {
		NONE(""), DEGATS("+%d %% de dégâts"), DEFENSE("-%d %% de dégâts reçus"), VITESSE("+%d %% de vitesse de déplacement"),
		MANA("+%d %% de régénération de mana"), CRIT("+%d %% de chances de critique"), VOL_DE_VIE("Vol de vie : %d %% des dégâts"),
		SORTS("Sorts : +%d %% de dégâts");

		final String text;

		Effect(String text) {
			this.text = text;
		}
	}

	public static final String[] SLOT_NAMES = {"Casque", "Plastron", "Jambières", "Bottes", "Collier", "Anneau", "Anneau", "Bracelet", "Arme"};
	/** Taille maximale d'une panoplie. */
	public static final int PIECES = 9;

	public final String id;
	public final String displayName;
	public final int color;
	/** Défense de chaque pièce : casque, plastron, jambières, bottes. */
	public final int[] defense;
	public final Stat bonus2Stat;
	public final int bonus2Value;
	public final String bonus4;
	/** Niveau de zone à partir duquel la panoplie tombe. */
	public final int minLevel;
	/** Emplacements de la panoplie (bits 0 à 8). */
	public final int mask;
	public final Effect effect;
	public final int effectValue;

	ArmorSet(String id, String displayName, int color, int[] defense, Stat bonus2Stat, int bonus2Value, String bonus4,
			 int minLevel, int mask, Effect effect, int effectValue) {
		this.id = id;
		this.displayName = displayName;
		this.color = color;
		this.defense = defense;
		this.bonus2Stat = bonus2Stat;
		this.bonus2Value = bonus2Value;
		this.bonus4 = bonus4 != null ? bonus4 : String.format(effect.text, effectValue);
		this.minLevel = minLevel;
		this.mask = mask;
		this.effect = effect;
		this.effectValue = effectValue;
	}

	private static int FULL() {
		return 0x1FF;
	}

	private static int mask(int... bits) {
		int m = 0;
		for (int b : bits) m |= 1 << b;
		return m;
	}

	public int size() {
		return Integer.bitCount(mask);
	}

	public boolean has(int slot) {
		return (mask & (1 << slot)) != 0;
	}

	public boolean hasArmor(int piece) {
		return has(piece);
	}

	public boolean hasWeapon() {
		return has(8);
	}

	public int jewelCount() {
		return Integer.bitCount(mask & 0xF0);
	}

	/** Types de bijoux de la panoplie (avec doublon pour deux anneaux). */
	public List<Jewel.Type> jewelTypes() {
		List<Jewel.Type> out = new ArrayList<>();
		if (has(4)) out.add(Jewel.Type.COLLIER);
		if (has(5)) out.add(Jewel.Type.ANNEAU);
		if (has(6)) out.add(Jewel.Type.ANNEAU);
		if (has(7)) out.add(Jewel.Type.BRACELET);
		return out;
	}

	public List<Integer> armorPieces() {
		List<Integer> out = new ArrayList<>();
		for (int i = 0; i < 4; i++) if (has(i)) out.add(i);
		return out;
	}

	/** Pièces nécessaires pour l'effet. */
	public int effectAt() {
		return Math.min(4, size());
	}

	public boolean hasComplete() {
		return size() >= 7;
	}

	/** Bonus de panoplie complète : +x % de dégâts. */
	public int completeDamage() {
		return size() + 6;
	}

	/** Bonus de panoplie complète : -x % de dégâts reçus. */
	public int completeDefense() {
		return size() + 1;
	}

	/** Paliers de bonus : {nombre de pièces, texte}. */
	public List<Object[]> tiers() {
		List<Object[]> out = new ArrayList<>();
		out.add(new Object[]{2, "+" + bonus2Value + " " + bonus2Stat.displayName});
		out.add(new Object[]{effectAt(), element() != null ? elementText() : bonus4});
		if (size() >= 6) out.add(new Object[]{6, "+" + bonus2Value + " " + bonus2Stat.displayName + " de plus"});
		if (hasComplete()) out.add(new Object[]{size(), "Complète : +" + completeDamage() + " % de dégâts, -" + completeDefense() + " % de dégâts reçus"});
		return out;
	}

	/** Composition lisible : "Anneau, Arme". */
	public String composition() {
		StringBuilder s = new StringBuilder();
		for (int i = 0; i < 9; i++) {
			if (!has(i) || (i == 6 && has(5))) continue;
			if (!s.isEmpty()) s.append(", ");
			s.append(i == 5 && has(6) ? "2 anneaux" : SLOT_NAMES[i]);
		}
		return s.toString();
	}

	public static ArmorSet byId(String id) {
		for (ArmorSet s : values()) if (s.id.equals(id)) return s;
		return null;
	}

	/** Bonus d'une panoplie élémentaire complète (texte remplacé par {@link #elementText()}). */
	public static final int ELEM_DMG = 25, ELEM_RES = 20, ELEM_MALUS = -15;

	/** Élément d'une panoplie élémentaire, sinon null. */
	public com.carlostm2.rpgmod.rpg.Element element() {
		return switch (this) {
			case FOURNAISE -> com.carlostm2.rpgmod.rpg.Element.FEU;
			case MAREE -> com.carlostm2.rpgmod.rpg.Element.EAU;
			case ZEPHYR -> com.carlostm2.rpgmod.rpg.Element.VENT;
			case TELLURIQUE -> com.carlostm2.rpgmod.rpg.Element.TERRE;
			case ORAGE -> com.carlostm2.rpgmod.rpg.Element.FOUDRE;
			case AURORE -> com.carlostm2.rpgmod.rpg.Element.LUMIERE;
			case CREPUSCULE -> com.carlostm2.rpgmod.rpg.Element.OMBRE;
			default -> null;
		};
	}

	public String elementText() {
		var e = element();
		return e == null ? bonus4 : "+" + ELEM_DMG + " % dégâts " + e.displayName + ", +" + ELEM_RES + " % résistance " + e.displayName
				+ ", " + ELEM_MALUS + " % résistance " + e.counter().displayName;
	}

	/** Complément de nom : "du Chevalier", "de l'Ombre", "céleste"… */
	public String of() {
		return switch (this) {
			case VAGABOND -> "du Vagabond";
			case CHEVALIER -> "du Chevalier";
			case OMBRE -> "de l'Ombre";
			case ARCANISTE -> "de l'Arcaniste";
			case PELERIN -> "du Pèlerin";
			case INGENIEUR -> "de l'Ingénieur";
			case TEMPETE -> "de la Tempête";
			case DRAGON -> "du Dragon";
			case CELESTE -> "céleste";
			case ABYSSE -> "de l'Abysse";
			case DUELLISTE -> "du Duelliste";
			case VOYAGEUR -> "du Voyageur";
			case SENTINELLE -> "de la Sentinelle";
			case SAGE -> "du Sage";
			case PREDATEUR -> "du Prédateur";
			case VAMPIRE -> "du Vampire";
			case PRIMORDIAL -> "primordial";
			case ROYAL -> "royal";
			case EVEIL -> "de l'Éveil";
			case ASTRAL -> "astral";
			case CHRONOS -> "de Chronos";
			case ECLIPSE -> "d'Éclipse";
			case SERAPHIN -> "du Séraphin";
			case GLACIER -> "du Glacier";
			case TITAN -> "du Titan";
			case SPECTRE -> "du Spectre";
			case TONNERRE -> "du Tonnerre";
			case ASCENDANT -> "de l'Ascendant";
			case BRASIER -> "du Brasier";
			case SANG_NOIR -> "de Sang noir";
			case NEANT -> "du Néant";
			case ETHER -> "d'Éther";
			case FORGERON -> "du Forgeron";
			case CORSAIRE -> "du Corsaire";
			case DRUIDE -> "du Druide";
			case SAMOURAI -> "du Samouraï";
			case NECROMANCIEN -> "du Nécromancien";
			case SEIGNEUR_DE_GUERRE -> "du Seigneur de guerre";
			case BASTION -> "du Bastion";
			case LAME_NUIT -> "de la Lame-nuit";
			case MAITRE_DU_TEMPLE -> "du Maître du temple";
			case TRAQUEUR -> "du Traqueur";
			case ARCHIMAGE -> "de l'Archimage";
			case HOPLITE -> "de l'Hoplite";
			case MOISSONNEUR -> "du Moissonneur";
			case CHAMAN -> "du Chaman";
			case ARTIFICIER -> "de l'Artificier";
			case FOURNAISE -> "de la Fournaise";
			case MAREE -> "de la Marée";
			case ZEPHYR -> "du Zéphyr";
			case TELLURIQUE -> "tellurique";
			case ORAGE -> "de l'Orage";
			case AURORE -> "de l'Aurore";
			case CREPUSCULE -> "du Crépuscule";
		};
	}
}
