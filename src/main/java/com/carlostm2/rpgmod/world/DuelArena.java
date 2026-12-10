package com.carlostm2.rpgmod.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Le Cercle des Duellistes, à l'ouest-sud-ouest de la capitale : une lice ronde de sable (rayon 11) bordée d'un muret,
 * trois gradins circulaires, deux estrades de départ face à face (est / ouest), quatre braseros sur colonnes et le
 * Maître d'armes à l'entrée nord. Les duels 1 contre 1 (/rpg duel) se jouent uniquement ici.
 */
public final class DuelArena {
	public static final int R = 11, STANDS = 3;
	public static final String MASTER_TAG = "rpgmod_maitre_d_armes";

	private DuelArena() {
	}

	public static List<Runnable> steps(ServerLevel l, int x, int y, int z) {
		List<Runnable> s = new ArrayList<>();
		s.add(() -> ground(l, x, y, z));
		s.add(() -> ring(l, x, y, z));
		s.add(() -> stands(l, x, y, z));
		s.add(() -> details(l, x, y, z));
		s.add(() -> com.carlostm2.rpgmod.social.Duels.setCenter(l, new BlockPos(x, y, z)));
		return s;
	}

	private static void set(ServerLevel l, int x, int y, int z, BlockState st) {
		l.setBlock(new BlockPos(x, y, z), st, 2);
	}

	private static void set(ServerLevel l, int x, int y, int z, Block b) {
		set(l, x, y, z, b.defaultBlockState());
	}

	private static final int OUT = R + STANDS * 2 + 3;

	private static void ground(ServerLevel l, int cx, int y, int cz) {
		for (int dx = -OUT - 3; dx <= OUT + 3; dx++)
			for (int dz = -OUT - 3; dz <= OUT + 3; dz++) l.getChunk((cx + dx) >> 4, (cz + dz) >> 4);
		for (int dx = -OUT; dx <= OUT; dx++)
			for (int dz = -OUT; dz <= OUT; dz++) {
				if (!BuildKit.inCircle(dx, dz, OUT + 0.5)) continue;
				int x = cx + dx, z = cz + dz;
				for (int yy = y; yy <= y + 16; yy++) {
					BlockPos p = new BlockPos(x, yy, z);
					if (!l.getBlockState(p).isAir()) l.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
				}
				for (int yy = y - 8; yy < y - 1; yy++) {
					var cur = l.getBlockState(new BlockPos(x, yy, z));
					if (cur.isAir() || cur.canBeReplaced() || cur.is(Blocks.WATER)) set(l, x, yy, z, Blocks.STONE);
				}
				double d = Math.sqrt(dx * dx + dz * dz);
				double n = BuildKit.noise(x, y, z);
				Block floor = d <= R ? (n < 0.25 ? Blocks.SANDSTONE : Blocks.SAND) : n < 0.3 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS;
				set(l, x, y - 1, z, floor);
			}
		BuildKit.skirt(l, cx - OUT, cz - OUT, cx + OUT, cz + OUT, y - 1, 5);
	}

	/** Muret de la lice et estrades de départ. */
	private static void ring(ServerLevel l, int cx, int y, int cz) {
		for (int dx = -R - 1; dx <= R + 1; dx++)
			for (int dz = -R - 1; dz <= R + 1; dz++) {
				if (!BuildKit.onRing(dx, dz, R + 1)) continue;
				boolean gate = Math.abs(dx) <= 1 && dz < 0; // entrée nord
				if (gate) continue;
				set(l, cx + dx, y, cz + dz, Blocks.POLISHED_ANDESITE);
				set(l, cx + dx, y + 1, cz + dz, (dx + dz) % 4 == 0 ? Blocks.STONE_BRICK_WALL : Blocks.ANDESITE_WALL);
			}
		// estrades est / ouest : 3 × 3, marches de quartz
		for (int side : new int[]{-1, 1}) {
			int px = cx + side * (R - 3);
			for (int a = -1; a <= 1; a++)
				for (int b = -1; b <= 1; b++) set(l, px + a, y - 1, cz + b, a == 0 && b == 0 ? Blocks.CHISELED_QUARTZ_BLOCK : Blocks.QUARTZ_BRICKS);
		}
		// blason central : cercle de pierre polie
		for (int dx = -2; dx <= 2; dx++)
			for (int dz = -2; dz <= 2; dz++)
				if (BuildKit.onRing(dx, dz, 2)) set(l, cx + dx, y - 1, cz + dz, Blocks.POLISHED_BLACKSTONE_BRICKS);
		set(l, cx, y - 1, cz, Blocks.GOLD_BLOCK);
	}

	/** Gradins : anneaux qui montent d'un bloc tous les deux blocs, dossiers de planches. */
	private static void stands(ServerLevel l, int cx, int y, int cz) {
		for (int t = 0; t < STANDS; t++) {
			double r = R + 2.5 + t * 2;
			for (int dx = -OUT; dx <= OUT; dx++)
				for (int dz = -OUT; dz <= OUT; dz++) {
					double d = Math.sqrt(dx * dx + dz * dz);
					if (d < r - 1 || d >= r + 1) continue;
					if (Math.abs(dx) <= 1 && dz < 0) {
						// allée d'entrée au nord : escalier vers le haut des gradins non bloqué
						set(l, cx + dx, y - 1, cz + dz, Blocks.POLISHED_ANDESITE);
						continue;
					}
					for (int h = 0; h <= t; h++) set(l, cx + dx, y + h, cz + dz, Blocks.STONE_BRICKS);
					if (d >= r) set(l, cx + dx, y + t, cz + dz, Blocks.SMOOTH_STONE_SLAB);
				}
		}
		// mur extérieur
		for (int dx = -OUT; dx <= OUT; dx++)
			for (int dz = -OUT; dz <= OUT; dz++) {
				if (!BuildKit.onRing(dx, dz, OUT - 1) || (Math.abs(dx) <= 1 && dz < 0)) continue;
				for (int h = 0; h <= STANDS + 1; h++) set(l, cx + dx, y + h, cz + dz, h == STANDS + 1 ? Blocks.STONE_BRICK_WALL : Blocks.STONE_BRICKS);
			}
	}

	private static void details(ServerLevel l, int cx, int y, int cz) {
		// quatre colonnes à braseros aux diagonales du muret
		for (int k = 0; k < 4; k++) {
			double a = Math.PI / 4 + k * Math.PI / 2;
			int x = cx + (int) Math.round(Math.cos(a) * (R + 1)), z = cz + (int) Math.round(Math.sin(a) * (R + 1));
			for (int h = 0; h < 4; h++) set(l, x, y + h, z, h == 0 ? Blocks.CHISELED_STONE_BRICKS : Blocks.STONE_BRICK_WALL);
			set(l, x, y + 4, z, Blocks.CAMPFIRE);
		}
		// lanternes sur le muret
		for (int k = 0; k < 12; k++) {
			double a = k * Math.PI / 6;
			int x = cx + (int) Math.round(Math.cos(a) * (R + 1)), z = cz + (int) Math.round(Math.sin(a) * (R + 1));
			if (l.getBlockState(new BlockPos(x, y + 2, z)).isAir() && !l.getBlockState(new BlockPos(x, y + 1, z)).isAir())
				set(l, x, y + 2, z, Blocks.LANTERN);
		}
		// arche d'entrée au nord
		int gz = cz - OUT + 1;
		for (int side : new int[]{-2, 2}) for (int h = 0; h < 5; h++) set(l, cx + side, y + h, gz, Blocks.CHISELED_STONE_BRICKS);
		for (int dx = -2; dx <= 2; dx++) set(l, cx + dx, y + 5, gz, Blocks.STONE_BRICKS);
		set(l, cx, y + 4, gz, Blocks.LANTERN);
		// Maître d'armes à l'entrée
		var v = EntityTypes.VILLAGER.create(l, EntitySpawnReason.STRUCTURE);
		if (v != null) {
			v.setPos(cx + 3.5, y, gz + 2.5);
			v.setNoAi(true);
			v.setCustomName(Component.literal("Maître d'armes").withStyle(ChatFormatting.GOLD));
			v.setCustomNameVisible(true);
			v.addTag(MASTER_TAG);
			v.addTag(com.carlostm2.rpgmod.kingdom.Kingdoms.NPC_TAG);
			v.setPersistenceRequired();
			l.addFreshEntity(v);
		}
		set(l, cx + 3, y, gz + 1, Blocks.LECTERN);
		set(l, cx - 3, y, gz + 1, Blocks.BARREL);
	}

	/** Position de départ d'un duelliste : 0 = ouest, 1 = est. */
	public static BlockPos pad(BlockPos center, int side) {
		return center.offset(side == 0 ? -(R - 3) : R - 3, 0, 0);
	}
}
