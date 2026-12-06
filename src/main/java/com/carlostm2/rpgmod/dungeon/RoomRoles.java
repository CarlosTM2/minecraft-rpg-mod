package com.carlostm2.rpgmod.dungeon;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Random;

/**
 * Salles à rôle, à la manière des Catacombes : chaque salle de combat a une identité qu'on reconnaît d'un coup d'œil
 * (bibliothèque, ossuaire, armurerie, cercle rituel, salle du sang avant le boss), avec son propre éclairage. Et dans
 * chaque salle, un secret : une alcôve murée derrière un pan de mur fissuré, avec un coffre.
 * <p>
 * Tout se pose contre les murs ou au centre : les allées vers les portes (axes de la salle) restent libres pour le combat.
 */
final class RoomRoles {
	private RoomRoles() {
	}

	enum Role {
		GARDES("Salle des gardes"), BIBLIOTHEQUE("Bibliothèque interdite"), OSSUAIRE("Ossuaire"), ARMURERIE("Armurerie"),
		RITUEL("Cercle rituel"), SANG("Salle du sang");
		final String title;

		Role(String title) {
			this.title = title;
		}
	}

	interface Solid {
		boolean at(int x, int z);
	}

	/** Rôle de la salle i (0 = hall, {@code rooms} = boss : pas de rôle). La dernière avant le boss est la salle du sang. */
	static Role role(String id, int i, int rooms) {
		if (i <= 0 || i >= rooms) return Role.GARDES;
		if (i == rooms - 1 && rooms >= 3) return Role.SANG;
		Role[] cycle = {Role.BIBLIOTHEQUE, Role.OSSUAIRE, Role.ARMURERIE, Role.RITUEL};
		return cycle[Math.floorMod(id.hashCode() + i, cycle.length)];
	}

	static BlockState lit(Block candle, int n) {
		BlockState s = candle.defaultBlockState();
		s = com.carlostm2.rpgmod.world.Interiors.prop(s, "candles", String.valueOf(n));
		return com.carlostm2.rpgmod.world.Interiors.prop(s, "lit", "true");
	}

	/** Cases contre les murs, hors des allées vers les portes. */
	static void alongWalls(Layout.Box b, Solid solid, java.util.function.BiConsumer<int[], Direction> f) {
		for (int x = b.x0() + 1; x < b.x1(); x++)
			for (int z = b.z0() + 1; z < b.z1(); z++) {
				if (solid.at(x, z) || Math.abs(x - b.cx()) <= 3 || Math.abs(z - b.cz()) <= 3) continue;
				Direction wall = null;
				if (solid.at(x - 1, z)) wall = Direction.WEST;
				else if (solid.at(x + 1, z)) wall = Direction.EAST;
				else if (solid.at(x, z - 1)) wall = Direction.NORTH;
				else if (solid.at(x, z + 1)) wall = Direction.SOUTH;
				if (wall != null) f.accept(new int[]{x, z}, wall);
			}
	}

	static void decorate(Role role, DungeonInstance.BlockSetter s, Layout.Box b, int oy, int h, Solid solid, Random r) {
		switch (role) {
			case BIBLIOTHEQUE -> alongWalls(b, solid, (p, w) -> {
				int k = Math.floorMod(p[0] + p[1], 6);
				if (k == 0) return; // respiration entre les rayonnages (et place pour les piliers)
				for (int y = oy + 1; y <= oy + 3; y++)
					s.set(p[0], y, p[1], (r.nextInt(5) == 0 ? Blocks.CHISELED_BOOKSHELF : Blocks.BOOKSHELF).defaultBlockState());
				if (k == 3) s.set(p[0], oy + 4, p[1], lit(Blocks.CANDLE, 1 + r.nextInt(4)));
			});
			case OSSUAIRE -> alongWalls(b, solid, (p, w) -> {
				int k = Math.floorMod(p[0] + p[1], 4);
				if (k == 0) {
					s.set(p[0], oy + 1, p[1], Blocks.BONE_BLOCK.defaultBlockState());
					s.set(p[0], oy + 2, p[1], (r.nextInt(6) == 0 ? Blocks.WITHER_SKELETON_SKULL : Blocks.SKELETON_SKULL).defaultBlockState());
				} else if (k == 2) {
					s.set(p[0], oy + 1, p[1], r.nextBoolean() ? Blocks.BONE_BLOCK.defaultBlockState() : lit(Blocks.CANDLE, 2 + r.nextInt(3)));
					if (r.nextInt(3) == 0) s.set(p[0], oy + 3, p[1], Blocks.COBWEB.defaultBlockState());
				}
			});
			case ARMURERIE -> alongWalls(b, solid, (p, w) -> {
				int k = Math.floorMod(p[0] + p[1], 5);
				Block bl = switch (k) {
					case 0 -> Blocks.ANVIL;
					case 1 -> Blocks.IRON_BARS;
					case 2 -> Blocks.BARREL;
					case 3 -> r.nextBoolean() ? Blocks.GRINDSTONE : Blocks.SMITHING_TABLE;
					default -> null;
				};
				if (bl == null) return;
				s.set(p[0], oy + 1, p[1], bl.defaultBlockState());
				if (bl == Blocks.IRON_BARS) s.set(p[0], oy + 2, p[1], Blocks.IRON_BARS.defaultBlockState());
				if (bl == Blocks.BARREL && r.nextBoolean()) s.set(p[0], oy + 2, p[1], Blocks.BARREL.defaultBlockState());
			});
			case RITUEL -> {
				// Cercle d'obsidienne pleureuse, bougies allumées, feu d'âme au centre : lumière violette et bleue.
				int cx = b.cx(), cz = b.cz();
				for (int dx = -6; dx <= 6; dx++)
					for (int dz = -6; dz <= 6; dz++) {
						double d = Math.sqrt(dx * dx + dz * dz);
						if (Math.abs(d - 5.5) < 0.5) s.set(cx + dx, oy, cz + dz, (r.nextInt(3) == 0 ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN).defaultBlockState());
					}
				for (int k = 0; k < 8; k++) {
					double a = k * Math.PI / 4;
					int x = cx + (int) Math.round(Math.cos(a) * 5.5), z = cz + (int) Math.round(Math.sin(a) * 5.5);
					s.set(x, oy + 1, z, lit(Blocks.CANDLE, 3));
				}
				s.set(cx, oy + 1, cz, Blocks.SOUL_CAMPFIRE.defaultBlockState());
				alongWalls(b, solid, (p, w) -> {
					if (Math.floorMod(p[0] * 3 + p[1], 7) == 0) s.set(p[0], oy + 1, p[1], Blocks.AMETHYST_CLUSTER.defaultBlockState());
				});
			}
			case SANG -> {
				// Éclaboussures de verrues sur les murs bas, torches rouges, mosaïque de briques rouges, racines pourpres.
				for (int x = b.x0(); x <= b.x1(); x++)
					for (int z = b.z0(); z <= b.z1(); z++) {
						if (!solid.at(x, z)) continue;
						boolean face = !solid.at(x + 1, z) || !solid.at(x - 1, z) || !solid.at(x, z + 1) || !solid.at(x, z - 1);
						if (!face) continue;
						for (int y = oy + 1; y <= oy + 4; y++)
							if (DungeonInstanceNoise.n(x, y, z) < 0.18 - (y - oy) * 0.03) s.set(x, y, z, Blocks.NETHER_WART_BLOCK.defaultBlockState());
					}
				for (int dx = -4; dx <= 4; dx++)
					for (int dz = -4; dz <= 4; dz++) {
						int m = Math.abs(dx) + Math.abs(dz);
						if (m == 4 || m == 2) s.set(b.cx() + dx, oy, b.cz() + dz, Blocks.RED_NETHER_BRICKS.defaultBlockState());
					}
				for (int[] d : new int[][]{{4, 0}, {-4, 0}, {0, 4}, {0, -4}}) s.set(b.cx() + d[0], oy + 1, b.cz() + d[1], Blocks.REDSTONE_TORCH.defaultBlockState());
				alongWalls(b, solid, (p, w) -> {
					int k = Math.floorMod(p[0] * 5 + p[1], 9);
					if (k == 0) s.set(p[0], oy + 1, p[1], Blocks.CRIMSON_ROOTS.defaultBlockState());
					else if (k == 4) s.set(p[0], oy + 1, p[1], Blocks.REDSTONE_TORCH.defaultBlockState());
				});
			}
			default -> {
			}
		}
	}

	/**
	 * Secret : sur un mur droit, loin des portes, un pan de 1 × 2 en bloc fissuré (à casser) cache une alcôve de deux
	 * blocs de profondeur avec un coffre. Une bougie au pied du mur est le seul indice. Renvoie la position du coffre ou
	 * null si aucun mur ne convient.
	 */
	static int[] secret(DungeonInstance.BlockSetter s, Layout.Box b, int oy, Solid solid, BlockState shell, BlockState crack, Random r,
						List<Layout.Box> others) {
		int[][] cand = {
				{b.cx() + (b.sx() / 2 - 4), b.z0(), 0, -1}, {b.cx() - (b.sx() / 2 - 4), b.z1(), 0, 1},
				{b.x0(), b.cz() + (b.sz() / 2 - 4), -1, 0}, {b.x1(), b.cz() - (b.sz() / 2 - 4), 1, 0}};
		int start = r.nextInt(4);
		for (int t = 0; t < 4; t++) {
			int[] c = cand[(start + t) % 4];
			int wx = c[0], wz = c[1], ox = c[2], oz = c[3];
			// La case devant le mur doit être libre (mur droit, pas un coin arrondi).
			if (solid.at(wx - ox, wz - oz)) continue;
			// L'alcôve ne doit pas mordre sur une autre salle.
			boolean clash = false;
			for (Layout.Box o : others) {
				if (o == b) continue;
				int ax = wx + ox * 3, az = wz + oz * 3;
				if (ax >= o.x0() - 2 && ax <= o.x1() + 2 && az >= o.z0() - 2 && az <= o.z1() + 2) clash = true;
			}
			if (clash) continue;
			int px = oz != 0 ? 1 : 0, pz = ox != 0 ? 1 : 0;
			// coque de l'alcôve
			for (int d = 1; d <= 3; d++)
				for (int l = -1; l <= 1; l++)
					for (int y = oy; y <= oy + 3; y++) s.set(wx + ox * d + px * l, y, wz + oz * d + pz * l, shell);
			for (int d = 1; d <= 2; d++)
				for (int y = oy + 1; y <= oy + 2; y++) s.set(wx + ox * d, y, wz + oz * d, Blocks.AIR.defaultBlockState());
			// pan fissuré dans le mur : pierre fissurée plus claire que le mur, encadrée d'un linteau de bois usé
			BlockState hollow = crack.equals(shell) ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState() : crack;
			if (hollow.is(Blocks.CRACKED_STONE_BRICKS) && shell.is(Blocks.MOSSY_STONE_BRICKS)) hollow = Blocks.CRACKED_DEEPSLATE_BRICKS.defaultBlockState();
			s.set(wx, oy + 1, wz, hollow);
			s.set(wx, oy + 2, wz, hollow);
			// coffre au fond, tourné vers l'ouverture ; crâne et toile
			Direction facing = ox > 0 ? Direction.WEST : ox < 0 ? Direction.EAST : oz > 0 ? Direction.NORTH : Direction.SOUTH;
			s.set(wx + ox * 2, oy + 1, wz + oz * 2, Blocks.CHEST.defaultBlockState().setValue(net.minecraft.world.level.block.ChestBlock.FACING, facing));
			s.set(wx + ox, oy + 2, wz + oz, Blocks.COBWEB.defaultBlockState());
			s.set(wx + ox * 2, oy + 2, wz + oz * 2, Blocks.SKELETON_SKULL.defaultBlockState());
			// l'indice : une petite bougie au pied du mur (et rien devant qui bouche l'accès)
			for (int y = oy + 2; y <= oy + 3; y++) s.set(wx - ox, y, wz - oz, Blocks.AIR.defaultBlockState());
			s.set(wx - ox, oy + 1, wz - oz, lit(Blocks.CANDLE, 1));
			return new int[]{wx + ox * 2, oy + 1, wz + oz * 2, ox, oz};
		}
		return null;
	}

	/** Petit bruit déterministe partagé. */
	static final class DungeonInstanceNoise {
		static double n(int x, int y, int z) {
			long h = x * 3129871L ^ z * 116129781L ^ y * 1431655765L;
			h = h * h * 42317861L + h * 11L;
			return ((h >> 16) & 0xFFFF) / 65535.0;
		}
	}
}
