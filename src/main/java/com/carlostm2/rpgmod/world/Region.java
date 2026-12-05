package com.carlostm2.rpgmod.world;

import com.carlostm2.rpgmod.RpgMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.List;

/**
 * Une région de 500 × 500 blocs : la ville royale dans son paysage, construite en plusieurs centaines d'étapes (une par
 * tick, le serveur ne gèle pas).
 * <ul>
 * <li>terrain sculpté : colline du château au centre (plateau), ville en pente douce, campagne vallonnée, rivière qui
 * serpente à l'ouest, lac au sud-est, raccord en douceur avec le terrain naturel sur les bords ;</li>
 * <li>la capitale (château et palais) sur le plateau ;</li>
 * <li>quatre grandes routes vers les points cardinaux, une rocade intérieure, des ponts de pierre sur la rivière ;</li>
 * <li>une enceinte ronde de 250 blocs de diamètre : courtine crénelée avec chemin de ronde, douze tours rondes à flèche,
 * quatre portes fortifiées ;</li>
 * <li>les quartiers : une cinquantaine de maisons à colombages entre le château et les remparts ;</li>
 * <li>la campagne : champs irrigués le long des routes, trois moulins à vent, un moulin à eau sur la rivière, deux
 * manoirs, des forêts d'arbres custom.</li>
 * </ul>
 */
public final class Region {
	public static final int HALF = 250;
	public static volatile boolean done;
	public static volatile int progress, total;
	public static BlockPos center;
	static final int PLATEAU = 36, WALL = 125, CITY = 112;

	private final ServerLevel l;
	private final int cx, cz, base;
	private final List<Runnable> steps = new ArrayList<>();

	private Region(ServerLevel l, int cx, int cz, int base) {
		this.l = l;
		this.cx = cx;
		this.cz = cz;
		this.base = base;
	}

	/** Lance la construction de la région centrée en (x, z). */
	public static void start(ServerLevel l, int x, int z) {
		done = false;
		l.getChunk(x >> 4, z >> 4);
		int b = Math.max(64, Math.min(85, l.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z)));
		Region r = new Region(l, x, z, b);
		center = new BlockPos(x, b + 12, z);
		r.plan();
		total = r.steps.size();
		progress = 0;
		long t0 = System.currentTimeMillis();
		com.carlostm2.rpgmod.spell.Tasks.repeat(1, r.steps.size(), i -> {
			try {
				r.steps.get(i).run();
			} catch (RuntimeException e) {
				RpgMod.LOGGER.warn("Région, étape {} : {}", i, e.toString());
			}
			progress = i + 1;
			if (i == r.steps.size() - 1) {
				done = true;
				RpgMod.LOGGER.info("Région 500×500 construite en {} s ({} étapes)", (System.currentTimeMillis() - t0) / 1000, r.steps.size());
			}
			return true;
		});
	}

	private void plan() {
		for (int x = -HALF; x < HALF; x += 2) {
			int xa = x;
			steps.add(() -> {
				terrainColumn(xa);
				terrainColumn(xa + 1);
			});
		}
		steps.add(() -> com.carlostm2.rpgmod.kingdom.Capital.build(l, new BlockPos(cx, 0, cz), com.carlostm2.rpgmod.kingdom.Kingdom.ALDORIA, base + 13));
		for (int a = 0; a < 4; a++) {
			int aa = a;
			steps.add(() -> road(aa));
		}
		steps.add(this::ringRoad);
		for (int s = 0; s < 36; s++) {
			int ss = s;
			steps.add(() -> wallArc(ss * 10, ss * 10 + 10));
		}
		for (int t = 0; t < 12; t++) {
			int tt = t;
			steps.add(() -> {
				double a = Math.toRadians(15 + tt * 30);
				int x = (int) Math.round(Math.cos(a) * WALL), z = (int) Math.round(Math.sin(a) * WALL);
				roundTower(x, z, 5, 15);
			});
		}
		for (int g = 0; g < 4; g++) {
			int gg = g;
			steps.add(() -> gate(gg));
		}
		for (int[] lot : lots()) steps.add(() -> Showcase.houseAt(l, cx + lot[0], cz + lot[1]));
		steps.add(() -> Manor.build(l, cx + 150, cz - 210));
		steps.add(() -> Manor.build(l, cx + 40, cz + 168));
		int[][] fields = {{140, -42, 30, 26}, {140, 16, 30, 26}, {-42, 140, 26, 30}, {16, 140, 26, 30}, {-42, -175, 26, 30}, {16, -175, 26, 30}};
		for (int[] f : fields) steps.add(() -> Mills.fields(l, cx + f[0], h(f[0] + f[2] / 2, f[1] + f[3] / 2) + 1, cz + f[1], f[2], f[3], f[0] * 31L + f[1]));
		steps.add(() -> Mills.windmill(l, cx + 200, h(200, -12) + 1, cz - 12, Direction.WEST));
		steps.add(() -> Mills.windmill(l, cx - 12, h(-12, 200) + 1, cz + 200, Direction.NORTH));
		steps.add(() -> Mills.windmill(l, cx + 12, h(12, -215) + 1, cz - 215, Direction.SOUTH));
		steps.add(() -> {
			int rz = -90, rx = (int) riverX(rz) + 16;
			Mills.waterMill(l, cx + rx, h(rx, rz) + 1, cz + rz);
		});
		Trees.Kind[] mixed = {Trees.Kind.CHENE, Trees.Kind.CHENE, Trees.Kind.BOULEAU, Trees.Kind.EPICEA};
		steps.add(() -> Trees.grove(l, cx - 200, cz - 200, 45, 34, mixed, 11));
		steps.add(() -> Trees.grove(l, cx - 205, cz + 190, 40, 26, new Trees.Kind[]{Trees.Kind.EPICEA, Trees.Kind.EPICEA, Trees.Kind.BOULEAU}, 12));
		steps.add(() -> Trees.grove(l, cx + 200, cz - 110, 35, 20, new Trees.Kind[]{Trees.Kind.CHENE, Trees.Kind.CERISIER}, 13));
		steps.add(() -> Trees.grove(l, cx - 90, cz + 200, 30, 14, mixed, 14));
	}

	// ------------------------------------------------------------------ terrain

	/** Bruit de valeur lissé (interpolation bilinéaire en « smoothstep » sur une grille de pas {@code s}). */
	private static double smooth(int x, int z, int s, int salt) {
		int gx = Math.floorDiv(x, s), gz = Math.floorDiv(z, s);
		double fx = (double) Math.floorMod(x, s) / s, fz = (double) Math.floorMod(z, s) / s;
		fx = fx * fx * (3 - 2 * fx);
		fz = fz * fz * (3 - 2 * fz);
		double a = BuildKit.noise(gx, salt, gz), b = BuildKit.noise(gx + 1, salt, gz), c = BuildKit.noise(gx, salt, gz + 1), d = BuildKit.noise(gx + 1, salt, gz + 1);
		return (a * (1 - fx) + b * fx) * (1 - fz) + (c * (1 - fx) + d * fx) * fz;
	}

	static double riverX(int dz) {
		return -160 + 30 * Math.sin(dz / 70.0) + 8 * Math.sin(dz / 23.0);
	}

	/** Hauteur du sol (bloc du dessus) en (dx, dz) relatif au centre. */
	int h(int dx, int dz) {
		double r = Math.sqrt(dx * dx + dz * dz);
		double n = (smooth(dx, dz, 64, 1) - 0.5) * 9 + (smooth(dx, dz, 22, 2) - 0.5) * 4;
		double city = r < WALL + 8 ? 0.35 : 1.0;
		double hh = base + n * city;
		// colline du château : dôme doux, plateau plat au sommet
		if (r < 85) hh += 12 * Math.pow(Math.cos(Math.min(1, r / 85) * Math.PI / 2), 1.4);
		if (r < PLATEAU) hh = base + 12;
		// rivière et berges
		double dr = Math.abs(dx - riverX(dz));
		if (dr < 14) hh = Math.min(hh, base + (dr - 6) * 0.6);
		// lac
		double dl = Math.sqrt((dx - 165.0) * (dx - 165.0) + (dz - 165.0) * (dz - 165.0));
		if (dl < 48) hh = Math.min(hh, base + (dl - 40) * 0.5);
		return (int) Math.round(hh);
	}

	private void terrainColumn(int dx) {
		int x = cx + dx;
		for (int dz = -HALF; dz < HALF; dz++) {
			int z = cz + dz;
			l.getChunk(x >> 4, z >> 4);
			int natural = l.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
			int top = l.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
			int target = h(dx, dz);
			// raccord avec le terrain naturel sur les 24 derniers blocs
			int edge = HALF - Math.max(Math.abs(dx), Math.abs(dz));
			if (edge < 24) target = (int) Math.round(natural + (target - natural) * (edge / 24.0));
			double dr = Math.abs(dx - riverX(dz));
			double dl = Math.sqrt((dx - 165.0) * (dx - 165.0) + (dz - 165.0) * (dz - 165.0));
			boolean water = edge >= 24 && (dr < 6 || dl < 40);
			int surface = water ? base - 1 : target;
			int bed = water ? (dr < 6 ? base - 4 - (int) ((6 - dr) / 3) : base - 5 + (int) Math.min(4, (dl - 30) / 3)) : target;
			// dégager au-dessus
			for (int y = surface + 1; y <= Math.max(top, natural) + 1; y++) {
				BlockPos p = new BlockPos(x, y, z);
				if (!l.getBlockState(p).isAir()) l.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
			}
			// remplir dessous
			int from = Math.min(natural, bed) - 1;
			for (int y = from; y <= surface; y++) {
				BlockState st;
				if (y > bed) st = Blocks.WATER.defaultBlockState();
				else if (y == bed) st = water ? (dr < 6 ? Blocks.GRAVEL : Blocks.SAND).defaultBlockState()
						: (target <= base && (dr < 9 || dl < 44) ? Blocks.SAND : Blocks.GRASS_BLOCK).defaultBlockState();
				else if (y > bed - 4) st = Blocks.DIRT.defaultBlockState();
				else st = Blocks.STONE.defaultBlockState();
				BlockPos p = new BlockPos(x, y, z);
				if (l.getBlockState(p) != st) l.setBlock(p, st, 2);
			}
			// herbes et fleurs éparses dans la campagne
			if (!water && edge >= 24) {
				double k = BuildKit.noise(x, 9, z);
				BlockPos up = new BlockPos(x, surface + 1, z);
				if (k < 0.06) l.setBlock(up, Blocks.SHORT_GRASS.defaultBlockState(), 2);
				else if (k < 0.075) l.setBlock(up, (k < 0.068 ? Blocks.POPPY : Blocks.DANDELION).defaultBlockState(), 2);
			}
		}
	}

	// ------------------------------------------------------------------ routes

	private void paveAt(int dx, int dz, boolean edge) {
		int y = h(dx, dz);
		BlockPos p = new BlockPos(cx + dx, y, cz + dz);
		BlockState cur = l.getBlockState(p);
		if (cur.is(Blocks.WATER) || cur.isAir()) return;
		l.setBlock(p, (edge ? (BuildKit.noise(cx + dx, 3, cz + dz) < 0.5 ? Blocks.COARSE_DIRT : Blocks.GRAVEL) : Blocks.DIRT_PATH).defaultBlockState(), 2);
		BlockPos up = p.above();
		if (!l.getBlockState(up).isAir() && l.getBlockState(up).canBeReplaced()) l.setBlock(up, Blocks.AIR.defaultBlockState(), 2);
	}

	/** Grande route vers un point cardinal (a = 0 est, 1 sud, 2 ouest, 3 nord), avec pont si elle croise la rivière. */
	private void road(int a) {
		int sx = a == 0 ? 1 : a == 2 ? -1 : 0, sz = a == 1 ? 1 : a == 3 ? -1 : 0;
		for (int t = PLATEAU - 2; t < HALF; t++)
			for (int w = -2; w <= 2; w++) {
				int dx = sx * t + (sz != 0 ? w : 0), dz = sz * t + (sx != 0 ? w : 0);
				paveAt(dx, dz, Math.abs(w) == 2);
			}
		// Pont sur la rivière (route ouest).
		if (a == 2) {
			double rx = riverX(0);
			int x0 = (int) Math.floor(rx - 10), x1 = (int) Math.ceil(rx + 10);
			bridge(x0, x1);
		}
		// Bornes et lanternes tous les 20 blocs hors de la ville.
		for (int t = WALL + 12; t < HALF - 20; t += 20) {
			int dx = sx * t + (sz != 0 ? 3 : 0), dz = sz * t + (sx != 0 ? 3 : 0);
			int y = h(dx, dz) + 1;
			l.setBlock(new BlockPos(cx + dx, y, cz + dz), Blocks.STONE_BRICK_WALL.defaultBlockState(), 2);
			l.setBlock(new BlockPos(cx + dx, y + 1, cz + dz), Blocks.SPRUCE_FENCE.defaultBlockState(), 2);
			l.setBlock(new BlockPos(cx + dx, y + 2, cz + dz), Blocks.LANTERN.defaultBlockState(), 2);
		}
	}

	/** Pont de pierre à trois arches, tablier au-dessus de l'eau, parapets. */
	private void bridge(int x0, int x1) {
		int deck = base + 3;
		for (int x = x0; x <= x1; x++) {
			for (int w = -3; w <= 3; w++) {
				int z = cz + w;
				boolean parapet = Math.abs(w) == 3;
				l.setBlock(new BlockPos(cx + x, deck, z), (parapet ? Blocks.STONE_BRICKS : Blocks.POLISHED_ANDESITE).defaultBlockState(), 2);
				if (parapet) l.setBlock(new BlockPos(cx + x, deck + 1, z), Blocks.STONE_BRICK_WALL.defaultBlockState(), 2);
				for (int y = deck + 1 + (parapet ? 1 : 0); y < deck + 4; y++) l.setBlock(new BlockPos(cx + x, y, z), Blocks.AIR.defaultBlockState(), 2);
				// arches : sous le tablier, arc de rayon 3 entre des piles tous les 7 blocs
				int m = Math.floorMod(x - x0, 7);
				int below = m == 0 ? 99 : (int) Math.round(Math.sqrt(Math.max(0, 9 - (m - 3.5) * (m - 3.5))));
				for (int y = base - 5; y < deck; y++) {
					boolean pier = m == 0;
					boolean arch = !pier && y >= deck - 1 - (3 - below) && y < deck;
					if (pier || arch || y == deck - 1) l.setBlock(new BlockPos(cx + x, y, z), Blocks.STONE_BRICKS.defaultBlockState(), 2);
				}
			}
			// rampes d'accès : raccord des deux bouts avec la route
		}
		for (int k = 1; k <= 6; k++)
			for (int w = -2; w <= 2; w++) {
				for (int side : new int[]{x0 - k, x1 + k}) {
					int y = Math.max(h(side, w), base + 3 - k);
					for (int yy = h(side, w) + 1; yy <= y; yy++) l.setBlock(new BlockPos(cx + side, yy, cz + w), Blocks.COBBLESTONE.defaultBlockState(), 2);
					l.setBlock(new BlockPos(cx + side, y, cz + w), Blocks.DIRT_PATH.defaultBlockState(), 2);
				}
			}
	}

	/** Rocade intérieure le long des remparts. */
	private void ringRoad() {
		int R = CITY;
		for (int dx = -R - 2; dx <= R + 2; dx++)
			for (int dz = -R - 2; dz <= R + 2; dz++) {
				double r = Math.sqrt(dx * dx + dz * dz);
				if (Math.abs(r - R) <= 1.5) paveAt(dx, dz, Math.abs(r - R) > 0.8);
			}
	}

	// ------------------------------------------------------------------ enceinte

	/** Courtine entre deux angles (degrés) : 3 d'épaisseur, 9 de haut, créneaux, chemin de ronde, ouverte aux portes. */
	private void wallArc(int a0, int a1) {
		for (int dx = -WALL - 3; dx <= WALL + 3; dx++)
			for (int dz = -WALL - 3; dz <= WALL + 3; dz++) {
				double r = Math.sqrt(dx * dx + dz * dz);
				if (r < WALL - 1.5 || r >= WALL + 1.5) continue;
				double ang = Math.toDegrees(Math.atan2(dz, dx));
				if (ang < 0) ang += 360;
				if (ang < a0 || ang >= a1) continue;
				if (Math.abs(dx) <= 3 || Math.abs(dz) <= 3) continue; // portes
				int g = h(dx, dz);
				boolean outer = r >= WALL + 0.5;
				int top = base + 12 > g + 9 ? g + 9 : g + 9;
				for (int y = g - 2; y <= top; y++) {
					double n = BuildKit.noise(cx + dx, y, cz + dz);
					Block b = y < g + 2 ? (n < 0.4 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS) : (n < 0.12 ? Blocks.CRACKED_STONE_BRICKS : n < 0.2 ? Blocks.ANDESITE : Blocks.STONE_BRICKS);
					l.setBlock(new BlockPos(cx + dx, y, cz + dz), b.defaultBlockState(), 2);
				}
				// créneaux sur le parement extérieur, chemin de ronde en dalles derrière
				if (outer) {
					if (Math.floorMod((int) Math.round(ang * WALL / 57.3), 2) == 0)
						l.setBlock(new BlockPos(cx + dx, top + 1, cz + dz), Blocks.STONE_BRICKS.defaultBlockState(), 2);
				} else l.setBlock(new BlockPos(cx + dx, top + 1, cz + dz), Blocks.AIR.defaultBlockState(), 2);
				// glacis : talus de pierre au pied extérieur
				if (outer) l.setBlock(new BlockPos(cx + dx, g, cz + dz), Blocks.COBBLESTONE.defaultBlockState(), 2);
			}
	}

	/** Tour ronde creuse, plus haute que la courtine, toit conique élancé en ardoise, épi. */
	private void roundTower(int tx, int tz, int R, int height) {
		int g = h(tx, tz);
		for (int dx = -R - 1; dx <= R + 1; dx++)
			for (int dz = -R - 1; dz <= R + 1; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d > R + 0.5) continue;
				boolean wall = d > R - 0.7;
				for (int y = g - 3; y <= g + height; y++) {
					BlockState st;
					if (!wall) st = (y == g - 1 || y == g + 10) ? Blocks.SPRUCE_PLANKS.defaultBlockState() : y < g - 1 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState();
					else {
						double n = BuildKit.noise(cx + tx + dx, y, cz + tz + dz);
						st = (y < g + 2 && n < 0.45 ? Blocks.MOSSY_STONE_BRICKS : n < 0.15 ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS).defaultBlockState();
					}
					l.setBlock(new BlockPos(cx + tx + dx, y, cz + tz + dz), st, 2);
				}
				// mâchicoulis : anneau en débord sous le toit
				if (d > R - 0.7) l.setBlock(new BlockPos(cx + tx + dx, g + height - 1, cz + tz + dz), Blocks.POLISHED_ANDESITE.defaultBlockState(), 2);
			}
		// meurtrières
		for (int k = 0; k < 4; k++) {
			Direction dd = Direction.from2DDataValue(k);
			l.setBlock(new BlockPos(cx + tx + dd.getStepX() * R, g + 5 + k % 2 * 4, cz + tz + dd.getStepZ() * R), Blocks.IRON_BARS.defaultBlockState(), 2);
		}
		// toit : cône de deux couches par rayon, débord d'un bloc
		for (int k = 0; k <= (R + 1) * 2; k++) {
			double rad = R + 1.4 - k * 0.5;
			if (rad < 0.4) break;
			int RR = (int) Math.ceil(rad) + 1;
			for (int dx = -RR; dx <= RR; dx++)
				for (int dz = -RR; dz <= RR; dz++) {
					double d = Math.sqrt(dx * dx + dz * dz);
					if (d > rad || d < rad - 1.2) continue;
					Direction out = Math.abs(dx) >= Math.abs(dz) ? (dx > 0 ? Direction.WEST : Direction.EAST) : (dz > 0 ? Direction.NORTH : Direction.SOUTH);
					l.setBlock(new BlockPos(cx + tx + dx, g + height + 1 + k, cz + tz + dz),
							Interiors.prop(Interiors.prop(Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState(), "facing", out.getSerializedName()), "half", "bottom"), 2);
				}
		}
		int peak = g + height + 2 + (R + 1) * 2;
		l.setBlock(new BlockPos(cx + tx, peak, cz + tz), Blocks.DEEPSLATE_TILE_WALL.defaultBlockState(), 2);
		l.setBlock(new BlockPos(cx + tx, peak + 1, cz + tz), Blocks.END_ROD.defaultBlockState(), 2);
	}

	/** Porte fortifiée : deux tours qui encadrent la route, arc au-dessus, herse (barreaux), lanternes. */
	private void gate(int a) {
		int sx = a == 0 ? 1 : a == 2 ? -1 : 0, sz = a == 1 ? 1 : a == 3 ? -1 : 0;
		int px = sz != 0 ? 1 : 0, pz = sx != 0 ? 1 : 0; // perpendiculaire
		int gx = sx * WALL, gz = sz * WALL;
		roundTower(gx + px * 7, gz + pz * 7, 4, 13);
		roundTower(gx - px * 7, gz - pz * 7, 4, 13);
		int g = h(gx, gz);
		for (int w = -3; w <= 3; w++)
			for (int d = -2; d <= 2; d++) {
				int x = gx + px * w + sx * d, z = gz + pz * w + sz * d;
				for (int y = g + 5; y <= g + 10; y++) {
					boolean opening = Math.abs(w) <= 2 && y < g + 5 + (Math.abs(w) == 2 ? 0 : 1);
					if (!opening) l.setBlock(new BlockPos(cx + x, y, cz + z), Blocks.STONE_BRICKS.defaultBlockState(), 2);
				}
				for (int y = g + 1; y < g + 5; y++) if (Math.abs(w) == 3) l.setBlock(new BlockPos(cx + x, y, cz + z), Blocks.STONE_BRICKS.defaultBlockState(), 2);
				if (d == 0 && Math.abs(w) <= 2) l.setBlock(new BlockPos(cx + x, g + 4, cz + z), Blocks.IRON_BARS.defaultBlockState(), 2);
				if (Math.floorMod(w, 2) == 0) l.setBlock(new BlockPos(cx + x, g + 11, cz + z), Blocks.STONE_BRICKS.defaultBlockState(), 2);
			}
		for (int w : new int[]{-2, 2}) {
			int x = gx + px * w - sx * 3, z = gz + pz * w - sz * 3;
			l.setBlock(new BlockPos(cx + x, g + 3, cz + z), Interiors.prop(Blocks.LANTERN.defaultBlockState(), "hanging", "true"), 2);
		}
	}

	// ------------------------------------------------------------------ quartiers

	/** Parcelles des maisons : anneau entre le château et la rocade, à l'écart des grandes routes. */
	private List<int[]> lots() {
		List<int[]> out = new ArrayList<>();
		for (int x = -CITY + 12; x <= CITY - 12; x += 22)
			for (int z = -CITY + 10; z <= CITY - 10; z += 19) {
				double r = Math.sqrt(x * x + z * z);
				if (r < PLATEAU + 18 || r > CITY - 13) continue;
				if (Math.abs(x) < 12 || Math.abs(z) < 11) continue;
				out.add(new int[]{x, z});
			}
		return out;
	}
}
