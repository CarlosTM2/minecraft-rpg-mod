package com.carlostm2.rpgmod.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Temple des Éléments : monument phare de la région (≈ 76 × 76 blocs, dôme à 46 blocs). Lecture de loin d'abord
 * (silhouette : dôme + quatre flèches), puis de près (colonnade, corniches, ombres), puis à l'intérieur (sept piliers
 * d'élément autour d'un cristal flottant, lumière zénithale par l'oculus).
 * <ul>
 * <li>parvis circulaire à quatre gradins (rayon 36), dallage en rosace, escaliers monumentaux sur les quatre axes ;</li>
 * <li>rotonde (rayon 13, 16 de haut) en calcite et quartz, entourée d'une colonnade de 20 colonnes (rayon 17) à base
 * et chapiteau, entablement avec frise dorée ;</li>
 * <li>tambour à fenêtres puis dôme en écailles d'ardoise à nervures dorées, oculus, lanternon ;</li>
 * <li>quatre tours élémentaires sur les diagonales (feu, eau, vent, terre), chacune avec sa matière et sa lumière ;</li>
 * <li>à l'intérieur : sol en rosace, sept piliers d'élément, cristal d'améthyste au-dessus d'un autel.</li>
 * </ul>
 */
public final class Temple {
	private Temple() {
	}

	static final int PLINTH = 36, DRUM = 13, COLONNADE = 17, WALL_H = 16;

	/** Construit le temple centré en (x, z), le dessus du parvis à {@code y}. Une étape par appel de {@code step}. */
	public static java.util.List<Runnable> steps(ServerLevel l, int x, int y, int z) {
		java.util.List<Runnable> s = new java.util.ArrayList<>();
		s.add(() -> plinth(l, x, y, z));
		s.add(() -> stairs(l, x, y, z));
		s.add(() -> rotunda(l, x, y, z));
		s.add(() -> colonnade(l, x, y, z));
		s.add(() -> dome(l, x, y, z));
		for (int k = 0; k < 4; k++) {
			int kk = k;
			s.add(() -> tower(l, x, y, z, kk));
		}
		s.add(() -> interior(l, x, y, z));
		return s;
	}

	private static void set(ServerLevel l, int x, int y, int z, BlockState st) {
		l.setBlock(new BlockPos(x, y, z), st, 2);
	}

	private static void set(ServerLevel l, int x, int y, int z, Block b) {
		set(l, x, y, z, b.defaultBlockState());
	}

	private static BlockState stair(Block b, Direction facing, boolean top) {
		return Interiors.prop(Interiors.prop(b.defaultBlockState(), "facing", facing.getSerializedName()), "half", top ? "top" : "bottom");
	}

	/** Direction de la marche d'un anneau : elle monte vers le centre. */
	private static Direction inward(int dx, int dz) {
		return Math.abs(dx) >= Math.abs(dz) ? (dx > 0 ? Direction.WEST : Direction.EAST) : (dz > 0 ? Direction.NORTH : Direction.SOUTH);
	}

	// ------------------------------------------------------------------ parvis

	private static void plinth(ServerLevel l, int cx, int y, int cz) {
		for (int dx = -PLINTH - 4; dx <= PLINTH + 4; dx++)
			for (int dz = -PLINTH - 4; dz <= PLINTH + 4; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				int x = cx + dx, z = cz + dz;
				// dégager au-dessus
				for (int yy = y - 3; yy <= y + 50; yy++) {
					BlockPos p = new BlockPos(x, yy, z);
					if (!l.getBlockState(p).isAir()) l.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
				}
				if (d > PLINTH + 4.5) continue;
				// gradins : quatre anneaux de 1 bloc, le parvis au sommet
				int step = d <= PLINTH ? 0 : (int) Math.ceil(d - PLINTH);
				int top = y - step;
				// Fondations jusqu'au sol solide (à travers feuillage et eau), plus aucun vide sous les gradins.
				for (int yy = Math.max(y - 60, Terrain.ground(l, x, z) + 1); yy < top; yy++) {
					BlockPos p = new BlockPos(x, yy, z);
					BlockState cur = l.getBlockState(p);
					if (Terrain.fillable(cur) || yy >= top - 3) l.setBlock(p, Blocks.STONE_BRICKS.defaultBlockState(), 2);
				}
				if (step > 0) {
					set(l, x, top, z, stair(Blocks.POLISHED_DIORITE_STAIRS, inward(dx, dz), false));
					set(l, x, top - 1, z, Blocks.POLISHED_DIORITE);
					continue;
				}
				// dallage en rosace : anneaux et rayons
				double a = Math.atan2(dz, dx);
				int ray = (int) Math.floor((a + Math.PI) / (Math.PI / 8));
				boolean ring = Math.abs(d - 30) < 0.8 || Math.abs(d - 22) < 0.8;
				boolean spoke = d > 18 && Math.abs(Math.sin(a * 8)) < 0.06 * (30 / Math.max(6, d));
				Block f = ring ? Blocks.CHISELED_QUARTZ_BLOCK : spoke ? Blocks.QUARTZ_BRICKS
						: (ray + (int) (d / 4)) % 2 == 0 ? Blocks.POLISHED_DIORITE : Blocks.SMOOTH_STONE;
				if (d > 33) f = BuildKit.noise(x, 7, z) < 0.3 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS;
				set(l, x, y - 1, z, f);
			}
		// lampadaires du parvis sur l'anneau de 30, entre les escaliers
		for (int k = 0; k < 16; k++) {
			if (k % 4 == 0) continue;
			double a = k * Math.PI / 8;
			int x = cx + (int) Math.round(Math.cos(a) * 32), z = cz + (int) Math.round(Math.sin(a) * 32);
			set(l, x, y, z, Blocks.DIORITE_WALL);
			set(l, x, y + 1, z, Blocks.QUARTZ_PILLAR);
			set(l, x, y + 2, z, Blocks.QUARTZ_PILLAR);
			set(l, x, y + 3, z, Blocks.GOLD_BLOCK);
			set(l, x, y + 4, z, Blocks.LANTERN);
		}
	}

	/** Escaliers monumentaux sur les quatre axes, encadrés de socles à braseros. */
	private static void stairs(ServerLevel l, int cx, int y, int cz) {
		for (Direction d : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
			int sx = d.getStepX(), sz = d.getStepZ(), px = sz != 0 ? 1 : 0, pz = sx != 0 ? 1 : 0;
			for (int t = 0; t <= 8; t++) {
				int r = PLINTH - 2 + t;
				for (int w = -5; w <= 5; w++) {
					int x = cx + sx * r + px * w, z = cz + sz * r + pz * w;
					int top = y - Math.max(0, t - 1);
					boolean cheek = Math.abs(w) == 5;
					for (int yy = y - 14; yy < top; yy++) set(l, x, yy, z, Blocks.STONE_BRICKS);
					if (cheek) {
						set(l, x, top, z, Blocks.QUARTZ_BRICKS);
						set(l, x, top + 1, z, Interiors.prop(Blocks.QUARTZ_SLAB.defaultBlockState(), "type", "bottom"));
					} else set(l, x, top, z, t <= 1 ? Blocks.POLISHED_DIORITE.defaultBlockState() : stair(Blocks.QUARTZ_STAIRS, d.getOpposite(), false));
					for (int yy = top + (cheek ? 2 : 1); yy <= y + 4; yy++) set(l, x, yy, z, Blocks.AIR);
				}
			}
			// socles à braseros de part et d'autre du palier
			for (int side : new int[]{-1, 1}) {
				int x = cx + sx * (PLINTH - 3) + px * side * 7, z = cz + sz * (PLINTH - 3) + pz * side * 7;
				for (int yy = y; yy <= y + 2; yy++) set(l, x, yy, z, yy == y + 2 ? Blocks.CHISELED_QUARTZ_BLOCK : Blocks.QUARTZ_PILLAR);
				set(l, x, y + 3, z, Blocks.CAMPFIRE);
			}
		}
	}

	// ------------------------------------------------------------------ rotonde et colonnade

	private static void rotunda(ServerLevel l, int cx, int y, int cz) {
		for (int dx = -DRUM - 1; dx <= DRUM + 1; dx++)
			for (int dz = -DRUM - 1; dz <= DRUM + 1; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d > DRUM + 0.5) continue;
				boolean wall = d > DRUM - 1.2;
				int x = cx + dx, z = cz + dz;
				double a = Math.atan2(dz, dx);
				for (int yy = y; yy < y + WALL_H; yy++) {
					if (!wall) continue;
					int h = yy - y;
					// portes sur les axes, hautes fenêtres entre elles
					boolean axis = Math.abs(dx) <= 2 || Math.abs(dz) <= 2;
					boolean door = axis && h <= 6 && (Math.abs(dx) <= 1 || Math.abs(dz) <= 1);
					boolean window = !axis && h >= 4 && h <= 11 && Math.abs(Math.sin(a * 6)) < 0.18;
					BlockState st = door ? Blocks.AIR.defaultBlockState() : window ? Blocks.GLASS_PANE.defaultBlockState()
							: (h == 0 ? Blocks.POLISHED_DIORITE : h == 3 || h == 12 ? Blocks.QUARTZ_BRICKS : Blocks.CALCITE).defaultBlockState();
					set(l, x, yy, z, st);
					// arc au-dessus des portes
					if (axis && (Math.abs(dx) <= 2 || Math.abs(dz) <= 2) && h == 7) set(l, x, yy, z, Blocks.CHISELED_QUARTZ_BLOCK);
				}
			}
	}

	private static void colonnade(ServerLevel l, int cx, int y, int cz) {
		int H = WALL_H - 2;
		for (int k = 0; k < 20; k++) {
			double a = (k + 0.5) * Math.PI * 2 / 20;
			int x = cx + (int) Math.round(Math.cos(a) * COLONNADE), z = cz + (int) Math.round(Math.sin(a) * COLONNADE);
			// base, fût, chapiteau
			set(l, x, y, z, Blocks.CHISELED_QUARTZ_BLOCK);
			for (int yy = y + 1; yy < y + H; yy++) set(l, x, yy, z, Blocks.QUARTZ_PILLAR);
			set(l, x, y + H, z, Blocks.CHISELED_QUARTZ_BLOCK);
			for (Direction d : Direction.Plane.HORIZONTAL) {
				set(l, x + d.getStepX(), y, z + d.getStepZ(), stair(Blocks.QUARTZ_STAIRS, d.getOpposite(), false));
				set(l, x + d.getStepX(), y + H - 1, z + d.getStepZ(), stair(Blocks.QUARTZ_STAIRS, d.getOpposite(), true));
			}
		}
		// entablement : anneau plein entre colonnade et rotonde, frise dorée, corniche en débord
		for (int dx = -COLONNADE - 2; dx <= COLONNADE + 2; dx++)
			for (int dz = -COLONNADE - 2; dz <= COLONNADE + 2; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				int x = cx + dx, z = cz + dz;
				if (d > DRUM - 0.5 && d <= COLONNADE + 1.4) {
					set(l, x, y + H + 1, z, Blocks.SMOOTH_QUARTZ);
					set(l, x, y + H + 2, z, d > COLONNADE + 0.5 ? Blocks.GOLD_BLOCK : Blocks.SMOOTH_QUARTZ);
					// plafond du portique à caissons
					set(l, x, y + H, z, (int) d % 2 == 0 && d < COLONNADE - 0.5 ? Blocks.SMOOTH_QUARTZ : Blocks.QUARTZ_BRICKS);
				}
				if (d > COLONNADE + 1.4 && d <= COLONNADE + 2.4)
					set(l, x, y + H + 2, z, stair(Blocks.SMOOTH_QUARTZ_STAIRS, inward(dx, dz), true));
				if (d > DRUM - 0.5 && d <= COLONNADE + 1.4 && Math.abs(d - (COLONNADE + 1)) < 0.5)
					set(l, x, y + H + 3, z, (Math.round(Math.atan2(dz, dx) * 30) % 2 == 0) ? Blocks.QUARTZ_PILLAR : Blocks.AIR);
				// lanternes suspendues sous le portique
				if (Math.abs(d - (DRUM + 2)) < 0.5 && Math.round(Math.atan2(dz, dx) * 4) % 3 == 0)
					set(l, x, y + H - 1, z, Interiors.prop(Blocks.LANTERN.defaultBlockState(), "hanging", "true"));
			}
	}

	// ------------------------------------------------------------------ dôme

	private static void dome(ServerLevel l, int cx, int y, int cz) {
		int base = y + WALL_H;
		// tambour à fenêtres (posé directement sur la rotonde)
		for (int dx = -DRUM; dx <= DRUM; dx++)
			for (int dz = -DRUM; dz <= DRUM; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d > DRUM - 0.5 || d < DRUM - 1.7) continue;
				double a = Math.atan2(dz, dx);
				for (int h = 0; h < 8; h++) {
					boolean win = h >= 3 && h <= 6 && Math.abs(Math.sin(a * 8)) < 0.2;
					set(l, cx + dx, base + h, cz + dz, win ? Blocks.GLASS_PANE : h == 7 ? Blocks.GOLD_BLOCK : Blocks.CALCITE);
				}
			}
		int R = DRUM - 1, top = base + 8;
		// coque en écailles d'ardoise, 8 nervures dorées, oculus de rayon 2
		for (int dx = -R - 1; dx <= R + 1; dx++)
			for (int dz = -R - 1; dz <= R + 1; dz++)
				for (int h = 0; h <= R + 1; h++) {
					double s = Math.sqrt(dx * dx + dz * dz + 1.25 * h * h);
					if (s > R + 0.5 || s < R - 0.8) continue;
					double rr = Math.sqrt(dx * dx + dz * dz);
					if (rr < 2.2 && h > R - 3) continue;
					double a = Math.atan2(dz, dx);
					boolean rib = Math.abs(Math.sin(a * 4)) < 0.09 * (R / Math.max(2.5, rr));
					set(l, cx + dx, top + h, cz + dz, rib ? Blocks.GOLD_BLOCK : (h % 3 == 0 ? Blocks.DEEPSLATE_TILES : Blocks.POLISHED_DEEPSLATE));
				}
		// lanternon au-dessus de l'oculus
		int ly = top + (int) Math.round(R / Math.sqrt(1.25)) + 1;
		for (int dx = -2; dx <= 2; dx++)
			for (int dz = -2; dz <= 2; dz++) {
				boolean corner = Math.abs(dx) == 2 && Math.abs(dz) == 2;
				if (!corner) continue;
				for (int h = 0; h <= 3; h++) set(l, cx + dx, ly + h, cz + dz, Blocks.QUARTZ_PILLAR);
			}
		for (int dx = -2; dx <= 2; dx++)
			for (int dz = -2; dz <= 2; dz++) set(l, cx + dx, ly + 4, cz + dz, Blocks.GOLD_BLOCK);
		for (int h = 5; h <= 8; h++) set(l, cx, ly + h, cz, h == 8 ? Blocks.END_ROD : Blocks.GOLD_BLOCK);
	}

	// ------------------------------------------------------------------ tours élémentaires

	private static void tower(ServerLevel l, int cx, int y, int cz, int k) {
		double a = Math.PI / 4 + k * Math.PI / 2;
		int tx = cx + (int) Math.round(Math.cos(a) * 27), tz = cz + (int) Math.round(Math.sin(a) * 27);
		Block[] skin;
		Block glow, crown;
		switch (k) {
			case 0 -> { // feu
				skin = new Block[]{Blocks.RED_NETHER_BRICKS, Blocks.NETHER_BRICKS, Blocks.MAGMA_BLOCK};
				glow = Blocks.SHROOMLIGHT;
				crown = Blocks.CAMPFIRE;
			}
			case 1 -> { // eau
				skin = new Block[]{Blocks.PRISMARINE_BRICKS, Blocks.DARK_PRISMARINE, Blocks.PRISMARINE};
				glow = Blocks.SEA_LANTERN;
				crown = Blocks.SOUL_LANTERN;
			}
			case 2 -> { // vent
				skin = new Block[]{Blocks.CALCITE, Blocks.SMOOTH_QUARTZ, Blocks.DIORITE};
				glow = Blocks.PEARLESCENT_FROGLIGHT;
				crown = Blocks.END_ROD;
			}
			default -> { // terre
				skin = new Block[]{Blocks.MUD_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.PACKED_MUD};
				glow = Blocks.OCHRE_FROGLIGHT;
				crown = Blocks.FLOWERING_AZALEA;
			}
		}
		int R = 4, H = 26;
		for (int dx = -R - 1; dx <= R + 1; dx++)
			for (int dz = -R - 1; dz <= R + 1; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d > R + 0.5) continue;
				boolean shell = d > R - 0.8;
				for (int h = 0; h <= H; h++) {
					BlockState st;
					if (!shell) st = (h % 9 == 0 ? Blocks.SMOOTH_QUARTZ : Blocks.AIR).defaultBlockState();
					else {
						double n = BuildKit.noise(tx + dx, y + h, tz + dz);
						boolean slit = h % 9 >= 3 && h % 9 <= 5 && (dx == 0 || dz == 0) && h > 2;
						boolean frame = h % 9 >= 2 && h % 9 <= 6 && (Math.abs(dx) == 1 || Math.abs(dz) == 1) && Math.min(Math.abs(dx), Math.abs(dz)) == 1 && (dx == 0 || dz == 0 || Math.abs(dx) + Math.abs(dz) > R);
						// assises régulières (pas de bruit) : pierre principale, bandeau tous les trois rangs, encadrement des baies
						st = slit ? glow.defaultBlockState() : (h % 9 == 8 ? Blocks.QUARTZ_BRICKS : h % 9 == 0 ? Blocks.CHISELED_QUARTZ_BLOCK
								: frame && n < 2 ? skin[2] : h % 3 == 1 ? skin[1] : skin[0]).defaultBlockState();
					}
					set(l, tx + dx, y + h, tz + dz, st);
				}
				// mâchicoulis et couronne
				if (d > R - 0.8) set(l, tx + dx, y + H + 1, tz + dz, stair(Blocks.QUARTZ_STAIRS, inward(dx, dz), true));
			}
		// flèche élancée (deux couches par rayon) en écailles d'ardoise, épi doré
		for (int s = 0; s <= (R + 1) * 2; s++) {
			double rad = R + 1.2 - s * 0.5;
			if (rad < 0.3) break;
			int RR = (int) Math.ceil(rad) + 1;
			for (int dx = -RR; dx <= RR; dx++)
				for (int dz = -RR; dz <= RR; dz++) {
					double d = Math.sqrt(dx * dx + dz * dz);
					if (d > rad || d < rad - 1.2) continue;
					set(l, tx + dx, y + H + 2 + s, tz + dz, stair(Blocks.DEEPSLATE_TILE_STAIRS, inward(dx, dz), false));
				}
		}
		int peak = y + H + 3 + (R + 1) * 2;
		set(l, tx, peak, tz, Blocks.GOLD_BLOCK);
		set(l, tx, peak + 1, tz, crown);
		set(l, tx, peak + 2, tz, Blocks.END_ROD);
	}

	// ------------------------------------------------------------------ intérieur

	private static void interior(ServerLevel l, int cx, int y, int cz) {
		// sol en rosace sous la rotonde
		for (int dx = -DRUM + 1; dx <= DRUM - 1; dx++)
			for (int dz = -DRUM + 1; dz <= DRUM - 1; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d > DRUM - 1.2) continue;
				double a = Math.atan2(dz, dx);
				Block f = d < 2.5 ? Blocks.GOLD_BLOCK : Math.abs(d - 7) < 0.6 ? Blocks.CHISELED_QUARTZ_BLOCK
						: ((int) ((a + Math.PI) / (Math.PI / 7)) % 2 == 0 ? Blocks.POLISHED_DIORITE : Blocks.CALCITE);
				set(l, cx + dx, y - 1, cz + dz, f);
			}
		// autel et cristal flottant
		set(l, cx, y, cz, Blocks.LODESTONE);
		set(l, cx, y + 1, cz, Interiors.prop(Blocks.AMETHYST_CLUSTER.defaultBlockState(), "facing", "up"));
		for (int h = 3; h <= 5; h++) set(l, cx, y + h, cz, Blocks.AMETHYST_BLOCK);
		set(l, cx, y + 6, cz, Interiors.prop(Blocks.AMETHYST_CLUSTER.defaultBlockState(), "facing", "up"));
		set(l, cx, y + 2, cz, Interiors.prop(Blocks.AMETHYST_CLUSTER.defaultBlockState(), "facing", "down"));
		// sept piliers d'élément sur l'anneau de 9 (feu, eau, vent, terre, foudre, lumière, ombre)
		Block[][] el = {{Blocks.MAGMA_BLOCK, Blocks.SHROOMLIGHT}, {Blocks.PRISMARINE_BRICKS, Blocks.SEA_LANTERN}, {Blocks.CALCITE, Blocks.PEARLESCENT_FROGLIGHT},
				{Blocks.MOSS_BLOCK, Blocks.OCHRE_FROGLIGHT}, {Blocks.RAW_COPPER_BLOCK, Blocks.VERDANT_FROGLIGHT}, {Blocks.QUARTZ_PILLAR, Blocks.GLOWSTONE},
				{Blocks.CRYING_OBSIDIAN, Blocks.SOUL_LANTERN}};
		for (int k = 0; k < 7; k++) {
			double a = k * Math.PI * 2 / 7 + Math.PI / 14;
			int x = cx + (int) Math.round(Math.cos(a) * 9), z = cz + (int) Math.round(Math.sin(a) * 9);
			set(l, x, y, z, Blocks.CHISELED_QUARTZ_BLOCK);
			for (int h = 1; h <= 4; h++) set(l, x, y + h, z, el[k][0]);
			set(l, x, y + 5, z, el[k][1]);
			set(l, x, y + 6, z, Blocks.CHISELED_QUARTZ_BLOCK);
		}
		// lustres à chaînes depuis la voûte
		for (int k = 0; k < 4; k++) {
			double a = k * Math.PI / 2 + Math.PI / 4;
			int x = cx + (int) Math.round(Math.cos(a) * 5), z = cz + (int) Math.round(Math.sin(a) * 5);
			for (int h = 10; h <= 40 && l.getBlockState(new BlockPos(x, y + h, z)).isAir(); h++) set(l, x, y + h, z, Blocks.IRON_CHAIN);
			set(l, x, y + 9, z, Interiors.prop(Blocks.LANTERN.defaultBlockState(), "hanging", "true"));
		}
	}
}
