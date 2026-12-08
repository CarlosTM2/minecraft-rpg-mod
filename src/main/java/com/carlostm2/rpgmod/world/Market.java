package com.carlostm2.rpgmod.world;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Halle du Carrefour : marché couvert en colombages le long de la route de l'est. Piliers de bois sur socles de pierre,
 * charpente apparente, toit à deux pans débordant, pignons enduits ; étals garnis de part et d'autre de l'allée,
 * lanternes sur chaînes, trois marchands (près d'eux, la boutique du mod est ouverte).
 */
public final class Market {
	/** Demi-longueur (axe x), demi-largeur (axe z), hauteur des piliers. */
	static final int HL = 11, HW = 4, PH = 5;

	/** Noms des marchands de la halle : le client ouvre l'onglet Marchand au clic (les étiquettes ne sont pas synchronisées). */
	public static final java.util.Set<String> MERCHANTS = java.util.Set.of("Marchande d'épices", "Colporteur", "Armurière ambulante");

	private Market() {
	}

	/** Côté serveur : clic sur un marchand de la halle = pas d'écran d'échange vanilla. */
	public static void init() {
		net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (entity instanceof net.minecraft.world.entity.npc.villager.Villager && entity.getCustomName() != null
					&& MERCHANTS.contains(entity.getCustomName().getString())) return net.minecraft.world.InteractionResult.SUCCESS;
			return net.minecraft.world.InteractionResult.PASS;
		});
	}

	public static List<Runnable> steps(ServerLevel l, int x, int y, int z) {
		List<Runnable> s = new ArrayList<>();
		s.add(() -> ground(l, x, y, z));
		s.add(() -> frame(l, x, y, z));
		s.add(() -> roof(l, x, y, z));
		s.add(() -> stalls(l, x, y, z));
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

	private static BlockState log(Block b, String axis) {
		return Interiors.prop(b.defaultBlockState(), "axis", axis);
	}

	private static void ground(ServerLevel l, int cx, int y, int cz) {
		for (int x = cx - HL - 3; x <= cx + HL + 3; x++)
			for (int z = cz - HW - 3; z <= cz + HW + 3; z++) {
				for (int yy = y; yy <= y + PH + 10; yy++) {
					BlockPos p = new BlockPos(x, yy, z);
					if (!l.getBlockState(p).isAir()) l.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
				}
				boolean in = Math.abs(x - cx) <= HL + 1 && Math.abs(z - cz) <= HW + 1;
				if (!in) continue;
				for (int yy = y - 6; yy < y - 1; yy++) {
					var cur = l.getBlockState(new BlockPos(x, yy, z));
					if (cur.isAir() || cur.canBeReplaced() || cur.is(Blocks.WATER)) set(l, x, yy, z, Blocks.DIRT);
				}
				double n = BuildKit.noise(x, y, z);
				boolean edge = Math.abs(x - cx) == HL + 1 || Math.abs(z - cz) == HW + 1;
				set(l, x, y - 1, z, edge ? Blocks.STONE_BRICKS : n < 0.2 ? Blocks.MOSSY_COBBLESTONE : n < 0.55 ? Blocks.COBBLESTONE : Blocks.ANDESITE);
			}
		BuildKit.skirt(l, cx - HL - 1, cz - HW - 1, cx + HL + 1, cz + HW + 1, y - 1, 4);
	}

	private static void frame(ServerLevel l, int cx, int y, int cz) {
		// piliers tous les 4 blocs sur les deux longs côtés, socle de pierre
		for (int dx = -HL + 1; dx <= HL - 1; dx += 4)
			for (int sz : new int[]{-HW, HW}) {
				int x = cx + dx, z = cz + sz;
				set(l, x, y, z, Blocks.STONE_BRICKS);
				for (Direction d : Direction.Plane.HORIZONTAL) {
					var q = new BlockPos(x + d.getStepX(), y, z + d.getStepZ());
					if (l.getBlockState(q).isAir()) set(l, q.getX(), y, q.getZ(), stair(Blocks.STONE_BRICK_STAIRS, d.getOpposite(), false));
				}
				for (int yy = y + 1; yy <= y + PH; yy++) set(l, x, yy, z, log(Blocks.STRIPPED_SPRUCE_LOG, "y"));
				// aisseliers : escaliers à l'envers sous la sablière
				set(l, x - 1, y + PH, z, stair(Blocks.SPRUCE_STAIRS, Direction.EAST, true));
				set(l, x + 1, y + PH, z, stair(Blocks.SPRUCE_STAIRS, Direction.WEST, true));
			}
		// sablières (le long de x) et entraits (le long de z)
		for (int dx = -HL; dx <= HL; dx++)
			for (int sz : new int[]{-HW, HW}) set(l, cx + dx, y + PH + 1, cz + sz, log(Blocks.SPRUCE_LOG, "x"));
		for (int dx = -HL + 1; dx <= HL - 1; dx += 4)
			for (int dz = -HW + 1; dz <= HW - 1; dz++) set(l, cx + dx, y + PH + 1, cz + dz, log(Blocks.SPRUCE_LOG, "z"));
	}

	private static void roof(ServerLevel l, int cx, int y, int cz) {
		int base = y + PH + 2, over = 2;
		int half = HW + over;
		for (int k = 0; k <= half; k++) {
			int yy = base + k;
			for (int dx = -HL - 1; dx <= HL + 1; dx++) {
				int x = cx + dx;
				if (k == half) {
					set(l, x, yy, cz, Interiors.prop(Blocks.DARK_OAK_SLAB.defaultBlockState(), "type", "bottom"));
					continue;
				}
				int zN = cz - half + k, zS = cz + half - k;
				set(l, x, yy, zN, stair(Blocks.DARK_OAK_STAIRS, Direction.SOUTH, false));
				set(l, x, yy, zS, stair(Blocks.DARK_OAK_STAIRS, Direction.NORTH, false));
				if (k == 0) {
					set(l, x, yy - 1, zN, stair(Blocks.DARK_OAK_STAIRS, Direction.NORTH, true));
					set(l, x, yy - 1, zS, stair(Blocks.DARK_OAK_STAIRS, Direction.SOUTH, true));
				}
				// pignons pleins aux deux bouts, en retrait du débord
				if (Math.abs(dx) == HL)
					for (int z = zN + 1; z < zS; z++)
						set(l, x, yy, z, (z - cz) % 3 == 0 ? log(Blocks.SPRUCE_LOG, "y") : Blocks.CALCITE.defaultBlockState());
			}
		}
		// faîtage : lanternes aux deux bouts
		for (int sx : new int[]{-1, 1}) {
			set(l, cx + sx * (HL + 1), base + half - 1, cz, Blocks.IRON_CHAIN);
			set(l, cx + sx * (HL + 1), base + half - 2, cz, Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
		}
	}

	private static void stalls(ServerLevel l, int cx, int y, int cz) {
		Block[][] goods = {
				{Blocks.HAY_BLOCK, Blocks.PUMPKIN, Blocks.MELON},
				{Blocks.BARREL, Blocks.DECORATED_POT, Blocks.BARREL},
				{Blocks.BOOKSHELF, Blocks.CHISELED_BOOKSHELF, Blocks.LECTERN},
				{Blocks.SMOKER, Blocks.BARREL, Blocks.HONEY_BLOCK},
				{Blocks.ANVIL, Blocks.GRINDSTONE, Blocks.SMITHING_TABLE}};
		BlockState candle = Interiors.prop(Interiors.prop(Blocks.CANDLE.defaultBlockState(), "candles", "2"), "lit", "true");
		int k = 0;
		for (int dx = -HL + 2; dx <= HL - 3; dx += 4)
			for (int sz : new int[]{-1, 1}) {
				Block[] g = goods[k++ % goods.length];
				int z = cz + sz * (HW - 1);
				// comptoir (dalles hautes) avec la marchandise derrière, contre le bord
				for (int i = 0; i < 3; i++) {
					int x = cx + dx + i;
					set(l, x, y, z - sz, Interiors.prop(Blocks.SPRUCE_SLAB.defaultBlockState(), "type", "top"));
					set(l, x, y, z, g[i]);
				}
				set(l, cx + dx + 1, y + 1, z - sz, candle);
			}
		// lanternes sur chaînes sous chaque entrait
		for (int dx = -HL + 1; dx <= HL - 1; dx += 4) {
			set(l, cx + dx, y + PH, cz, Blocks.IRON_CHAIN);
			set(l, cx + dx, y + PH - 1, cz, Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
		}
		Caves.label(l, cx + HL + 1.5, y + PH + 1.2, cz + 0.5, Component.literal("Halle du Carrefour").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), "rpgmod_halle");
		Caves.label(l, cx + HL + 1.5, y + PH + 0.85, cz + 0.5, Component.literal("Marchands : boutique ouverte (touche du menu)").withStyle(ChatFormatting.GRAY), "rpgmod_halle");
		// marchands immobiles
		String[] names = {"Marchande d'épices", "Colporteur", "Armurière ambulante"};
		var profs = List.of(net.minecraft.world.entity.npc.villager.VillagerProfession.FARMER,
				net.minecraft.world.entity.npc.villager.VillagerProfession.CARTOGRAPHER,
				net.minecraft.world.entity.npc.villager.VillagerProfession.ARMORER);
		for (int i = 0; i < 3; i++) {
			var v = net.minecraft.world.entity.EntityTypes.VILLAGER.create(l, net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
			if (v == null) continue;
			int dx = new int[]{-6, -2, 6}[i];
			int sz = i % 2 == 0 ? -1 : 1;
			v.setPos(cx + dx + 0.5, y, cz + sz * (HW - 1) + 0.5);
			v.setVillagerData(v.getVillagerData().withProfession(l.registryAccess(), profs.get(i)));
			v.setNoAi(true);
			v.setPersistenceRequired();
			float yaw = sz < 0 ? 0f : 180f;
			v.setYRot(yaw);
			v.setYHeadRot(yaw);
			v.setYBodyRot(yaw);
			v.setCustomName(Component.literal(names[i]).withStyle(ChatFormatting.YELLOW));
			v.setCustomNameVisible(true);
			v.addTag("rpgmod_marchand_halle");
			l.addFreshEntity(v);
		}
	}
}
