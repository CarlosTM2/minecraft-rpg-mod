package com.carlostm2.rpgmod.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Random;

/**
 * Parties souterraines des bâtiments : un bâtiment ne s'arrête pas au sol. Sous la maison, une cave voûtée en
 * berceau (arcs en escaliers renversés sur des piliers, murs de pierre usée, sol de dalles), éclairée de lanternes,
 * remplie selon l'usage : cellier (tonneaux couchés en rangées, jarres), salle forte (coffres du trésor derrière une
 * grille), cave de taverne (fûts et tables). On y descend par une trappe et une échelle depuis le rez-de-chaussée.
 */
public final class Underground {
	private Underground() {
	}

	public enum Kind { CELLIER, TAVERNE, SALLE_FORTE }

	private static void set(ServerLevel l, int x, int y, int z, BlockState s) {
		l.setBlock(new BlockPos(x, y, z), s, 2);
	}

	private static void set(ServerLevel l, int x, int y, int z, Block b) {
		set(l, x, y, z, b.defaultBlockState());
	}

	private static BlockState stair(Block b, Direction f, boolean top) {
		return Interiors.prop(Interiors.prop(b.defaultBlockState(), "facing", f.getSerializedName()), "half", top ? "top" : "bottom");
	}

	/**
	 * Cave sous l'emprise x0..x1, z0..z1 ; {@code floorY} = niveau du sol du rez-de-chaussée (première case d'air).
	 * {@code hatchX, hatchZ} : case du rez-de-chaussée où percer la trappe d'accès (elle doit être libre).
	 */
	public static void cellar(ServerLevel l, int x0, int z0, int x1, int z1, int floorY, int hatchX, int hatchZ, Kind kind, long seed) {
		Random r = new Random(seed);
		int H = 4; // hauteur libre sous la clé de voûte
		int y0 = floorY - 2 - H; // sol de la cave
		boolean alongX = x1 - x0 >= z1 - z0; // la voûte court dans le sens long
		for (int x = x0 - 1; x <= x1 + 1; x++)
			for (int z = z0 - 1; z <= z1 + 1; z++)
				for (int y = y0 - 1; y <= floorY - 2; y++) {
					boolean shell = x < x0 || x > x1 || z < z0 || z > z1 || y == y0 - 1;
					// coupe transversale de la voûte : les angles hauts restent pleins (berceau)
					int across = alongX ? Math.min(z - z0, z1 - z) : Math.min(x - x0, x1 - x);
					int top = y0 + H - 1;
					boolean vault = !shell && y >= top && across == 0 || !shell && y > top;
					BlockState st;
					if (shell || vault) {
						float n = r.nextFloat();
						st = (y == y0 - 1 ? (n < 0.15f ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS)
								: n < 0.25f ? Blocks.MOSSY_STONE_BRICKS : n < 0.4f ? Blocks.CRACKED_STONE_BRICKS : n < 0.5f ? Blocks.COBBLESTONE : Blocks.STONE_BRICKS).defaultBlockState();
					} else st = Blocks.AIR.defaultBlockState();
					set(l, x, y, z, st);
				}
		// Naissance de la voûte : escaliers renversés le long des murs longs, sous la ligne de clé.
		int top = y0 + H - 1;
		if (alongX)
			for (int x = x0; x <= x1; x++) {
				set(l, x, top, z0, stair(Blocks.STONE_BRICK_STAIRS, Direction.NORTH, true));
				set(l, x, top, z1, stair(Blocks.STONE_BRICK_STAIRS, Direction.SOUTH, true));
			}
		else
			for (int z = z0; z <= z1; z++) {
				set(l, x0, top, z, stair(Blocks.STONE_BRICK_STAIRS, Direction.WEST, true));
				set(l, x1, top, z, stair(Blocks.STONE_BRICK_STAIRS, Direction.EAST, true));
			}
		// Arcs doubleaux tous les 3 blocs : piliers contre les murs et arc en escaliers.
		int len = alongX ? x1 - x0 : z1 - z0;
		for (int k = 2; k < len - 1; k += 3) {
			for (int side = 0; side < 2; side++) {
				int px = alongX ? x0 + k : side == 0 ? x0 : x1, pz = alongX ? (side == 0 ? z0 : z1) : z0 + k;
				for (int y = y0; y < top; y++) set(l, px, y, pz, Blocks.CHISELED_STONE_BRICKS);
			}
		}
		// Sol en dalles de pierre, rigole au milieu.
		for (int x = x0; x <= x1; x++)
			for (int z = z0; z <= z1; z++) set(l, x, y0 - 1, z, (alongX ? z == (z0 + z1) / 2 : x == (x0 + x1) / 2) ? Blocks.POLISHED_ANDESITE : Blocks.STONE_BRICKS);
		// Accès : trappe dans le plancher du rez-de-chaussée, échelle jusqu'au sol de la cave.
		set(l, hatchX, floorY - 1, hatchZ, Interiors.prop(Interiors.prop(Blocks.SPRUCE_TRAPDOOR.defaultBlockState(), "half", "top"), "facing", "north"));
		Direction ladderFace = Direction.SOUTH;
		for (int y = y0; y <= floorY - 2; y++) {
			set(l, hatchX, y, hatchZ, Interiors.prop(Blocks.LADDER.defaultBlockState(), "facing", ladderFace.getSerializedName()));
			set(l, hatchX, y, hatchZ - 1, Blocks.STONE_BRICKS); // support de l'échelle
		}
		// Lanternes accrochées aux clés de voûte.
		int mid = alongX ? (z0 + z1) / 2 : (x0 + x1) / 2;
		for (int k = 1; k < len; k += 4) {
			int lx = alongX ? x0 + k : mid, lz = alongX ? mid : z0 + k;
			set(l, lx, top, lz, Blocks.IRON_CHAIN);
			set(l, lx, top - 1, lz, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		}
		// Contenu selon l'usage, le long des murs longs (en laissant l'échelle libre).
		for (int k = 0; k <= len; k++) {
			for (int side = 0; side < 2; side++) {
				int x = alongX ? x0 + k : side == 0 ? x0 : x1, z = alongX ? (side == 0 ? z0 : z1) : z0 + k;
				if (Math.abs(x - hatchX) + Math.abs(z - hatchZ) <= 1) continue;
				if (!l.getBlockState(new BlockPos(x, y0, z)).isAir()) continue; // pilier
				Direction in = alongX ? (side == 0 ? Direction.SOUTH : Direction.NORTH) : (side == 0 ? Direction.EAST : Direction.WEST);
				switch (kind) {
					case CELLIER -> {
						// Tonneaux couchés sur deux rangs, jarres au-dessus.
						set(l, x, y0, z, Interiors.prop(Blocks.BARREL.defaultBlockState(), "facing", in.getSerializedName()));
						Stash.fill(l, new BlockPos(x, y0, z), Stash.Theme.CUISINE, 0.35f);
						if (r.nextFloat() < 0.6f) set(l, x, y0 + 1, z, Interiors.prop(Blocks.BARREL.defaultBlockState(), "facing", in.getSerializedName()));
						else if (r.nextFloat() < 0.5f) set(l, x, y0 + 1, z, Blocks.DECORATED_POT);
					}
					case TAVERNE -> {
						set(l, x, y0, z, Interiors.prop(Blocks.BARREL.defaultBlockState(), "facing", in.getSerializedName()));
						set(l, x, y0 + 1, z, Interiors.prop(Blocks.BARREL.defaultBlockState(), "facing", in.getSerializedName()));
						if (r.nextFloat() < 0.4f) Stash.fill(l, new BlockPos(x, y0, z), Stash.Theme.TAVERNE, 1f);
					}
					case SALLE_FORTE -> {
						if (k % 2 == 0) {
							set(l, x, y0, z, Interiors.prop(Blocks.CHEST.defaultBlockState(), "facing", in.getSerializedName()));
							Stash.fill(l, new BlockPos(x, y0, z), Stash.Theme.TRESOR, 0.5f);
						} else set(l, x, y0, z, r.nextBoolean() ? Blocks.GOLD_BLOCK : Blocks.DECORATED_POT);
					}
				}
			}
		}
		if (kind == Kind.TAVERNE) {
			// Table de dégustation au centre.
			int cx = (x0 + x1) / 2, cz = (z0 + z1) / 2;
			set(l, cx, y0, cz, Interiors.prop(Blocks.SPRUCE_SLAB.defaultBlockState(), "type", "top"));
			set(l, cx, y0 + 1, cz, Interiors.prop(Blocks.CANDLE.defaultBlockState(), "lit", "true"));
		}
		if (kind == Kind.SALLE_FORTE) {
			// Grille de fer qui ferme la salle côté échelle.
			for (int z = z0; z <= z1; z++)
				for (int y = y0; y < top; y++)
					if (alongX && Math.abs(hatchX - (x0 + 2)) > 0) set(l, x0 + 2, y, z, Blocks.IRON_BARS);
		}
		// Toiles d'araignée dans quelques angles du haut.
		for (int i = 0; i < 3; i++) {
			int x = r.nextBoolean() ? x0 : x1, z = r.nextBoolean() ? z0 : z1;
			if (l.getBlockState(new BlockPos(x, top - 1, z)).isAir()) set(l, x, top - 1, z, Blocks.COBWEB);
		}
	}
}
