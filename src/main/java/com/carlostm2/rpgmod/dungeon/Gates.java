package com.carlostm2.rpgmod.dungeon;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.mob.Champions;
import com.carlostm2.rpgmod.world.MobLevels;
import com.carlostm2.rpgmod.world.RpgDims;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.List;

/**
 * Portails (inspirés de Solo Leveling) : des failles classées de E à S apparaissent près des joueurs pour un
 * temps limité. On y entre en marchant dedans (avec les joueurs à 10 blocs) : c'est un donjon au niveau de la
 * zone. Un portail toutes les 40 à 60 minutes. Seuls les portails ROUGES (3 %, instables) provoquent une brèche si personne ne les ferme à temps : leurs
 * monstres et leur chef sortent alors dans le monde.
 */
public final class Gates {
	public enum Rank {
		E(0x9FB3C8, 0), D(0x58D68D, 0), C(0x5DADE2, 1), B(0xAF7AC5, 1), A(0xF5B041, 2), S(0xE74C3C, 3);

		public final int color;
		public final int extraRooms;

		Rank(int color, int extraRooms) {
			this.color = color;
			this.extraRooms = extraRooms;
		}
	}

	public static final class Gate {
		public final BlockPos pos;
		public final Rank rank;
		public final int level;
		public final boolean red;
		final Dungeon def;
		final long expires;
		final long breachAt;
		ArmorStand label;
		/** Blocs d'origine sous la faille, remis en place à la fermeture. */
		java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> rift;
		ServerLevel world;
		boolean gone;
		int warned;

		Gate(BlockPos pos, Rank rank, int level, boolean red, Dungeon def, long now) {
			this.pos = pos;
			this.rank = rank;
			this.level = level;
			this.red = red;
			this.def = def;
			this.expires = now + 20 * 60 * 10;
			this.breachAt = now + 20 * 60 * 5;
		}
	}

	public static final String LABEL_TAG = "rpgmod_portail";
	public static final String BREACH_TAG = "rpgmod_breche";
	private static final List<Gate> GATES = new ArrayList<>();
	private static int counter;

	private Gates() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(Gates::tick);
		// Arrêt du serveur : on referme les failles (terrain remis en état) avant que les chunks ne soient sauvés.
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
			for (Gate g : GATES) if (g.world != null) Rift.restore(g.world, g.rift);
		});
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s -> GATES.clear());
		// Étiquettes restées d'une session précédente : on les retire.
		ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
			if (e instanceof ArmorStand a && a.entityTags().contains(LABEL_TAG)) {
				for (Gate g : GATES) if (g.label == a) return;
				a.discard();
			}
		});
	}

	public static List<Gate> active() {
		return List.copyOf(GATES);
	}

	static Rank rankFor(int level, RandomSource r) {
		if (r.nextFloat() < 0.04f) return Rank.S;
		if (level <= 20) return Rank.E;
		if (level <= 40) return Rank.D;
		if (level <= 60) return Rank.C;
		if (level <= 80) return Rank.B;
		return Rank.A;
	}

	private static void tick(MinecraftServer server) {
		ServerLevel ow = server.overworld();
		long now = ow.getGameTime();
		// Apparitions : un portail toutes les 40 à 60 minutes, près d'un joueur tiré au sort (hors instance).
		long nextSpawn = com.carlostm2.rpgmod.event.WorldClock.next(ow, "portail", 40, 60);
		if (now >= nextSpawn) {
			com.carlostm2.rpgmod.event.WorldClock.reschedule(ow, "portail", 40, 60);
			List<ServerPlayer> candidates = new ArrayList<>();
			for (ServerPlayer p : ow.players()) if (!RpgDims.inInstance(p) && !p.isSpectator()) candidates.add(p);
			if (!candidates.isEmpty()) spawnNear(ow, candidates.get(ow.getRandom().nextInt(candidates.size())));
		}
		if (server.getTickCount() % 5 != 0) return;
		for (Gate g : new ArrayList<>(GATES)) {
			if (g.gone) {
				GATES.remove(g);
				continue;
			}
			particles(ow, g);
			// Entrée : un joueur marche dans le portail.
			for (ServerPlayer p : ow.players()) {
				if (p.isSpectator() || p.distanceToSqr(g.pos.getX() + 0.5, g.pos.getY() + 1, g.pos.getZ() + 0.5) > 1.6) continue;
				if (RpgDims.inInstance(p)) continue;
				if (Dungeons.start(p, g.def, () -> {
					for (ServerPlayer q : p.level().getServer().getPlayerList().getPlayers()) {
						if (Dungeons.partyOf(q) != null && Dungeons.partyOf(q).def == g.def) {
							com.carlostm2.rpgmod.net.Ui.say(q, Component.literal("Portail de rang " + g.rank + " refermé.").withStyle(ChatFormatting.GOLD));
						}
					}
				})) {
					close(g);
					break;
				}
			}
			if (g.gone) continue;
			if (g.red) {
				long left = g.breachAt - now;
				if (left < 20 * 120 && g.warned == 0 || left < 20 * 30 && g.warned == 1) {
					g.warned++;
					announce(ow, g, Component.literal("⚠ Le portail rouge de rang " + g.rank + " en " + g.pos.getX() + " " + g.pos.getY() + " " + g.pos.getZ()
							+ " devient instable : brèche dans " + (left / 20) + " s !").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
				}
				if (left <= 0) {
					breach(ow, g);
					continue;
				}
			}
			if (now > g.expires) {
				announce(ow, g, Component.literal("Le portail de rang " + g.rank + " s'est refermé de lui-même.").withStyle(ChatFormatting.GRAY));
				close(g);
			}
		}
	}

	/** Crée un portail à 16-32 blocs du joueur. */
	static Gate spawnNear(ServerLevel l, ServerPlayer p) {
		RandomSource r = l.getRandom();
		for (int tries = 0; tries < 6; tries++) {
			double ang = r.nextDouble() * Math.PI * 2, d = 16 + r.nextInt(17);
			int x = (int) Math.floor(p.getX() + Math.cos(ang) * d), z = (int) Math.floor(p.getZ() + Math.sin(ang) * d);
			if (!l.hasChunk(x >> 4, z >> 4)) continue;
			int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
			BlockPos pos = new BlockPos(x, y, z);
			if (!l.getFluidState(pos.below()).isEmpty() || !l.getBlockState(pos).isAir()) continue;
			int lvl = MobLevels.zoneLevel(l, pos);
			Rank rank = rankFor(lvl, r);
			boolean red = rank.ordinal() >= Rank.D.ordinal() && r.nextFloat() < 0.03f;
			return create(l, pos, lvl, rank, red);
		}
		return null;
	}

	/** Crée un portail (public pour les tests). */
	public static Gate create(ServerLevel l, BlockPos pos, int zoneLevel, Rank rank, boolean red) {
		int level = Math.min(com.carlostm2.rpgmod.rpg.Progression.MAX_LEVEL, rank == Rank.S ? zoneLevel + 8 : zoneLevel);
		Dungeon base = null;
		for (Dungeon d : Dungeons.all()) if (!d.story() && (base == null || Math.abs(d.level() - level) < Math.abs(base.level() - level))) base = d;
		String name = (red ? "Portail rouge" : "Portail") + " de rang " + rank;
		Dungeon def = new Dungeon("portail_" + (counter++), name, level, false, base.theme(), base.rooms() + rank.extraRooms,
				base.mobs(), base.boss(), base.bossName() + (rank == Rank.S ? " l'Éveillé" : ""),
				"Une faille s'est ouverte dans le monde. Ce qui vit de l'autre côté ne devrait pas exister ici.");
		Gate g = new Gate(pos, rank, level, red, def, l.getGameTime());
		ArmorStand a = net.minecraft.world.entity.EntityTypes.ARMOR_STAND.create(l, EntitySpawnReason.TRIGGERED);
		if (a != null) {
			a.setPos(pos.getX() + 0.5, pos.getY() + 2.6, pos.getZ() + 0.5);
			a.setInvisible(true);
			a.setNoGravity(true);
			a.setCustomName(Component.literal("⟐ " + name + " ⟐").withStyle(st -> st.withColor(red ? 0xFF3030 : rank.color).withBold(true))
					.append(Component.literal("  Niv. " + level).withStyle(ChatFormatting.GRAY)));
			a.setCustomNameVisible(true);
			a.addTag(LABEL_TAG);
			g.label = a;
			l.addFreshEntity(a);
		}
		try {
			g.world = l;
			g.rift = Rift.build(l, pos, rank, red);
		} catch (RuntimeException e) {
			com.carlostm2.rpgmod.RpgMod.LOGGER.warn("Faille du portail : {}", e.toString());
		}
		GATES.add(g);
		l.playSound(null, pos, SoundEvents.PORTAL_TRIGGER, SoundSource.AMBIENT, 1.2f, 0.6f);
		announce(l, g, Component.literal((red ? "⚠ Un portail ROUGE" : "Un portail") + " de rang " + rank + " (niv. " + level + ") s'est ouvert en "
				+ pos.getX() + " " + pos.getY() + " " + pos.getZ() + (red ? ". Fermez-le avant la brèche !" : ".")).withStyle(red ? ChatFormatting.RED : ChatFormatting.LIGHT_PURPLE));
		return g;
	}

	private static void announce(ServerLevel l, Gate g, Component msg) {
		for (ServerPlayer p : l.players()) if (p.blockPosition().distSqr(g.pos) < 300 * 300) com.carlostm2.rpgmod.net.Ui.say(p, msg);
	}

	private static void particles(ServerLevel l, Gate g) {
		int color = g.red ? 0xFF2020 : g.rank.color;
		DustParticleOptions dust = new DustParticleOptions(color, 1.4f);
		double cx = g.pos.getX() + 0.5, cy = g.pos.getY() + 1.3, cz = g.pos.getZ() + 0.5;
		long t = l.getGameTime();
		for (int i = 0; i < 16; i++) {
			double a = i * Math.PI / 8 + t * 0.05;
			l.sendParticles(dust, cx + Math.cos(a) * 1.0, cy + Math.sin(a) * 1.5, cz, 1, 0, 0, 0, 0);
		}
		l.sendParticles(g.red ? ParticleTypes.CRIMSON_SPORE : ParticleTypes.PORTAL, cx, cy, cz, 6, 0.3, 0.8, 0.3, 0.3);
		if (t % 40 == 0) l.playSound(null, g.pos, SoundEvents.PORTAL_AMBIENT, SoundSource.AMBIENT, 0.4f, 0.8f);
	}

	static void close(Gate g) {
		g.gone = true;
		if (g.world != null) Rift.restore(g.world, g.rift);
		if (g.label != null) g.label.discard();
	}

	/** Brèche : les monstres du portail et leur chef sortent dans le monde. */
	public static int breach(ServerLevel l, Gate g) {
		close(g);
		RandomSource r = l.getRandom();
		announce(l, g, Component.literal("☠ BRÈCHE ! Les monstres du portail de rang " + g.rank + " envahissent la zone !")
				.withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
		l.playSound(null, g.pos, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 2f, 0.6f);
		l.sendParticles(ParticleTypes.EXPLOSION_EMITTER, g.pos.getX() + 0.5, g.pos.getY() + 1, g.pos.getZ() + 0.5, 1, 0, 0, 0, 0);
		int n = 6 + g.rank.ordinal() * 3, spawned = 0;
		for (int i = 0; i <= n; i++) {
			boolean boss = i == n;
			EntityType<? extends Mob> type = boss ? g.def.boss().get() : g.def.mobs().get(r.nextInt(g.def.mobs().size())).get();
			Mob m = type.create(l, EntitySpawnReason.MOB_SUMMONED);
			if (m == null) continue;
			int x = g.pos.getX() + r.nextInt(9) - 4, z = g.pos.getZ() + r.nextInt(9) - 4;
			m.setPos(x + 0.5, l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z + 0.5);
			int lvl = boss ? Math.min(com.carlostm2.rpgmod.rpg.Progression.MAX_LEVEL, g.level + 2) : g.level;
			((AttachmentTarget) m).setAttached(MobLevels.LEVEL, lvl);
			MobLevels.apply(m, lvl);
			m.setHealth(m.getMaxHealth());
			m.addTag(BREACH_TAG);
			m.setPersistenceRequired();
			l.addFreshEntity(m);
			if (boss) {
				Champions.promote(m, Champions.Affix.values()[r.nextInt(Champions.Affix.values().length)]);
				m.setCustomName(Component.literal(g.def.bossName()).withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
			}
			spawned++;
		}
		RpgMod.LOGGER.info("Brèche du portail de rang {} en {} : {} monstres", g.rank, g.pos, spawned);
		return spawned;
	}

	static boolean isOverworld(Level l) {
		return l.dimension() == Level.OVERWORLD;
	}
}
