package com.carlostm2.rpgmod.world;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.item.Economy;
import com.carlostm2.rpgmod.kingdom.Kingdom;
import com.carlostm2.rpgmod.kingdom.Kingdoms;
import com.carlostm2.rpgmod.mob.Champions;
import com.carlostm2.rpgmod.mob.Monsters;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Sites gardés : <b>forts de brigands</b> (palissade, tours de guet, tente du chef, prisonnier en cage) et
 * <b>cryptes</b> (mausolée en surface, escalier, salle des tombeaux et chambre du seigneur). Leurs gardiens
 * apparaissent quand un joueur approche ; quand tous sont tombés, le site est nettoyé et récompensé.
 */
public final class Sites {
	public enum Kind { FORT, CRYPTE, CAMP, GROTTE }

	/** Site enregistré : "type;x;y;z;état" (état 0 = construit, 1 = gardé, 2 = nettoyé). */
	public static final AttachmentType<List<String>> SITES = AttachmentRegistry.create(RpgMod.id("sites"), b -> b
			.persistent(com.mojang.serialization.Codec.STRING.listOf())
			.initializer(ArrayList::new));
	public static final String TAG = "rpgmod_site";
	private static final Deque<long[]> QUEUE = new ArrayDeque<>();
	private static final int FORT_CHANCE = 340, CRYPT_CHANCE = 300, CAMP_CHANCE = 380, CAVE_CHANCE = 300;
	private static final int FLAGS = 2;

	private Sites() {
	}

	public static void init() {
		ServerChunkEvents.CHUNK_GENERATE.register((level, chunk) -> {
			if (level.dimension() != Level.OVERWORLD) return;
			ChunkPos cp = chunk.getPos();
			long h = Ruins.hash(level.getSeed() ^ 0x51735L, cp.x(), cp.z());
			int kind = Math.floorMod(h, FORT_CHANCE) == 0 ? 0 : Math.floorMod(h >> 8, CRYPT_CHANCE) == 0 ? 1 : Math.floorMod(h >> 20, CAMP_CHANCE) == 0 ? 2 : Math.floorMod(h >> 34, CAVE_CHANCE) == 0 ? 3 : -1;
			if (kind >= 0) QUEUE.add(new long[]{cp.x(), cp.z(), h, kind, level.getGameTime()});
		});
		ServerTickEvents.END_SERVER_TICK.register(Sites::tick);
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(srv -> {
			QUEUE.clear();
		});
	}

	private static List<String> list(ServerLevel ow) {
		return ((AttachmentTarget) ow).getAttachedOrCreate(SITES);
	}

	private static void save(ServerLevel ow, List<String> l) {
		((AttachmentTarget) ow).setAttached(SITES, new ArrayList<>(l));
	}

	private static void tick(MinecraftServer server) {
		ServerLevel ow = server.overworld();
		// Construction différée : il faut les chunks voisins (un fort déborde sur plusieurs chunks).
		if (server.getTickCount() % 20 == 0) {
			int n = QUEUE.size();
			for (int i = 0; i < n && i < 4; i++) {
				long[] q = QUEUE.poll();
				int cx = ((int) q[0] << 4) + 8, cz = ((int) q[1] << 4) + 8;
				boolean ready = true;
				for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if (!ow.hasChunk((cx >> 4) + dx, (cz >> 4) + dz)) ready = false;
				if (!ready) {
					if (ow.getGameTime() - q[4] < 20 * 120) QUEUE.add(q);
					continue;
				}
				try {
					tryBuild(ow, new BlockPos(cx, 0, cz), Kind.values()[(int) q[3]], RandomSource.create(q[2]));
				} catch (RuntimeException ex) {
					RpgMod.LOGGER.warn("Site non construit en {} {} : {}", cx, cz, ex.toString());
				}
			}
		}
		if (server.getTickCount() % 40 != 0) return;
		List<String> sites = list(ow);
		boolean changed = false;
		List<String> out = new ArrayList<>(sites);
		for (int i = 0; i < out.size(); i++) {
			String[] f = out.get(i).split(";");
			if (f.length < 5) continue;
			Kind kind = Kind.valueOf(f[0]);
			BlockPos pos = new BlockPos(Integer.parseInt(f[1]), Integer.parseInt(f[2]), Integer.parseInt(f[3]));
			int state = Integer.parseInt(f[4]);
			if (state == 2) continue;
			List<ServerPlayer> near = new ArrayList<>();
			for (ServerPlayer p : ow.players()) if (!p.isSpectator() && p.blockPosition().distSqr(pos) < 40 * 40) near.add(p);
			if (near.isEmpty()) continue;
			String tag = TAG + "_" + pos.asLong();
			if (state == 0) {
				spawnGuards(ow, kind, pos, tag);
				out.set(i, kind + ";" + f[1] + ";" + f[2] + ";" + f[3] + ";1");
				changed = true;
				if (kind == Kind.GROTTE) {
					for (ServerPlayer p : near)
						com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("⛏ " + Caves.name(pos) + " : des bruits de pas montent des galeries. Trois coffres de butin attendent au fond.").withStyle(ChatFormatting.GOLD));
				} else
				for (ServerPlayer p : near) com.carlostm2.rpgmod.net.Ui.say(p, Component.literal(kind == Kind.FORT
						? "⚔ Un fort de brigands ! Le chef et ses hommes t'ont repéré." : kind == Kind.CAMP
						? "⚔ Des tambours résonnent : le Roi ogre et sa bande sortent du camp !" : "☠ L'air de la crypte se glace : ses gardiens se réveillent.")
						.withStyle(ChatFormatting.RED));
			} else {
				int alive = ow.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(pos).inflate(48, 40, 48),
						m -> m.entityTags().contains(tag) && m.isAlive()).size();
				if (kind == Kind.GROTTE) Caves.progress(ow, pos, alive);
				if (alive == 0) {
					out.set(i, kind + ";" + f[1] + ";" + f[2] + ";" + f[3] + ";2");
					changed = true;
					cleared(ow, kind, pos, near);
				}
			}
		}
		if (changed) save(ow, out);
	}

	/** Récompense quand tous les gardiens du site sont tombés. */
	private static void cleared(ServerLevel ow, Kind kind, BlockPos pos, List<ServerPlayer> near) {
		int lvl = MobLevels.zoneLevel(ow, pos);
		Kingdom k = Kingdoms.at(ow, pos);
		for (ServerPlayer p : near) {
			int coins = 150 + lvl * lvl * 4;
			Economy.give(p, coins);
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal((kind == Kind.FORT ? "✔ Fort des brigands nettoyé ! " : kind == Kind.CAMP ? "✔ Camp d'ogres détruit ! " : kind == Kind.GROTTE ? "✔ Grotte explorée ! " : "✔ Crypte purifiée ! ")
					+ "+" + Economy.format(coins))
					.withStyle(ChatFormatting.GOLD));
			if (k != null) Kingdoms.addRep(p, k, 60);
			com.carlostm2.rpgmod.title.Titles.count(p, kind == Kind.FORT ? "forts" : kind == Kind.CAMP ? "camps" : kind == Kind.GROTTE ? "grottes" : "cryptes", 1);
		}
		ow.playSound(null, pos, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.5f, 1f);
		// Le prisonnier du fort remercie et s'en va.
		for (var v : ow.getEntitiesOfClass(net.minecraft.world.entity.npc.villager.Villager.class, new net.minecraft.world.phys.AABB(pos).inflate(16),
				v -> v.entityTags().contains("rpgmod_prisonnier"))) {
			for (ServerPlayer p : near) {
				com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("[Prisonnier] Merci, Éveillé ! Prends ça, c'est tout ce qu'ils ne m'ont pas volé.").withStyle(ChatFormatting.GREEN));
				int bonus = 100 + lvl * lvl * 2;
				Economy.give(p, bonus);
				if (k != null) Kingdoms.addRep(p, k, 40);
			}
			ow.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, v.getX(), v.getY() + 1, v.getZ(), 15, 0.4, 0.6, 0.4, 0);
			v.discard();
		}
	}

	// ------------------------------------------------------------------ construction

	static boolean tryBuild(ServerLevel l, BlockPos c, Kind kind, RandomSource r) {
		int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
		for (int dx = -10; dx <= 10; dx += 5) for (int dz = -10; dz <= 10; dz += 5) {
			int y = l.getHeight(Heightmap.Types.OCEAN_FLOOR, c.getX() + dx, c.getZ() + dz);
			min = Math.min(min, y);
			max = Math.max(max, y);
		}
		if (max - min > 6 || min <= l.getSeaLevel()) return false;
		if (!l.getFluidState(new BlockPos(c.getX(), min, c.getZ())).isEmpty()) return false;
		// Loin des capitales.
		for (Kingdom k : Kingdom.values()) {
			BlockPos cap = Kingdoms.capital(l, k);
			if (cap != null && cap.atY(0).distSqr(c.atY(0)) < 160L * 160L) return false;
		}
		BlockPos base = new BlockPos(c.getX(), (min + max) / 2, c.getZ());
		build(l, base, kind, r);
		return true;
	}

	/** Construit un site (public pour les tests). */
	public static void build(ServerLevel l, BlockPos base, Kind kind, RandomSource r) {
		if (kind == Kind.FORT) fort(l, base, r);
		else if (kind == Kind.CAMP) camp(l, base, r);
		else if (kind == Kind.GROTTE) Caves.build(l, base, r);
		else crypt(l, base, r);
		List<String> sites = new ArrayList<>(list(l));
		sites.add(kind + ";" + base.getX() + ";" + base.getY() + ";" + base.getZ() + ";0");
		if (sites.size() > 2000) sites.remove(0);
		save(l, sites);
	}

	private static void set(ServerLevel l, BlockPos b, int x, int y, int z, BlockState s) {
		l.setBlock(b.offset(x, y, z), s, FLAGS);
	}

	private static void set(ServerLevel l, BlockPos b, int x, int y, int z, Block s) {
		set(l, b, x, y, z, s.defaultBlockState());
	}

	private static void flatten(ServerLevel l, BlockPos b, int half, int above, Block top) {
		for (int x = -half; x <= half; x++) for (int z = -half; z <= half; z++) {
			for (int y = -6; y < -1; y++) if (l.getBlockState(b.offset(x, y, z)).canBeReplaced()) set(l, b, x, y, z, Blocks.DIRT);
			set(l, b, x, -1, z, top);
		}
		BuildKit.cut(l, b.getX() - half, b.getZ() - half, b.getX() + half, b.getZ() + half, b.getY() - 1, 10);
		BuildKit.skirt(l, b.getX() - half, b.getZ() - half, b.getX() + half, b.getZ() + half, b.getY() - 1, 7);
	}

	private static void chest(ServerLevel l, BlockPos b, int x, int y, int z, Direction facing, int level, RandomSource r) {
		set(l, b, x, y, z, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing));
		Ruins.fill(l, b.offset(x, y, z), level, r);
	}

	/** Camp d'ogres : palissade de pieux, huttes de peaux, os entassés, grand feu, trône d'os du Roi ogre et son trésor. */
	private static void camp(ServerLevel l, BlockPos b, RandomSource r) {
		int H = 11;
		flatten(l, b, H + 2, 10, Blocks.COARSE_DIRT);
		for (int x = -H + 1; x < H; x++) for (int z = -H + 1; z < H; z++) {
			float f = r.nextFloat();
			if (f < 0.25f) set(l, b, x, -1, z, Blocks.MUD);
			else if (f < 0.4f) set(l, b, x, -1, z, Blocks.PACKED_MUD);
		}
		// Palissade de pieux de hauteurs inégales, entrée au sud.
		for (int t = -H; t <= H; t++) {
			for (int[] p : new int[][]{{t, -H}, {t, H}, {-H, t}, {H, t}}) {
				if (p[1] == H && Math.abs(p[0]) <= 1) continue;
				int hgt = 3 + r.nextInt(3);
				for (int y = 0; y < hgt; y++) set(l, b, p[0], y, p[1], Blocks.STRIPPED_DARK_OAK_LOG);
				set(l, b, p[0], hgt, p[1], Blocks.POINTED_DRIPSTONE);
			}
		}
		// Crânes sur la porte.
		set(l, b, -2, 4, H, Blocks.SKELETON_SKULL);
		set(l, b, 2, 4, H, Blocks.SKELETON_SKULL);
		// Huttes rondes en peaux (laine indisponible : terre cuite brune et planches de chêne noir).
		for (int[] c : new int[][]{{-6, -5}, {6, -5}, {-6, 5}, {6, 5}}) {
			for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
				int d = Math.abs(dx) + Math.abs(dz);
				if (d > 3) continue;
				boolean door = dz == (c[1] < 0 ? 2 : -2) && dx == 0;
				for (int y = 0; y < 3; y++) {
					boolean wall = d == 3 || (Math.abs(dx) == 2 && Math.abs(dz) == 1) || (Math.abs(dz) == 2 && Math.abs(dx) == 1) || Math.abs(dx) == 2 && dz == 0 || Math.abs(dz) == 2 && dx == 0;
					if (wall && !(door && y < 2)) set(l, b, c[0] + dx, y, c[1] + dz, y == 2 ? Blocks.DARK_OAK_PLANKS : Blocks.MUD_BRICKS);
				}
				if (d <= 2) set(l, b, c[0] + dx, 3, c[1] + dz, d <= 1 ? Blocks.DARK_OAK_SLAB : Blocks.MUD_BRICKS);
			}
			set(l, b, c[0], 4, c[1], Blocks.DARK_OAK_FENCE);
			set(l, b, c[0], 0, c[1], Blocks.HAY_BLOCK);
		}
		// Grand feu au centre, entouré de pierres.
		set(l, b, 0, 0, 0, Blocks.CAMPFIRE);
		for (int[] p : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}}) set(l, b, p[0], 0, p[1], Blocks.COBBLESTONE_SLAB);
		// Tas d'os.
		for (int i = 0; i < 6; i++) {
			int x = r.nextInt(2 * H - 4) - H + 2, z = r.nextInt(2 * H - 4) - H + 2;
			if (Math.abs(x) < 3 && Math.abs(z) < 3) continue;
			set(l, b, x, 0, z, Blocks.BONE_BLOCK);
			if (r.nextBoolean()) set(l, b, x, 1, z, Blocks.SKELETON_SKULL);
		}
		// Trône d'os du Roi ogre, au nord, et son trésor derrière.
		for (int dx = -2; dx <= 2; dx++) {
			set(l, b, dx, 0, -H + 2, Blocks.BONE_BLOCK);
			set(l, b, dx, 1, -H + 2, Math.abs(dx) == 2 ? Blocks.BONE_BLOCK : Blocks.AIR);
		}
		set(l, b, 0, 1, -H + 3, Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.FACING, Direction.NORTH));
		set(l, b, -2, 2, -H + 2, Blocks.SKELETON_SKULL);
		set(l, b, 2, 2, -H + 2, Blocks.SKELETON_SKULL);
		chest(l, b, -1, 0, -H + 1, Direction.SOUTH, MobLevels.zoneLevel(l, b) + 3, r);
		chest(l, b, 1, 0, -H + 1, Direction.SOUTH, MobLevels.zoneLevel(l, b) + 3, r);
	}

	/** Fort : palissade de rondins pointus, 4 tours de guet, tente du chef, feu de camp, cage du prisonnier. */
	private static void fort(ServerLevel l, BlockPos b, RandomSource r) {
		int H = 10;
		flatten(l, b, H + 2, 12, Blocks.COARSE_DIRT);
		for (int x = -H + 1; x < H; x++) for (int z = -H + 1; z < H; z++) if (r.nextFloat() < 0.35f) set(l, b, x, -1, z, Blocks.DIRT_PATH);
		BlockState log = Blocks.SPRUCE_LOG.defaultBlockState();
		for (int t = -H; t <= H; t++) {
			for (int[] p : new int[][]{{t, -H}, {t, H}, {-H, t}, {H, t}}) {
				boolean gate = p[1] == H && Math.abs(t) <= 1;
				if (gate) continue;
				// Pieux de hauteurs irrégulières, pointe en barrière un sur deux (palissade taillée à la main).
				int h = 4 + (int) Math.round(BuildKit.noise(b.getX() + p[0], 2, b.getZ() + p[1]) * 2);
				for (int y = 0; y < h; y++) set(l, b, p[0], y, p[1], y == 0 && BuildKit.noise(p[0], 4, p[1]) < 0.4 ? Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState() : log);
				if ((p[0] + p[1]) % 2 == 0) set(l, b, p[0], h, p[1], Blocks.SPRUCE_FENCE);
				// Chemin de ronde intérieur sur poteaux.
				int ix = p[0] - Integer.signum(p[0]) * (Math.abs(p[0]) == H ? 1 : 0), iz = p[1] - Integer.signum(p[1]) * (Math.abs(p[1]) == H ? 1 : 0);
				if (Math.abs(t) < H - 3) {
					set(l, b, ix, 3, iz, Blocks.SPRUCE_SLAB);
					if (Math.abs(t) % 3 == 0) for (int y = 0; y < 3; y++) set(l, b, ix, y, iz, Blocks.SPRUCE_FENCE);
				}
			}
		}
		// Tours de guet aux angles : 4 poteaux, plateforme, garde-corps, échelle.
		for (int[] c : new int[][]{{-H + 1, -H + 1}, {H - 3, -H + 1}, {-H + 1, H - 3}, {H - 3, H - 3}}) {
			for (int dx = 0; dx < 3; dx++) for (int dz = 0; dz < 3; dz++) {
				boolean post = (dx == 0 || dx == 2) && (dz == 0 || dz == 2);
				if (post) for (int y = 0; y < 9; y++) set(l, b, c[0] + dx, y, c[1] + dz, log);
				set(l, b, c[0] + dx, 6, c[1] + dz, Blocks.SPRUCE_PLANKS);
				if (!post) set(l, b, c[0] + dx, 7, c[1] + dz, (dx == 1 && dz == 1) ? Blocks.AIR.defaultBlockState() : Blocks.SPRUCE_FENCE.defaultBlockState());
			}
			// Toit en pyramide avec débord (au lieu d'une simple dalle).
			BuildKit.pyramidRoof((x, y, z, st) -> set(l, b, x, y, z, st), c[0] + 1, 9, c[1] + 1, 1, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_PLANKS);
			// Poteau central et échelle accrochée côté sud, trappe d'accès dans la plateforme.
			for (int y = 0; y < 6; y++) set(l, b, c[0] + 1, y, c[1] + 1, log);
			for (int y = 0; y < 7; y++) set(l, b, c[0] + 1, y, c[1] + 2, Blocks.LADDER.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
			set(l, b, c[0] + 1, 7, c[1] + 2, Blocks.AIR);
			set(l, b, c[0] + 1, 8, c[1] + 1, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		}
		// Porterie : deux tours carrées encadrent l'entrée, linteau et lanternes.
		for (int sx : new int[]{-3, 3}) {
			for (int dx = -1; dx <= 1; dx++)
				for (int dz = -1; dz <= 1; dz++)
					for (int y = 0; y < 7; y++) {
						boolean post = Math.abs(dx) == 1 && Math.abs(dz) == 1;
						if (post || y == 0 || y == 6 || (Math.abs(dx) == 1 || Math.abs(dz) == 1) && y > 3)
							set(l, b, sx + dx, y, H + dz, post ? log : Blocks.SPRUCE_PLANKS.defaultBlockState());
					}
			BuildKit.pyramidRoof((x, y, z, st) -> set(l, b, x, y, z, st), sx, 8, H, 1, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_PLANKS);
		}
		for (int x = -2; x <= 2; x++) set(l, b, x, 5, H, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, Direction.Axis.X));
		for (int sx : new int[]{-1, 1}) set(l, b, sx, 4, H, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		// Allée tassée de la porte au feu de camp.
		for (int z = 3; z <= H + 2; z++) for (int x = -1; x <= 1; x++) set(l, b, x + (int) Math.round(Math.sin(z * 0.5) * 0.8), -1, z, BuildKit.noise(x, 9, z) < 0.3 ? Blocks.GRAVEL : Blocks.DIRT_PATH);
		// Tente du chef (toit en escaliers, ouverte au sud).
		for (int z = -6; z <= -1; z++) {
			for (int k = 0; k <= 3; k++) {
				set(l, b, -4 + k, k, z, Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST));
				set(l, b, 4 - k, k, z, Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST));
			}
			set(l, b, 0, 4, z, Blocks.DARK_OAK_SLAB);
			set(l, b, 0, -1, z, Blocks.SPRUCE_PLANKS);
		}
		for (int x = -3; x <= 3; x++) for (int y = 0; y < 3 - Math.abs(x) / 2; y++) if (Math.abs(x) + y < 4) set(l, b, x, y, -7, Blocks.SPRUCE_PLANKS);
		int lvl = MobLevels.zoneLevel(l, b);
		chest(l, b, -2, 0, -6, Direction.SOUTH, lvl + 2, r);
		chest(l, b, 2, 0, -6, Direction.SOUTH, lvl + 2, r);
		set(l, b, 0, 0, -6, Blocks.BARREL);
		Stash.fill(l, b.offset(0, 0, -6), Stash.Theme.BRIGANDS, 1f);
		set(l, b, 0, 3, -3, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		// Feu de camp, tonneaux, bottes de foin, cible.
		set(l, b, 0, 0, 4, Blocks.CAMPFIRE);
		for (int[] p : new int[][]{{-6, 2}, {-6, 3}, {6, -2}, {7, -2}}) {
			set(l, b, p[0], 0, p[1], Blocks.BARREL);
			Stash.fill(l, b.offset(p[0], 0, p[1]), Stash.Theme.CUISINE, 0.6f);
		}
		for (int[] p : new int[][]{{6, 5}, {7, 5}, {6, 6}}) set(l, b, p[0], 0, p[1], Blocks.HAY_BLOCK);
		set(l, b, -7, 0, -2, Blocks.TARGET);
		// Chambrée sous le chemin de ronde est : lits de paille tête au mur, entre les poteaux.
		for (int z : new int[]{-5, -4, -2, -1, 1, 2}) {
			BlockState bed = Interiors.prop(Blocks.STRAW_BED.defaultBlockState(), "facing", "east");
			set(l, b, 9, 0, z, Interiors.prop(bed, "part", "head"));
			set(l, b, 8, 0, z, Interiors.prop(bed, "part", "foot"));
		}
		// Réserve sous le chemin de ronde ouest : tonneaux empilés (le butin des pillages) et caisses de foin.
		for (int[] p : new int[][]{{-9, 0, -5}, {-9, 0, -4}, {-9, 1, -5}, {-9, 0, -1}, {-9, 0, 1}, {-9, 1, 1}}) {
			set(l, b, p[0], p[1], p[2], Blocks.BARREL);
			Stash.fill(l, b.offset(p[0], p[1], p[2]), Stash.Theme.BRIGANDS, 0.6f);
		}
		set(l, b, -9, 0, 2, Blocks.HAY_BLOCK);
		set(l, b, -9, 0, 4, Blocks.HAY_BLOCK);
		set(l, b, -9, 1, 4, Blocks.HAY_BLOCK);
		// Mannequin d'entraînement (poteau, botte de foin, citrouille sculptée) et poste de rémouleur.
		set(l, b, 4, 0, 7, Blocks.SPRUCE_FENCE);
		set(l, b, 4, 1, 7, Blocks.HAY_BLOCK);
		set(l, b, 4, 2, 7, Interiors.prop(Blocks.CARVED_PUMPKIN.defaultBlockState(), "facing", "north"));
		set(l, b, 8, 0, 4, Interiors.prop(Blocks.GRINDSTONE.defaultBlockState(), "facing", "west"));
		set(l, b, 8, 0, 5, Blocks.ANVIL);
		// Cage du prisonnier.
		for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
			if (dx == 0 && dz == 0) continue;
			for (int y = 0; y < 2; y++) set(l, b, -6 + dx, y, 6 + dz, Blocks.IRON_BARS);
		}
		for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) set(l, b, -6 + dx, 2, 6 + dz, Blocks.SPRUCE_SLAB);
		var v = EntityTypes.VILLAGER.create(l, EntitySpawnReason.STRUCTURE);
		if (v != null) {
			v.setPos(b.getX() - 5.5, b.getY(), b.getZ() + 6.5);
			v.setNoAi(true);
			v.setPersistenceRequired();
			v.setCustomName(Component.literal("Prisonnier").withStyle(ChatFormatting.GRAY));
			v.setCustomNameVisible(true);
			v.addTag("rpgmod_prisonnier");
			v.addTag(Kingdoms.NPC_TAG);
			l.addFreshEntity(v);
		}
		// Raccorder barreaux et barrières.
		for (int x = -H; x <= H; x++) for (int z = -H; z <= H; z++) for (int y = 0; y < 9; y++) {
			BlockPos p = b.offset(x, y, z);
			BlockState st = l.getBlockState(p);
			if (st.is(Blocks.IRON_BARS) || st.is(Blocks.SPRUCE_FENCE)) {
				BlockState up = Block.updateFromNeighbourShapes(st, l, p);
				if (up != st) l.setBlock(p, up, FLAGS);
			}
		}
	}

	/** Crypte : mausolée, escalier de 9 marches, salle des tombeaux, chambre du seigneur avec autel. */
	private static void crypt(ServerLevel l, BlockPos b, RandomSource r) {
		flatten(l, b, 11, 10, Blocks.GRASS_BLOCK);
		BlockState sb = Blocks.STONE_BRICKS.defaultBlockState();
		BuildKit.Setter at = (x, y, z, st) -> set(l, b, x, y, z, st);
		Block[] pal = {Blocks.MOSSY_COBBLESTONE, Blocks.MOSSY_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS};
		// Cimetière autour : terre usée, tombes, grille rouillée (barreaux) avec une entrée au sud, buissons morts.
		for (int x = -10; x <= 10; x++)
			for (int z = -10; z <= 10; z++) {
				double n = BuildKit.noise(b.getX() + x, 0, b.getZ() + z);
				if (n < 0.25) set(l, b, x, -1, z, Blocks.COARSE_DIRT);
				else if (n > 0.92) set(l, b, x, 0, z, Blocks.DEAD_BUSH);
				boolean fence = (Math.abs(x) == 10 || Math.abs(z) == 10) && !(z == 10 && Math.abs(x) <= 1);
				if (fence && n > 0.12) {
					set(l, b, x, 0, z, Math.abs(x) % 4 == 0 && Math.abs(z) % 4 == 0 ? Blocks.MOSSY_STONE_BRICK_WALL : Blocks.IRON_BARS);
				}
			}
		for (int[] g : new int[][]{{-8, -6}, {-8, -2}, {-8, 2}, {-8, 6}, {7, -6}, {7, -2}, {7, 2}, {7, 6}, {-5, 8}, {5, 8}}) {
			set(l, b, g[0], 0, g[1], r.nextBoolean() ? Blocks.MOSSY_COBBLESTONE_WALL : Blocks.STONE_BRICK_WALL);
			if (r.nextFloat() < 0.4f) set(l, b, g[0], 1, g[1], Blocks.SKELETON_SKULL);
			set(l, b, g[0] + 1, -1, g[1], Blocks.COARSE_DIRT);
			set(l, b, g[0] + 1, 0, g[1], Blocks.STONE_BRICK_SLAB);
		}
		// Deux arbres morts tordus aux coins du cimetière.
		Trees.grow(l, b.getX() - 9, b.getY(), b.getZ() + 7, Trees.Kind.MORT, 1, b.asLong());
		Trees.grow(l, b.getX() + 10, b.getY(), b.getZ() - 4, Trees.Kind.MORT, 0, b.asLong() + 1);
		// Allée de l'entrée du cimetière au portique.
		for (int z = 4; z <= 10; z++) for (int x = -1; x <= 1; x++) set(l, b, x, -1, z, (x + z) % 3 == 0 ? Blocks.GRAVEL : Blocks.DIRT_PATH);
		// Socle à degrés (9×9) puis mausolée 7×7 : pilastres d'angle avec base et chapiteau, murs en dégradé usé.
		for (int x = -4; x <= 4; x++)
			for (int z = -4; z <= 4; z++) {
				boolean ring = Math.abs(x) == 4 || Math.abs(z) == 4;
				set(l, b, x, -1, z, sb);
				if (ring && !(z == 4 && Math.abs(x) <= 1)) set(l, b, x, 0, z, BuildKit.stair(Blocks.STONE_BRICK_STAIRS, BuildKit.out(Math.abs(x) == 4 ? x : 0, Math.abs(z) == 4 ? z : 0).getOpposite(), false));
			}
		for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
			boolean edge = Math.abs(x) == 3 || Math.abs(z) == 3;
			boolean corner = Math.abs(x) == 3 && Math.abs(z) == 3;
			for (int y = 0; y < 5; y++) {
				if (!edge) continue;
				if (z == 3 && Math.abs(x) <= 1 && y < 3) continue;
				set(l, b, x, y, z, corner ? (y == 0 || y == 4 ? Blocks.CHISELED_STONE_BRICKS.defaultBlockState() : Blocks.POLISHED_ANDESITE.defaultBlockState())
						: BuildKit.grad(pal, b.getX() + x, y, b.getZ() + z, y / 4.0, 1.6));
			}
		}
		// Portique : deux colonnes devant la porte et fronton triangulaire en escaliers.
		for (int sx : new int[]{-2, 2}) {
			for (int y = 0; y < 4; y++) set(l, b, sx, y, 5, y == 0 || y == 3 ? Blocks.CHISELED_STONE_BRICKS : Blocks.STONE_BRICK_WALL);
		}
		for (int x = -3; x <= 3; x++) {
			set(l, b, x, 4, 5, Blocks.STONE_BRICK_SLAB);
			set(l, b, x, 4, 4, sb);
		}
		for (int k = 0; k <= 2; k++) {
			set(l, b, -3 + k, 5 + k, 5, BuildKit.stair(Blocks.STONE_BRICK_STAIRS, Direction.EAST, false));
			set(l, b, 3 - k, 5 + k, 5, BuildKit.stair(Blocks.STONE_BRICK_STAIRS, Direction.WEST, false));
			for (int x = -2 + k; x <= 2 - k; x++) set(l, b, x, 5 + k, 5, x == 0 && k == 1 ? Blocks.CHISELED_STONE_BRICKS : Blocks.STONE_BRICKS);
		}
		// Toit en pyramide avec débord et sous-face, épi de faîtage (muret + lanterne d'âme).
		BuildKit.pyramidRoof(at, 0, 5, 0, 3, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILES);
		set(l, b, 0, 10, 0, Blocks.STONE_BRICK_WALL);
		set(l, b, 0, 11, 0, Blocks.SOUL_LANTERN);
		set(l, b, 0, 3, 5, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		// Escalier vers le bas (vers le nord).
		int depth = 10;
		for (int s = 0; s < depth; s++) {
			int z = 2 - s;
			for (int x = -1; x <= 1; x++) {
				for (int y = -s - 1; y < -s + 3; y++) set(l, b, x, y, z, Blocks.AIR);
				set(l, b, x, -s - 1, z, Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
				set(l, b, x, -s - 2, z, sb);
			}
			set(l, b, -2, -s, z, sb);
			set(l, b, 2, -s, z, sb);
		}
		BlockPos c = b.offset(0, -depth - 1, 2 - depth - 1);
		// Salle des tombeaux 11×13, puis chambre du seigneur 9×9 au nord.
		room(l, c, -5, 5, -12, 0, 5, r);
		room(l, c, -4, 4, -22, -13, 6, r);
		for (int x = -1; x <= 1; x++) for (int y = 0; y < 3; y++) set(l, c, x, y, -12, Blocks.AIR);
		// Passage entre le bas de l'escalier et la salle des tombeaux.
		for (int x = -1; x <= 1; x++) {
			for (int y = 0; y < 3; y++) {
				set(l, c, x, y, 1, Blocks.AIR);
			}
			set(l, c, x, -1, 1, sb);
		}
		for (int z = -10; z <= -2; z += 4) {
			for (int side : new int[]{-4, 4}) {
				// Tombeaux : coffre en pierre (dalle + escaliers) avec un crâne.
				set(l, c, side, 0, z, Blocks.STONE_BRICK_SLAB);
				set(l, c, side, 0, z - 1, Blocks.STONE_BRICK_SLAB);
				set(l, c, side, 1, z, Blocks.SKELETON_SKULL);
			}
		}
		// Niches funéraires creusées dans les longs murs : crânes, bougies, os, urnes, parfois une offrande.
		for (int side : new int[]{-6, 6}) {
			for (int z = -11; z <= -1; z += 2) {
				for (int y : new int[]{1, 3}) {
					set(l, c, side + Integer.signum(side), y, z, Blocks.STONE_BRICKS);
					float f = r.nextFloat();
					if (y == 3) {
						set(l, c, side, y, z, f < 0.6f ? Interiors.prop(Interiors.prop(Blocks.CANDLE.defaultBlockState(), "lit", "true"), "candles", String.valueOf(1 + r.nextInt(3)))
								: Blocks.COBWEB.defaultBlockState());
						continue;
					}
					if (f < 0.35f) set(l, c, side, y, z, Interiors.prop(Blocks.SKELETON_SKULL.defaultBlockState(), "rotation", side < 0 ? "12" : "4"));
					else if (f < 0.55f) set(l, c, side, y, z, Interiors.prop(Blocks.BONE_BLOCK.defaultBlockState(), "axis", "z"));
					else if (f < 0.75f) set(l, c, side, y, z, Blocks.DECORATED_POT.defaultBlockState());
					else if (f < 0.9f) {
						set(l, c, side, y, z, Interiors.prop(Blocks.BARREL.defaultBlockState(), "facing", side < 0 ? "east" : "west"));
						Stash.fill(l, c.offset(side, y, z), Stash.Theme.CRYPTE, 0.7f);
					} else set(l, c, side, y, z, Blocks.AIR.defaultBlockState());
				}
			}
		}
		int lvl = MobLevels.zoneLevel(l, b);
		chest(l, c, -4, 0, -6, Direction.EAST, lvl, r);
		// Autel du seigneur.
		for (int x = -1; x <= 1; x++) set(l, c, x, 0, -20, Blocks.POLISHED_BLACKSTONE_BRICKS);
		chest(l, c, 0, 1, -20, Direction.SOUTH, lvl + 4, r);
		set(l, c, -1, 1, -20, Blocks.SOUL_LANTERN);
		set(l, c, 1, 1, -20, Blocks.SOUL_LANTERN);
		for (int k = 0; k < 10; k++) set(l, c, r.nextInt(9) - 4, 3 + r.nextInt(2), -1 - r.nextInt(20), Blocks.COBWEB);
	}

	/** Salle souterraine creusée, murs et sol en pierre, piliers et lanternes d'âme. */
	private static void room(ServerLevel l, BlockPos c, int x0, int x1, int z0, int z1, int h, RandomSource r) {
		for (int x = x0 - 1; x <= x1 + 1; x++) for (int z = z0 - 1; z <= z1 + 1; z++) for (int y = -1; y <= h; y++) {
			boolean shell = x < x0 || x > x1 || z < z0 || z > z1 || y == -1 || y == h;
			set(l, c, x, y, z, shell ? (r.nextFloat() < 0.3f ? Blocks.MOSSY_STONE_BRICKS : r.nextFloat() < 0.2f ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS)
					: Blocks.AIR);
		}
		for (int x : new int[]{x0 + 1, x1 - 1}) for (int z = z0 + 2; z <= z1 - 2; z += 4) {
			for (int y = 0; y < h; y++) set(l, c, x, y, z, Blocks.POLISHED_DEEPSLATE);
			set(l, c, x + (x < 0 ? 1 : -1), h - 1, z, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		}
	}

	// ------------------------------------------------------------------ gardiens

	private static void spawnGuards(ServerLevel l, Kind kind, BlockPos b, String tag) {
		RandomSource r = l.getRandom();
		int lvl = MobLevels.zoneLevel(l, b);
		if (kind == Kind.GROTTE) {
			Caves.guards(l, b, tag, lvl);
			return;
		}
		if (kind == Kind.CAMP) {
			for (int i = 0; i < 6; i++) guard(l, Monsters.GOBELIN_VOLEUR, b.offset(r.nextInt(15) - 7, 0, r.nextInt(15) - 7), lvl, tag);
			for (int i = 0; i < 2; i++) guard(l, Monsters.OGRE_DES_COLLINES, b.offset(r.nextBoolean() ? -5 : 5, 0, r.nextInt(7) - 3), lvl + 1, tag);
			guard(l, Monsters.ROI_OGRE, b.offset(0, 0, -6), lvl + 3, tag);
			return;
		}
		if (kind == Kind.FORT) {
			List<EntityType<? extends Mob>> men = List.of(Monsters.BRIGAND_DES_STEPPES, Monsters.CHEVALIER_DECHU);
			for (int i = 0; i < 6; i++) guard(l, men.get(i % 2), b.offset(r.nextInt(13) - 6, 0, r.nextInt(11) - 3), lvl, tag);
			// Guetteurs en haut des tours.
			for (int[] c : new int[][]{{-8, -8}, {8, -8}}) guard(l, Monsters.BRIGAND_DES_STEPPES, b.offset(c[0], 7, c[1]), lvl, tag);
			Mob chief = guard(l, Monsters.CHEVALIER_DECHU, b.offset(0, 0, -3), lvl + 3, tag);
			if (chief != null) boss(chief, "Chef des brigands");
		} else {
			var biome = l.getBiome(b);
			EntityType<? extends Mob> undead = biome.is(net.minecraft.tags.BiomeTags.IS_BADLANDS) || biome.is(net.minecraft.world.level.biome.Biomes.DESERT)
					? Monsters.MOMIE_DES_SABLES : biome.value().coldEnoughToSnow(b, l.getSeaLevel()) ? Monsters.SPECTRE_DE_GIVRE : Monsters.GOULE_DES_MARAIS;
			BlockPos c = b.offset(0, -11, -9);
			for (int i = 0; i < 7; i++) guard(l, i % 3 == 2 ? EntityTypes.SKELETON : undead, c.offset(r.nextInt(9) - 4, 0, -2 - r.nextInt(9)), lvl, tag);
			Mob lord = guard(l, undead, c.offset(0, 0, -17), lvl + 4, tag);
			if (lord != null) boss(lord, "Seigneur de la crypte");
		}
	}

	static Mob guard(ServerLevel l, EntityType<? extends Mob> type, BlockPos pos, int lvl, String tag) {
		Mob m = type.create(l, EntitySpawnReason.STRUCTURE);
		if (m == null) return null;
		m.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
		lvl = Math.max(1, Math.min(MobLevels.V1_MAX_LEVEL, lvl));
		((AttachmentTarget) m).setAttached(MobLevels.LEVEL, lvl);
		MobLevels.apply(m, lvl);
		m.setHealth(m.getMaxHealth());
		m.setPersistenceRequired();
		m.addTag(tag);
		l.addFreshEntity(m);
		return m;
	}

	static void boss(Mob m, String name) {
		Champions.promote(m, Champions.Affix.values()[m.getRandom().nextInt(Champions.Affix.values().length)]);
		AttributeInstance hp = m.getAttribute(Attributes.MAX_HEALTH);
		if (hp != null) hp.addOrReplacePermanentModifier(new AttributeModifier(RpgMod.id("chef_de_site"), 1.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		m.setHealth(m.getMaxHealth());
		m.setCustomName(Component.literal("☠ " + name).withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
	}
}
