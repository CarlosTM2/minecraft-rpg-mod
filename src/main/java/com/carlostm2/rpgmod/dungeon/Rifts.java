package com.carlostm2.rpgmod.dungeon;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.mob.Champions;
import com.carlostm2.rpgmod.rpg.Progression;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.world.MobLevels;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Failles : événement mondial. Toutes les 30 à 45 minutes (si quelqu'un joue), une faille s'ouvre à 40-70 blocs d'un
 * joueur au hasard ; tout le serveur est prévenu (coordonnées). Quand un joueur s'en approche, trois vagues de monstres
 * en sortent, puis le Gardien de la faille (un champion). La refermer laisse un coffre et récompense tous ceux qui ont
 * combattu à moins de 48 blocs. Sans visiteur, elle se referme seule au bout de 10 minutes.
 */
public final class Rifts {
	static final String TAG = "rpgmod_faille";
	static final int WAVES = 3;
	static final long LIFETIME = 20L * 60 * 10;
	private static final List<Rift> RIFTS = new ArrayList<>();
	private static long next = -1;

	private Rifts() {
	}

	public static final class Rift {
		final ServerLevel level;
		public final BlockPos centre;
		final Map<BlockPos, BlockState> saved = new LinkedHashMap<>();
		/** État posé par la faille : on ne restaure que les blocs restés tels quels. */
		final Map<BlockPos, BlockState> placed = new java.util.HashMap<>();
		final List<Mob> alive = new ArrayList<>();
		final Set<UUID> fighters = new HashSet<>();
		final ServerBossEvent bar;
		final long opened;
		int wave = 0, pause = 40, mobLevel;
		boolean started, closed, showcase;
		long closedAt;

		Rift(ServerLevel level, BlockPos centre) {
			this.level = level;
			this.centre = centre;
			this.opened = level.getGameTime();
			this.mobLevel = Math.max(1, MobLevels.zoneLevel(level, centre));
			bar = new ServerBossEvent(UUID.randomUUID(), Component.literal("Faille dimensionnelle"), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
		}

		public int wave() {
			return wave;
		}

		public int aliveCount() {
			alive.removeIf(m -> !m.isAlive());
			return alive.size();
		}
	}

	public static void init() {
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(Rifts::tick);
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPING.register(srv -> {
			for (Rift r : new ArrayList<>(RIFTS)) remove(r);
			next = -1; // État propre à la partie : rien ne passe d'un monde à l'autre.
		});
	}

	public static List<Rift> active() {
		return RIFTS;
	}

	// ------------------------------------------------------------------ ouverture

	/** Ouvre une faille à 40-70 blocs du joueur. */
	public static Rift openNear(ServerPlayer p) {
		ServerLevel l = (ServerLevel) p.level();
		var r = p.getRandom();
		for (int tries = 0; tries < 12; tries++) {
			double a = r.nextDouble() * Math.PI * 2;
			int d = 40 + r.nextInt(31);
			int x = p.getBlockX() + (int) Math.round(Math.cos(a) * d);
			int z = p.getBlockZ() + (int) Math.round(Math.sin(a) * d);
			if (!nearTown(l, x, z)) return open(l, x, z);
		}
		return null; // 12 refus : pas de faille cette fois
	}

	/** Jamais dans la capitale et ses abords (bâtiments de la région) : à moins de 230 blocs du centre. */
	public static boolean nearTown(ServerLevel l, int x, int z) {
		var c = com.carlostm2.rpgmod.world.Region.center;
		if (c == null) {
			// après un redémarrage : la position sauvegardée de la capitale
			c = com.carlostm2.rpgmod.event.Discoveries.place(l, "capitale");
		}
		if (c == null) return false;
		double dx = x - c.getX(), dz = z - c.getZ();
		return dx * dx + dz * dz < 230 * 230;
	}

	public static Rift open(ServerLevel l, int x, int z) {
		l.getChunk(x >> 4, z >> 4);
		int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		Rift rift = new Rift(l, new BlockPos(x, y, z));
		build(rift);
		RIFTS.add(rift);
		Component msg = Component.literal("⚠ Une faille dimensionnelle s'est ouverte en " + x + ", " + z + " (niveau " + rift.mobLevel + ") ! Refermez-la avant 10 minutes.")
				.withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD);
		for (ServerPlayer p : l.getServer().getPlayerList().getPlayers()) {
			com.carlostm2.rpgmod.net.Ui.say(p, msg);
			if (p.level() == l) p.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.WITHER_SPAWN),
					SoundSource.HOSTILE, p.getX(), p.getY(), p.getZ(), 0.4f, 1.6f, l.getRandom().nextLong()));
		}
		RpgMod.LOGGER.info("Faille ouverte en {} (niveau {})", rift.centre, rift.mobLevel);
		return rift;
	}

	/** Faille de vitrine (captures) : ne s'éveille pas, ne se referme pas, n'est pas annoncée. */
	public static Rift showcase(ServerLevel l, int x, int z) {
		l.getChunk(x >> 4, z >> 4);
		int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		Rift rift = new Rift(l, new BlockPos(x, y, z));
		rift.showcase = true;
		build(rift);
		RIFTS.add(rift);
		return rift;
	}

	private static void put(Rift r, BlockPos p, BlockState st) {
		// Jamais sur un bloc à données (coffre, four, panneau…) : son contenu ne serait pas restauré.
		if (r.level.getBlockEntity(p) != null) return;
		if (!r.saved.containsKey(p)) r.saved.put(p.immutable(), r.level.getBlockState(p));
		r.level.setBlock(p, st, 3);
		r.placed.put(p.immutable(), r.level.getBlockState(p));
	}

	/** Cercle de pierre fissurée, quatre aiguilles d'obsidienne pleureuse, sol corrompu. */
	private static void build(Rift r) {
		BlockPos c = r.centre;
		for (int dx = -5; dx <= 5; dx++)
			for (int dz = -5; dz <= 5; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d > 5.4) continue;
				BlockPos g = c.offset(dx, -1, dz);
				for (int k = 0; k <= 5; k++) {
					BlockPos up = c.offset(dx, k, dz);
					if (!r.level.getBlockState(up).isAir()) put(r, up, Blocks.AIR.defaultBlockState());
				}
				double n = Math.abs(Math.sin(dx * 1.7 + dz * 2.3));
				put(r, g, d < 1.6 ? Blocks.CRYING_OBSIDIAN.defaultBlockState()
						: d < 3.6 ? (n < 0.4 ? Blocks.CRACKED_DEEPSLATE_TILES : Blocks.BLACKSTONE).defaultBlockState()
						: (n < 0.5 ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK).defaultBlockState());
			}
		int[][] spikes = {{3, 3, 4}, {-3, 3, 3}, {3, -3, 3}, {-3, -3, 5}};
		for (int[] s : spikes)
			for (int k = 0; k < s[2]; k++) put(r, c.offset(s[0], k, s[1]), (k == s[2] - 1 ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN).defaultBlockState());
		put(r, c.offset(0, 0, 0), Blocks.AIR.defaultBlockState());
	}

	// ------------------------------------------------------------------ déroulement

	private static void tick(MinecraftServer srv) {
		ServerLevel ow = srv.overworld();
		long now = ow.getGameTime();
		if (next < 0) next = now + 20L * 60 * (30 + ow.getRandom().nextInt(16));
		if (now >= next && RIFTS.isEmpty() && !ow.players().isEmpty() && !Arena.active()) {
			next = now + 20L * 60 * (30 + ow.getRandom().nextInt(16));
			var ps = new ArrayList<ServerPlayer>();
			// pas pour un joueur en pleine capitale : la faille s'ouvrirait forcément trop près
			for (ServerPlayer p : ow.players()) if (!nearTown(ow, p.getBlockX(), p.getBlockZ())) ps.add(p);
			if (!ps.isEmpty()) openNear(ps.get(ow.getRandom().nextInt(ps.size())));
		}
		for (Rift r : new ArrayList<>(RIFTS)) tickRift(r);
	}

	private static List<ServerPlayer> near(Rift r, double dist) {
		List<ServerPlayer> out = new ArrayList<>();
		for (ServerPlayer p : r.level.players())
			if (p.isAlive() && !p.isSpectator() && p.distanceToSqr(r.centre.getX() + 0.5, r.centre.getY(), r.centre.getZ() + 0.5) < dist * dist) out.add(p);
		return out;
	}

	private static void tickRift(Rift r) {
		ServerLevel l = r.level;
		long now = l.getGameTime();
		if (r.closed) {
			if (now - r.closedAt > 20L * 120) remove(r);
			return;
		}
		// tourbillon de particules
		if (now % 4 == 0) {
			double t = now * 0.15;
			for (int i = 0; i < 6; i++) {
				double a = t + i * Math.PI / 3, rad = 0.8 + 0.3 * Math.sin(t + i);
				l.sendParticles(ParticleTypes.REVERSE_PORTAL, r.centre.getX() + 0.5 + Math.cos(a) * rad, r.centre.getY() + 1.2 + i * 0.25,
						r.centre.getZ() + 0.5 + Math.sin(a) * rad, 2, 0.05, 0.05, 0.05, 0.02);
			}
			l.sendParticles(ParticleTypes.WITCH, r.centre.getX() + 0.5, r.centre.getY() + 1.5, r.centre.getZ() + 0.5, 3, 0.3, 0.6, 0.3, 0.01);
		}
		List<ServerPlayer> close = near(r, 48);
		for (ServerPlayer p : l.players()) {
			boolean in = close.contains(p);
			if (in && !r.bar.getPlayers().contains(p)) r.bar.addPlayer(p);
			if (!in && r.bar.getPlayers().contains(p)) r.bar.removePlayer(p);
		}
		if (!r.started) {
			r.bar.setProgress(1f - (now - r.opened) / (float) LIFETIME);
			if (now - r.opened > LIFETIME && !r.showcase) {
				for (ServerPlayer p : l.getServer().getPlayerList().getPlayers())
					com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("La faille s'est refermée d'elle-même.").withStyle(ChatFormatting.GRAY));
				remove(r);
				return;
			}
			if (!near(r, 20).isEmpty() && !r.showcase) {
				r.started = true;
				for (ServerPlayer p : near(r, 20)) r.mobLevel = Math.max(r.mobLevel, Math.min(Progression.MAX_LEVEL, RpgAttachments.get(p).level()));
			}
			return;
		}
		for (ServerPlayer p : close) r.fighters.add(p.getUUID());
		if (r.wave > 0) {
			int left = r.aliveCount();
			r.bar.setProgress(Math.min(1f, left / (float) Math.max(1, size(r, close.size()))));
			if (left > 0) return;
			if (r.wave > WAVES) {
				closeWon(r);
				return;
			}
		}
		if (--r.pause > 0) return;
		r.wave++;
		r.pause = 40;
		spawnWave(r, close);
	}

	static int size(Rift r, int players) {
		return r.wave > WAVES ? 1 : 4 + 2 * r.wave + 2 * Math.max(0, players - 1);
	}

	/** Force la vague suivante (autotest). */
	public static void nextWave(Rift r) {
		r.started = true;
		r.pause = 0;
		tickRift(r);
	}

	public static void clearWave(Rift r) {
		for (Mob m : r.alive) m.discard();
		r.alive.clear();
	}

	@SuppressWarnings("unchecked")
	private static List<EntityType<? extends Mob>> pool() {
		List<EntityType<? extends Mob>> out = new ArrayList<>();
		for (var e : com.carlostm2.rpgmod.mob.Bestiary.all().entrySet()) {
			var k = e.getKey().kind();
			if (e.getKey().weight() <= 0) continue;
			if (k == com.carlostm2.rpgmod.mob.Bestiary.Kind.ZOMBIE || k == com.carlostm2.rpgmod.mob.Bestiary.Kind.SKELETON
					|| k == com.carlostm2.rpgmod.mob.Bestiary.Kind.SPIDER || k == com.carlostm2.rpgmod.mob.Bestiary.Kind.VINDICATOR)
				out.add(e.getValue());
		}
		return out;
	}

	private static void spawnWave(Rift r, List<ServerPlayer> ps) {
		ServerLevel l = r.level;
		var types = pool();
		if (types.isEmpty()) return;
		java.util.Random rnd = new java.util.Random(l.getGameTime() ^ r.centre.asLong());
		boolean guardian = r.wave > WAVES;
		int n = size(r, ps.size());
		r.bar.setName(Component.literal(guardian ? "Le Gardien de la faille" : "Faille — vague " + r.wave + "/" + WAVES).withStyle(ChatFormatting.BOLD));
		EntityType<? extends Mob> type = types.get(rnd.nextInt(types.size()));
		for (int i = 0; i < n; i++) {
			Mob m = (i % 2 == 0 ? type : types.get(rnd.nextInt(types.size()))).create(l, EntitySpawnReason.EVENT);
			if (m == null) continue;
			double a = rnd.nextDouble() * Math.PI * 2;
			double x = r.centre.getX() + 0.5 + Math.cos(a) * 2, z = r.centre.getZ() + 0.5 + Math.sin(a) * 2;
			m.setPos(x, r.centre.getY() + 0.1, z);
			int lv = guardian ? Math.min(Progression.MAX_LEVEL, r.mobLevel + 5) : r.mobLevel;
			((AttachmentTarget) m).setAttached(MobLevels.LEVEL, lv);
			MobLevels.apply(m, lv);
			m.setHealth(m.getMaxHealth());
			m.addTag(TAG);
			m.setPersistenceRequired();
			l.addFreshEntity(m);
			if (guardian) {
				Champions.promote(m, Champions.Affix.values()[rnd.nextInt(Champions.Affix.values().length)]);
				m.setCustomName(Component.literal("Gardien de la faille").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
				m.setCustomNameVisible(true);
			}
			if (!ps.isEmpty()) m.setTarget(ps.get(i % ps.size()));
			r.alive.add(m);
			l.sendParticles(ParticleTypes.PORTAL, x, r.centre.getY() + 1, z, 20, 0.3, 0.6, 0.3, 0.4);
		}
		l.playSound(null, r.centre, guardian ? SoundEvents.WITHER_SPAWN : SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, guardian ? 1.2f : 2f, 0.6f);
	}

	private static void closeWon(Rift r) {
		ServerLevel l = r.level;
		r.closed = true;
		r.closedAt = l.getGameTime();
		r.bar.removeAllPlayers();
		// le coffre reste : il n'est pas dans les blocs à restaurer
		r.saved.remove(r.centre);
		l.setBlock(r.centre, Blocks.CHEST.defaultBlockState(), 3);
		for (int k = 0; k < 2; k++) com.carlostm2.rpgmod.world.Ruins.fill(l, r.centre, r.mobLevel + 2, l.getRandom());
		com.carlostm2.rpgmod.mob.Mimics.unmark(l, r.centre);
		l.sendParticles(ParticleTypes.END_ROD, r.centre.getX() + 0.5, r.centre.getY() + 1.5, r.centre.getZ() + 0.5, 80, 1.5, 1.5, 1.5, 0.15);
		l.playSound(null, r.centre, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 2f, 1f);
		for (UUID u : r.fighters) {
			ServerPlayer p = l.getServer().getPlayerList().getPlayer(u);
			if (p == null) continue;
			int xp = Progression.xpToNext(Math.max(1, r.mobLevel)) / 6;
			Progression.addXp(p, xp);
			com.carlostm2.rpgmod.item.Economy.give(p, Math.round(30 + r.mobLevel * r.mobLevel));
			if (p.getRandom().nextFloat() < 0.2f) {
				ItemStack egg = new ItemStack(com.carlostm2.rpgmod.item.Pets.OEUF_MYSTERE);
				if (!p.getInventory().add(egg) && !egg.isEmpty()) p.spawnAtLocation(l, egg);
			}
			com.carlostm2.rpgmod.title.Titles.count(p, "failles", 1);
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✦ Faille refermée ! +" + xp + " XP et des pièces ; un coffre est apparu en son cœur.").withStyle(ChatFormatting.LIGHT_PURPLE));
		}
		for (ServerPlayer p : l.getServer().getPlayerList().getPlayers())
			if (!r.fighters.contains(p.getUUID())) com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("La faille a été refermée.").withStyle(ChatFormatting.GRAY));
	}

	/** Retire la faille : monstres, barre, et restaure le terrain (sauf le coffre). */
	public static void remove(Rift r) {
		RIFTS.remove(r);
		r.bar.removeAllPlayers();
		for (Mob m : r.alive) if (m.isAlive()) m.discard();
		var list = new ArrayList<>(r.saved.entrySet());
		java.util.Collections.reverse(list);
		for (var e : list) {
			BlockState mine = r.placed.get(e.getKey());
			if (mine == null || r.level.getBlockState(e.getKey()) == mine) r.level.setBlock(e.getKey(), e.getValue(), 3);
		}
		r.saved.clear();
		r.placed.clear();
	}
}
