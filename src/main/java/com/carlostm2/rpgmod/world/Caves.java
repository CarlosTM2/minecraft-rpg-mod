package com.carlostm2.rpgmod.world;

import com.carlostm2.rpgmod.mob.Monsters;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Grottes à la Wynncraft : une butte rocheuse, une entrée de mine boisée avec un panneau flottant (nom, qualité du
 * butin, progression), une galerie qui serpente en descendant, étayée tous les 5 blocs, puis une grande salle
 * (stalactites, mare, grue, plateforme). Trois coffres de butin à paliers (II, III, IV), gardés par des monstres et un
 * contremaître. Parois en roches mêlées par taches (pierre, andésite, tuf, pavés, terre grossière, mousse).
 * <p>
 * Repère : base = niveau du sol devant l'entrée ; la grotte s'enfonce vers le nord (z négatif).
 */
public final class Caves {
	private Caves() {
	}

	/** Thème de la grotte : décide la roche, le sol, le décor de la salle, la lumière et l'entrée. */
	public enum Theme {
		MINE("Mines abandonnées", "Galeries du Contremaître", "Puits de la Vieille Veine"),
		CHAMPIGNONS("Antre des Spores", "Grotte aux Chapeaux", "Champignonnière oubliée"),
		MOUSSE("Antre moussu", "Grotte des Sources", "Gorge des Lianes"),
		CRISTAL("Gouffre des Échos", "Caverne d'Améthyste", "Cœur de Cristal");
		final String[] names;

		Theme(String... n) {
			names = n;
		}
	}

	/** Thème et entrée tirés de la position : une grotte garde toujours le même aspect. */
	public static Theme theme(BlockPos b) {
		return Theme.values()[Math.floorMod((int) (b.asLong() * 31 ^ (b.asLong() >>> 17)), Theme.values().length)];
	}

	public static boolean carved(BlockPos b) {
		return Math.floorMod((int) (b.asLong() >>> 9), 2) == 0;
	}
	static final int GUARDS = 9;

	public static String name(BlockPos b) {
		Theme t = theme(b);
		return t.names[Math.floorMod((int) (b.asLong() ^ (b.asLong() >>> 21)), t.names.length)];
	}

	private static void set(ServerLevel l, BlockPos b, int x, int y, int z, BlockState s) {
		l.setBlock(b.offset(x, y, z), s, 2);
	}

	private static void set(ServerLevel l, BlockPos b, int x, int y, int z, Block s) {
		set(l, b, x, y, z, s.defaultBlockState());
	}

	/** Roche des parois : grandes taches de 2 blocs, jamais un mélange bloc à bloc. */
	static BlockState rock(BlockPos b, int x, int y, int z) {
		double n = BuildKit.noise(Math.floorDiv(b.getX() + x, 2), Math.floorDiv(b.getY() + y, 2) + 300, Math.floorDiv(b.getZ() + z, 2));
		double m = BuildKit.noise(b.getX() + x, b.getY() + y + 77, b.getZ() + z);
		Block k;
		if (n < 0.2) k = Blocks.ANDESITE;
		else if (n < 0.34) k = Blocks.TUFF;
		else if (n < 0.46) k = Blocks.COBBLESTONE;
		else if (n < 0.56) k = Blocks.COARSE_DIRT;
		else if (n < 0.62) k = Blocks.MOSSY_COBBLESTONE;
		else if (n < 0.68) k = Blocks.GRAVEL;
		else k = Blocks.STONE;
		Theme t = theme0;
		if (t == Theme.MOUSSE && n > 0.5 && n < 0.8) k = n < 0.65 ? Blocks.MOSS_BLOCK : Blocks.MOSSY_STONE_BRICKS;
		if (t == Theme.CRISTAL) k = n < 0.3 ? Blocks.DEEPSLATE : n < 0.5 ? Blocks.TUFF : n < 0.6 ? Blocks.CALCITE : n < 0.7 ? Blocks.SMOOTH_BASALT : n < 0.76 ? Blocks.AMETHYST_BLOCK : Blocks.COBBLED_DEEPSLATE;
		if (t == Theme.CHAMPIGNONS && n > 0.55 && n < 0.72) k = Blocks.ROOTED_DIRT;
		if (m < 0.012) k = t == Theme.CRISTAL ? Blocks.DEEPSLATE_DIAMOND_ORE : Blocks.IRON_ORE;
		else if (m < 0.026) k = t == Theme.CRISTAL ? Blocks.DEEPSLATE_REDSTONE_ORE : Blocks.COAL_ORE;
		return k.defaultBlockState();
	}

	static BlockState floor(BlockPos b, int x, int z) {
		double n = BuildKit.noise(Math.floorDiv(b.getX() + x, 2), 911, Math.floorDiv(b.getZ() + z, 2));
		return switch (theme0) {
			case MOUSSE -> (n < 0.35 ? Blocks.MOSS_BLOCK : n < 0.55 ? Blocks.GRASS_BLOCK : n < 0.72 ? Blocks.COARSE_DIRT : n < 0.85 ? Blocks.ROOTED_DIRT : Blocks.MOSSY_COBBLESTONE).defaultBlockState();
			case CHAMPIGNONS -> (n < 0.4 ? Blocks.MYCELIUM : n < 0.6 ? Blocks.PODZOL : n < 0.8 ? Blocks.COARSE_DIRT : Blocks.MOSS_BLOCK).defaultBlockState();
			case CRISTAL -> (n < 0.35 ? Blocks.DEEPSLATE_TILES : n < 0.55 ? Blocks.TUFF : n < 0.75 ? Blocks.COBBLED_DEEPSLATE : n < 0.88 ? Blocks.CALCITE : Blocks.GRAVEL).defaultBlockState();
			default -> (n < 0.25 ? Blocks.COARSE_DIRT : n < 0.45 ? Blocks.GRAVEL : n < 0.62 ? Blocks.STONE : n < 0.78 ? Blocks.COBBLESTONE : n < 0.9 ? Blocks.DIRT_PATH : Blocks.MOSS_BLOCK).defaultBlockState();
		};
	}

	/** Centre de la galerie au pas t (serpente en x, descend en y). */
	static int[] path(int t) {
		return new int[]{(int) Math.round(3 * Math.sin(t / 7.0)), -(int) Math.floor(t * 0.3), 6 - t};
	}

	static final int LEN = 26, CHAMBER_Z = -26, CHAMBER_Y = -8;

	/** Thème de la grotte en cours de construction (la construction est synchrone, sur le fil du serveur). */
	static Theme theme0 = Theme.MINE;

	public static void build(ServerLevel l, BlockPos b, RandomSource r) {
		theme0 = theme(b);
		// --- butte rocheuse (couronnée de gazon) au-dessus de la galerie et de la salle
		for (int x = -18; x <= 18; x++)
			for (int z = -40; z <= 8; z++) {
				double dx = x / 18.0, dz = (z + 16) / 24.0;
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d > 1) continue;
				int top = (int) Math.round(14 * Math.pow(1 - d * d, 0.7) + (BuildKit.noise(b.getX() + x, 5, b.getZ() + z) - 0.5) * 3);
				for (int y = -1; y <= top; y++) {
					BlockState cur = l.getBlockState(b.offset(x, y, z));
					if (!cur.isAir() && !cur.canBeReplaced()) continue;
					set(l, b, x, y, z, y == top ? (top > 3 ? (BuildKit.noise(b.getX() + x, 6, b.getZ() + z) < 0.3 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK).defaultBlockState() : rock(b, x, y, z)) : rock(b, x, y, z));
				}
				// sous la butte : roche pleine jusqu'à la salle
				for (int y = -14; y < -1; y++) {
					BlockState cur = l.getBlockState(b.offset(x, y, z));
					if (cur.isAir() || cur.canBeReplaced() || cur.is(Blocks.WATER)) set(l, b, x, y, z, rock(b, x, y, z));
				}
			}
		// --- galerie : section ovale bruitée, sol en terre et pierre mêlées
		for (int t = 0; t <= LEN; t++) {
			int[] c = path(t);
			for (int x = -5; x <= 5; x++)
				for (int y = -1; y <= 6; y++)
					for (int dz = 0; dz <= 0; dz++) {
						int wx = c[0] + x, wy = c[1] + y, wz = c[2];
						double w = 2.4 + BuildKit.noise(b.getX() + wx, 7, b.getZ() + wz) * 1.2, hgt = 3.6 + BuildKit.noise(b.getX() + wx, 8, b.getZ() + wz);
						double e = (x * x) / (w * w) + Math.pow(Math.max(0, y - 1.5), 2) / (hgt * hgt * 0.45);
						if (y >= 0 && e < 1) set(l, b, wx, wy, wz, Blocks.AIR);
						else if (y == -1 && Math.abs(x) <= w) set(l, b, wx, wy, wz, floor(b, wx, wz));
						else if (e < 1.7) set(l, b, wx, wy, wz, rock(b, wx, wy, wz));
					}
			// rails au centre, étais de mine tous les 5 blocs
			set(l, b, c[0], c[1], c[2], Blocks.RAIL);
			if (t % 5 == 2) {
				for (int sx : new int[]{-2, 2}) for (int y = 0; y <= 2; y++) set(l, b, c[0] + sx, c[1] + y, c[2], log(Blocks.STRIPPED_DARK_OAK_LOG, Direction.Axis.Y));
				for (int x = -2; x <= 2; x++) set(l, b, c[0] + x, c[1] + 3, c[2], log(Blocks.STRIPPED_DARK_OAK_LOG, Direction.Axis.X));
				set(l, b, c[0], c[1] + 2, c[2], Interiors.prop(Blocks.LANTERN.defaultBlockState(), "hanging", "true"));
			}
		}
		// --- grande salle : ellipsoïde bruité, voûte haute, sol plat mêlé
		int cy = CHAMBER_Y, cz = CHAMBER_Z;
		for (int x = -12; x <= 12; x++)
			for (int z = -11; z <= 11; z++)
				for (int y = -1; y <= 9; y++) {
					double n = BuildKit.noise(b.getX() + x, 9 + y, b.getZ() + z + cz);
					double e = (x * x) / (10.0 * 10.0) + (z * z) / (9.0 * 9.0) + Math.pow(Math.max(0, y - 1), 2) / 49.0 + (n - 0.5) * 0.35;
					if (y >= 0 && e < 1) set(l, b, x, cy + y, cz + z, Blocks.AIR);
					else if (y == -1 && e < 1.05) set(l, b, x, cy + y, cz + z, floor(b, x, cz + z));
					else if (e < 1.35) set(l, b, x, cy + y, cz + z, rock(b, x, cy + y, cz + z));
				}
		// stalactites et racines au plafond, stalagmites au sol
		for (int x = -9; x <= 9; x++)
			for (int z = -8; z <= 8; z++) {
				double n = BuildKit.noise(b.getX() + x, 13, b.getZ() + z + cz);
				if (n > 0.08) continue;
				for (int yy = cy + 9; yy > cy + 1; yy--) {
					if (!l.getBlockState(b.offset(x, yy, cz + z)).isAir() && l.getBlockState(b.offset(x, yy - 1, cz + z)).isAir()) {
						BlockState tip = Interiors.prop(Interiors.prop(Blocks.POINTED_DRIPSTONE.defaultBlockState(), "vertical_direction", "down"), "thickness", "tip");
						BlockState frus = Interiors.prop(Interiors.prop(Blocks.POINTED_DRIPSTONE.defaultBlockState(), "vertical_direction", "down"), "thickness", "frustum");
						if (n < 0.04) {
							set(l, b, x, yy - 1, cz + z, frus);
							set(l, b, x, yy - 2, cz + z, tip);
						} else set(l, b, x, yy - 1, cz + z, n < 0.06 ? tip : Blocks.HANGING_ROOTS.defaultBlockState());
						break;
					}
				}
			}
		// mare au fond à gauche
		for (int x = -8; x <= -4; x++)
			for (int z = -6; z <= -2; z++)
				if ((x + 6) * (x + 6) + (z + 4) * (z + 4) <= 5) {
					set(l, b, x, cy - 1, cz + z, Blocks.WATER);
					set(l, b, x, cy - 2, cz + z, Blocks.CLAY);
				}
		// grue de mine : mât, flèche, chaîne, tonneau suspendu
		for (int y = 0; y <= 6; y++) set(l, b, 7, cy + y, cz + 3, log(Blocks.DARK_OAK_LOG, Direction.Axis.Y));
		for (int x = 3; x <= 7; x++) set(l, b, x, cy + 6, cz + 3, log(Blocks.DARK_OAK_LOG, Direction.Axis.X));
		for (int y = 3; y <= 5; y++) set(l, b, 3, cy + y, cz + 3, Blocks.IRON_CHAIN);
		set(l, b, 3, cy + 2, cz + 3, Blocks.BARREL);
		// plateforme de bois au fond, avec garde-corps, échelle et le coffre de palier IV
		for (int x = -3; x <= 3; x++)
			for (int z = -9; z <= -6; z++) {
				set(l, b, x, cy + 2, cz + z, Blocks.SPRUCE_PLANKS);
				if (z == -6 && x != 0) set(l, b, x, cy + 3, cz + z, Blocks.SPRUCE_FENCE);
			}
		for (int x : new int[]{-3, 3}) for (int y = 0; y <= 1; y++) set(l, b, x, cy + y, cz - 6, log(Blocks.SPRUCE_LOG, Direction.Axis.Y));
		for (int y = 0; y <= 2; y++) set(l, b, 0, cy + y, cz - 5, Interiors.prop(Blocks.LADDER.defaultBlockState(), "facing", "south"));
		// caisses, foin, wagonnets renversés suggérés par des rails et des tonneaux
		int[][] crates = {{6, -4}, {7, -4}, {6, -3}, {-7, 4}, {-6, 5}, {5, 6}};
		for (int[] p : crates) set(l, b, p[0], cy, cz + p[1], Blocks.BARREL);
		set(l, b, 6, cy + 1, cz - 4, Blocks.BARREL);
		for (int x = -2; x <= 2; x++) set(l, b, x, cy, cz + 7, Blocks.RAIL);
		// lumière : lanternes sur chaînes et feux de camp aux bords (pénombre, flaques de lumière)
		for (int[] p : new int[][]{{-5, 0}, {5, -1}, {0, 5}}) {
			for (int y = 7; y >= 5; y--) if (l.getBlockState(b.offset(p[0], cy + y + 1, cz + p[1])).isAir()) set(l, b, p[0], cy + y, cz + p[1], Blocks.IRON_CHAIN);
			set(l, b, p[0], cy + 4, cz + p[1], Interiors.prop(Blocks.LANTERN.defaultBlockState(), "hanging", "true"));
		}
		set(l, b, -9, cy, cz + 2, Blocks.CAMPFIRE);
		decorate(l, b, cy, cz, r);
		// --- entrée de mine : portique en rondins, linteau étagé, garde-corps, lanternes
		for (int sx : new int[]{-3, 3}) {
			for (int y = 0; y <= 4; y++) {
				set(l, b, sx, y, 6, log(Blocks.DARK_OAK_LOG, Direction.Axis.Y));
				set(l, b, sx, y, 7, log(Blocks.DARK_OAK_LOG, Direction.Axis.Y));
			}
			set(l, b, sx + (sx > 0 ? 1 : -1), 0, 8, Blocks.SPRUCE_FENCE);
			set(l, b, sx + (sx > 0 ? 1 : -1), 1, 8, Blocks.SPRUCE_FENCE);
			set(l, b, sx, 5, 8, Blocks.SPRUCE_FENCE);
			set(l, b, sx, 4, 8, Interiors.prop(Blocks.LANTERN.defaultBlockState(), "hanging", "true"));
		}
		for (int x = -4; x <= 4; x++) {
			set(l, b, x, 5, 6, log(Blocks.DARK_OAK_LOG, Direction.Axis.X));
			set(l, b, x, 5, 7, Interiors.prop(Interiors.prop(Blocks.SPRUCE_STAIRS.defaultBlockState(), "facing", "north"), "half", "top"));
			set(l, b, x, 6, 6, Interiors.prop(Blocks.SPRUCE_SLAB.defaultBlockState(), "type", "bottom"));
		}
		for (int x = -2; x <= 2; x++) for (int z = 6; z <= 9; z++) set(l, b, x, -1, z, Blocks.SPRUCE_PLANKS);
		if (carved(b)) carvedFace(l, b);
		// --- coffres de butin à paliers
		int[] mid = path(13);
		lootChest(l, b.offset(mid[0] + 2, mid[1], mid[2]), 2, Direction.WEST, r);
		lootChest(l, b.offset(-8, cy, cz + 5), 3, Direction.EAST, r);
		lootChest(l, b.offset(0, cy + 3, cz - 8), 4, Direction.SOUTH, r);
		// --- panneau flottant à l'entrée
		sign(l, b, 0.5, 3.6, 9.5);
	}

	/**
	 * Décor de la salle selon le thème, et la lumière qui va avec : chaque thème a sa couleur (lanternes chaudes pour la
	 * mine, champilumes orangées pour les champignons, baies lumineuses vertes pour la mousse, améthyste violette et
	 * lanternes d'âme bleues pour le cristal). Les lumières sont au sol et à mi-hauteur : la salle se lit en entier.
	 */
	static void decorate(ServerLevel l, BlockPos b, int cy, int cz, RandomSource r) {
		Theme t = theme0;
		BlockState persistent = null;
		switch (t) {
			case CHAMPIGNONS -> {
				// champignons géants : pied de tige, chapeau en dôme aplati, champilume dessous
				int[][] at = {{-6, 3, 7}, {5, -5, 9}, {-3, -6, 5}, {8, 5, 5}};
				for (int[] m : at) {
					int x = m[0], z = m[1], H = m[2];
					for (int y = 0; y < H; y++) set(l, b, x, cy + y, cz + z, Blocks.MUSHROOM_STEM);
					int R = H >= 7 ? 3 : 2;
					Block cap = (x + z) % 2 == 0 ? Blocks.RED_MUSHROOM_BLOCK : Blocks.BROWN_MUSHROOM_BLOCK;
					for (int dx = -R; dx <= R; dx++)
						for (int dz = -R; dz <= R; dz++) {
							int d2 = dx * dx + dz * dz;
							if (d2 > R * R + 1) continue;
							int y = cy + H + (d2 <= (R - 1) * (R - 1) ? 1 : 0);
							if (l.getBlockState(b.offset(x + dx, y, cz + z + dz)).isAir()) set(l, b, x + dx, y, cz + z + dz, cap);
						}
					set(l, b, x, cy + H - 1, cz + z, Blocks.SHROOMLIGHT);
				}
				for (int k = 0; k < 40; k++) {
					int x = r.nextInt(19) - 9, z = r.nextInt(17) - 8;
					if (l.getBlockState(b.offset(x, cy, cz + z)).isAir() && !l.getBlockState(b.offset(x, cy - 1, cz + z)).isAir())
						set(l, b, x, cy, cz + z, k % 3 == 0 ? Blocks.BROWN_MUSHROOM : k % 3 == 1 ? Blocks.RED_MUSHROOM : Blocks.SHORT_GRASS);
				}
			}
			case MOUSSE -> {
				// lianes qui pendent de la voûte, buissons d'azalée, baies lumineuses, petite cascade
				for (int x = -10; x <= 10; x++)
					for (int z = -9; z <= 9; z++) {
						double n = BuildKit.noise(b.getX() + x, 17, b.getZ() + z);
						// rideaux clairsemés, jamais devant l'allée centrale ni la plateforme
						if (n > 0.1 || Math.abs(x) <= 2) continue;
						for (int yy = cy + 10; yy > cy + 2; yy--) {
							if (!l.getBlockState(b.offset(x, yy, cz + z)).isAir() && l.getBlockState(b.offset(x, yy - 1, cz + z)).isAir()) {
								int len = 2 + (int) (n * 30);
								for (int k = 1; k <= len && yy - k > cy; k++) {
									boolean end = k == len;
									BlockState v = Interiors.prop(Interiors.prop(end ? Blocks.CAVE_VINES.defaultBlockState() : Blocks.CAVE_VINES_PLANT.defaultBlockState(), "berries", n < 0.1 ? "true" : "false"), end ? "age" : "berries", end ? "25" : (n < 0.1 ? "true" : "false"));
									set(l, b, x, yy - k, cz + z, v);
								}
								break;
							}
						}
					}
				for (int k = 0; k < 14; k++) {
					int x = r.nextInt(19) - 9, z = r.nextInt(17) - 8;
					if (l.getBlockState(b.offset(x, cy, cz + z)).isAir()) set(l, b, x, cy, cz + z, k % 2 == 0 ? Blocks.FLOWERING_AZALEA : Blocks.AZALEA);
				}
				for (int y = 3; y <= 8; y++) if (!l.getBlockState(b.offset(9, cy + y, cz)).isAir()) { set(l, b, 9, cy + y, cz, Blocks.WATER); break; }
			}
			case CRISTAL -> {
				// amas d'améthyste au sol et aux parois, piliers de calcite, lanternes d'âme
				for (int x = -10; x <= 10; x++)
					for (int z = -9; z <= 9; z++) {
						double n = BuildKit.noise(b.getX() + x, 19, b.getZ() + z);
						if (n > 0.1) continue;
						if (l.getBlockState(b.offset(x, cy, cz + z)).isAir()) {
							set(l, b, x, cy - 1, cz + z, Blocks.AMETHYST_BLOCK);
							set(l, b, x, cy, cz + z, n < 0.04 ? Blocks.AMETHYST_CLUSTER : Blocks.LARGE_AMETHYST_BUD);
						}
					}
				for (int[] p : new int[][]{{-7, -5}, {7, 4}, {-2, 6}}) {
					for (int y = 0; y <= 3; y++) set(l, b, p[0], cy + y, cz + p[1], y == 3 ? Blocks.AMETHYST_BLOCK : Blocks.CALCITE);
					set(l, b, p[0], cy + 4, cz + p[1], Blocks.AMETHYST_CLUSTER);
				}
				for (int[] p : new int[][]{{-4, -2}, {4, 2}, {0, -4}}) {
					set(l, b, p[0], cy, cz + p[1], Blocks.POLISHED_DEEPSLATE_WALL);
					set(l, b, p[0], cy + 1, cz + p[1], Blocks.SOUL_LANTERN);
				}
			}
			default -> {
				// la mine reçoit des braseros (feux de camp sur pierre) en plus des lanternes
				for (int[] p : new int[][]{{8, -6}, {-8, -5}}) set(l, b, p[0], cy, cz + p[1], Blocks.CAMPFIRE);
			}
		}
		// lumière d'appoint commune : lumignons cachés dans le sol aux quatre coins de la salle, à la teinte du thème
		Block glow = t == Theme.CHAMPIGNONS ? Blocks.SHROOMLIGHT : t == Theme.MOUSSE ? Blocks.OCHRE_FROGLIGHT : t == Theme.CRISTAL ? Blocks.PEARLESCENT_FROGLIGHT : Blocks.GLOWSTONE;
		for (int[] p : new int[][]{{-6, -6}, {6, -6}, {-6, 6}, {6, 6}, {0, 0}})
			if (!l.getBlockState(b.offset(p[0], cy - 1, cz + p[1])).isAir() && !l.getBlockState(b.offset(p[0], cy - 1, cz + p[1])).is(Blocks.WATER))
				set(l, b, p[0], cy - 1, cz + p[1], glow);
	}

	/**
	 * Entrée sculptée (comme les temples dans la falaise) : un visage de pierre au-dessus de l'ouverture, yeux de magma,
	 * sourcils et bouche en escaliers, deux braseros sur piliers, mousse et lianes qui coulent du front.
	 */
	static void carvedFace(ServerLevel l, BlockPos b) {
		Block st = theme0 == Theme.CRISTAL ? Blocks.POLISHED_DEEPSLATE : theme0 == Theme.MOUSSE ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS;
		Block stair = theme0 == Theme.CRISTAL ? Blocks.POLISHED_DEEPSLATE_STAIRS : theme0 == Theme.MOUSSE ? Blocks.MOSSY_STONE_BRICK_STAIRS : Blocks.STONE_BRICK_STAIRS;
		// masse du visage : demi-ellipse au-dessus de l'entrée, appuyée sur la butte
		for (int x = -6; x <= 6; x++)
			for (int y = 0; y <= 12; y++) {
				double e = (x * x) / 42.0 + Math.pow(y - 5, 2) / 56.0;
				if (e > 1) continue;
				boolean door = Math.abs(x) <= 2 && y <= 4;
				for (int z = 5; z <= 6; z++) set(l, b, x, y, z, door ? Blocks.AIR.defaultBlockState() : (BuildKit.noise(b.getX() + x, y, b.getZ() + z) < 0.25 ? Blocks.CRACKED_STONE_BRICKS : st).defaultBlockState());
			}
		// arc de l'ouverture
		for (int x = -3; x <= 3; x++) set(l, b, x, 5, 7, Interiors.prop(Interiors.prop(stair.defaultBlockState(), "facing", "north"), "half", "top"));
		// yeux de magma sous des sourcils
		for (int sx : new int[]{-3, 3}) {
			set(l, b, sx, 8, 7, Blocks.MAGMA_BLOCK);
			set(l, b, sx + (sx > 0 ? -1 : 1), 8, 7, Blocks.MAGMA_BLOCK);
			for (int dx = -1; dx <= 1; dx++) set(l, b, sx + dx, 9, 7, Interiors.prop(Interiors.prop(stair.defaultBlockState(), "facing", "north"), "half", "top"));
		}
		set(l, b, 0, 7, 7, st);
		set(l, b, 0, 8, 7, Interiors.prop(stair.defaultBlockState(), "facing", "south"));
		// braseros sur piliers
		for (int sx : new int[]{-5, 5}) {
			for (int y = 0; y <= 3; y++) set(l, b, sx, y, 9, y == 0 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICK_WALL);
			set(l, b, sx, 4, 9, Blocks.STONE_BRICKS);
			set(l, b, sx, 5, 9, theme0 == Theme.CRISTAL ? Blocks.SOUL_CAMPFIRE : Blocks.CAMPFIRE);
		}
		// mousse et lianes depuis le front
		for (int x = -5; x <= 5; x++) {
			if (BuildKit.noise(b.getX() + x, 23, b.getZ()) > 0.45) continue;
			int len = 1 + (int) (BuildKit.noise(b.getX() + x, 24, b.getZ()) * 4);
			for (int k = 0; k < len; k++) {
				var p = b.offset(x, 11 - k, 7);
				if (l.getBlockState(p).isAir()) l.setBlock(p, Interiors.prop(Blocks.VINE.defaultBlockState(), "south", "false").setValue(net.minecraft.world.level.block.VineBlock.NORTH, true), 2);
			}
		}
	}

	static BlockState log(Block b, Direction.Axis a) {
		return b.defaultBlockState().setValue(RotatedPillarBlock.AXIS, a);
	}

	/** Coffre de butin à palier (I à IV) : nommé, rempli selon le palier, marqué pour la machine à sous, texte flottant. */
	public static void lootChest(ServerLevel l, BlockPos p, int tier, Direction facing, RandomSource r) {
		l.setBlock(p, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing), 2);
		int lvl = MobLevels.zoneLevel(l, p) + tier * 3;
		for (int k = 0; k < Math.max(1, tier - 1); k++) Ruins.fill(l, p, lvl, r);
		Ruins.markChest(l, p);
		String[] roman = {"I", "II", "III", "IV"};
		ChatFormatting col = tier >= 4 ? ChatFormatting.LIGHT_PURPLE : tier == 3 ? ChatFormatting.GOLD : tier == 2 ? ChatFormatting.YELLOW : ChatFormatting.WHITE;
		label(l, p.getX() + 0.5, p.getY() + 1.1, p.getZ() + 0.5, Component.literal("✦ Coffre de butin " + roman[Math.max(0, Math.min(3, tier - 1))] + " ✦").withStyle(col, ChatFormatting.BOLD), ChestLabels.TAG);
	}

	/** Étiquette flottante : porte-armure invisible, sans gravité, invulnérable, au nom toujours visible. */
	public static ArmorStand label(ServerLevel l, double x, double y, double z, Component text, String tag) {
		ArmorStand a = EntityTypes.ARMOR_STAND.create(l, EntitySpawnReason.STRUCTURE);
		if (a == null) return null;
		a.setPos(x, y - 1.8, z);
		a.setInvisible(true);
		a.setNoGravity(true);
		a.setSilent(true);
		a.setCustomName(text);
		a.setCustomNameVisible(true);
		a.addTag("rpgmod_label");
		if (tag != null) a.addTag(tag);
		l.addFreshEntity(a);
		return a;
	}

	static Component bar(String title, int pct, ChatFormatting col) {
		int n = Math.round(pct / 10f);
		StringBuilder s = new StringBuilder("[");
		for (int i = 0; i < 10; i++) s.append(i < n ? '|' : '·');
		s.append("] ").append(pct).append('%');
		return Component.literal(title + " ").withStyle(ChatFormatting.GRAY).append(Component.literal(s.toString()).withStyle(col));
	}

	/** Panneau de la grotte : type, nom, qualité du butin, progression. */
	static void sign(ServerLevel l, BlockPos b, double x, double y, double z) {
		double X = b.getX() + x, Y = b.getY() + y, Z = b.getZ() + z;
		String tag = "rpgmod_cave_" + b.asLong();
		label(l, X, Y + 0.9, Z, Component.literal("GROTTE").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), tag);
		label(l, X, Y + 0.6, Z, Component.literal(name(b)).withStyle(ChatFormatting.YELLOW), tag);
		label(l, X, Y + 0.25, Z, bar("Qualité du butin", 100, ChatFormatting.GREEN), tag);
		label(l, X, Y - 0.05, Z, bar("Progression", 0, ChatFormatting.GOLD), tag + "_prog");
	}

	/** Met à jour la ligne « Progression » d'après les gardiens tombés. */
	static void progress(ServerLevel l, BlockPos b, int alive) {
		int pct = Math.max(0, Math.min(100, Math.round(100f * (GUARDS - alive) / GUARDS)));
		for (ArmorStand a : l.getEntitiesOfClass(ArmorStand.class, new net.minecraft.world.phys.AABB(b).inflate(16), a -> a.entityTags().contains("rpgmod_cave_" + b.asLong() + "_prog")))
			a.setCustomName(bar("Progression", pct, pct >= 100 ? ChatFormatting.GREEN : ChatFormatting.GOLD));
	}

	/** Gardiens : araignées et squelettes dans la galerie, morts-vivants dans la salle, le contremaître sur la plateforme. */
	static void guards(ServerLevel l, BlockPos b, String tag, int lvl) {
		RandomSource r = l.getRandom();
		for (int t : new int[]{6, 12, 18}) {
			int[] c = path(t);
			Sites.guard(l, t == 12 ? EntityTypes.SKELETON : Monsters.ARAIGNEE_TISSEUSE, b.offset(c[0], c[1], c[2]), lvl, tag);
		}
		for (int i = 0; i < 5; i++)
			Sites.guard(l, i % 2 == 0 ? EntityTypes.ZOMBIE : Monsters.GOULE_DES_MARAIS, b.offset(r.nextInt(11) - 5, CHAMBER_Y, CHAMBER_Z + r.nextInt(9) - 2), lvl + 1, tag);
		Mob boss = Sites.guard(l, Monsters.CHEVALIER_DECHU, b.offset(1, CHAMBER_Y + 3, CHAMBER_Z - 7), lvl + 3, tag);
		if (boss != null) Sites.boss(boss, "Contremaître maudit");
	}
}
