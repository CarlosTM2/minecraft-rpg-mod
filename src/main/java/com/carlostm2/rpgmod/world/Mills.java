package com.carlostm2.rpgmod.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Bâtiments « mécaniques » en vanilla, inspirés des bases à machines (Create) du Holycube : l'extérieur montre le
 * mécanisme. Un moulin à vent (tour ronde effilée, chapeau, quatre ailes en treillis et toile) et un moulin à eau
 * (bâtiment de pierre et pans de bois, grande roue à aubes sur son axe, bief d'eau qui passe dessous), plus des champs
 * cultivés en parcelles avec rigoles d'irrigation.
 */
public final class Mills {
	private Mills() {
	}

	private static void set(ServerLevel l, int x, int y, int z, BlockState s) {
		l.setBlock(new BlockPos(x, y, z), s, 2);
	}

	private static void set(ServerLevel l, int x, int y, int z, Block b) {
		set(l, x, y, z, b.defaultBlockState());
	}

	private static BlockState axis(Block b, Direction.Axis a) {
		return Interiors.prop(b.defaultBlockState(), "axis", a.getSerializedName());
	}

	private static BlockState stair(Block b, Direction f, boolean top) {
		return Interiors.prop(Interiors.prop(b.defaultBlockState(), "facing", f.getSerializedName()), "half", top ? "top" : "bottom");
	}

	/** Sol plat : remplit sous le niveau y et dégage au-dessus, sur un disque. */
	private static void pad(ServerLevel l, int cx, int y, int cz, int r) {
		for (int x = -r; x <= r; x++)
			for (int z = -r; z <= r; z++) {
				if (x * x + z * z > r * r + r) continue;
				set(l, cx + x, y - 1, cz + z, Blocks.GRASS_BLOCK);
				for (int yy = y; yy < y + 25; yy++) {
					BlockPos p = new BlockPos(cx + x, yy, cz + z);
					if (!l.getBlockState(p).isAir()) l.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
				}
			}
	}

	/** Moulin à vent centré en (x, z), sol en y (première case d'air). Les ailes regardent vers {@code face}. */
	public static void windmill(ServerLevel l, int x, int y, int z, Direction face) {
		// Site lu sur le terrain réel : relief faible, pas dans l'eau ; sinon on s'écarte, ou on renonce.
		int[] s = Terrain.site(l, x, z, 8, 4, 0.15, 24);
		if (s == null) return;
		x = s[0];
		y = s[1];
		z = s[2];
		BuildKit.skirt(l, x - 7, z - 7, x + 7, z + 7, y - 1, 4);
		pad(l, x, y, z, 7);
		int H = 16;
		// Tour ronde effilée : rayon 4 en bas, 2,5 en haut ; soubassement de pierre, puis enduit et pans de bois.
		for (int yy = -1; yy < H; yy++) {
			double rad = 4.2 - 1.6 * yy / H;
			int R = (int) Math.ceil(rad) + 1;
			for (int dx = -R; dx <= R; dx++)
				for (int dz = -R; dz <= R; dz++) {
					double d = Math.sqrt(dx * dx + dz * dz);
					if (d > rad) continue;
					boolean wall = d > rad - 1.1;
					BlockState st;
					if (!wall) st = yy == -1 || yy == 6 || yy == 11 ? Blocks.SPRUCE_PLANKS.defaultBlockState() : Blocks.AIR.defaultBlockState();
					else if (yy < 4) st = (BuildKit.noise(x + dx, yy, z + dz) < 0.3 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE).defaultBlockState();
					else if (Math.floorMod(dx * 3 + dz * 5, 7) == 0) st = axis(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Y);
					else st = Blocks.CALCITE.defaultBlockState();
					set(l, x + dx, y + yy, z + dz, st);
				}
		}
		// Échelle intérieure et trappes dans les planchers.
		for (int yy = 0; yy < H - 1; yy++) set(l, x - 1, y + yy, z, Interiors.prop(Blocks.LADDER.defaultBlockState(), "facing", "east"));
		// Porte côté ailes, petites fenêtres en quinconce.
		Direction side = face.getClockWise();
		int fx = face.getStepX(), fz = face.getStepZ();
		int door = 4;
		set(l, x + fx * door, y, z + fz * door, Blocks.AIR);
		set(l, x + fx * door, y + 1, z + fz * door, Blocks.AIR);
		for (int k = 0; k < 2; k++) set(l, x + fx * door, y + k, z + fz * door, Interiors.prop(Interiors.prop(Blocks.SPRUCE_DOOR.defaultBlockState(), "facing", face.getOpposite().getSerializedName()), "half", k == 0 ? "lower" : "upper"));
		for (int yy : new int[]{5, 9, 12}) {
			int rr = (int) Math.round(4.2 - 1.6 * yy / H - 0.4);
			Direction wd = yy == 9 ? side : side.getOpposite();
			set(l, x + wd.getStepX() * rr, y + yy, z + wd.getStepZ() * rr, Blocks.GLASS_PANE);
		}
		// Chapeau : cône de bardeaux qui déborde, épi au sommet.
		for (int k = 0; k <= 4; k++) {
			double rad = 3.6 - k * 0.85;
			int R = (int) Math.ceil(rad) + 1;
			for (int dx = -R; dx <= R; dx++)
				for (int dz = -R; dz <= R; dz++) {
					double d = Math.sqrt(dx * dx + dz * dz);
					if (d > rad || d < rad - 1.3) continue;
					Direction out = Math.abs(dx) >= Math.abs(dz) ? (dx > 0 ? Direction.WEST : Direction.EAST) : (dz > 0 ? Direction.NORTH : Direction.SOUTH);
					set(l, x + dx, y + H + k, z + dz, stair(Blocks.DARK_OAK_STAIRS, out, false));
				}
		}
		set(l, x, y + H + 5, z, Blocks.DARK_OAK_FENCE);
		set(l, x, y + H + 6, z, Blocks.END_ROD);
		// Axe des ailes qui sort du chapeau vers l'avant.
		int hy = y + H - 1;
		int ax = x + fx * 3, az = z + fz * 3;
		Direction.Axis along = face.getAxis();
		for (int k = 2; k <= 4; k++) set(l, x + fx * k, hy, z + fz * k, axis(Blocks.STRIPPED_DARK_OAK_LOG, along));
		ax = x + fx * 5;
		az = z + fz * 5;
		set(l, ax, hy, az, Blocks.DARK_OAK_WOOD);
		// Quatre ailes en X (diagonales) : longeron en barrière, toile en trappes de bouleau d'un côté du longeron.
		int L = 8;
		int[][] dirs = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}}; // ailes en croix : la toile touche le longeron sur toute sa longueur
		for (int[] d : dirs) {
			for (int k = 1; k <= L; k++) {
				int u = d[0] * k, v = d[1] * k; // u : latéral (side), v : vertical
				int px = ax + side.getStepX() * u, pz = az + side.getStepZ() * u, py = hy + v;
				set(l, px, py, pz, Blocks.DARK_OAK_FENCE);
				if (k < 3) continue;
				// toile : deux cases vers le sens de rotation, sur la face avant
				for (int w = 1; w <= 2; w++) {
					int su = u + (-d[1]) * w, sv = v + d[0] * w;
					int qx = ax + side.getStepX() * su, qz = az + side.getStepZ() * su, qy = hy + sv;
					BlockPos q = new BlockPos(qx, qy, qz);
					if (l.getBlockState(q).isAir())
						l.setBlock(q, Interiors.prop(Interiors.prop(Interiors.prop(Blocks.BIRCH_TRAPDOOR.defaultBlockState(), "open", "true"),
								"facing", face.getOpposite().getSerializedName()), "half", "bottom"), 2);
				}
			}
		}
		// Sacs de farine (foin) et charrette au pied.
		set(l, x + side.getStepX() * 5, y, z + side.getStepZ() * 5, Blocks.HAY_BLOCK);
		set(l, x + side.getStepX() * 5 + fx, y, z + side.getStepZ() * 5 + fz, Blocks.HAY_BLOCK);
		set(l, x + side.getStepX() * 5, y + 1, z + side.getStepZ() * 5, Blocks.HAY_BLOCK);
		set(l, x - side.getStepX() * 5, y, z - side.getStepZ() * 5, Interiors.prop(Blocks.BARREL.defaultBlockState(), "facing", "up"));
		Stash.fill(l, new BlockPos(x - side.getStepX() * 5, y, z - side.getStepZ() * 5), Stash.Theme.CUISINE, 0.8f);
	}

	/**
	 * Moulin à eau : bâtiment 9×7 (pierre en bas, pans de bois en haut, toit à deux pans), bief d'eau qui longe le mur
	 * est, roue à aubes de rayon 4 sur son axe, à moitié dans l'eau. Sol en y.
	 */
	public static void waterMill(ServerLevel l, int x, int y, int z) {
		BuildKit.skirt(l, x - 10, z - 10, x + 10, z + 10, y - 1, 4);
		pad(l, x, y, z, 10);
		int hx = 4, hz = 3;
		// Bief : canal d'eau de 3 de large le long du mur est (x + hx + 2..4), sur toute la longueur.
		for (int dz = -9; dz <= 9; dz++)
			for (int dx = hx + 2; dx <= hx + 4; dx++) {
				set(l, x + dx, y - 3, z + dz, Blocks.STONE_BRICKS);
				for (int yy = -2; yy <= -1; yy++) set(l, x + dx, y + yy, z + dz, Blocks.WATER);
				set(l, x + hx + 1, y - 1, z + dz, Blocks.STONE_BRICKS);
				set(l, x + hx + 1, y - 2, z + dz, Blocks.STONE_BRICKS);
				set(l, x + hx + 5, y - 1, z + dz, Blocks.STONE_BRICKS);
				set(l, x + hx + 5, y - 2, z + dz, Blocks.STONE_BRICKS);
			}
		// Bâtiment.
		for (int dx = -hx; dx <= hx; dx++)
			for (int dz = -hz; dz <= hz; dz++) {
				boolean wall = Math.abs(dx) == hx || Math.abs(dz) == hz;
				boolean corner = Math.abs(dx) == hx && Math.abs(dz) == hz;
				set(l, x + dx, y - 1, z + dz, Blocks.SPRUCE_PLANKS);
				for (int yy = 0; yy < 7; yy++) {
					BlockState st;
					if (!wall) st = yy == 3 ? Blocks.SPRUCE_PLANKS.defaultBlockState() : Blocks.AIR.defaultBlockState();
					else if (corner) st = axis(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Y);
					else if (yy < 3) st = (BuildKit.noise(x + dx, yy, z + dz) < 0.25 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS).defaultBlockState();
					else if (yy == 3) st = axis(Blocks.STRIPPED_SPRUCE_LOG, Math.abs(dz) == hz ? Direction.Axis.X : Direction.Axis.Z);
					else st = Math.floorMod(Math.abs(dz) == hz ? dx : dz, 3) == 0 ? axis(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Y) : Blocks.CALCITE.defaultBlockState();
					set(l, x + dx, y + yy, z + dz, st);
				}
			}
		// Toit à deux pans (faîte selon x), débord d'un bloc, pignons en enduit.
		for (int k = 0; k <= hz + 1; k++) {
			int yy = y + 7 + k;
			for (int dx = -hx - 1; dx <= hx + 1; dx++) {
				if (k <= hz) {
					set(l, x + dx, yy, z - hz - 1 + k, stair(Blocks.DARK_OAK_STAIRS, Direction.SOUTH, false));
					set(l, x + dx, yy, z + hz + 1 - k, stair(Blocks.DARK_OAK_STAIRS, Direction.NORTH, false));
				} else set(l, x + dx, yy, z, Blocks.DARK_OAK_SLAB);
				if (Math.abs(dx) == hx) for (int dz = -hz + k; dz <= hz - k; dz++) set(l, x + dx, yy, z + dz, Blocks.CALCITE);
			}
		}
		// Porte au sud, fenêtres, cheminée.
		for (int k = 0; k < 2; k++) set(l, x - 1, y + k, z + hz, Interiors.prop(Interiors.prop(Blocks.SPRUCE_DOOR.defaultBlockState(), "facing", "north"), "half", k == 0 ? "lower" : "upper"));
		for (int dx : new int[]{-3, 2}) {
			set(l, x + dx, y + 1, z + hz, Blocks.GLASS_PANE);
			set(l, x + dx, y + 5, z + hz, Blocks.GLASS_PANE);
			set(l, x + dx, y + 5, z - hz, Blocks.GLASS_PANE);
		}
		for (int yy = 0; yy < 12; yy++) set(l, x - hx + 1, y + yy, z - hz + 1, Blocks.BRICKS);
		set(l, x - hx + 1, y + 12, z - hz + 1, Blocks.CAMPFIRE);
		// Meule à l'intérieur (meule = pierre polie ronde) et sacs.
		set(l, x + 1, y, z, Blocks.GRINDSTONE);
		set(l, x + 2, y, z - 1, Blocks.HAY_BLOCK);
		set(l, x + 2, y, z + 1, Interiors.prop(Blocks.BARREL.defaultBlockState(), "facing", "up"));
		Stash.fill(l, new BlockPos(x + 2, y, z + 1), Stash.Theme.CUISINE, 1f);
		// Axe : rondin qui sort du mur est et traverse le bief.
		int wy = y + 1, wx0 = x + hx;
		for (int dx = 0; dx <= 5; dx++) set(l, wx0 + dx, wy, z, axis(Blocks.STRIPPED_OAK_LOG, Direction.Axis.X));
		// Roue à aubes dans le plan (y, z), deux flasques en x = hx+3 et hx+4, moyeu sur l'axe.
		int R = 4;
		for (int fxp = hx + 3; fxp <= hx + 4; fxp++) {
			for (int dy = -R - 1; dy <= R + 1; dy++)
				for (int dz = -R - 1; dz <= R + 1; dz++) {
					double d = Math.sqrt(dy * dy + dz * dz);
					BlockPos p = new BlockPos(x + fxp, wy + dy, z + dz);
					if (Math.abs(d - R) < 0.55) l.setBlock(p, axis(Blocks.STRIPPED_SPRUCE_LOG, Math.abs(dy) > Math.abs(dz) ? Direction.Axis.Y : Direction.Axis.Z), 2);
					else if (d < R - 0.5 && (dy == 0 || dz == 0 || Math.abs(dy) == Math.abs(dz)) && d > 0.5)
						l.setBlock(p, Blocks.SPRUCE_FENCE.defaultBlockState(), 2); // rayons
				}
			// aubes : une case en saillie tous les 45° sur le pourtour
			for (int i = 0; i < 8; i++) {
				double a = i * Math.PI / 4 + Math.PI / 8;
				int py = (int) Math.round(Math.sin(a) * (R + 1)), pz = (int) Math.round(Math.cos(a) * (R + 1));
				l.setBlock(new BlockPos(x + fxp, wy + py, z + pz), Blocks.SPRUCE_PLANKS.defaultBlockState(), 2);
			}
		}
		set(l, x + hx + 3, wy, z, Blocks.OAK_WOOD);
		set(l, x + hx + 4, wy, z, Blocks.OAK_WOOD);
	}

	/** Champs : parcelles de blé, carottes, pommes de terre, séparées par des rigoles d'eau, clôture et épouvantail. */
	public static void fields(ServerLevel l, int x0, int y, int z0, int w, int d, long seed) {
		int[] s = Terrain.site(l, x0 + w / 2, z0 + d / 2, Math.max(w, d) / 2 + 1, 4, 0.1, 16);
		if (s == null) return;
		x0 = s[0] - w / 2;
		z0 = s[2] - d / 2;
		y = s[1];
		BuildKit.skirt(l, x0, z0, x0 + w - 1, z0 + d - 1, y - 1, 4);
		Terrain.report("champs", Terrain.audit(l, x0, z0, x0 + w - 1, z0 + d - 1, y - 1));
		java.util.Random r = new java.util.Random(seed);
		Block[] crops = {Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES, Blocks.BEETROOTS};
		for (int x = 0; x < w; x++)
			for (int z = 0; z < d; z++) {
				int ax = x0 + x, az = z0 + z;
				for (int yy = y; yy < y + 8; yy++) if (!l.getBlockState(new BlockPos(ax, yy, az)).isAir()) set(l, ax, yy, az, Blocks.AIR);
				boolean border = x == 0 || z == 0 || x == w - 1 || z == d - 1;
				if (border) {
					set(l, ax, y - 1, az, Blocks.COARSE_DIRT);
					if ((x + z) % 2 == 0) set(l, ax, y, az, Blocks.OAK_FENCE);
					continue;
				}
				boolean ditch = (z - 1) % 5 == 4;
				if (ditch) {
					set(l, ax, y - 1, az, Blocks.WATER);
					continue;
				}
				int plot = ((x - 1) / 6 + (z - 1) / 5) % crops.length;
				set(l, ax, y - 1, az, Interiors.prop(Blocks.FARMLAND.defaultBlockState(), "moisture", "7"));
				int age = 3 + r.nextInt(5);
				BlockState crop = crops[plot].defaultBlockState();
				crop = Interiors.prop(crop, "age", String.valueOf(crops[plot] == Blocks.BEETROOTS ? Math.min(3, age) : age));
				set(l, ax, y, az, crop);
			}
		// Épouvantail au milieu : poteau, foin, citrouille sculptée.
		int sx = x0 + w / 2, sz = z0 + d / 2;
		set(l, sx, y - 1, sz, Blocks.COARSE_DIRT);
		set(l, sx, y, sz, Blocks.OAK_FENCE);
		set(l, sx, y + 1, sz, Blocks.HAY_BLOCK);
		set(l, sx, y + 2, sz, Interiors.prop(Blocks.CARVED_PUMPKIN.defaultBlockState(), "facing", "south"));
		set(l, sx - 1, y + 1, sz, Interiors.prop(Interiors.prop(Blocks.OAK_TRAPDOOR.defaultBlockState(), "open", "true"), "facing", "west"));
		set(l, sx + 1, y + 1, sz, Interiors.prop(Interiors.prop(Blocks.OAK_TRAPDOOR.defaultBlockState(), "open", "true"), "facing", "east"));
	}
}
