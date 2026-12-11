package com.carlostm2.rpgmod.rpg;

/** Les 6 stats principales, réparties avec les points gagnés à chaque niveau. */
public enum Stat {
	FORCE("Force", "Élément TERRE. +1 % de dégâts physiques par point ; +1 % aux sorts si tu es Terre"),
	AGILITE("Agilité", "Éléments VENT et FOUDRE. +0,5 % de vitesse d'attaque, +0,3 % de vitesse ; +1 % aux sorts si tu es Vent ou Foudre"),
	INTELLIGENCE("Intelligence", "Élément FEU. +2 de mana max ; +1 % aux sorts si tu es Feu (ou sans élément)"),
	VITALITE("Vitalité", "Élément OMBRE. +0,5 PV max ; +1 % aux sorts si tu es Ombre"),
	SAGESSE("Sagesse", "Élément LUMIÈRE. +0,1 mana/s et +1 % de soins ; +1 % aux sorts si tu es Lumière"),
	CHANCE("Chance", "Élément EAU. +0,2 % de critique, un peu plus de butin ; +1 % aux sorts si tu es Eau");

	public final String displayName;
	public final String description;

	Stat(String displayName, String description) {
		this.displayName = displayName;
		this.description = description;
	}
}
