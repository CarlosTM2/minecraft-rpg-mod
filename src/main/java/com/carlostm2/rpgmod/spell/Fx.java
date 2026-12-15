package com.carlostm2.rpgmod.spell;

/** États temporaires posés par les sorts (gardés en mémoire côté serveur). */
public enum Fx {
	/** Ne peut ni bouger ni frapper. */
	STUN,
	/** Ne peut plus bouger ni sauter (mais peut frapper). */
	CHAINED,
	/** +valeur de dégâts infligés (0,2 = +20 %). Cumulable par source : on garde le plus fort. */
	DAMAGE_BUFF,
	/** Une 2e source de bonus de dégâts (Concentration). */
	DAMAGE_BUFF_2,
	/** Myriade : bonus de dégâts de Mille Techniques. */
	MILLE_TECHNIQUES,
	/** Reçoit +valeur de dégâts (Brise-armure). */
	VULNERABLE,
	/** Dégâts reçus de face réduits de moitié. */
	FRONT_GUARD,
	/** Bloque tous les coups et contre-attaque. */
	PARRY,
	/** Intouchable. */
	INVULNERABLE,
	/** Esquive le prochain coup. */
	DODGE_NEXT,
	/** Pas de dégâts de chute jusqu'à l'atterrissage. */
	NO_FALL,
	/** Insensible au recul et aux contrôles. */
	ANCHOR,
	/** Renvoie une partie des dégâts. */
	REFLECT,
	/** Un allié encaisse à sa place (source = le protecteur). */
	PROTECTED_BY,
	/** Zone de réduction des dégâts (valeur = part réduite). */
	DAMAGE_REDUCTION,
	/** Prochain coup critique garanti. */
	NEXT_CRIT,
	/** +valeur de chances de critique. */
	CRIT_BUFF,
	/** Les coups empoisonnent. */
	POISON_BLADES,
	/** Dégâts payés avec le mana. */
	MANA_SHIELD,
	/** Absorbe entièrement le prochain coup. */
	SPIRIT_GUARD,
	/** Esprits +20 % de dégâts. */
	SPIRIT_LINK,
	/** Chaque coup soigne les alliés proches. */
	TEMPLE,
	/** Cible marquée par le Chasseur (source = le Chasseur). */
	MARKED,
	/** Provoqué (source = le Gardien). */
	TAUNTED,
	/** Soins reçus réduits. */
	HEAL_REDUCTION,
	/** Tir chargé en cours (valeur = tick de départ). */
	CHARGING,
	/** Œil du faucon : portée des tirs augmentée. */
	EAGLE_EYE,
	/** Méditation en cours. */
	MEDITATING,
	/** Surcharge du Mage (valeur = sorts restants) : +40 % de dégâts, mana x2, 3 % PV par sort. */
	OVERCHARGE,
	/** Turbo du Mécanicien : tourelles 50 % plus rapides. */
	TURBO,
	/** Invisibilité totale des sorts (équipement caché aux autres joueurs). */
	HIDDEN
}
