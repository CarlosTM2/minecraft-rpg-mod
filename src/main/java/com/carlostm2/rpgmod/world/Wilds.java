package com.carlostm2.rpgmod.world;

import com.carlostm2.rpgmod.RpgMod;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Bâtiments isolés semés dans le monde (hors de la capitale et des royaumes) :
 * <ul>
 * <li>Auberge du voyageur : maison à colombages sur soubassement de pierre, étage en encorbellement, enseigne,
 * aubergiste (la boutique s'ouvre près de lui), paillasses, cheminée, tonneaux, coffre II.</li>
 * <li>Tour de guet : tour carrée de pierre à mâchicoulis, plancher, échelle, brasero au sommet, coffre II.</li>
 * <li>Chapelle des chemins : petite nef de pierre claire à clocher, vitraux sombres, autel aux bougies,
 * fontaine, coffre I.</li>
 * </ul>
 */
public final class Wilds {
	public enum Kind { AUBERGE, TOUR_DE_GUET, CHAPELLE }

	private static final int CHANCE = 230;
	private static final Deque<long[]> QUEUE = new ArrayDeque<>();

	private final ServerLevel l;
	private final int cx, y, cz;
	private final RandomSource r;

	private Wilds(ServerLevel l, int cx, int y, int cz, RandomSource r) {
		this.l = l;
		this.cx = cx;
		this.y = y;
		this.cz = cz;
		this.r = r;
	}

	public static void init() {
		ServerChunkEvents.CHUNK_GENERATE.register((level, chunk) -> {
			if (level.dimension() != Level.OVERWORLD) return;
			var cp = chunk.getPos();
			long h = Ruins.hash(level.getSeed() ^ 0xA0B3E7L, cp.x(), cp.z());
			if (Math.floorMod(h, CHANCE) != 0) return;
			QUEUE.add(new long[]{cp.x(), cp.z(), h, Math.floorMod(h >> 12, Kind.values().length), level.getGameTime()});
		});
		ServerTickEvents.END_SERVER_TICK.register(Wilds::tick);
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(srv -> QUEUE.clear());
	}

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % 20 != 5) return;
		ServerLevel ow = server.overworld();
		int n = QUEUE.size();
		for (int i = 0; i < n && i < 2; i++) {
			long[] q = QUEUE.poll();
			int x = ((int) q[0] << 4) + 8, z = ((int) q[1] << 4) + 8;
			boolean ready = true;
			for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if (!ow.hasChunk((x >> 4) + dx, (z >> 4) + dz)) ready = false;
			if (!ready) {
				if (ow.getGameTime() - q[4] < 20 * 120) QUEUE.add(q);
				continue;
			}
			try {
				tryBuild(ow, x, z, Kind.values()[(int) q[3]], RandomSource.create(q[2]));
			} catch (RuntimeException ex) {
				RpgMod.LOGGER.warn("Bâtiment isolé non construit en {} {} : {}", x, z, ex.toString());
			}
		}
	}

	/** Terrain assez plat, sec, loin de la capitale et des royaumes. */
	public static boolean tryBuild(ServerLevel l, int x, int z, Kind kind, RandomSource r) {
		if (com.carlostm2.rpgmod.dungeon.Rifts.nearTown(l, x, z)) return false;
		for (var k : com.carlostm2.rpgmod.kingdom.Kingdom.values()) {
			BlockPos c = com.carlostm2.rpgmod.kingdom.Kingdoms.capital(l, k);
			if (c != null && c.distSqr(new BlockPos(x, c.getY(), z)) < 150 * 150) return false;
		}
		int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
		for (int dx = -6; dx <= 6; dx += 6)
			for (int dz = -6; dz <= 6; dz += 6) {
				int h = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + dx, z + dz);
				min = Math.min(min, h);
				max = Math.max(max, h);
				var top = l.getBlockState(new BlockPos(x + dx, h - 1, z + dz));
				if (top.is(Blocks.WATER) || top.is(Blocks.LAVA) || top.is(Blocks.ICE)) return false;
			}
		if (max - min > 5) return false;
		int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		build(l, x, y, z, kind, r);
		RpgMod.LOGGER.info("Bâtiment isolé : {} en {} {} {}", kind, x, y, z);
		return true;
	}

	public static void build(ServerLevel l, int x, int y, int z, Kind kind, RandomSource r) {
		Wilds w = new Wilds(l, x, y, z, r);
		w.clear(9);
		switch (kind) {
			case AUBERGE -> w.inn();
			case TOUR_DE_GUET -> w.watchtower();
			case CHAPELLE -> w.chapel();
		}
	}

	// ------------------------------------------------------------------ outils

	private void set(int x, int yy, int z, BlockState st) {
		l.setBlock(new BlockPos(cx + x, y + yy, cz + z), st, 2);
	}

	private void set(int x, int yy, int z, Block b) {
		set(x, yy, z, b.defaultBlockState());
	}

	private BlockState stair(Block b, Direction facing, boolean top) {
		return Interiors.prop(Interiors.prop(b.defaultBlockState(), "facing", facing.getSerializedName()), "half", top ? "top" : "bottom");
	}

	private BlockState axis(Block b, String a) {
		return Interiors.prop(b.defaultBlockState(), "axis", a);
	}

	private void chest(int x, int yy, int z, int tier, Direction f) {
		Caves.lootChest(l, new BlockPos(cx + x, y + yy, cz + z), tier, f, r);
	}

	private void label(double x, double yy, double z, String text, ChatFormatting c) {
		Caves.label(l, cx + x + 0.5, y + yy, cz + z + 0.5, Component.literal(text).withStyle(c, ChatFormatting.BOLD), "rpgmod_isole");
	}

	/** Dégage et aplanit un carré, avec talus. */
	private void clear(int R) {
		for (int dx = -R; dx <= R; dx++)
			for (int dz = -R; dz <= R; dz++) {
				for (int yy = 0; yy <= 24; yy++) {
					BlockPos p = new BlockPos(cx + dx, y + yy, cz + dz);
					if (!l.getBlockState(p).isAir()) l.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
				}
				for (int yy = -5; yy < 0; yy++) {
					var cur = l.getBlockState(new BlockPos(cx + dx, y + yy, cz + dz));
					if (cur.isAir() || cur.canBeReplaced()) set(dx, yy, dz, yy == -1 ? Blocks.GRASS_BLOCK : Blocks.DIRT);
				}
			}
		BuildKit.skirt(l, cx - R, cz - R, cx + R, cz + R, y - 1, 4);
	}

	private void villager(int x, int z, net.minecraft.resources.ResourceKey<net.minecraft.world.entity.npc.villager.VillagerProfession> prof, String name, float yaw) {
		var v = net.minecraft.world.entity.EntityTypes.VILLAGER.create(l, net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
		if (v == null) return;
		v.setPos(cx + x + 0.5, y, cz + z + 0.5);
		v.setVillagerData(v.getVillagerData().withProfession(l.registryAccess(), prof));
		v.setNoAi(true);
		v.setPersistenceRequired();
		v.setYRot(yaw);
		v.setYHeadRot(yaw);
		v.setYBodyRot(yaw);
		v.setCustomName(Component.literal(name).withStyle(ChatFormatting.YELLOW));
		v.setCustomNameVisible(true);
		l.addFreshEntity(v);
	}

	// ------------------------------------------------------------------ auberge

	private void inn() {
		int W = 5, D = 4; // demi-largeur (x), demi-profondeur (z)
		// cour pavée devant, chemin
		for (int dx = -W - 2; dx <= W + 2; dx++)
			for (int dz = D + 1; dz <= D + 4; dz++) set(dx, -1, dz, BuildKit.noise(cx + dx, y, cz + dz) < 0.4 ? Blocks.COARSE_DIRT : Blocks.DIRT_PATH);
		// rez-de-chaussée : soubassement de pierre, fenêtres
		for (int dx = -W; dx <= W; dx++)
			for (int dz = -D; dz <= D; dz++) {
				set(dx, -1, dz, Blocks.SPRUCE_PLANKS);
				boolean wall = Math.abs(dx) == W || Math.abs(dz) == D;
				for (int yy = 0; yy <= 3; yy++) {
					if (!wall) {
						set(dx, yy, dz, Blocks.AIR);
						continue;
					}
					boolean corner = Math.abs(dx) == W && Math.abs(dz) == D;
					boolean door = dz == D && dx == 0 && yy <= 1;
					boolean win = yy == 1 && !corner && (Math.abs(dx) == 3 && Math.abs(dz) == D || Math.abs(dz) == 2 && Math.abs(dx) == W);
					set(dx, yy, dz, door ? Blocks.AIR.defaultBlockState() : corner ? axis(Blocks.STRIPPED_SPRUCE_LOG, "y")
							: win ? Blocks.GLASS_PANE.defaultBlockState() : (yy == 0 ? Blocks.COBBLESTONE : yy == 3 ? Blocks.STRIPPED_SPRUCE_WOOD : Blocks.STONE_BRICKS).defaultBlockState());
				}
			}
		set(0, 0, D, Interiors.prop(Interiors.prop(Blocks.SPRUCE_DOOR.defaultBlockState(), "facing", "north"), "half", "lower"));
		set(0, 1, D, Interiors.prop(Interiors.prop(Blocks.SPRUCE_DOOR.defaultBlockState(), "facing", "north"), "half", "upper"));
		// plancher de l'étage en encorbellement (1 bloc de débord), solives apparentes
		for (int dx = -W - 1; dx <= W + 1; dx++)
			for (int dz = -D - 1; dz <= D + 1; dz++) {
				set(dx, 4, dz, Blocks.SPRUCE_PLANKS);
				if (Math.abs(dx) == W + 1 || Math.abs(dz) == D + 1) set(dx, 3, dz, stair(Blocks.SPRUCE_STAIRS, BuildKit.out(dx, dz).getOpposite(), true));
			}
		// étage : colombages (enduit clair entre poteaux sombres)
		for (int dx = -W - 1; dx <= W + 1; dx++)
			for (int dz = -D - 1; dz <= D + 1; dz++) {
				boolean wall = Math.abs(dx) == W + 1 || Math.abs(dz) == D + 1;
				for (int yy = 5; yy <= 7; yy++) {
					if (!wall) {
						set(dx, yy, dz, Blocks.AIR);
						continue;
					}
					boolean post = (Math.abs(dx) == W + 1 && (dz + 100) % 3 == 0) || (Math.abs(dz) == D + 1 && (dx + 100) % 3 == 0)
							|| Math.abs(dx) == W + 1 && Math.abs(dz) == D + 1;
					boolean win = yy == 6 && !post;
					set(dx, yy, dz, post ? axis(Blocks.DARK_OAK_LOG, "y") : yy == 7 ? axis(Blocks.DARK_OAK_LOG, Math.abs(dx) == W + 1 ? "z" : "x")
							: win && (dx + dz) % 2 == 0 ? Blocks.GLASS_PANE.defaultBlockState() : Blocks.CALCITE.defaultBlockState());
				}
			}
		// toit à deux pans (faîtage est-ouest), débord, pignons
		int RW = D + 3;
		for (int k = 0; k <= RW; k++)
			for (int dx = -W - 2; dx <= W + 2; dx++) {
				int yy = 8 + k;
				if (k == RW) {
					set(dx, yy, 0, Interiors.prop(Blocks.DARK_OAK_SLAB.defaultBlockState(), "type", "bottom"));
					continue;
				}
				set(dx, yy, -RW + k, stair(Blocks.DARK_OAK_STAIRS, Direction.SOUTH, false));
				set(dx, yy, RW - k, stair(Blocks.DARK_OAK_STAIRS, Direction.NORTH, false));
				if (Math.abs(dx) == W + 1) for (int z = -RW + k + 1; z < RW - k; z++) set(dx, yy, z, Blocks.CALCITE);
			}
		// cheminée de pierre côté ouest
		for (int yy = 0; yy <= 14; yy++) set(-W, yy, -2, yy < 4 ? Blocks.COBBLESTONE : Blocks.STONE_BRICKS);
		set(-W, 15, -2, Blocks.CAMPFIRE);
		set(-W + 1, 0, -2, Blocks.CAMPFIRE);
		// intérieur : comptoir, tables, tonneaux ; à l'étage, lits
		for (int dx = 1; dx <= 3; dx++) set(dx, 0, -2, Interiors.prop(Blocks.SPRUCE_SLAB.defaultBlockState(), "type", "top"));
		set(4, 0, -3, Blocks.BARREL);
		set(4, 1, -3, Blocks.BARREL);
		set(4, 0, -1, Blocks.BARREL);
		set(-2, 0, 2, Blocks.SPRUCE_FENCE);
		set(-2, 1, 2, Interiors.prop(Blocks.SPRUCE_PRESSURE_PLATE.defaultBlockState(), "powered", "false"));
		set(-3, 0, 2, stair(Blocks.SPRUCE_STAIRS, Direction.EAST, false));
		set(-1, 0, 2, stair(Blocks.SPRUCE_STAIRS, Direction.WEST, false));
		set(0, 3, 0, Blocks.IRON_CHAIN);
		set(0, 2, 0, Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
		// échelle vers l'étage
		for (int yy = 0; yy <= 4; yy++) set(W - 1, yy, D - 1, Interiors.prop(Blocks.LADDER.defaultBlockState(), "facing", "west"));
		// paillasses (botte de foin + dalle d'oreiller)
		for (int dx = -3; dx <= 1; dx += 2) {
			set(dx, 5, -D + 1, Blocks.HAY_BLOCK);
			set(dx, 5, -D, Interiors.prop(Blocks.SPRUCE_SLAB.defaultBlockState(), "type", "bottom"));
		}
		set(3, 5, -D, Blocks.LANTERN);
		chest(3, 5, 2, 2, Direction.WEST);
		// enseigne : potence et lanterne au-dessus de la porte
		set(2, 3, D + 1, Blocks.SPRUCE_FENCE);
		set(2, 2, D + 1, Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
		label(0, 4.6, D + 2, "Auberge du Voyageur", ChatFormatting.GOLD);
		villager(2, -1, net.minecraft.world.entity.npc.villager.VillagerProfession.BUTCHER, "Aubergiste", 0f);
		// abreuvoir et charrette
		set(-W - 1, 0, D + 3, Blocks.WATER_CAULDRON);
		set(W + 1, 0, D + 3, Blocks.HAY_BLOCK);
		set(W + 1, 1, D + 3, Blocks.HAY_BLOCK);
	}

	// ------------------------------------------------------------------ tour de guet

	private void watchtower() {
		int R = 3, H = 14;
		for (int dx = -R; dx <= R; dx++)
			for (int dz = -R; dz <= R; dz++) {
				boolean wall = Math.abs(dx) == R || Math.abs(dz) == R;
				boolean corner = Math.abs(dx) == R && Math.abs(dz) == R;
				for (int yy = -1; yy < H; yy++) {
					if (yy == -1) {
						set(dx, yy, dz, Blocks.COBBLESTONE);
						continue;
					}
					if (!wall) {
						set(dx, yy, dz, yy % 5 == 4 && !(dx == 0 && dz == -R + 1) ? Blocks.SPRUCE_PLANKS.defaultBlockState() : Blocks.AIR.defaultBlockState());
						continue;
					}
					boolean door = dz == R && dx == 0 && yy <= 1;
					boolean slit = !corner && (dx == 0 || dz == 0) && yy % 5 == 2 && yy > 2;
					double n = BuildKit.noise(cx + dx, y + yy, cz + dz);
					set(dx, yy, dz, door || slit ? Blocks.AIR.defaultBlockState()
							: (corner ? Blocks.STONE_BRICKS : yy < 2 && n < 0.4 ? Blocks.MOSSY_STONE_BRICKS : n < 0.15 ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS).defaultBlockState());
				}
			}
		for (int yy = 0; yy < H; yy++) set(0, yy, -R + 1, Interiors.prop(Blocks.LADDER.defaultBlockState(), "facing", "south"));
		// mâchicoulis et créneaux
		for (int dx = -R - 1; dx <= R + 1; dx++)
			for (int dz = -R - 1; dz <= R + 1; dz++) {
				boolean ring = Math.abs(dx) == R + 1 || Math.abs(dz) == R + 1;
				if (Math.abs(dx) <= R && Math.abs(dz) <= R) set(dx, H, dz, dx == 0 && dz == -R + 1 ? Blocks.AIR : Blocks.SPRUCE_PLANKS);
				if (ring) {
					set(dx, H - 1, dz, stair(Blocks.STONE_BRICK_STAIRS, BuildKit.out(dx, dz).getOpposite(), true));
					set(dx, H, dz, Blocks.STONE_BRICKS);
					if ((dx + dz) % 2 == 0) set(dx, H + 1, dz, Blocks.STONE_BRICK_WALL);
				}
			}
		set(1, H + 1, 1, Blocks.CAMPFIRE);
		chest(-1, H + 1, 1, 2, Direction.EAST);
		set(1, 0, 1, Blocks.BARREL);
		set(-2, 0, -2, Blocks.HAY_BLOCK);
		label(0, 3.6, R + 1, "Tour de guet", ChatFormatting.GRAY);
	}

	// ------------------------------------------------------------------ chapelle

	private void chapel() {
		int W = 3, L = 6;
		for (int dx = -W; dx <= W; dx++)
			for (int dz = -L; dz <= L; dz++) {
				set(dx, -1, dz, (dx + dz) % 2 == 0 ? Blocks.POLISHED_ANDESITE : Blocks.SMOOTH_STONE);
				boolean wall = Math.abs(dx) == W || Math.abs(dz) == L;
				for (int yy = 0; yy <= 4; yy++) {
					if (!wall) {
						set(dx, yy, dz, Blocks.AIR);
						continue;
					}
					boolean door = dz == L && Math.abs(dx) <= 0 && yy <= 2;
					boolean win = Math.abs(dx) == W && yy >= 1 && yy <= 3 && (dz == -3 || dz == 0 || dz == 3);
					boolean rose = dz == -L && dx == 0 && yy >= 2 && yy <= 3;
					set(dx, yy, dz, door ? Blocks.AIR.defaultBlockState() : win || rose ? Blocks.TINTED_GLASS.defaultBlockState()
							: (Math.abs(dx) == W && Math.abs(dz) == L ? Blocks.CHISELED_STONE_BRICKS : Blocks.CALCITE).defaultBlockState());
				}
			}
		// toit à deux pans (faîtage nord-sud) en ardoise
		for (int k = 0; k <= W + 1; k++)
			for (int dz = -L - 1; dz <= L + 1; dz++) {
				int yy = 5 + k;
				if (k == W + 1) {
					set(0, yy, dz, Interiors.prop(Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState(), "type", "bottom"));
					continue;
				}
				set(-W - 1 + k, yy, dz, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.EAST, false));
				set(W + 1 - k, yy, dz, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.WEST, false));
				if (Math.abs(dz) == L) for (int x = -W + k; x <= W - k; x++) set(x, yy, dz, Blocks.CALCITE);
			}
		// clocher sur le pignon d'entrée
		for (int yy = 5; yy <= 11; yy++)
			for (int dx = -1; dx <= 1; dx++)
				for (int dz = L - 1; dz <= L + 1; dz++) {
					boolean open = yy >= 8 && yy <= 9 && (dx == 0 || dz == L);
					set(dx, yy, dz, open ? Blocks.AIR : Blocks.STONE_BRICKS);
				}
		set(0, 9, L, Interiors.prop(Interiors.prop(Blocks.BELL.defaultBlockState(), "attachment", "ceiling"), "facing", "north"));
		set(0, 12, L, Blocks.STONE_BRICK_WALL);
		set(0, 13, L, Blocks.END_ROD);
		// autel et bougies, bancs
		set(0, 0, -L + 1, Blocks.CHISELED_QUARTZ_BLOCK);
		BlockState candles = Interiors.prop(Interiors.prop(Blocks.CANDLE.defaultBlockState(), "candles", "4"), "lit", "true");
		set(0, 1, -L + 1, candles);
		set(-1, 0, -L + 1, Blocks.QUARTZ_STAIRS.defaultBlockState());
		set(1, 0, -L + 1, Blocks.QUARTZ_STAIRS.defaultBlockState());
		for (int dz = -2; dz <= 3; dz += 2)
			for (int dx : new int[]{-2, -1, 1, 2}) set(dx, 0, dz, stair(Blocks.SPRUCE_STAIRS, Direction.SOUTH, false));
		set(-2, 0, -L + 1, Blocks.LECTERN);
		chest(2, 0, -L + 1, 1, Direction.WEST);
		set(0, 4, 0, Blocks.IRON_CHAIN);
		set(0, 3, 0, Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
		// fontaine devant : bassin d'eau
		for (int dx = -1; dx <= 1; dx++)
			for (int dz = L + 3; dz <= L + 5; dz++) {
				boolean rim = Math.abs(dx) == 1 || dz != L + 4;
				set(dx, -1, dz, Blocks.STONE_BRICKS);
				set(dx, 0, dz, rim ? Blocks.STONE_BRICK_SLAB : Blocks.WATER);
			}
		set(0, 0, L + 4, Blocks.WATER);
		label(0, 3.8, L + 2, "Chapelle des chemins", ChatFormatting.AQUA);
	}
}
