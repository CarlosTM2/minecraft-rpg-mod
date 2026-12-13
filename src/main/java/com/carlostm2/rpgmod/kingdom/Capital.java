package com.carlostm2.rpgmod.kingdom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.List;

/**
 * Capitale d'un royaume (57 × 57), construite selon les règles des bâtisseurs : profondeur (poteaux et poutres en
 * saillie, étage en encorbellement), contraste (soubassement en pierre, colombages, enduit clair, toit sombre),
 * toits à deux pans en escaliers avec débord, vraies portes, fenêtres à rebord, hauteurs variées (donjon, tours
 * rondes à toit conique, remparts avec chemin de ronde et contreforts), routes texturées et fontaine.
 */
public final class Capital {
	public static final int HALF = 28;
	private static final int FLAGS = 2;

	private final ServerLevel l;
	private final Kingdom.Style s;
	private final RandomSource r;
	private final int cx, y, cz;
	/** Blocs qui se raccordent à leurs voisins (vitres, barrières, murets) : mis à jour à la fin. */
	private final List<BlockPos> connect = new ArrayList<>();

	private Capital(ServerLevel l, Kingdom k, int cx, int y, int cz) {
		this.l = l;
		this.s = k.style;
		this.r = RandomSource.create(cx * 31L + cz);
		this.cx = cx;
		this.y = y;
		this.cz = cz;
	}

	// ------------------------------------------------------------------ outils

	private void set(int x, int yy, int z, BlockState st) {
		l.setBlock(new BlockPos(cx + x, y + yy, cz + z), st, FLAGS);
	}

	private void set(int x, int yy, int z, Block b) {
		set(x, yy, z, b.defaultBlockState());
	}

	private void link(int x, int yy, int z, Block b) {
		set(x, yy, z, b);
		connect.add(new BlockPos(cx + x, y + yy, cz + z));
	}

	private Block base() {
		return r.nextFloat() < 0.25f ? s.base2() : s.base();
	}

	private BlockState log(Direction.Axis axis) {
		BlockState st = s.log().defaultBlockState();
		return st.hasProperty(RotatedPillarBlock.AXIS) ? st.setValue(RotatedPillarBlock.AXIS, axis) : st;
	}

	private BlockState stair(Direction facing, boolean top) {
		return s.roofStairs().defaultBlockState().setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, top ? Half.TOP : Half.BOTTOM);
	}

	private BlockState slab(boolean top) {
		return s.roofSlab().defaultBlockState().setValue(SlabBlock.TYPE, top ? SlabType.TOP : SlabType.BOTTOM);
	}

	private BlockState lantern(boolean hanging) {
		BlockState st = s.light().defaultBlockState();
		return st.hasProperty(LanternBlock.HANGING) ? st.setValue(LanternBlock.HANGING, hanging) : st;
	}

	/** Porte en deux moitiés ; {@code facing} = côté vers lequel on sort. */
	private void door(int x, int z, Direction facing) {
		door(x, z, facing, DoorHingeSide.LEFT);
	}

	private void door(int x, int z, Direction facing, DoorHingeSide hinge) {
		BlockState d = s.door().defaultBlockState().setValue(DoorBlock.FACING, facing).setValue(DoorBlock.HINGE, hinge).setValue(DoorBlock.OPEN, false);
		set(x, 0, z, d.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
		set(x, 1, z, d.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
	}

	/** Volet / rebord de fenêtre : trappe fermée en haut du bloc, collée au mur. */
	private void sill(int x, int yy, int z, Direction out) {
		set(x, yy, z, s.trapdoor().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, out).setValue(TrapDoorBlock.HALF, Half.TOP)
				.setValue(TrapDoorBlock.OPEN, false));
	}

	// ------------------------------------------------------------------ construction

	/** Construit la capitale autour de {@code c} (sol nivelé). Renvoie le centre de la place. */
	public static BlockPos build(ServerLevel l, BlockPos c, Kingdom k) {
		Job j = plan(l, c, k);
		while (j.step()) {
		}
		return j.center;
	}

	/** Construction en plusieurs étapes (une par tick), pour ne pas figer le serveur. */
	public static final class Job {
		final java.util.List<Runnable> steps = new java.util.ArrayList<>();
		public final BlockPos center;
		public final Kingdom kingdom;
		int next;

		Job(BlockPos center, Kingdom kingdom) {
			this.center = center;
			this.kingdom = kingdom;
		}

		/** Exécute l'étape suivante ; renvoie false quand tout est fait. */
		public boolean step() {
			if (next >= steps.size()) return false;
			steps.get(next++).run();
			return next < steps.size();
		}

		public boolean done() {
			return next >= steps.size();
		}
	}

	/** Construit la capitale avec un niveau de sol imposé (la région sculpte son plateau avant). */
	public static BlockPos build(ServerLevel l, BlockPos c, Kingdom k, int groundY) {
		Job j = plan(l, c, k, groundY);
		while (j.step()) {
		}
		return j.center;
	}

	public static Job plan(ServerLevel l, BlockPos c, Kingdom k) {
		return plan(l, c, k, Integer.MIN_VALUE);
	}

	static Job plan(ServerLevel l, BlockPos c, Kingdom k, int forcedY) {
		int[] hs = new int[9];
		int i = 0;
		for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
			hs[i++] = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX() + dx * 20, c.getZ() + dz * 20);
		java.util.Arrays.sort(hs);
		int y = forcedY != Integer.MIN_VALUE ? forcedY : Math.max(hs[4], l.getSeaLevel() + 2);
		Capital b = new Capital(l, k, c.getX(), y, c.getZ());
		Job j = new Job(new BlockPos(c.getX(), y, c.getZ()), k);
		int R = HALF + 3;
		for (int x = -R; x <= R; x += 3) {
			int xa = x, xb = Math.min(R, x + 2);
			j.steps.add(() -> b.terrain(xa, xb));
		}
		// Talus autour de la ville : la colline est taillée en pente, rien ne reste suspendu au-dessus des remparts.
		for (int x = -R - 12; x <= R + 12; x += 6) {
			int xa = x, xb = Math.min(R + 12, x + 5);
			j.steps.add(() -> com.carlostm2.rpgmod.world.BuildKit.cut(l, c.getX() - R, c.getZ() - R, c.getX() + R, c.getZ() + R, y - 1, 12,
					c.getX() + xa, c.getX() + xb));
		}
		j.steps.add(b::streets);
		j.steps.add(b::fountain);
		j.steps.add(b::ramparts);
		j.steps.add(b::buildings);
		j.steps.add(b::decor);
		j.steps.add(b::interiors);
		if (forcedY == Integer.MIN_VALUE) j.steps.add(b::outskirts);
		j.steps.add(b::finish);
		j.steps.add(() -> b.people(k));
		return j;
	}

	/**
	 * L'emprise touche-t-elle un endroit où des joueurs ont déjà passé du temps (constructions possibles) ?
	 * On se fie au temps d'occupation des chunks, que Minecraft compte quand un joueur est proche.
	 */
	public static boolean occupied(ServerLevel l, BlockPos c, long maxTicks) {
		int R = HALF + 3;
		for (int cx = (c.getX() - R) >> 4; cx <= (c.getX() + R) >> 4; cx++) {
			for (int cz = (c.getZ() - R) >> 4; cz <= (c.getZ() + R) >> 4; cz++) {
				if (l.getChunk(cx, cz).getInhabitedTime() > maxTicks) return true;
			}
		}
		return false;
	}

	private void terrain(int xa, int xb) {
		int R = HALF + 3;
		for (int x = xa; x <= xb; x++) {
			for (int z = -R; z <= R; z++) {
				for (int yy = -10; yy < -1; yy++) {
					BlockPos p = new BlockPos(cx + x, y + yy, cz + z);
					if (l.getBlockState(p).canBeReplaced() || !l.getFluidState(p).isEmpty()) set(x, yy, z, Blocks.DIRT);
				}
				set(x, -1, z, Blocks.GRASS_BLOCK);
				for (int yy = 0; yy < 34; yy++) {
					if (!l.getBlockState(new BlockPos(cx + x, y + yy, cz + z)).isAir()) set(x, yy, z, Blocks.AIR);
				}
			}
		}
	}

	/** Routes en croix (3 de large, bordures, matériaux mélangés) et place pavée en anneaux. */
	private void streets() {
		for (int t = -HALF + 2; t <= HALF - 2; t++) {
			for (int w = -2; w <= 2; w++) {
				for (int[] p : new int[][]{{t, w}, {w, t}}) {
					boolean edge = Math.abs(w) == 2;
					Block b = edge ? s.base2() : r.nextFloat() < 0.3f ? s.path() : r.nextFloat() < 0.2f ? Blocks.COBBLESTONE : s.floor();
					set(p[0], -1, p[1], b);
				}
			}
		}
		for (int x = -9; x <= 9; x++) {
			for (int z = -9; z <= 9; z++) {
				double d = Math.sqrt(x * x + z * z);
				if (d > 9.4) continue;
				int ring = (int) d;
				set(x, -1, z, ring % 3 == 0 ? s.base() : (x + z) % 2 == 0 ? s.floor() : s.base2());
			}
		}
	}

	private void fountain() {
		for (int x = -3; x <= 3; x++) {
			for (int z = -3; z <= 3; z++) {
				boolean rim = Math.abs(x) == 3 || Math.abs(z) == 3;
				if (rim) {
					set(x, -1, z, s.base());
					set(x, 0, z, slab(false));
				} else {
					set(x, -2, z, s.base());
					set(x, -1, z, Blocks.WATER);
				}
			}
		}
		for (int yy = -1; yy < 4; yy++) set(0, yy, 0, yy == 3 ? s.treasure() : s.statue());
		set(0, 4, 0, lantern(false));
		for (Direction d : Direction.Plane.HORIZONTAL) set(d.getStepX(), 0, d.getStepZ(), s.base());
		// Bancs autour de la place.
		for (int[] b : new int[][]{{-7, -4}, {-7, 4}, {7, -4}, {7, 4}}) {
			for (int k = 0; k < 3; k++) set(b[0], 0, b[1] + (b[1] < 0 ? -k : k), stair(b[0] < 0 ? Direction.WEST : Direction.EAST, false));
		}
	}

	/** Remparts : 2 d'épaisseur, 7 de haut, chemin de ronde, créneaux, contreforts, tours rondes, porches. */
	private void ramparts() {
		int H = 7;
		for (int t = -HALF; t <= HALF; t++) {
			for (int side = 0; side < 4; side++) {
				for (int depth = 0; depth < 2; depth++) {
					int a = HALF - depth;
					int x = side == 0 ? t : side == 1 ? t : side == 2 ? -a : a;
					int z = side == 0 ? -a : side == 1 ? a : t;
					boolean gate = Math.abs(t) <= 2;
					for (int yy = 0; yy < H; yy++) {
						if (gate && yy < 5) {
							set(x, yy, z, Blocks.AIR);
							continue;
						}
						set(x, yy, z, yy == H - 1 && depth == 1 ? s.floor() : base());
					}
					if (depth == 0 && (t % 2 == 0)) set(x, H, z, base());
				}
				// Contreforts tous les 7 blocs, à l'extérieur.
				if (Math.abs(t) > 4 && t % 7 == 0) {
					int a = HALF + 1;
					int x = side == 0 || side == 1 ? t : side == 2 ? -a : a;
					int z = side == 0 ? -a : side == 1 ? a : t;
					for (int yy = 0; yy < 5; yy++) set(x, yy, z, s.base2());
					Direction out = side == 0 ? Direction.NORTH : side == 1 ? Direction.SOUTH : side == 2 ? Direction.WEST : Direction.EAST;
					set(x, 5, z, stair(out.getOpposite(), false));
				}
			}
		}
		// Porches : linteau plus haut au-dessus de chaque porte, lanternes.
		for (int side = 0; side < 4; side++) {
			for (int t = -3; t <= 3; t++) {
				for (int depth = -1; depth < 2; depth++) {
					int a = HALF - depth;
					int x = side < 2 ? t : side == 2 ? -a : a;
					int z = side == 0 ? -a : side == 1 ? a : t;
					for (int yy = 5; yy < 10; yy++) if (Math.abs(t) == 3 || yy >= 7) set(x, yy, z, yy == 9 && Math.abs(t) % 2 == 1 ? Blocks.AIR : base());
					if (Math.abs(t) == 3) for (int yy = 0; yy < 5; yy++) set(x, yy, z, s.base2());
				}
			}
			int a = HALF - 1;
			int x = side < 2 ? 0 : side == 2 ? -a : a, z = side == 0 ? -a : side == 1 ? a : 0;
			int px = side < 2 ? 1 : 0, pz = side < 2 ? 0 : 1;
			set(x + px * 2, 4, z + pz * 2, lantern(true));
			set(x - px * 2, 4, z - pz * 2, lantern(true));
		}
		for (int[] c : new int[][]{{-HALF, -HALF}, {HALF, -HALF}, {-HALF, HALF}, {HALF, HALF}}) roundTower(c[0], c[1], 4, 13);
	}

	/** Tour ronde creuse avec créneaux et toit conique en escaliers. */
	private void roundTower(int tx, int tz, int rad, int height) {
		roundTower(tx, tz, rad, -1, height, 1, false);
	}

	/**
	 * Tour ronde générale : base à {@code y0}, toit conique de {@code steep} couches par bloc de rayon (2 = flèche
	 * élancée), et si {@code corbels} un rang d'escaliers renversés sous un parapet en débord (mâchicoulis).
	 */
	private void roundTower(int tx, int tz, int rad, int y0, int height, int steep, boolean corbels) {
		if (corbels) {
			for (int x = -rad - 1; x <= rad + 1; x++)
				for (int z = -rad - 1; z <= rad + 1; z++) {
					double d = Math.sqrt(x * x + z * z);
					if (d <= rad + 0.5 || d > rad + 1.5) continue;
					Direction in = Math.abs(x) >= Math.abs(z) ? (x > 0 ? Direction.WEST : Direction.EAST) : (z > 0 ? Direction.NORTH : Direction.SOUTH);
					set(tx + x, height - 2, tz + z, s.roofStairs().defaultBlockState().setValue(StairBlock.FACING, in).setValue(StairBlock.HALF, Half.TOP));
					set(tx + x, height - 1, tz + z, base());
					if ((x + z) % 2 == 0) set(tx + x, height, tz + z, base());
				}
		}
		for (int x = -rad - 1; x <= rad + 1; x++) {
			for (int z = -rad - 1; z <= rad + 1; z++) {
				double d = Math.sqrt(x * x + z * z);
				if (d > rad + 0.5) continue;
				boolean wall = d > rad - 0.7;
				for (int yy = y0; yy < height; yy++) set(tx + x, yy, tz + z, wall || yy == y0 ? base() : Blocks.AIR);
				if (wall && !corbels && (x + z) % 2 == 0) set(tx + x, height, tz + z, base());
				if (wall && height > 6 && (Math.abs(x) == 0 || Math.abs(z) == 0)) {
					for (int yy : new int[]{4, 9}) if (yy < height - 1) link(tx + x, yy, tz + z, Blocks.IRON_BARS);
				}
			}
		}
		// Plancher en haut, puis cône en escaliers (débord d'un bloc).
		for (int x = -rad; x <= rad; x++) for (int z = -rad; z <= rad; z++) if (x * x + z * z <= rad * rad) set(tx + x, height - 1, tz + z, s.planks());
		int top = height + 1;
		for (int k = 0; k <= (rad + 1) * steep; k++) {
			double rr = rad + 1 - (double) k / steep;
			for (int x = -rad - 1; x <= rad + 1; x++) {
				for (int z = -rad - 1; z <= rad + 1; z++) {
					double d = Math.sqrt(x * x + z * z);
					if (rr < 0.6) {
						if (x == 0 && z == 0) set(tx, top + k, tz, s.planks());
						continue;
					}
					if (d > rr + 0.5) continue;
					if (d <= rr - 0.5) {
						set(tx + x, top + k, tz + z, s.roofSlab().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE));
						continue;
					}
					Direction toCenter = Math.abs(x) >= Math.abs(z) ? (x > 0 ? Direction.WEST : Direction.EAST) : (z > 0 ? Direction.NORTH : Direction.SOUTH);
					set(tx + x, top + k, tz + z, stair(toCenter, false));
				}
			}
		}
		int peak = top + (rad + 1) * steep + 1;
		set(tx, peak, tz, s.log());
		set(tx, peak + 1, tz, Blocks.END_ROD);
	}

	/**
	 * Maison à colombages : soubassement en pierre (4 de haut), étage en encorbellement (débord d'1 bloc) avec
	 * poteaux, poutres et enduit, fenêtres à rebord, toit à deux pans en escaliers le long du grand côté.
	 *
	 * @param floors 1 ou 2 étages au-dessus du rez-de-chaussée en pierre
	 */
	private void house(int x0, int z0, int w, int d, Direction doorSide, int floors, boolean stoneUpper, boolean chimney) {
		int x1 = x0 + w - 1, z1 = z0 + d - 1;
		// Rez-de-chaussée en pierre.
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				set(x, -1, z, s.planks());
				boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
				boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
				for (int yy = 0; yy < 4; yy++) {
					if (!edge) {
						set(x, yy, z, Blocks.AIR);
						continue;
					}
					set(x, yy, z, corner ? log(Direction.Axis.Y) : (yy == 0 ? s.base2() : base()).defaultBlockState());
				}
			}
		}
		// Fenêtres du rez-de-chaussée (vitre + rebord dehors).
		windows(x0, z0, x1, z1, 1, doorSide, 0);
		// Étages en encorbellement.
		int ex0 = x0 - 1, ez0 = z0 - 1, ex1 = x1 + 1, ez1 = z1 + 1;
		int topY = 4;
		for (int f = 0; f < floors; f++) {
			int fy = 4 + f * 4;
			// Plancher et poutres (horizontales, dans le bon sens).
			for (int x = ex0; x <= ex1; x++) {
				for (int z = ez0; z <= ez1; z++) {
					boolean edge = x == ex0 || x == ex1 || z == ez0 || z == ez1;
					if (!edge) set(x, fy, z, s.planks());
					else if (x == ex0 || x == ex1) set(x, fy, z, (z == ez0 || z == ez1) ? log(Direction.Axis.Y) : log(Direction.Axis.Z));
					else set(x, fy, z, log(Direction.Axis.X));
				}
			}
			// Murs de l'étage : poteaux tous les 3 blocs, enduit (ou pierre), poutre haute.
			for (int x = ex0; x <= ex1; x++) {
				for (int z = ez0; z <= ez1; z++) {
					boolean edge = x == ex0 || x == ex1 || z == ez0 || z == ez1;
					for (int yy = fy + 1; yy <= fy + 3; yy++) {
						if (!edge) {
							set(x, yy, z, Blocks.AIR);
							continue;
						}
						int step = stoneUpper ? 6 : 3;
						boolean post = (x == ex0 || x == ex1) && ((z - ez0) % step == 0 || z == ez1) || (z == ez0 || z == ez1) && ((x - ex0) % step == 0 || x == ex1);
						if (yy == fy + 3) set(x, yy, z, (x == ex0 || x == ex1) && !(z == ez0 || z == ez1) ? log(Direction.Axis.Z)
								: (z == ez0 || z == ez1) && !(x == ex0 || x == ex1) ? log(Direction.Axis.X) : log(Direction.Axis.Y));
						else set(x, yy, z, post ? log(Direction.Axis.Y) : (stoneUpper ? base() : s.daub()).defaultBlockState());
					}
				}
			}
			if (stoneUpper) {
				// Bâtiment noble : fenêtres hautes et espacées, au milieu des travées.
				for (int x = ex0 + 3; x <= ex1 - 3; x += 6) {
					set(x, fy + 1, ez0, pane(Direction.NORTH));
					set(x, fy + 2, ez0, pane(Direction.NORTH));
					set(x, fy + 1, ez1, pane(Direction.SOUTH));
					set(x, fy + 2, ez1, pane(Direction.SOUTH));
				}
			} else windows(ex0, ez0, ex1, ez1, fy + 2, null, 1);
			// Consoles sous l'encorbellement (escaliers à l'envers) aux poteaux d'angle.
			if (f == 0) {
				for (int[] c : new int[][]{{x0, z0}, {x1, z0}, {x0, z1}, {x1, z1}}) {
					Direction ox = c[0] == x0 ? Direction.EAST : Direction.WEST, oz = c[1] == z0 ? Direction.SOUTH : Direction.NORTH;
					set(c[0] + (c[0] == x0 ? -1 : 1), 3, c[1], stair(ox, true));
					set(c[0], 3, c[1] + (c[1] == z0 ? -1 : 1), stair(oz, true));
				}
			}
			topY = fy + 4;
		}
		// Toit à deux pans le long du grand côté, avec débord d'1 bloc.
		boolean alongX = (ex1 - ex0) >= (ez1 - ez0);
		int a0 = (alongX ? ez0 : ex0) - 1, a1 = (alongX ? ez1 : ex1) + 1;
		int l0 = (alongX ? ex0 : ez0) - 1, l1 = (alongX ? ex1 : ez1) + 1;
		for (int k = 0; a0 + k <= a1 - k; k++) {
			int ry = topY + k;
			for (int t = l0; t <= l1; t++) {
				int p = a0 + k, q = a1 - k;
				if (p == q) {
					put(alongX, t, ry, p, slab(false));
					put(alongX, t, ry - 1, p, s.planks().defaultBlockState());
					continue;
				}
				put(alongX, t, ry, p, stair(alongX ? Direction.SOUTH : Direction.EAST, false));
				put(alongX, t, ry, q, stair(alongX ? Direction.NORTH : Direction.WEST, false));
				// Pignons : remplissage sous le toit aux deux bouts (pas sur le débord).
				if (t == l0 + 1 || t == l1 - 1) for (int m = p + 1; m < q; m++) put(alongX, t, ry, m, k % 2 == 0 ? s.planks().defaultBlockState() : s.daub().defaultBlockState());
			}
			if (a0 + k + 1 > a1 - k - 1 && a0 + k != a1 - k) {
				// Faîtage quand les deux pans se rejoignent.
				for (int t = l0; t <= l1; t++) put(alongX, t, ry + 1, a0 + k, slab(false));
				for (int t = l0; t <= l1; t++) put(alongX, t, ry + 1, a1 - k, slab(false));
			}
		}
		// Porte (2 de haut) au milieu du côté choisi, lanterne suspendue à côté.
		int dx, dz;
		switch (doorSide) {
			case NORTH -> {
				dx = (x0 + x1) / 2;
				dz = z0;
			}
			case SOUTH -> {
				dx = (x0 + x1) / 2;
				dz = z1;
			}
			case WEST -> {
				dx = x0;
				dz = (z0 + z1) / 2;
			}
			default -> {
				dx = x1;
				dz = (z0 + z1) / 2;
			}
		}
		door(dx, dz, doorSide);
		set(dx, 2, dz, base());
		set(dx + doorSide.getStepX(), 3, dz + doorSide.getStepZ(), lantern(true));
		set(dx + doorSide.getStepX(), -1, dz + doorSide.getStepZ(), s.path());
		set(dx + doorSide.getStepX() * 2, -1, dz + doorSide.getStepZ() * 2, s.path());
		// Cheminée en pierre qui dépasse du toit, avec fumée.
		if (chimney) {
			int chx = x1 - 1, chz = z0 + 1;
			for (int yy = 0; yy < topY + (Math.max(w, d) / 2) + 3; yy++) set(chx, yy, chz, s.base2());
			set(chx, topY + (Math.max(w, d) / 2) + 3, chz, Blocks.CAMPFIRE);
		}
		// Intérieur : lumière.
		set((x0 + x1) / 2, 3, (z0 + z1) / 2, lantern(true));
	}

	private void put(boolean alongX, int t, int yy, int a, BlockState st) {
		if (alongX) set(t, yy, a, st);
		else set(a, yy, t, st);
	}

	/** Fenêtres régulières sur les murs (en évitant les poteaux, les angles et la porte), rebord à l'extérieur. */
	private void windows(int x0, int z0, int x1, int z1, int wy, Direction doorSide, int offset) {
		for (int x = x0 + 2; x <= x1 - 2; x += 3) {
			if (doorSide != Direction.NORTH || Math.abs(x - (x0 + x1) / 2) > 1) window(x, wy, z0, Direction.NORTH);
			if (doorSide != Direction.SOUTH || Math.abs(x - (x0 + x1) / 2) > 1) window(x, wy, z1, Direction.SOUTH);
		}
		for (int z = z0 + 2; z <= z1 - 2; z += 3) {
			if (doorSide != Direction.WEST || Math.abs(z - (z0 + z1) / 2) > 1) window(x0, wy, z, Direction.WEST);
			if (doorSide != Direction.EAST || Math.abs(z - (z0 + z1) / 2) > 1) window(x1, wy, z, Direction.EAST);
		}
	}

	private void window(int x, int wy, int z, Direction out) {
		set(x, wy, z, pane(out));
		if (wy + 1 <= 3) set(x, wy + 1, z, pane(out));
		if (wy <= 3) sill(x + out.getStepX(), wy - 1, z + out.getStepZ(), out);
	}

	/** Vitre posée à plat dans le mur (raccordée sur les deux côtés du mur, pas en travers). */
	private BlockState pane(Direction out) {
		boolean alongX = out.getAxis() == Direction.Axis.Z;
		return Blocks.GLASS_PANE.defaultBlockState()
				.setValue(net.minecraft.world.level.block.CrossCollisionBlock.EAST, alongX)
				.setValue(net.minecraft.world.level.block.CrossCollisionBlock.WEST, alongX)
				.setValue(net.minecraft.world.level.block.CrossCollisionBlock.NORTH, !alongX)
				.setValue(net.minecraft.world.level.block.CrossCollisionBlock.SOUTH, !alongX);
	}

	/** Donjon du souverain : grand bâtiment en pierre sur deux étages et tour carrée centrale. */
	private void palace() {
		int x0 = -9, z0 = -24, w = 19, d = 11;
		house(x0, z0, w, d, Direction.SOUTH, 2, true, false);
		// Portail plus large.
		for (int t = -1; t <= 1; t++) for (int yy = 0; yy < 3; yy++) set(t, yy, z0 + d - 1, Blocks.AIR);
		// Porte double : deux battants fermés, charnières opposées.
		door(-1, z0 + d - 1, Direction.SOUTH, DoorHingeSide.LEFT);
		door(0, z0 + d - 1, Direction.SOUTH, DoorHingeSide.RIGHT);
		set(1, 0, z0 + d - 1, log(Direction.Axis.Y));
		set(1, 1, z0 + d - 1, log(Direction.Axis.Y));
		set(-2, 2, z0 + d, stair(Direction.NORTH, true));
		set(1, 2, z0 + d, stair(Direction.NORTH, true));
		// Donjon rond au centre, qui dépasse tout : mâchicoulis et flèche élancée ; tourelles en encorbellement aux angles.
		roundTower(0, z0 + 5, 4, 11, 25, 2, true);
		for (int sx : new int[]{x0, x0 + w - 1}) {
			roundTower(sx, z0 + d - 1, 2, 7, 15, 2, false);
			// cul-de-lampe : la tourelle repose sur des consoles en escaliers renversés
			for (int k = -1; k <= 1; k++) {
				set(sx + k, 6, z0 + d + 1, s.roofStairs().defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH).setValue(StairBlock.HALF, Half.TOP));
				set(sx + (sx < 0 ? -2 : 2), 6, z0 + d - 1 + k, s.roofStairs().defaultBlockState().setValue(StairBlock.FACING, sx < 0 ? Direction.EAST : Direction.WEST).setValue(StairBlock.HALF, Half.TOP));
			}
		}
		// Fenêtres hautes du donjon, sur les quatre côtés.
		for (int yy = 15; yy < 22; yy += 3) {
			link(0, yy, z0 + 1, Blocks.GLASS_PANE);
			link(0, yy, z0 + 9, Blocks.GLASS_PANE);
			link(-4, yy, z0 + 5, Blocks.GLASS_PANE);
			link(4, yy, z0 + 5, Blocks.GLASS_PANE);
		}
		throneRoom(x0, z0, w, d);
	}

	/**
	 * Salle du trône : estrade à deux marches au fond, trône à accoudoirs et haut dossier doré sous un dais, allée en
	 * marqueterie rouge et or de la porte au trône, colonnes avec base et chapiteau, bancs de la cour le long des murs,
	 * grands lustres en croix, coffres du trésor de part et d'autre.
	 */
	private void throneRoom(int x0, int z0, int w, int d) {
		int zb = z0 + 1, ze = z0 + d - 2; // intérieur : z0+1 .. z0+d-2
		// Allée : centre rouge, liseré doré, du seuil jusqu'aux marches.
		for (int z = z0 + 4; z <= ze; z++)
			for (int x = -2; x <= 2; x++) set(x, -1, z, Math.abs(x) == 2 ? Blocks.STRIPPED_DARK_OAK_WOOD : Math.abs(x) == 1 ? Blocks.CRIMSON_PLANKS : Blocks.CRIMSON_PLANKS);
		for (int z = z0 + 4; z <= ze; z += 2) {
			set(-2, -1, z, Blocks.GOLD_BLOCK);
			set(2, -1, z, Blocks.GOLD_BLOCK);
		}
		// Estrade : deux niveaux (bloc plein puis dalle), marches en escaliers sur le devant et les côtés.
		for (int x = -4; x <= 4; x++)
			for (int z = zb; z <= zb + 2; z++) {
				boolean front = z == zb + 2, side = Math.abs(x) == 4;
				if (front || side) set(x, 0, z, s.roofStairs().defaultBlockState().setValue(StairBlock.FACING, front ? Direction.NORTH : x < 0 ? Direction.EAST : Direction.WEST));
				else set(x, 0, z, s.floor());
			}
		for (int x = -2; x <= 2; x++) set(x, 1, zb + 1, s.roofSlab().defaultBlockState());
		for (int x = -2; x <= 2; x++) set(x, 1, zb, s.floor());
		// Trône sur l'estrade : siège (escalier dos au mur), accoudoirs en trappes, dossier doré en deux blocs, couronne.
		set(0, 2, zb, s.roofStairs().defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
		set(-1, 2, zb, s.trapdoor().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.WEST).setValue(TrapDoorBlock.OPEN, true));
		set(1, 2, zb, s.trapdoor().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.EAST).setValue(TrapDoorBlock.OPEN, true));
		set(0, 2, zb - 1, s.treasure());
		set(0, 3, zb - 1, s.treasure());
		// Dais : auvent d'escaliers renversés au-dessus du trône.
		for (int x = -1; x <= 1; x++) set(x, 3, zb, s.roofStairs().defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH).setValue(StairBlock.HALF, Half.TOP));
		// Lampadaires de part et d'autre du trône.
		for (int x : new int[]{-3, 3}) {
			set(x, 1, zb, s.fence());
			set(x, 2, zb, lantern(false));
		}
		// Colonnes : base (escaliers à l'endroit) et chapiteau (escaliers renversés) sur les quatre faces.
		for (int z = z0 + 4; z < z0 + d - 2; z += 3)
			for (int cxp : new int[]{-5, 5}) {
				for (int yy = 0; yy < 4; yy++) set(cxp, yy, z, log(Direction.Axis.Y));
				for (Direction dd : Direction.Plane.HORIZONTAL) {
					int ax = cxp + dd.getStepX(), az = z + dd.getStepZ();
					if (Math.abs(ax) <= 2) continue; // ne pas empiéter sur l'allée
					set(ax, 0, az, s.roofStairs().defaultBlockState().setValue(StairBlock.FACING, dd.getOpposite()));
					set(ax, 3, az, s.roofStairs().defaultBlockState().setValue(StairBlock.FACING, dd.getOpposite()).setValue(StairBlock.HALF, Half.TOP));
				}
			}
		// Bancs de la cour le long des murs est et ouest (escaliers dos au mur, accoudoirs en trappes).
		for (int side : new int[]{-1, 1}) {
			int bx = side * ((w - 3) / 2);
			for (int z = z0 + 5; z <= z0 + 7; z++) set(bx, 0, z, s.roofStairs().defaultBlockState().setValue(StairBlock.FACING, side < 0 ? Direction.WEST : Direction.EAST));
			set(bx, 0, z0 + 4, s.trapdoor().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH).setValue(TrapDoorBlock.OPEN, true));
			set(bx, 0, z0 + 8, s.trapdoor().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH).setValue(TrapDoorBlock.OPEN, true));
		}
		// Grands lustres en croix : chaîne centrale, quatre bras en barrière, cinq lanternes suspendues.
		for (int z = z0 + 5; z <= ze - 1; z += 4) {
			set(0, 3, z, Blocks.IRON_CHAIN);
			set(0, 2, z, lantern(true));
			for (Direction dd : Direction.Plane.HORIZONTAL) {
				set(dd.getStepX(), 3, z + dd.getStepZ(), s.fence());
				set(dd.getStepX(), 2, z + dd.getStepZ(), lantern(true));
			}
		}
		// Trésor : coffres et pots décorés dans les angles du fond.
		for (int x : new int[]{-7, 7}) {
			set(x, 0, zb, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));
			com.carlostm2.rpgmod.world.Stash.fill(l, new BlockPos(cx + x, y, cz + zb), com.carlostm2.rpgmod.world.Stash.Theme.TRESOR, 1f);
			set(x + (x < 0 ? 1 : -1), 0, zb, Blocks.DECORATED_POT);
			set(x, 0, zb + 1, Blocks.BARREL);
			com.carlostm2.rpgmod.world.Stash.fill(l, new BlockPos(cx + x, y, cz + zb + 1), com.carlostm2.rpgmod.world.Stash.Theme.BOUTIQUE, 1f);
			set(x, 1, zb + 1, Blocks.POTTED_AZALEA);
		}
	}

	/** Campagne autour de la ville : champs en parcelles irriguées à l'est, moulin à vent au-delà, bosquet au nord. */
	private void outskirts() {
		try {
			// Bande de 6 blocs au pied des remparts : on comble les creux jusqu'au niveau de la ville (plus de tranchée
			// ni de fente au pied des murs). Rien n'est retiré, et l'intérieur de la ville n'est pas touché.
			int o = HALF + 1, w = HALF + 6;
			com.carlostm2.rpgmod.world.Terrain.foundation(l, cx - w, cz - w, cx + w, cz - o, y - 1);
			com.carlostm2.rpgmod.world.Terrain.foundation(l, cx - w, cz + o, cx + w, cz + w, y - 1);
			com.carlostm2.rpgmod.world.Terrain.foundation(l, cx - w, cz - o, cx - o, cz + o, y - 1);
			com.carlostm2.rpgmod.world.Terrain.foundation(l, cx + o, cz - o, cx + w, cz + o, y - 1);
			com.carlostm2.rpgmod.world.Mills.fields(l, cx + HALF + 6, y, cz - 12, 25, 26, cx * 7L + cz);
			com.carlostm2.rpgmod.world.Mills.windmill(l, cx + HALF + 42, y, cz, Direction.WEST);
		} catch (RuntimeException e) {
			com.carlostm2.rpgmod.RpgMod.LOGGER.warn("Campagne de la capitale : {}", e.toString());
		}
	}

	/** Décoration intérieure de chaque maison : rez-de-chaussée selon le métier, chambres aux étages. */
	private void interiors() {
		Object[][] list = {
				{13, -13, 9, 7, 1, com.carlostm2.rpgmod.world.Interiors.Kind.FORGE},
				{-24, -14, 11, 8, 2, com.carlostm2.rpgmod.world.Interiors.Kind.TAVERNE},
				{14, -24, 8, 6, 1, com.carlostm2.rpgmod.world.Interiors.Kind.BOUTIQUE},
				{-22, -24, 8, 6, 1, com.carlostm2.rpgmod.world.Interiors.Kind.MAISON},
				{11, 6, 8, 7, 1, com.carlostm2.rpgmod.world.Interiors.Kind.BIBLIOTHEQUE},
				{-19, 6, 7, 7, 2, com.carlostm2.rpgmod.world.Interiors.Kind.MAISON},
				{-19, 17, 7, 6, 1, com.carlostm2.rpgmod.world.Interiors.Kind.MAISON},
				{12, 17, 8, 6, 2, com.carlostm2.rpgmod.world.Interiors.Kind.BOUTIQUE}};
		var wood = com.carlostm2.rpgmod.world.Interiors.Wood.SPRUCE;
		try {
			// Salle forte sous la salle du trône : antichambre, grille de fer, coffres du trésor.
			com.carlostm2.rpgmod.world.Underground.cellar(l, cx - 8, cz - 23, cx + 8, cz - 15, y, cx - 7, cz - 15,
					com.carlostm2.rpgmod.world.Underground.Kind.SALLE_FORTE, cx * 3L + cz);
			com.carlostm2.rpgmod.world.Interiors.furnish(l, cx - 9, y + 5, cz - 24, cx + 9, cz - 14, 3, com.carlostm2.rpgmod.world.Interiors.Kind.BIBLIOTHEQUE,
					com.carlostm2.rpgmod.world.Interiors.Wood.DARK, cx * 13L + cz, true);
			com.carlostm2.rpgmod.world.Interiors.furnish(l, cx - 9, y + 9, cz - 24, cx + 9, cz - 14, 3, com.carlostm2.rpgmod.world.Interiors.Kind.CHAMBRE,
					com.carlostm2.rpgmod.world.Interiors.Wood.DARK, cx * 13L + cz + 1, false);
		} catch (RuntimeException e) {
			com.carlostm2.rpgmod.RpgMod.LOGGER.warn("Intérieur du palais : {}", e.toString());
		}
		for (Object[] h : list) {
			int x0 = (int) h[0], z0 = (int) h[1], w = (int) h[2], d = (int) h[3], floors = (int) h[4];
			var kind = (com.carlostm2.rpgmod.world.Interiors.Kind) h[5];
			long seed = cx * 31L + cz * 17L + x0 * 7L + z0;
			try {
				// Sous chaque maison, une cave voûtée (cellier, ou cave à fûts sous la taverne), trappe dans un coin.
				var under = kind == com.carlostm2.rpgmod.world.Interiors.Kind.TAVERNE ? com.carlostm2.rpgmod.world.Underground.Kind.TAVERNE
						: com.carlostm2.rpgmod.world.Underground.Kind.CELLIER;
				com.carlostm2.rpgmod.world.Underground.cellar(l, cx + x0 + 1, cz + z0 + 1, cx + x0 + w - 2, cz + z0 + d - 2, y,
						cx + x0 + w - 2, cz + z0 + 2, under, seed + 5);
				com.carlostm2.rpgmod.world.Interiors.furnish(l, cx + x0 + 1, y, cz + z0 + 1, cx + x0 + w - 2, cz + z0 + d - 2, 4, kind, wood, seed);
				com.carlostm2.rpgmod.world.Interiors.dressOutside(l, cx + x0, y, cz + z0, cx + x0 + w - 1, cz + z0 + d - 1, seed + 99);
				com.carlostm2.rpgmod.world.Interiors.weather(l, cx + x0, y, cz + z0, cx + x0 + w - 1, y + 3, cz + z0 + d - 1, seed + 7);
				for (int f = 0; f < floors; f++) {
					int fy = 4 + f * 4;
					com.carlostm2.rpgmod.world.Interiors.furnish(l, cx + x0, y + fy + 1, cz + z0, cx + x0 + w - 1, cz + z0 + d - 1, 3,
							com.carlostm2.rpgmod.world.Interiors.Kind.CHAMBRE, wood, seed + f + 1, f < floors - 1);
				}
			} catch (RuntimeException e) {
				com.carlostm2.rpgmod.RpgMod.LOGGER.warn("Intérieur de maison : {}", e.toString());
			}
		}
	}

	private void buildings() {
		palace();
		house(13, -13, 9, 7, Direction.SOUTH, 1, false, true);   // forge
		house(-24, -14, 11, 8, Direction.SOUTH, 2, false, true); // taverne (deux étages)
		house(14, -24, 8, 6, Direction.SOUTH, 1, false, false);
		house(-22, -24, 8, 6, Direction.SOUTH, 1, false, true);
		house(11, 6, 8, 7, Direction.NORTH, 1, false, false);    // héraut
		house(-19, 6, 7, 7, Direction.NORTH, 2, false, true);
		house(-19, 17, 7, 6, Direction.EAST, 1, false, false);
		house(12, 17, 8, 6, Direction.WEST, 2, false, true);
	}

	/** Étals du marché, lampadaires, jardinières, arbres. */
	private void decor() {
		for (int[] st : new int[][]{{-7, -8}, {5, -8}}) {
			for (int x = 0; x < 3; x++) {
				link(st[0] + x * 1, 0, st[1], x == 1 ? s.planks() : s.fence());
				for (int yy = 1; yy < 3; yy++) if (x != 1) link(st[0] + x, yy, st[1], s.fence());
				set(st[0] + x, 3, st[1], slab(false));
				set(st[0] + x, 3, st[1] + 1, slab(false));
			}
			set(st[0] + 1, 1, st[1], Blocks.BARREL);
			com.carlostm2.rpgmod.world.Stash.fill(l, new BlockPos(cx + st[0] + 1, y + 1, cz + st[1]), com.carlostm2.rpgmod.world.Stash.Theme.BOUTIQUE, 0.8f);
		}
		// Lampadaires le long des routes.
		for (int t = 11; t < HALF - 3; t += 6) {
			for (int[] p : new int[][]{{t, 3}, {-t, -3}, {3, t}, {-3, -t}}) {
				set(p[0], 0, p[1], s.base2());
				for (int yy = 1; yy < 3; yy++) set(p[0], yy, p[1], s.fence());
				set(p[0], 3, p[1], lantern(false));
			}
		}
		// Petits arbres et buissons dans les jardins.
		for (int[] t : new int[][]{{-6, 14}, {6, 14}, {23, 6}, {-23, 5}, {23, 14}, {-24, 14}, {24, -4}, {-24, -4}}) {
			for (int yy = 0; yy < 4; yy++) set(t[0], yy, t[1], log(Direction.Axis.Y));
			for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) for (int yy = 3; yy <= 5; yy++) {
				if (Math.abs(x) + Math.abs(z) + Math.max(0, yy - 4) * 2 <= 3 && !(x == 0 && z == 0 && yy < 4)) {
					BlockPos p = new BlockPos(cx + t[0] + x, y + yy, cz + t[1] + z);
					Block leaf = s.statue() == Blocks.FLOWERING_AZALEA_LEAVES ? Blocks.FLOWERING_AZALEA_LEAVES : Blocks.OAK_LEAVES;
					if (l.getBlockState(p).isAir()) set(t[0] + x, yy, t[1] + z, leaf.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
				}
			}
		}
	}

	/** Raccorde vitres, barrières et barreaux à leurs voisins. */
	private void finish() {
		for (BlockPos p : connect) {
			BlockState st = l.getBlockState(p);
			BlockState up = Block.updateFromNeighbourShapes(st, l, p);
			if (up != st) l.setBlock(p, up, FLAGS);
		}
	}

	// ------------------------------------------------------------------ habitants

	private void people(Kingdom k) {
		npc(l, k, "souverain", k.ruler, cx + 0.5, y, cz - 19.5, VillagerProfession.CLERIC, true);
		npc(l, k, "heraut", "Héraut de " + k.name, cx + 14.5, y, cz + 4.5, VillagerProfession.LIBRARIAN, false);
		npc(l, k, "marchand", "Marchand de " + k.name, cx - 5.5, y, cz - 6.5, VillagerProfession.CARTOGRAPHER, false);
		banker(l, k, cx, y, cz);
		npc(l, k, "forgeron", "Forgeron", cx + 17.5, y, cz - 9.5, VillagerProfession.WEAPONSMITH, false);
		npc(l, k, "aubergiste", "Aubergiste", cx - 19.5, y, cz - 9.5, VillagerProfession.BUTCHER, false);
		String one = k.people.substring(0, k.people.length() - 1);
		npc(l, k, "habitant", one + " de " + k.name, cx - 4.5, y, cz + 12.5, VillagerProfession.FARMER, false);
		npc(l, k, "habitant", one + " de " + k.name, cx + 9.5, y, cz - 3.5, VillagerProfession.SHEPHERD, false);
		npc(l, k, "habitant", one + " de " + k.name, cx - 10.5, y, cz + 3.5, VillagerProfession.FLETCHER, false);
		for (int[] g : new int[][]{{-3, -HALF + 4}, {3, -HALF + 4}, {-3, HALF - 4}, {3, HALF - 4}, {-HALF + 4, 3}, {HALF - 4, -3}}) {
			guard(l, k, cx + g[0] + 0.5, y, cz + g[1] + 0.5);
		}
	}

	/** Banquier de la capitale, face au marchand. */
	private static void banker(ServerLevel l, Kingdom k, int cx, int y, int cz) {
		Villager v = npc(l, k, "banquier", "Banquier de " + k.name, cx + 5.5, y, cz - 6.5, VillagerProfession.LIBRARIAN, false);
		if (v != null) v.addTag(com.carlostm2.rpgmod.item.Storage.BANKER_TAG);
	}

	/** Capitales bâties avant l'arrivée des banquiers : en ajoute un s'il manque (zone chargée). */
	public static boolean ensureBanker(ServerLevel l, Kingdom k, BlockPos c) {
		if (!l.hasChunk((c.getX() + 5) >> 4, (c.getZ() - 6) >> 4)) return false;
		var box = new net.minecraft.world.phys.AABB(c).inflate(40);
		if (!l.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, box, e -> e.entityTags().contains(com.carlostm2.rpgmod.item.Storage.BANKER_TAG)).isEmpty())
			return false;
		banker(l, k, c.getX(), c.getY(), c.getZ());
		return true;
	}

	static Villager npc(ServerLevel l, Kingdom k, String role, String name, double x, double y, double z, ResourceKey<VillagerProfession> prof, boolean bold) {
		Villager v = EntityTypes.VILLAGER.create(l, EntitySpawnReason.STRUCTURE);
		if (v == null) return null;
		v.setPos(x, y, z);
		v.setVillagerData(v.getVillagerData().withType(l.registryAccess(), k.villager).withProfession(l.registryAccess(), prof));
		v.setPersistenceRequired();
		Kingdoms.setHome(v, BlockPos.containing(x, y, z), role.equals("souverain") ? 3 : role.equals("habitant") ? 14 : 6);
		v.setCustomName(Component.literal(name).withStyle(st -> st.withColor(k.color).withBold(bold)));
		v.setCustomNameVisible(true);
		scale(v, k.scale * (role.equals("souverain") ? 1.1 : 1.0));
		Kingdoms.tagNpc(v, k, role);
		l.addFreshEntity(v);
		return v;
	}

	private static void guard(ServerLevel l, Kingdom k, double x, double y, double z) {
		IronGolem g = EntityTypes.IRON_GOLEM.create(l, EntitySpawnReason.STRUCTURE);
		if (g == null) return;
		g.setPos(x, y, z);
		g.setPlayerCreated(true);
		g.setPersistenceRequired();
		Kingdoms.setHome(g, BlockPos.containing(x, y, z), 18);
		g.setCustomName(Component.literal("Garde de " + k.name).withStyle(st -> st.withColor(k.color)));
		Kingdoms.tagNpc(g, k, "garde");
		l.addFreshEntity(g);
	}

	private static void scale(net.minecraft.world.entity.LivingEntity e, double v) {
		if (v == 1.0) return;
		AttributeInstance inst = e.getAttribute(Attributes.SCALE);
		if (inst != null) inst.addPermanentModifier(new AttributeModifier(com.carlostm2.rpgmod.RpgMod.id("peuple"), v - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
	}
}
