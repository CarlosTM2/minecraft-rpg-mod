package com.carlostm2.rpgmod.world;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;

/** Outils communs des constructions « soignées » : dégradés, cercles, escaliers orientés, toits. */
final class BuildKit {
	interface Setter {
		void set(int x, int y, int z, BlockState s);
	}

	private BuildKit() {
	}

	static double noise(int x, int y, int z) {
		long h = x * 3129871L ^ z * 116129781L ^ y * 1431655765L;
		h = h * h * 42317861L + h * 11L;
		return ((h >> 16) & 0xFFFF) / 65535.0;
	}

	/** Palette du plus sombre au plus clair ; t = 0 en bas, 1 en haut ; bruit doux pour éviter les bandes. */
	static BlockState grad(Block[] pal, int x, int y, int z, double t, double jitter) {
		double v = t * (pal.length - 1) + (noise(x, y, z) - 0.5) * jitter;
		return pal[Math.max(0, Math.min(pal.length - 1, (int) Math.round(v)))].defaultBlockState();
	}

	static BlockState stair(Block b, Direction facing, boolean top) {
		BlockState s = b.defaultBlockState();
		if (s.hasProperty(StairBlock.FACING)) s = s.setValue(StairBlock.FACING, facing);
		if (top && s.hasProperty(StairBlock.HALF)) s = s.setValue(StairBlock.HALF, Half.TOP);
		return s;
	}

	static Direction out(int dx, int dz) {
		if (Math.abs(dx) >= Math.abs(dz)) return dx >= 0 ? Direction.EAST : Direction.WEST;
		return dz >= 0 ? Direction.SOUTH : Direction.NORTH;
	}

	static boolean inCircle(int dx, int dz, double r) {
		return dx * dx + dz * dz <= (r + 0.45) * (r + 0.45);
	}

	static boolean onRing(int dx, int dz, double r) {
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
}
