package com.carlostm2.rpgmod.world;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.item.Material;
import com.carlostm2.rpgmod.prof.Profession;
import com.carlostm2.rpgmod.prof.Professions;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Nouveaux gisements et essences d'arbres, générés dans le monde. Chaque minerai et chaque bois demande un niveau
 * de métier (Mineur ou Bûcheron), comme les zones de récolte de Wynncraft.
 */
public final class RpgBlocks {
	/** Minerai : bloc, matériau donné, niveau de Mineur requis, XP de métier. */
	public record Ore(Block block, Material material, int level, int xp) {
	}

	/** Essence : bûche, feuillage, niveau de Bûcheron requis. */
	public record Wood(String id, String name, Block log, Block leaves, int level, int xp) {
	}

	public static final Map<Block, Ore> ORES = new LinkedHashMap<>();
	public static final Map<Block, Wood> WOODS = new LinkedHashMap<>();
	public static final List<Wood> WOOD_LIST = new ArrayList<>();
	public static final List<Item> BLOCK_ITEMS = new ArrayList<>();
	/** Lanterne de mineur (plan débloqué en terminant la Mine abandonnée). */
	public static Item LANTERNE;
	/** Établi de forgemagie : écran des chances, et chances meilleures à proximité. */
	public static Block ETABLI_DE_FORGEMAGIE;

	private RpgBlocks() {
	}

	static Block block(String id, java.util.function.Function<BlockBehaviour.Properties, Block> f, BlockBehaviour.Properties props, boolean item) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, RpgMod.id(id));
		Block b = Registry.register(BuiltInRegistries.BLOCK, key, f.apply(props.setId(key)));
		if (item) {
			ResourceKey<Item> ik = ResourceKey.create(Registries.ITEM, RpgMod.id(id));
			BLOCK_ITEMS.add(Registry.register(BuiltInRegistries.ITEM, ik, new BlockItem(b, new Item.Properties().setId(ik).useBlockDescriptionPrefix())));
		}
		return b;
	}

	private static void ore(String id, Material m, int level, int xp, SoundType sound, float hardness, int light) {
		BlockBehaviour.Properties p = BlockBehaviour.Properties.of().strength(hardness, 3f).requiresCorrectToolForDrops().sound(sound);
		if (light > 0) p = p.lightLevel(s -> light);
		Block b = block(id, Block::new, p, true);
		ORES.put(b, new Ore(b, m, level, xp));
	}

	private static void wood(String id, String name, int level, int xp) {
		Block log = block("buche_" + id, RotatedPillarBlock::new, BlockBehaviour.Properties.of().strength(2.5f).sound(SoundType.WOOD).ignitedByLava(), true);
		Block leaves = block("feuillage_" + id, RpgLeavesBlock::new, BlockBehaviour.Properties.of().strength(0.2f).randomTicks().sound(SoundType.GRASS), false);
		Wood w = new Wood(id, name, log, leaves, level, xp);
		WOODS.put(log, w);
		WOOD_LIST.add(w);
		((RpgLeavesBlock) leaves).log = log;
		// Planches de la même essence (couleur tirée du cœur de la bûche).
		block("planches_" + id, Block::new, BlockBehaviour.Properties.of().strength(2f, 3f).sound(SoundType.WOOD).ignitedByLava(), true);
	}

	public static void init() {
		ore("minerai_de_lumicite", Material.CRISTAL_DE_LUMICITE, 1, 6, SoundType.STONE, 3f, 6);
		ore("minerai_d_orichalque", Material.ORICHALQUE_BRUT, 13, 10, SoundType.STONE, 3.5f, 0);
		ore("minerai_d_orichalque_des_abimes", Material.ORICHALQUE_BRUT, 13, 10, SoundType.DEEPSLATE, 4.5f, 0);
		ore("minerai_d_adamantite", Material.ADAMANTITE_BRUTE, 28, 15, SoundType.DEEPSLATE, 5f, 0);
		ore("minerai_d_infernite", Material.INFERNITE_BRUTE, 47, 20, SoundType.NETHERRACK, 3f, 3);
		ore("minerai_d_astralite", Material.ASTRALITE_BRUTE, 61, 30, SoundType.STONE, 4f, 9);
		ore("minerai_de_pyrolithe", Material.PYROLITHE_BRUTE, 70, 36, SoundType.BASALT, 4.5f, 5);
		ore("minerai_de_sanguinite", Material.SANGUINITE, 82, 42, SoundType.SOUL_SOIL, 4f, 4);
		ore("minerai_de_neantite", Material.NEANTITE_BRUTE, 92, 50, SoundType.STONE, 5f, 0);
		ore("minerai_d_etherium", Material.ETHERIUM, 100, 60, SoundType.AMETHYST, 5.5f, 10);
		ore("minerai_de_glacite", Material.GLACITE_BRUTE, 95, 55, SoundType.DEEPSLATE, 5f, 4);
		ore("minerai_de_titanite", Material.TITANITE_BRUTE, 100, 70, SoundType.DEEPSLATE, 6f, 0);
		ore("minerai_de_spectrite", Material.SPECTRITE, 100, 80, SoundType.AMETHYST, 5.5f, 7);
		ore("minerai_de_fulgurite", Material.FULGURITE, 100, 90, SoundType.STONE, 5.5f, 9);
		ore("minerai_d_ascendium", Material.ASCENDIUM, 100, 110, SoundType.AMETHYST, 6.5f, 12);
		// Blocs de construction royaux (marbre, pierre et dalles dorées).
		for (String id : new String[]{"marbre_blanc", "marbre_noir", "pierre_royale", "brique_royale", "dalle_doree"})
			block(id, Block::new, BlockBehaviour.Properties.of().strength(2f, 6f).requiresCorrectToolForDrops().sound(SoundType.STONE), true);
		block("pilier_royal", RotatedPillarBlock::new, BlockBehaviour.Properties.of().strength(2f, 6f).requiresCorrectToolForDrops().sound(SoundType.STONE), true);

		block("lanterne_de_mineur", LanternShape::new, BlockBehaviour.Properties.of().strength(1f).lightLevel(s -> 15).sound(SoundType.LANTERN).noOcclusion(), true);
		LANTERNE = BLOCK_ITEMS.get(BLOCK_ITEMS.size() - 1);
		ETABLI_DE_FORGEMAGIE = block("etabli_de_forgemagie", ForgeBench::new, BlockBehaviour.Properties.of().strength(2.5f).sound(SoundType.WOOD).lightLevel(s -> 7), true);
		wood("argent", "Bouleau d'argent", 1, 4);
		wood("sang", "Arbre de sang", 14, 7);
		wood("givre", "Pin de givre", 31, 10);
		wood("celeste", "Arbre céleste", 52, 14);

		// Génération : les gisements et les arbres sont décrits dans data/rpgmod/worldgen.
		addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.UNDERGROUND_ORES, "lumicite");
		addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.UNDERGROUND_ORES, "orichalque");
		addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.UNDERGROUND_ORES, "adamantite");
		addFeature(BiomeSelectors.foundInTheNether(), GenerationStep.Decoration.UNDERGROUND_ORES, "infernite");
		addFeature(BiomeSelectors.foundInTheEnd(), GenerationStep.Decoration.UNDERGROUND_ORES, "astralite");
		addFeature(BiomeSelectors.foundInTheNether(), GenerationStep.Decoration.UNDERGROUND_ORES, "pyrolithe");
		addFeature(BiomeSelectors.foundInTheNether(), GenerationStep.Decoration.UNDERGROUND_ORES, "sanguinite");
		addFeature(BiomeSelectors.foundInTheEnd(), GenerationStep.Decoration.UNDERGROUND_ORES, "neantite");
		addFeature(BiomeSelectors.foundInTheEnd(), GenerationStep.Decoration.UNDERGROUND_ORES, "etherium");
		addFeature(BiomeSelectors.includeByKey(Biomes.SNOWY_PLAINS, Biomes.ICE_SPIKES, Biomes.SNOWY_TAIGA, Biomes.SNOWY_SLOPES, Biomes.FROZEN_PEAKS, Biomes.GROVE,
				Biomes.JAGGED_PEAKS), GenerationStep.Decoration.UNDERGROUND_ORES, "glacite");
		addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.UNDERGROUND_ORES, "titanite");
		addFeature(BiomeSelectors.foundInTheEnd(), GenerationStep.Decoration.UNDERGROUND_ORES, "spectrite");
		addFeature(BiomeSelectors.includeByKey(Biomes.JAGGED_PEAKS, Biomes.STONY_PEAKS, Biomes.FROZEN_PEAKS, Biomes.WINDSWEPT_HILLS), GenerationStep.Decoration.UNDERGROUND_ORES, "fulgurite");
		addFeature(BiomeSelectors.foundInTheEnd(), GenerationStep.Decoration.UNDERGROUND_ORES, "ascendium");
		addFeature(BiomeSelectors.includeByKey(Biomes.BIRCH_FOREST, Biomes.OLD_GROWTH_BIRCH_FOREST, Biomes.PLAINS, Biomes.MEADOW, Biomes.FOREST,
				Biomes.FLOWER_FOREST), GenerationStep.Decoration.VEGETAL_DECORATION, "arbres_argent");
		addFeature(BiomeSelectors.includeByKey(Biomes.DARK_FOREST, Biomes.SWAMP, Biomes.MANGROVE_SWAMP, Biomes.PALE_GARDEN),
				GenerationStep.Decoration.VEGETAL_DECORATION, "arbres_sang");
		addFeature(BiomeSelectors.includeByKey(Biomes.TAIGA, Biomes.SNOWY_TAIGA, Biomes.OLD_GROWTH_PINE_TAIGA, Biomes.OLD_GROWTH_SPRUCE_TAIGA,
				Biomes.GROVE, Biomes.SNOWY_PLAINS, Biomes.WINDSWEPT_FOREST), GenerationStep.Decoration.VEGETAL_DECORATION, "arbres_givre");
		addFeature(BiomeSelectors.includeByKey(Biomes.JUNGLE, Biomes.SPARSE_JUNGLE, Biomes.BAMBOO_JUNGLE, Biomes.CHERRY_GROVE, Biomes.SAVANNA_PLATEAU,
				Biomes.WINDSWEPT_SAVANNA), GenerationStep.Decoration.VEGETAL_DECORATION, "arbres_celeste");

		// Niveau de métier requis : sinon le bloc résiste.
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, be) -> {
			if (!(player instanceof ServerPlayer p) || p.isCreative()) return true;
			Ore o = ORES.get(state.getBlock());
			if (o != null && Professions.level100(p, Profession.MINEUR) < o.level()) {
				p.sendOverlayMessage(Component.literal("Il faut Mineur niveau " + o.level() * 2 + " pour extraire ce minerai.").withStyle(ChatFormatting.RED));
				return false;
			}
			Wood w = WOODS.get(state.getBlock());
			if (w != null && Professions.level100(p, Profession.BUCHERON) < w.level()) {
				p.sendOverlayMessage(Component.literal("Il faut Bûcheron niveau " + w.level() * 2 + " pour couper " + w.name() + ".").withStyle(ChatFormatting.RED));
				return false;
			}
			return true;
		});
	}

	private static void addFeature(java.util.function.Predicate<net.fabricmc.fabric.api.biome.v1.BiomeSelectionContext> where,
								   GenerationStep.Decoration step, String id) {
		BiomeModifications.addFeature(where, step, ResourceKey.create(Registries.PLACED_FEATURE, RpgMod.id(id)));
	}

	/** Établi de forgemagie : clic droit pour ouvrir l'écran (côté client). */
	public static class ForgeBench extends Block {
		public ForgeBench(Properties p) {
			super(p);
		}

		@Override
		protected net.minecraft.world.InteractionResult useWithoutItem(net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.level.Level level,
																		  BlockPos pos, net.minecraft.world.entity.player.Player player, net.minecraft.world.phys.BlockHitResult hit) {
			if (level.isClientSide() && com.carlostm2.rpgmod.prof.Forgemagie.OPEN_BENCH != null) com.carlostm2.rpgmod.prof.Forgemagie.OPEN_BENCH.run();
			return net.minecraft.world.InteractionResult.SUCCESS;
		}

		@Override
		protected net.minecraft.world.InteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, net.minecraft.world.level.block.state.BlockState state,
																   net.minecraft.world.level.Level level, BlockPos pos, net.minecraft.world.entity.player.Player player,
																   net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit) {
			return useWithoutItem(state, level, pos, player, hit);
		}
	}

	/** Petite lanterne posée au sol. */
	public static class LanternShape extends Block {
		private static final net.minecraft.world.phys.shapes.VoxelShape SHAPE = Block.box(5, 0, 5, 11, 10, 11);

		public LanternShape(BlockBehaviour.Properties p) {
			super(p);
		}

		@Override
		protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos,
																	  net.minecraft.world.phys.shapes.CollisionContext ctx) {
			return SHAPE;
		}
	}

	/** Feuillage des nouveaux arbres : se fane quand plus aucune bûche de son essence n'est proche. */
	public static class RpgLeavesBlock extends Block {
		Block log;

		public RpgLeavesBlock(BlockBehaviour.Properties p) {
			super(p);
		}

		@Override
		protected boolean isRandomlyTicking(BlockState state) {
			return true;
		}

		@Override
		protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
			BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
			for (int dx = -4; dx <= 4; dx++)
				for (int dy = -5; dy <= 3; dy++)
					for (int dz = -4; dz <= 4; dz++)
						if (level.getBlockState(m.setWithOffset(pos, dx, dy, dz)).is(log)) return;
			level.removeBlock(pos, false);
		}
	}
}
