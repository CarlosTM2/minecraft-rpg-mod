package com.carlostm2.rpgmod.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Random;

/**
 * Vitrine de constructions, de la plus petite à la plus grande : puits de village, tour de mage, temple à coupole,
 * arbre-monde. Elles appliquent les techniques des bâtisseurs : formes rondes (cercles, cônes, dômes, ellipsoïdes),
 * dégradés usés, relief (soubassements, corniches sur consoles, appuis de fenêtres), formes organiques bruitées.
 */
public final class Showcase {
	private static final int FLAGS = 2 | 16;

	/** Une construction posée : centre au sol et taille (pour cadrer une capture). */
	public record Placed(String name, BlockPos base, int size) {
	}

	private final ServerLevel level;
	private final Random r;
	private int lastY;

	private Showcase(ServerLevel level, long seed) {
		this.level = level;
		this.r = new Random(seed);
	}

	// ------------------------------------------------------------------ outils

	private void set(int x, int y, int z, BlockState s) {
		if (s.hasProperty(LeavesBlock.PERSISTENT)) s = s.setValue(LeavesBlock.PERSISTENT, true);
		level.setBlock(new BlockPos(x, y, z), s, FLAGS);
	}

	private void set(int x, int y, int z, Block b) {
		set(x, y, z, b.defaultBlockState());
	}

	private static double noise(int x, int y, int z) {
		long h = x * 3129871L ^ z * 116129781L ^ y * 1431655765L;
		h = h * h * 42317861L + h * 11L;
		return ((h >> 16) & 0xFFFF) / 65535.0;
	}

	/** Bloc d'une palette (du plus sombre au plus clair) selon la hauteur relative t (0 bas, 1 haut), avec du bruit. */
	private static BlockState grad(Block[] pal, int x, int y, int z, double t, double jitter) {
		double v = t * (pal.length - 1) + (noise(x, y, z) - 0.5) * jitter;
		return pal[Math.max(0, Math.min(pal.length - 1, (int) Math.round(v)))].defaultBlockState();
	}

	private static BlockState stair(Block b, Direction facing, boolean top) {
		BlockState s = b.defaultBlockState().setValue(StairBlock.FACING, facing);
		return top ? s.setValue(StairBlock.HALF, Half.TOP) : s;
	}

	/** Direction dominante de (dx, dz) : celle vers laquelle « regarde » l'extérieur d'un cercle. */
	private static Direction out(int dx, int dz) {
		if (Math.abs(dx) >= Math.abs(dz)) return dx >= 0 ? Direction.EAST : Direction.WEST;
		return dz >= 0 ? Direction.SOUTH : Direction.NORTH;
	}

	private static boolean inCircle(int dx, int dz, double r) {
		return dx * dx + dz * dz <= (r + 0.45) * (r + 0.45);
	}

	/** Anneau d'un bloc d'épaisseur au rayon r. */
	private static boolean onRing(int dx, int dz, double r) {
		return inCircle(dx, dz, r) && !inCircle(dx, dz, r - 1);
	}

	/** Prépare le terrain : vide au-dessus, fondations pleines en dessous (pas de construction qui flotte). */
	private int prepare(int cx, int cz, int radius, int height) {
		// Les chunks doivent exister (générés) avant de lire la hauteur du sol.
		for (int x = (cx - radius - 2) >> 4; x <= (cx + radius + 2) >> 4; x++)
			for (int z = (cz - radius - 2) >> 4; z <= (cz + radius + 2) >> 4; z++) level.getChunk(x, z);
		int gy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz);
		for (int dx = -radius; dx <= radius; dx++)
			for (int dz = -radius; dz <= radius; dz++) {
				if (!inCircle(dx, dz, radius)) continue;
				int x = cx + dx, z = cz + dz;
				int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
				for (int y = Math.min(ground, gy) - 1; y < gy; y++) set(x, y, z, y == gy - 1 ? Blocks.GRASS_BLOCK : Blocks.DIRT);
				for (int y = gy; y <= gy + height; y++) set(x, y, z, Blocks.AIR);
			}
		lastY = gy;
		return gy;
	}

	// ------------------------------------------------------------------ 1. petit : puits de village et lampadaires

	private void well(int cx, int cz) {
		int y0 = prepare(cx, cz, 7, 10);
		Block[] stone = {Blocks.MOSSY_COBBLESTONE, Blocks.COBBLESTONE, Blocks.MOSSY_STONE_BRICKS, Blocks.STONE_BRICKS};
		// Pavés en cercle autour, plus usés vers l'extérieur.
		for (int dx = -6; dx <= 6; dx++)
			for (int dz = -6; dz <= 6; dz++) {
				if (!inCircle(dx, dz, 5)) continue;
				double d = Math.sqrt(dx * dx + dz * dz) / 5;
				if (d > 0.7 && noise(dx, 1, dz) < d - 0.55) continue;
				set(cx + dx, y0 - 1, cz + dz, grad(new Block[]{Blocks.STONE_BRICKS, Blocks.ANDESITE, Blocks.COBBLESTONE, Blocks.GRAVEL}, cx + dx, 0, cz + dz, d, 1.6));
			}
		// Margelle ronde (rayon 2), deux rangs en dégradé, couronnée d'escaliers tournés vers l'extérieur.
		for (int dx = -2; dx <= 2; dx++)
			for (int dz = -2; dz <= 2; dz++) {
				if (!inCircle(dx, dz, 2)) continue;
				boolean ring = onRing(dx, dz, 2);
				for (int y = -3; y <= 0; y++) set(cx + dx, y0 + y, cz + dz, ring ? grad(stone, cx + dx, y, cz + dz, (y + 3) / 3.0, 1.4) : Blocks.WATER.defaultBlockState());
				if (ring) {
					set(cx + dx, y0 + 1, cz + dz, grad(stone, cx + dx, 1, cz + dz, 1, 1));
					set(cx + dx, y0 + 2, cz + dz, Blocks.STONE_BRICK_SLAB);
				}
			}
		// Deux poteaux, une traverse, un petit toit à deux pans, une lanterne suspendue.
		for (int s : new int[]{-2, 2}) {
			for (int y = 3; y <= 5; y++) set(cx + s, y0 + y, cz, Blocks.SPRUCE_LOG);
			set(cx + s, y0 + 3, cz + 1, stair(Blocks.SPRUCE_STAIRS, Direction.NORTH, true));
			set(cx + s, y0 + 3, cz - 1, stair(Blocks.SPRUCE_STAIRS, Direction.SOUTH, true));
		}
		for (int dx = -3; dx <= 3; dx++) {
			set(cx + dx, y0 + 6, cz, Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
			set(cx + dx, y0 + 6, cz - 1, stair(Blocks.DARK_OAK_STAIRS, Direction.SOUTH, false));
			set(cx + dx, y0 + 6, cz + 1, stair(Blocks.DARK_OAK_STAIRS, Direction.NORTH, false));
			set(cx + dx, y0 + 5, cz - 2, stair(Blocks.DARK_OAK_STAIRS, Direction.SOUTH, false));
			set(cx + dx, y0 + 5, cz + 2, stair(Blocks.DARK_OAK_STAIRS, Direction.NORTH, false));
			set(cx + dx, y0 + 7, cz, Blocks.DARK_OAK_SLAB);
		}
		set(cx, y0 + 5, cz, Blocks.IRON_CHAIN);
		set(cx, y0 + 4, cz, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		// Lampadaires, tonneaux et fleurs : la place vit.
		for (int[] l : new int[][]{{-5, -4}, {5, 4}}) {
			set(cx + l[0], y0, cz + l[1], Blocks.STONE_BRICK_WALL);
			for (int y = 1; y <= 2; y++) set(cx + l[0], y0 + y, cz + l[1], Blocks.SPRUCE_FENCE);
			set(cx + l[0], y0 + 3, cz + l[1], Blocks.LANTERN);
		}
		set(cx + 4, y0, cz - 3, Blocks.BARREL);
		set(cx + 4, y0 + 1, cz - 3, Blocks.CANDLE);
		set(cx + 3, y0, cz - 4, Blocks.HAY_BLOCK);
		Block[] flowers = {Blocks.POPPY, Blocks.DANDELION, Blocks.AZURE_BLUET, Blocks.CORNFLOWER, Blocks.SHORT_GRASS, Blocks.SHORT_GRASS};
		for (int k = 0; k < 30; k++) {
			int dx = r.nextInt(15) - 7, dz = r.nextInt(15) - 7;
			if (inCircle(dx, dz, 5)) continue;
			set(cx + dx, y0, cz + dz, flowers[r.nextInt(flowers.length)]);
		}
	}

	// ------------------------------------------------------------------ 2. moyen : tour de mage ronde

	private void tower(int cx, int cz) {
		int R = 5, H = 22;
		int y0 = prepare(cx, cz, R + 4, H + 16);
		Block[] wall = {Blocks.COBBLED_DEEPSLATE, Blocks.DEEPSLATE_BRICKS, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.POLISHED_ANDESITE, Blocks.CALCITE};
		// Soubassement évasé (rayon 6 puis escaliers) : la tour « pose » sur le sol.
		for (int dx = -R - 2; dx <= R + 2; dx++)
			for (int dz = -R - 2; dz <= R + 2; dz++) {
				if (onRing(dx, dz, R + 1)) {
					set(cx + dx, y0, cz + dz, Blocks.COBBLED_DEEPSLATE);
					set(cx + dx, y0 + 1, cz + dz, stair(Blocks.DEEPSLATE_TILE_STAIRS, out(dx, dz).getOpposite(), false));
				}
				if (onRing(dx, dz, R + 2)) set(cx + dx, y0, cz + dz, stair(Blocks.COBBLESTONE_STAIRS, out(dx, dz).getOpposite(), false));
			}
		// Fût rond en dégradé (sombre en bas, clair en haut), planchers tous les 7 blocs.
		for (int y = 0; y <= H; y++) {
			for (int dx = -R; dx <= R; dx++)
				for (int dz = -R; dz <= R; dz++) {
					if (!inCircle(dx, dz, R)) continue;
					if (onRing(dx, dz, R)) set(cx + dx, y0 + y, cz + dz, grad(wall, cx + dx, y, cz + dz, y / (double) H, 1.8));
					else set(cx + dx, y0 + y, cz + dz, y % 7 == 0 ? Blocks.SPRUCE_PLANKS.defaultBlockState() : Blocks.AIR.defaultBlockState());
				}
		}
		// Fenêtres en meurtrière avec appui (escalier à l'envers) et linteau, sur 3 étages et 4 faces.
		for (int fl = 0; fl < 3; fl++) {
			int wy = y0 + 3 + fl * 7;
			for (Direction d : Direction.Plane.HORIZONTAL) {
				int wx = cx + d.getStepX() * R, wz = cz + d.getStepZ() * R;
				set(wx, wy, wz, Blocks.GLASS_PANE);
				set(wx, wy + 1, wz, Blocks.GLASS_PANE);
				set(wx + d.getStepX(), wy - 1, wz + d.getStepZ(), stair(Blocks.STONE_BRICK_STAIRS, d.getOpposite(), true));
				set(wx + d.getStepX(), wy + 2, wz + d.getStepZ(), Blocks.STONE_BRICK_SLAB);
			}
		}
		// Porte en arc.
		for (int y = 1; y <= 3; y++) set(cx, y0 + y, cz + R, y == 3 ? stair(Blocks.STONE_BRICK_STAIRS, Direction.NORTH, true) : Blocks.AIR.defaultBlockState());
		set(cx, y0 + 4, cz + R + 1, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		set(cx, y0 + 5, cz + R + 1, Blocks.STONE_BRICK_WALL);
		// Contreforts en biais, plus larges en bas.
		for (int[] q : new int[][]{{1, 1}, {1, -1}, {-1, 1}, {-1, -1}}) {
			for (int k = 0; k < 3; k++) {
				int bx = cx + q[0] * (R - 1 + k), bz = cz + q[1] * (R - 1 + k);
				for (int y = 0; y < 9 - k * 3; y++) set(bx, y0 + y, bz, grad(wall, bx, y, bz, y / 18.0, 1.5));
				set(bx, y0 + 9 - k * 3, bz, stair(Blocks.STONE_BRICK_STAIRS, out(q[0], q[1]).getOpposite(), false));
			}
		}
		// Corniche sur consoles puis chemin de ronde crénelé (en surplomb : la tour s'élargit en haut).
		for (int dx = -R - 1; dx <= R + 1; dx++)
			for (int dz = -R - 1; dz <= R + 1; dz++) {
				if (!onRing(dx, dz, R + 1)) continue;
				Direction o = out(dx, dz);
				set(cx + dx, y0 + H - 1, cz + dz, (dx + dz) % 2 == 0 ? stair(Blocks.STONE_BRICK_STAIRS, o.getOpposite(), true) : Blocks.AIR.defaultBlockState());
				set(cx + dx, y0 + H, cz + dz, Blocks.STONE_BRICKS);
				set(cx + dx, y0 + H + 1, cz + dz, Math.floorMod(dx * 3 + dz, 3) == 0 ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.STONE_BRICK_WALL.defaultBlockState());
			}
		// Toit conique en ardoise : anneaux de rayon décroissant, bords en escaliers, flèche lumineuse.
		int ry = y0 + H + 2, steps = 11;
		for (int k = 0; k <= steps; k++) {
			double rr = (R + 0.5) * (1 - k / (double) steps);
			for (int dx = -R - 1; dx <= R + 1; dx++)
				for (int dz = -R - 1; dz <= R + 1; dz++) {
					if (!inCircle(dx, dz, rr)) continue;
					boolean edge = !inCircle(dx, dz, rr - 1);
					set(cx + dx, ry + k, cz + dz, edge ? stair(Blocks.DEEPSLATE_TILE_STAIRS, out(dx, dz).getOpposite(), false) : Blocks.DEEPSLATE_TILES.defaultBlockState());
				}
		}
		for (int y = 0; y < 3; y++) set(cx, ry + steps + 1 + y, cz, Blocks.SPRUCE_FENCE);
		set(cx, ry + steps + 4, cz, Blocks.END_ROD);
		// Lucarne sur le toit.
		set(cx, ry + 2, cz + R - 1, Blocks.GLASS_PANE);
		set(cx, ry + 3, cz + R - 1, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.NORTH, false));
	}

	// ------------------------------------------------------------------ 3. grand : temple à coupole

	private void temple(int cx, int cz) {
		int y0 = prepare(cx, cz, 17, 30) + 3;
		// Podium à degrés circulaires.
		for (int k = 0; k < 4; k++) {
			int rad = 16 - k;
			for (int dx = -rad; dx <= rad; dx++)
				for (int dz = -rad; dz <= rad; dz++) {
					if (!inCircle(dx, dz, rad)) continue;
					int y = y0 - 4 + k;
					for (int yy = y0 - 5; yy <= y; yy++) set(cx + dx, yy, cz + dz, Blocks.SMOOTH_STONE);
					if (onRing(dx, dz, rad)) set(cx + dx, y + 1, cz + dz, stair(Blocks.QUARTZ_STAIRS, out(dx, dz).getOpposite(), false));
				}
		}
		// Dallage : rosace de quartz et de pierre polie.
		for (int dx = -12; dx <= 12; dx++)
			for (int dz = -12; dz <= 12; dz++) {
				if (!inCircle(dx, dz, 12)) continue;
				double d = Math.sqrt(dx * dx + dz * dz);
				double a = Math.atan2(dz, dx);
				boolean petal = Math.cos(a * 8) > 0.6 && d > 3 && d < 9;
				set(cx + dx, y0 - 1, cz + dz, petal ? Blocks.CHISELED_QUARTZ_BLOCK : ((int) d % 3 == 0 ? Blocks.POLISHED_ANDESITE : Blocks.SMOOTH_QUARTZ));
			}
		// Colonnade : 16 colonnes avec base et chapiteau.
		int CR = 11, CH = 9;
		for (int k = 0; k < 16; k++) {
			double a = Math.PI * 2 * k / 16;
			int x = cx + (int) Math.round(Math.cos(a) * CR), z = cz + (int) Math.round(Math.sin(a) * CR);
			set(x, y0, z, Blocks.CHISELED_QUARTZ_BLOCK);
			for (int y = 1; y < CH; y++) set(x, y0 + y, z, Blocks.QUARTZ_PILLAR);
			set(x, y0 + CH, z, Blocks.CHISELED_QUARTZ_BLOCK);
			for (Direction d : Direction.Plane.HORIZONTAL) {
				set(x + d.getStepX(), y0, z + d.getStepZ(), stair(Blocks.QUARTZ_STAIRS, d.getOpposite(), false));
				set(x + d.getStepX(), y0 + CH - 1, z + d.getStepZ(), stair(Blocks.QUARTZ_STAIRS, d.getOpposite(), true));
			}
		}
		// Entablement (anneau épais) avec frise dorée.
		for (int dx = -13; dx <= 13; dx++)
			for (int dz = -13; dz <= 13; dz++) {
				if (!inCircle(dx, dz, 12.5) || inCircle(dx, dz, 8)) continue;
				set(cx + dx, y0 + CH + 1, cz + dz, Blocks.SMOOTH_QUARTZ);
				set(cx + dx, y0 + CH + 2, cz + dz, onRing(dx, dz, 12) ? Blocks.GOLD_BLOCK : Blocks.SMOOTH_QUARTZ);
				if (onRing(dx, dz, 13)) set(cx + dx, y0 + CH + 1, cz + dz, stair(Blocks.QUARTZ_STAIRS, out(dx, dz).getOpposite(), true));
			}
		// Cella ronde (mur intérieur) avec portes aux quatre points cardinaux.
		for (int y = 0; y <= CH; y++)
			for (int dx = -8; dx <= 8; dx++)
				for (int dz = -8; dz <= 8; dz++) {
					if (!onRing(dx, dz, 7)) continue;
					boolean door = (Math.abs(dx) <= 1 || Math.abs(dz) <= 1) && y <= 4;
					set(cx + dx, y0 + y, cz + dz, door ? Blocks.AIR.defaultBlockState() : grad(new Block[]{Blocks.SMOOTH_STONE, Blocks.CALCITE, Blocks.SMOOTH_QUARTZ}, cx + dx, y, cz + dz, y / (double) CH, 1));
				}
		// Coupole : demi-sphère en dégradé, oculus au sommet, nervures dorées.
		int DR = 10, dy0 = y0 + CH + 2;
		for (int dx = -DR; dx <= DR; dx++)
			for (int dz = -DR; dz <= DR; dz++)
				for (int dy = 0; dy <= DR; dy++) {
					double d = Math.sqrt(dx * dx + dz * dz + dy * dy * 1.2);
					if (d > DR + 0.5 || d < DR - 0.7) continue;
					if (dx * dx + dz * dz <= 2 && dy > DR - 3) continue;
					double a = Math.atan2(dz, dx);
					boolean rib = Math.abs(Math.sin(a * 4)) < 0.12;
					set(cx + dx, dy0 + dy, cz + dz, rib ? Blocks.GOLD_BLOCK.defaultBlockState()
							: grad(new Block[]{Blocks.POLISHED_ANDESITE, Blocks.SMOOTH_STONE, Blocks.CALCITE, Blocks.SMOOTH_QUARTZ}, cx + dx, dy, cz + dz, dy / (double) DR, 1.2));
				}
		// Lanterneau sur l'oculus.
		int topY = dy0 + (int) (DR / Math.sqrt(1.2)) + 1;
		for (int dx = -2; dx <= 2; dx++)
			for (int dz = -2; dz <= 2; dz++) if (onRing(dx, dz, 2)) set(cx + dx, topY, cz + dz, Blocks.QUARTZ_PILLAR);
		for (int dx = -2; dx <= 2; dx++)
			for (int dz = -2; dz <= 2; dz++) if (inCircle(dx, dz, 2)) set(cx + dx, topY + 1, cz + dz, Blocks.QUARTZ_SLAB);
		set(cx, topY + 2, cz, Blocks.GOLD_BLOCK);
		// Braseros aux quatre escaliers et autel lumineux au centre.
		set(cx, y0, cz, Blocks.CHISELED_QUARTZ_BLOCK);
		set(cx, y0 + 1, cz, Blocks.CAMPFIRE);
		for (Direction d : Direction.Plane.HORIZONTAL) {
			int x = cx + d.getStepX() * 14, z = cz + d.getStepZ() * 14;
			set(x + d.getStepZ() * 2, y0, z + d.getStepX() * 2, Blocks.CAMPFIRE);
			set(x - d.getStepZ() * 2, y0, z - d.getStepX() * 2, Blocks.CAMPFIRE);
		}
	}

	// ------------------------------------------------------------------ 4. très grand : arbre-monde

	/** Sphère (ellipsoïde) bruitée de feuillage. */
	private void leafBlob(double x, double y, double z, double rad) {
		Block[] leaves = {Blocks.OAK_LEAVES, Blocks.AZALEA_LEAVES, Blocks.FLOWERING_AZALEA_LEAVES, Blocks.DARK_OAK_LEAVES};
		int R = (int) Math.ceil(rad) + 2;
		for (int dx = -R; dx <= R; dx++)
			for (int dy = -R; dy <= R; dy++)
				for (int dz = -R; dz <= R; dz++) {
					double d = Math.sqrt(dx * dx + dy * dy * 2.2 + dz * dz);
					int bx = (int) Math.floor(x) + dx, by = (int) Math.floor(y) + dy, bz = (int) Math.floor(z) + dz;
					if (d > rad + (noise(bx, by, bz) - 0.5) * 3) continue;
					BlockState cur = level.getBlockState(new BlockPos(bx, by, bz));
					if (!cur.isAir()) continue;
					set(bx, by, bz, leaves[(int) (noise(bx, by + 5, bz) * leaves.length) % leaves.length]);
				}
	}

	/** Branche : tube qui s'affine de r0 à r1 entre deux points. */
	private void limb(double x0, double y0, double z0, double x1, double y1, double z1, double r0, double r1) {
		double len = Math.sqrt((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0) + (z1 - z0) * (z1 - z0));
		for (double t = 0; t <= 1; t += 0.5 / len) {
			double x = x0 + (x1 - x0) * t, y = y0 + (y1 - y0) * t + Math.sin(t * Math.PI) * len * 0.12, z = z0 + (z1 - z0) * t;
			double rr = r0 + (r1 - r0) * t;
			int R = (int) Math.ceil(rr);
			for (int dx = -R; dx <= R; dx++)
				for (int dy = -R; dy <= R; dy++)
					for (int dz = -R; dz <= R; dz++) {
						if (dx * dx + dy * dy + dz * dz > rr * rr + 0.3) continue;
						int bx = (int) Math.floor(x) + dx, by = (int) Math.floor(y) + dy, bz = (int) Math.floor(z) + dz;
						set(bx, by, bz, noise(bx, by, bz) < 0.3 ? Blocks.DARK_OAK_WOOD : Blocks.OAK_WOOD);
					}
		}
	}

	private void worldTree(int cx, int cz) {
		int y0 = prepare(cx, cz, 22, 64);
		int H = 34;
		// Tronc : rayon qui diminue avec la hauteur, axe qui ondule, écorce bruitée (bois de chêne et chêne noir).
		for (int y = -2; y <= H; y++) {
			double t = y / (double) H;
			double rad = 6.2 - t * 3.4 + (y < 4 ? (4 - y) * 0.6 : 0);
			double ox = Math.sin(y * 0.11) * 2.2, oz = Math.cos(y * 0.08) * 1.6;
			int R = (int) Math.ceil(rad) + 2;
			for (int dx = -R; dx <= R; dx++)
				for (int dz = -R; dz <= R; dz++) {
					double a = Math.atan2(dz - oz, dx - ox);
					double bark = Math.sin(a * 7 + y * 0.3) * 0.5;
					double d = Math.sqrt((dx - ox) * (dx - ox) + (dz - oz) * (dz - oz));
					if (d > rad + bark) continue;
					int bx = cx + dx, bz = cz + dz;
					set(bx, y0 + y, bz, bark > 0.3 ? Blocks.DARK_OAK_WOOD : noise(bx, y, bz) < 0.15 ? Blocks.MOSS_BLOCK : Blocks.OAK_WOOD);
				}
		}
		// Racines qui plongent en arc dans le sol.
		for (int k = 0; k < 7; k++) {
			double a = Math.PI * 2 * k / 7 + r.nextDouble() * 0.4;
			double ex = cx + Math.cos(a) * (13 + r.nextInt(5)), ez = cz + Math.sin(a) * (13 + r.nextInt(5));
			limb(cx + Math.cos(a) * 4, y0 + 4, cz + Math.sin(a) * 4, ex, y0 - 2, ez, 2.2, 0.8);
		}
		// Grandes branches et leurs houppiers.
		for (int k = 0; k < 7; k++) {
			double a = Math.PI * 2 * k / 7 + 0.3;
			double sy = y0 + 18 + r.nextInt(12);
			double len = 11 + r.nextInt(6);
			double ex = cx + Math.cos(a) * len, ez = cz + Math.sin(a) * len, ey = sy + 5 + r.nextInt(5);
			limb(cx + Math.cos(a) * 2, sy, cz + Math.sin(a) * 2, ex, ey, ez, 2.0, 0.7);
			leafBlob(ex, ey + 2, ez, 6 + r.nextInt(3));
			// Lanterne accrochée sous la branche.
			int lx = (int) Math.floor(cx + Math.cos(a) * len * 0.6), lz = (int) Math.floor(cz + Math.sin(a) * len * 0.6), ly = (int) (sy + (ey - sy) * 0.6) - 2;
			set(lx, ly, lz, Blocks.IRON_CHAIN);
			set(lx, ly - 1, lz, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		}
		leafBlob(cx, y0 + H + 4, cz, 10);
		// Mousse et fleurs au pied, mare entre deux racines.
		for (int k = 0; k < 60; k++) {
			int dx = r.nextInt(41) - 20, dz = r.nextInt(41) - 20;
			if (inCircle(dx, dz, 7)) continue;
			int gy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx + dx, cz + dz);
			set(cx + dx, gy, cz + dz, k % 3 == 0 ? Blocks.MOSS_CARPET : k % 3 == 1 ? Blocks.SHORT_GRASS : Blocks.AZURE_BLUET);
		}
		for (int dx = -2; dx <= 2; dx++)
			for (int dz = -2; dz <= 2; dz++) if (inCircle(dx, dz, 2)) set(cx + 11 + dx, y0 - 1, cz + 4 + dz, Blocks.WATER);
	}

	// ------------------------------------------------------------------ entrée

	/**
	 * Construit les quatre pièces de la vitrine vers l'est à partir de (x, z), et renvoie leur position et leur taille
	 * pour cadrer les captures.
	 */
	/** Point de vue pour une capture : en biais et en hauteur, regard vers le cœur de la construction (x, y, z, lacet, tangage). */
	public static double[] view(Placed p) {
		double d = p.size() * 1.25 + 8;
		double x = p.base().getX() - d * 0.7, z = p.base().getZ() + d * 0.75, y = p.base().getY() + p.size() * 0.45 + 3;
		double tx = p.base().getX() + 0.5, ty = p.base().getY() + p.size() * 0.35, tz = p.base().getZ() + 0.5;
		double dx = tx - x, dy = ty - y, dz = tz - z;
		double yaw = Math.toDegrees(Math.atan2(-dx, dz)), pitch = -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
		return new double[]{x, y, z, yaw, pitch};
	}

	public static java.util.List<Placed> buildAll(ServerLevel level, int x, int z) {
		Showcase s = new Showcase(level, 1234);
		java.util.List<Placed> out = new java.util.ArrayList<>();
		int[][] at = {{x + 20, z}, {x + 50, z}, {x + 95, z}, {x + 160, z}};
		s.well(at[0][0], at[0][1]);
		out.add(new Placed("puits", new BlockPos(at[0][0], s.lastY, at[0][1]), 8));
		s.tower(at[1][0], at[1][1]);
		out.add(new Placed("tour", new BlockPos(at[1][0], s.lastY, at[1][1]), 36));
		s.temple(at[2][0], at[2][1]);
		out.add(new Placed("temple", new BlockPos(at[2][0], s.lastY, at[2][1]), 34));
		s.worldTree(at[3][0], at[3][1]);
		out.add(new Placed("arbre", new BlockPos(at[3][0], s.lastY, at[3][1]), 60));
		return out;
	}
}
