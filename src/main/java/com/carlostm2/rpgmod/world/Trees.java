package com.carlostm2.rpgmod.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Arbres custom, construits comme les builders : tronc d'abord (légèrement penché), racines qui évasent la base
 * (davantage du côté opposé à la pente), branches qui partent vers l'extérieur et le haut, brindilles en barrières,
 * feuillage en touffes rondes et bruitées autour des bouts de branches, plus étalé vers le haut que vers le bas.
 * Les feuilles sont persistantes (elles ne se décomposent pas loin du tronc).
 */
public final class Trees {
	private Trees() {
	}

	public enum Kind { CHENE, EPICEA, BOULEAU, MORT, CERISIER }

	private record Wood(Block log, Block wood, Block leaves, Block fence) {
	}

	private static Wood wood(Kind k) {
		return switch (k) {
			case CHENE -> new Wood(Blocks.OAK_LOG, Blocks.OAK_WOOD, Blocks.OAK_LEAVES, Blocks.OAK_FENCE);
			case EPICEA -> new Wood(Blocks.SPRUCE_LOG, Blocks.SPRUCE_WOOD, Blocks.SPRUCE_LEAVES, Blocks.SPRUCE_FENCE);
			case BOULEAU -> new Wood(Blocks.BIRCH_LOG, Blocks.BIRCH_WOOD, Blocks.BIRCH_LEAVES, Blocks.BIRCH_FENCE);
			case MORT -> new Wood(Blocks.DARK_OAK_LOG, Blocks.DARK_OAK_WOOD, Blocks.AIR, Blocks.DARK_OAK_FENCE);
			case CERISIER -> new Wood(Blocks.CHERRY_LOG, Blocks.CHERRY_WOOD, Blocks.CHERRY_LEAVES, Blocks.CHERRY_FENCE);
		};
	}

	/** Un arbre au sol en (x, y, z) (y = première case d'air au-dessus du sol), de taille 0 (petit) à 2 (grand). */
	public static void grow(ServerLevel l, int x, int y, int z, Kind k, int size, long seed) {
		Random r = new Random(seed);
		Wood w = wood(k);
		switch (k) {
			case EPICEA -> spruce(l, x, y, z, w, size, r);
			case BOULEAU -> broadleaf(l, x, y, z, w, size, r, 0.6, 2);
			case MORT -> dead(l, x, y, z, w, size, r);
			default -> broadleaf(l, x, y, z, w, size, r, 1.0, k == Kind.CERISIER ? 3 : 4);
		}
	}

	private static void put(ServerLevel l, BlockPos p, BlockState s) {
		BlockState cur = l.getBlockState(p);
		if (cur.isAir() || cur.canBeReplaced() || cur.is(net.minecraft.tags.BlockTags.LEAVES) && !s.is(net.minecraft.tags.BlockTags.LEAVES)) l.setBlock(p, s, 2);
	}

	private static BlockState log(Block b, Direction.Axis axis) {
		return Interiors.prop(b.defaultBlockState(), "axis", axis.getSerializedName());
	}

	private static BlockState leaf(Block b) {
		return Interiors.prop(b.defaultBlockState(), "persistent", "true");
	}

	/** Touffe de feuilles : boule aplatie dessous, bord bruité (jamais un cube). */
	private static void clump(ServerLevel l, double cx, double cy, double cz, double rad, Block leaves, Random r) {
		int R = (int) Math.ceil(rad) + 1;
		for (int dx = -R; dx <= R; dx++)
			for (int dy = -R; dy <= R; dy++)
				for (int dz = -R; dz <= R; dz++) {
					double ny = dy < 0 ? dy * 1.6 : dy * 0.9; // plus étalé en haut, coupé net en bas
					double d = Math.sqrt(dx * dx + ny * ny + dz * dz);
					double edge = rad + (BuildKit.noise((int) cx + dx, (int) cy + dy + 3, (int) cz + dz) - 0.5) * 1.6;
					if (d > edge) continue;
					if (d > edge - 0.8 && r.nextFloat() < 0.25f) continue; // trous dans le bord
					put(l, BlockPos.containing(cx + dx, cy + dy, cz + dz), leaf(leaves));
				}
	}

	/** Ligne de bois entre deux points (branches), axe du rondin selon la direction dominante. */
	private static void limb(ServerLevel l, double x0, double y0, double z0, double x1, double y1, double z1, Block log) {
		double dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
		int n = (int) Math.ceil(Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz)))) + 1;
		Direction.Axis axis = Math.abs(dy) >= Math.max(Math.abs(dx), Math.abs(dz)) ? Direction.Axis.Y : Math.abs(dx) >= Math.abs(dz) ? Direction.Axis.X : Direction.Axis.Z;
		for (int i = 0; i <= n; i++) {
			double t = (double) i / n;
			BlockPos p = BlockPos.containing(x0 + dx * t, y0 + dy * t, z0 + dz * t);
			l.setBlock(p, log(log, axis), 2);
		}
	}

	/** Racines : contreforts de bois autour de la base, plus longs du côté opposé à la pente, qui plongent dans le sol. */
	private static void roots(ServerLevel l, int x, int y, int z, Wood w, int width, double leanX, double leanZ, Random r) {
		for (Direction d : Direction.Plane.HORIZONTAL) {
			double against = -(d.getStepX() * leanX + d.getStepZ() * leanZ); // >0 : côté opposé à la pente
			int len = 1 + (width > 1 ? 1 : 0) + (against > 0.05 ? 1 : 0) + r.nextInt(2);
			int h = Math.max(1, len - 1);
			for (int i = 1; i <= len; i++) {
				int ox = d.getStepX() * (i + (width > 1 && d.getStepX() > 0 ? 1 : 0)), oz = d.getStepZ() * (i + (width > 1 && d.getStepZ() > 0 ? 1 : 0));
				int hh = Math.max(0, h - i + 1);
				for (int yy = -1; yy < hh; yy++) l.setBlock(new BlockPos(x + ox, y + yy, z + oz), w.wood().defaultBlockState(), 2);
				// la racine s'enfonce
				BlockPos under = new BlockPos(x + ox, y - 2, z + oz);
				if (!l.getBlockState(under).isAir()) l.setBlock(under, Blocks.ROOTED_DIRT.defaultBlockState(), 2);
			}
		}
	}

	/** Feuillu (chêne, cerisier, bouleau) : tronc penché, couronne de branches, touffes de feuilles. */
	private static void broadleaf(ServerLevel l, int x, int y, int z, Wood w, int size, Random r, double spread, int branches) {
		int height = 6 + size * 4 + r.nextInt(3);
		int width = size >= 2 ? 2 : 1;
		double leanX = (r.nextDouble() - 0.5) * 0.25, leanZ = (r.nextDouble() - 0.5) * 0.25;
		double tx = x, tz = z;
		List<double[]> tips = new ArrayList<>();
		for (int yy = 0; yy < height; yy++) {
			for (int a = 0; a < width; a++)
				for (int b = 0; b < width; b++) l.setBlock(BlockPos.containing(tx + a, y + yy, tz + b), log(w.log(), Direction.Axis.Y), 2);
			tx += leanX;
			tz += leanZ;
		}
		if (width > 1 || size >= 1) roots(l, x, y, z, w, width, leanX, leanZ, r);
		double topX = tx + width / 2.0, topY = y + height, topZ = tz + width / 2.0;
		tips.add(new double[]{topX, topY, topZ});
		// Branches : réparties autour, partent du haut du tronc vers l'extérieur et vers le haut.
		double a0 = r.nextDouble() * Math.PI * 2;
		for (int i = 0; i < branches + size; i++) {
			double a = a0 + i * Math.PI * 2 / (branches + size) + (r.nextDouble() - 0.5) * 0.6;
			double startY = y + height * (0.55 + r.nextDouble() * 0.35);
			double len = (2.5 + size * 1.8 + r.nextDouble() * 2) * spread;
			double ex = topX + Math.cos(a) * len, ez = topZ + Math.sin(a) * len, ey = startY + len * (0.5 + r.nextDouble() * 0.4);
			limb(l, topX - 0.5, startY, topZ - 0.5, ex, ey, ez, w.log());
			tips.add(new double[]{ex, ey, ez});
			// brindille en barrière au bout, vers le bas
			if (r.nextBoolean()) put(l, BlockPos.containing(ex + Math.cos(a), ey - 1, ez + Math.sin(a)), w.fence().defaultBlockState());
		}
		// Feuillage : grosse touffe autour de chaque bout de branche, une au sommet.
		for (double[] t : tips) clump(l, t[0], t[1] + 0.5, t[2], 2.2 + size * 0.9 + r.nextDouble() * 0.8, w.leaves(), r);
	}

	/** Épicéa : tronc droit, étages de branches dont le rayon décroît, bord déchiqueté, pointe fine. */
	private static void spruce(ServerLevel l, int x, int y, int z, Wood w, int size, Random r) {
		int height = 9 + size * 5 + r.nextInt(3);
		int width = size >= 2 ? 2 : 1;
		for (int yy = 0; yy < height; yy++)
			for (int a = 0; a < width; a++)
				for (int b = 0; b < width; b++) l.setBlock(new BlockPos(x + a, y + yy, z + b), log(w.log(), Direction.Axis.Y), 2);
		if (width > 1) roots(l, x, y, z, w, width, 0, 0, r);
		double cx = x + width / 2.0 - 0.5, cz = z + width / 2.0 - 0.5;
		int start = 2 + r.nextInt(2);
		double maxR = 2.5 + size * 1.5;
		for (int yy = start; yy <= height + 1; yy++) {
			double t = (double) (yy - start) / (height + 1 - start);
			// étages : rayon qui « respire » (couches larges et étroites alternées)
			double rad = maxR * (1 - t) * ((yy - start) % 3 == 0 ? 1.0 : (yy - start) % 3 == 1 ? 0.75 : 0.55) + 0.6;
			int R = (int) Math.ceil(rad);
			for (int dx = -R; dx <= R; dx++)
				for (int dz = -R; dz <= R; dz++) {
					double d = Math.sqrt(dx * dx + dz * dz) + (BuildKit.noise(x + dx, yy, z + dz) - 0.5) * 1.2;
					if (d <= rad) put(l, BlockPos.containing(cx + dx + 0.5, y + yy, cz + dz + 0.5), leaf(w.leaves()));
				}
			// branches visibles sous les étages larges
			if ((yy - start) % 3 == 0 && rad > 2.5)
				for (Direction d : Direction.Plane.HORIZONTAL)
					if (r.nextFloat() < 0.5f) put(l, BlockPos.containing(cx + 0.5 + d.getStepX() * 1, y + yy - 1, cz + 0.5 + d.getStepZ() * 1), w.fence().defaultBlockState());
		}
		put(l, BlockPos.containing(cx + 0.5, y + height + 2, cz + 0.5), leaf(w.leaves()));
	}

	/** Arbre mort : tronc tordu, branches nues terminées par des barrières, quelques champignons et lianes. */
	private static void dead(ServerLevel l, int x, int y, int z, Wood w, int size, Random r) {
		int height = 5 + size * 3 + r.nextInt(3);
		double tx = x, tz = z, lx = (r.nextDouble() - 0.5) * 0.5, lz = (r.nextDouble() - 0.5) * 0.5;
		for (int yy = 0; yy < height; yy++) {
			l.setBlock(BlockPos.containing(tx, y + yy, tz), log(w.log(), Direction.Axis.Y), 2);
			tx += lx;
			tz += lz;
		}
		roots(l, x, y, z, w, 1, lx, lz, r);
		for (int i = 0; i < 3 + size; i++) {
			double a = r.nextDouble() * Math.PI * 2, sy = y + height * (0.4 + r.nextDouble() * 0.6), len = 2 + size + r.nextDouble() * 2;
			double ex = tx + Math.cos(a) * len, ez = tz + Math.sin(a) * len, ey = sy + len * 0.6;
			limb(l, tx, sy, tz, ex, ey, ez, w.log());
			for (int k = 1; k <= 2; k++) put(l, BlockPos.containing(ex + Math.cos(a) * k * 0.7, ey + k * 0.5, ez + Math.sin(a) * k * 0.7), w.fence().defaultBlockState());
		}
		if (r.nextBoolean()) put(l, new BlockPos(x + 1, y, z), Blocks.BROWN_MUSHROOM.defaultBlockState());
	}

	/** Bosquet : quelques arbres d'essences et de tailles variées dans un rayon, posés sur le sol réel. */
	public static void grove(ServerLevel l, int cx, int cz, int radius, int count, Kind[] kinds, long seed) {
		Random r = new Random(seed);
		for (int i = 0; i < count; i++) {
			double a = r.nextDouble() * Math.PI * 2, d = Math.sqrt(r.nextDouble()) * radius;
			int x = (int) Math.round(cx + Math.cos(a) * d), z = (int) Math.round(cz + Math.sin(a) * d);
			l.getChunk(x >> 4, z >> 4);
			int y = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
			BlockState ground = l.getBlockState(new BlockPos(x, y - 1, z));
			if (!ground.is(Blocks.GRASS_BLOCK) && !ground.is(Blocks.DIRT) && !ground.is(Blocks.PODZOL) && !ground.is(Blocks.COARSE_DIRT)) continue;
			grow(l, x, y, z, kinds[r.nextInt(kinds.length)], r.nextInt(10) < 6 ? 1 : r.nextInt(3), r.nextLong());
		}
	}
}
