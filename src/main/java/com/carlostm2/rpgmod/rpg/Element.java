package com.carlostm2.rpgmod.rpg;

import java.util.Optional;

/** Les 7 éléments, choisis au niveau 50. Ils s'ajoutent à tous les sorts et, plus faiblement, aux attaques de base. */
public enum Element {
	FEU("feu", "Feu", 0xE74C3C, "flame", Stat.INTELLIGENCE, "Brûlure : dégâts sur la durée."),
	EAU("eau", "Eau", 0x3498DB, "drop", Stat.CHANCE, "Ralentit ; au 3e coup, gèle la cible."),
	VENT("vent", "Vent", 0xA3E4D7, "tornado", Stat.AGILITE, "Repousse la cible et te rend plus rapide."),
	TERRE("terre", "Terre", 0xA0522D, "rock", Stat.FORCE, "Étourdit un instant et te protège (-10 % de dégâts reçus)."),
	FOUDRE("foudre", "Foudre", 0xF4D03F, "bolt", Stat.DEXTERITE, "Rebondit sur 2 ennemis proches."),
	LUMIERE("lumiere", "Lumière", 0xFDFEFE, "crown", Stat.SAGESSE, "Soigne les alliés proches et aveugle."),
	OMBRE("ombre", "Ombre", 0x6C3483, "swirl", Stat.VITALITE, "Vol de vie et affaiblit la cible.");

	/** Bonus de dégâts d'un élément fort contre un élément faible (cycle), et malus dans l'autre sens. */
	public static final float STRONG = 1.25f, WEAK = 0.8f;
	/** % de dégâts élémentaires par point de la stat liée à l'élément (façon Dofus : Terre = Force…). */
	public static final float PER_STAT = 0.5f;

	public static final int UNLOCK_LEVEL = 50, SECOND_LEVEL = 150;

	public final String id;
	public final String displayName;
	public final int color;
	public final String icon;
	/** Stat qui renforce cet élément. */
	public final Stat affinity;
	/** Effet de l'élément sur les coups. */
	public final String effect;

	Element(String id, String displayName, int color, String icon, Stat affinity, String effect) {
		this.id = id;
		this.displayName = displayName;
		this.color = color;
		this.icon = icon;
		this.affinity = affinity;
		this.effect = effect;
	}

	/**
	 * Le cycle des éléments, façon Pokémon / Wynncraft : Feu > Vent > Terre > Foudre > Eau > Feu,
	 * et Lumière et Ombre se battent l'une l'autre (chacune forte contre l'autre).
	 */
	public Element strongAgainst() {
		return switch (this) {
			case FEU -> VENT;
			case VENT -> TERRE;
			case TERRE -> FOUDRE;
			case FOUDRE -> EAU;
			case EAU -> FEU;
			case LUMIERE -> OMBRE;
			case OMBRE -> LUMIERE;
		};
	}

	/** Élément contre lequel celui-ci est faible ({@code null} pour Lumière et Ombre). */
	public Element weakAgainst() {
		for (Element e : values()) if (e != this && e.strongAgainst() == this && this.strongAgainst() != e) return e;
		return null;
	}

	/** L'élément qui bat celui-ci (Eau pour le Feu, Ombre pour la Lumière…). */
	public Element counter() {
		for (Element e : values()) if (e.strongAgainst() == this) return e;
		return null;
	}

	/** Résistances données par l'élément choisi : forte contre soi-même, faible contre l'élément qui le bat. */
	public static final int OWN_RES = 15, COUNTER_RES = -10;

	/** Multiplicateur de dégâts d'une attaque {@code att} contre une cible d'élément {@code def}. */
	public static float wheel(Element att, Element def) {
		if (att == null || def == null) return 1f;
		if (att.strongAgainst() == def) return STRONG;
		if (def.strongAgainst() == att && att.strongAgainst() != def) return WEAK;
		return 1f;
	}

	public static Optional<Element> byId(String id) {
		for (Element e : values()) if (e.id.equals(id)) return Optional.of(e);
		return Optional.empty();
	}
}
