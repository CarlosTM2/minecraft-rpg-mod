package com.carlostm2.rpgmod.world;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Tour de l'Astrologue : tour ronde de quatre niveaux (entrée, bibliothèque, alchimie, salle des cartes) coiffée d'une
 * terrasse d'observation à balustrade et d'un toit conique en cloche. Échelle contre le mur nord, coffres à chaque
 * étage, coffre astral (palier IV) sous la lunette.
 */
public final class Observatory {
	static final int R = 5, FLOOR = 6, FLOORS = 4;

	private Observatory() {
	}

	public static List<Runnable> steps(ServerLevel l, int x, int y, int z) {
		List<Runnable> s = new ArrayList<>();
		s.add(() -> base(l, x, y, z));
		s.add(() -> shaft(l, x, y, z));
		s.add(() -> floors(l, x, y, z));
		s.add(() -> terrace(l, x, y, z));
		s.add(() -> roof(l, x, y, z));
		s.add(() -> rooms(l, x, y, z));
		s.add(() -> clean(l, x, y, z));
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

	private static double dist(int dx, int dz) {
		return Math.sqrt(dx * dx + dz * dz);
	}

	// ------------------------------------------------------------------ socle

	private static void base(ServerLevel l, int cx, int y, int cz) {
		// Génère d'abord les tronçons voisins : leurs arbres débordent sinon plus tard dans la tour.
		for (int gx = (cx - 32) >> 4; gx <= (cx + 32) >> 4; gx++)
			for (int gz = (cz - 32) >> 4; gz <= (cz + 32) >> 4; gz++) l.getChunk(gx, gz);
		int out = R + 3;
		for (int dx = -out - 2; dx <= out + 2; dx++)
			for (int dz = -out - 2; dz <= out + 2; dz++) {
				double d = dist(dx, dz);
				if (d > out + 2.5) continue;
				int x = cx + dx, z = cz + dz;
				for (int yy = y; yy <= y + FLOOR * FLOORS + 16; yy++) {
					BlockPos p = new BlockPos(x, yy, z);
					if (!l.getBlockState(p).isAir()) l.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
				}
				if (d > out + 0.5) continue;
				for (int yy = y - 10; yy < y; yy++) {
					BlockPos p = new BlockPos(x, yy, z);
					var cur = l.getBlockState(p);
					if (cur.isAir() || cur.canBeReplaced() || cur.is(Blocks.WATER) || yy >= y - 3) l.setBlock(p, Blocks.COBBLED_DEEPSLATE.defaultBlockState(), 2);
				}
				// plinthe : un anneau de marches autour de la tour, dallage de pierre
				if (d > R + 1.5) set(l, x, y, z, stair(Blocks.STONE_BRICK_STAIRS, BuildKit.out(dx, dz).getOpposite(), false));
				else set(l, x, y - 1, z, BuildKit.noise(x, y, z) < 0.3 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS);
			}
		BuildKit.skirt(l, cx - R - 3, cz - R - 3, cx + R + 3, cz + R + 3, y - 1, 5);
	}

	// ------------------------------------------------------------------ fût

	private static void shaft(ServerLevel l, int cx, int y, int cz) {
		Block[] pal = {Blocks.MOSSY_STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.ANDESITE, Blocks.POLISHED_ANDESITE, Blocks.CALCITE, Blocks.SMOOTH_QUARTZ};
		int top = y + FLOOR * FLOORS;
		for (int dx = -R - 1; dx <= R + 1; dx++)
			for (int dz = -R - 1; dz <= R + 1; dz++) {
				if (!BuildKit.onRing(dx, dz, R)) continue;
				int x = cx + dx, z = cz + dz;
				double a = Math.atan2(dz, dx);
				for (int yy = y; yy < top; yy++) {
					int f = (yy - y) / FLOOR, k = (yy - y) % FLOOR;
					// fenêtres étroites : 2 de haut, quatre par étage, décalées d'un huitième de tour à chaque étage
					double wa = a - f * Math.PI / 4;
					boolean win = (k == 2 || k == 3) && Math.abs(Math.sin(wa * 2)) < 0.17 && f > 0 && !(dz < 0 && Math.abs(dx) <= 1);
					boolean door = f == 0 && dz > 0 && Math.abs(dx) <= 0 && k >= 0 && k <= 2;
					if (door) {
						set(l, x, yy, z, Blocks.AIR);
						continue;
					}
					if (win) {
						set(l, x, yy, z, Blocks.GLASS_PANE);
						continue;
					}
					set(l, x, yy, z, BuildKit.grad(pal, x, yy, z, (yy - y) / (double) (top - y), 1.6));
				}
				// cordons : un anneau d'escaliers à l'envers en saillie à chaque plancher
			}
		for (int f = 1; f <= FLOORS; f++) {
			int yy = y + f * FLOOR - 1;
			for (int dx = -R - 1; dx <= R + 1; dx++)
				for (int dz = -R - 1; dz <= R + 1; dz++)
					if (BuildKit.onRing(dx, dz, R + 1) && f < FLOORS)
						set(l, cx + dx, yy, cz + dz, stair(Blocks.STONE_BRICK_STAIRS, BuildKit.out(dx, dz).getOpposite(), true));
		}
		// porte : arc et lanterne sur chaîne
		set(l, cx, y + 3, cz + R, Blocks.CHISELED_STONE_BRICKS);
		set(l, cx - 1, y + 2, cz + R, stair(Blocks.STONE_BRICK_STAIRS, Direction.EAST, true));
		set(l, cx + 1, y + 2, cz + R, stair(Blocks.STONE_BRICK_STAIRS, Direction.WEST, true));
		set(l, cx, y + 3, cz + R + 1, Blocks.IRON_CHAIN);
		set(l, cx, y + 2, cz + R + 1, Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
		Caves.label(l, cx + 0.5, y + 4.6, cz + R + 1.5, Component.literal("Tour de l'Astrologue").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD), "rpgmod_observatoire");
	}

	// ------------------------------------------------------------------ planchers et échelle

	private static void floors(ServerLevel l, int cx, int y, int cz) {
		for (int f = 0; f <= FLOORS; f++) {
			int yy = y + f * FLOOR - 1;
			for (int dx = -R + 1; dx <= R - 1; dx++)
				for (int dz = -R + 1; dz <= R - 1; dz++) {
					if (!BuildKit.inCircle(dx, dz, R - 1)) continue;
					boolean hole = f > 0 && dx == 0 && (dz == -R + 1);
					if (hole) continue;
					Block b = f == 0 ? (dist(dx, dz) < 1.6 ? Blocks.CHISELED_STONE_BRICKS : Blocks.POLISHED_ANDESITE)
							: Math.abs(dx) == 0 || Math.abs(dz) == 0 ? Blocks.DARK_OAK_PLANKS : Blocks.SPRUCE_PLANKS;
					set(l, cx + dx, yy, cz + dz, b);
				}
		}
		// échelle contre le mur nord, du rez-de-chaussée à la terrasse
		for (int yy = y; yy < y + FLOOR * FLOORS; yy++)
			set(l, cx, yy, cz - R + 1, Interiors.prop(Blocks.LADDER.defaultBlockState(), "facing", "south"));
		// lanterne suspendue au centre de chaque étage
		for (int f = 1; f <= FLOORS; f++) {
			set(l, cx, y + f * FLOOR - 2, cz, Blocks.IRON_CHAIN);
			set(l, cx, y + f * FLOOR - 3, cz, Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
		}
		// poutres sous chaque plancher (le long de l'axe est-ouest)
		for (int f = 1; f <= FLOORS; f++)
			for (int dx = -R + 1; dx <= R - 1; dx++)
				for (int dz : new int[]{-2, 2})
					if (BuildKit.inCircle(dx, dz, R - 1)) set(l, cx + dx, y + f * FLOOR - 2, cz + dz, Interiors.prop(Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState(), "axis", "x"));
	}

	// ------------------------------------------------------------------ terrasse

	private static void terrace(ServerLevel l, int cx, int y, int cz) {
		int ty = y + FLOOR * FLOORS;
		for (int dx = -R - 2; dx <= R + 2; dx++)
			for (int dz = -R - 2; dz <= R + 2; dz++) {
				double d = dist(dx, dz);
				if (d > R + 2.45) continue;
				int x = cx + dx, z = cz + dz;
				set(l, x, ty - 1, z, d > R + 0.5 ? Blocks.POLISHED_DEEPSLATE : (dx == 0 && dz == -R + 1 ? Blocks.AIR : Blocks.SMOOTH_STONE));
				if (BuildKit.onRing(dx, dz, R + 2)) {
					set(l, x, ty - 2, z, stair(Blocks.DEEPSLATE_BRICK_STAIRS, BuildKit.out(dx, dz).getOpposite(), true));
					set(l, x, ty, z, Blocks.DEEPSLATE_BRICK_WALL);
				}
			}
		// colonnettes du toit
		for (int k = 0; k < 8; k++) {
			double a = k * Math.PI / 4 + Math.PI / 8;
			int x = cx + (int) Math.round(Math.cos(a) * (R + 1)), z = cz + (int) Math.round(Math.sin(a) * (R + 1));
			for (int yy = ty; yy < ty + 4; yy++) set(l, x, yy, z, yy == ty ? Blocks.POLISHED_DEEPSLATE : Blocks.DEEPSLATE_TILE_WALL);
			set(l, x, ty + 1, z, Blocks.DEEPSLATE_TILE_WALL);
		}
	}

	// ------------------------------------------------------------------ toit conique en cloche

	private static void roof(ServerLevel l, int cx, int y, int cz) {
		int ry = y + FLOOR * FLOORS + 4;
		int steps = 9;
		double R0 = R + 3;
		for (int k = 0; k <= steps; k++) {
			double rr = R0 * Math.pow(1 - k / (double) steps, 1.5);
			for (int dx = -R - 3; dx <= R + 3; dx++)
				for (int dz = -R - 3; dz <= R + 3; dz++) {
					double d = dist(dx, dz);
					if (d > rr + 0.45) continue;
					boolean edge = d > rr - 1.4;
					if (!edge && k > 0) continue;
					if (k == 0 && !edge) set(l, cx + dx, ry, cz + dz, Blocks.DARK_OAK_PLANKS);
					else set(l, cx + dx, ry + k, cz + dz, stair(Blocks.DEEPSLATE_TILE_STAIRS, BuildKit.out(dx, dz).getOpposite(), false));
					if (k == 0 && edge) set(l, cx + dx, ry - 1, cz + dz, stair(Blocks.DEEPSLATE_TILE_STAIRS, BuildKit.out(dx, dz).getOpposite(), true));
				}
		}
		set(l, cx, ry + steps + 1, cz, Blocks.DEEPSLATE_TILE_WALL);
		set(l, cx, ry + steps + 2, cz, Blocks.END_ROD);
		// lustre sous le toit
		set(l, cx, ry - 1, cz, Blocks.IRON_CHAIN);
		set(l, cx, ry - 2, cz, Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
	}

	/** Retire feuilles et bûches tombées dans la tour et sur la terrasse. */
	private static void clean(ServerLevel l, int cx, int y, int cz) {
		for (int dx = -R - 3; dx <= R + 3; dx++)
			for (int dz = -R - 3; dz <= R + 3; dz++)
				for (int yy = y; yy <= y + FLOOR * FLOORS + 14; yy++) {
					BlockPos p = new BlockPos(cx + dx, yy, cz + dz);
					var st = l.getBlockState(p);
					if (st.is(net.minecraft.tags.BlockTags.LEAVES) || (st.is(net.minecraft.tags.BlockTags.LOGS) && !st.is(Blocks.STRIPPED_DARK_OAK_LOG)))
						l.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
				}
	}

	// ------------------------------------------------------------------ pièces

	private static void rooms(ServerLevel l, int cx, int y, int cz) {
		RandomSource r = RandomSource.create(cx * 7L + cz);
		BlockState lit = Interiors.prop(Interiors.prop(Blocks.CANDLE.defaultBlockState(), "candles", "3"), "lit", "true");
		// Rez-de-chaussée : réserve (tonneaux, coffre II).
		set(l, cx - 3, y, cz - 1, Blocks.BARREL);
		set(l, cx - 3, y, cz, Blocks.BARREL);
		set(l, cx - 3, y + 1, cz, lit);
		Caves.lootChest(l, new BlockPos(cx + 3, y, cz - 1), 2, Direction.WEST, r);
		set(l, cx + 3, y, cz + 1, Blocks.DECORATED_POT);
		// 1er : bibliothèque (étagères contre le mur, lutrin).
		int y1 = y + FLOOR;
		for (int dx = -R + 1; dx <= R - 1; dx++)
			for (int dz = -R + 1; dz <= R - 1; dz++)
				if (BuildKit.onRing(dx, dz, R - 1) && !(dx == 0 && dz < 0) && Math.abs(dx) + Math.abs(dz) > 2)
					for (int h = 0; h < 2; h++)
						set(l, cx + dx, y1 + h, cz + dz, (BuildKit.noise(cx + dx, y1 + h, cz + dz) < 0.25 ? Blocks.CHISELED_BOOKSHELF : Blocks.BOOKSHELF));
		set(l, cx, y1, cz + 1, Interiors.prop(Blocks.LECTERN.defaultBlockState(), "facing", "north"));
		set(l, cx + 1, y1, cz, Blocks.SPRUCE_SLAB.defaultBlockState());
		set(l, cx + 1, y1 + 1, cz, lit);
		// 2e : alchimie.
		int y2 = y + FLOOR * 2;
		set(l, cx + 2, y2, cz + 2, Blocks.BREWING_STAND);
		set(l, cx - 2, y2, cz + 2, Blocks.WATER_CAULDRON.defaultBlockState());
		set(l, cx + 3, y2, cz, Blocks.SMOKER);
		set(l, cx - 3, y2, cz, Blocks.BARREL);
		set(l, cx - 3, y2 + 1, cz, lit);
		Caves.lootChest(l, new BlockPos(cx, y2, cz + 3), 2, Direction.NORTH, r);
		// 3e : salle des cartes (table de cartographie, coffre III).
		int y3 = y + FLOOR * 3;
		set(l, cx, y3, cz, Blocks.CARTOGRAPHY_TABLE);
		for (Direction d : new Direction[]{Direction.EAST, Direction.WEST}) set(l, cx + d.getStepX() * 2, y3, cz, stair(Blocks.SPRUCE_STAIRS, d, false));
		Caves.lootChest(l, new BlockPos(cx - 3, y3, cz + 1), 3, Direction.EAST, r);
		set(l, cx + 3, y3, cz + 1, Blocks.DECORATED_POT);
		// Terrasse : lunette sur trépied et coffre astral.
		int ty = y + FLOOR * FLOORS;
		set(l, cx + 2, ty, cz + 2, Blocks.POLISHED_BLACKSTONE_WALL);
		set(l, cx + 2, ty + 1, cz + 2, Interiors.prop(Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState(), "axis", "z"));
		set(l, cx + 2, ty + 1, cz + 3, Blocks.TINTED_GLASS);
		set(l, cx + 2, ty + 1, cz + 1, Blocks.AMETHYST_BLOCK);
		Caves.lootChest(l, new BlockPos(cx - 2, ty, cz + 2), 4, Direction.EAST, r);
	}
}
