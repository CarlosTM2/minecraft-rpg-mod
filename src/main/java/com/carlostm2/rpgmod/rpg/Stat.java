package com.carlostm2.rpgmod.rpg;

/** Les 6 stats principales, réparties avec les points gagnés à chaque niveau. */
public enum Stat {
	FORCE("Force", "Élément TERRE. Sans élément : +1 % de dégâts d'arme. Si tu es Terre : +1 % à TOUS tes dégâts"),
	AGILITE("Agilité", "Élément VENT. +0,5 % de vitesse d'attaque, +0,3 % de vitesse ; +1 % à tous tes dégâts si tu es Vent"),
	INTELLIGENCE("Intelligence", "Élément FEU. +2 de mana max ; +1 % à tous tes dégâts si tu es Feu"),
	VITALITE("Vitalité", "Élément OMBRE. +0,5 PV max ; +1 % à tous tes dégâts si tu es Ombre"),
	SAGESSE("Sagesse", "Élément LUMIÈRE. +0,1 mana/s et +1 % de soins ; +1 % à tous tes dégâts si tu es Lumière"),
	CHANCE("Chance", "Élément EAU. +0,2 % de critique, un peu plus de butin ; +1 % à tous tes dégâts si tu es Eau"),
	DEXTERITE("Dextérité", "Élément FOUDRE. +0,3 % de critique et +0,5 % de dégâts critiques ; +1 % à tous tes dégâts si tu es Foudre");

	public final String displayName;
	public final String description;

	Stat(String displayName, String description) {
		this.displayName = displayName;
		this.description = description;
	}
}
