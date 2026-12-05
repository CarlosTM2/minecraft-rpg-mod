package com.carlostm2.rpgmod.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * La faille physique d'un portail : sol calciné et fissuré en cratère, éclats de cristal penchés vers l'extérieur aux
 * couleurs du rang, quelques débris en lévitation. Tout est mémorisé et remis en état quand le portail se referme.
 */
final class Rift {
	private Rift() {
	}

	/** Blocs d'éclat (base, sommet) selon le rang ; les portails rouges sont en obsidienne pleureuse et magma. */
	private static Block[] palette(Gates.Rank rank, boolean red) {
		if (red) return new Block[]{Blocks.CRYING_OBSIDIAN, Blocks.RED_NETHER_BRICKS, Blocks.MAGMA_BLOCK};
		return switch (rank) {
			case E -> new Block[]{Blocks.SMOOTH_BASALT, Blocks.CALCITE, Blocks.TUFF};
			case D -> new Block[]{Blocks.OBSIDIAN, Blocks.PRISMARINE_BRICKS, Blocks.DARK_PRISMARINE};
			case C -> new Block[]{Blocks.OBSIDIAN, Blocks.PACKED_ICE, Blocks.BLUE_ICE};
			case B -> new Block[]{Blocks.OBSIDIAN, Blocks.AMETHYST_BLOCK, Blocks.BUDDING_AMETHYST};
			case A -> new Block[]{Blocks.OBSIDIAN, Blocks.RAW_GOLD_BLOCK, Blocks.GLOWSTONE};
			case S -> new Block[]{Blocks.CRYING_OBSIDIAN, Blocks.AMETHYST_BLOCK, Blocks.MAGMA_BLOCK};
		};
	}

	static Map<BlockPos, BlockState> build(ServerLevel l, BlockPos c, Gates.Rank rank, boolean red) {
		Map<BlockPos, BlockState> saved = new LinkedHashMap<>();
		RandomSource r = RandomSource.create(c.asLong());
		Block[] pal = palette(rank, red);
		// Sol calciné : cratère de rayon 5, plus sombre au centre, bord déchiqueté.
		for (int x = -6; x <= 6; x++)
			for (int z = -6; z <= 6; z++) {
				double d = Math.sqrt(x * x + z * z) + r.nextFloat() * 1.4 - 0.7;
				if (d > 5.5) continue;
				int gy = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX() + x, c.getZ() + z) - 1;
				if (Math.abs(gy - (c.getY() - 1)) > 3) continue;
				BlockPos g = new BlockPos(c.getX() + x, gy, c.getZ() + z);
				// Sur l'eau : pas de dalle flottante, on calcine le fond si l'eau est peu profonde.
				if (!l.getFluidState(g).isEmpty()) {
					g = ground(l, g.getX(), gy, g.getZ());
					if (g == null || gy - g.getY() > 4) continue;
				}
				float f = r.nextFloat();
				Block b = d < 2 ? (f < 0.5 ? Blocks.BLACKSTONE : Blocks.BASALT) : d < 4 ? (f < 0.3 ? Blocks.COBBLED_DEEPSLATE : f < 0.55 ? Blocks.BLACKSTONE : f < 0.65 ? pal[2] : Blocks.TUFF)
						: (f < 0.5 ? Blocks.COARSE_DIRT : f < 0.7 ? Blocks.GRAVEL : null);
				if (b != null) put(l, saved, g, b.defaultBlockState());
				// Végétation brûlée au-dessus.
				BlockPos up = g.above();
				if (!l.getBlockState(up).isAir() && l.getBlockState(up).canBeReplaced()) put(l, saved, up, Blocks.AIR.defaultBlockState());
			}
		// Éclats : 7 pointes penchées vers l'extérieur autour d'un cœur libre (on entre au centre).
		int n = 7, shards = 0;
		for (int i = 0; i < n; i++) {
			double a = i * Math.PI * 2 / n + r.nextFloat() * 0.5;
			double rad = 2.6 + r.nextFloat() * 1.4;
			int h = 2 + r.nextInt(4) + (rank.ordinal() >= 4 ? 1 : 0);
			double lean = 0.25 + r.nextFloat() * 0.25;
			double px = c.getX() + 0.5 + Math.cos(a) * rad, pz = c.getZ() + 0.5 + Math.sin(a) * rad;
			// L'éclat part du vrai sol (fond de l'eau compris, jusqu'à 8 blocs sous la surface) : il émerge de l'eau.
			BlockPos foot = ground(l, (int) Math.floor(px), c.getY() + 1, (int) Math.floor(pz));
			if (foot == null || c.getY() - foot.getY() > 8) continue;
			int y0 = foot.getY() + 1;
			h += c.getY() - y0;
			BlockPos last = null;
			shards++;
			for (int y = 0; y < h; y++) {
				int bx = (int) Math.floor(px + Math.cos(a) * lean * Math.max(0, y0 + y - c.getY())), bz = (int) Math.floor(pz + Math.sin(a) * lean * Math.max(0, y0 + y - c.getY()));
				BlockPos p = new BlockPos(bx, y0 + y, bz);
				put(l, saved, p, (y < h / 2 ? pal[0] : pal[1]).defaultBlockState());
				// pied épaissi
				if (y == 0) for (Direction dir : Direction.Plane.HORIZONTAL) if (r.nextFloat() < 0.5f) put(l, saved, p.relative(dir), pal[0].defaultBlockState());
				last = p;
			}
			if (last != null && rank != Gates.Rank.E)
				put(l, saved, last.above(), Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP));
		}
		// Débris en lévitation au-dessus de la faille (seulement si la faille a pris racine : pas au-dessus d'un lac profond).
		for (int i = 0; shards >= 3 && i < 4 + rank.ordinal(); i++) {
			double a = r.nextFloat() * Math.PI * 2, rad = 1.5 + r.nextFloat() * 3;
			BlockPos p = new BlockPos((int) Math.floor(c.getX() + 0.5 + Math.cos(a) * rad), c.getY() + 4 + r.nextInt(4), (int) Math.floor(c.getZ() + 0.5 + Math.sin(a) * rad));
			put(l, saved, p, pal[r.nextInt(2)].defaultBlockState());
		}
		return saved;
	}

	/** Premier bloc solide (hors fluide, feuillage, herbe) en descendant depuis y, sur 12 blocs ; null si aucun. */
	private static BlockPos ground(ServerLevel l, int x, int y, int z) {
		for (int yy = y; yy > y - 12; yy--) {
			BlockPos p = new BlockPos(x, yy, z);
			BlockState st = l.getBlockState(p);
			if (st.isSolid() && l.getFluidState(p).isEmpty() && !st.is(net.minecraft.tags.BlockTags.LEAVES)) return p;
		}
		return null;
	}

	private static void put(ServerLevel l, Map<BlockPos, BlockState> saved, BlockPos p, BlockState st) {
		BlockState cur = l.getBlockState(p);
		if (l.getBlockEntity(p) != null || cur.is(Blocks.BEDROCK)) return;
		saved.putIfAbsent(p.immutable(), cur);
		l.setBlock(p, st, 2);
	}

	/** Remet le terrain comme avant (ordre inverse, pour les blocs posés sur d'autres). */
	static void restore(ServerLevel l, Map<BlockPos, BlockState> saved) {
		if (saved == null) return;
		var keys = new java.util.ArrayList<>(saved.keySet());
		java.util.Collections.reverse(keys);
		for (BlockPos p : keys) l.setBlock(p, saved.get(p), 2);
		saved.clear();
	}
}
