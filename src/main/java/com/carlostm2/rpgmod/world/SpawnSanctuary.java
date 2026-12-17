package com.carlostm2.rpgmod.world;

import com.carlostm2.rpgmod.item.Storage;
import com.carlostm2.rpgmod.kingdom.Kingdoms;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.HashMap;
import java.util.Map;

/**
 * Le Sanctuaire de l'Éveil, bâti une fois au point d'apparition du monde : une place ronde (rayon 20) ceinte d'un muret à
 * quatre portes, un pavillon de huit colonnes de quartz sous une coupole de verre à nervures, une fontaine au centre,
 * des lanternes partout, et quatre kiosques : la Banque (banquier : coffre et argent, coffre de guilde accroupi), le
 * Guide de l'Éveil (conseils), la Halte du voyageur (lit, établi) et l'Autel des éléments (décor).
 */
public final class SpawnSanctuary {
	public static final int R = 20, PAVILION = 9;
	public static final String GUIDE_TAG = "rpgmod_guide_eveil", FLAG = "sanctuaire_eveil";

	private SpawnSanctuary() {
	}

	public static void init() {
		ServerPlayConnectionEvents.JOIN.register((h, s, srv) -> srv.execute(() -> {
			ServerLevel ow = srv.overworld();
			Map<String, Boolean> built = ((AttachmentTarget) ow).getAttachedOrCreate(Kingdoms.BUILT);
			if (built.getOrDefault(FLAG, false)) return;
			Map<String, Boolean> nb = new HashMap<>(built);
			nb.put(FLAG, true);
			// Monde déjà joué (plus de 10 min) : on ne terrasse rien sans l'accord de l'admin (/rpg sanctuaire).
			if (ow.getGameTime() > 12000) {
				((AttachmentTarget) ow).setAttached(Kingdoms.BUILT, nb);
				return;
			}
			BlockPos sp = ow.getRespawnData().pos();
			build(ow, sp.getX(), sp.getZ());
			((AttachmentTarget) ow).setAttached(Kingdoms.BUILT, nb);
		}));
		UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			if (world.isClientSide() || hand != InteractionHand.MAIN_HAND || !entity.entityTags().contains(GUIDE_TAG)
					|| !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
			guide(sp);
			return InteractionResult.SUCCESS;
		});
	}

	private static void guide(ServerPlayer p) {
		String[] tips = {
				"✦ Bienvenue au Sanctuaire de l'Éveil !",
				" • Touche du menu RPG (K par défaut, réglable dans Contrôles) : ton menu (classe, sorts, talents, équipement, quêtes, carnet…).",
				" • Les monstres sont faibles près d'ici et deviennent plus forts à mesure que tu t'éloignes.",
				" • Le banquier garde ton argent et un coffre de 54 places (accroupi : coffre de guilde).",
				" • Les sacs à dos s'achètent chez le marchand (onglet Marchand du menu).",
				" • Au niveau 50, choisis ton élément ; le Carnet (menu) contient un guide complet."};
		for (int i = 0; i < tips.length; i++) com.carlostm2.rpgmod.net.Ui.say(p, Component.literal(tips[i]).withStyle(i == 0 ? ChatFormatting.GOLD : ChatFormatting.GRAY));
	}

	private static void set(ServerLevel l, int x, int y, int z, BlockState st) {
		l.setBlock(new BlockPos(x, y, z), st, 2);
	}

	private static void set(ServerLevel l, int x, int y, int z, Block b) {
		set(l, x, y, z, b.defaultBlockState());
	}

	/** Bâtit le sanctuaire centré en (cx, cz), au niveau du sol. Renvoie le sol de la place. */
	public static int build(ServerLevel l, int cx, int cz) {
		for (int dx = -R - 8; dx <= R + 8; dx += 16) for (int dz = -R - 8; dz <= R + 8; dz += 16) l.getChunk((cx + dx) >> 4, (cz + dz) >> 4);
		l.getChunk((cx + R + 8) >> 4, (cz + R + 8) >> 4);
		int y = Math.max(l.getSeaLevel() + 1, l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz));
		// Terrassement : place ronde, fondations jusqu'au sol, air au-dessus, talus autour.
		for (int dx = -R - 2; dx <= R + 2; dx++)
			for (int dz = -R - 2; dz <= R + 2; dz++) {
				if (!BuildKit.inCircle(dx, dz, R + 2.5)) continue;
				int x = cx + dx, z = cz + dz;
				for (int yy = y - 1; yy >= y - 14; yy--) {
					BlockState st = l.getBlockState(new BlockPos(x, yy, z));
					if (!st.isAir() && !st.canBeReplaced() && !st.is(Blocks.WATER)) break;
					set(l, x, yy, z, Blocks.STONE_BRICKS);
				}
				for (int yy = y; yy <= y + 24; yy++) set(l, x, yy, z, Blocks.AIR);
			}
		BuildKit.skirt(l, cx - R - 2, cz - R - 2, cx + R + 2, cz + R + 2, y - 1, 6);
		floor(l, cx, y - 1, cz);
		wall(l, cx, y, cz);
		fountain(l, cx, y, cz);
		pavilion(l, cx, y, cz);
		kiosks(l, cx, y, cz);
		Caves.label(l, cx + 0.5, y + 13.4, cz + 0.5, Component.literal("Sanctuaire de l'Éveil").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), "rpgmod_sanctuaire");
		Caves.label(l, cx + 0.5, y + 13.05, cz + 0.5, Component.literal("Point de départ des Éveillés").withStyle(ChatFormatting.GRAY), "rpgmod_sanctuaire");
		return y;
	}

	/** Sol : rosace claire au centre, anneaux de briques, allées cardinales, éclairage encastré. */
	private static void floor(ServerLevel l, int cx, int fy, int cz) {
		for (int dx = -R; dx <= R; dx++)
			for (int dz = -R; dz <= R; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d > R + 0.5) continue;
				Block b;
				boolean path = Math.abs(dx) <= 1 || Math.abs(dz) <= 1;
				if (d < 5) b = (dx + dz) % 2 == 0 ? Blocks.SMOOTH_QUARTZ : Blocks.CHISELED_QUARTZ_BLOCK;
				else if (Math.abs(d - PAVILION) < 0.7) b = Blocks.POLISHED_DIORITE;
				else if (Math.abs(d - 13) < 0.6 && (int) Math.round(Math.toDegrees(Math.atan2(dz, dx))) % 30 == 0) b = Blocks.SEA_LANTERN;
				else if (path && d > 5) b = Blocks.POLISHED_GRANITE;
				else if (d < PAVILION) b = Blocks.POLISHED_ANDESITE;
				else b = BuildKit.noise(cx + dx, 0, cz + dz) > 0.55 ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS;
				set(l, cx + dx, fy, cz + dz, b);
			}
	}

	/** Muret circulaire, quatre portes encadrées de colonnes à lanternes. */
	private static void wall(ServerLevel l, int cx, int y, int cz) {
		for (int dx = -R; dx <= R; dx++)
			for (int dz = -R; dz <= R; dz++) {
				if (!BuildKit.onRing(dx, dz, R)) continue;
				if (Math.abs(dx) <= 2 || Math.abs(dz) <= 2) continue;
				set(l, cx + dx, y, cz + dz, Blocks.STONE_BRICK_WALL);
			}
		for (Direction d : Direction.Plane.HORIZONTAL) {
			for (int side : new int[]{-3, 3}) {
				int x = cx + d.getStepX() * R + (d.getStepX() == 0 ? side : 0);
				int z = cz + d.getStepZ() * R + (d.getStepZ() == 0 ? side : 0);
				for (int k = 0; k < 4; k++) set(l, x, y + k, z, k == 3 ? Blocks.CHISELED_STONE_BRICKS : Blocks.STONE_BRICKS);
				set(l, x, y + 4, z, Blocks.LANTERN.defaultBlockState());
			}
		}
		// lanternes sur le muret, tous les 30°
		for (int a = 15; a < 360; a += 30) {
			double r = Math.toRadians(a);
			int x = cx + (int) Math.round(Math.cos(r) * R), z = cz + (int) Math.round(Math.sin(r) * R);
			set(l, x, y, z, Blocks.STONE_BRICK_WALL);
			set(l, x, y + 1, z, Blocks.LANTERN.defaultBlockState());
		}
	}

	/** Fontaine : bassin de briques, eau, colonne de quartz couronnée d'une lanterne de mer et d'améthyste. */
	private static void fountain(ServerLevel l, int cx, int y, int cz) {
		for (int dx = -3; dx <= 3; dx++)
			for (int dz = -3; dz <= 3; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d > 3.4) continue;
				if (d > 2.5) set(l, cx + dx, y, cz + dz, Blocks.STONE_BRICKS);
				else set(l, cx + dx, y, cz + dz, Blocks.WATER);
			}
		for (int k = 0; k < 4; k++) set(l, cx, y + k, cz, k == 0 ? Blocks.CHISELED_QUARTZ_BLOCK : Blocks.QUARTZ_PILLAR);
		set(l, cx, y + 4, cz, Blocks.SEA_LANTERN);
		set(l, cx, y + 5, cz, Blocks.AMETHYST_CLUSTER);
	}

	/** Pavillon : huit colonnes de quartz, entablement, coupole de verre à nervures de quartz, lustre central. */
	private static void pavilion(ServerLevel l, int cx, int y, int cz) {
		int h = 7;
		for (int k = 0; k < 8; k++) {
			double a = k * Math.PI / 4 + Math.PI / 8;
			int x = cx + (int) Math.round(Math.cos(a) * PAVILION), z = cz + (int) Math.round(Math.sin(a) * PAVILION);
			set(l, x, y, z, Blocks.CHISELED_QUARTZ_BLOCK);
			for (int yy = 1; yy < h; yy++) set(l, x, y + yy, z, Blocks.QUARTZ_PILLAR);
			set(l, x, y + h, z, Blocks.CHISELED_QUARTZ_BLOCK);
			set(l, x + (int) Math.signum(Math.cos(a)) * -1, y + h - 2, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
		}
		// entablement circulaire
		for (int dx = -PAVILION - 1; dx <= PAVILION + 1; dx++)
			for (int dz = -PAVILION - 1; dz <= PAVILION + 1; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d >= PAVILION - 0.8 && d <= PAVILION + 1.2) set(l, cx + dx, y + h, cz + dz, Blocks.SMOOTH_QUARTZ);
			}
		// coupole : demi-sphère de verre, nervures de quartz tous les 45°
		int rd = PAVILION + 1;
		for (int dx = -rd; dx <= rd; dx++)
			for (int dz = -rd; dz <= rd; dz++)
				for (int dy = 1; dy <= rd; dy++) {
					double d = Math.sqrt(dx * dx + dz * dz + dy * dy * 1.6);
					if (d > rd + 0.5 || d < rd - 0.6) continue;
					double ang = Math.toDegrees(Math.atan2(dz, dx));
					boolean rib = Math.abs(((ang % 45) + 45) % 45 - 22.5) > 19.5 || dy >= rd - 1;
					set(l, cx + dx, y + h + dy, cz + dz, rib ? Blocks.SMOOTH_QUARTZ.defaultBlockState() : Blocks.GLASS.defaultBlockState());
				}
		// lustre suspendu
		for (int yy = h + 6; yy >= h + 3; yy--) set(l, cx, y + yy, cz, Blocks.IRON_CHAIN);
		set(l, cx, y + h + 2, cz, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
	}

	/** Quatre kiosques en diagonale : Banque, Guide, Halte du voyageur, Autel des éléments. */
	private static void kiosks(ServerLevel l, int cx, int y, int cz) {
		int[][] at = {{1, -1}, {-1, -1}, {-1, 1}, {1, 1}};
		String[] names = {"Banque", "Guide de l'Éveil", "Halte du voyageur", "Autel des éléments"};
		for (int i = 0; i < 4; i++) {
			int kx = cx + at[i][0] * 13, kz = cz + at[i][1] * 13;
			// petit toit sur quatre poteaux
			for (int sx : new int[]{-2, 2})
				for (int sz : new int[]{-2, 2})
					for (int yy = 0; yy < 4; yy++) set(l, kx + sx, y + yy, kz + sz, Blocks.SPRUCE_FENCE);
			for (int dx = -3; dx <= 3; dx++)
				for (int dz = -3; dz <= 3; dz++) {
					set(l, kx + dx, y + 4, kz + dz, Math.abs(dx) == 3 || Math.abs(dz) == 3 ? Blocks.SPRUCE_SLAB : Blocks.SPRUCE_PLANKS);
					if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) set(l, kx + dx, y + 5, kz + dz, Blocks.SPRUCE_SLAB);
				}
			set(l, kx, y + 3, kz, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
			Caves.label(l, kx + 0.5, y + 6.4, kz + 0.5, Component.literal(names[i]).withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD), "rpgmod_sanctuaire");
			switch (i) {
				case 0 -> {
					set(l, kx - 1, y, kz, Blocks.BARREL);
					set(l, kx + 1, y, kz, Blocks.BARREL);
					set(l, kx, y, kz + 1, Blocks.GOLD_BLOCK);
					npc(l, kx + 0.5, y, kz - 0.5, "Banquier", Storage.BANKER_TAG);
				}
				case 1 -> {
					set(l, kx, y, kz + 1, Blocks.LECTERN);
					set(l, kx - 1, y, kz + 1, Blocks.BOOKSHELF);
					set(l, kx + 1, y, kz + 1, Blocks.BOOKSHELF);
					npc(l, kx + 0.5, y, kz - 0.5, "Guide de l'Éveil", GUIDE_TAG);
				}
				case 2 -> {
					set(l, kx - 1, y, kz, Blocks.CRAFTING_TABLE);
					set(l, kx + 1, y, kz, Blocks.FURNACE);
					set(l, kx, y, kz + 1, Blocks.CAMPFIRE);
					set(l, kx, y, kz - 1, Blocks.HAY_BLOCK);
				}
				default -> {
					set(l, kx, y, kz, Blocks.ENCHANTING_TABLE);
					Block[] el = {Blocks.MAGMA_BLOCK, Blocks.PRISMARINE_BRICKS, Blocks.CALCITE, Blocks.PACKED_MUD, Blocks.GOLD_BLOCK, Blocks.QUARTZ_BLOCK, Blocks.OBSIDIAN};
					for (int k = 0; k < el.length; k++) {
						double a = k * Math.PI * 2 / 7;
						set(l, kx + (int) Math.round(Math.cos(a) * 2), y, kz + (int) Math.round(Math.sin(a) * 2), el[k]);
					}
				}
			}
		}
	}

	private static void npc(ServerLevel l, double x, int y, double z, String name, String tag) {
		var v = EntityTypes.VILLAGER.create(l, EntitySpawnReason.STRUCTURE);
		if (v == null) return;
		v.setPos(x, y, z);
		v.setNoAi(true);
		v.setCustomName(Component.literal(name).withStyle(ChatFormatting.GOLD));
		v.setCustomNameVisible(true);
		v.addTag(tag);
		v.addTag(Kingdoms.NPC_TAG);
		v.setPersistenceRequired();
		l.addFreshEntity(v);
	}
}
