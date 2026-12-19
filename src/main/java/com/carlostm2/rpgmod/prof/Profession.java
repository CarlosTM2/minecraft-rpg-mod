package com.carlostm2.rpgmod.prof;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Métiers : 5 de récolte (montent en récoltant) et 5 d'artisanat (montent en fabriquant, près de leur atelier). */
public enum Profession {
	MINEUR("mineur", "Mineur", false, null, "Miner des minerais et de l'obsidienne"),
	BUCHERON("bucheron", "Bûcheron", false, null, "Couper des bûches"),
	HERBORISTE("herboriste", "Herboriste", false, null, "Cueillir herbes, fleurs et champignons"),
	PECHEUR("pecheur", "Pêcheur", false, null, "Pêcher à la canne"),
	FERMIER("fermier", "Fermier", false, null, "Récolter des cultures mûres"),
	FORGERON("forgeron", "Forgeron", true, Blocks.ANVIL, "Armes — près d'une enclume"),
	ARMURIER("armurier", "Armurier", true, Blocks.SMITHING_TABLE, "Armures — près d'une table de forgeron"),
	JOAILLIER("joaillier", "Joaillier", true, Blocks.STONECUTTER, "Bijoux — près d'un tailleur de pierre"),
	ALCHIMISTE("alchimiste", "Alchimiste", true, Blocks.BREWING_STAND, "Potions — près d'un alambic"),
	CUISINIER("cuisinier", "Cuisinier", true, Blocks.SMOKER, "Repas — près d'un fumoir");

	public static final int MAX_LEVEL = 200;

	public final String id;
	public final String displayName;
	public final boolean crafting;
	public final Block station;
	public final String hint;

	Profession(String id, String displayName, boolean crafting, Block station, String hint) {
		this.id = id;
		this.displayName = displayName;
		this.crafting = crafting;
		this.station = station;
		this.hint = hint;
	}

	public static Profession byId(String id) {
		for (Profession p : values()) if (p.id.equals(id)) return p;
		return null;
	}

	/** XP nécessaire pour passer du niveau {@code level} au suivant. */
	public static int xpToNext(int level) {
		// 200 niveaux, bien plus rapides que le personnage : le niveau 2N demande l'XP de l'ancien niveau N (sur 100).
		return 20 + 3 * level;
	}
}
