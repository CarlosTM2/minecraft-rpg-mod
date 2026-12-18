package com.carlostm2.rpgmod.rpg;

import java.util.Optional;

/**
 * Les 10 classes de base. Les bonus de départ restent légers :
 * l'essentiel de la puissance vient des stats et des sorts.
 */
public enum RpgClass {
	GUERRIER("guerrier", "Guerrier", "Épée, katana, hache. Polyvalent au corps à corps.", 0xFFC0392B, 2.0, 0.05, 0),
	GARDIEN("gardien", "Gardien", "Bouclier, masse. Le tank qui protège le groupe.", 0xFF95A5A6, 6.0, 0.0, 0),
	VOLEUR("voleur", "Voleur", "Dagues. Furtivité et coups critiques.", 0xFF2C3E50, 0.0, 0.03, 0),
	MOINE("moine", "Moine", "Gantelets, bâton. Combos et soutien.", 0xFFE67E22, 2.0, 0.02, 20),
	CHASSEUR("chasseur", "Chasseur", "Arc, arbalète. Dégâts à distance.", 0xFF27AE60, 0.0, 0.03, 0),
	MAGE("mage", "Mage", "Bâton, grimoire. Magie à distance.", 0xFF2980B9, 0.0, 0.0, 50),
	LANCIER("lancier", "Lancier", "Lance, hallebarde. Allonge et charges.", 0xFFF1C40F, 2.0, 0.03, 0),
	FAUCHEUR("faucheur", "Faucheur", "Faux. Mi-distance, âmes et exécutions.", 0xFF8E44AD, 2.0, 0.03, 0),
	INVOCATEUR("invocateur", "Invocateur", "Orbe, totem. Esprits et totems.", 0xFF1ABC9C, 0.0, 0.0, 40),
	MECANICIEN("mecanicien", "Mécanicien", "Pistolet à engrenages, clé-marteau. Tourelles et gadgets.", 0xFF7F8C8D, 2.0, 0.0, 10),
	SANS_CLASSE("sans_classe", "Sans-Classe", "Toutes les armes, aucun sort au départ : copie les sorts des classes dont tu maîtrises les armes.", 0xFFBDC3C7, 1.0, 0.02, 10);

	public final String id;
	public final String displayName;
	public final String description;
	public final int color;
	/** PV max en plus. */
	public final double bonusHealth;
	/** Dégâts physiques en plus (multiplicateur, 0,05 = +5 %). */
	public final double bonusDamage;
	/** Mana max en plus. */
	public final int bonusMana;

	/** Nom et effet du passif de classe. */
	public String passiveName() {
		return PASSIVES[ordinal()][0];
	}

	public String passive() {
		return PASSIVES[ordinal()][1];
	}

	private static final String[][] PASSIVES = {
			{"Endurance", "Régénère plus de PV quand il est entouré d'ennemis, jusqu'à 5 ennemis."},
			{"Inébranlable", "Plus il perd de PV, plus sa défense monte, jusqu'à +30 % sous 20 % de PV."},
			{"Opportuniste", "+15 % de chances de critique sur les cibles ralenties, étourdies, aveuglées ou enchaînées."},
			{"Combos", "Chaque coup qui touche ajoute un combo (10 max) : +2 % de vitesse d'attaque par combo. Ils retombent après 3 s sans frapper."},
			{"Proie", "Toutes les 4 attaques sur le même ennemi, la 4e fait +50 % de dégâts."},
			{"Clarté", "Chaque sort qui touche un ennemi lui rend 2 % de son mana."},
			{"Allonge", "+1 bloc de portée, et +10 % de dégâts sur les cibles touchées en bout de portée."},
			{"Âmes", "Chaque ennemi tué donne une âme (10 max) : +2 % de dégâts par âme. Accroupi (Maj), certains sorts les consomment pour un effet plus fort."},
			{"Esprits persistants", "Chaque ennemi tué ajoute 2 secondes à la durée de ses esprits."},
			{"Recyclage", "Quand une tourelle disparaît, la recharge de son sort Tourelle diminue de 30 %."},
			{"Touche-à-tout", "+10 % d'XP. Tuer 50 monstres avec les armes d'une classe la « maîtrise » : ses sorts (jusqu'au niveau 40) deviennent choisissables."}
	};

	RpgClass(String id, String displayName, String description, int color, double bonusHealth, double bonusDamage, int bonusMana) {
		this.id = id;
		this.displayName = displayName;
		this.description = description;
		this.color = color;
		this.bonusHealth = bonusHealth;
		this.bonusDamage = bonusDamage;
		this.bonusMana = bonusMana;
	}

	public static Optional<RpgClass> byId(String id) {
		for (RpgClass c : values()) {
			if (c.id.equals(id)) return Optional.of(c);
		}
		return Optional.empty();
	}
}
