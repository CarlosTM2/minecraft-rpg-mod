package com.carlostm2.rpgmod.rpg;

/** Les 6 stats principales, réparties avec les points gagnés à chaque niveau. */
public enum Stat {
	FORCE("Force", "+1 % de dégâts physiques par point"),
	AGILITE("Agilité", "+0,5 % de vitesse d'attaque et +0,3 % de vitesse par point"),
	INTELLIGENCE("Intelligence", "+2 de mana max et +1 % de dégâts des sorts par point"),
	VITALITE("Vitalité", "+0,5 PV max par point"),
	SAGESSE("Sagesse", "+0,1 mana par seconde et +1 % de soins par point"),
	CHANCE("Chance", "+0,2 % de critique et un peu plus de butin par point");

	public final String displayName;
	public final String description;

	Stat(String displayName, String description) {
		this.displayName = displayName;
		this.description = description;
	}
}
