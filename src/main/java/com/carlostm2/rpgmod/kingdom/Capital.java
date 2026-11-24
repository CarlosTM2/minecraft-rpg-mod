package com.carlostm2.rpgmod.kingdom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.resources.ResourceKey;

/**
 * Construction d'une capitale (49 × 49) : remparts et tours d'angle, quatre portes, routes, place centrale
 * avec statue, palais au nord, forge, taverne, maison du héraut, deux maisons, et leurs habitants.
 */
public final class Capital {
	public static final int HALF = 24;
	private static final int FLAGS = 2;

	private Capital() {
	}

	private static void set(ServerLevel l, int x, int y, int z, Block b) {
		l.setBlock(new BlockPos(x, y, z), b.defaultBlockState(), FLAGS);
	}

	private static void set(ServerLevel l, int x, int y, int z, BlockState s) {
		l.setBlock(new BlockPos(x, y, z), s, FLAGS);
	}

	/** Construit la capitale autour de {@code c} (y ignoré : sol nivelé). Renvoie le centre de la place. */
	public static BlockPos build(ServerLevel l, BlockPos c, Kingdom k) {
		Kingdom.Style s = k.style;
		int cx = c.getX(), cz = c.getZ();
		// Niveau du sol : médiane de 9 relevés, au-dessus de la mer.
		int[] hs = new int[9];
		int i = 0;
		for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
			hs[i++] = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx + dx * 18, cz + dz * 18);
		java.util.Arrays.sort(hs);
		int y = Math.max(hs[4], l.getSeaLevel() + 2);

		// Terrassement : on remblaie dessous, on dégage au-dessus (arbres, relief).
		for (int x = -HALF - 2; x <= HALF + 2; x++) {
			for (int z = -HALF - 2; z <= HALF + 2; z++) {
				for (int yy = y - 8; yy < y; yy++) {
					BlockPos p = new BlockPos(cx + x, yy, cz + z);
					if (l.getBlockState(p).canBeReplaced() || !l.getFluidState(p).isEmpty()) set(l, cx + x, yy, cz + z, Blocks.DIRT);
				}
				set(l, cx + x, y - 1, cz + z, Math.abs(x) > HALF ? Blocks.GRASS_BLOCK : s.floor());
				for (int yy = y; yy < y + 28; yy++) {
					if (!l.getBlockState(new BlockPos(cx + x, yy, cz + z)).isAir()) set(l, cx + x, yy, cz + z, Blocks.AIR);
				}
			}
		}
		// Herbe entre les bâtiments, routes en croix, place centrale.
		for (int x = -HALF + 1; x < HALF; x++) {
			for (int z = -HALF + 1; z < HALF; z++) {
				boolean road = Math.abs(x) <= 1 || Math.abs(z) <= 1;
				boolean plaza = Math.abs(x) <= 6 && Math.abs(z) <= 6;
				set(l, cx + x, y - 1, cz + z, plaza ? ((x + z) % 2 == 0 ? s.floor() : s.trim()) : road ? s.floor() : Blocks.GRASS_BLOCK);
			}
		}
		// Remparts (5 de haut, créneaux) et portes au milieu de chaque côté.
		for (int t = -HALF; t <= HALF; t++) {
			for (int[] w : new int[][]{{t, -HALF}, {t, HALF}, {-HALF, t}, {HALF, t}}) {
				boolean gate = Math.abs(t) <= 1;
				for (int yy = 0; yy < 5; yy++) {
					if (gate && yy < 4) continue;
					set(l, cx + w[0], y + yy, cz + w[1], yy == 4 ? s.trim() : s.wall());
				}
				if (Math.abs(t) % 2 == 0) set(l, cx + w[0], y + 5, cz + w[1], s.wall());
			}
		}
		// Tours d'angle.
		for (int[] corner : new int[][]{{-HALF, -HALF}, {HALF, -HALF}, {-HALF, HALF}, {HALF, HALF}}) {
			for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) for (int yy = 0; yy < 9; yy++) {
				boolean edge = Math.abs(x) == 2 || Math.abs(z) == 2;
				if (edge || yy == 8) set(l, cx + corner[0] + x, y + yy, cz + corner[1] + z, yy == 8 ? s.trim() : s.wall());
			}
			set(l, cx + corner[0], y + 9, cz + corner[1], s.light());
		}
		// Lanternes le long des routes.
		for (int t = 4; t < HALF - 1; t += 5) {
			for (int[] d : new int[][]{{t, 3}, {-t, 3}, {t, -3}, {-t, -3}, {3, t}, {3, -t}, {-3, t}, {-3, -t}}) {
				set(l, cx + d[0], y, cz + d[1], s.log());
				set(l, cx + d[0], y + 1, cz + d[1], s.light());
			}
		}
		// Statue au centre de la place.
		for (int yy = 0; yy < 4; yy++) set(l, cx, y + yy, cz, yy == 0 ? s.trim() : yy == 3 ? s.treasure() : s.statue());
		set(l, cx, y + 4, cz, s.light());
		for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) set(l, cx + d[0], y, cz + d[1], s.trim());

		// Bâtiments.
		house(l, cx - 6, y, cz - 21, 13, 9, 7, s, Direction.SOUTH);   // palais (nord)
		house(l, cx + 9, y, cz - 18, 9, 7, 5, s, Direction.WEST);     // forge
		house(l, cx - 17, y, cz - 18, 9, 7, 5, s, Direction.EAST);    // taverne
		house(l, cx + 9, y, cz + 10, 8, 7, 5, s, Direction.WEST);     // maison du héraut
		house(l, cx - 16, y, cz + 10, 7, 7, 5, s, Direction.EAST);    // maison
		house(l, cx - 4, y, cz + 14, 7, 6, 5, s, Direction.NORTH);    // maison
		// Décor intérieur.
		set(l, cx, y, cz - 18, s.treasure());                         // trône
		set(l, cx, y + 1, cz - 18, s.statue());
		set(l, cx + 12, y, cz - 16, Blocks.ANVIL);
		set(l, cx + 14, y, cz - 16, Blocks.BLAST_FURNACE);
		set(l, cx + 13, y, cz - 13, Blocks.SMITHING_TABLE);
		set(l, cx - 15, y, cz - 16, Blocks.BARREL);
		set(l, cx - 14, y, cz - 16, Blocks.BARREL);
		set(l, cx - 12, y, cz - 14, Blocks.CRAFTING_TABLE);
		set(l, cx + 12, y, cz + 13, Blocks.LECTERN);
		set(l, cx - 3, y, cz - 19, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));
		set(l, cx + 3, y, cz - 19, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));

		// Habitants.
		BlockPos center = new BlockPos(cx, y, cz);
		npc(l, k, "souverain", k.ruler, cx + 0.5, y + 1, cz - 16.5, VillagerProfession.CLERIC, true);
		npc(l, k, "heraut", "Héraut de " + k.name, cx + 3.5, y, cz + 3.5, VillagerProfession.LIBRARIAN, false);
		npc(l, k, "marchand", "Marchand de " + k.name, cx - 3.5, y, cz + 3.5, VillagerProfession.CARTOGRAPHER, false);
		npc(l, k, "forgeron", "Forgeron", cx + 12.5, y, cz - 14.5, VillagerProfession.WEAPONSMITH, false);
		npc(l, k, "aubergiste", "Aubergiste", cx - 13.5, y, cz - 15.5, VillagerProfession.BUTCHER, false);
		npc(l, k, "habitant", k.people.substring(0, k.people.length() - 1) + " de " + k.name, cx - 12.5, y, cz + 12.5, VillagerProfession.FARMER, false);
		npc(l, k, "habitant", k.people.substring(0, k.people.length() - 1) + " de " + k.name, cx + 6.5, y, cz - 4.5, VillagerProfession.SHEPHERD, false);
		for (int[] g : new int[][]{{-2, -HALF + 2}, {2, -HALF + 2}, {-2, HALF - 2}, {2, HALF - 2}}) guard(l, k, cx + g[0] + 0.5, y, cz + g[1] + 0.5);
		return center;
	}

	/** Maison : murs, poteaux d'angle, fenêtres, toit plat débordant, porte côté {@code door}. */
	private static void house(ServerLevel l, int x0, int y, int z0, int w, int d, int h, Kingdom.Style s, Direction door) {
		for (int x = 0; x < w; x++) {
			for (int z = 0; z < d; z++) {
				set(l, x0 + x, y - 1, z0 + z, s.floor());
				boolean edge = x == 0 || z == 0 || x == w - 1 || z == d - 1;
				boolean corner = (x == 0 || x == w - 1) && (z == 0 || z == d - 1);
				for (int yy = 0; yy < h; yy++) {
					if (!edge) continue;
					boolean window = yy == 2 && !corner && (x % 3 == 1 || z % 3 == 1);
					set(l, x0 + x, y + yy, z0 + z, corner ? s.log() : window ? Blocks.GLASS_PANE : s.wall());
				}
			}
		}
		for (int x = -1; x <= w; x++) for (int z = -1; z <= d; z++) set(l, x0 + x, y + h, z0 + z, s.roof());
		set(l, x0 + w / 2, y + h - 1, z0 + d / 2, s.light());
		int dx, dz;
		switch (door) {
			case NORTH -> {
				dx = x0 + w / 2;
				dz = z0;
			}
			case SOUTH -> {
				dx = x0 + w / 2;
				dz = z0 + d - 1;
			}
			case EAST -> {
				dx = x0 + w - 1;
				dz = z0 + d / 2;
			}
			default -> {
				dx = x0;
				dz = z0 + d / 2;
			}
		}
		set(l, dx, y, dz, Blocks.AIR);
		set(l, dx, y + 1, dz, Blocks.AIR);
		if (w >= 11) {
			set(l, dx + 1, y, dz, Blocks.AIR);
			set(l, dx + 1, y + 1, dz, Blocks.AIR);
			set(l, dx - 1, y, dz, Blocks.AIR);
			set(l, dx - 1, y + 1, dz, Blocks.AIR);
		}
	}

	static Villager npc(ServerLevel l, Kingdom k, String role, String name, double x, double y, double z, ResourceKey<VillagerProfession> prof, boolean bold) {
		Villager v = EntityTypes.VILLAGER.create(l, EntitySpawnReason.STRUCTURE);
		if (v == null) return null;
		v.setPos(x, y, z);
		v.setVillagerData(v.getVillagerData().withType(l.registryAccess(), k.villager).withProfession(l.registryAccess(), prof));
		v.setNoAi(true);
		v.setPersistenceRequired();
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
