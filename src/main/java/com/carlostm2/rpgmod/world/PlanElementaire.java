package com.carlostm2.rpgmod.world;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Le Plan élémentaire (niveaux 100 à 150) : îles flottantes des quatre éléments — Brasier primordial (feu),
 * Glacier éternel (eau), Forêt primordiale (terre), Cieux éternels (air). On y entre avec un Orbe élémentaire
 * (niveau 100). Les minerais de haut niveau y sont abondants et des sanctuaires gardent des coffres.
 */
public final class PlanElementaire {
	public static final ResourceKey<Level> DIM = ResourceKey.create(Registries.DIMENSION, RpgMod.id("plan_elementaire"));
	public static final String MOB_TAG = "rpgmod_elementaire";
	public static final int MIN_LEVEL = 100;
	public static Item ORBE;
	public static final net.fabricmc.fabric.api.attachment.v1.AttachmentType<String> RETURN =
			net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry.create(RpgMod.id("plan_retour"), b -> b
					.persistent(com.mojang.serialization.Codec.STRING).copyOnDeath());
	public static final net.fabricmc.fabric.api.attachment.v1.AttachmentType<Long> LANDING =
			net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry.create(RpgMod.id("plan_atterrissage"), b -> b.persistent(com.mojang.serialization.Codec.LONG));
	private static final Deque<long[]> SHRINES = new ArrayDeque<>();

	private PlanElementaire() {
	}

	public static void init() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, RpgMod.id("orbe_elementaire"));
		ORBE = Registry.register(BuiltInRegistries.ITEM, key, new OrbItem(new Item.Properties().setId(key).stacksTo(1)
				.component(DataComponents.TOOLTIP_STYLE, ItemRarity.MYTHIQUE.tooltipStyle())));
		ServerTickEvents.END_SERVER_TICK.register(PlanElementaire::tick);
		ServerChunkEvents.CHUNK_GENERATE.register((level, chunk) -> {
			if (level.dimension() != DIM) return;
			var cp = chunk.getPos();
			long h = Ruins.hash(level.getSeed() ^ 0xE1E3L, cp.x(), cp.z());
			if (Math.floorMod(h, 29) == 0) SHRINES.add(new long[]{cp.x(), cp.z(), h, level.getGameTime()});
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> SHRINES.clear());
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 400 != 0) return;
			ServerLevel pl = server.getLevel(DIM);
			if (pl == null || pl.players().isEmpty()) return;
			ServerLevel ow = server.overworld();
			long next = com.carlostm2.rpgmod.event.WorldClock.next(ow, "avatar_elementaire", 40, 55);
			if (ow.getGameTime() < next || com.carlostm2.rpgmod.event.WorldEvents.bossAlive()) return;
			com.carlostm2.rpgmod.event.WorldClock.reschedule(ow, "avatar_elementaire", 40, 55);
			ServerPlayer p = pl.players().get(pl.getRandom().nextInt(pl.players().size()));
			spawnAvatar(pl, p.blockPosition());
		});
	}

	/** Pour les tests : une île près du centre (recherche courte : générer les îles coûte cher). */
	public static BlockPos landForTest(ServerLevel l) {
		BlockPos s = Archipel.island(l, 0, 0, 64);
		if (s != null) return s;
		BlockPos c = new BlockPos(0, 120, 0);
		for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) l.setBlock(c.offset(dx, -1, dz), Blocks.CRYING_OBSIDIAN.defaultBlockState(), 2);
		return c;
	}

	public static boolean in(Level l) {
		return l.dimension() == DIM;
	}

	/** 100 au centre, jusqu'à 150 en s'éloignant (un niveau tous les 40 blocs). */
	public static int zoneLevel(BlockPos pos) {
		double d = Math.sqrt((double) pos.getX() * pos.getX() + (double) pos.getZ() * pos.getZ());
		return (int) Math.min(150, 100 + d / 40);
	}

	public static void enter(ServerPlayer p) {
		if (RpgAttachments.get(p).level() < MIN_LEVEL) {
			p.sendOverlayMessage(Component.literal("Il faut être niveau " + MIN_LEVEL + " pour franchir le Plan élémentaire.").withStyle(ChatFormatting.RED));
			return;
		}
		ServerLevel pl = p.level().getServer().getLevel(DIM);
		if (pl == null) {
			p.sendOverlayMessage(Component.literal("Le Plan élémentaire n'est pas chargé sur ce monde.").withStyle(ChatFormatting.RED));
			return;
		}
		if (RpgDims.inInstance(p) || Archipel.in(p.level()) || RoyaumeOmbres.in(p.level()) || AbyssesProfondes.in(p.level()) || com.carlostm2.rpgmod.tower.Abysses.in(p.level())) {
			p.sendOverlayMessage(Component.literal("L'orbe reste éteint ici.").withStyle(ChatFormatting.RED));
			return;
		}
		((AttachmentTarget) p).setAttached(RETURN, p.level().dimension().identifier() + "|" + p.getX() + "|" + p.getY() + "|" + p.getZ());
		var w = (AttachmentTarget) p.level().getServer().overworld();
		BlockPos spot = null;
		Long saved = w.getAttached(LANDING);
		if (saved != null) {
			BlockPos c = BlockPos.of(saved);
			if (!pl.getBlockState(c.below()).isAir() && pl.getBlockState(c).isAir() && pl.getBlockState(c.above()).isAir()) spot = c;
		}
		if (spot == null) spot = Archipel.island(pl, 0, 0, 96);
		if (spot == null) {
			spot = new BlockPos(0, 120, 0);
			for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) pl.setBlock(spot.offset(dx, -1, dz), Blocks.CRYING_OBSIDIAN.defaultBlockState(), 2);
		}
		w.setAttached(LANDING, spot.asLong());
		com.carlostm2.rpgmod.quest.QuestNpcs.ensureYsolde(pl, spot);
		DungeonInstance.tp(p, pl, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
		if (p.level() != pl) {
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Le passage vers le Plan élémentaire a échoué, réessaie.").withStyle(ChatFormatting.RED));
			return;
		}
		com.carlostm2.rpgmod.event.Discoveries.discover(p, "plan_elementaire");
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("L'orbe se brise en lumière : te voici dans le Plan élémentaire.").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Feu, glace, terre et ciel s'y partagent les îles. Réutilise l'orbe pour rentrer ; tomber dans le vide te ramène aussi.")
				.withStyle(ChatFormatting.GRAY));
	}

	public static void leave(ServerPlayer p) {
		if (!in(p.level())) return;
		ServerLevel dest = null;
		double[] r = null;
		String saved = ((AttachmentTarget) p).getAttached(RETURN);
		if (saved != null) {
			try {
				String[] f = saved.split("\\|");
				dest = p.level().getServer().getLevel(ResourceKey.create(Registries.DIMENSION, net.minecraft.resources.Identifier.parse(f[0])));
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
		if (p.level() == dest) ((AttachmentTarget) p).removeAttached(RETURN);
	}

	private static List<EntityType<? extends Mob>> pool;

	private static List<EntityType<? extends Mob>> pool() {
		if (pool == null) pool = List.of(Monsters.LICHE, Monsters.OGRE_DES_COLLINES, Monsters.SPECTRE_DE_GIVRE, Monsters.CHEVALIER_DECHU,
				Monsters.CULTISTE_DU_NEANT, Monsters.ESPRIT_DE_BRAISE, Monsters.ARCHER_SYLVESTRE);
		return pool;
	}

	/** Zone du bestiaire selon le biome : plan_feu, plan_eau, plan_terre ou plan_air. */
	public static String zoneOf(ServerLevel l, BlockPos pos) {
		return switch (l.getBiome(pos).unwrapKey().map(k -> k.identifier().getPath()).orElse("")) {
			case "brasier_primordial" -> "plan_feu";
			case "glacier_eternel" -> "plan_eau";
			case "foret_primordiale" -> "plan_terre";
			default -> "plan_air";
		};
	}

	/** L'Avatar élémentaire : boss du Plan (niveau de zone + 8, 155 au plus), apparaît toutes les 40 à 55 minutes. */
	public static Mob spawnAvatar(ServerLevel pl, BlockPos near) {
		BlockPos spot = Archipel.island(pl, near.getX() + 20, near.getZ() + 20, 80);
		if (spot == null) spot = near;
		String z = zoneOf(pl, spot);
		var own = com.carlostm2.rpgmod.mob.Bestiary.pool(z);
		own.sort(java.util.Comparator.comparingDouble(t -> -com.carlostm2.rpgmod.mob.Bestiary.def(t).hp()));
		EntityType<? extends Mob> type = own.isEmpty() ? Monsters.LICHE : own.get(0);
		ChatFormatting c = switch (z) {
			case "plan_feu" -> ChatFormatting.RED;
			case "plan_eau" -> ChatFormatting.AQUA;
			case "plan_terre" -> ChatFormatting.GREEN;
			default -> ChatFormatting.WHITE;
		};
		Mob m = com.carlostm2.rpgmod.event.WorldEvents.spawnBossAt(pl, spot, type, Math.min(155, zoneLevel(spot) + 8),
				Component.literal("✦ Avatar élémentaire").withStyle(c, ChatFormatting.BOLD), "BOSS DU PLAN ÉLÉMENTAIRE", 10.0);
		if (m != null) {
			m.addTag("rpgmod_avatar");
			m.addTag("rpgmod_avatar_" + z);
			com.carlostm2.rpgmod.rpg.RpgAttachments.setAura(m, switch (zoneOf(pl, spot)) {
					case "plan_feu" -> com.carlostm2.rpgmod.rpg.Element.FEU;
					case "plan_eau" -> com.carlostm2.rpgmod.rpg.Element.EAU;
					case "plan_terre" -> com.carlostm2.rpgmod.rpg.Element.TERRE;
					default -> com.carlostm2.rpgmod.rpg.Element.VENT;
				});
		}
		return m;
	}

	private static void avatarWave(ServerLevel pl, Mob a, boolean telegraph) {
		String z = a.entityTags().stream().filter(t -> t.startsWith("rpgmod_avatar_")).findFirst().orElse("rpgmod_avatar_plan_air").substring(14);
		var particle = switch (z) {
			case "plan_feu" -> net.minecraft.core.particles.ParticleTypes.FLAME;
			case "plan_eau" -> net.minecraft.core.particles.ParticleTypes.SNOWFLAKE;
			case "plan_terre" -> net.minecraft.core.particles.ParticleTypes.COMPOSTER;
			default -> net.minecraft.core.particles.ParticleTypes.CLOUD;
		};
		if (telegraph) {
			pl.sendParticles(particle, a.getX(), a.getY() + 0.3, a.getZ(), 60, 4, 0.2, 4, 0.02);
			return;
		}
		pl.sendParticles(particle, a.getX(), a.getY() + 1, a.getZ(), 120, 6, 1, 6, 0.1);
		for (ServerPlayer p : pl.getEntitiesOfClass(ServerPlayer.class, a.getBoundingBox().inflate(10))) {
			if (p.isCreative() || p.isSpectator()) continue;
			switch (z) {
				case "plan_feu" -> p.igniteForSeconds(4);
				case "plan_eau" -> p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, 60, 2));
				case "plan_terre" -> p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WEAKNESS, 80, 1));
				default -> {
					var d = p.position().subtract(a.position()).normalize();
					p.push(d.x * 1.4, 0.7, d.z * 1.4);
					p.needsSync = true;
				}
			}
		}
	}

	private static void tick(MinecraftServer server) {
		ServerLevel pl = server.getLevel(DIM);
		if (pl == null) return;
		if (server.getTickCount() % 20 == 0) {
			int n = SHRINES.size();
			for (int i = 0; i < n && i < 3; i++) {
				long[] q = SHRINES.poll();
				int cx = ((int) q[0] << 4) + 8, cz = ((int) q[1] << 4) + 8;
				boolean ready = true;
				for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if (!pl.hasChunk((cx >> 4) + dx, (cz >> 4) + dz)) ready = false;
				if (!ready) {
					if (pl.getGameTime() - q[3] < 20 * 120) SHRINES.add(q);
					continue;
				}
				try {
					shrine(pl, cx, cz, RandomSource.create(q[2]));
				} catch (RuntimeException ex) {
					RpgMod.LOGGER.warn("Sanctuaire élémentaire non construit : {}", ex.toString());
				}
			}
		}
		// L'Avatar : une onde de son élément toutes les 5 s (annoncée 1 s avant).
		if (server.getTickCount() % 100 == 80 || server.getTickCount() % 100 == 0)
			for (Mob a : pl.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(-30_000_000, pl.getMinY(), -30_000_000, 30_000_000, 320, 30_000_000),
					m -> m.entityTags().contains("rpgmod_avatar") && m.isAlive() && !pl.players().isEmpty())) avatarWave(pl, a, server.getTickCount() % 100 == 80);
		if (pl.players().isEmpty() || server.getTickCount() % 40 != 0) return;
		RandomSource r = pl.getRandom();
		for (ServerPlayer p : pl.players()) {
			if (p.getY() < pl.getMinY() + 2) {
				leave(p);
				p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOW_FALLING, 200, 0));
				continue;
			}
			if (p.isSpectator() || p.isCreative()) continue;
			int near = pl.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(32), m -> m.entityTags().contains(MOB_TAG)).size();
			if (near >= 10) continue;
			for (int k = 0; k < 2; k++) {
				int x = p.getBlockX() + (r.nextBoolean() ? 1 : -1) * (14 + r.nextInt(14)), z = p.getBlockZ() + (r.nextBoolean() ? 1 : -1) * (14 + r.nextInt(14));
				if (!pl.hasChunk(x >> 4, z >> 4)) continue;
				int y = pl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
				BlockPos spot = new BlockPos(x, y, z);
				if (y <= pl.getMinY() + 4 || !pl.getBlockState(spot.below()).isSolid() || Math.abs(y - p.getBlockY()) > 24) continue;
				// Deux fois sur trois, un monstre de l'élément du biome.
				List<EntityType<? extends Mob>> own = com.carlostm2.rpgmod.mob.Bestiary.pool(zoneOf(pl, spot));
				EntityType<? extends Mob> type = !own.isEmpty() && r.nextInt(3) > 0 ? own.get(r.nextInt(own.size())) : pool().get(r.nextInt(pool().size()));
				Mob m = type.create(pl, EntitySpawnReason.NATURAL);
				if (m == null) continue;
				m.setPos(x + 0.5, y, z + 0.5);
				int lvl = zoneLevel(spot);
				((AttachmentTarget) m).setAttached(MobLevels.LEVEL, lvl);
				MobLevels.apply(m, lvl);
				m.addTag(MOB_TAG);
				// Aura de l'élément du biome : +40 % de résistance à lui, -30 % contre l'élément qui le bat.
				com.carlostm2.rpgmod.rpg.RpgAttachments.setAura(m, switch (zoneOf(pl, spot)) {
					case "plan_feu" -> com.carlostm2.rpgmod.rpg.Element.FEU;
					case "plan_eau" -> com.carlostm2.rpgmod.rpg.Element.EAU;
					case "plan_terre" -> com.carlostm2.rpgmod.rpg.Element.TERRE;
					default -> com.carlostm2.rpgmod.rpg.Element.VENT;
				});
				com.carlostm2.rpgmod.mob.Sizes.roll(m, lvl, r);
				m.setHealth(m.getMaxHealth());
				pl.addFreshEntity(m);
				if (r.nextFloat() < 0.12f) Champions.promote(m, Champions.Affix.values()[r.nextInt(Champions.Affix.values().length)]);
			}
		}
	}

	/** Sanctuaire élémentaire : dalle ronde aux couleurs du biome, quatre obélisques, une vasque et un coffre. */
	public static boolean shrine(ServerLevel l, int cx, int cz, RandomSource r) {
		int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz);
		if (y <= l.getMinY() + 8) return false;
		BlockPos b = new BlockPos(cx, y, cz);
		Block floor = Blocks.POLISHED_BLACKSTONE, accent = Blocks.MAGMA_BLOCK, top = Blocks.FIRE;
		var biome = l.getBiome(b).unwrapKey().map(k -> k.identifier().getPath()).orElse("");
		switch (biome) {
			case "glacier_eternel" -> { floor = Blocks.PACKED_ICE; accent = Blocks.BLUE_ICE; top = Blocks.SEA_LANTERN; }
			case "foret_primordiale" -> { floor = Blocks.MOSSY_STONE_BRICKS; accent = Blocks.MOSS_BLOCK; top = Blocks.FLOWERING_AZALEA; }
			case "cieux_eternels" -> { floor = Blocks.SMOOTH_QUARTZ; accent = Blocks.CALCITE; top = Blocks.END_ROD; }
			default -> { }
		}
		int R = 5;
		for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) {
			if (x * x + z * z > R * R + 2) continue;
			l.setBlock(b.offset(x, -1, z), (x * x + z * z >= (R - 1) * (R - 1) ? accent : floor).defaultBlockState(), 2);
			for (int d = 2; d < 6; d++) if (l.getBlockState(b.offset(x, -d, z)).isAir() && x * x + z * z < (6 - d) * (6 - d)) l.setBlock(b.offset(x, -d, z), floor.defaultBlockState(), 2);
			for (int h = 0; h < 6; h++) l.setBlock(b.offset(x, h, z), Blocks.AIR.defaultBlockState(), 2);
		}
		for (int[] c : new int[][]{{-3, -3}, {3, -3}, {-3, 3}, {3, 3}}) {
			int hgt = 3 + r.nextInt(2);
			for (int h = 0; h < hgt; h++) l.setBlock(b.offset(c[0], h, c[1]), (h == hgt - 1 ? accent : floor).defaultBlockState(), 2);
			l.setBlock(b.offset(c[0], hgt, c[1]), (top == Blocks.FIRE ? Blocks.SOUL_LANTERN : top).defaultBlockState(), 2);
		}
		l.setBlock(b.offset(0, 0, 1), Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState(), 2);
		l.setBlock(b.offset(0, 1, 1), Blocks.AMETHYST_CLUSTER.defaultBlockState(), 2);
		BlockPos chest = b.offset(0, 0, -1);
		l.setBlock(chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH), 2);
		Ruins.fill(l, chest, zoneLevel(b) + 2, r);
		return true;
	}

	/** Orbe élémentaire : entrer dans le Plan élémentaire, ou en revenir. */
	public static class OrbItem extends Item {
		public OrbItem(Properties properties) {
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
