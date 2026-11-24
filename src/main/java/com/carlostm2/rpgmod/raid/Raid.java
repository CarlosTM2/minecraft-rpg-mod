package com.carlostm2.rpgmod.raid;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.function.Supplier;

/**
 * Un raid : défi de groupe dans une arène de la dimension des raids. Plusieurs vagues de monstres, puis deux
 * boss en même temps.
 *
 * @param bossNames nom affiché de chaque boss (null : nom d'origine du boss)
 */
public record Raid(String id, String name, int level, int waves, Arena arena,
		List<Supplier<EntityType<? extends Mob>>> mobs,
		List<Supplier<EntityType<? extends Mob>>> bosses, List<String> bossNames, String lore) {

	/** Blocs de l'arène. */
	public record Arena(Block floor, Block pattern, Block wall, Block light, int color) {
	}
}
