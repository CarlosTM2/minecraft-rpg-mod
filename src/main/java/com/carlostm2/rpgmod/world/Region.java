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
	private int citadelGround = 70;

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
		town();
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
						: (target <= base && (dr < 9 || dl < 44) ? Blocks.SAND : groundTop(x, z)).defaultBlockState();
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

	/**
	 * Sol texturé par taches, comme le font les terraformeurs : gazon dominant, plaques de mousse, de podzol, de terre
	 * grossière. Les taches suivent un bruit lissé (jamais un damier aléatoire).
	 */
	private Block groundTop(int x, int z) {
		double a = smooth(x, z, 9, 41), b = smooth(x, z, 5, 42);
		if (a < 0.22) return b < 0.5 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK;
		if (a > 0.8) return b < 0.45 ? Blocks.PODZOL : Blocks.COARSE_DIRT;
		if (b > 0.86) return Blocks.COARSE_DIRT;
		return Blocks.GRASS_BLOCK;
	}

	/** Arbres et bosquets dans les espaces libres de la ville (cours, arrière-jardins, places de quartier). */
	private void greenery() {
		java.util.Random r = new java.util.Random(77);
		for (int gx = -CITY; gx <= CITY; gx += 8)
			for (int gz = -CITY; gz <= CITY; gz += 8) {
				int dx = gx + r.nextInt(5) - 2, dz = gz + r.nextInt(5) - 2;
				double rr = Math.hypot(dx, dz);
				if (rr < 48 || rr > CITY - 5 || Math.abs(dx) < 6 || Math.abs(dz) < 6 || Math.abs(rr - MID) < 6) continue;
				boolean clear = true;
				for (int[] t : taken) if (dx >= t[0] - 3 && dx <= t[2] + 3 && dz >= t[1] - 3 && dz <= t[3] + 3) clear = false;
				if (!clear) continue;
				int y = h(dx, dz) + 1;
				BlockPos p = new BlockPos(cx + dx, y, cz + dz);
				boolean free = true;
				for (int ox = -2; ox <= 2 && free; ox++)
					for (int oz = -2; oz <= 2 && free; oz++)
						for (int oy = 0; oy <= 5; oy++) {
							var st = l.getBlockState(p.offset(ox, oy, oz));
							if (!st.isAir() && !st.canBeReplaced()) {
								free = false;
								break;
							}
						}
				if (!free) continue;
				int k = r.nextInt(10);
				Trees.Kind kind = k < 5 ? Trees.Kind.CHENE : k < 7 ? Trees.Kind.BOULEAU : k < 9 ? Trees.Kind.CERISIER : Trees.Kind.EPICEA;
				Trees.grow(l, p.getX(), y, p.getZ(), kind, r.nextInt(3) == 0 ? 1 : 0, r.nextLong());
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
		// Allée de cyprès coniques qui cadre la route jusqu'à la porte (comme les grandes avenues des villes de Wynncraft).
		java.util.Random cr = new java.util.Random(a * 97L + 5);
		for (int t = WALL + 12; t < HALF - 26; t += 9)
			for (int side : new int[]{-1, 1}) {
				int dx = sx * t + (sz != 0 ? side * 7 : 0), dz = sz * t + (sx != 0 ? side * 7 : 0);
				cypress(cx + dx, h(dx, dz) + 1, cz + dz, 7 + cr.nextInt(4), cr.nextLong());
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

	/** Cyprès : tronc court, colonne de feuillage en fuseau (large au tiers bas, pointue en haut), deux verts mêlés. */
	private void cypress(int x, int y, int z, int H, long seed) {
		for (int ox = -2; ox <= 2; ox++)
			for (int oz = -2; oz <= 2; oz++)
				for (int oy = 0; oy <= H + 1; oy++) {
					BlockPos q = new BlockPos(x + ox, y + oy, z + oz);
					if (!l.getBlockState(q).getCollisionShape(l, q).isEmpty()) return; // fleurs et herbes ne comptent pas
				}
		java.util.Random r = new java.util.Random(seed);
		for (int k = 0; k <= H; k++) {
			double t = k / (double) H;
			double rad = k == 0 ? 0 : t < 0.35 ? 1.0 + t * 1.6 : 1.56 * (1 - (t - 0.35) / 0.65) + 0.35;
			for (int ox = -2; ox <= 2; ox++)
				for (int oz = -2; oz <= 2; oz++) {
					if (ox * ox + oz * oz > rad * rad + 0.2) continue;
					BlockPos p = new BlockPos(x + ox, y + k, z + oz);
					Block leaf = r.nextInt(4) == 0 ? Blocks.DARK_OAK_LEAVES : Blocks.SPRUCE_LEAVES;
					l.setBlock(p, Interiors.prop(leaf.defaultBlockState(), "persistent", "true"), 2);
				}
			if (k < H - 1) l.setBlock(new BlockPos(x, y + k, z), Blocks.SPRUCE_LOG.defaultBlockState(), 2);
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

	private void ringRoad() {
		ringRoad(CITY);
	}

	/** Rue circulaire de rayon R. */
	private void ringRoad(int R) {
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
		// Relief du parement extérieur : contreforts tous les 9 blocs, bandeau de mâchicoulis en encorbellement sous les
		// créneaux. Un mur plat se lit comme un placeholder ; ces deux rythmes (vertical et horizontal) le rendent bâti.
		for (int dx = -WALL - 4; dx <= WALL + 4; dx++)
			for (int dz = -WALL - 4; dz <= WALL + 4; dz++) {
				double r = Math.sqrt(dx * dx + dz * dz);
				if (r < WALL + 1.5 || r >= WALL + 2.5) continue;
				double ang = Math.toDegrees(Math.atan2(dz, dx));
				if (ang < 0) ang += 360;
				if (ang < a0 || ang >= a1 || Math.abs(dx) <= 4 || Math.abs(dz) <= 4) continue;
				int g = h(dx, dz), top = g + 9;
				Direction in = Math.abs(dx) >= Math.abs(dz) ? (dx > 0 ? Direction.WEST : Direction.EAST) : (dz > 0 ? Direction.NORTH : Direction.SOUTH);
				int arc = (int) Math.round(Math.toRadians(ang) * (WALL + 2));
				if (Math.floorMod(arc, 9) == 0) {
					for (int y = g - 2; y <= top - 3; y++)
						l.setBlock(new BlockPos(cx + dx, y, cz + dz), (y < g + 2 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS).defaultBlockState(), 2);
					l.setBlock(new BlockPos(cx + dx, top - 2, cz + dz), Interiors.prop(Interiors.prop(Blocks.STONE_BRICK_STAIRS.defaultBlockState(), "facing", in.getSerializedName()), "half", "bottom"), 2);
				}
				l.setBlock(new BlockPos(cx + dx, top, cz + dz), Interiors.prop(Interiors.prop(Blocks.STONE_BRICK_STAIRS.defaultBlockState(), "facing", in.getSerializedName()), "half", "top"), 2);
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

	// ------------------------------------------------------------------ la ville : rues, places, bâtiments

	static final int MID = 78;
	/** Emprises déjà prises (relatives au centre) : x0, z0, x1, z1. */
	private final List<int[]> taken = new ArrayList<>();
	private final List<int[]> caveFound = new ArrayList<>();
	/** Vues de test (absolues) : x, y, z, lacet, tangage. */
	public static final List<double[]> views = new ArrayList<>();

	private boolean free(int[] q, boolean checkRoads) {
		for (int[] t : taken) if (q[0] <= t[2] + 1 && q[2] >= t[0] - 1 && q[1] <= t[3] + 1 && q[3] >= t[1] - 1) return false;
		if (!checkRoads) return true;
		if (q[1] <= 1 && q[3] >= -1) return false;
		if (q[0] <= 1 && q[2] >= -1) return false;
		double minr = Math.hypot(Math.max(0, Math.max(q[0], -q[2])), Math.max(0, Math.max(q[1], -q[3])));
		double maxr = 0;
		for (int x : new int[]{q[0], q[2]}) for (int z : new int[]{q[1], q[3]}) maxr = Math.max(maxr, Math.hypot(x, z));
		if (minr < 47 || maxr > CITY - 1) return false;
		return !(minr < MID + 2 && maxr > MID - 2);
	}

	private boolean place(Village.Spec s, int px, int pz, Direction face, boolean checkRoads) {
		int[] q = Village.worldRect(s, px, pz, face);
		if (!free(q, checkRoads)) return false;
		taken.add(q);
		steps.add(() -> Village.build(l, s, cx + px, h(px, pz) + 1, cz + pz, face));
		return true;
	}

	/** Palette dominante du quartier : pierre et bouleau près du château, puis un style par quart de ville. */
	static int district(int px, int pz) {
		if (Math.hypot(px, pz) < MID) return (px + pz) > 0 ? 5 : 2;
		double a = Math.atan2(pz, px);
		if (a >= 0 && a < Math.PI / 2) return 0; // sud-est : colombages de sapin
		if (a >= Math.PI / 2) return 3; // sud-ouest : torchis
		if (a < -Math.PI / 2) return 4; // nord-ouest : tuf et palétuvier
		return 1; // nord-est : brique
	}

	private static Village.Type pickType(java.util.Random r, boolean main) {
		int k = r.nextInt(100);
		if (main) return k < 30 ? Village.Type.MAISON : k < 50 ? Village.Type.HAUTE : k < 68 ? Village.Type.ECHOPPE : k < 75 ? Village.Type.BOULANGERIE : k < 90 ? Village.Type.MAISON : Village.Type.CHAUMIERE;
		return k < 42 ? Village.Type.MAISON : k < 64 ? Village.Type.CHAUMIERE : k < 78 ? Village.Type.HAUTE : k < 86 ? Village.Type.ECHOPPE : k < 91 ? Village.Type.ECURIE : Village.Type.MAISON;
	}

	private void clutterAt(int dx, int dz, long seed) {
		steps.add(() -> Village.clutter(l, cx + dx, h(dx, dz) + 1, cz + dz, seed));
	}

	private void town() {
		steps.add(() -> ringRoad(MID));
		// --- bâtiments à rôle, posés en premier
		place(Village.spec(Village.Type.TAVERNE, 71), 95, -19, Direction.SOUTH, false);
		place(Village.spec(Village.Type.FORGE, 72), -100, 6, Direction.NORTH, false);
		place(Village.spec(Village.Type.ECURIE, 73), 5, -100, Direction.WEST, false);
		place(Village.spec(Village.Type.CHAPELLE, 74), -15, 95, Direction.EAST, false);
		place(Village.spec(Village.Type.BOULANGERIE, 75), 92, 15, Direction.NORTH, false);
		// --- place du marché (route est) et parvis de la chapelle (route sud)
		int[] market = {85, -10, 105, 10}, parvis = {-9, 87, 9, 103};
		taken.add(market);
		taken.add(parvis);
		steps.add(() -> {
			plaza(market);
			plaza(parvis);
			Village.well(l, cx + 95, h(95, -6) + 1, cz - 6);
			Village.well(l, cx + 5, h(5, 95) + 1, cz + 95);
			for (int x : new int[]{86, 104}) Village.stall(l, cx + x, h(x, -8) + 1, cz - 8, Direction.SOUTH, x * 13L);
			for (int x : new int[]{87, 91, 99, 103}) Village.stall(l, cx + x, h(x, 7) + 1, cz + 7, Direction.NORTH, x * 17L);
			for (int[] p : new int[][]{{85, -3}, {105, -3}, {85, 3}, {105, 3}, {-3, 87}, {3, 103}, {-3, 103}, {3, 87}})
				Village.lamp(l, cx + p[0], h(p[0], p[1]) + 1, cz + p[1]);
		});
		// --- grandes rues : façades alignées des deux côtés
		for (int a = 0; a < 4; a++) {
			int sx = a == 0 ? 1 : a == 2 ? -1 : 0, sz = a == 1 ? 1 : a == 3 ? -1 : 0;
			for (int side : new int[]{-1, 1}) {
				java.util.Random r = new java.util.Random(a * 31L + side * 7L + 3);
				int t = 49;
				while (t < 108) {
					Village.Type ty = pickType(r, true);
					long seed = r.nextLong();
					int along0 = t + 4;
					Village.Spec s = Village.spec(ty, seed, district(sx * along0 + (sz != 0 ? side * 9 : 0), sz * along0 + (sx != 0 ? side * 9 : 0)));
					int along = t + s.hw(), off = side * 5;
					int px = sx * along + (sz != 0 ? off : 0), pz = sz * along + (sx != 0 ? off : 0);
					Direction face = sx != 0 ? (side > 0 ? Direction.NORTH : Direction.SOUTH) : (side > 0 ? Direction.WEST : Direction.EAST);
					if (place(s, px, pz, face, true)) {
						int gap = 1 + r.nextInt(4);
						t += 2 * s.hw() + 1 + gap;
						if (gap >= 3) {
							int g = t - gap + 1;
							clutterAt(sx * g + (sz != 0 ? side * 3 : 0), sz * g + (sx != 0 ? side * 3 : 0), r.nextLong());
						}
					} else t += 2;
				}
			}
		}
		// --- rue circulaire intermédiaire et rocade : maisons des deux côtés, tournées vers la rue
		ringWalk(MID, 1, 101);
		ringWalk(MID, -1, 102);
		ringWalk(CITY, -1, 103);
		// --- réverbères le long de la rue circulaire, posés après les maisons
		steps.add(() -> {
			for (int k = 0; k < 24; k++) {
				double an = Math.toRadians(k * 15 + 7);
				int x = (int) Math.round(Math.cos(an) * (MID + 2.5)), z = (int) Math.round(Math.sin(an) * (MID + 2.5));
				int y = h(x, z) + 1;
				BlockPos p = new BlockPos(cx + x, y, cz + z);
				if (l.getBlockState(p).isAir() && l.getBlockState(p.above(3)).isAir()) Village.lamp(l, p.getX(), y, p.getZ());
			}
		});
		steps.add(this::greenery);
		// Temple des Éléments au nord-ouest, relié à la route du nord par une avenue de cyprès.
		int tx = -100, tz = -175, ty = h(tx, tz) + 1;
		steps.addAll(Temple.steps(l, cx + tx, ty, cz + tz));
		// Vitrine des panoplies d'Ascension sur le parvis sud du temple : cinq supports d'armure sur socles.
		steps.add(() -> {
			var sets = new com.carlostm2.rpgmod.item.ArmorSet[]{com.carlostm2.rpgmod.item.ArmorSet.EVEIL, com.carlostm2.rpgmod.item.ArmorSet.ASTRAL,
					com.carlostm2.rpgmod.item.ArmorSet.CHRONOS, com.carlostm2.rpgmod.item.ArmorSet.ECLIPSE, com.carlostm2.rpgmod.item.ArmorSet.SERAPHIN};
			var rnd = net.minecraft.util.RandomSource.create(7);
			for (int k = 0; k < 5; k++) {
				int x = cx + tx - 6 + k * 3, z = cz + tz + 23;
				l.setBlock(new BlockPos(x, ty, z), Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState(), 2);
				var st = net.minecraft.world.entity.EntityTypes.ARMOR_STAND.create(l, net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
				if (st == null) continue;
				st.setPos(x + 0.5, ty + 1, z + 0.5);
				st.setYRot(0f);
				st.setYBodyRot(0f);
				st.setYHeadRot(0f);
				st.addTag("rpgmod_vitrine_armure");
				for (int i = 0; i < 4; i++)
					st.setItemSlot(com.carlostm2.rpgmod.item.Equipment.ARMOR_SLOTS[i], com.carlostm2.rpgmod.item.Equipment.createArmor(
							sets[k], i, 190, com.carlostm2.rpgmod.item.ItemRarity.MYTHIQUE, rnd));
				l.addFreshEntity(st);
			}
		});
		steps.add(() -> {
			for (int x = tx + Temple.PLINTH + 8; x <= -3; x++) {
				for (int w = -3; w <= 3; w++) {
					int y = h(x, tz + w);
					l.setBlock(new BlockPos(cx + x, y, cz + tz + w), (Math.abs(w) == 3 ? Blocks.STONE_BRICKS : Math.abs(w) == 0 ? Blocks.QUARTZ_BRICKS : Blocks.POLISHED_DIORITE).defaultBlockState(), 2);
					for (int yy = y + 1; yy <= y + 3; yy++) {
						BlockPos q = new BlockPos(cx + x, yy, cz + tz + w);
						if (!l.getBlockState(q).isAir() && l.getBlockState(q).canBeReplaced()) l.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
					}
				}
				if ((x - tx) % 7 == 0) for (int side : new int[]{-5, 5}) cypress(cx + x, h(x, tz + side) + 1, cz + tz + side, 8 + Math.floorMod(x, 3), x * 31L + side);
			}
		});
		// Carnet de découvertes : positions des grands lieux, sauvegardées avec le monde.
		steps.add(() -> {
			com.carlostm2.rpgmod.event.Discoveries.register(l, "capitale", new BlockPos(cx, base, cz));
			com.carlostm2.rpgmod.event.Discoveries.register(l, "temple", new BlockPos(cx - 100, base, cz - 175));
			com.carlostm2.rpgmod.event.Discoveries.register(l, "citadelle", new BlockPos(cx, base, cz + 330));
			com.carlostm2.rpgmod.event.Discoveries.register(l, "pantheon", new BlockPos(cx - 150, base, cz - 48));
			com.carlostm2.rpgmod.event.Discoveries.register(l, "observatoire", new BlockPos(cx + 180, base, cz - 125));
			com.carlostm2.rpgmod.event.Discoveries.register(l, "halle", new BlockPos(cx + 143, base, cz + 9));
			com.carlostm2.rpgmod.event.Discoveries.register(l, "arene", new BlockPos(cx + 125, base, cz + 150));
			com.carlostm2.rpgmod.event.Discoveries.register(l, "phare", new BlockPos(cx + 180, base, cz + 180));
			com.carlostm2.rpgmod.event.Discoveries.register(l, "ponton", new BlockPos(cx + 195, base, cz + 195));
		});
		// Lac du sud-est : phare sur un îlot, ponton de pêche, coffre englouti.
		steps.addAll(Harbor.steps(l, cx + 180, cz + 180, cx + 195, cz + 195, base));
		// Arène des Champions au sud-est, hors les murs.
		int ax = 125, az = 150, ay = h(ax, az) + 1;
		steps.addAll(com.carlostm2.rpgmod.dungeon.Arena.steps(l, cx + ax, ay, cz + az));
		// Halle du Carrefour le long de la route de l'est, hors les murs.
		int mx = 143, mz = 9, my = h(mx, mz) + 1;
		steps.addAll(Market.steps(l, cx + mx, my, cz + mz));
		// Tour de l'Astrologue sur la colline nord-est.
		int ox = 180, oz = -125, oy = h(ox, oz) + 1;
		steps.addAll(Observatory.steps(l, cx + ox, oy, cz + oz));
		// Panthéon des Classes à l'ouest de la ville : les dix panoplies de classe exposées.
		int px = -150, pz = -48, py = h(px, pz) + 1;
		steps.addAll(Pantheon.steps(l, cx + px, py, cz + pz));
		steps.add(() -> Pantheon.path(l, cx + px, cz, -5, pz + Pantheon.R + 4));
		// Cercle des Duellistes au sud-ouest : duels 1 contre 1.
		int dax = -135, daz = 120, day = h(dax, daz) + 1;
		steps.addAll(DuelArena.steps(l, cx + dax, day, cz + daz));
		// Une grotte à la Wynncraft dans la campagne est (butte, galerie de mine, salle, coffres à paliers).
		// Une grotte de chaque thème, à entrée sculptée, au sud-est et au nord-est (positions choisies pour le thème voulu).
		int[][] caveSpots = {{178, 92}, {150, 200}, {205, -60}, {120, -175}};
		for (int k = 0; k < caveSpots.length; k++) {
			Caves.Theme want = Caves.Theme.values()[k];
			int[] sp = caveSpots[k];
			int[] found = {sp[0], sp[1]};
			for (int d = 0; d < 400; d++) {
				int x = sp[0] + d % 20 - 10, z = sp[1] + d / 20 - 10;
				BlockPos q = new BlockPos(cx + x, h(x, z) + 1, cz + z);
				if (Caves.theme(q) == want && Caves.carved(q)) {
					found[0] = x;
					found[1] = z;
					break;
				}
			}
			caveFound.add(found);
			steps.add(() -> Sites.build(l, new BlockPos(cx + found[0], h(found[0], found[1]) + 1, cz + found[1]), Sites.Kind.GROTTE, net.minecraft.util.RandomSource.create(5)));
		}
		// Citadelle du Crépuscule sur son éperon rocheux, au sud de la région, reliée par un chemin.
		{
			int ccx = cx, ccz = cz + 330;
			l.getChunk(ccx >> 4, ccz >> 4);
			int cgy = Math.max(64, Math.min(90, l.getHeight(Heightmap.Types.OCEAN_FLOOR, ccx, ccz) - 1));
			citadelGround = cgy;
			steps.addAll(Citadel.steps(l, ccx, cgy, ccz, -Math.PI / 2));
			steps.add(() -> Citadel.road(l, new int[][]{{cx, cz + 236}, {cx + 20, cz + 262}, {cx + 64, cz + 286}, {cx + 66, cz + 328}}));
		}
		// --- vues de test
		views.clear();
		views.add(new double[]{cx + 110.5, h(110, 0) + 3, cz + 0.5, 90, 4});
		views.add(new double[]{cx + 110.5, h(108, 14) + 13, cz + 16.5, 140, 26});
		views.add(new double[]{cx + 16.5, h(16, 112) + 16, cz + 112.5, 125, 22});
		double an = Math.toRadians(30);
		int vx = (int) Math.round(Math.cos(an) * MID), vz = (int) Math.round(Math.sin(an) * MID);
		views.add(new double[]{cx + vx + 0.5, h(vx, vz) + 3, cz + vz + 0.5, 30, 4});
		views.add(new double[]{cx - 82.5, h(-82, -16) + 22, cz - 16.5, 45, 35});
		views.add(new double[]{cx - 60.5, h(-60, 0) + 3, cz + 0.5, 90, 3});
		views.add(new double[]{cx + 0.5, base + 70, cz + 60.5, 180, 50});
		views.add(new double[]{cx + 200.5, h(200, 0) + 4, cz + 0.5, 90, 2});
		views.add(new double[]{cx + 62.5, h(62, 0) + 3, cz + 0.5, 90, 0});
		for (int[] f : caveFound) {
			int y0 = h(f[0], f[1]) + 1;
			views.add(new double[]{cx + f[0] + 0.5, y0 + 3, cz + f[1] + 17.5, 180, 8});
			views.add(new double[]{cx + f[0] - 3.5, y0 - 8 + 4, cz + f[1] - 26 + 6.5, 200, 16});
		}
		views.add(new double[]{cx - 18.5, h(-18, -175) + 6, cz - 172.5, 90, 4});
		views.add(new double[]{cx - 40.5, h(-40, -130) + 40, cz - 120.5, 130, 28});
		views.add(new double[]{cx - 100.5, h(-100, -175) + 3, cz - 166.5, 180, -12});
		views.add(new double[]{cx - 99.5, h(-100, -175) + 2.6, cz - 175 + 28.5, 180, 8});
		views.add(new double[]{cx - 135.5, h(-135, 120) + 16, cz + 120 - 30.5, 0, 32});
		// vue d'ensemble en dernier : les chunks lointains ont eu le temps de charger
		int cgy = citadelGround, cT = cgy + Citadel.RISE;
		views.add(new double[]{cx + 0.5, cgy + 70, cz + 205.5, 0, 25});
		views.add(new double[]{cx + 95.5, cgy + 8, cz + 300.5, 135, -8});
		views.add(new double[]{cx + 0.5, cT + 3, cz + 330 - 45.5, 0, -4});
		views.add(new double[]{cx + 0.5, cT + 3, cz + 330 - 5.5, 0, 6});
		views.add(new double[]{cx - 20.5, cT + 13, cz + 330 + 5.5, 250, 18});
		views.add(new double[]{cx + 0.5, cT + 16, cz + 330 - 5.5, 0, 4});
		views.add(new double[]{cx + 150.5, base + 75, cz + 150.5, 135, 30});
		views.add(new double[]{cx - 142 + 0.5, h(-150, -48) + 16, cz - 84 + 0.5, 13, 22});
		views.add(new double[]{cx - 150 + 3.5, h(-150, -48) + 3.2, cz - 48 + 1.5, 315, 12});
		views.add(new double[]{cx - 147.5, h(-148, -2) + 5, cz - 1.5, 172, 12});
		int ayv = h(125, 150) + 1;
		views.add(new double[]{cx + 125 + 0.5, ayv + 46, cz + 150 + 62.5, 180, 36});
		views.add(new double[]{cx + 125 - 50.5, ayv + 12, cz + 150 + 32.5, 237, 8});
		views.add(new double[]{cx + 125 + 0.5, ayv + 2.6, cz + 150 + 14.5, 180, 6});
		views.add(new double[]{cx + 180 - 9.5, h(180, 40) + 5, cz + 40 + 9.5, 225, 20});
		views.add(new double[]{cx + 207.5, base + 9, cz + 207.5, 135, 6});
		views.add(new double[]{cx + 199.5, base + 2.6, cz + 197.5, 95, 4});
		int myv = h(143, 9) + 1;
		views.add(new double[]{cx + 143 + 20.5, myv + 8, cz + 9 - 16 + 0.5, 51, 15});
		views.add(new double[]{cx + 143 - 9.5, myv + 1.6, cz + 9 + 0.5, 270, 4});
		int oyv = h(180, -125) + 1;
		views.add(new double[]{cx + 180 - 34 + 0.5, oyv + 16, cz - 125 + 28 + 0.5, 230, 12});
		views.add(new double[]{cx + 180 + 2.5, oyv + 6 + 1.6, cz - 125 + 2.5, 135, 8});
		views.add(new double[]{cx + 180 + 0.5, oyv + 24 + 1.6, cz - 125 + 3.5, 180, 15});
		views.add(new double[]{cx - 150 - 3.5, h(-150, -48) + 3.6, cz - 48 + 0.5, 270, 2});
	}

	private void ringWalk(int R, int sideSign, long salt) {
		java.util.Random r = new java.util.Random(salt);
		double ang = r.nextDouble() * 0.1;
		while (ang < Math.PI * 2) {
			Village.Type ty = pickType(r, false);
			double rm = R + sideSign * 9;
			Village.Spec s = Village.spec(ty, r.nextLong(), district((int) (Math.cos(ang) * rm), (int) (Math.sin(ang) * rm)));
			int w = 2 * s.hw() + 1;
			boolean ok = false;
			// La façade est toujours alignée nord-sud ou est-ouest : en biais, on recule la maison jusqu'à ce qu'elle
			// ne morde plus sur la chaussée (rue en dents de scie, comme dans les vieilles villes).
			for (int extra = 0; extra <= 8 && !ok; extra += 2) {
				double rr = R + sideSign * (5 + extra);
				double mid = ang + (w / 2.0) / rr;
				int px = (int) Math.round(Math.cos(mid) * rr), pz = (int) Math.round(Math.sin(mid) * rr);
				double vx = -sideSign * Math.cos(mid), vz = -sideSign * Math.sin(mid);
				Direction face = Math.abs(vx) > Math.abs(vz) ? (vx > 0 ? Direction.EAST : Direction.WEST) : (vz > 0 ? Direction.SOUTH : Direction.NORTH);
				ok = place(s, px, pz, face, true);
			}
			double rr = R + sideSign * 5;
			if (ok) {
				int gap = 1 + r.nextInt(3);
				ang += (w + gap) / rr;
				if (gap >= 3 && r.nextBoolean()) {
					double ga = ang - (gap - 1) / rr;
					clutterAt((int) Math.round(Math.cos(ga) * (R + sideSign * 3)), (int) Math.round(Math.sin(ga) * (R + sideSign * 3)), r.nextLong());
				}
			} else ang += 2.0 / rr;
		}
	}

	/** Place pavée : mélange de pierres, gravier et chemins, sans relief. */
	private void plaza(int[] q) {
		for (int x = q[0]; x <= q[2]; x++)
			for (int z = q[1]; z <= q[3]; z++) {
				int y = h(x, z);
				double n = BuildKit.noise(cx + x, 21, cz + z);
				Block b = n < 0.35 ? Blocks.COBBLESTONE : n < 0.6 ? Blocks.STONE_BRICKS : n < 0.75 ? Blocks.ANDESITE : n < 0.88 ? Blocks.GRAVEL : Blocks.MOSSY_COBBLESTONE;
				l.setBlock(new BlockPos(cx + x, y, cz + z), b.defaultBlockState(), 2);
				for (int yy = y + 1; yy <= y + 3; yy++) {
					BlockPos p = new BlockPos(cx + x, yy, cz + z);
					if (!l.getBlockState(p).isAir()) l.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
				}
			}
	}
}
