package com.carlostm2.rpgmod.world;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.dungeon.DungeonInstance;
import com.carlostm2.rpgmod.item.ItemRarity;
import com.carlostm2.rpgmod.mob.Champions;
import com.carlostm2.rpgmod.mob.Monsters;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * L'Archipel céleste : îles flottantes au-dessus des nuages (prairies célestes, jardins de cristal, cimes orageuses),
 * monstres de niveau 58 à 82, temples en ruine remplis de trésors, et le Seigneur des tempêtes.
 * On y monte avec une Boussole céleste (niveau 55).
 */
public final class Archipel {
	public static final String MOB_TAG = "rpgmod_celeste";
	public static final int MIN_LEVEL = 55;
	public static final net.fabricmc.fabric.api.attachment.v1.AttachmentType<String> RETURN =
			net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry.create(RpgMod.id("archipel_retour"), b -> b
					.persistent(com.mojang.serialization.Codec.STRING)
					.copyOnDeath());
	public static Item BOUSSOLE;
	private static final Deque<long[]> TEMPLES = new ArrayDeque<>();

	private Archipel() {
	}

	public static void init() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, RpgMod.id("boussole_celeste"));
		BOUSSOLE = Registry.register(BuiltInRegistries.ITEM, key, new CompassItem(new Item.Properties().setId(key).stacksTo(1)
				.component(DataComponents.TOOLTIP_STYLE, ItemRarity.LEGENDAIRE.tooltipStyle())));
		ServerTickEvents.END_SERVER_TICK.register(Archipel::tick);
		ServerChunkEvents.CHUNK_GENERATE.register((level, chunk) -> {
			if (level.dimension() != RpgDims.ARCHIPEL) return;
			var cp = chunk.getPos();
			long h = Ruins.hash(level.getSeed() ^ 0xC1E1L, cp.x(), cp.z());
			if (Math.floorMod(h, 23) == 0) TEMPLES.add(new long[]{cp.x(), cp.z(), h, level.getGameTime()});
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> TEMPLES.clear());
		// Le Seigneur des tempêtes : toutes les 35 à 50 minutes, s'il y a du monde là-haut.
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 400 != 0) return;
			ServerLevel ar = server.getLevel(RpgDims.ARCHIPEL);
			if (ar == null || ar.players().isEmpty()) return;
			ServerLevel ow = server.overworld();
			long next = com.carlostm2.rpgmod.event.WorldClock.next(ow, "seigneur_tempetes", 35, 50);
			if (ow.getGameTime() < next || com.carlostm2.rpgmod.event.WorldEvents.bossAlive()) return;
			com.carlostm2.rpgmod.event.WorldClock.reschedule(ow, "seigneur_tempetes", 35, 50);
			ServerPlayer p = ar.players().get(ar.getRandom().nextInt(ar.players().size()));
			spawnStormLord(ar, p.blockPosition());
		});
	}

	public static boolean in(Level l) {
		return l.dimension() == RpgDims.ARCHIPEL;
	}

	/** 58 au centre, jusqu'à 82 en s'éloignant. */
	public static int zoneLevel(BlockPos pos) {
		double d = Math.sqrt((double) pos.getX() * pos.getX() + (double) pos.getZ() * pos.getZ());
		return (int) Math.min(82, 58 + d / 60);
	}

	public static Mob spawnStormLord(ServerLevel ar, BlockPos near) {
		BlockPos spot = island(ar, near.getX() + 25, near.getZ() + 25, 80);
		if (spot == null) spot = near;
		return com.carlostm2.rpgmod.event.WorldEvents.spawnBossAt(ar, spot, Monsters.SEIGNEUR_DES_TEMPETES, Math.min(90, zoneLevel(spot) + 6),
				Component.literal("⚡ Le Seigneur des tempêtes").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD), "BOSS DE L'ARCHIPEL", 8.0);
	}

	/** Sol d'île le plus proche (chunks chargés à la demande), ou null. */
	static BlockPos island(ServerLevel l, int x0, int z0, int radius) {
		for (int r = 0; r <= radius; r += 8) {
			for (int k = 0; k < Math.max(1, r / 2); k++) {
				double a = Math.PI * 2 * k / Math.max(1, r / 2);
				int x = x0 + (int) (Math.cos(a) * r), z = z0 + (int) (Math.sin(a) * r);
				l.getChunk(x >> 4, z >> 4);
				int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
				if (y > l.getMinY() + 4 && l.getBlockState(new BlockPos(x, y - 1, z)).isSolid()) return new BlockPos(x, y, z);
			}
		}
		return null;
	}

	/** Pour les tests : une île près du centre. */
	public static BlockPos islandForTest(ServerLevel ar) {
		return island(ar, 0, 0, 200);
	}

	public static void enter(ServerPlayer p) {
		if (RpgAttachments.get(p).level() < MIN_LEVEL) {
			p.sendOverlayMessage(Component.literal("Il faut être niveau " + MIN_LEVEL + " pour monter dans l'Archipel céleste.").withStyle(ChatFormatting.RED));
			return;
		}
		ServerLevel ar = p.level().getServer().getLevel(RpgDims.ARCHIPEL);
		if (ar == null) {
			p.sendOverlayMessage(Component.literal("L'Archipel céleste n'est pas chargé sur ce monde.").withStyle(ChatFormatting.RED));
			return;
		}
		if (RpgDims.inInstance(p) || com.carlostm2.rpgmod.tower.Abysses.in(p.level()) || PlanElementaire.in(p.level())) {
			p.sendOverlayMessage(Component.literal("Impossible d'utiliser la boussole ici.").withStyle(ChatFormatting.RED));
			return;
		}
		((AttachmentTarget) p).setAttached(RETURN, p.level().dimension().identifier() + "|" + p.getX() + "|" + p.getY() + "|" + p.getZ());
		// Point d'atterrissage mémorisé par monde (la recherche coûteuse n'a lieu qu'une fois), revérifié à chaque voyage.
		var w = (AttachmentTarget) p.level().getServer().overworld();
		BlockPos spot = null;
		Long saved = w.getAttached(LANDING);
		if (saved != null) {
			BlockPos c = BlockPos.of(saved);
			if (!ar.getBlockState(c.below()).isAir() && ar.getBlockState(c).isAir() && ar.getBlockState(c.above()).isAir()) spot = c;
		}
		if (spot == null) spot = island(ar, 0, 0, 400);
		if (spot == null) {
			spot = new BlockPos(0, 120, 0);
			for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) ar.setBlock(spot.offset(dx, -1, dz), Blocks.CALCITE.defaultBlockState(), 2);
		}
		w.setAttached(LANDING, spot.asLong());
		DungeonInstance.tp(p, ar, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
		if (p.level() != ar) {
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Le voyage vers l'Archipel a échoué, réessaie.").withStyle(ChatFormatting.RED));
			return;
		}
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Tu t'élèves au-dessus des nuages : l'Archipel céleste. Ne regarde pas en bas.").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Pour redescendre : utilise de nouveau la Boussole céleste. Une chute dans le vide te ramène aussi en bas.").withStyle(ChatFormatting.GRAY));
		com.carlostm2.rpgmod.title.Titles.count(p, "archipel", 1);
	}

	public static void leave(ServerPlayer p) {
		if (!in(p.level())) return;
		ServerLevel dest = null;
		double[] r = null;
		String saved = ((AttachmentTarget) p).getAttached(RETURN);
		if (saved != null) {
			try {
				String[] f = saved.split("\\|");
				var key = ResourceKey.create(Registries.DIMENSION, net.minecraft.resources.Identifier.parse(f[0]));
				dest = p.level().getServer().getLevel(key);
				r = new double[]{Double.parseDouble(f[1]), Double.parseDouble(f[2]), Double.parseDouble(f[3])};
			} catch (RuntimeException ex) {
				dest = null;
			}
		}
		if (dest == null || r == null || in(dest)) {
			ServerLevel ow = p.level().getServer().overworld();
			dest = ow;
			BlockPos s = ow.getRespawnData().pos();
			r = new double[]{s.getX() + 0.5, ow.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, s.getX(), s.getZ()), s.getZ() + 0.5};
		}
		DungeonInstance.tp(p, dest, r[0], r[1], r[2]);
		// Le retour n'est effacé que si le changement de dimension a bien eu lieu.
		if (p.level() == dest) ((AttachmentTarget) p).removeAttached(RETURN);
		else com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("La descente a échoué, réessaie.").withStyle(ChatFormatting.RED));
	}

	/** Point d'atterrissage de l'Archipel pour ce monde. */
	public static final net.fabricmc.fabric.api.attachment.v1.AttachmentType<Long> LANDING =
			net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry.create(com.carlostm2.rpgmod.RpgMod.id("archipel_atterrissage"),
					b -> b.persistent(com.mojang.serialization.Codec.LONG));

	private static List<EntityType<? extends Mob>> pool;

	private static List<EntityType<? extends Mob>> pool() {
		if (pool == null) {
			List<EntityType<? extends Mob>> l = new java.util.ArrayList<>(List.of(Monsters.LICHE, Monsters.OGRE_DES_COLLINES, Monsters.SPECTRE_DE_GIVRE,
					Monsters.CHEVALIER_DECHU, Monsters.CULTISTE_DU_NEANT, Monsters.GOBELIN_VOLEUR, Monsters.ESPRIT_DE_BRAISE, Monsters.ARCHER_SYLVESTRE));
			List<EntityType<? extends Mob>> own = com.carlostm2.rpgmod.mob.Bestiary.pool("archipel");
			for (int k = 0; k < 2; k++) l.addAll(own);
			pool = l;
		}
		return pool;
	}

	private static void tick(MinecraftServer server) {
		ServerLevel ar = server.getLevel(RpgDims.ARCHIPEL);
		if (ar == null) return;
		// Temples : construits quand la zone autour est chargée.
		if (server.getTickCount() % 20 == 0) {
			int n = TEMPLES.size();
			for (int i = 0; i < n && i < 3; i++) {
				long[] q = TEMPLES.poll();
				int cx = ((int) q[0] << 4) + 8, cz = ((int) q[1] << 4) + 8;
				boolean ready = true;
				for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if (!ar.hasChunk((cx >> 4) + dx, (cz >> 4) + dz)) ready = false;
				if (!ready) {
					if (ar.getGameTime() - q[3] < 20 * 120) TEMPLES.add(q);
					continue;
				}
				try {
					temple(ar, cx, cz, RandomSource.create(q[2]));
				} catch (RuntimeException ex) {
					RpgMod.LOGGER.warn("Temple céleste non construit : {}", ex.toString());
				}
			}
		}
		if (ar.players().isEmpty() || server.getTickCount() % 40 != 0) return;
		RandomSource r = ar.getRandom();
		for (ServerPlayer p : ar.players()) {
			// Tomber dans le vide ramène en bas (sans mourir), avec une petite chute amortie.
			if (p.getY() < ar.getMinY() + 2) {
				leave(p);
				p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOW_FALLING, 200, 0));
				com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Tu tombes des nuages…").withStyle(ChatFormatting.GRAY));
				continue;
			}
			if (p.isSpectator() || p.isCreative()) continue;
			int near = ar.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(32), m -> m.entityTags().contains(MOB_TAG)).size();
			if (near >= 9) continue;
			for (int k = 0; k < 2; k++) {
				int x = p.getBlockX() + (r.nextBoolean() ? 1 : -1) * (14 + r.nextInt(14)), z = p.getBlockZ() + (r.nextBoolean() ? 1 : -1) * (14 + r.nextInt(14));
				if (!ar.hasChunk(x >> 4, z >> 4)) continue;
				int y = ar.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
				BlockPos spot = new BlockPos(x, y, z);
				if (y <= ar.getMinY() + 4 || !ar.getBlockState(spot.below()).isSolid() || Math.abs(y - p.getBlockY()) > 24) continue;
				// Des phantoms la nuit et sous l'orage, des monstres au sol le reste du temps.
				EntityType<? extends Mob> type = r.nextFloat() < 0.15f ? EntityTypes.PHANTOM : pool().get(r.nextInt(pool().size()));
				Mob m = type.create(ar, EntitySpawnReason.NATURAL);
				if (m == null) continue;
				m.setPos(x + 0.5, type == EntityTypes.PHANTOM ? y + 12 : y, z + 0.5);
				int lvl = zoneLevel(spot);
				((AttachmentTarget) m).setAttached(MobLevels.LEVEL, lvl);
				MobLevels.apply(m, lvl);
				m.addTag(MOB_TAG);
				com.carlostm2.rpgmod.mob.Sizes.roll(m, lvl, r);
				m.setHealth(m.getMaxHealth());
				ar.addFreshEntity(m);
				if (r.nextFloat() < 0.08f) Champions.promote(m, Champions.Affix.values()[r.nextInt(Champions.Affix.values().length)]);
			}
		}
	}

	/** Temple céleste en ruine : parvis de calcite et de quartz, colonnes brisées, autel et coffre scellé. */
	public static boolean temple(ServerLevel l, int cx, int cz, RandomSource r) {
		int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz);
		if (y <= l.getMinY() + 8) return false;
		// Les îles sont irrégulières : il suffit que la majorité du parvis repose sur l'île (le reste est soutenu par des piliers).
		int voids = 0;
		for (int dx = -5; dx <= 5; dx += 5) for (int dz = -5; dz <= 5; dz += 5) {
			int h = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx + dx, cz + dz);
			if (h <= l.getMinY() + 8 || Math.abs(h - y) > 12) voids++;
		}
		if (voids > 7) return false;
		BlockPos b = new BlockPos(cx, y, cz);
		int H = 6;
		for (int x = -H; x <= H; x++) for (int z = -H; z <= H; z++) {
			boolean edge = Math.abs(x) == H || Math.abs(z) == H;
			l.setBlock(b.offset(x, -1, z), (edge ? Blocks.CHISELED_QUARTZ_BLOCK : (x + z) % 2 == 0 ? Blocks.CALCITE : Blocks.SMOOTH_QUARTZ).defaultBlockState(), 2);
			for (int d = 2; d < 9; d++) if (l.getBlockState(b.offset(x, -d, z)).isAir() && (d < 4 || (Math.abs(x) + Math.abs(z)) < 9 - d)) l.setBlock(b.offset(x, -d, z), Blocks.CALCITE.defaultBlockState(), 2);
			for (int h = 0; h < 8; h++) l.setBlock(b.offset(x, h, z), Blocks.AIR.defaultBlockState(), 2);
		}
		// Colonnes, certaines brisées, et des chapiteaux.
		for (int[] c : new int[][]{{-4, -4}, {4, -4}, {-4, 4}, {4, 4}, {-4, 0}, {4, 0}}) {
			int hgt = r.nextFloat() < 0.35f ? 2 + r.nextInt(2) : 5;
			for (int h = 0; h < hgt; h++) l.setBlock(b.offset(c[0], h, c[1]), Blocks.QUARTZ_PILLAR.defaultBlockState(), 2);
			if (hgt == 5) l.setBlock(b.offset(c[0], 5, c[1]), Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState(), 2);
		}
		// Linteaux entre les colonnes intactes (au nord).
		for (int x = -4; x <= 4; x++) if (l.getBlockState(b.offset(-4, 4, -4)).is(Blocks.QUARTZ_PILLAR) && l.getBlockState(b.offset(4, 4, -4)).is(Blocks.QUARTZ_PILLAR))
			l.setBlock(b.offset(x, 6, -4), Blocks.QUARTZ_SLAB.defaultBlockState(), 2);
		// Autel, braseros d'âme et coffre scellé.
		l.setBlock(b.offset(0, 0, -2), Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState(), 2);
		l.setBlock(b.offset(0, 1, -2), Blocks.AMETHYST_CLUSTER.defaultBlockState(), 2);
		l.setBlock(b.offset(-2, 0, -2), Blocks.SOUL_LANTERN.defaultBlockState(), 2);
		l.setBlock(b.offset(2, 0, -2), Blocks.SOUL_LANTERN.defaultBlockState(), 2);
		BlockPos chest = b.offset(0, 0, -3);
		l.setBlock(chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH), 2);
		Ruins.fill(l, chest, zoneLevel(b) + 2, r);
		// Éboulis et lierre.
		for (int i = 0; i < 10; i++) {
			BlockPos q = b.offset(r.nextInt(2 * H - 1) - H + 1, 0, r.nextInt(2 * H - 1) - H + 1);
			if (l.getBlockState(q).isAir() && r.nextBoolean()) l.setBlock(q, Blocks.QUARTZ_SLAB.defaultBlockState(), 2);
		}
		return true;
	}

	/** Boussole céleste : monter dans l'Archipel, ou en redescendre. */
	public static class CompassItem extends Item {
		public CompassItem(Properties properties) {
			super(properties);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			if (player instanceof ServerPlayer p) {
				p.getCooldowns().addCooldown(player.getItemInHand(hand), 100);
				if (in(p.level())) leave(p);
				else enter(p);
			}
			return InteractionResult.SUCCESS;
		}
	}
}
