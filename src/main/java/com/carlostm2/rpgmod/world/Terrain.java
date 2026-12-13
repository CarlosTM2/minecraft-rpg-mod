package com.carlostm2.rpgmod.world;

import java.util.Arrays;

import com.carlostm2.rpgmod.RpgMod;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Lecture et préparation du terrain réel, commune à toutes les constructions : vrai sol (sans feuilles, troncs ni
 * plantes), relevé de l'emprise, choix d'un site, arbres retirés, fondations jusqu'au sol solide et contrôle des vides.
 */
public final class Terrain {
	private Terrain() {
	}

	/** Bloc qui ne compte pas comme sol : air, eau, feuillage, tronc, plantes, neige légère. */
	public static boolean soft(BlockState st) {
		return st.isAir() || st.canBeReplaced() || !st.getFluidState().isEmpty() || st.is(BlockTags.LEAVES) || st.is(BlockTags.LOGS)
				|| st.is(Blocks.BAMBOO) || st.is(Blocks.CACTUS) || st.is(Blocks.SUGAR_CANE) || st.is(Blocks.MUSHROOM_STEM)
				|| st.is(Blocks.BROWN_MUSHROOM_BLOCK) || st.is(Blocks.RED_MUSHROOM_BLOCK) || st.is(Blocks.VINE);
	}

	/** Hauteur du sol solide naturel (y du bloc de sol) sur la colonne. */
	public static int ground(ServerLevel l, int x, int z) {
		int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, y, z);
		while (y > l.getMinY() && soft(l.getBlockState(p.setY(y)))) y--;
		return y;
	}

	public static boolean water(ServerLevel l, int x, int z) {
		int g = ground(l, x, z);
		return !l.getBlockState(new BlockPos(x, g + 1, z)).getFluidState().isEmpty();
	}

	/** Relevé d'une emprise : sol min, max, médian et part d'eau (un point tous les 2 blocs). */
	public record Survey(int min, int max, int median, double water) {
		public int relief() {
			return max - min;
		}
	}

	public static Survey survey(ServerLevel l, int x0, int z0, int x1, int z1) {
		int n = 0, wet = 0;
		int[] hs = new int[((x1 - x0) / 2 + 2) * ((z1 - z0) / 2 + 2)];
		for (int x = x0; x <= x1; x += 2)
			for (int z = z0; z <= z1; z += 2) {
				hs[n++] = ground(l, x, z);
				if (water(l, x, z)) wet++;
			}
		int[] a = Arrays.copyOf(hs, n);
		Arrays.sort(a);
		return new Survey(a[0], a[n - 1], a[n / 2], wet / (double) n);
	}

	/**
	 * Cherche un site pour une emprise de demi-côté {@code half} autour de (cx, cz), en s'écartant si besoin (jusqu'à
	 * {@code search} blocs). Renvoie {x, solY (première case d'air), z} ou null si aucun site propre (trop de relief ou
	 * d'eau) : la construction est alors abandonnée plutôt que posée en l'air.
	 */
	public static int[] site(ServerLevel l, int cx, int cz, int half, int maxRelief, double maxWater, int search) {
		for (int r = 0; r <= search; r += 8)
			for (int a = 0; a < (r == 0 ? 1 : 8); a++) {
				int x = cx + (int) Math.round(Math.cos(a * Math.PI / 4) * r), z = cz + (int) Math.round(Math.sin(a * Math.PI / 4) * r);
				if (!l.hasChunk((x - half) >> 4, (z - half) >> 4) || !l.hasChunk((x + half) >> 4, (z + half) >> 4)) continue;
				Survey s = survey(l, x - half, z - half, x + half, z + half);
				if (s.relief() <= maxRelief && s.water <= maxWater) return new int[]{x, s.median + 1, z};
			}
		return null;
	}

	/** Retire les arbres (troncs et feuilles) au-dessus du sol sur la zone : rien ne reste suspendu. */
	public static void clearTrees(ServerLevel l, int x0, int z0, int x1, int z1) {
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int x = x0; x <= x1; x++)
			for (int z = z0; z <= z1; z++) {
				int top = l.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
				int g = ground(l, x, z);
				// Seulement les arbres naturels (feuilles non posées par un joueur) : une maison en rondins reste.
				boolean natural = false;
				for (int y = g + 1; y <= top && !natural; y++) natural = naturalLeaves(l.getBlockState(p.set(x, y, z)));
				if (!natural) continue;
				for (int y = g + 1; y <= top; y++) {
					BlockState st = l.getBlockState(p.set(x, y, z));
					if (naturalLeaves(st) || st.is(BlockTags.LOGS) || st.is(Blocks.VINE)) l.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
				}
			}
	}

	/** Ce qu'on peut combler sans rien détruire de construit : air, plantes, eau, feuillage naturel. */
	public static boolean fillable(BlockState st) {
		return st.isAir() || st.canBeReplaced() || !st.getFluidState().isEmpty() || naturalLeaves(st);
	}

	private static boolean naturalLeaves(BlockState st) {
		return st.is(BlockTags.LEAVES) && st.hasProperty(net.minecraft.world.level.block.LeavesBlock.PERSISTENT)
				&& !st.getValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT);
	}

	/**
	 * Fondations : sous toute l'emprise, du sol solide jusqu'à {@code topY} (dessus de la dalle), on remplit les vides
	 * (air, eau, feuillage) : terre sous l'herbe, pierre plus bas. Plus aucune base dans le vide.
	 */
	public static void foundation(ServerLevel l, int x0, int z0, int x1, int z1, int topY) {
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int x = x0; x <= x1; x++)
			for (int z = z0; z <= z1; z++) {
				int g = ground(l, x, z);
				for (int y = g + 1; y <= topY; y++) {
					BlockState st = l.getBlockState(p.set(x, y, z));
					// Sous l'emprise, un reste de tronc est aussi remplacé (la construction l'aurait recouvert).
					if (!fillable(st) && !st.is(BlockTags.LOGS)) continue;
					BlockState fill = y == topY ? Blocks.GRASS_BLOCK.defaultBlockState()
							: y >= topY - 2 ? Blocks.DIRT.defaultBlockState() : BuildKit.noise(x, y, z) < 0.3 ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.STONE.defaultBlockState();
					l.setBlock(p, fill, 2);
				}
			}
	}

	/** Contrôle : colonnes de l'emprise avec du vide sous {@code topY}, et marches de plus de 3 blocs sur le pourtour. */
	public static int[] audit(ServerLevel l, int x0, int z0, int x1, int z1, int topY) {
		int voids = 0, steps = 0;
		for (int x = x0; x <= x1; x++)
			for (int z = z0; z <= z1; z++) {
				BlockState under = l.getBlockState(new BlockPos(x, topY, z));
				if (under.isAir() || !under.getFluidState().isEmpty() || under.is(BlockTags.LEAVES)) voids++;
				boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
				if (!edge) continue;
				int ox = x == x0 ? x - 1 : x == x1 ? x + 1 : x, oz = z == z0 ? z - 1 : z == z1 ? z + 1 : z;
				if (Math.abs(ground(l, ox, oz) - topY) > 3) steps++;
			}
		return new int[]{voids, steps};
	}

	public static void report(String what, int[] a) {
		if (a[0] > 0 || a[1] > 0) RpgMod.LOGGER.warn("Terrain {} : {} colonne(s) vide(s) sous la base, {} marche(s) > 3 blocs", what, a[0], a[1]);
	}
}
