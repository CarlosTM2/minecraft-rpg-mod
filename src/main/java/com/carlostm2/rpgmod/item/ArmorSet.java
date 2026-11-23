package com.carlostm2.rpgmod.item;

import com.carlostm2.rpgmod.rpg.Stat;

/** Panoplies d'armure : bonus à 2 pièces (stat) et à 4 pièces (effet). */
public enum ArmorSet {
	VAGABOND("vagabond", "Vagabond", 0xC8A26E, new int[]{1, 3, 2, 1}, Stat.AGILITE, 5, "+10 % de vitesse de déplacement"),
	CHEVALIER("chevalier", "Chevalier", 0xC8CDD7, new int[]{3, 7, 6, 3}, Stat.VITALITE, 10, "-10 % de dégâts reçus"),
	OMBRE("ombre", "Ombre", 0x9650C8, new int[]{2, 5, 4, 2}, Stat.CHANCE, 5, "+10 % de chances de critique"),
	ARCANISTE("arcaniste", "Arcaniste", 0x5A64C8, new int[]{1, 4, 3, 1}, Stat.INTELLIGENCE, 10, "Sorts : -15 % de mana"),
	PELERIN("pelerin", "Pèlerin", 0xF08C32, new int[]{2, 5, 4, 2}, Stat.SAGESSE, 8, "Régénère 1 PV toutes les 3 secondes"),
	INGENIEUR("ingenieur", "Ingénieur", 0xB48C3C, new int[]{2, 6, 5, 2}, Stat.FORCE, 6, "Sorts : -15 % de recharge");

	public final String id;
	public final String displayName;
	public final int color;
	/** Défense de chaque pièce : casque, plastron, jambières, bottes. */
	public final int[] defense;
	public final Stat bonus2Stat;
	public final int bonus2Value;
	public final String bonus4;

	ArmorSet(String id, String displayName, int color, int[] defense, Stat bonus2Stat, int bonus2Value, String bonus4) {
		this.id = id;
		this.displayName = displayName;
		this.color = color;
		this.defense = defense;
		this.bonus2Stat = bonus2Stat;
		this.bonus2Value = bonus2Value;
		this.bonus4 = bonus4;
	}
}
