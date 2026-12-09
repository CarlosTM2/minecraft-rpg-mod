package com.carlostm2.rpgmod.kingdom;

import com.carlostm2.rpgmod.world.BuildKit;
import com.carlostm2.rpgmod.world.Interiors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Faubourgs des capitales : un chemin circulaire autour des remparts et une couronne de maisons propres à chaque
 * peuple (le secteur est est laissé à la merveille).
 * <ul>
 * <li>Elfes : maisons-arbres (tronc, plateforme à garde-corps, logis de bouleau sous un dôme de feuillage).</li>
 * <li>Orcs : huttes rondes en briques de boue et rondins, toit conique de chaume, crâne au faîte, feu de camp.</li>
 * <li>Nains : maisons basses de pierre à toit de gazon, porte en arc, cheminée, enclume.</li>
 * <li>Draconides : maisons à toit-terrasse de grès rouge, tourelle d'angle à flèche dorée, braseros.</li>
 * <li>Ombrelins : maisons hautes et étroites de pierre noire, toit très pentu, vitraux sombres, lanternes d'âme.</li>
 * </ul>
 */
public final class Suburbs {
	static final int RING = 39, HOUSES = 10, RADIUS = 50;

	private final ServerLevel l;
	private final RandomSource r;
	private int hx, hy, hz;
	private Direction f; // vers la capitale (façade)

	private Suburbs(ServerLevel l, RandomSource r) {
		this.l = l;
		this.r = r;
	}

	public static void build(ServerLevel l, Kingdom k, BlockPos capital) {
		Suburbs s = new Suburbs(l, RandomSource.create(capital.asLong() ^ 0x5B5BL));
		int cx = capital.getX(), cz = capital.getZ();
		for (int gx = (cx - RADIUS - 12) >> 4; gx <= (cx + RADIUS + 12) >> 4; gx++)
			for (int gz = (cz - RADIUS - 12) >> 4; gz <= (cz + RADIUS + 12) >> 4; gz++) l.getChunk(gx, gz);
		s.ringRoad(cx, cz);
		for (int i = 0; i < HOUSES; i++) {
			double a = i * 2 * Math.PI / HOUSES + Math.PI / HOUSES;
			if (Math.cos(a) > 0.75) continue; // secteur est : la merveille
			int x = cx + (int) Math.round(Math.cos(a) * RADIUS), z = cz + (int) Math.round(Math.sin(a) * RADIUS);
			s.house(k, x, z, cx, cz);
		}
	}

	// ------------------------------------------------------------------ outils

	private void set(int x, int yy, int z, BlockState st) {
		// coordonnées locales tournées : x vers la droite de la façade, z vers l'arrière (la façade est en z = -D)
		int wx, wz;
		switch (f) {
			case NORTH -> { wx = x; wz = z; }
			case SOUTH -> { wx = -x; wz = -z; }
			case EAST -> { wx = -z; wz = x; }
			default -> { wx = z; wz = -x; } // WEST
		}
		l.setBlock(new BlockPos(hx + wx, hy + yy, hz + wz), rotate(st), 2);
	}

	private void set(int x, int yy, int z, Block b) {
		set(x, yy, z, b.defaultBlockState());
	}

	/** Tourne les blocs orientés (escaliers, échelles, portes…) avec la maison. */
	private BlockState rotate(BlockState st) {
		var rot = switch (f) {
			case NORTH -> net.minecraft.world.level.block.Rotation.NONE;
			case SOUTH -> net.minecraft.world.level.block.Rotation.CLOCKWISE_180;
			case EAST -> net.minecraft.world.level.block.Rotation.CLOCKWISE_90;
			default -> net.minecraft.world.level.block.Rotation.COUNTERCLOCKWISE_90;
		};
		return st.rotate(rot);
	}

	private BlockState stair(Block b, Direction facing, boolean top) {
		return Interiors.prop(Interiors.prop(b.defaultBlockState(), "facing", facing.getSerializedName()), "half", top ? "top" : "bottom");
	}

	private BlockState axis(Block b, String a) {
		return Interiors.prop(b.defaultBlockState(), "axis", a);
	}

	private BlockState leaves(Block b) {
		return Interiors.prop(b.defaultBlockState(), "persistent", "true");
	}

	private BlockState hanging() {
		return Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true);
	}

	private void ringRoad(int cx, int cz) {
		for (int dx = -RING - 2; dx <= RING + 2; dx++)
			for (int dz = -RING - 2; dz <= RING + 2; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (Math.abs(d - RING) > 1.3) continue;
				int x = cx + dx, z = cz + dz;
				int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
				BlockPos p = new BlockPos(x, y, z);
				var st = l.getBlockState(p);
				if (!(st.is(Blocks.GRASS_BLOCK) || st.is(Blocks.DIRT) || st.is(Blocks.SAND) || st.is(Blocks.SNOW_BLOCK) || st.is(Blocks.COARSE_DIRT)
						|| st.is(Blocks.PODZOL) || st.is(Blocks.STONE) || st.is(Blocks.RED_SAND) || st.is(Blocks.MYCELIUM))) continue;
				double n = BuildKit.noise(x, y, z);
				l.setBlock(p, (n < 0.55 ? Blocks.DIRT_PATH : n < 0.8 ? Blocks.COARSE_DIRT : Blocks.GRAVEL).defaultBlockState(), 2);
				var above = l.getBlockState(p.above());
				if (!above.isAir() && above.canBeReplaced()) l.setBlock(p.above(), Blocks.AIR.defaultBlockState(), 2);
			}
	}

	private void house(Kingdom k, int x, int z, int cx, int cz) {
		hx = x;
		hz = z;
		hy = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		// pas de maison sur l'eau (elle finirait sur un îlot carré)
		for (int a = -5; a <= 5; a += 5)
			for (int b = -5; b <= 5; b += 5) {
				int h = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + a, z + b);
				if (l.getBlockState(new BlockPos(x + a, h - 1, z + b)).is(Blocks.WATER)) return;
			}
		int ddx = cx - x, ddz = cz - z;
		// la façade (z local négatif) regarde la capitale
		f = Math.abs(ddx) >= Math.abs(ddz) ? (ddx > 0 ? Direction.EAST : Direction.WEST) : (ddz > 0 ? Direction.NORTH : Direction.SOUTH);
		// terrain : dégagé et aplani (7 × 7 autour), talus
		for (int a = -6; a <= 6; a++)
			for (int b = -6; b <= 6; b++) {
				for (int yy = 0; yy <= 16; yy++) {
					BlockPos p = new BlockPos(hx + a, hy + yy, hz + b);
					if (!l.getBlockState(p).isAir()) l.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
				}
				for (int yy = -4; yy < 0; yy++) {
					BlockPos p = new BlockPos(hx + a, hy + yy, hz + b);
					var cur = l.getBlockState(p);
					if (cur.isAir() || cur.canBeReplaced() || cur.is(Blocks.WATER)) l.setBlock(p, (yy == -1 ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState(), 2);
				}
			}
		BuildKit.skirt(l, hx - 6, hz - 6, hx + 6, hz + 6, hy - 1, 4);
		switch (k) {
			case SYLVAELLE -> elf();
			case GOR_THAK -> orc();
			case KHAZ_DURIM -> dwarf();
			case PYRRHOS -> draconid();
			case UMBRA -> shadow();
			default -> {
			}
		}
		// allée jusqu'au chemin circulaire
		for (int k2 = 5; k2 <= 12; k2++) {
			int px = hx + f.getStepX() * k2, pz = hz + f.getStepZ() * k2;
			int py = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, px, pz) - 1;
			BlockPos p = new BlockPos(px, py, pz);
			var st = l.getBlockState(p);
			if (st.is(Blocks.GRASS_BLOCK) || st.is(Blocks.DIRT) || st.is(Blocks.SAND) || st.is(Blocks.SNOW_BLOCK) || st.is(Blocks.RED_SAND))
				l.setBlock(p, Blocks.DIRT_PATH.defaultBlockState(), 2);
		}
	}

	// ------------------------------------------------------------------ elfes : maison-arbre

	private void elf() {
		int P = 6;
		for (int yy = -1; yy < P + 5; yy++) set(0, yy, 0, axis(Blocks.OAK_WOOD, "y"));
		for (Direction d : Direction.Plane.HORIZONTAL) {
			set(d.getStepX(), 0, d.getStepZ(), axis(Blocks.OAK_WOOD, "y"));
			set(d.getStepX() * 2, -1, d.getStepZ() * 2, axis(Blocks.OAK_WOOD, "y"));
		}
		// échelle côté façade
		for (int yy = 1; yy <= P; yy++) set(0, yy, -1, Interiors.prop(Blocks.LADDER.defaultBlockState(), "facing", "north"));
		// plateforme ronde
		for (int a = -4; a <= 4; a++)
			for (int b = -4; b <= 4; b++) {
				double d = Math.sqrt(a * a + b * b);
				if (d > 4.4) continue;
				if (!(a == 0 && b == -1)) set(a, P, b, Blocks.BIRCH_PLANKS);
				if (d > 3.5) {
					set(a, P + 1, b, Blocks.BIRCH_FENCE);
					set(a, P - 1, b, stair(Blocks.BIRCH_STAIRS, BuildKit.out(a, b).getOpposite(), true));
				}
			}
		// logis 5 × 5
		for (int a = -2; a <= 2; a++)
			for (int b = -1; b <= 3; b++)
				for (int yy = P + 1; yy <= P + 3; yy++) {
					boolean wall = Math.abs(a) == 2 || b == -1 || b == 3;
					boolean door = b == -1 && a == 1 && yy <= P + 2;
					boolean win = yy == P + 2 && (a == 0 && b == 3 || Math.abs(a) == 2 && b == 1);
					if (a == 0 && b == 0) continue; // tronc
					set(a, yy, b, !wall || door ? Blocks.AIR.defaultBlockState() : win ? Blocks.GLASS_PANE.defaultBlockState()
							: (Math.abs(a) == 2 && (b == -1 || b == 3) ? axis(Blocks.STRIPPED_BIRCH_LOG, "y") : Blocks.BIRCH_PLANKS.defaultBlockState()));
				}
		// dôme de feuillage (persistant) et lumières
		for (int a = -5; a <= 5; a++)
			for (int b = -4; b <= 6; b++)
				for (int dy = 0; dy <= 4; dy++) {
					double e = (a * a) / 25.0 + ((b - 1) * (b - 1)) / 25.0 + (dy * dy) / 16.0;
					if (e > 1 || e < 0.45) continue;
					double n = BuildKit.noise(hx + a, hy + dy, hz + b);
					set(a, P + 4 + dy, b, n < 0.07 ? Blocks.SHROOMLIGHT.defaultBlockState() : leaves(n < 0.5 ? Blocks.AZALEA_LEAVES : Blocks.FLOWERING_AZALEA_LEAVES));
				}
		set(3, P - 1, -3, hanging());
		set(-3, P - 1, 3, hanging());
		set(-1, P + 1, 2, Blocks.BARREL);
	}

	// ------------------------------------------------------------------ orcs : hutte ronde

	private void orc() {
		int R = 3;
		for (int a = -R; a <= R; a++)
			for (int b = -R; b <= R; b++) {
				double d = Math.sqrt(a * a + b * b);
				if (d > R + 0.45) continue;
				set(a, -1, b, Blocks.PACKED_MUD);
				if (d < R - 0.5) continue;
				for (int yy = 0; yy <= 2; yy++) {
					boolean door = b < 0 && Math.abs(a) <= 0 && yy <= 1;
					boolean post = Math.abs(a) == Math.abs(b) || a == 0 || b == 0;
					set(a, yy, b, door ? Blocks.AIR.defaultBlockState() : post ? axis(Blocks.SPRUCE_LOG, "y") : Blocks.MUD_BRICKS.defaultBlockState());
				}
			}
		// toit conique de chaume
		for (int k = 0; k <= 4; k++) {
			double rr = R + 1.4 - k * 1.05;
			for (int a = -R - 2; a <= R + 2; a++)
				for (int b = -R - 2; b <= R + 2; b++) {
					double d = Math.sqrt(a * a + b * b);
					if (d > rr + 0.5 || d < rr - 1.2 && k < 4) continue;
					set(a, 3 + k, b, Blocks.HAY_BLOCK);
				}
		}
		set(0, 8, 0, Blocks.SPRUCE_FENCE);
		set(0, 9, 0, Blocks.SKELETON_SKULL);
		// défenses d'os de part et d'autre de la porte
		set(-1, 0, -R - 1, Blocks.BONE_BLOCK);
		set(1, 0, -R - 1, Blocks.BONE_BLOCK);
		set(-1, 1, -R - 1, Blocks.BONE_BLOCK);
		set(1, 1, -R - 1, Blocks.BONE_BLOCK);
		set(3, 0, -4, Blocks.CAMPFIRE);
		set(-3, 0, -4, Blocks.HAY_BLOCK);
		set(1, 0, 1, Blocks.BARREL);
		set(-1, 0, 1, Blocks.SMOKER);
		set(0, 2, 0, hanging());
	}

	// ------------------------------------------------------------------ nains : maison de pierre au toit de gazon

	private void dwarf() {
		int W = 3, D = 3;
		for (int a = -W; a <= W; a++)
			for (int b = -D; b <= D; b++) {
				set(a, -1, b, Blocks.POLISHED_ANDESITE);
				boolean wall = Math.abs(a) == W || Math.abs(b) == D;
				for (int yy = 0; yy <= 2; yy++) {
					boolean door = b == -D && a == 0 && yy <= 1;
					boolean win = yy == 1 && wall && (Math.abs(a) == W && b == 0 || b == D && a == 0);
					set(a, yy, b, !wall || door ? Blocks.AIR.defaultBlockState() : win ? Blocks.GLASS_PANE.defaultBlockState()
							: (Math.abs(a) == W && Math.abs(b) == D ? Blocks.POLISHED_DEEPSLATE : yy == 0 ? Blocks.COBBLED_DEEPSLATE : Blocks.STONE_BRICKS).defaultBlockState());
				}
			}
		// porte en arc : encadrement
		set(-1, 0, -D - 1, Blocks.STONE_BRICK_WALL);
		set(1, 0, -D - 1, Blocks.STONE_BRICK_WALL);
		set(-1, 1, -D - 1, Blocks.STONE_BRICK_WALL);
		set(1, 1, -D - 1, Blocks.STONE_BRICK_WALL);
		set(0, 2, -D - 1, stair(Blocks.STONE_BRICK_STAIRS, Direction.SOUTH, true));
		set(-1, 2, -D - 1, stair(Blocks.STONE_BRICK_STAIRS, Direction.EAST, true));
		set(1, 2, -D - 1, stair(Blocks.STONE_BRICK_STAIRS, Direction.WEST, true));
		// toit de gazon à deux pans (faîtage avant-arrière), débord
		for (int k = 0; k <= W + 1; k++)
			for (int b = -D - 1; b <= D + 1; b++) {
				int yy = 3 + k;
				if (k == W + 1) {
					set(0, yy, b, Blocks.MOSS_BLOCK);
					continue;
				}
				set(-W - 1 + k, yy, b, k == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.GRASS_BLOCK);
				set(W + 1 - k, yy, b, k == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.GRASS_BLOCK);
				for (int a = -W + k; a <= W - k; a++) if (Math.abs(b) == D + 1 || Math.abs(b) == D) set(a, yy, b, Math.abs(b) == D + 1 ? Blocks.AIR : Blocks.STONE_BRICKS);
				for (int a = -W + k; a <= W - k; a++) if (Math.abs(b) < D) set(a, yy, b, Blocks.AIR);
			}
		// cheminée et forge de maison
		for (int yy = 0; yy <= 7; yy++) set(W - 1, yy, D - 1, yy < 3 ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState());
		set(W - 1, 8, D - 1, Blocks.CAMPFIRE);
		set(-2, 0, 2, Blocks.BLAST_FURNACE);
		set(3, 0, -5, Blocks.ANVIL);
		set(-3, 0, -5, Blocks.BARREL);
		set(0, 2, 0, hanging());
	}

	// ------------------------------------------------------------------ draconides : toit-terrasse et tourelle

	private void draconid() {
		int W = 3, D = 3, H = 4;
		for (int a = -W; a <= W; a++)
			for (int b = -D; b <= D; b++) {
				set(a, -1, b, Blocks.SMOOTH_RED_SANDSTONE);
				boolean wall = Math.abs(a) == W || Math.abs(b) == D;
				for (int yy = 0; yy < H; yy++) {
					boolean door = b == -D && a == 0 && yy <= 1;
					boolean win = yy == 1 && wall && !door && (a == 0 || b == 0);
					set(a, yy, b, !wall || door ? Blocks.AIR.defaultBlockState() : win ? Blocks.GLASS_PANE.defaultBlockState()
							: (yy == H - 1 ? Blocks.CUT_RED_SANDSTONE : Blocks.RED_SANDSTONE).defaultBlockState());
				}
				set(a, H, b, Blocks.SMOOTH_RED_SANDSTONE);
				if (wall) set(a, H + 1, b, (a + b) % 2 == 0 ? Blocks.RED_SANDSTONE_WALL : Blocks.AIR);
			}
		// tourelle d'angle (arrière gauche) à flèche dorée
		for (int yy = H; yy <= H + 4; yy++)
			for (int a = -W; a <= -W + 1; a++)
				for (int b = D - 1; b <= D; b++) set(a, yy, b, Blocks.CHISELED_RED_SANDSTONE);
		set(-W, H + 5, D - 1, stair(Blocks.RED_SANDSTONE_STAIRS, Direction.EAST, false));
		set(-W + 1, H + 5, D - 1, stair(Blocks.RED_SANDSTONE_STAIRS, Direction.WEST, false));
		set(-W, H + 5, D, stair(Blocks.RED_SANDSTONE_STAIRS, Direction.EAST, false));
		set(-W + 1, H + 5, D, stair(Blocks.RED_SANDSTONE_STAIRS, Direction.WEST, false));
		set(-W, H + 6, D, Blocks.GOLD_BLOCK);
		set(-W, H + 7, D, Blocks.END_ROD);
		// braseros sur la terrasse et à la porte
		set(W - 1, H + 1, -D + 1, Blocks.CAMPFIRE);
		set(-1, 0, -D - 1, Blocks.CAMPFIRE);
		set(1, 0, -D - 1, Blocks.CAMPFIRE);
		// accès à la terrasse : échelle intérieure
		for (int yy = 0; yy < H; yy++) set(W - 1, yy, D - 1, Interiors.prop(Blocks.LADDER.defaultBlockState(), "facing", "west"));
		set(W - 1, H, D - 1, Blocks.AIR);
		set(0, H - 1, 0, hanging());
		set(-2, 0, 0, Blocks.DECORATED_POT);
	}

	// ------------------------------------------------------------------ ombrelins : maison haute à toit pentu

	private void shadow() {
		int W = 2, D = 3, H = 9;
		for (int a = -W; a <= W; a++)
			for (int b = -D; b <= D; b++) {
				set(a, -1, b, Blocks.POLISHED_BLACKSTONE);
				boolean wall = Math.abs(a) == W || Math.abs(b) == D;
				for (int yy = 0; yy < H; yy++) {
					boolean door = b == -D && a == 0 && yy <= 1;
					boolean win = wall && !door && (yy % 4 == 2 || yy % 4 == 3) && (a == 0 || b == 0) && yy > 1;
					boolean floor = !wall && yy == 4;
					set(a, yy, b, door || (!wall && !floor) ? Blocks.AIR.defaultBlockState() : floor ? Blocks.DARK_OAK_PLANKS.defaultBlockState()
							: win ? Blocks.TINTED_GLASS.defaultBlockState()
							: (Math.abs(a) == W && Math.abs(b) == D ? Blocks.POLISHED_BLACKSTONE_BRICKS : yy % 4 == 0 ? Blocks.CHISELED_POLISHED_BLACKSTONE : Blocks.BLACKSTONE).defaultBlockState());
				}
			}
		// toit très pentu (deux marches par rang), pignons noirs, flèche
		for (int k = 0; k <= W + 1; k++)
			for (int b = -D - 1; b <= D + 1; b++)
				for (int h = 0; h < 2; h++) {
					int yy = H + k * 2 + h;
					if (k == W + 1) {
						if (h == 0) set(0, yy, b, Blocks.POLISHED_BLACKSTONE);
						continue;
					}
					set(-W - 1 + k, yy, b, h == 0 ? stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.EAST, false) : Blocks.DEEPSLATE_TILES.defaultBlockState());
					set(W + 1 - k, yy, b, h == 0 ? stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.WEST, false) : Blocks.DEEPSLATE_TILES.defaultBlockState());
					if (Math.abs(b) >= D) for (int a = -W + k; a <= W - k; a++) set(a, yy, b, Blocks.BLACKSTONE);
				}
		set(0, H + 2 * (W + 1) + 1, -D, Blocks.POLISHED_BLACKSTONE_WALL);
		set(0, H + 2 * (W + 1) + 2, -D, Blocks.END_ROD);
		// lanternes d'âme à la porte, intérieur
		set(-1, 1, -D - 1, Blocks.SOUL_LANTERN);
		set(1, 1, -D - 1, Blocks.SOUL_LANTERN);
		for (int yy = 0; yy < 5; yy++) set(W - 1, yy, D - 1, Interiors.prop(Blocks.LADDER.defaultBlockState(), "facing", "west"));
		set(W - 1, 4, D - 1, Blocks.AIR);
		set(0, 3, 0, Blocks.SOUL_LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
		set(-1, 5, 2, Blocks.LECTERN);
		set(-1, 0, 2, Blocks.BOOKSHELF);
		set(1, 0, 2, Blocks.BOOKSHELF);
	}
}
