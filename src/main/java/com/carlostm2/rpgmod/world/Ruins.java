package com.carlostm2.rpgmod.world;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.item.Economy;
import com.carlostm2.rpgmod.item.Equipment;
import com.carlostm2.rpgmod.item.FreeGear;
import com.carlostm2.rpgmod.item.ItemRarity;
import com.carlostm2.rpgmod.item.Loot;
import com.carlostm2.rpgmod.item.Material;
import com.carlostm2.rpgmod.item.Materials;
import com.carlostm2.rpgmod.item.RpgItems;
import com.carlostm2.rpgmod.item.WeaponKind;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Petits bâtiments du mod, semés dans l'Overworld à la génération des chunks (≈ 1 chunk sur 45) :
 * campements, ruines, tours de guet, sanctuaires et cabanes. Chacun a un coffre de butin au niveau
 * de la zone. Tout tient dans un seul chunk et se construit au tick suivant (jamais pendant la génération).
 */
public final class Ruins {
	public enum Kind { CAMPEMENT, RUINE, TOUR, SANCTUAIRE, CABANE }

	/** Style de blocs selon le biome. */
	record Style(Block wall, Block wall2, Block floor, Block roof, Block log, Block light) {
	}

	private static final Deque<long[]> QUEUE = new ArrayDeque<>();
	/** Sur l'Overworld : coffres de bâtiments pas encore ouverts (pour les quêtes quotidiennes). */
	/** Dans toutes les dimensions : coffres générés par le mod jamais ouverts (ouverture en machine à sous). */
	public static final net.fabricmc.fabric.api.attachment.v1.AttachmentType<java.util.List<Long>> SEALED =
			net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry.create(RpgMod.id("coffres_scelles"), b -> b
					.persistent(com.mojang.serialization.Codec.LONG.listOf())
					.initializer(java.util.ArrayList::new));
	/** Coffres de butin déjà pillés par ce joueur (position ^ dimension). */
	public static final net.fabricmc.fabric.api.attachment.v1.AttachmentType<java.util.List<Long>> LOOTED =
			net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry.create(RpgMod.id("coffres_pilles"),
					b -> b.persistent(com.mojang.serialization.Codec.LONG.listOf()).initializer(java.util.ArrayList::new).copyOnDeath());

	public static final net.fabricmc.fabric.api.attachment.v1.AttachmentType<java.util.List<Long>> CHESTS =
			net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry.create(RpgMod.id("coffres_batiments"), b -> b
					.persistent(com.mojang.serialization.Codec.LONG.listOf())
					.initializer(java.util.ArrayList::new));
	private static final int CHANCE = 120;
	public static int built;

	private Ruins() {
	}

	public static void init() {
		ServerChunkEvents.CHUNK_GENERATE.register((level, chunk) -> {
			if (level.dimension() != Level.OVERWORLD) return;
			ChunkPos cp = chunk.getPos();
			long h = hash(level.getSeed(), cp.x(), cp.z());
			if (Math.floorMod(h, CHANCE) != 0) return;
			QUEUE.add(new long[]{cp.x(), cp.z(), h});
		});
		ServerTickEvents.END_SERVER_TICK.register(Ruins::tick);
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(srv -> {
			QUEUE.clear();
		});
		// Un coffre de butin partagé ne se casse pas en survie (sinon un seul joueur emporterait le butin de tous).
		net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, be) -> {
			if (player.isCreative()) return true;
			var t = (net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) level;
			long k = pos.asLong();
			java.util.List<Long> a = t.getAttached(CHESTS), b = t.getAttached(SEALED);
			boolean loot = (a != null && a.contains(k)) || (b != null && b.contains(k));
			if (loot && player instanceof net.minecraft.server.level.ServerPlayer sp)
				sp.sendOverlayMessage(net.minecraft.network.chat.Component.literal("Coffre de butin : il reste pour les autres joueurs.").withStyle(net.minecraft.ChatFormatting.GRAY));
			return !loot;
		});
		net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide() || !(player instanceof net.minecraft.server.level.ServerPlayer sp) || sp.isSpectator()
					|| !(level instanceof ServerLevel sl)) {
				return net.minecraft.world.InteractionResult.PASS;
			}
			// Mimique : le coffre se réveille au lieu de s'ouvrir.
			if (com.carlostm2.rpgmod.mob.Mimics.isMimic(sl, hit.getBlockPos())) {
				com.carlostm2.rpgmod.mob.Mimics.awaken(sl, hit.getBlockPos(), sp);
				return net.minecraft.world.InteractionResult.SUCCESS;
			}
			// Coffres de butin façon LootR : chaque joueur a son propre butin ; le coffre garde le modèle et reste plein.
			var target = (net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) level;
			long key = hit.getBlockPos().asLong();
			java.util.List<Long> list = target.getAttached(CHESTS), sealed = target.getAttached(SEALED);
			if (!((list != null && list.contains(key)) || (sealed != null && sealed.contains(key)))) return net.minecraft.world.InteractionResult.PASS;
			if (!(level.getBlockEntity(hit.getBlockPos()) instanceof Container c)) return net.minecraft.world.InteractionResult.PASS;
			var pt = (net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) sp;
			java.util.List<Long> mine = pt.getAttachedOrCreate(LOOTED);
			long pk = key ^ ((long) level.dimension().identifier().hashCode() << 1);
			if (mine.contains(pk)) {
				sp.sendOverlayMessage(net.minecraft.network.chat.Component.literal("Tu as déjà pillé ce coffre. Les autres joueurs ont leur propre butin.")
						.withStyle(net.minecraft.ChatFormatting.GRAY));
				return net.minecraft.world.InteractionResult.SUCCESS;
			}
			java.util.List<Long> nm = new java.util.ArrayList<>(mine);
			nm.add(pk);
			pt.setAttached(LOOTED, nm);
			com.carlostm2.rpgmod.title.Titles.count(sp, "coffres", 1);
			List<ItemStack> loot = new ArrayList<>();
			for (int i = 0; i < c.getContainerSize(); i++) {
				ItemStack s = c.getItem(i);
				if (!s.isEmpty()) loot.add(s.copy());
			}
			sl.playSound(null, hit.getBlockPos(), net.minecraft.sounds.SoundEvents.CHEST_OPEN, net.minecraft.sounds.SoundSource.BLOCKS, 1f, 1f);
			if (!loot.isEmpty()) {
				sl.sendParticles(net.minecraft.core.particles.ParticleTypes.WAX_OFF, hit.getBlockPos().getX() + 0.5, hit.getBlockPos().getY() + 1.1,
						hit.getBlockPos().getZ() + 0.5, 20, 0.3, 0.2, 0.3, 0.05);
				com.carlostm2.rpgmod.item.SlotMachine.play(sp, "Coffre", loot);
			}
			return net.minecraft.world.InteractionResult.SUCCESS;
		});
	}

	private static void tick(MinecraftServer server) {
		ServerLevel level = server.overworld();
		for (int n = 0; n < 2 && !QUEUE.isEmpty(); n++) {
			long[] q = QUEUE.poll();
			int cx = (int) q[0], cz = (int) q[1];
			if (!level.hasChunk(cx, cz)) continue;
			try {
				tryBuild(level, cx, cz, RandomSource.create(q[2]));
				DropSweep.zone(level, cx * 16 + 8, cz * 16 + 8, 40);
			} catch (RuntimeException ex) {
				RpgMod.LOGGER.warn("Bâtiment non construit en {} {} : {}", cx, cz, ex.toString());
			}
		}
	}

	static long hash(long seed, int x, int z) {
		long h = seed ^ (x * 0x2545F4914F6CDD1DL) ^ (z * 0x9E3779B97F4A7C15L) ^ 0x5DEECE66DL;
		h ^= h >>> 29;
		h *= 0xBF58476D1CE4E5B9L;
		h ^= h >>> 32;
		return h & Long.MAX_VALUE;
	}

	/** Construit un bâtiment dans ce chunk si le terrain s'y prête (plat, au sec). */
	static boolean tryBuild(ServerLevel level, int cx, int cz, RandomSource r) {
		int x0 = (cx << 4) + 3, z0 = (cz << 4) + 3;
		int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
		for (int dx = 0; dx <= 9; dx += 3) {
			for (int dz = 0; dz <= 9; dz += 3) {
				int y = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x0 + dx, z0 + dz);
				min = Math.min(min, y);
				max = Math.max(max, y);
			}
		}
		if (max - min > 3 || min <= level.getSeaLevel()) return false;
		BlockPos base = new BlockPos(x0, min, z0);
		if (!level.getFluidState(base).isEmpty() || !level.getFluidState(base.above()).isEmpty()) return false;
		Kind kind = Kind.values()[r.nextInt(Kind.values().length)];
		build(level, base, kind, r);
		return true;
	}

	static Style style(ServerLevel level, BlockPos pos) {
		var b = level.getBiome(pos);
		if (b.is(BiomeTags.IS_BADLANDS) || b.is(Biomes.DESERT))
			return new Style(Blocks.SANDSTONE, Blocks.CUT_SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.RED_SANDSTONE_SLAB, Blocks.STRIPPED_ACACIA_LOG, Blocks.LANTERN);
		if (b.is(BiomeTags.IS_JUNGLE) || b.is(Biomes.SWAMP) || b.is(Biomes.MANGROVE_SWAMP))
			return new Style(Blocks.MOSSY_COBBLESTONE, Blocks.MOSSY_STONE_BRICKS, Blocks.MUD_BRICKS, Blocks.JUNGLE_SLAB, Blocks.JUNGLE_LOG, Blocks.LANTERN);
		if (b.value().coldEnoughToSnow(pos, level.getSeaLevel()))
			return new Style(Blocks.COBBLESTONE, Blocks.STONE_BRICKS, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_SLAB, Blocks.SPRUCE_LOG, Blocks.SOUL_LANTERN);
		if (b.is(Biomes.DARK_FOREST) || b.is(Biomes.PALE_GARDEN))
			return new Style(Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_SLAB, Blocks.DARK_OAK_LOG, Blocks.SOUL_LANTERN);
		return new Style(Blocks.COBBLESTONE, Blocks.STONE_BRICKS, Blocks.OAK_PLANKS, Blocks.OAK_SLAB, Blocks.OAK_LOG, Blocks.LANTERN);
	}

	private static void set(ServerLevel l, BlockPos p, BlockState s) {
		l.setBlock(p, s, 2);
	}

	private static void set(ServerLevel l, int x, int y, int z, Block b) {
		l.setBlock(new BlockPos(x, y, z), b.defaultBlockState(), 2);
	}

	/** Remplit le sol sous l'emprise et vide l'air au-dessus. */
	private static void foundation(ServerLevel l, BlockPos base, int w, int d, int h, Block floor) {
		for (int x = 0; x < w; x++) {
			for (int z = 0; z < d; z++) {
				for (int y = -4; y < 0; y++) {
					BlockPos p = base.offset(x, y, z);
					if (l.getBlockState(p).canBeReplaced()) set(l, p, Blocks.DIRT.defaultBlockState());
				}
				set(l, base.offset(x, -1, z), floor.defaultBlockState());
			}
		}
		BuildKit.cut(l, base.getX(), base.getZ(), base.getX() + w - 1, base.getZ() + d - 1, base.getY() - 1, 8);
		BuildKit.skirt(l, base.getX(), base.getZ(), base.getX() + w - 1, base.getZ() + d - 1, base.getY() - 1, 6);
	}

	/** Construit un bâtiment de ce type (public pour les tests). Renvoie la position du coffre. */
	public static BlockPos build(ServerLevel l, BlockPos base, Kind kind, RandomSource r) {
		Style s = style(l, base);
		int bx = base.getX(), by = base.getY(), bz = base.getZ();
		BlockPos chest;
		switch (kind) {
			case CAMPEMENT -> {
				foundation(l, base, 9, 9, 5, Blocks.COARSE_DIRT);
				// Feu de camp au centre, deux tentes en laine, bûches pour s'asseoir.
				set(l, bx + 4, by, bz + 4, Blocks.CAMPFIRE);
				for (int[] t : new int[][]{{1, 1}, {5, 1}}) {
					for (int dz = 0; dz < 3; dz++) {
						set(l, bx + t[0], by, bz + t[1] + dz, Blocks.SPRUCE_PLANKS);
						set(l, bx + t[0] + 2, by, bz + t[1] + dz, Blocks.SPRUCE_PLANKS);
						set(l, bx + t[0], by + 1, bz + t[1] + dz, Blocks.SPRUCE_PLANKS);
						set(l, bx + t[0] + 2, by + 1, bz + t[1] + dz, Blocks.SPRUCE_PLANKS);
						set(l, bx + t[0] + 1, by + 2, bz + t[1] + dz, Blocks.BIRCH_PLANKS);
					}
				}
				set(l, bx + 2, by, bz + 6, s.log());
				set(l, bx + 6, by, bz + 6, s.log());
				set(l, bx + 4, by, bz + 7, Blocks.BARREL);
				chest = new BlockPos(bx + 2, by, bz + 2);
			}
			case RUINE -> {
				foundation(l, base, 9, 9, 6, s.floor());
				for (int x = 0; x < 9; x++) {
					for (int z = 0; z < 9; z++) {
						boolean edge = x == 0 || z == 0 || x == 8 || z == 8;
						if (!edge) {
							if (r.nextFloat() < 0.25f) set(l, bx + x, by - 1, bz + z, s.wall2());
							continue;
						}
						int h = 1 + r.nextInt(4) - ((x + z) % 5 == 0 ? 2 : 0);
						for (int y = 0; y < h; y++) set(l, bx + x, by + y, bz + z, r.nextFloat() < 0.3f ? s.wall2() : s.wall());
					}
				}
				set(l, bx + 4, by, bz + 4, Blocks.CHISELED_STONE_BRICKS);
				set(l, bx + 4, by + 1, bz + 4, s.light());
				for (int k = 0; k < 6; k++) set(l, bx + 1 + r.nextInt(7), by, bz + 1 + r.nextInt(7), Blocks.COBWEB);
				chest = new BlockPos(bx + 6, by, bz + 6);
			}
			case TOUR -> {
				// Tour ronde en ruine : dégradé de pierre usée, sommet effondré par endroits, éboulis au pied,
				// plancher haut avec le trésor, échelle intérieure.
				foundation(l, base, 11, 11, 16, s.wall());
				int cx = bx + 5, cz = bz + 5, R = 3, H = 13;
				Block[] pal = {Blocks.MOSSY_COBBLESTONE, Blocks.COBBLESTONE, Blocks.MOSSY_STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.STONE_BRICKS};
				for (int dx = -R - 1; dx <= R + 1; dx++)
					for (int dz = -R - 1; dz <= R + 1; dz++) {
						if (BuildKit.onRing(dx, dz, R + 1)) {
							set(l, new BlockPos(cx + dx, by, cz + dz), BuildKit.stair(Blocks.COBBLESTONE_STAIRS, BuildKit.out(dx, dz).getOpposite(), false));
							continue;
						}
						if (!BuildKit.onRing(dx, dz, R)) continue;
						// Hauteur de chaque colonne : le haut s'est effondré d'un côté.
						double a = Math.atan2(dz, dx);
						int top = H - (int) Math.round(Math.max(0, Math.cos(a - 0.8)) * 5 + BuildKit.noise(cx + dx, 1, cz + dz) * 2);
						for (int y = 0; y <= top; y++) {
							boolean slit = (y == 4 || y == 5 || y == 9) && (dx == 0 || dz == 0) && !(dz == R && y < 6);
							set(l, new BlockPos(cx + dx, by + y, cz + dz), slit ? Blocks.AIR.defaultBlockState() : BuildKit.grad(pal, cx + dx, y, cz + dz, y / (double) H, 2.0));
						}
						if (top >= H - 1 && (dx + dz) % 2 == 0) set(l, new BlockPos(cx + dx, by + top + 1, cz + dz), Blocks.STONE_BRICK_WALL.defaultBlockState());
					}
				// Porte en arc au sud.
				for (int y = 0; y < 3; y++) set(l, new BlockPos(cx, by + y, cz + R), y == 2 ? BuildKit.stair(Blocks.STONE_BRICK_STAIRS, Direction.NORTH, true) : Blocks.AIR.defaultBlockState());
				// Plancher haut (avec trémie pour l'échelle) et échelle contre le mur nord.
				int fy = by + 9;
				for (int dx = -R + 1; dx <= R - 1; dx++)
					for (int dz = -R + 1; dz <= R - 1; dz++) if (BuildKit.inCircle(dx, dz, R - 1)) set(l, new BlockPos(cx + dx, fy, cz + dz), Blocks.SPRUCE_PLANKS.defaultBlockState());
				for (int y = by; y <= fy; y++) set(l, new BlockPos(cx, y, cz - R + 1), Blocks.LADDER.defaultBlockState()
						.setValue(net.minecraft.world.level.block.LadderBlock.FACING, Direction.SOUTH));
				// Éboulis : blocs et dalles tombés au pied, côté effondré.
				for (int k = 0; k < 26; k++) {
					double a = 0.8 + (r.nextDouble() - 0.5) * 2.2, d = R + 1.5 + r.nextDouble() * 3.5;
					int x = cx + (int) Math.round(Math.cos(a) * d), z = cz + (int) Math.round(Math.sin(a) * d);
					set(l, new BlockPos(x, by, z), r.nextFloat() < 0.4f ? Blocks.COBBLESTONE_SLAB.defaultBlockState() : r.nextFloat() < 0.5f ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState());
				}
				set(l, new BlockPos(cx + 1, fy + 1, cz), Blocks.LANTERN.defaultBlockState());
				chest = new BlockPos(cx - 1, fy + 1, cz + 1);
			}
			case SANCTUAIRE -> {
				// Sanctuaire circulaire : socle à degrés, rosace au sol, colonnade dont certaines colonnes sont brisées,
				// autel central, herbes qui reprennent leurs droits.
				foundation(l, base, 13, 13, 9, Blocks.STONE_BRICKS);
				int cx = bx + 6, cz = bz + 6;
				for (int dx = -6; dx <= 6; dx++)
					for (int dz = -6; dz <= 6; dz++) {
						if (!BuildKit.inCircle(dx, dz, 6)) continue;
						BlockPos p = new BlockPos(cx + dx, by - 1, cz + dz);
						double d = Math.sqrt(dx * dx + dz * dz), a = Math.atan2(dz, dx);
						boolean petal = Math.cos(a * 6) > 0.55 && d > 1.5 && d < 4.5;
						set(l, p, petal ? Blocks.CHISELED_STONE_BRICKS.defaultBlockState() : ((int) d % 2 == 0 ? Blocks.POLISHED_ANDESITE : Blocks.STONE_BRICKS).defaultBlockState());
						if (BuildKit.onRing(dx, dz, 6)) set(l, new BlockPos(cx + dx, by, cz + dz), BuildKit.stair(Blocks.STONE_BRICK_STAIRS, BuildKit.out(dx, dz).getOpposite(), false));
						else if (d > 4.6 && BuildKit.noise(cx + dx, 3, cz + dz) < 0.25) set(l, new BlockPos(cx + dx, by, cz + dz), Blocks.SHORT_GRASS.defaultBlockState());
					}
				for (int k = 0; k < 8; k++) {
					double a = Math.PI * 2 * k / 8;
					int x = cx + (int) Math.round(Math.cos(a) * 4.6), z = cz + (int) Math.round(Math.sin(a) * 4.6);
					int h = k % 3 == 2 ? 1 + r.nextInt(2) : 5;
					set(l, new BlockPos(x, by, z), Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
					for (int y = 1; y < h; y++) set(l, new BlockPos(x, by + y, z), (y == h - 1 && h == 5 ? Blocks.CHISELED_STONE_BRICKS : Blocks.STONE_BRICK_WALL).defaultBlockState());
					if (h == 5) set(l, new BlockPos(x, by + 5, z), Blocks.STONE_BRICK_SLAB.defaultBlockState());
					else set(l, new BlockPos(x + (r.nextBoolean() ? 1 : -1), by, z), Blocks.STONE_BRICK_SLAB.defaultBlockState());
				}
				for (int dx = -1; dx <= 1; dx++) set(l, new BlockPos(cx + dx, by, cz), dx == 0 ? Blocks.LODESTONE.defaultBlockState() : BuildKit.stair(Blocks.STONE_BRICK_STAIRS, dx < 0 ? Direction.EAST : Direction.WEST, false));
				set(l, new BlockPos(cx, by + 1, cz), Blocks.CANDLE.defaultBlockState());
				set(l, new BlockPos(cx - 1, by + 1, cz), Blocks.CANDLE.defaultBlockState());
				set(l, new BlockPos(cx + 1, by + 1, cz), s.light().defaultBlockState());
				chest = new BlockPos(cx, by, cz - 1);
			}
			default -> {
				foundation(l, base, 8, 8, 7, s.floor());
				for (int y = 0; y < 4; y++) {
					for (int x = 0; x < 7; x++) {
						for (int z = 0; z < 7; z++) {
							boolean edge = x == 0 || z == 0 || x == 6 || z == 6;
							boolean corner = (x == 0 || x == 6) && (z == 0 || z == 6);
							if (!edge) continue;
							Block b = corner ? s.log() : (y == 1 && (x == 3 || z == 3)) ? Blocks.GLASS_PANE : s.floor();
							set(l, bx + x, by + y, bz + z, b);
						}
					}
				}
				for (int x = -1; x < 8; x++) for (int z = -1; z < 8; z++) set(l, bx + x, by + 4, bz + z, s.roof());
				set(l, bx + 3, by, bz, Blocks.AIR);
				set(l, bx + 3, by + 1, bz, Blocks.AIR);
				set(l, bx + 5, by, bz + 5, Blocks.CRAFTING_TABLE);
				set(l, bx + 1, by, bz + 5, Blocks.FURNACE);
				set(l, bx + 3, by + 3, bz + 3, s.light());
				chest = new BlockPos(bx + 5, by, bz + 1);
			}
		}
		set(l, chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
		fill(l, chest, MobLevels.zoneLevel(l, chest), r);
		if (l.dimension() == Level.OVERWORLD) {
			var target = (net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) l;
			java.util.List<Long> nl = new java.util.ArrayList<>(target.getAttachedOrCreate(CHESTS));
			nl.add(chest.asLong());
			if (nl.size() > 5000) nl.remove(0);
			target.setAttached(CHESTS, nl);
		}
		built++;
		return chest;
	}

	/** Butin du coffre, au niveau de la zone : pièces, matériaux, potions, parfois de l'équipement. */
	/** Marque un coffre : à la première ouverture, son contenu passe par la machine à sous (et compte pour les titres). */
	public static void markChest(ServerLevel l, BlockPos chest) {
		if (l.dimension() != Level.OVERWORLD) return;
		var target = (net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) l;
		java.util.List<Long> nl = new java.util.ArrayList<>(target.getAttachedOrCreate(CHESTS));
		if (nl.contains(chest.asLong())) return;
		nl.add(chest.asLong());
		if (nl.size() > 5000) nl.remove(0);
		target.setAttached(CHESTS, nl);
	}

	public static void fill(ServerLevel l, BlockPos chest, int level, RandomSource r) {
		BlockEntity be = l.getBlockEntity(chest);
		if (!(be instanceof Container c)) return;
		var sealedTarget = (net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) l;
		java.util.List<Long> sealed = new java.util.ArrayList<>(sealedTarget.getAttachedOrCreate(SEALED));
		if (!sealed.contains(chest.asLong())) sealed.add(chest.asLong());
		if (sealed.size() > 8000) sealed.remove(0);
		sealedTarget.setAttached(SEALED, sealed);
		com.carlostm2.rpgmod.mob.Mimics.maybeMark(l, chest, r);
		level = Math.max(1, Math.min(com.carlostm2.rpgmod.rpg.Progression.MAX_LEVEL, level));
		List<ItemStack> loot = new ArrayList<>();
		loot.addAll(Economy.coins(Math.round((20 + level * level / 2f) * (0.6f + r.nextFloat()))));
		// Matériaux de la tranche de niveau.
		List<Material> mats = new ArrayList<>();
		for (Material m : Material.values()) if (m.level <= level && m.level >= level - 30 && m.rarity.ordinal() <= ItemRarity.EPIQUE.ordinal()) mats.add(m);
		for (int k = 0, n = 2 + r.nextInt(3); k < n && !mats.isEmpty(); k++) {
			Material m = mats.get(r.nextInt(mats.size()));
			loot.add(new ItemStack(Materials.item(m), 1 + (m.rarity == ItemRarity.COMMUN ? r.nextInt(4) : 0)));
		}
		// Potions.
		var pots = com.carlostm2.rpgmod.prof.Recipes.POTIONS;
		if (!pots.isEmpty() && r.nextFloat() < 0.7f) loot.add(new ItemStack(pots.get(r.nextInt(Math.min(pots.size(), 2 + level / 15))), 1 + r.nextInt(2)));
		// Repas (rarement) et, très rarement, un sifflet de monture.
		var meals = com.carlostm2.rpgmod.prof.Recipes.MEALS;
		if (!meals.isEmpty() && r.nextFloat() < 0.25f) loot.add(new ItemStack(meals.get(r.nextInt(Math.min(meals.size(), 1 + level / 12))), 1 + r.nextInt(2)));
		if (r.nextFloat() < 0.02f) {
			ItemStack w = com.carlostm2.rpgmod.mount.Mounts.randomWhistle(level, r);
			if (!w.isEmpty()) loot.add(w);
		}
		// Carte au trésor (6 %) et fiole d'étoile (12 %).
		if (r.nextFloat() < 0.06f) loot.add(new ItemStack(com.carlostm2.rpgmod.item.Treasure.CARTE_AU_TRESOR));
		if (r.nextFloat() < 0.12f) loot.add(new ItemStack(com.carlostm2.rpgmod.item.Treasure.FIOLE_D_ETOILE, 1 + r.nextInt(2)));
		// Équipement : un objet dans 60 % des coffres, deux parfois.
		int gear = r.nextFloat() < 0.6f ? (r.nextFloat() < 0.2f ? 2 : 1) : 0;
		for (int k = 0; k < gear; k++) {
			ItemRarity rarity = Loot.rollRarity(r, level, 25);
			int lv = Math.max(1, Math.min(com.carlostm2.rpgmod.rpg.Progression.MAX_LEVEL, level + r.nextInt(4) - 2));
			float f = r.nextFloat();
			ItemStack st;
			if (f < 0.3f) st = FreeGear.armor(r.nextInt(4), lv, rarity, r);
			else if (f < 0.5f) {
				var jewels = Equipment.allJewels();
				st = Equipment.createJewel(jewels.get(r.nextInt(jewels.size())), lv, rarity, r);
			} else if (f < 0.65f) {
				var set = Loot.randomSet(lv, r, x -> !x.armorPieces().isEmpty());
				var pcs = set.armorPieces();
				st = Equipment.createArmor(set, pcs.get(r.nextInt(pcs.size())), lv, rarity, r);
			} else {
				WeaponKind[] kinds = WeaponKind.values();
				st = RpgItems.create(kinds[r.nextInt(kinds.length)], lv, rarity, r);
			}
			loot.add(st);
		}
		if (r.nextFloat() < 0.08f) {
			ItemStack u = FreeGear.randomUnique(level, r);
			if (!u.isEmpty()) loot.add(u);
		}
		// Rare : une clé de donjon de la zone.
		if (r.nextFloat() < 0.05f) {
			for (var d : com.carlostm2.rpgmod.dungeon.Dungeons.all()) {
				if (!d.story() && Math.abs(d.level() - level) <= 12) {
					loot.add(com.carlostm2.rpgmod.dungeon.Dungeons.keyStack(d.id()));
					break;
				}
			}
		}
		// Rangement à des emplacements dispersés.
		List<Integer> slots = new ArrayList<>();
		for (int i = 0; i < c.getContainerSize(); i++) slots.add(i);
		java.util.Collections.shuffle(slots, new java.util.Random(r.nextLong()));
		for (int i = 0; i < loot.size() && i < slots.size(); i++) c.setItem(slots.get(i), loot.get(i));
		be.setChanged();
	}
}
