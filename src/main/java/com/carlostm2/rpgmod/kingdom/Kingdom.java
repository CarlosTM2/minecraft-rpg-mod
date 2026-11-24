package com.carlostm2.rpgmod.kingdom;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.npc.villager.VillagerType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

/**
 * Les six royaumes du monde. Les joueurs sont humains ; les autres races sont les peuples de ces royaumes.
 * Chaque royaume a ses terres (biomes), sa capitale construite, son souverain et sa réputation.
 */
public enum Kingdom {
	ALDORIA("aldoria", "Aldoria", "Humains", 0xF4D03F, "La Reine Elyndra",
			List.of(Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS, Biomes.MEADOW, Biomes.FOREST, Biomes.FLOWER_FOREST),
			VillagerType.PLAINS, 1.0, 250, 0,
			new Style(Blocks.STONE_BRICKS, Blocks.COBBLESTONE, Blocks.CALCITE, Blocks.SPRUCE_LOG, Blocks.SPRUCE_PLANKS, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILE_SLAB, Blocks.POLISHED_ANDESITE, Blocks.GRAVEL, Blocks.LANTERN, Blocks.SPRUCE_DOOR, Blocks.SPRUCE_TRAPDOOR, Blocks.SPRUCE_FENCE, Blocks.QUARTZ_PILLAR, Blocks.GOLD_BLOCK),
			"Le dernier royaume des hommes, bâti autour du lieu où le Cœur d'Aldoria a éclaté."),
	SYLVAELLE("sylvaelle", "Sylvaëlle", "Elfes", 0x7DCEA0, "Le Haut-roi Thalion",
			List.of(Biomes.BIRCH_FOREST, Biomes.OLD_GROWTH_BIRCH_FOREST, Biomes.CHERRY_GROVE, Biomes.FLOWER_FOREST),
			VillagerType.JUNGLE, 1.05, 900, 45,
			new Style(Blocks.MOSSY_STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.BIRCH_PLANKS, Blocks.BIRCH_LOG, Blocks.CHERRY_PLANKS, Blocks.CHERRY_STAIRS, Blocks.CHERRY_SLAB, Blocks.MOSS_BLOCK, Blocks.MOSSY_COBBLESTONE, Blocks.LANTERN, Blocks.CHERRY_DOOR, Blocks.CHERRY_TRAPDOOR, Blocks.BIRCH_FENCE, Blocks.FLOWERING_AZALEA_LEAVES, Blocks.EMERALD_BLOCK),
			"Les elfes gardent les forêts claires. Ils n'ont jamais pardonné aux hommes d'avoir laissé le Cœur se briser."),
	GOR_THAK("gor_thak", "Gor'Thak", "Orcs", 0x8DB255, "Le Chef de guerre Grosh",
			List.of(Biomes.SAVANNA, Biomes.SAVANNA_PLATEAU, Biomes.WINDSWEPT_SAVANNA),
			VillagerType.SAVANNA, 1.15, 1400, 100,
			new Style(Blocks.MUD_BRICKS, Blocks.PACKED_MUD, Blocks.PACKED_MUD, Blocks.ACACIA_LOG, Blocks.ACACIA_PLANKS, Blocks.MUD_BRICK_STAIRS, Blocks.MUD_BRICK_SLAB, Blocks.COARSE_DIRT, Blocks.PACKED_MUD, Blocks.LANTERN, Blocks.ACACIA_DOOR, Blocks.ACACIA_TRAPDOOR, Blocks.ACACIA_FENCE, Blocks.BONE_BLOCK, Blocks.IRON_BLOCK),
			"Les clans orcs des savanes ne respectent qu'une chose : la force. Prouve la tienne."),
	KHAZ_DURIM("khaz_durim", "Khaz-Durim", "Nains", 0xCA8A4A, "Le Roi Borin Barbe-de-Fer",
			List.of(Biomes.TAIGA, Biomes.SNOWY_TAIGA, Biomes.GROVE, Biomes.SNOWY_PLAINS, Biomes.OLD_GROWTH_SPRUCE_TAIGA),
			VillagerType.SNOW, 0.75, 1800, 180,
			new Style(Blocks.DEEPSLATE_BRICKS, Blocks.COBBLED_DEEPSLATE, Blocks.SPRUCE_PLANKS, Blocks.STRIPPED_SPRUCE_LOG, Blocks.DARK_OAK_PLANKS, Blocks.COBBLED_DEEPSLATE_STAIRS, Blocks.COBBLED_DEEPSLATE_SLAB, Blocks.POLISHED_DEEPSLATE, Blocks.COBBLED_DEEPSLATE, Blocks.LANTERN, Blocks.SPRUCE_DOOR, Blocks.SPRUCE_TRAPDOOR, Blocks.SPRUCE_FENCE, Blocks.ANVIL, Blocks.GOLD_BLOCK),
			"Sous la neige, les forges des nains ne s'éteignent jamais. Ils fabriquent les meilleures armes du monde."),
	PYRRHOS("pyrrhos", "Pyrrhos", "Draconides", 0xE67E22, "L'Impératrice Syraxa",
			List.of(Biomes.DESERT, Biomes.BADLANDS, Biomes.WOODED_BADLANDS),
			VillagerType.DESERT, 1.1, 2200, 270,
			new Style(Blocks.CUT_RED_SANDSTONE, Blocks.RED_SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.STRIPPED_ACACIA_LOG, Blocks.JUNGLE_PLANKS, Blocks.RED_NETHER_BRICK_STAIRS, Blocks.RED_NETHER_BRICK_SLAB, Blocks.SMOOTH_SANDSTONE, Blocks.SAND, Blocks.LANTERN, Blocks.JUNGLE_DOOR, Blocks.JUNGLE_TRAPDOOR, Blocks.JUNGLE_FENCE, Blocks.MAGMA_BLOCK, Blocks.GOLD_BLOCK),
			"Descendants des dragons, les draconides règnent sur les sables. Leur impératrice dit entendre l'éclat de feu."),
	UMBRA("umbra", "Umbra", "Ombrelins", 0x9B59B6, "L'Archonte Veyl",
			List.of(Biomes.DARK_FOREST, Biomes.PALE_GARDEN, Biomes.SWAMP, Biomes.MANGROVE_SWAMP),
			VillagerType.SWAMP, 0.9, 2600, 225,
			new Style(Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.BLACKSTONE, Blocks.PURPUR_BLOCK, Blocks.DARK_OAK_LOG, Blocks.DARK_OAK_PLANKS, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Blocks.POLISHED_BLACKSTONE_BRICK_SLAB, Blocks.POLISHED_BLACKSTONE, Blocks.BLACKSTONE, Blocks.SOUL_LANTERN, Blocks.DARK_OAK_DOOR, Blocks.DARK_OAK_TRAPDOOR, Blocks.DARK_OAK_FENCE, Blocks.CRYING_OBSIDIAN, Blocks.AMETHYST_BLOCK),
			"Les ombrelins vivent entre le jour et la nuit. Certains disent qu'ils ont pactisé avec le Néant ; eux disent l'avoir étudié.");

	/** Blocs de la capitale. */
	public record Style(Block base, Block base2, Block daub, Block log, Block planks, Block roofStairs, Block roofSlab, Block floor, Block path,
						Block light, Block door, Block trapdoor, Block fence, Block statue, Block treasure) {
	}

	public final String id;
	public final String name;
	public final String people;
	public final int color;
	public final String ruler;
	public final List<ResourceKey<Biome>> biomes;
	public final ResourceKey<VillagerType> villager;
	public final double scale;
	/** Distance approximative de la capitale au point d'apparition, et direction (degrés). */
	public final int distance, angle;
	public final Style style;
	public final String lore;

	Kingdom(String id, String name, String people, int color, String ruler, List<ResourceKey<Biome>> biomes,
			ResourceKey<VillagerType> villager, double scale, int distance, int angle, Style style, String lore) {
		this.id = id;
		this.name = name;
		this.people = people;
		this.color = color;
		this.ruler = ruler;
		this.biomes = biomes;
		this.villager = villager;
		this.scale = scale;
		this.distance = distance;
		this.angle = angle;
		this.style = style;
		this.lore = lore;
	}

	public static Kingdom byId(String id) {
		for (Kingdom k : values()) if (k.id.equals(id)) return k;
		return null;
	}

	/** Paliers de réputation. */
	public enum Tier {
		NEUTRE("Neutre", 0, 0f), AMI("Ami", 500, 0.05f), HONORE("Honoré", 2000, 0.10f), REVERE("Révéré", 6000, 0.15f), EXALTE("Exalté", 15000, 0.20f);

		public final String label;
		public final int min;
		public final float discount;

		Tier(String label, int min, float discount) {
			this.label = label;
			this.min = min;
			this.discount = discount;
		}

		public static Tier of(int rep) {
			Tier t = NEUTRE;
			for (Tier x : values()) if (rep >= x.min) t = x;
			return t;
		}

		public Tier next() {
			return this == EXALTE ? null : values()[ordinal() + 1];
		}
	}
}
