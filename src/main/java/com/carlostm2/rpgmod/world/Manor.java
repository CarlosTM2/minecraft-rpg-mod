package com.carlostm2.rpgmod.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Manoir en L construit selon les règles des builders professionnels :
 * <ul>
 * <li>massing : un corps principal (15×9), une aile en retour plus basse (7×9), une tour d'escalier « héros » plus
 * haute de plus de 25 % dans l'angle rentrant, un porche — jamais une boîte seule ;</li>
 * <li>toits calculés comme un champ de hauteurs : à chaque colonne on garde le plus haut des pans, ce qui crée
 * naturellement les noues (vallées) là où les toits se croisent ;</li>
 * <li>profondeur : contreforts de pierre et poteaux sortis d'un bloc du mur, plinthe en escaliers, appuis et volets ;</li>
 * <li>règle de l'impair : largeurs 15, 9, 7 (un vrai centre, un faîte unique), fenêtres tous les 4 blocs ;</li>
 * <li>palette 60/30/10 : enduit et pierre (murs), bois sombre (structure et toit), brique et lanternes (accents).</li>
 * </ul>
 * Sous-sol : cellier voûté. Intérieurs meublés. Jardin : haies, allée, arbres custom.
 */
public final class Manor {
	private final ServerLevel l;
	private final int ox, y, oz;

	private record Mass(int x0, int z0, int x1, int z1, boolean ridgeX, int eave) {
		boolean inside(int x, int z) {
			return x >= x0 && x <= x1 && z >= z0 && z <= z1;
		}
	}

	private final List<Mass> masses = new ArrayList<>();

	private Manor(ServerLevel l, int ox, int y, int oz) {
		this.l = l;
		this.ox = ox;
		this.y = y;
		this.oz = oz;
	}

	private void set(int x, int yy, int z, BlockState s) {
		l.setBlock(new BlockPos(ox + x, y + yy, oz + z), s, 2);
	}

	private void set(int x, int yy, int z, Block b) {
		set(x, yy, z, b.defaultBlockState());
	}

	private BlockState get(int x, int yy, int z) {
		return l.getBlockState(new BlockPos(ox + x, y + yy, oz + z));
	}

	private static BlockState stair(Block b, Direction f, boolean top) {
		return Interiors.prop(Interiors.prop(b.defaultBlockState(), "facing", f.getSerializedName()), "half", top ? "top" : "bottom");
	}

	private static BlockState axis(Block b, Direction.Axis a) {
		return Interiors.prop(b.defaultBlockState(), "axis", a.getSerializedName());
	}

	/** Construit le manoir ; (x, z) = angle nord-ouest du corps principal, y = première case d'air au sol. Renvoie le centre. */
	public static BlockPos build(ServerLevel l, int x, int z) {
		l.getChunk(x >> 4, z >> 4);
		l.getChunk((x + 24) >> 4, (z + 24) >> 4);
		int y = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + 8, z + 8);
		Manor m = new Manor(l, x, y, z);
		m.site();
		m.masses.add(new Mass(0, 0, 14, 8, true, 8)); // corps principal
		m.masses.add(new Mass(0, 8, 6, 16, false, 8)); // aile en retour vers le sud
		for (Mass ms : m.masses) m.shell(ms);
		m.partition();
		m.turret(8, 10);
		m.roofs();
		m.depth();
		m.windows();
		m.porch();
		m.chimney();
		m.inside();
		m.garden();
		return new BlockPos(x + 8, y, z + 9);
	}

	/** Terrain : plateforme nivelée avec talus, pelouse. */
	private void site() {
		for (int x = -8; x <= 24; x++)
			for (int z = -6; z <= 26; z++) {
				for (int yy = -6; yy < -1; yy++) if (get(x, yy, z).canBeReplaced()) set(x, yy, z, Blocks.DIRT);
				set(x, -1, z, Blocks.GRASS_BLOCK);
				for (int yy = 0; yy < 24; yy++) if (!get(x, yy, z).isAir()) set(x, yy, z, Blocks.AIR);
			}
		BuildKit.cut(l, ox - 8, oz - 6, ox + 24, oz + 26, y - 1, 8);
		BuildKit.skirt(l, ox - 8, oz - 6, ox + 24, oz + 26, y - 1, 6);
	}

	/** Murs d'un volume : rez-de-chaussée en pierre usée, étage en pans de bois sur enduit, sablière en rondins. */
	private void shell(Mass m) {
		for (int x = m.x0; x <= m.x1; x++)
			for (int z = m.z0; z <= m.z1; z++) {
				boolean wall = x == m.x0 || x == m.x1 || z == m.z0 || z == m.z1;
				boolean corner = (x == m.x0 || x == m.x1) && (z == m.z0 || z == m.z1);
				set(x, -1, z, Blocks.SPRUCE_PLANKS);
				for (int yy = 0; yy <= m.eave; yy++) {
					BlockState st;
					if (!wall) st = yy == 4 ? Blocks.SPRUCE_PLANKS.defaultBlockState() : Blocks.AIR.defaultBlockState();
					else if (corner) st = yy < 4 ? Blocks.STONE_BRICKS.defaultBlockState() : axis(Blocks.DARK_OAK_LOG, Direction.Axis.Y);
					else if (yy < 4) {
						double n = BuildKit.noise(ox + x, y + yy, oz + z);
						st = (yy == 0 && n < 0.5 ? Blocks.MOSSY_COBBLESTONE : n < 0.2 ? Blocks.CRACKED_STONE_BRICKS : n < 0.45 ? Blocks.COBBLESTONE : Blocks.STONE_BRICKS).defaultBlockState();
					} else if (yy == 4 || yy == m.eave) st = axis(Blocks.DARK_OAK_LOG, (z == m.z0 || z == m.z1) ? Direction.Axis.X : Direction.Axis.Z);
					else {
						int along = (z == m.z0 || z == m.z1) ? x - m.x0 : z - m.z0;
						boolean post = Math.floorMod(along, 4) == 0;
						boolean brace = !post && (Math.floorMod(along, 4) == yy - 4 || Math.floorMod(-along, 4) == yy - 4);
						st = post ? axis(Blocks.DARK_OAK_LOG, Direction.Axis.Y) : brace ? Blocks.STRIPPED_DARK_OAK_WOOD.defaultBlockState() : Blocks.CALCITE.defaultBlockState();
					}
					set(x, yy, z, st);
				}
			}
	}

	/** Cloison entre le corps et l'aile : on la perce d'un passage à chaque niveau. */
	private void partition() {
		for (int x = 1; x <= 5; x++)
			for (int yy = 0; yy < 8; yy++) if (yy != 4) set(x, yy, 8, Blocks.AIR);
		for (int x = 1; x <= 5; x++) set(x, 4, 8, Blocks.SPRUCE_PLANKS);
	}

	/** Tour d'escalier ronde (le « héros ») : plus haute de plus de 25 %, flèche conique élancée, épi. */
	private void turret(int cx, int cz) {
		double R = 2.6;
		int top = 14;
		for (int dx = -3; dx <= 3; dx++)
			for (int dz = -3; dz <= 3; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d > R) continue;
				boolean wall = d > R - 1.1;
				for (int yy = -1; yy <= top; yy++) {
					BlockState st;
					if (yy == -1) st = Blocks.STONE_BRICKS.defaultBlockState();
					else if (!wall) st = Blocks.AIR.defaultBlockState();
					else if (yy < 4) st = Blocks.STONE_BRICKS.defaultBlockState();
					else if (yy == top) st = axis(Blocks.DARK_OAK_LOG, Direction.Axis.Y);
					else st = Math.floorMod(dx + dz * 3, 5) == 0 ? axis(Blocks.DARK_OAK_LOG, Direction.Axis.Y) : Blocks.CALCITE.defaultBlockState();
					set(cx + dx, yy, cz + dz, st);
				}
			}
		// Échelle dans la tour, du rez-de-chaussée au sommet ; meurtrières en quinconce.
		// Échelle contre le mur sud de la tour ; passages depuis le corps principal à chaque niveau.
		for (int yy = 0; yy < top; yy++) set(cx, yy, cz + 1, Interiors.prop(Blocks.LADDER.defaultBlockState(), "facing", "north"));
		for (int yy : new int[]{0, 1, 5, 6}) set(cx, yy, cz - 2, Blocks.AIR);
		for (int yy : new int[]{4}) set(cx, yy, cz - 1, Blocks.SPRUCE_PLANKS);
		set(cx + 2, 6, cz, Blocks.GLASS_PANE);
		set(cx, 9, cz + 2, Blocks.GLASS_PANE);
		set(cx - 2, 12, cz, Blocks.GLASS_PANE);
		// Flèche : deux couches par rayon (élancée), débord, épi.
		for (int k = 0; k <= 8; k++) {
			double rad = 3.4 - k * 0.42;
			if (rad < 0.4) break;
			for (int dx = -4; dx <= 4; dx++)
				for (int dz = -4; dz <= 4; dz++) {
					double d = Math.sqrt(dx * dx + dz * dz);
					if (d > rad || d < rad - 1.2) continue;
					Direction out = Math.abs(dx) >= Math.abs(dz) ? (dx > 0 ? Direction.WEST : Direction.EAST) : (dz > 0 ? Direction.NORTH : Direction.SOUTH);
					set(cx + dx, top + 1 + k, cz + dz, stair(Blocks.DEEPSLATE_TILE_STAIRS, out, false));
				}
		}
		set(cx, top + 9, cz, Blocks.DEEPSLATE_TILE_WALL);
		set(cx, top + 10, cz, Blocks.END_ROD);
	}

	/**
	 * Toits : chaque volume a un toit à deux pans (débord d'un bloc partout). On calcule la hauteur de chaque pan en
	 * chaque colonne et on garde la plus haute : les noues apparaissent toutes seules.
	 */
	private void roofs() {
		int minX = -2, maxX = 17, minZ = -2, maxZ = 18;
		for (int x = minX; x <= maxX; x++)
			for (int z = minZ; z <= maxZ; z++) {
				int best = Integer.MIN_VALUE;
				Mass win = null;
				int bestD = 0, bestSpan = 0, bestPos = 0;
				for (Mass m : masses) {
					if (x < m.x0 - 1 || x > m.x1 + 1 || z < m.z0 - 1 || z > m.z1 + 1) continue;
					int lo = m.ridgeX ? m.z0 - 1 : m.x0 - 1, hi = m.ridgeX ? m.z1 + 1 : m.x1 + 1, p = m.ridgeX ? z : x;
					int d = Math.min(p - lo, hi - p);
					int h = m.eave + d;
					if (h > best) {
						best = h;
						win = m;
						bestD = d;
						bestSpan = hi - lo;
						bestPos = p - lo;
					}
				}
				if (win == null) continue;
				double tx = x - 8, tz = z - 10;
				if (Math.sqrt(tx * tx + tz * tz) <= 2.7) continue; // la tour garde sa propre flèche
				boolean ridge = bestSpan % 2 == 0 && bestPos * 2 == bestSpan;
				BlockState st;
				if (ridge) st = Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState();
				else {
					boolean lowSide = bestPos * 2 < bestSpan;
					Direction f = win.ridgeX ? (lowSide ? Direction.SOUTH : Direction.NORTH) : (lowSide ? Direction.EAST : Direction.WEST);
					st = stair(Blocks.DEEPSLATE_TILE_STAIRS, f, false);
				}
				set(x, best, z, st);
				// Sous-face des débords : escalier renversé sous le bord.
				if (bestD == 0 && !ridge) {
					boolean lowSide = bestPos * 2 < bestSpan;
					Direction f = win.ridgeX ? (lowSide ? Direction.NORTH : Direction.SOUTH) : (lowSide ? Direction.WEST : Direction.EAST);
					if (get(x, best - 1, z).isAir()) set(x, best - 1, z, stair(Blocks.DARK_OAK_STAIRS, f, true));
				}
				// Pignons : sous le toit, sur la ligne de mur de bout du volume gagnant, on remplit en enduit et poutres.
				boolean endWall = win.ridgeX ? (x == win.x0 || x == win.x1) : (z == win.z0 || z == win.z1);
				boolean inSpan = win.ridgeX ? (z >= win.z0 && z <= win.z1) : (x >= win.x0 && x <= win.x1);
				boolean inOther = false;
				for (Mass m : masses) if (m != win && m.inside(x, z)) inOther = true;
				if (endWall && inSpan && !inOther)
					for (int yy = win.eave + 1; yy < best; yy++) {
						int across = win.ridgeX ? z - (win.z0 + win.z1) / 2 : x - (win.x0 + win.x1) / 2;
						set(x, yy, z, across == 0 ? axis(Blocks.DARK_OAK_LOG, Direction.Axis.Y) : Blocks.CALCITE.defaultBlockState());
					}
			}
		// Épis de faîtage aux deux bouts du corps principal.
		set(0, 8 + 6, 4, Blocks.DEEPSLATE_TILE_WALL);
		set(14, 8 + 6, 4, Blocks.DEEPSLATE_TILE_WALL);
	}

	/** Profondeur : plinthe en escaliers, contreforts de pierre au rez-de-chaussée, poteaux sortis d'un bloc à l'étage. */
	private void depth() {
		for (Mass m : masses)
			for (int x = m.x0 - 1; x <= m.x1 + 1; x++)
				for (int z = m.z0 - 1; z <= m.z1 + 1; z++) {
					boolean ring = x == m.x0 - 1 || x == m.x1 + 1 || z == m.z0 - 1 || z == m.z1 + 1;
					if (!ring || insideAny(x, z)) continue;
					boolean cornerRing = (x == m.x0 - 1 || x == m.x1 + 1) && (z == m.z0 - 1 || z == m.z1 + 1);
					if (cornerRing) continue;
					Direction toWall = x == m.x0 - 1 ? Direction.EAST : x == m.x1 + 1 ? Direction.WEST : z == m.z0 - 1 ? Direction.SOUTH : Direction.NORTH;
					int along = (z == m.z0 - 1 || z == m.z1 + 1) ? x - m.x0 : z - m.z0;
					if (!get(x, 0, z).isAir()) continue;
					if (Math.floorMod(along, 4) == 0 && along > 0) {
						// contrefort : pierre au rez-de-chaussée avec glacis, poteau sorti à l'étage
						for (int yy = 0; yy < 3; yy++) set(x, yy, z, Blocks.STONE_BRICKS);
						set(x, 3, z, stair(Blocks.STONE_BRICK_STAIRS, toWall, false));
						for (int yy = 4; yy <= 7; yy++) set(x, yy, z, axis(Blocks.DARK_OAK_LOG, Direction.Axis.Y));
						set(x, 8, z, stair(Blocks.DARK_OAK_STAIRS, toWall.getOpposite(), true));
					} else set(x, 0, z, stair(Blocks.STONE_BRICK_STAIRS, toWall, false));
				}
	}

	private boolean insideAny(int x, int z) {
		for (Mass m : masses) if (m.inside(x, z)) return true;
		double dx = x - 8, dz = z - 10;
		return Math.sqrt(dx * dx + dz * dz) <= 2.7;
	}

	/** Fenêtres tous les 4 blocs (décalées des poteaux), vitre en retrait, appui renversé, volets au rez-de-chaussée. */
	private void windows() {
		for (Mass m : masses)
			for (int x = m.x0; x <= m.x1; x++)
				for (int z = m.z0; z <= m.z1; z++) {
					boolean onX = z == m.z0 || z == m.z1, onZ = x == m.x0 || x == m.x1;
					if (onX == onZ) continue; // pas les angles, pas l'intérieur
					int along = onX ? x - m.x0 : z - m.z0;
					if (Math.floorMod(along, 4) != 2) continue;
					Direction out = onX ? (z == m.z0 ? Direction.NORTH : Direction.SOUTH) : (x == m.x0 ? Direction.WEST : Direction.EAST);
					int ex = x + out.getStepX(), ez = z + out.getStepZ();
					if (insideAny(ex, ez)) continue; // mur intérieur
					for (int yy : new int[]{1, 2, 5, 6}) set(x, yy, z, Blocks.GLASS_PANE);
					if (get(ex, 0, ez).isAir() || get(ex, 0, ez).getBlock() == Blocks.STONE_BRICK_STAIRS) {
						set(ex, 4, ez, stair(Blocks.DARK_OAK_STAIRS, out.getOpposite(), true));
						Direction side = out.getClockWise();
						set(ex + side.getStepX(), 1, ez + side.getStepZ(), Interiors.prop(Interiors.prop(Blocks.DARK_OAK_TRAPDOOR.defaultBlockState(), "open", "true"), "facing", out.getSerializedName()));
						set(ex - side.getStepX(), 1, ez - side.getStepZ(), Interiors.prop(Interiors.prop(Blocks.DARK_OAK_TRAPDOOR.defaultBlockState(), "open", "true"), "facing", out.getSerializedName()));
					}
				}
	}

	/** Porche d'entrée sur la façade sud du corps : deux colonnes, petit toit à deux pans, marches, porte double. */
	private void porch() {
		int dx = 13;
		for (int k = 0; k < 2; k++) {
			set(dx, k, 8, Interiors.prop(Interiors.prop(Interiors.prop(Blocks.DARK_OAK_DOOR.defaultBlockState(), "facing", "south"), "half", k == 0 ? "lower" : "upper"), "hinge", "left"));
			set(dx - 1, k, 8, Interiors.prop(Interiors.prop(Interiors.prop(Blocks.DARK_OAK_DOOR.defaultBlockState(), "facing", "south"), "half", k == 0 ? "lower" : "upper"), "hinge", "right"));
		}
		for (int x = dx - 2; x <= dx + 2; x++)
			for (int z = 9; z <= 11; z++) {
				set(x, -1, z, Blocks.POLISHED_ANDESITE);
				for (int yy = 0; yy < 4; yy++) set(x, yy, z, Blocks.AIR);
			}
		for (int x : new int[]{dx - 2, dx + 2}) {
			for (int yy = 0; yy < 3; yy++) set(x, yy, 11, axis(Blocks.DARK_OAK_LOG, Direction.Axis.Y));
			set(x, 0, 11, Blocks.STONE_BRICKS);
		}
		// petit toit : faîte selon z, du mur au bord
		for (int z = 9; z <= 12; z++)
			for (int x = dx - 3; x <= dx + 3; x++) {
				int d = Math.min(x - (dx - 3), (dx + 3) - x);
				BlockState st = d >= 3 ? Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState()
						: stair(Blocks.DEEPSLATE_TILE_STAIRS, x < dx ? Direction.EAST : Direction.WEST, false);
				if (get(x, 3 + d, z).isAir()) set(x, 3 + d, z, st);
				if (z == 12 && d > 0) for (int yy = 3; yy < 3 + d; yy++) set(x, yy, z, Blocks.CALCITE);
			}
		for (int x = dx - 2; x <= dx + 1; x++) set(x, -1, 12, stair(Blocks.STONE_BRICK_STAIRS, Direction.NORTH, false));
		set(dx, 3, 10, Blocks.IRON_CHAIN);
		set(dx, 2, 10, Interiors.prop(Blocks.LANTERN.defaultBlockState(), "hanging", "true"));
	}

	/** Cheminée de brique sur le pignon est, qui dépasse le faîtage de deux blocs, avec sa fumée. */
	private void chimney() {
		for (int yy = 0; yy <= 16; yy++) {
			set(15, yy, 4, Blocks.BRICKS);
			if (yy < 8) set(15, yy, 3, yy == 0 ? Blocks.BRICKS : Blocks.AIR);
		}
		set(15, 17, 4, Blocks.CAMPFIRE);
	}

	/** Intérieurs : cellier sous le corps, salle commune et bibliothèque au rez-de-chaussée, chambres à l'étage. */
	private void inside() {
		Underground.cellar(l, ox + 1, oz + 1, ox + 13, oz + 7, y, ox + 13, oz + 2, Underground.Kind.CELLIER, ox * 31L + oz);
		Interiors.furnish(l, ox + 1, y, oz + 1, ox + 13, oz + 7, 4, Interiors.Kind.MAISON, Interiors.Wood.DARK, ox * 7L + oz);
		Interiors.furnish(l, ox + 1, y, oz + 9, ox + 5, oz + 15, 4, Interiors.Kind.BIBLIOTHEQUE, Interiors.Wood.DARK, ox * 7L + oz + 1);
		Interiors.furnish(l, ox + 1, y + 5, oz + 1, ox + 13, oz + 7, 3, Interiors.Kind.CHAMBRE, Interiors.Wood.DARK, ox * 7L + oz + 2, false);
		Interiors.furnish(l, ox + 1, y + 5, oz + 9, ox + 5, oz + 15, 3, Interiors.Kind.CHAMBRE, Interiors.Wood.DARK, ox * 7L + oz + 3, false);
		Interiors.dressOutside(l, ox, y, oz, ox + 14, oz + 8, ox * 13L + oz);
		Interiors.weather(l, ox, y, oz, ox + 14, y + 3, oz + 8, ox + oz);
	}

	/** Jardin : allée de gravier bordée de haies taillées, deux arbres custom, réverbères. */
	private void garden() {
		for (int z = 13; z <= 25; z++) {
			for (int x = 9; x <= 13; x++) set(x, -1, z, (x == 9 || x == 13) ? Blocks.COARSE_DIRT : Blocks.GRAVEL);
			if (z % 2 == 1) {
				set(8, 0, z, Interiors.prop(Blocks.OAK_LEAVES.defaultBlockState(), "persistent", "true"));
				set(14, 0, z, Interiors.prop(Blocks.OAK_LEAVES.defaultBlockState(), "persistent", "true"));
			} else {
				set(8, 0, z, Interiors.prop(Blocks.AZALEA_LEAVES.defaultBlockState(), "persistent", "true"));
				set(14, 0, z, Interiors.prop(Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState(), "persistent", "true"));
			}
		}
		for (int z : new int[]{16, 22})
			for (int x : new int[]{8, 14}) {
				set(x, 0, z, Blocks.STONE_BRICK_WALL);
				set(x, 1, z, Blocks.DARK_OAK_FENCE);
				set(x, 2, z, Blocks.LANTERN);
			}
		// Les arbres encadrent le manoir (derrière et sur les côtés), ils ne le masquent jamais depuis l'allée.
		Trees.grow(l, ox + 22, y, oz - 3, Trees.Kind.CHENE, 1, ox + 5L);
		Trees.grow(l, ox - 5, y, oz + 13, Trees.Kind.CERISIER, 1, ox + 6L);
	}
}
