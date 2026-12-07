package com.carlostm2.rpgmod.world;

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
 * Citadelle du Crépuscule : forteresse en étoile perchée sur un éperon rocheux (≈ 140 blocs de base, plateau à
 * 30 blocs au-dessus du sol, flèche du donjon à 56 blocs au-dessus du plateau). Lecture :
 * <ul>
 * <li>de loin : le rocher en strates et terrasses, l'étoile des remparts à cinq bastions, le donjon et sa flèche ;</li>
 * <li>en approche : une rampe taillée dans la falaise fait trois quarts de tour avec parapet et lanternes, puis un pont
 * franchit le fossé jusqu'à la porte fortifiée ;</li>
 * <li>à l'intérieur : cour pavée (braseros, échoppes d'armurier, puits), donjon à tourelles, grande salle à piliers et
 * le Sceau du Crépuscule (entrée du raid) sous une arche d'obsidienne pleureuse.</li>
 * </ul>
 * Maçonnerie en assises régulières (bandeaux tous les quatre rangs), aucune texture de bruit sur les grands murs.
 */
public final class Citadel {
	private Citadel() {
	}

	public static final int RISE = 30;
	static final Block MAIN = Blocks.DEEPSLATE_BRICKS, BAND = Blocks.POLISHED_BLACKSTONE_BRICKS, TRIM = Blocks.POLISHED_DEEPSLATE,
			ROOF = Blocks.DEEPSLATE_TILE_STAIRS, ROOF_FILL = Blocks.DEEPSLATE_TILES;

	/** Position du Sceau (entrée du raid) pour une citadelle centrée en (x, gy, z) dont la porte regarde {@code gate}. */
	public static BlockPos seal(int x, int gy, int z, double gate) {
		Direction d = dir(gate);
		return new BlockPos(x - d.getStepX() * 8, gy + RISE + 1, z - d.getStepZ() * 8);
	}

	/** Construit la citadelle centrée en (x, z), sol de référence {@code gy}, porte tournée vers l'angle {@code gate}. */
	public static List<Runnable> steps(ServerLevel l, int x, int gy, int z, double gate) {
		List<Runnable> s = new ArrayList<>();
		for (int dx = -76; dx <= 76; dx += 8) {
			int a = dx;
			s.add(() -> rock(l, x, gy, z, a, Math.min(76, a + 7)));
		}
		s.add(() -> ramp(l, x, gy, z, gate));
		s.add(() -> moatAndCourt(l, x, gy, z, gate));
		s.add(() -> walls(l, x, gy, z, gate));
		for (int k = 0; k < 5; k++) {
			int kk = k;
			s.add(() -> bastion(l, x, gy, z, gate, kk));
		}
		s.add(() -> gatehouse(l, x, gy, z, gate));
		s.add(() -> keep(l, x, gy, z, gate));
		s.add(() -> keepRoof(l, x, gy, z));
		s.add(() -> hall(l, x, gy, z, gate));
		s.add(() -> courtyard(l, x, gy, z, gate));
		s.add(() -> upperFloor(l, x, gy, z, gate));
		return s;
	}

	// ------------------------------------------------------------------ outils

	private static void set(ServerLevel l, int x, int y, int z, BlockState st) {
		l.setBlock(new BlockPos(x, y, z), st, 2);
	}

	private static void set(ServerLevel l, int x, int y, int z, Block b) {
		set(l, x, y, z, b.defaultBlockState());
	}

	private static BlockState stair(Block b, Direction facing, boolean top) {
		return BuildKit.stair(b, facing, top);
	}

	static Direction dir(double a) {
		return BuildKit.out((int) Math.round(Math.cos(a) * 10), (int) Math.round(Math.sin(a) * 10));
	}

	/** Bord du plateau sommital (rayon selon l'angle). */
	static double edgeTop(double a) {
		return 46 + 3 * Math.sin(3 * a) + 2 * Math.sin(7 * a + 1);
	}

	/** Pied de la falaise. */
	static double edgeBase(double a) {
		return 66 + 4 * Math.sin(2 * a + 0.7) + 3 * Math.sin(5 * a);
	}

	/** Rayon du rempart en étoile : 24 au milieu des courtines, 34 à la pointe des bastions. */
	static double wallR(double a, double gate) {
		double seg = Math.PI * 2 / 5;
		double t = (((a - gate) % seg) + seg) % seg;
		return 24 + 10 * Math.min(t, seg - t) / (seg / 2);
	}

	/** Angle de la pointe du bastion k. */
	static double bastionAngle(double gate, int k) {
		return gate + Math.PI / 5 + k * Math.PI * 2 / 5;
	}

	// ------------------------------------------------------------------ rocher

	/**
	 * Profil de l'éperon : deux falaises verticales séparées par une corniche, puis un talus d'éboulis jusqu'au pied.
	 * Les ressauts sont décalés selon l'angle (arêtes et contreforts), pour un contour irrégulier vu de loin.
	 */
	static int rockHeight(double r, double a) {
		double et = edgeTop(a), eb = edgeBase(a) + 5 * Math.sin(a * 5 + 2) * Math.sin(a * 3);
		if (r <= et) return RISE;
		if (r > eb) return Integer.MIN_VALUE;
		double f = (r - et) / (eb - et);
		double sh = 0.05 * Math.sin(a * 11 + 0.4) + 0.035 * Math.sin(a * 23 + 1.7) + 0.02 * Math.sin(a * 41);
		double c1 = 0.07 + sh, c2 = 0.42 + sh * 1.4;
		double h;
		if (f < c1) h = RISE;
		else if (f < c2) h = RISE * (0.64 - (f - c1) * 0.18);
		else h = RISE * 0.30 * Math.pow(Math.max(0, 1 - (f - c2) / (1 - c2)), 1.25);
		return (int) Math.floor(h);
	}

	private static void rock(ServerLevel l, int cx, int gy, int cz, int x0, int x1) {
		int T = gy + RISE;
		for (int dx = x0; dx <= x1; dx++)
			for (int dz = -76; dz <= 76; dz++) {
				double r = Math.sqrt(dx * dx + dz * dz), a = Math.atan2(dz, dx);
				int rh = rockHeight(r, a);
				if (rh == Integer.MIN_VALUE) continue;
				int x = cx + dx, z = cz + dz;
				l.getChunk(x >> 4, z >> 4);
				int ground = l.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
				int top = Math.max(gy + rh, Math.min(ground, gy));
				for (int y = top + 1; y <= T + 70; y++) {
					BlockPos p = new BlockPos(x, y, z);
					if (!l.getBlockState(p).isAir()) l.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
				}
				// strates : roche grise dominante, bande d'andésite fine, base de deepslate ; ondulation lente des couches
				int off = (int) Math.round(2.5 * Math.sin(a * 2) + 1.5 * Math.sin(a * 7));
				for (int y = Math.min(ground, top) - 2; y <= top; y++) {
					int band = Math.floorMod(y + off - gy, 9);
					Block b = y < gy + 6 ? (band < 5 ? Blocks.DEEPSLATE : Blocks.COBBLED_DEEPSLATE)
							: band < 6 ? Blocks.STONE : band < 8 ? Blocks.ANDESITE : Blocks.COBBLESTONE;
					set(l, x, y, z, b);
				}
				if (rh == RISE) {
					set(l, x, top, z, r > edgeTop(a) - 3 ? Blocks.GRASS_BLOCK : Blocks.STONE);
					continue;
				}
				// dessus : herbe sur les corniches planes, éboulis sur le talus, roche nue au bord des falaises
				int out = rockHeight(r + 1.5, a);
				boolean lip = out != Integer.MIN_VALUE && rh - out >= 3;
				double n = BuildKit.noise(x / 3, 1, z / 3);
				Block topB = lip ? Blocks.STONE : rh >= RISE * 0.5 ? (n < 0.7 ? Blocks.GRASS_BLOCK : Blocks.MOSS_BLOCK)
						: (n < 0.45 ? Blocks.GRASS_BLOCK : n < 0.75 ? Blocks.COARSE_DIRT : Blocks.GRAVEL);
				set(l, x, top, z, topB);
				if (topB == Blocks.GRASS_BLOCK && n < 0.1) set(l, x, top + 1, z, Blocks.SHORT_GRASS);
			}
	}

	// ------------------------------------------------------------------ rampe

	private static void ramp(ServerLevel l, int cx, int gy, int cz, double gate) {
		int T = gy + RISE;
		double span = Math.PI * 1.5, a0 = gate - span;
		int n = 2400, lastLamp = -99;
		for (int i = 0; i <= n; i++) {
			double s = (double) i / n, a = a0 + span * s;
			double rc = (edgeBase(a) - 4) * (1 - s) + (edgeTop(a) - 1) * s;
			double y = gy + 1 + (RISE - 1) * s;
			int yi = (int) Math.floor(y);
			boolean half = y - yi >= 0.5 && s < 1;
			for (double w = -2.5; w <= 3.5; w += 0.5) {
				double rr = rc + w;
				int x = cx + (int) Math.round(Math.cos(a) * rr), z = cz + (int) Math.round(Math.sin(a) * rr);
				boolean parapet = w >= 3;
				// soutènement jusqu'au rocher
				for (int yy = yi - 1; yy >= gy - 6; yy--) {
					BlockPos p = new BlockPos(x, yy, z);
					BlockState cur = l.getBlockState(p);
					if (!cur.isAir() && !cur.canBeReplaced()) break;
					set(l, x, yy, z, yy % 4 == 0 ? BAND : MAIN);
				}
				if (parapet) {
					set(l, x, yi, z, MAIN);
					set(l, x, yi + 1, z, Blocks.POLISHED_BLACKSTONE_BRICK_WALL);
					for (int yy = yi + 2; yy <= yi + 5; yy++) set(l, x, yy, z, Blocks.AIR);
				} else {
					set(l, x, yi, z, Math.abs(w) < 0.6 ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.DEEPSLATE_TILES);
					set(l, x, yi + 1, z, half ? Interiors.prop(Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState(), "type", "bottom") : Blocks.AIR.defaultBlockState());
					for (int yy = yi + 2; yy <= yi + 5; yy++) set(l, x, yy, z, Blocks.AIR);
				}
			}
			// lanterne sur le parapet tous les ~10 blocs de chemin
			int lamp = (int) (s * span * 60 / 10);
			if (lamp != lastLamp && s > 0.02 && s < 0.98) {
				lastLamp = lamp;
				double rr = rc + 3.5;
				int x = cx + (int) Math.round(Math.cos(a) * rr), z = cz + (int) Math.round(Math.sin(a) * rr);
				set(l, x, yi + 1, z, Blocks.POLISHED_BLACKSTONE_BRICKS);
				set(l, x, yi + 2, z, Blocks.LANTERN);
			}
		}
		// pied de la rampe : deux bornes à braseros
		double a = a0, rc = edgeBase(a) - 4;
		for (int side : new int[]{-3, 4}) {
			int x = cx + (int) Math.round(Math.cos(a) * (rc + side)), z = cz + (int) Math.round(Math.sin(a) * (rc + side));
			int y = gy + 1;
			for (int yy = y; yy <= y + 2; yy++) set(l, x, yy, z, yy == y + 2 ? Blocks.CHISELED_POLISHED_BLACKSTONE : MAIN);
			set(l, x, y + 3, z, Blocks.SOUL_CAMPFIRE);
		}
	}

	// ------------------------------------------------------------------ fossé, glacis, pont

	private static void moatAndCourt(ServerLevel l, int cx, int gy, int cz, double gate) {
		int T = gy + RISE;
		for (int dx = -50; dx <= 50; dx++)
			for (int dz = -50; dz <= 50; dz++) {
				double r = Math.sqrt(dx * dx + dz * dz), a = Math.atan2(dz, dx);
				if (r > edgeTop(a) - 1) continue;
				double rel = r - wallR(a, gate);
				int x = cx + dx, z = cz + dz;
				if (rel > 3.5 && rel < 8.5 && r < edgeTop(a) - 3) {
					// fossé sec de 6 blocs, fond de gravier et de mousse
					int depth = rel < 4.5 || rel > 7.5 ? 4 : 6;
					for (int y = T - depth + 1; y <= T + 1; y++) set(l, x, y, z, Blocks.AIR);
					set(l, x, T - depth, z, BuildKit.noise(x / 2, 3, z / 2) < 0.6 ? Blocks.GRAVEL : Blocks.MOSS_BLOCK);
					if (depth == 4) for (int y = T - 3; y <= T - 1; y++) set(l, x, y - 1, z, MAIN);
				} else if (rel < 0) {
					// cour : pavé en anneaux concentriques autour du donjon
					int ring = (int) (r / 3);
					set(l, x, T, z, ring % 3 == 0 ? Blocks.DEEPSLATE_TILES : Blocks.POLISHED_BLACKSTONE_BRICKS);
				} else if (rel >= 8.5) set(l, x, T, z, Blocks.GRASS_BLOCK);
			}
		// pont vers la porte (du bord du plateau jusqu'au rempart)
		Direction d = dir(gate);
		int px = -d.getStepZ(), pz = d.getStepX();
		for (int r = 20; r <= (int) edgeTop(gate) + 1; r++)
			for (int w = -3; w <= 3; w++) {
				int x = cx + d.getStepX() * r + px * w, z = cz + d.getStepZ() * r + pz * w;
				boolean side = Math.abs(w) == 3;
				set(l, x, T, z, side ? MAIN : (w == 0 ? BAND : Blocks.DEEPSLATE_TILES));
				for (int y = T - 6; y < T; y++)
					if (l.getBlockState(new BlockPos(x, y, z)).isAir()) set(l, x, y, z, (r % 5 == 0 || y > T - 2) ? MAIN : Blocks.AIR);
				set(l, x, T + 1, z, side && r > 27 ? Blocks.POLISHED_BLACKSTONE_BRICK_WALL : Blocks.AIR);
				if (side && r > 27 && r % 4 == 0) set(l, x, T + 2, z, Blocks.SOUL_LANTERN);
			}
	}

	// ------------------------------------------------------------------ remparts

	private static void walls(ServerLevel l, int cx, int gy, int cz, double gate) {
		int T = gy + RISE, H = 11;
		for (int dx = -40; dx <= 40; dx++)
			for (int dz = -40; dz <= 40; dz++) {
				double r = Math.sqrt(dx * dx + dz * dz), a = Math.atan2(dz, dx);
				double rel = r - wallR(a, gate);
				if (rel < 0 || rel >= 3.5) continue;
				int x = cx + dx, z = cz + dz;
				boolean outer = rel >= 2.5;
				for (int h = -3; h <= H; h++) {
					Block b;
					if (h == H) {
						// merlons sur le bord extérieur, chemin de ronde dallé à l'intérieur
						if (!outer) continue;
						b = Math.floorMod((int) Math.round(a * wallR(a, gate)), 3) == 0 ? Blocks.AIR : BAND;
					} else if (h == H - 1) b = outer ? MAIN : Blocks.POLISHED_DEEPSLATE;
					else b = h % 4 == 0 ? BAND : (h == 1 && outer ? TRIM : MAIN);
					set(l, x, T + h, z, b);
				}
				// talus : escaliers en pied de mur, côté fossé
				if (outer && rel >= 3) set(l, x, T + 1, z, stair(Blocks.DEEPSLATE_BRICK_STAIRS, BuildKit.out(dx, dz).getOpposite(), false));
			}
		// lanternes le long du chemin de ronde, côté cour
		for (int k = 0; k < 80; k++) {
			double a = k * Math.PI * 2 / 80;
			double r = wallR(a, gate) - 0.5;
			int x = cx + (int) Math.round(Math.cos(a) * r), z = cz + (int) Math.round(Math.sin(a) * r);
			if (k % 4 == 0) set(l, x, T + 7, z, Interiors.prop(Blocks.SOUL_LANTERN.defaultBlockState(), "hanging", "false"));
		}
	}

	private static void bastion(ServerLevel l, int cx, int gy, int cz, double gate, int k) {
		int T = gy + RISE;
		double a = bastionAngle(gate, k);
		int bx = cx + (int) Math.round(Math.cos(a) * 34), bz = cz + (int) Math.round(Math.sin(a) * 34);
		int R = 5, H = 19;
		tower(l, bx, T - 3, bz, R, H + 3, true);
		// brasero sur la plateforme sous la flèche
		set(l, bx, T + H + 1, bz, Blocks.SOUL_CAMPFIRE);
	}

	/** Tour ronde à assises régulières, meurtrières éclairées, mâchicoulis et flèche d'ardoise. */
	private static void tower(ServerLevel l, int tx, int y0, int tz, int R, int H, boolean spire) {
		for (int dx = -R - 1; dx <= R + 1; dx++)
			for (int dz = -R - 1; dz <= R + 1; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d > R + 0.5) continue;
				boolean shell = d > R - 0.9;
				for (int h = 0; h <= H; h++) {
					BlockState st;
					if (!shell) st = (h == H || h % 8 == 0 ? Blocks.POLISHED_DEEPSLATE : Blocks.AIR).defaultBlockState();
					else {
						boolean slit = h % 8 >= 4 && h % 8 <= 5 && (dx == 0 || dz == 0) && h > 3 && h < H - 2;
						st = slit ? Blocks.AIR.defaultBlockState() : (h % 4 == 0 ? BAND : MAIN).defaultBlockState();
					}
					set(l, tx + dx, y0 + h, tz + dz, st);
				}
				if (shell) {
					set(l, tx + dx, y0 + H + 1, tz + dz, stair(Blocks.DEEPSLATE_BRICK_STAIRS, BuildKit.out(dx, dz).getOpposite(), true));
					set(l, tx + dx, y0 + H + 2, tz + dz, Math.floorMod(dx * 3 + dz * 5, 2) == 0 ? BAND : Blocks.AIR);
				}
			}
		// lumière dans les meurtrières
		for (int h = 4; h < H - 2; h += 8) set(l, tx, y0 + h, tz, Blocks.SOUL_LANTERN);
		if (!spire) return;
		for (int s = 0; s <= (R + 1) * 2; s++) {
			double rad = R + 1.4 - s * 0.5;
			if (rad < 0.3) break;
			int RR = (int) Math.ceil(rad) + 1;
			for (int dx = -RR; dx <= RR; dx++)
				for (int dz = -RR; dz <= RR; dz++) {
					double d = Math.sqrt(dx * dx + dz * dz);
					if (d > rad || d < rad - 1.2) continue;
					set(l, tx + dx, y0 + H + 3 + s, tz + dz, stair(ROOF, BuildKit.out(dx, dz).getOpposite(), false));
				}
		}
		int peak = y0 + H + 4 + (R + 1) * 2;
		set(l, tx, peak, tz, Blocks.GOLD_BLOCK);
		set(l, tx, peak + 1, tz, Blocks.END_ROD);
	}

	private static void gatehouse(ServerLevel l, int cx, int gy, int cz, double gate) {
		int T = gy + RISE;
		Direction d = dir(gate);
		int px = -d.getStepZ(), pz = d.getStepX(), R0 = 24;
		// deux tours de porte
		for (int side : new int[]{-1, 1}) {
			int tx = cx + d.getStepX() * (R0 + 2) + px * side * 6, tz = cz + d.getStepZ() * (R0 + 2) + pz * side * 6;
			tower(l, tx, T - 3, tz, 3, 19, true);
		}
		// passage voûté à travers le rempart : 5 de large, 7 de haut, herse levée et bannières
		for (int r = R0 - 3; r <= R0 + 5; r++)
			for (int w = -2; w <= 2; w++)
				for (int h = 1; h <= 7; h++) {
					int x = cx + d.getStepX() * r + px * w, z = cz + d.getStepZ() * r + pz * w;
					set(l, x, T + h, z, h == 7 && Math.abs(w) == 2 ? BAND : Blocks.AIR);
					if (h == 1) set(l, x, T, z, Math.abs(w) == 0 ? BAND : Blocks.DEEPSLATE_TILES);
				}
		for (int w = -2; w <= 2; w++)
			for (int h = 6; h <= 7; h++) {
				int x = cx + d.getStepX() * (R0 + 2) + px * w, z = cz + d.getStepZ() * (R0 + 2) + pz * w;
				set(l, x, T + h, z, Blocks.IRON_BARS);
			}
		// au-dessus de la porte : écusson et deux lanternes d'âme
		int fx = cx + d.getStepX() * (R0 + 4), fz = cz + d.getStepZ() * (R0 + 4);
		set(l, fx, T + 9, fz, Blocks.CHISELED_POLISHED_BLACKSTONE);
		set(l, fx, T + 10, fz, Blocks.GILDED_BLACKSTONE);
		for (int side : new int[]{-3, 3}) {
			int x = fx + px * side, z = fz + pz * side;
			set(l, x, T + 9, z, Blocks.SOUL_LANTERN);
		}
	}

	private static Direction fromStep(int x, int z) {
		return BuildKit.out(x, z);
	}

	// ------------------------------------------------------------------ donjon

	static final int KH = 11, KWALL = 28;

	private static boolean inKeep(int dx, int dz) {
		return Math.abs(dx) <= KH && Math.abs(dz) <= KH && Math.abs(dx) + Math.abs(dz) <= 2 * KH - 4;
	}

	private static void keep(ServerLevel l, int cx, int gy, int cz, double gate) {
		int T = gy + RISE;
		Direction d = dir(gate);
		// socle de deux marches
		for (int dx = -KH - 3; dx <= KH + 3; dx++)
			for (int dz = -KH - 3; dz <= KH + 3; dz++) {
				int m = Math.max(Math.abs(dx), Math.abs(dz));
				if (m > KH + 2) continue;
				set(l, cx + dx, T, cz + dz, BAND);
				if (m <= KH + 1) set(l, cx + dx, T + 1, cz + dz, m == KH + 1 ? Blocks.POLISHED_DEEPSLATE_SLAB.defaultBlockState() : TRIM.defaultBlockState());
			}
		int F = T + 1;
		for (int dx = -KH; dx <= KH; dx++)
			for (int dz = -KH; dz <= KH; dz++) {
				if (!inKeep(dx, dz)) continue;
				boolean shell = !inKeep(dx + 1, dz) || !inKeep(dx - 1, dz) || !inKeep(dx, dz + 1) || !inKeep(dx, dz - 1);
				boolean shell2 = shell || !inKeep(dx + 2, dz) || !inKeep(dx - 2, dz) || !inKeep(dx, dz + 2) || !inKeep(dx, dz - 2);
				int x = cx + dx, z = cz + dz;
				for (int h = 1; h <= KWALL; h++) {
					BlockState st;
					if (shell2) {
						// fenêtres hautes à vitraux sur les grandes faces (deux niveaux), contreforts aux arêtes
						int along = Math.abs(dx) >= Math.abs(dz) ? dz : dx;
						boolean face = Math.abs(along) <= 7 && (Math.abs(dx) == KH || Math.abs(dz) == KH || !shell);
						boolean win = face && Math.floorMod(along, 4) == 2 && ((h >= 4 && h <= 10) || (h >= 18 && h <= 23));
						if (win) st = shell ? Blocks.GLASS_PANE.defaultBlockState() : Blocks.AIR.defaultBlockState();
						else st = (h % 4 == 0 ? BAND : h == KWALL ? TRIM : MAIN).defaultBlockState();
					} else st = (h == 14 ? Blocks.DARK_OAK_PLANKS : Blocks.AIR).defaultBlockState();
					set(l, x, F + h - 1, z, st);
				}
				set(l, x, F - 1, z, shell2 ? MAIN : (Math.floorMod(dx + dz, 2) == 0 ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.DEEPSLATE_TILES));
			}
		// tourelles d'angle sur les chanfreins
		for (int sx : new int[]{-1, 1})
			for (int sz : new int[]{-1, 1}) tower(l, cx + sx * (KH - 2), F - 1, cz + sz * (KH - 2), 3, KWALL + 9, true);
		// porte d'honneur 3 × 6 avec escalier, face à l'entrée de la citadelle
		int px = -d.getStepZ(), pz = d.getStepX();
		for (int w = -1; w <= 1; w++)
			for (int h = 0; h <= 5; h++)
				for (int t = 0; t <= 1; t++) set(l, cx + d.getStepX() * (KH - t) + px * w, F + h, cz + d.getStepZ() * (KH - t) + pz * w, Blocks.AIR);
		for (int w = -2; w <= 2; w++) {
			set(l, cx + d.getStepX() * KH + px * w, F + 6, cz + d.getStepZ() * KH + pz * w, Blocks.CHISELED_POLISHED_BLACKSTONE);
			set(l, cx + d.getStepX() * (KH + 2) + px * w, T + 1, cz + d.getStepZ() * (KH + 2) + pz * w, stair(Blocks.POLISHED_DEEPSLATE_STAIRS, d.getOpposite(), false));
		}
		for (int side : new int[]{-3, 3}) {
			int x = cx + d.getStepX() * (KH + 1) + px * side, z = cz + d.getStepZ() * (KH + 1) + pz * side;
			for (int h = 0; h <= 3; h++) set(l, x, F + h, z, h == 3 ? Blocks.SOUL_LANTERN : Blocks.POLISHED_BLACKSTONE_WALL);
		}
	}

	private static void keepRoof(ServerLevel l, int cx, int gy, int cz) {
		int top = gy + RISE + 1 + KWALL;
		// créneaux sur le pourtour, toit en pyramide en retrait
		for (int dx = -KH; dx <= KH; dx++)
			for (int dz = -KH; dz <= KH; dz++) {
				if (!inKeep(dx, dz)) continue;
				boolean shell = !inKeep(dx + 1, dz) || !inKeep(dx - 1, dz) || !inKeep(dx, dz + 1) || !inKeep(dx, dz - 1);
				set(l, cx + dx, top - 1, cz + dz, shell ? TRIM : Blocks.POLISHED_DEEPSLATE);
				if (shell && Math.floorMod(dx + dz, 2) == 0) set(l, cx + dx, top, cz + dz, BAND);
			}
		BuildKit.pyramidRoof((x, y, z, st) -> set(l, x, y, z, st), cx, top, cz, 7, ROOF, ROOF_FILL);
		// grande flèche centrale
		int y0 = top + 6;
		for (int h = 0; h < 14; h++)
			for (int dx = -2; dx <= 2; dx++)
				for (int dz = -2; dz <= 2; dz++) {
					boolean edge = Math.abs(dx) == 2 || Math.abs(dz) == 2;
					if (!edge) continue;
					boolean corner = Math.abs(dx) == 2 && Math.abs(dz) == 2;
					boolean win = !corner && h >= 6 && h <= 10 && (dx == 0 || dz == 0);
					set(l, cx + dx, y0 + h, cz + dz, win ? Blocks.TINTED_GLASS : corner ? TRIM : (h % 4 == 0 ? BAND : MAIN));
				}
		set(l, cx, y0 + 8, cz, Blocks.SHROOMLIGHT);
		for (int s = 0; s <= 8; s++) {
			double rad = 3.4 - s * 0.4;
			if (rad < 0.3) break;
			for (int dx = -4; dx <= 4; dx++)
				for (int dz = -4; dz <= 4; dz++) {
					double dd = Math.sqrt(dx * dx + dz * dz);
					if (dd > rad || dd < rad - 1.2) continue;
					set(l, cx + dx, y0 + 14 + s, cz + dz, stair(ROOF, BuildKit.out(dx, dz).getOpposite(), false));
				}
		}
		int peak = y0 + 23;
		set(l, cx, peak, cz, Blocks.GOLD_BLOCK);
		set(l, cx, peak + 1, cz, Blocks.GOLD_BLOCK);
		set(l, cx, peak + 2, cz, Blocks.END_ROD);
	}

	/** Grande salle : piliers, lustres, tapis, et le Sceau du Crépuscule sous une arche d'obsidienne pleureuse. */
	private static void hall(ServerLevel l, int cx, int gy, int cz, double gate) {
		int F = gy + RISE + 1;
		Direction d = dir(gate);
		int px = -d.getStepZ(), pz = d.getStepX();
		for (int sx : new int[]{-5, 5})
			for (int sz : new int[]{-5, 5})
				for (int h = 0; h < 13; h++) {
					Block b = h == 0 || h == 12 ? Blocks.CHISELED_POLISHED_BLACKSTONE : Blocks.POLISHED_BASALT;
					set(l, cx + sx, F + h, cz + sz, b);
				}
		// tapis de la porte au sceau
		for (int t = -7; t <= KH - 1; t++)
			for (int w = -1; w <= 1; w++)
				set(l, cx + d.getStepX() * t + px * w, F - 1, cz + d.getStepZ() * t + pz * w, w == 0 ? Blocks.PURPUR_BLOCK : Blocks.POLISHED_BLACKSTONE);
		// lustres
		for (int sx : new int[]{-3, 3})
			for (int sz : new int[]{-3, 3}) {
				for (int h = 9; h <= 12; h++) set(l, cx + sx, F + h, cz + sz, Blocks.IRON_CHAIN);
				set(l, cx + sx, F + 8, cz + sz, Interiors.prop(Blocks.SOUL_LANTERN.defaultBlockState(), "hanging", "true"));
			}
		// arche et sceau au fond
		int bx = cx - d.getStepX() * 8, bz = cz - d.getStepZ() * 8;
		for (int w = -3; w <= 3; w++)
			for (int h = 0; h <= 8; h++) {
				boolean frame = Math.abs(w) == 3 || h == 8;
				int x = bx - d.getStepX() + px * w, z = bz - d.getStepZ() + pz * w;
				set(l, x, F + h, z, frame ? Blocks.CRYING_OBSIDIAN : (h >= 1 && h <= 7 && Math.abs(w) <= 2 ? Blocks.TINTED_GLASS : Blocks.OBSIDIAN));
			}
		set(l, bx, F, bz, Blocks.REINFORCED_DEEPSLATE);
		for (int side : new int[]{-2, 2}) {
			set(l, bx + px * side, F, bz + pz * side, Blocks.POLISHED_BLACKSTONE);
			set(l, bx + px * side, F + 1, bz + pz * side, Interiors.prop(Interiors.prop(Blocks.CANDLE.defaultBlockState(), "candles", "3"), "lit", "true"));
		}
		set(l, bx - d.getStepX(), F + 3, bz - d.getStepZ(), Blocks.CRYING_OBSIDIAN);
		set(l, bx, F + 9, bz, Interiors.prop(Blocks.SOUL_LANTERN.defaultBlockState(), "hanging", "true"));
		// trésor de la grande salle : deux coffres III dans les angles du fond, un coffre IV au pied de l'arche
		var rnd = net.minecraft.util.RandomSource.create(cx * 31L + cz);
		for (int side : new int[]{-7, 7})
			Caves.lootChest(l, new BlockPos(cx - d.getStepX() * 7 + px * side, F, cz - d.getStepZ() * 7 + pz * side), 3, d, rnd);
		Caves.lootChest(l, new BlockPos(bx + px * 4, F, bz + pz * 4), 4, d, rnd);
		for (int h = 10; h <= 13; h++) set(l, bx, F + h, bz, Blocks.IRON_CHAIN);
	}

	private static void courtyard(ServerLevel l, int cx, int gy, int cz, double gate) {
		int T = gy + RISE, y = T + 1;
		Direction d = dir(gate);
		int px = -d.getStepZ(), pz = d.getStepX();
		// braseros sur l'anneau de 18, hors de l'axe de la porte
		for (int k = 0; k < 10; k++) {
			double a = gate + Math.PI / 10 + k * Math.PI / 5;
			int x = cx + (int) Math.round(Math.cos(a) * 18), z = cz + (int) Math.round(Math.sin(a) * 18);
			if (k % 2 == 0) {
				set(l, x, y, z, Blocks.CHISELED_POLISHED_BLACKSTONE);
				set(l, x, y + 1, z, Blocks.SOUL_CAMPFIRE);
			} else Village.lamp(l, x, y, z);
		}
		// échoppes d'armurier et puits de part et d'autre de l'allée
		for (int side : new int[]{-1, 1}) {
			int x = cx + d.getStepX() * 17 + px * side * 7, z = cz + d.getStepZ() * 17 + pz * side * 7;
			Village.stall(l, x, y, z, side < 0 ? fromStep(px, pz) : fromStep(-px, -pz), x * 31L + z);
		}
		int wx = cx - d.getStepX() * 17 + px * 9, wz = cz - d.getStepZ() * 17 + pz * 9;
		Village.well(l, wx, y, wz);
		// coffres II de l'armurerie, près des échoppes
		var rnd = net.minecraft.util.RandomSource.create(cx * 17L + cz);
		for (int side : new int[]{-1, 1})
			Caves.lootChest(l, new BlockPos(cx + d.getStepX() * 14 + px * side * 10, y, cz + d.getStepZ() * 14 + pz * side * 10), 2, d.getOpposite(), rnd);
		// mannequins d'entraînement (pieux et citrouilles sculptées)
		for (int i = 0; i < 3; i++) {
			int x = cx - d.getStepX() * 17 - px * (7 + i * 2), z = cz - d.getStepZ() * 17 - pz * (7 + i * 2);
			set(l, x, y, z, Blocks.SPRUCE_FENCE);
			set(l, x, y + 1, z, Blocks.HAY_BLOCK);
			set(l, x, y + 2, z, Interiors.prop(Blocks.CARVED_PUMPKIN.defaultBlockState(), "facing", d.getSerializedName()));
		}
	}

	/** Chemin de terre battue (5 de large, bordures de gravier, lanternes tous les 16 blocs) le long d'une ligne brisée. */
	public static void road(ServerLevel l, int[][] pts) {
		int n = 0;
		for (int k = 0; k + 1 < pts.length; k++) {
			int x0 = pts[k][0], z0 = pts[k][1], x1 = pts[k + 1][0], z1 = pts[k + 1][1];
			int len = (int) Math.ceil(Math.hypot(x1 - x0, z1 - z0));
			double ux = (x1 - x0) / (double) len, uz = (z1 - z0) / (double) len;
			for (int i = 0; i <= len; i++, n++) {
				double fx = x0 + ux * i, fz = z0 + uz * i;
				for (int w = -2; w <= 2; w++) {
					int x = (int) Math.round(fx - uz * w), z = (int) Math.round(fz + ux * w);
					l.getChunk(x >> 4, z >> 4);
					int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
					BlockState top = l.getBlockState(new BlockPos(x, y, z));
					if (top.is(Blocks.WATER) || top.is(Blocks.DIRT_PATH) || top.is(Blocks.GRAVEL)) continue;
					set(l, x, y, z, Math.abs(w) == 2 ? Blocks.GRAVEL : (BuildKit.noise(x, 5, z) < 0.15 ? Blocks.COARSE_DIRT : Blocks.DIRT_PATH));
					for (int yy = y + 1; yy <= y + 3; yy++) {
						BlockPos q = new BlockPos(x, yy, z);
						if (!l.getBlockState(q).isAir() && l.getBlockState(q).canBeReplaced()) l.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
					}
				}
				if (n % 16 == 8) {
					int x = (int) Math.round(fx - uz * 3), z = (int) Math.round(fz + ux * 3);
					int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
					Village.lamp(l, x, y, z);
				}
			}
		}
	}

	/**
	 * Escalier en colimaçon (près de la porte, côté gauche) vers l'étage du donjon : salle du trône à estrade, braseros,
	 * rayonnages, lustres, et un coffre III derrière le trône.
	 */
	private static void upperFloor(ServerLevel l, int cx, int gy, int cz, double gate) {
		int F = gy + RISE + 1, U = F + 14;
		Direction d = dir(gate);
		int px = -d.getStepZ(), pz = d.getStepX();
		int sx = cx + d.getStepX() * 7 - px * 3, sz = cz + d.getStepZ() * 7 - pz * 3;
		int[][] ring = {{-1, -1}, {0, -1}, {1, -1}, {1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}};
		for (int h = 0; h <= 15; h++) set(l, sx, F + h - 1, sz, Blocks.POLISHED_BASALT);
		for (int i = 0; i <= 13; i++) {
			int[] c = ring[i % 8], n = ring[(i + 1) % 8];
			int x = sx + c[0], z = sz + c[1], y = F + i;
			Direction face = BuildKit.out(n[0] - c[0], n[1] - c[1]);
			set(l, x, y, z, i == 13 ? Blocks.DARK_OAK_PLANKS.defaultBlockState() : stair(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, face, false));
			for (int k = 1; k <= 3; k++) if (y + k < U) set(l, x, y + k, z, Blocks.AIR);
			// dessous plein jusqu'à la marche précédente (pas de vide sous l'escalier)
			if (i > 0) set(l, x, y - 1, z, Blocks.POLISHED_BLACKSTONE_BRICKS);
		}
		// rambarde autour de la trémie
		for (int dx = -2; dx <= 2; dx++)
			for (int dz = -2; dz <= 2; dz++)
				if (Math.max(Math.abs(dx), Math.abs(dz)) == 2 && !(dx == -1 && dz == -2) && !(dx == -2 && dz == -1))
					set(l, sx + dx, U, sz + dz, Blocks.DARK_OAK_FENCE);
		// salle du trône : chemin pourpre, estrade de deux marches, trône, braseros
		for (int t = -6; t <= 6; t++)
			for (int w = -1; w <= 1; w++) set(l, cx + d.getStepX() * t + px * w, U - 1, cz + d.getStepZ() * t + pz * w, w == 0 ? Blocks.PURPUR_BLOCK : Blocks.POLISHED_BLACKSTONE);
		int tx = cx - d.getStepX() * 7, tz = cz - d.getStepZ() * 7;
		for (int w = -3; w <= 3; w++) {
			set(l, tx + d.getStepX() + px * w, U, tz + d.getStepZ() + pz * w, stair(Blocks.POLISHED_DEEPSLATE_STAIRS, d.getOpposite(), false));
			for (int b = 0; b <= 1; b++) set(l, tx - d.getStepX() * b + px * w, U, tz - d.getStepZ() * b + pz * w, Blocks.POLISHED_DEEPSLATE);
		}
		set(l, tx, U + 1, tz, stair(Blocks.POLISHED_BLACKSTONE_STAIRS, d, false));
		for (int h = 1; h <= 4; h++) set(l, tx - d.getStepX(), U + h, tz - d.getStepZ(), h == 4 ? Blocks.GILDED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS);
		for (int side : new int[]{-1, 1}) {
			set(l, tx + px * side, U + 1, tz + pz * side, stair(Blocks.POLISHED_BLACKSTONE_STAIRS, side < 0 ? fromStep(px, pz) : fromStep(-px, -pz), false));
			int bx = tx + d.getStepX() * 2 + px * side * 4, bz = tz + d.getStepZ() * 2 + pz * side * 4;
			set(l, bx, U, bz, Blocks.CHISELED_POLISHED_BLACKSTONE);
			set(l, bx, U + 1, bz, Blocks.SOUL_CAMPFIRE);
			// rayonnages le long des murs latéraux
			for (int t = -4; t <= 4; t += 2)
				for (int h = 0; h <= 2; h++) {
					int wx = cx + d.getStepX() * t + px * side * 8, wz = cz + d.getStepZ() * t + pz * side * 8;
					set(l, wx, U + h, wz, h == 2 ? Blocks.DARK_OAK_SLAB : Blocks.BOOKSHELF);
				}
		}
		for (int sxx : new int[]{-4, 4})
			for (int szz : new int[]{-4, 4}) {
				for (int h = 7; h <= 12; h++) set(l, cx + sxx, U + h, cz + szz, Blocks.IRON_CHAIN);
				set(l, cx + sxx, U + 6, cz + szz, Interiors.prop(Blocks.LANTERN.defaultBlockState(), "hanging", "true"));
			}
		Caves.lootChest(l, new BlockPos(tx - d.getStepX() * 2 + px * 2, U, tz - d.getStepZ() * 2 + pz * 2), 3, d, net.minecraft.util.RandomSource.create(cx + cz));
	}
}
