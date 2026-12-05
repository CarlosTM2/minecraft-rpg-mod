package com.carlostm2.rpgmod.dungeon;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Random;

/**
 * Habillage des donjons : chaque univers a sa palette (sols variés, frises, piliers, lumières, objets suspendus) et
 * ses pièces de décor (tombes, étais de mine, racines géantes, pics de glace, sarcophages…). Le décor reste sur le
 * pourtour des salles : le centre est laissé libre pour les combats et les mécaniques.
 */
final class Decor {
	/** Palette d'un univers. */
	record Style(BlockState[] floor, BlockState trim, BlockState wall, BlockState wallAlt, BlockState pillar, BlockState ceiling, BlockState light,
				 BlockState hanging, BlockState[] props, BlockState pit, Piece piece, Piece hall) {
	}

	/** Pièce de décor posée au sol en (x, y, z) ; {@code r} pour les variations. */
	interface Piece {
		void place(DungeonInstance.BlockSetter s, int x, int y, int z, Random r);
	}

	private Decor() {
	}

	static BlockState b(Block b) {
		BlockState st = b.defaultBlockState();
		// Les feuilles posées à la main ne doivent pas pourrir.
		if (st.hasProperty(net.minecraft.world.level.block.LeavesBlock.PERSISTENT)) st = st.setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true);
		return st;
	}

	static BlockState[] bs(Block... b) {
		BlockState[] out = new BlockState[b.length];
		for (int i = 0; i < b.length; i++) out[i] = b(b[i]);
		return out;
	}

	static BlockState hangingLantern(Block lantern) {
		return lantern.defaultBlockState().setValue(LanternBlock.HANGING, true);
	}

	static BlockState log(Block b, Direction.Axis a) {
		return b.defaultBlockState().setValue(RotatedPillarBlock.AXIS, a);
	}

	// ------------------------------------------------------------------ pièces génériques

	/** Colonne effilée : socle 3×3 puis pointe. */
	static Piece spike(Block base, Block tip, int h) {
		return (s, x, y, z, r) -> {
			int hh = h + r.nextInt(3);
			for (int dy = 0; dy < hh; dy++) {
				boolean wide = dy < hh / 3;
				for (int dx = -1; dx <= 1; dx++)
					for (int dz = -1; dz <= 1; dz++) {
						if (!wide && (dx != 0 || dz != 0)) continue;
						if (wide && Math.abs(dx) + Math.abs(dz) == 2 && dy > 0) continue;
						s.set(x + dx, y + dy, z + dz, b(dy == hh - 1 ? tip : base));
					}
			}
		};
	}

	/** Mare peu profonde (le bassin est creusé dans le sol). */
	static Piece pool(Block liquid, Block rim, Block plant) {
		return (s, x, y, z, r) -> {
			for (int dx = -2; dx <= 2; dx++)
				for (int dz = -2; dz <= 2; dz++) {
					if (Math.abs(dx) == 2 && Math.abs(dz) == 2) continue;
					boolean edge = Math.abs(dx) == 2 || Math.abs(dz) == 2;
					s.set(x + dx, y - 1, z + dz, edge ? b(rim) : b(liquid));
					s.set(x + dx, y - 2, z + dz, b(rim));
					if (!edge && plant != null && r.nextInt(3) == 0) s.set(x + dx, y, z + dz, b(plant));
				}
		};
	}

	/** Tombe : stèle (muret) et dalle. */
	static Piece grave(Block wall, Block slab, Block head) {
		return (s, x, y, z, r) -> {
			s.set(x, y, z, b(wall));
			s.set(x, y + 1, z, b(head));
			s.set(x + 1, y, z, b(slab));
			s.set(x + 2, y, z, b(slab));
		};
	}

	/** Tas d'objets (caisses, tonneaux…). */
	static Piece pile(Block... blocks) {
		return (s, x, y, z, r) -> {
			for (int dx = 0; dx <= 1; dx++)
				for (int dz = 0; dz <= 1; dz++) {
					s.set(x + dx, y, z + dz, b(blocks[r.nextInt(blocks.length)]));
					if (r.nextBoolean()) s.set(x + dx, y + 1, z + dz, b(blocks[r.nextInt(blocks.length)]));
				}
		};
	}

	/** Souche ou arbre mort : tronc, racines et feuillage. */
	static Piece tree(Block logB, Block leaves, int h) {
		return (s, x, y, z, r) -> {
			int hh = h + r.nextInt(2);
			for (int dy = 0; dy < hh; dy++) s.set(x, y + dy, z, b(logB));
			for (Direction d : Direction.Plane.HORIZONTAL) s.set(x + d.getStepX(), y, z + d.getStepZ(), log(logB, d.getAxis()));
			if (leaves != null) for (int dx = -1; dx <= 1; dx++)
				for (int dz = -1; dz <= 1; dz++)
					for (int dy = 0; dy <= 1; dy++) if (r.nextInt(4) != 0) s.set(x + dx, y + hh + dy, z + dz, b(leaves));
		};
	}

	/** Sarcophage : coffre de pierre allongé, couvercle ciselé. */
	static Piece sarcophagus(Block body, Block lid) {
		return (s, x, y, z, r) -> {
			for (int dx = 0; dx < 3; dx++) {
				s.set(x + dx, y, z, b(body));
				s.set(x + dx, y + 1, z, b(dx == 1 ? lid : body));
			}
		};
	}

	/** Statue : socle, corps, tête. */
	static Piece statue(Block base, Block body, Block head) {
		return (s, x, y, z, r) -> {
			s.set(x, y, z, b(base));
			s.set(x, y + 1, z, b(body));
			s.set(x, y + 2, z, b(body));
			s.set(x, y + 3, z, b(head));
		};
	}

	/** Feu de camp entouré de bûches. */
	static Piece camp(Block seat) {
		return (s, x, y, z, r) -> {
			s.set(x, y, z, Blocks.CAMPFIRE.defaultBlockState());
			for (Direction d : Direction.Plane.HORIZONTAL) s.set(x + d.getStepX() * 2, y, z + d.getStepZ() * 2, log(seat, d.getClockWise().getAxis()));
		};
	}

	/** Fontaine : bassin et jet (bloc lumineux au centre). */
	static Piece fountain(Block rim, Block liquid, Block light) {
		return (s, x, y, z, r) -> {
			for (int dx = -2; dx <= 2; dx++)
				for (int dz = -2; dz <= 2; dz++) {
					boolean edge = Math.abs(dx) == 2 || Math.abs(dz) == 2;
					s.set(x + dx, y, z + dz, edge ? b(rim) : b(liquid));
					s.set(x + dx, y - 1, z + dz, b(rim));
				}
			s.set(x, y, z, b(rim));
			s.set(x, y + 1, z, b(rim));
			s.set(x, y + 2, z, b(light));
		};
	}

	// ------------------------------------------------------------------ univers

	static Style style(Dungeon def) {
		String id = def.id();
		return switch (id) {
			case "crypte_des_marais" -> new Style(bs(Blocks.MUD_BRICKS, Blocks.MUD_BRICKS, Blocks.PACKED_MUD, Blocks.MOSSY_COBBLESTONE, Blocks.MUD),
					b(Blocks.MOSSY_STONE_BRICKS), b(Blocks.MOSSY_STONE_BRICKS), b(Blocks.CRACKED_STONE_BRICKS), b(Blocks.STONE_BRICKS), b(Blocks.STONE_BRICKS),
					b(Blocks.SHROOMLIGHT), hangingLantern(Blocks.SOUL_LANTERN),
					bs(Blocks.COBWEB, Blocks.SKELETON_SKULL, Blocks.BONE_BLOCK, Blocks.MOSS_CARPET, Blocks.CANDLE, Blocks.BROWN_MUSHROOM, Blocks.MANGROVE_ROOTS),
					b(Blocks.MUD),
					pickOne(grave(Blocks.MOSSY_COBBLESTONE_WALL, Blocks.STONE_BRICK_SLAB, Blocks.SKELETON_SKULL), pool(Blocks.WATER, Blocks.MUD, Blocks.LILY_PAD),
							sarcophagus(Blocks.MOSSY_STONE_BRICKS, Blocks.CHISELED_STONE_BRICKS)),
					fountain(Blocks.MOSSY_STONE_BRICKS, Blocks.WATER, Blocks.SOUL_LANTERN));
			case "racines_de_l_ancien" -> new Style(bs(Blocks.ROOTED_DIRT, Blocks.MOSS_BLOCK, Blocks.ROOTED_DIRT, Blocks.COARSE_DIRT, Blocks.PODZOL),
					b(Blocks.DARK_OAK_PLANKS), b(Blocks.DARK_OAK_LOG), b(Blocks.STRIPPED_DARK_OAK_LOG), b(Blocks.DARK_OAK_LOG), b(Blocks.DARK_OAK_LEAVES),
					b(Blocks.OCHRE_FROGLIGHT), b(Blocks.HANGING_ROOTS),
					bs(Blocks.FERN, Blocks.MOSS_CARPET, Blocks.AZALEA, Blocks.FLOWERING_AZALEA, Blocks.RED_MUSHROOM, Blocks.LARGE_FERN),
					b(Blocks.ROOTED_DIRT),
					pickOne(tree(Blocks.DARK_OAK_LOG, Blocks.DARK_OAK_LEAVES, 4), tree(Blocks.MANGROVE_LOG, Blocks.AZALEA_LEAVES, 3), pool(Blocks.WATER, Blocks.MOSS_BLOCK, Blocks.LILY_PAD)),
					tree(Blocks.DARK_OAK_LOG, Blocks.FLOWERING_AZALEA_LEAVES, 6));
			case "tombeau_des_sables" -> new Style(bs(Blocks.SMOOTH_SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.SAND, Blocks.CUT_SANDSTONE),
					b(Blocks.CHISELED_SANDSTONE), b(Blocks.CUT_SANDSTONE), b(Blocks.CHISELED_SANDSTONE), b(Blocks.SANDSTONE), b(Blocks.SMOOTH_SANDSTONE),
					b(Blocks.GLOWSTONE), b(Blocks.COBWEB),
					bs(Blocks.DECORATED_POT, Blocks.DEAD_BUSH, Blocks.SKELETON_SKULL, Blocks.CANDLE, Blocks.SAND, Blocks.RAW_GOLD_BLOCK),
					b(Blocks.SAND),
					pickOne(sarcophagus(Blocks.SANDSTONE, Blocks.CHISELED_SANDSTONE), statue(Blocks.CUT_SANDSTONE, Blocks.SANDSTONE, Blocks.CHISELED_SANDSTONE),
							pile(Blocks.RAW_GOLD_BLOCK, Blocks.DECORATED_POT, Blocks.SAND)),
					statue(Blocks.GOLD_BLOCK, Blocks.CHISELED_SANDSTONE, Blocks.CARVED_PUMPKIN));
			case "glacier_hurlant" -> new Style(bs(Blocks.SNOW_BLOCK, Blocks.SNOW_BLOCK, Blocks.PACKED_ICE, Blocks.SNOW_BLOCK),
					b(Blocks.BLUE_ICE), b(Blocks.PACKED_ICE), b(Blocks.BLUE_ICE), b(Blocks.PACKED_ICE), b(Blocks.PACKED_ICE),
					b(Blocks.SEA_LANTERN), b(Blocks.ICE),
					bs(Blocks.SNOW, Blocks.SNOW, Blocks.ICE, Blocks.SKELETON_SKULL, Blocks.SPRUCE_FENCE),
					b(Blocks.ICE),
					pickOne(spike(Blocks.PACKED_ICE, Blocks.ICE, 5), spike(Blocks.BLUE_ICE, Blocks.PACKED_ICE, 4), pile(Blocks.SNOW_BLOCK, Blocks.PACKED_ICE)),
					spike(Blocks.BLUE_ICE, Blocks.SEA_LANTERN, 7));
			case "citadelle_du_neant" -> new Style(bs(Blocks.POLISHED_BLACKSTONE, Blocks.POLISHED_BLACKSTONE, Blocks.OBSIDIAN, Blocks.BLACKSTONE, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS),
					b(Blocks.PURPUR_BLOCK), b(Blocks.POLISHED_BLACKSTONE_BRICKS), b(Blocks.CHISELED_POLISHED_BLACKSTONE), b(Blocks.OBSIDIAN), b(Blocks.BLACKSTONE),
					b(Blocks.PEARLESCENT_FROGLIGHT), hangingLantern(Blocks.SOUL_LANTERN),
					bs(Blocks.SCULK_VEIN, Blocks.SCULK, Blocks.END_ROD, Blocks.CANDLE, Blocks.CHORUS_FLOWER),
					b(Blocks.OBSIDIAN),
					pickOne(spike(Blocks.OBSIDIAN, Blocks.CRYING_OBSIDIAN, 5), statue(Blocks.PURPUR_PILLAR, Blocks.OBSIDIAN, Blocks.DRAGON_HEAD), spike(Blocks.PURPUR_BLOCK, Blocks.END_ROD, 4)),
					spike(Blocks.OBSIDIAN, Blocks.END_ROD, 8));
			case "mine_abandonnee" -> new Style(bs(Blocks.COBBLED_DEEPSLATE, Blocks.COBBLED_DEEPSLATE, Blocks.GRAVEL, Blocks.DEEPSLATE_TILES, Blocks.TUFF),
					b(Blocks.SPRUCE_PLANKS), b(Blocks.DEEPSLATE_BRICKS), b(Blocks.DEEPSLATE_COAL_ORE), b(Blocks.OAK_LOG), b(Blocks.DEEPSLATE_TILES),
					b(Blocks.GLOWSTONE), hangingLantern(Blocks.LANTERN),
					bs(Blocks.COBWEB, Blocks.RAIL, Blocks.BARREL, Blocks.GRAVEL, Blocks.DEEPSLATE_IRON_ORE, Blocks.POINTED_DRIPSTONE),
					b(Blocks.GRAVEL),
					pickOne(pile(Blocks.BARREL, Blocks.SPRUCE_PLANKS, Blocks.RAW_IRON_BLOCK), spike(Blocks.DRIPSTONE_BLOCK, Blocks.POINTED_DRIPSTONE, 4), pile(Blocks.GRAVEL, Blocks.COAL_ORE, Blocks.IRON_ORE)),
					pile(Blocks.BARREL, Blocks.HAY_BLOCK, Blocks.SPRUCE_PLANKS));
			case "repaire_des_brigands" -> new Style(bs(Blocks.COARSE_DIRT, Blocks.SPRUCE_PLANKS, Blocks.COARSE_DIRT, Blocks.PACKED_MUD),
					b(Blocks.SPRUCE_PLANKS), b(Blocks.SPRUCE_PLANKS), b(Blocks.STRIPPED_SPRUCE_LOG), b(Blocks.SPRUCE_LOG), b(Blocks.SPRUCE_PLANKS),
					b(Blocks.GLOWSTONE), hangingLantern(Blocks.LANTERN),
					bs(Blocks.BARREL, Blocks.HAY_BLOCK, Blocks.CRAFTING_TABLE, Blocks.FLETCHING_TABLE, Blocks.ANVIL, Blocks.TARGET, Blocks.SPRUCE_FENCE),
					b(Blocks.HAY_BLOCK),
					pickOne(pile(Blocks.BARREL, Blocks.HAY_BLOCK, Blocks.SPRUCE_PLANKS), camp(Blocks.SPRUCE_LOG), pile(Blocks.BARREL, Blocks.RAW_GOLD_BLOCK, Blocks.BARREL)),
					camp(Blocks.STRIPPED_SPRUCE_LOG));
			case "ruines_de_la_jungle" -> new Style(bs(Blocks.MOSSY_COBBLESTONE, Blocks.MOSS_BLOCK, Blocks.MOSSY_STONE_BRICKS, Blocks.COBBLESTONE),
					b(Blocks.CHISELED_STONE_BRICKS), b(Blocks.MOSSY_STONE_BRICKS), b(Blocks.MOSSY_COBBLESTONE), b(Blocks.CHISELED_STONE_BRICKS), b(Blocks.JUNGLE_LEAVES),
					b(Blocks.VERDANT_FROGLIGHT), b(Blocks.CAVE_VINES_PLANT),
					bs(Blocks.FERN, Blocks.LARGE_FERN, Blocks.MOSS_CARPET, Blocks.SHORT_GRASS, Blocks.FLOWERING_AZALEA, Blocks.MELON),
					b(Blocks.WATER),
					pickOne(tree(Blocks.JUNGLE_LOG, Blocks.JUNGLE_LEAVES, 4), statue(Blocks.MOSSY_COBBLESTONE, Blocks.CHISELED_STONE_BRICKS, Blocks.CREEPER_HEAD),
							pool(Blocks.WATER, Blocks.MOSSY_COBBLESTONE, Blocks.LILY_PAD)),
					statue(Blocks.CHISELED_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.EMERALD_BLOCK));
			case "caverne_de_cristal" -> new Style(bs(Blocks.SMOOTH_BASALT, Blocks.CALCITE, Blocks.TUFF, Blocks.SMOOTH_BASALT),
					b(Blocks.POLISHED_TUFF), b(Blocks.CALCITE), b(Blocks.TUFF_BRICKS), b(Blocks.AMETHYST_BLOCK), b(Blocks.CALCITE),
					b(Blocks.PEARLESCENT_FROGLIGHT), Blocks.POINTED_DRIPSTONE.defaultBlockState().setValue(net.minecraft.world.level.block.PointedDripstoneBlock.TIP_DIRECTION, Direction.DOWN),
					bs(Blocks.AMETHYST_CLUSTER, Blocks.LARGE_AMETHYST_BUD, Blocks.MEDIUM_AMETHYST_BUD, Blocks.CALCITE, Blocks.TINTED_GLASS),
					b(Blocks.TINTED_GLASS),
					pickOne(spike(Blocks.AMETHYST_BLOCK, Blocks.AMETHYST_CLUSTER, 5), spike(Blocks.CALCITE, Blocks.AMETHYST_BLOCK, 4), spike(Blocks.TINTED_GLASS, Blocks.AMETHYST_CLUSTER, 3)),
					spike(Blocks.BUDDING_AMETHYST, Blocks.AMETHYST_CLUSTER, 7));
			case "temple_englouti" -> new Style(bs(Blocks.PRISMARINE, Blocks.PRISMARINE_BRICKS, Blocks.DARK_PRISMARINE, Blocks.PRISMARINE),
					b(Blocks.DARK_PRISMARINE), b(Blocks.PRISMARINE_BRICKS), b(Blocks.PRISMARINE), b(Blocks.DARK_PRISMARINE), b(Blocks.PRISMARINE_BRICKS),
					b(Blocks.SEA_LANTERN), hangingLantern(Blocks.SOUL_LANTERN),
					bs(Blocks.SEA_PICKLE, Blocks.WET_SPONGE, Blocks.SPONGE, Blocks.DARK_PRISMARINE, Blocks.SAND),
					b(Blocks.WATER),
					pickOne(pool(Blocks.WATER, Blocks.DARK_PRISMARINE, Blocks.SEAGRASS), statue(Blocks.DARK_PRISMARINE, Blocks.PRISMARINE_BRICKS, Blocks.SEA_LANTERN),
							pile(Blocks.WET_SPONGE, Blocks.SPONGE, Blocks.DARK_PRISMARINE)),
					fountain(Blocks.DARK_PRISMARINE, Blocks.WATER, Blocks.SEA_LANTERN));
			default -> {
				Dungeon.Theme t = def.theme();
				yield new Style(bs(t.floor(), t.floor(), t.pillar()), b(t.pillar()), b(t.wall()), b(t.pillar()), b(t.pillar()), b(t.ceiling()), b(t.light()),
						b(Blocks.COBWEB), t.deco() == null ? bs(Blocks.COBWEB) : bs(t.deco()), b(t.floor()),
						spike(t.pillar(), t.light(), 4), statue(t.pillar(), t.wall(), t.light()));
			}
		};
	}

	/**
	 * Matériaux de relief d'un univers : palette des murs du plus clair au plus sombre (dégradé + usure), escaliers et
	 * dalles pour les corniches, les consoles et les voûtes, et une petite scène qui raconte quelque chose.
	 */
	record Extra(BlockState[] palette, Block stairs, Block slab, Piece story) {
	}

	static Extra extra(Dungeon def) {
		return switch (def.id()) {
			case "crypte_des_marais" -> new Extra(bs(Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_COBBLESTONE, Blocks.MUD_BRICKS),
					Blocks.MOSSY_STONE_BRICK_STAIRS, Blocks.STONE_BRICK_SLAB, (s, x, y, z, r) -> {
						// Cercueil éventré : dalles, os et crâne renversés.
						sarcophagus(Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_PLANKS).place(s, x, y, z, r);
						s.set(x + 1, y + 1, z, b(Blocks.AIR));
						s.set(x + 1, y, z + 1, b(Blocks.BONE_BLOCK));
						s.set(x + 2, y, z + 1, b(Blocks.SKELETON_SKULL));
						s.set(x, y, z + 1, b(Blocks.CANDLE));
					});
			case "racines_de_l_ancien" -> new Extra(bs(Blocks.STRIPPED_DARK_OAK_WOOD, Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_WOOD, Blocks.DARK_OAK_LOG, Blocks.ROOTED_DIRT, Blocks.MOSS_BLOCK),
					Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB, (s, x, y, z, r) -> {
						// Racine géante qui perce le sol.
						for (int k = 0; k < 4; k++) s.set(x + k, y + (k == 1 || k == 2 ? 1 : 0), z, log(Blocks.DARK_OAK_LOG, Direction.Axis.X));
						s.set(x + 1, y, z, b(Blocks.ROOTED_DIRT));
						s.set(x + 2, y, z, b(Blocks.ROOTED_DIRT));
						s.set(x + 1, y + 2, z, b(Blocks.MOSS_CARPET));
					});
			case "tombeau_des_sables" -> new Extra(bs(Blocks.SMOOTH_SANDSTONE, Blocks.CUT_SANDSTONE, Blocks.SANDSTONE, Blocks.SANDSTONE, Blocks.CHISELED_SANDSTONE, Blocks.SAND),
					Blocks.SANDSTONE_STAIRS, Blocks.CUT_SANDSTONE_SLAB, (s, x, y, z, r) -> {
						// Offrandes : jarres et or devant un petit autel.
						s.set(x, y, z, b(Blocks.CHISELED_SANDSTONE));
						s.set(x, y + 1, z, b(Blocks.CANDLE));
						s.set(x + 1, y, z, b(Blocks.DECORATED_POT));
						s.set(x - 1, y, z, b(Blocks.DECORATED_POT));
						s.set(x, y, z + 1, b(Blocks.RAW_GOLD_BLOCK));
					});
			case "glacier_hurlant" -> new Extra(bs(Blocks.SNOW_BLOCK, Blocks.POLISHED_DIORITE, Blocks.PACKED_ICE, Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.BLUE_ICE),
					Blocks.POLISHED_DIORITE_STAIRS, Blocks.POLISHED_DIORITE_SLAB, (s, x, y, z, r) -> {
						// Explorateur gelé : armure de glace et lance plantée.
						s.set(x, y, z, b(Blocks.ICE));
						s.set(x, y + 1, z, b(Blocks.SKELETON_SKULL));
						s.set(x + 1, y, z, b(Blocks.SPRUCE_FENCE));
						s.set(x + 1, y + 1, z, b(Blocks.SPRUCE_FENCE));
						s.set(x - 1, y, z, b(Blocks.SNOW));
					});
			case "citadelle_du_neant" -> new Extra(bs(Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.POLISHED_BLACKSTONE, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS, Blocks.BLACKSTONE, Blocks.OBSIDIAN),
					Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Blocks.POLISHED_BLACKSTONE_BRICK_SLAB, (s, x, y, z, r) -> {
						// Autel du Néant : obsidienne pleureuse, bougies, cristaux de purpur.
						s.set(x, y, z, b(Blocks.CRYING_OBSIDIAN));
						s.set(x, y + 1, z, b(Blocks.END_ROD));
						s.set(x + 1, y, z, b(Blocks.CANDLE));
						s.set(x - 1, y, z, b(Blocks.CANDLE));
						s.set(x, y, z + 1, b(Blocks.SCULK));
					});
			case "mine_abandonnee" -> new Extra(bs(Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.COBBLED_DEEPSLATE, Blocks.TUFF),
					Blocks.DEEPSLATE_BRICK_STAIRS, Blocks.DEEPSLATE_BRICK_SLAB, (s, x, y, z, r) -> {
						// Chantier abandonné : établi, rails tordus, tonneau renversé.
						s.set(x, y, z, b(Blocks.CRAFTING_TABLE));
						s.set(x + 1, y, z, b(Blocks.BARREL));
						s.set(x + 1, y + 1, z, b(Blocks.LANTERN));
						s.set(x, y, z + 1, b(Blocks.RAIL));
						s.set(x - 1, y, z, b(Blocks.GRAVEL));
					});
			case "repaire_des_brigands" -> new Extra(bs(Blocks.STRIPPED_SPRUCE_WOOD, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_WOOD, Blocks.SPRUCE_LOG, Blocks.COARSE_DIRT),
					Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_SLAB, (s, x, y, z, r) -> {
						// Table de jeu : tonneaux en guise de tabourets, butin au milieu.
						s.set(x, y, z, b(Blocks.SPRUCE_FENCE));
						s.set(x, y + 1, z, b(Blocks.SPRUCE_PRESSURE_PLATE));
						s.set(x + 1, y, z, b(Blocks.BARREL));
						s.set(x - 1, y, z, b(Blocks.BARREL));
						s.set(x, y, z + 1, b(Blocks.RAW_GOLD_BLOCK));
					});
			case "ruines_de_la_jungle" -> new Extra(bs(Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_COBBLESTONE, Blocks.MOSS_BLOCK),
					Blocks.MOSSY_STONE_BRICK_STAIRS, Blocks.MOSSY_STONE_BRICK_SLAB, (s, x, y, z, r) -> {
						// Colonne effondrée envahie de mousse.
						for (int k = 0; k < 4; k++) s.set(x + k, y, z, b(k % 2 == 0 ? Blocks.CHISELED_STONE_BRICKS : Blocks.MOSSY_STONE_BRICKS));
						s.set(x + 1, y + 1, z, b(Blocks.MOSS_CARPET));
						s.set(x + 3, y + 1, z, b(Blocks.FERN));
					});
			case "caverne_de_cristal" -> new Extra(bs(Blocks.CALCITE, Blocks.CALCITE, Blocks.TUFF_BRICKS, Blocks.TUFF, Blocks.SMOOTH_BASALT, Blocks.AMETHYST_BLOCK),
					Blocks.TUFF_BRICK_STAIRS, Blocks.TUFF_BRICK_SLAB, (s, x, y, z, r) -> {
						// Géode éclatée.
						s.set(x, y, z, b(Blocks.BUDDING_AMETHYST));
						s.set(x, y + 1, z, b(Blocks.AMETHYST_CLUSTER));
						s.set(x + 1, y, z, b(Blocks.CALCITE));
						s.set(x - 1, y, z, b(Blocks.SMOOTH_BASALT));
						s.set(x, y, z + 1, b(Blocks.LARGE_AMETHYST_BUD));
					});
			case "temple_englouti" -> new Extra(bs(Blocks.PRISMARINE_BRICKS, Blocks.PRISMARINE_BRICKS, Blocks.PRISMARINE, Blocks.PRISMARINE, Blocks.DARK_PRISMARINE, Blocks.WET_SPONGE),
					Blocks.PRISMARINE_BRICK_STAIRS, Blocks.PRISMARINE_BRICK_SLAB, (s, x, y, z, r) -> {
						// Statue renversée et flaque.
						s.set(x, y - 1, z, b(Blocks.WATER));
						s.set(x + 1, y - 1, z, b(Blocks.WATER));
						s.set(x, y, z + 1, b(Blocks.DARK_PRISMARINE));
						s.set(x + 1, y, z + 1, b(Blocks.PRISMARINE_BRICKS));
						s.set(x + 2, y, z + 1, b(Blocks.SEA_LANTERN));
					});
			default -> {
				Dungeon.Theme t = def.theme();
				yield new Extra(bs(t.wall(), t.wall(), t.pillar(), t.pillar()), Blocks.STONE_BRICK_STAIRS, Blocks.STONE_BRICK_SLAB, (s, x, y, z, r) -> s.set(x, y, z, b(t.pillar())));
			}
		};
	}

	static Piece pickOne(Piece... ps) {
		return (s, x, y, z, r) -> ps[r.nextInt(ps.length)].place(s, x, y, z, r);
	}
}
