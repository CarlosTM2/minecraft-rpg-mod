package com.carlostm2.rpgmod.world;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;

/** Outils communs des constructions « soignées » : dégradés, cercles, escaliers orientés, toits. */
public final class BuildKit {
	interface Setter {
		void set(int x, int y, int z, BlockState s);
	}

	private BuildKit() {
	}

	public static double noise(int x, int y, int z) {
		long h = x * 3129871L ^ z * 116129781L ^ y * 1431655765L;
		h = h * h * 42317861L + h * 11L;
		return ((h >> 16) & 0xFFFF) / 65535.0;
	}

	/** Palette du plus sombre au plus clair ; t = 0 en bas, 1 en haut ; bruit doux pour éviter les bandes. */
	public static BlockState grad(Block[] pal, int x, int y, int z, double t, double jitter) {
		double v = t * (pal.length - 1) + (noise(x, y, z) - 0.5) * jitter;
		return pal[Math.max(0, Math.min(pal.length - 1, (int) Math.round(v)))].defaultBlockState();
	}

	static BlockState stair(Block b, Direction facing, boolean top) {
		BlockState s = b.defaultBlockState();
		if (s.hasProperty(StairBlock.FACING)) s = s.setValue(StairBlock.FACING, facing);
		if (top && s.hasProperty(StairBlock.HALF)) s = s.setValue(StairBlock.HALF, Half.TOP);
		return s;
	}

	public static Direction out(int dx, int dz) {
		if (Math.abs(dx) >= Math.abs(dz)) return dx >= 0 ? Direction.EAST : Direction.WEST;
		return dz >= 0 ? Direction.SOUTH : Direction.NORTH;
	}

	public static boolean inCircle(int dx, int dz, double r) {
		return dx * dx + dz * dz <= (r + 0.45) * (r + 0.45);
	}

	public static boolean onRing(int dx, int dz, double r) {
		return inCircle(dx, dz, r) && !inCircle(dx, dz, r - 1);
	}

	/** Toit en pyramide sur un carré de demi-côté {@code half}, débord d'un bloc et sous-face en escaliers à l'envers. */
	static void pyramidRoof(Setter s, int cx, int y, int cz, int half, Block stairs, Block fill) {
		int h0 = half + 1;
		for (int k = 0; k <= h0; k++) {
			int r = h0 - k;
			for (int dx = -r; dx <= r; dx++)
				for (int dz = -r; dz <= r; dz++) {
					boolean edge = Math.abs(dx) == r || Math.abs(dz) == r;
					if (r == 0) s.set(cx, y + k, cz, fill.defaultBlockState());
					else if (edge) s.set(cx + dx, y + k, cz + dz, stair(stairs, out(Math.abs(dx) == r ? dx : 0, Math.abs(dz) == r ? dz : 0).getOpposite(), false));
					else s.set(cx + dx, y + k, cz + dz, fill.defaultBlockState());
					if (k == 0 && edge) s.set(cx + dx, y - 1, cz + dz, stair(stairs, out(Math.abs(dx) == r ? dx : 0, Math.abs(dz) == r ? dz : 0).getOpposite(), true));
				}
		}
	}

	/**
	 * Raccord au terrain : autour d'une emprise rectangulaire [x0..x1]×[z0..z1] dont le sol est à {@code topY}, un talus
	 * en pente douce (un bloc de moins tous les 1,5 bloc, bord bruité) descend jusqu'au terrain naturel — plus de cube
	 * de terre posé sur l'eau ou sur la pente.
	 */
	public static void skirt(net.minecraft.server.level.ServerLevel l, int x0, int z0, int x1, int z1, int topY, int width) {
		// Arbres retirés, fondations sous toute l'emprise, puis talus assez large pour rejoindre le vrai sol.
		Terrain.clearTrees(l, x0 - width - 2, z0 - width - 2, x1 + width + 2, z1 + width + 2);
		Terrain.foundation(l, x0, z0, x1, z1, topY);
		int low = Terrain.survey(l, x0 - width, z0 - width, x1 + width, z1 + width).min();
		// Pente forte (plus de 6 blocs de dénivelé) : terrasses à murets de pierre plutôt qu'un talus interminable.
		if (topY - low > 6) {
			terraces(l, x0, z0, x1, z1, topY, Math.min(28, (int) Math.ceil((topY - low) / 3.0) * 4 + 2));
			return;
		}
		width = Math.max(width, Math.min(16, (int) Math.ceil((topY - low) * 1.5) + 1));
		for (int x = x0 - width; x <= x1 + width; x++)
			for (int z = z0 - width; z <= z1 + width; z++) {
				int dx = Math.max(0, Math.max(x0 - x, x - x1)), dz = Math.max(0, Math.max(z0 - z, z - z1));
				if (dx == 0 && dz == 0) continue;
				double d = Math.sqrt(dx * dx + dz * dz) + (noise(x, 11, z) - 0.5) * 1.5;
				int target = topY - (int) Math.ceil(d / 1.5);
				int ground = Terrain.ground(l, x, z);
				if (ground >= target) continue;
				for (int y = ground + 1; y <= target; y++) {
					var p = new net.minecraft.core.BlockPos(x, y, z);
					var st = l.getBlockState(p);
					if (!Terrain.fillable(st)) continue;
					l.setBlock(p, (y == target ? (noise(x, y, z) < 0.15 ? net.minecraft.world.level.block.Blocks.COARSE_DIRT : net.minecraft.world.level.block.Blocks.GRASS_BLOCK)
							: y > target - 3 ? net.minecraft.world.level.block.Blocks.DIRT : net.minecraft.world.level.block.Blocks.STONE).defaultBlockState(), 2);
				}
			}
	}

	/** Terrasses : marches de 3 blocs tous les 4 blocs, bord de chaque marche en muret de pierre, dessus en herbe. */
	private static void terraces(net.minecraft.server.level.ServerLevel l, int x0, int z0, int x1, int z1, int topY, int width) {
		for (int x = x0 - width; x <= x1 + width; x++)
			for (int z = z0 - width; z <= z1 + width; z++) {
				int dx = Math.max(0, Math.max(x0 - x, x - x1)), dz = Math.max(0, Math.max(z0 - z, z - z1));
				if (dx == 0 && dz == 0) continue;
				double d = Math.max(dx, dz) + (noise(x, 13, z) - 0.5) * 0.6;
				int step = (int) Math.floor((d - 1) / 4);
				int target = topY - 3 * step;
				boolean edge = (d - 1) % 4 >= 3;
				int ground = Terrain.ground(l, x, z);
				if (ground >= target) continue;
				for (int y = ground + 1; y <= target; y++) {
					var p = new net.minecraft.core.BlockPos(x, y, z);
					if (!Terrain.fillable(l.getBlockState(p))) continue;
					net.minecraft.world.level.block.Block b;
					if (edge) b = y == target ? net.minecraft.world.level.block.Blocks.MOSSY_STONE_BRICKS
							: noise(x, y, z) < 0.3 ? net.minecraft.world.level.block.Blocks.MOSSY_COBBLESTONE : net.minecraft.world.level.block.Blocks.STONE_BRICKS;
					else b = y == target ? (noise(x, y, z) < 0.15 ? net.minecraft.world.level.block.Blocks.COARSE_DIRT : net.minecraft.world.level.block.Blocks.GRASS_BLOCK)
							: y > target - 3 ? net.minecraft.world.level.block.Blocks.DIRT : net.minecraft.world.level.block.Blocks.STONE;
					l.setBlock(p, b.defaultBlockState(), 2);
				}
			}
	}

	/**
	 * Déblai : vide tout ce qui dépasse le sol {@code topY} sur l'emprise jusqu'en haut de chaque colonne (plus de morceau
	 * de colline ni d'arbre qui flotte), puis taille un talus autour (un bloc de plus tous les 1,3 bloc, bord bruité)
	 * jusqu'au terrain naturel. Le sol neuf mis à nu reçoit de l'herbe.
	 */
	public static void cut(net.minecraft.server.level.ServerLevel l, int x0, int z0, int x1, int z1, int topY, int width) {
		cut(l, x0, z0, x1, z1, topY, width, x0 - width, x1 + width);
	}

	/** Même déblai, limité aux colonnes x de {@code xa} à {@code xb} (pour le faire par tranches). */
	public static void cut(net.minecraft.server.level.ServerLevel l, int x0, int z0, int x1, int z1, int topY, int width, int xa, int xb) {
		for (int x = Math.max(xa, x0 - width); x <= Math.min(xb, x1 + width); x++)
			for (int z = z0 - width; z <= z1 + width; z++) {
				int dx = Math.max(0, Math.max(x0 - x, x - x1)), dz = Math.max(0, Math.max(z0 - z, z - z1));
				double d = Math.sqrt(dx * dx + dz * dz);
				int keep = dx == 0 && dz == 0 ? topY : topY + (int) Math.floor(d / 1.3 + (noise(x, 7, z) - 0.5) * 1.6);
				int top = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z);
				if (top <= keep + 1) continue;
				for (int y = keep + 1; y <= top; y++) {
					var p = new net.minecraft.core.BlockPos(x, y, z);
					if (!l.getBlockState(p).isAir()) l.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
				}
				// Un arbre coupé au ras du talus : on enlève aussi ses feuilles voisines au-dessus.
				var g = new net.minecraft.core.BlockPos(x, keep, z);
				var st = l.getBlockState(g);
				if (st.is(net.minecraft.world.level.block.Blocks.DIRT) || st.is(net.minecraft.world.level.block.Blocks.STONE) && d > 0 && noise(x, 3, z) < 0.5)
					l.setBlock(g, net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 2);
			}
	}
}
