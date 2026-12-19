package com.carlostm2.rpgmod.rpg;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Les Éveils du niveau 200, pour les hybrides (joueurs qui ont pris une deuxième classe au niveau 150). Trois Éveils de
 * base par classe (quatre pour l'Invocateur), orientés par l'élément choisi au niveau 50, et des Éveils cachés liés à
 * des conditions rares (élément, deuxième classe, quête). Les joueurs restés sur une seule classe reçoivent la Maîtrise.
 * <p>
 * Bonus (ajoutés aux stats de classe) : PV max, dégâts physiques (multiplicateur), mana max, vitesse (multiplicateur).
 */
public enum Awakening {
	// Guerrier
	CHEVALIER(RpgClass.GUERRIER, "Chevalier", "Défense et honneur : solide en première ligne.", 10, 0.10, 0, 0, false, "", Element.LUMIERE, Element.TERRE),
	SAMOURAI(RpgClass.GUERRIER, "Samouraï", "Katana, vitesse et coups précis.", 4, 0.14, 0, 0.06, false, "", Element.VENT, Element.EAU),
	BERSERKER(RpgClass.GUERRIER, "Berserker", "Hache et fureur : frappe plus fort, encaisse moins.", 2, 0.22, 0, 0, false, "", Element.FEU, Element.FOUDRE),
	BRETTEUR_DIMENSIONNEL(RpgClass.GUERRIER, "Bretteur dimensionnel", "Katana d'ombre qui tranche l'espace.", 6, 0.24, 20, 0.04, true,
			"Élément ombre + achever le Gardien de l'Espace au katana", Element.OMBRE),
	// Gardien
	PALADIN(RpgClass.GARDIEN, "Paladin", "Le plus résistant des tanks.", 20, 0.04, 20, 0, false, "", Element.TERRE, Element.LUMIERE),
	TEMPLIER(RpgClass.GARDIEN, "Templier", "Tank de contrôle : entraves et protections.", 14, 0.06, 30, 0, false, "", Element.VENT, Element.EAU),
	BRISEUR(RpgClass.GARDIEN, "Briseur", "Tank offensif qui frappe au bouclier.", 10, 0.14, 0, 0, false, "", Element.FEU, Element.FOUDRE),
	GARDIEN_DE_L_ABIME(RpgClass.GARDIEN, "Gardien de l'Abîme", "Unique sur le serveur : le bouclier de l'Abîme.", 24, 0.12, 30, 0, true,
			"Fusion Abîme (ombre + Espace), unique sur le serveur", Element.OMBRE),
	// Voleur
	ASSASSIN(RpgClass.VOLEUR, "Assassin", "Exécutions et critiques.", 2, 0.20, 0, 0.04, false, "", Element.FEU, Element.FOUDRE),
	NINJA(RpgClass.VOLEUR, "Ninja", "Mobilité, ombres et shurikens.", 4, 0.12, 0, 0.10, false, "", Element.VENT, Element.TERRE),
	PIRATE(RpgClass.VOLEUR, "Pirate", "Coups bas, butin et chance.", 6, 0.14, 0, 0.04, false, "", Element.EAU, Element.LUMIERE),
	OMBRELAME(RpgClass.VOLEUR, "Ombrelame", "Assassin à lames d'ombre.", 4, 0.24, 0, 0.08, true, "Élément ombre + 150 ennemis tués en étant invisible", Element.OMBRE),
	CHRONOMANCIEN(RpgClass.VOLEUR, "Chronomancien", "Retour dans le temps, façon Ekko.", 4, 0.18, 20, 0.08, true, "Élément foudre + Temps (vaincre le Gardien du Temps)"),
	// Moine
	PUGILISTE(RpgClass.MOINE, "Pugiliste", "Mains nues et combos dévastateurs.", 6, 0.18, 0, 0.04, false, "", Element.FEU, Element.TERRE),
	PRETRE(RpgClass.MOINE, "Prêtre", "Soins et protections de groupe.", 8, 0.04, 60, 0, false, "", Element.LUMIERE, Element.EAU),
	BARDE(RpgClass.MOINE, "Barde", "Chants de renfort et envoûtements.", 6, 0.08, 40, 0.04, false, "", Element.VENT, Element.FOUDRE),
	MARTYR(RpgClass.MOINE, "Martyr", "Plus fort en perdant ses PV, se sacrifie pour ses alliés.", 14, 0.20, 20, 0, true,
			"Élément ombre + 5 boss abattus sous 25 % de PV", Element.OMBRE),
	// Chasseur
	TIREUR_D_ELITE(RpgClass.CHASSEUR, "Tireur d'élite", "Cadence faible, dégâts énormes.", 2, 0.24, 0, 0, false, "", Element.FOUDRE, Element.TERRE),
	ARCHER(RpgClass.CHASSEUR, "Archer", "Tir rapide et régulier.", 4, 0.14, 0, 0.06, false, "", Element.VENT, Element.FEU, Element.LUMIERE),
	PISTEUR(RpgClass.CHASSEUR, "Pisteur", "Pièges et marques qui révèlent les ennemis.", 6, 0.12, 20, 0.06, false, "", Element.EAU, Element.OMBRE),
	ELU_D_APOLLON(RpgClass.CHASSEUR, "Élu d'Apollon", "Flèches de soleil, plus fort le jour.", 6, 0.24, 20, 0.04, true,
			"Élément lumière + Moine en deuxième classe + tuer le Wither à l'arc en plein jour", Element.LUMIERE),
	// Mage
	ARCHIMAGE(RpgClass.MAGE, "Archimage", "Artillerie lourde : gros sorts de zone.", 2, 0.06, 80, 0, false, "", Element.FEU, Element.FOUDRE),
	ENCHANTEUR(RpgClass.MAGE, "Enchanteur", "Sorts d'entrave et de contrôle.", 6, 0.04, 60, 0.04, false, "", Element.EAU, Element.VENT),
	ELEMENTALISTE(RpgClass.MAGE, "Élémentaliste", "Maître de son élément.", 4, 0.08, 60, 0.02, false, "", Element.TERRE, Element.LUMIERE, Element.OMBRE),
	MAGE_LAME(RpgClass.MAGE, "Mage-lame", "Chevalier mage, à l'épée.", 10, 0.16, 40, 0.02, true, "Guerrier en deuxième classe + 300 ennemis tués à l'épée"),
	MAGE_DU_VIDE(RpgClass.MAGE, "Mage du Vide", "Magie du Vide.", 4, 0.10, 100, 0, true, "Fusion Vide (lumière + ombre)"),
	// Lancier
	CAVALIER_DRACONIQUE(RpgClass.LANCIER, "Cavalier draconique", "Sorts de dragon et charges.", 6, 0.18, 10, 0.04, false, "", Element.FEU, Element.FOUDRE),
	HALLEBARDIER(RpgClass.LANCIER, "Hallebardier", "Larges balayages, tient la ligne.", 12, 0.12, 0, 0, false, "", Element.TERRE, Element.LUMIERE),
	JAVELINIER(RpgClass.LANCIER, "Javelinier", "Lancers à distance.", 4, 0.14, 0, 0.06, false, "", Element.VENT, Element.EAU, Element.OMBRE),
	ELU_DE_POSEIDON(RpgClass.LANCIER, "Élu de Poséidon", "Le trident des mers.", 10, 0.20, 30, 0.04, true,
			"Élément eau + Mage en deuxième classe + les trois Gardiens anciens + un trident", Element.EAU),
	// Faucheur
	MOISSONNEUR_D_AMES(RpgClass.FAUCHEUR, "Moissonneur d'âmes", "Les âmes décuplent ses sorts.", 6, 0.16, 20, 0.02, false, "", Element.VENT, Element.LUMIERE, Element.TERRE),
	BOURREAU(RpgClass.FAUCHEUR, "Bourreau", "Exécutions des ennemis affaiblis.", 4, 0.22, 0, 0, false, "", Element.FEU, Element.FOUDRE),
	VAMPIRE(RpgClass.FAUCHEUR, "Vampire", "Vol de vie et sang.", 12, 0.14, 10, 0.02, false, "", Element.EAU, Element.OMBRE),
	APOTRE_D_HADES(RpgClass.FAUCHEUR, "Apôtre d'Hadès", "Le seigneur des Enfers.", 10, 0.24, 30, 0, true, "Élément ombre ou feu + 666 âmes moissonnées dans le Nether"),
	// Invocateur
	MAITRE_DES_TEMPETES(RpgClass.INVOCATEUR, "Maître des tempêtes", "Esprits d'eau et de foudre.", 4, 0.06, 60, 0.02, false, "", Element.EAU, Element.FOUDRE),
	INVOCATEUR_TELLURIQUE(RpgClass.INVOCATEUR, "Invocateur tellurique", "Esprits de feu et de terre.", 10, 0.08, 40, 0, false, "", Element.TERRE, Element.FEU),
	GARDIEN_SYLVESTRE(RpgClass.INVOCATEUR, "Gardien sylvestre", "Esprits de lumière et de vent, soins.", 8, 0.04, 60, 0.02, false, "", Element.LUMIERE, Element.VENT),
	DEMONISTE(RpgClass.INVOCATEUR, "Démoniste", "Esprits d'ombre et de flammes.", 4, 0.12, 50, 0, false, "", Element.OMBRE),
	INVOCATEUR_DU_VIDE(RpgClass.INVOCATEUR, "Invocateur du Vide", "Failles à tentacules et yeux flottants.", 6, 0.12, 80, 0, true, "Fusion Vide (lumière + ombre)"),
	// Mécanicien
	ARTILLEUR(RpgClass.MECANICIEN, "Artilleur", "Tourelles lourdes.", 6, 0.14, 20, 0, false, "", Element.TERRE, Element.FEU),
	MITRAILLEUR(RpgClass.MECANICIEN, "Mitrailleur", "Tourelles rapides.", 4, 0.12, 20, 0.04, false, "", Element.FOUDRE, Element.VENT),
	ARTIFICIER(RpgClass.MECANICIEN, "Artificier", "Explosifs (sans casser les blocs).", 4, 0.16, 20, 0.02, false, "", Element.EAU, Element.LUMIERE, Element.OMBRE),
	FORGEUR_D_AUTOMATES(RpgClass.MECANICIEN, "Forgeur d'automates", "Pilote un mini-mécha pendant son ultime.", 14, 0.16, 30, 0, true, "Forgeron niveau 120 + Gardien en deuxième classe");

	public final RpgClass clazz;
	public final String displayName, description, condition;
	public final double bonusHealth, bonusDamage, speed;
	public final int bonusMana;
	public final boolean hidden;
	private final Element[] elements;

	Awakening(RpgClass clazz, String name, String desc, double hp, double dmg, int mana, double speed, boolean hidden, String condition, Element... elements) {
		this.clazz = clazz;
		this.displayName = name;
		this.description = desc;
		this.bonusHealth = hp;
		this.bonusDamage = dmg;
		this.bonusMana = mana;
		this.speed = speed;
		this.hidden = hidden;
		this.condition = condition;
		this.elements = elements;
	}

	public String id() {
		return name().toLowerCase();
	}

	public static Optional<Awakening> byId(String id) {
		for (Awakening a : values()) if (a.id().equals(id)) return Optional.of(a);
		return Optional.empty();
	}

	public static List<Awakening> of(RpgClass c, boolean hidden) {
		List<Awakening> out = new ArrayList<>();
		for (Awakening a : values()) if (a.clazz == c && a.hidden == hidden) out.add(a);
		return out;
	}

	/** Éveil de base vers lequel l'élément oriente (classe principale), ou le premier si l'élément n'y est pas listé. */
	public static Awakening forElement(RpgClass c, Element e) {
		List<Awakening> base = of(c, false);
		for (Awakening a : base) for (Element x : a.elements) if (x == e) return a;
		return base.get(0);
	}

	/** Bonus de la Maîtrise (joueurs restés sur une seule classe) : un peu de tout, à la hauteur d'un Éveil. */
	public static final double MASTERY_HEALTH = 10, MASTERY_DAMAGE = 0.14, MASTERY_SPEED = 0.03;
	public static final int MASTERY_MANA = 30;
}
