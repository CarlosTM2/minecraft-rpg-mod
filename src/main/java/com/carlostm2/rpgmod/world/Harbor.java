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
 * Le lac du sud-est : un phare sur un îlot rocheux (fût à bandes blanches et rouges, galerie, lanterne vitrée qui
 * brille), un ponton de pêche sur la rive avec cabane, tonneaux et barques, un vieux pêcheur, et un coffre englouti
 * dans le sable au pied de l'îlot.
 */
public final class Harbor {
	private Harbor() {
	}

	/**
	 * @param ix,iz centre de l'îlot ; @param px,pz pied du ponton (sur la rive) ; @param water niveau de l'eau
	 *              (surface = water - 1).
	 */
	public static List<Runnable> steps(ServerLevel l, int ix, int iz, int px, int pz, int water) {
		List<Runnable> s = new ArrayList<>();
		s.add(() -> islet(l, ix, water, iz));
		s.add(() -> lighthouse(l, ix, water, iz));
		s.add(() -> pier(l, px, pz, ix, iz, water));
		s.add(() -> sunken(l, ix, water, iz));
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

	// ------------------------------------------------------------------ îlot

	private static void islet(ServerLevel l, int cx, int wy, int cz) {
		for (int dx = -9; dx <= 9; dx++)
			for (int dz = -9; dz <= 9; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz) + BuildKit.noise(cx + dx, 0, cz + dz) * 1.6;
				if (d > 8.5) continue;
				int x = cx + dx, z = cz + dz;
				int top = wy + (int) Math.round(Math.max(-1, 3.2 - d * 0.55));
				for (int y = wy - 7; y <= top; y++) {
					double n = BuildKit.noise(x, y, z);
					Block b = y == top && top >= wy ? (n < 0.35 ? Blocks.MOSS_BLOCK : n < 0.6 ? Blocks.MOSSY_COBBLESTONE : Blocks.ANDESITE)
							: n < 0.3 ? Blocks.COBBLESTONE : n < 0.6 ? Blocks.ANDESITE : Blocks.STONE;
					set(l, x, y, z, b);
				}
				for (int y = top + 1; y <= wy + 40; y++) {
					BlockPos p = new BlockPos(x, y, z);
					if (!l.getBlockState(p).isAir() && !l.getBlockState(p).is(Blocks.WATER)) l.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
				}
			}
	}

	// ------------------------------------------------------------------ phare

	private static void lighthouse(ServerLevel l, int cx, int wy, int cz) {
		int base = wy + 3, H = 22, R = 3;
		for (int y = base; y < base + H; y++) {
			int k = y - base;
			// bandes : rouge 3, blanc 4 ; légère conicité (rayon 3 puis 2 au sommet)
			int r = k < 14 ? R : 2;
			boolean red = (k / 4) % 2 == 1;
			for (int dx = -r - 1; dx <= r + 1; dx++)
				for (int dz = -r - 1; dz <= r + 1; dz++) {
					if (!BuildKit.onRing(dx, dz, r)) {
						if (BuildKit.inCircle(dx, dz, r)) set(l, cx + dx, y, cz + dz, Blocks.AIR);
						continue;
					}
					boolean window = k % 7 == 3 && (dx == 0 || dz == 0) && k > 2;
					boolean door = k <= 1 && dx == 0 && dz == r;
					if (door) {
						set(l, cx + dx, y, cz + dz, Blocks.AIR);
						continue;
					}
					set(l, cx + dx, y, cz + dz, window ? Blocks.GLASS_PANE.defaultBlockState()
							: (red ? Blocks.RED_NETHER_BRICKS : Blocks.SMOOTH_QUARTZ).defaultBlockState());
				}
			// retrait du fût : corniche d'escaliers au changement de rayon
			if (k == 13)
				for (int dx = -R; dx <= R; dx++)
					for (int dz = -R; dz <= R; dz++)
						if (BuildKit.onRing(dx, dz, R)) set(l, cx + dx, y + 1, cz + dz, stair(Blocks.QUARTZ_STAIRS, BuildKit.out(dx, dz).getOpposite(), false));
		}
		// échelle intérieure contre le mur nord
		for (int y = base; y < base + H + 1; y++) set(l, cx, y, cz - 1, Interiors.prop(Blocks.LADDER.defaultBlockState(), "facing", "south"));
		for (int y = base; y < base + H + 1; y++) set(l, cx, y, cz - 2, Blocks.SMOOTH_QUARTZ);
		// galerie : plancher débordant, garde-corps
		int g = base + H;
		for (int dx = -4; dx <= 4; dx++)
			for (int dz = -4; dz <= 4; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d > 4.45) continue;
				set(l, cx + dx, g, cz + dz, Blocks.POLISHED_DEEPSLATE);
				if (BuildKit.onRing(dx, dz, 4)) {
					set(l, cx + dx, g + 1, cz + dz, Blocks.IRON_BARS);
					set(l, cx + dx, g - 1, cz + dz, stair(Blocks.DEEPSLATE_TILE_STAIRS, BuildKit.out(dx, dz).getOpposite(), true));
				}
			}
		set(l, cx, g, cz - 1, Blocks.AIR); // trémie de l'échelle
		// lanterne vitrée et feu
		for (int y = g + 1; y <= g + 4; y++)
			for (int dx = -2; dx <= 2; dx++)
				for (int dz = -2; dz <= 2; dz++) {
					if (!BuildKit.onRing(dx, dz, 2)) continue;
					boolean corner = Math.abs(dx) == 2 && Math.abs(dz) >= 1 || Math.abs(dz) == 2 && Math.abs(dx) >= 1;
					set(l, cx + dx, y, cz + dz, corner && (Math.abs(dx) == Math.abs(dz)) ? Blocks.POLISHED_DEEPSLATE_WALL.defaultBlockState() : Blocks.GLASS.defaultBlockState());
				}
		set(l, cx, g + 1, cz, Blocks.POLISHED_DEEPSLATE);
		set(l, cx, g + 2, cz, Blocks.SEA_LANTERN);
		set(l, cx, g + 3, cz, Blocks.GLOWSTONE);
		// dôme
		for (int dx = -3; dx <= 3; dx++)
			for (int dz = -3; dz <= 3; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d <= 3.4) set(l, cx + dx, g + 5, cz + dz, d > 2.5 ? stair(Blocks.DEEPSLATE_TILE_STAIRS, BuildKit.out(dx, dz).getOpposite(), false) : Blocks.POLISHED_DEEPSLATE.defaultBlockState());
				if (d <= 1.6) set(l, cx + dx, g + 6, cz + dz, d > 0.9 ? stair(Blocks.DEEPSLATE_TILE_STAIRS, BuildKit.out(dx, dz).getOpposite(), false) : Blocks.POLISHED_DEEPSLATE.defaultBlockState());
			}
		set(l, cx, g + 7, cz, Blocks.IRON_BARS);
		set(l, cx, g + 8, cz, Blocks.END_ROD);
		// coffre de la galerie (gardien du phare)
		Caves.lootChest(l, new BlockPos(cx + 3, g + 1, cz), 3, Direction.WEST, RandomSource.create(cx * 13L + cz));
		Caves.label(l, cx + 0.5, base + 3.2, cz + R + 1.5, Component.literal("Phare des Brumes").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD), "rpgmod_phare");
		// petit quai de l'îlot et lanternes
		for (int k = 0; k < 4; k++) set(l, cx, base - 1, cz + R + 1 + k, Blocks.SPRUCE_PLANKS);
		set(l, cx + 1, base, cz + R + 2, Blocks.LANTERN);
	}

	// ------------------------------------------------------------------ ponton

	private static void pier(ServerLevel l, int px, int pz, int ix, int iz, int wy) {
		// direction rive → îlot, arrondie à un axe
		int ddx = ix - px, ddz = iz - pz;
		Direction dir = Math.abs(ddx) >= Math.abs(ddz) ? (ddx > 0 ? Direction.EAST : Direction.WEST) : (ddz > 0 ? Direction.SOUTH : Direction.NORTH);
		Direction side = dir.getClockWise();
		int len = 16, deck = wy;
		for (int k = -3; k < len; k++) {
			for (int w = -1; w <= 1; w++) {
				int x = px + dir.getStepX() * k + side.getStepX() * w, z = pz + dir.getStepZ() * k + side.getStepZ() * w;
				set(l, x, deck, z, w == 0 ? Blocks.SPRUCE_PLANKS : Blocks.STRIPPED_SPRUCE_WOOD);
				for (int y = deck + 1; y <= deck + 4; y++) {
					BlockPos p = new BlockPos(x, y, z);
					if (!l.getBlockState(p).isAir()) l.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
				}
				// pieux jusqu'au fond, tous les 4
				if (Math.abs(w) == 1 && k % 4 == 0) {
					for (int y = deck - 1; y >= deck - 8; y--) {
						BlockPos p = new BlockPos(x, y, z);
						var st = l.getBlockState(p);
						if (!st.isAir() && !st.is(Blocks.WATER)) break;
						l.setBlock(p, Interiors.prop(Blocks.SPRUCE_LOG.defaultBlockState(), "axis", "y"), 2);
					}
					set(l, x, deck + 1, z, Blocks.SPRUCE_FENCE);
					if (k % 8 == 0) set(l, x, deck + 2, z, Blocks.LANTERN);
				}
			}
		}
		// plateforme du bout, tonneaux, cabane sur la rive
		int ex = px + dir.getStepX() * len, ez = pz + dir.getStepZ() * len;
		for (int a = -2; a <= 2; a++)
			for (int b = 0; b <= 3; b++) {
				int x = ex + side.getStepX() * a + dir.getStepX() * b, z = ez + side.getStepZ() * a + dir.getStepZ() * b;
				set(l, x, deck, z, Blocks.SPRUCE_PLANKS);
			}
		set(l, ex + side.getStepX() * 2, deck + 1, ez + side.getStepZ() * 2, Blocks.BARREL);
		set(l, ex + side.getStepX() * 2 + dir.getStepX(), deck + 1, ez + side.getStepZ() * 2 + dir.getStepZ(), Blocks.BARREL);
		set(l, ex - side.getStepX() * 2, deck + 1, ez - side.getStepZ() * 2, Blocks.COMPOSTER);
		// cabane de pêcheur (5×5) sur la rive, côté droit du ponton
		int hx = px - dir.getStepX() * 3 + side.getStepX() * 4, hz = pz - dir.getStepZ() * 3 + side.getStepZ() * 4;
		int hy = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, hx, hz);
		// Pilotis aux angles et sous les bords : la cabane repose sur le sol (ou le fond de l'eau), jamais dans le vide.
		for (int a = -2; a <= 2; a += 2)
			for (int b = -2; b <= 2; b += 2)
				for (int yy = Terrain.ground(l, hx + a, hz + b) + 1; yy < hy - 1; yy++)
					set(l, hx + a, yy, hz + b, Blocks.SPRUCE_LOG);
		for (int a = -2; a <= 2; a++)
			for (int b = -2; b <= 2; b++) {
				int x = hx + a, z = hz + b;
				set(l, x, hy - 1, z, Blocks.SPRUCE_PLANKS);
				for (int y = hy; y <= hy + 3; y++) {
					boolean wall = Math.abs(a) == 2 || Math.abs(b) == 2;
					boolean corner = Math.abs(a) == 2 && Math.abs(b) == 2;
					boolean door = a == 0 && b == -2 && y <= hy + 1;
					boolean win = wall && !corner && y == hy + 1 && (a == 0 || b == 0) && !door;
					set(l, x, y, z, !wall || door ? Blocks.AIR.defaultBlockState()
							: corner ? Interiors.prop(Blocks.SPRUCE_LOG.defaultBlockState(), "axis", "y")
							: win ? Blocks.GLASS_PANE.defaultBlockState() : Blocks.SPRUCE_PLANKS.defaultBlockState());
				}
			}
		for (int k = 0; k <= 3; k++)
			for (int a = -3; a <= 3; a++) {
				int x = hx + a;
				set(l, x, hy + 4 + k, hz - 3 + k, stair(Blocks.SPRUCE_STAIRS, Direction.SOUTH, false));
				set(l, x, hy + 4 + k, hz + 3 - k, stair(Blocks.SPRUCE_STAIRS, Direction.NORTH, false));
				if (k == 3) set(l, x, hy + 7, hz, Interiors.prop(Blocks.SPRUCE_SLAB.defaultBlockState(), "type", "bottom"));
				if (Math.abs(a) == 2 && k < 3) for (int z = hz - 2 + k; z <= hz + 2 - k; z++) set(l, x, hy + 4 + k, z, Blocks.SPRUCE_PLANKS);
			}
		set(l, hx + 1, hy, hz + 1, Blocks.BARREL);
		set(l, hx - 1, hy, hz + 1, Blocks.SMOKER);
		set(l, hx, hy + 2, hz, Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, false));
		Caves.lootChest(l, new BlockPos(hx + 1, hy, hz - 1), 2, Direction.WEST, RandomSource.create(hx * 7L + hz));
		// barques amarrées
		for (int s : new int[]{-1, 1}) {
			var b = net.minecraft.world.entity.EntityTypes.SPRUCE_BOAT.create(l, net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
			if (b == null) continue;
			int bx = px + dir.getStepX() * (6 + s * 3) + side.getStepX() * 3 * s, bz = pz + dir.getStepZ() * (6 + s * 3) + side.getStepZ() * 3 * s;
			b.setPos(bx + 0.5, wy - 0.4, bz + 0.5);
			b.setYRot(dir.toYRot());
			l.addFreshEntity(b);
		}
		// le vieux pêcheur, au bout du ponton
		var v = net.minecraft.world.entity.EntityTypes.VILLAGER.create(l, net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
		if (v != null) {
			v.setPos(ex + 0.5 + dir.getStepX(), deck + 1, ez + 0.5 + dir.getStepZ());
			v.setVillagerData(v.getVillagerData().withProfession(l.registryAccess(), net.minecraft.world.entity.npc.villager.VillagerProfession.FISHERMAN));
			v.setNoAi(true);
			v.setPersistenceRequired();
			v.setYRot(dir.toYRot());
			v.setYHeadRot(dir.toYRot());
			v.setYBodyRot(dir.toYRot());
			v.setCustomName(Component.literal("Vieux pêcheur").withStyle(ChatFormatting.YELLOW));
			v.setCustomNameVisible(true);
			l.addFreshEntity(v);
		}
		Caves.label(l, px + 0.5, deck + 3.2, pz + 0.5, Component.literal("Ponton du Lac").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), "rpgmod_ponton");
		Caves.label(l, px + 0.5, deck + 2.85, pz + 0.5, Component.literal("On dit qu'un coffre dort au pied du phare…").withStyle(ChatFormatting.GRAY), "rpgmod_ponton");
	}

	// ------------------------------------------------------------------ trésor englouti

	private static void sunken(ServerLevel l, int cx, int wy, int cz) {
		int x = cx - 11, z = cz + 4;
		int y = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR, x, z);
		BlockPos chest = new BlockPos(x, y - 1, z);
		l.setBlock(chest, Blocks.CHEST.defaultBlockState(), 2);
		Caves.lootChest(l, chest, 4, Direction.EAST, RandomSource.create(x * 31L + z));
		// épave : quelques planches et un mât couché, algues
		for (int k = -3; k <= 3; k++) set(l, x + 1, y - 1, z + k, Blocks.STRIPPED_DARK_OAK_WOOD);
		for (int k = 0; k < 5; k++) set(l, x + 2 + k, y, z - 1, Interiors.prop(Blocks.DARK_OAK_LOG.defaultBlockState(), "axis", "x"));
		set(l, x - 1, y, z + 2, Blocks.SEAGRASS);
		set(l, x + 2, y, z + 2, Blocks.SEAGRASS);
		set(l, x - 1, y, z - 2, Blocks.SEA_PICKLE);
	}
}
