package com.carlostm2.rpgmod.dungeon;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.function.Supplier;

/** Définition d'un donjon : niveau, thème de construction, monstres des salles, boss final. */
public record Dungeon(String id, String name, int level, boolean story, Theme theme, int rooms,
					  List<Supplier<EntityType<? extends Mob>>> mobs, Supplier<EntityType<? extends Mob>> boss,
					  String bossName, String lore) {
	/** Blocs du donjon : murs, murs secondaires (piliers), sol, plafond, lumière, décor au sol (ou null). */
	public record Theme(Block wall, Block pillar, Block floor, Block ceiling, Block light, Block deco, int keyColor) {
	}
}
