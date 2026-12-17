package com.carlostm2.rpgmod.dungeon;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.item.Material;
import com.carlostm2.rpgmod.item.Materials;
import com.carlostm2.rpgmod.mob.Champions;
import com.carlostm2.rpgmod.mob.Monsters;
import com.carlostm2.rpgmod.rpg.Element;
import com.carlostm2.rpgmod.rpg.Progression;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.world.MobLevels;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Épreuve des Éléments, au cœur du Temple des Éléments (contenu de fin de jeu, niveau 150 et plus).
 * <p>
 * On l'active en touchant l'autel (pierre d'aimant sous le cristal d'améthyste). Sept vagues suivent, une par pilier
 * d'élément, dans un ordre tiré au sort : les monstres de l'élément surgissent au pied de son pilier, avec un champion
 * dont le pouvoir correspond à l'élément. Chaque pilier vaincu reste allumé. Puis l'Avatar des Éléments descend du
 * cristal : il change d'élément toutes les 12 secondes (6 en rage) et ses attaques changent avec lui.
 * <p>
 * Récompense par participant : matériaux d'Ascension du palier de son niveau, cristaux élémentaires, or, et les titres
 * « Élu des Éléments » (1 victoire) et « Maître des Sept » (10). Une épreuve par joueur toutes les 20 minutes.
 */
public final class ElementTrial {
	private ElementTrial() {
	}

	public static final int MIN_LEVEL = 150, PILLAR_R = 9;
	public static final String TAG = "rpgmod_epreuve";
	static final long COOLDOWN = 20 * 60 * 20, TIME_LIMIT = 15 * 60 * 20;

	private static final List<Run> RUNS = new ArrayList<>();
	private static final Map<UUID, Long> LAST = new HashMap<>();

	/** Monstres de chaque élément (même ordre que {@link Element}) et pouvoir de leur champion. */
	public static EntityType<? extends Mob>[] mobsOf(Element e) {
		return mobs(e);
	}

	@SuppressWarnings("unchecked")
	static EntityType<? extends Mob>[] mobs(Element e) {
		return switch (e) {
			case FEU -> new EntityType[]{Monsters.ESPRIT_DE_BRAISE, Monsters.BETE_DES_BADLANDS};
			case EAU -> new EntityType[]{Monsters.SPECTRE_DE_GIVRE, Monsters.SORCIERE_DES_MARAIS, Monsters.GOULE_DES_MARAIS};
			case VENT -> new EntityType[]{Monsters.ARCHER_SYLVESTRE, Monsters.BRIGAND_DES_STEPPES};
			case TERRE -> new EntityType[]{Monsters.OGRE_DES_COLLINES, Monsters.BETE_DES_BADLANDS};
			case FOUDRE -> new EntityType[]{Monsters.BRIGAND_DES_STEPPES, Monsters.CHEVALIER_DECHU};
			case LUMIERE -> new EntityType[]{Monsters.CHEVALIER_DECHU, Monsters.ARCHER_SYLVESTRE};
			case OMBRE -> new EntityType[]{Monsters.CULTISTE_DU_NEANT, Monsters.LICHE};
		};
	}

	static Champions.Affix affix(Element e) {
		return switch (e) {
			case FEU -> Champions.Affix.EXPLOSIF;
			case EAU -> Champions.Affix.GLACIAL;
			case VENT -> Champions.Affix.VELOCE;
			case TERRE -> Champions.Affix.BLINDE;
			case FOUDRE -> Champions.Affix.FOUDROYANT;
			case LUMIERE -> Champions.Affix.VAMPIRIQUE;
			case OMBRE -> Champions.Affix.INVOCATEUR;
		};
	}

	/** Position du pilier k (même géométrie que {@link com.carlostm2.rpgmod.world.Temple}). */
	public static BlockPos pillar(BlockPos altar, int k) {
		double a = k * Math.PI * 2 / 7 + Math.PI / 14;
		return altar.offset((int) Math.round(Math.cos(a) * PILLAR_R), 0, (int) Math.round(Math.sin(a) * PILLAR_R));
	}

	/** Une épreuve en cours. */
	public static final class Run {
		final ServerLevel level;
		final BlockPos altar;
		final List<UUID> players = new ArrayList<>();
		final List<Element> order = new ArrayList<>(List.of(Element.values()));
		final List<Mob> alive = new ArrayList<>();
		final ServerBossEvent bar;
		final int mobLevel;
		int wave = -1, pause = 60, away;
		long started;
		Mob avatar;
		boolean over;

		Run(ServerLevel level, BlockPos altar, List<ServerPlayer> ps, int mobLevel) {
			this.level = level;
			this.altar = altar;
			this.mobLevel = mobLevel;
			for (ServerPlayer p : ps) players.add(p.getUUID());
			Collections.shuffle(order, new java.util.Random(level.getGameTime() ^ altar.asLong()));
			bar = new ServerBossEvent(UUID.randomUUID(), Component.literal("Épreuve des Éléments"), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
			started = level.getGameTime();
		}

		public int wave() {
			return wave;
		}

		public int aliveCount() {
			alive.removeIf(m -> !m.isAlive());
			return alive.size();
		}

		List<ServerPlayer> online() {
			List<ServerPlayer> out = new ArrayList<>();
			for (UUID u : players) {
				ServerPlayer p = level.getServer().getPlayerList().getPlayer(u);
				if (p != null && p.level() == level) out.add(p);
			}
			return out;
		}
	}

	public static void init() {
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(ElementTrial::tick);
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPING.register(srv -> {
			for (Run r : new ArrayList<>(RUNS)) end(r, false, null);
			RUNS.clear();
		});
		net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, lvl, hand, hit) -> {
			if (lvl.isClientSide() || !(player instanceof ServerPlayer sp) || !(lvl instanceof ServerLevel sl) || sp.isSpectator()) return InteractionResult.PASS;
			BlockPos pos = hit.getBlockPos();
			if (!sl.getBlockState(pos).is(Blocks.LODESTONE) || !sl.getBlockState(pos.above()).is(Blocks.AMETHYST_CLUSTER)) return InteractionResult.PASS;
			if (hand != net.minecraft.world.InteractionHand.MAIN_HAND) return InteractionResult.SUCCESS;
			tryStart(sp, sl, pos);
			return InteractionResult.SUCCESS;
		});
	}

	/** Le joueur touche l'autel. */
	public static void tryStart(ServerPlayer sp, ServerLevel l, BlockPos altar) {
		int lvl = RpgAttachments.get(sp).level();
		if (lvl < MIN_LEVEL) {
			msg(sp, "Le cristal reste muet. Il faut être niveau " + MIN_LEVEL + " pour l'Épreuve des Éléments.", ChatFormatting.GRAY);
			return;
		}
		for (Run r : RUNS) if (r.level == l && r.altar.distSqr(altar) < 64 * 64) {
			msg(sp, "Une épreuve est déjà en cours ici.", ChatFormatting.GRAY);
			return;
		}
		long last = LAST.getOrDefault(sp.getUUID(), Long.MIN_VALUE / 2), now = l.getGameTime();
		if (now - last < COOLDOWN) {
			msg(sp, "Les éléments se reposent encore (" + ((COOLDOWN - (now - last)) / 1200 + 1) + " min).", ChatFormatting.GRAY);
			return;
		}
		List<ServerPlayer> ps = new ArrayList<>();
		int top = lvl;
		for (ServerPlayer o : l.players())
			if (o.distanceToSqr(altar.getX() + 0.5, altar.getY(), altar.getZ() + 0.5) < 20 * 20 && !o.isSpectator()
					&& RpgAttachments.get(o).level() >= MIN_LEVEL && now - LAST.getOrDefault(o.getUUID(), Long.MIN_VALUE / 2) >= COOLDOWN) {
				ps.add(o);
				top = Math.max(top, RpgAttachments.get(o).level());
			}
		if (!ps.contains(sp)) ps.add(sp);
		start(l, altar, ps, Math.min(Progression.MAX_LEVEL, Math.max(MIN_LEVEL, top)));
	}

	/** Lance l'épreuve (aussi utilisé par l'autotest). */
	public static Run start(ServerLevel l, BlockPos altar, List<ServerPlayer> ps, int mobLevel) {
		Run r = new Run(l, altar, ps, mobLevel);
		RUNS.add(r);
		for (ServerPlayer p : ps) {
			LAST.put(p.getUUID(), l.getGameTime());
			r.bar.addPlayer(p);
			title(p, "Épreuve des Éléments", "Sept piliers, sept vagues, puis l'Avatar", ChatFormatting.LIGHT_PURPLE);
		}
		l.playSound(null, altar, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 3f, 0.6f);
		l.sendParticles(ParticleTypes.END_ROD, altar.getX() + 0.5, altar.getY() + 4, altar.getZ() + 0.5, 80, 1, 2, 1, 0.1);
		RpgMod.LOGGER.info("Épreuve des Éléments lancée en {} ({} joueurs, niveau {})", altar, ps.size(), mobLevel);
		return r;
	}

	/** Force la vague suivante (autotest). */
	public static void nextWave(Run r) {
		r.pause = 0;
		tickRun(r);
	}

	public static void abort(Run r) {
		end(r, false, "L'épreuve est interrompue.");
	}

	private static void tick(MinecraftServer srv) {
		for (Run r : new ArrayList<>(RUNS)) tickRun(r);
	}

	private static void tickRun(Run r) {
		if (r.over) return;
		ServerLevel l = r.level;
		List<ServerPlayer> ps = r.online();
		// Abandon : tous partis ou morts depuis 30 s, ou temps écoulé.
		boolean present = false;
		for (ServerPlayer p : ps) if (p.isAlive() && p.distanceToSqr(r.altar.getX(), r.altar.getY(), r.altar.getZ()) < 48 * 48) present = true;
		r.away = present ? 0 : r.away + 1;
		if (r.away > 600 || l.getGameTime() - r.started > TIME_LIMIT) {
			end(r, false, "L'Épreuve des Éléments échoue : les éléments se dispersent.");
			return;
		}
		// Piliers vaincus : colonne de poussière à leur couleur.
		if (l.getGameTime() % 10 == 0)
			for (int k = 0; k < Math.min(r.wave, 7); k++) {
				Element e = r.order.get(k);
				BlockPos pp = pillar(r.altar, e.ordinal());
				l.sendParticles(new DustParticleOptions(e.color, 1.4f), pp.getX() + 0.5, pp.getY() + 3.5, pp.getZ() + 0.5, 6, 0.25, 1.6, 0.25, 0);
			}
		if (r.wave >= 7) {
			// Phase de l'Avatar.
			if (r.avatar == null) {
				if (--r.pause > 0) return;
				spawnAvatar(r);
				return;
			}
			r.bar.setProgress(Math.max(0, r.avatar.getHealth() / r.avatar.getMaxHealth()));
			if (!r.avatar.isAlive()) end(r, true, null);
			return;
		}
		if (r.wave >= 0) {
			int left = r.aliveCount();
			int total = Math.max(1, waveSize(r));
			r.bar.setProgress(Math.min(1f, left / (float) total));
			if (left > 0) return;
			if (r.pause == 60) {
				Element e = r.order.get(r.wave);
				for (ServerPlayer p : ps) msg(p, "Le pilier " + e.displayName + " s'illumine. (" + (r.wave + 1) + "/7)", ChatFormatting.GOLD);
				l.playSound(null, pillar(r.altar, e.ordinal()), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 2f, 1f);
			}
		}
		if (--r.pause > 0) return;
		r.wave++;
		r.pause = 60;
		if (r.wave >= 7) {
			r.pause = 80;
			r.bar.setName(Component.literal("Le cristal se fend…").withStyle(ChatFormatting.LIGHT_PURPLE));
			r.bar.setProgress(1f);
			for (ServerPlayer p : ps) title(p, "Le cristal se fend", "L'Avatar des Éléments s'éveille", ChatFormatting.LIGHT_PURPLE);
			l.playSound(null, r.altar, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.HOSTILE, 3f, 0.5f);
			return;
		}
		spawnWave(r, ps);
	}

	static int waveSize(Run r) {
		return 4 + 2 * Math.max(0, r.players.size() - 1);
	}

	private static void spawnWave(Run r, List<ServerPlayer> ps) {
		ServerLevel l = r.level;
		Element e = r.order.get(r.wave);
		BlockPos pp = pillar(r.altar, e.ordinal());
		var types = mobs(e);
		int n = waveSize(r);
		r.bar.setName(Component.literal("Vague " + (r.wave + 1) + "/7 — " + e.displayName).withStyle(ChatFormatting.BOLD));
		for (ServerPlayer p : ps) title(p, e.displayName, "Vague " + (r.wave + 1) + " sur 7", ChatFormatting.WHITE);
		java.util.Random rnd = new java.util.Random(l.getGameTime());
		// Les monstres apparaissent entre le pilier et l'autel, légèrement dispersés.
		for (int i = 0; i < n; i++) {
			EntityType<? extends Mob> t = types[i % types.length];
			if (t == Monsters.OGRE_DES_COLLINES && i >= types.length) t = types[1];
			Mob m = t.create(l, EntitySpawnReason.EVENT);
			if (m == null) continue;
			double f = 0.55 + rnd.nextDouble() * 0.3, a = rnd.nextDouble() * Math.PI * 2;
			double x = r.altar.getX() + 0.5 + (pp.getX() - r.altar.getX()) * f + Math.cos(a) * 1.5;
			double z = r.altar.getZ() + 0.5 + (pp.getZ() - r.altar.getZ()) * f + Math.sin(a) * 1.5;
			m.setPos(x, r.altar.getY() + 0.1, z);
			((AttachmentTarget) m).setAttached(MobLevels.LEVEL, r.mobLevel);
			MobLevels.apply(m, r.mobLevel);
			m.setHealth(m.getMaxHealth());
			m.addTag(TAG);
			m.setPersistenceRequired();
			l.addFreshEntity(m);
			if (i == 0) Champions.promote(m, affix(e));
			if (!ps.isEmpty()) m.setTarget(ps.get(i % ps.size()));
			r.alive.add(m);
			l.sendParticles(new DustParticleOptions(e.color, 2f), x, r.altar.getY() + 1, z, 20, 0.4, 0.8, 0.4, 0);
		}
		l.playSound(null, pp, SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.HOSTILE, 2f, 0.8f);
	}

	private static void spawnAvatar(Run r) {
		ServerLevel l = r.level;
		Mob b = Monsters.AVATAR_DES_ELEMENTS.create(l, EntitySpawnReason.EVENT);
		if (b == null) {
			end(r, true, null);
			return;
		}
		b.setPos(r.altar.getX() + 0.5, r.altar.getY() + 0.1, r.altar.getZ() + 3.5);
		int lvl = Math.min(Progression.MAX_LEVEL, r.mobLevel + 5);
		((AttachmentTarget) b).setAttached(MobLevels.LEVEL, lvl);
		MobLevels.apply(b, lvl);
		// Plus de PV avec plus de joueurs : +60 % par joueur supplémentaire.
		var hp = b.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
		if (hp != null && r.players.size() > 1) hp.setBaseValue(hp.getBaseValue() * (1 + 0.6 * (r.players.size() - 1)));
		b.setHealth(b.getMaxHealth());
		b.addTag(TAG);
		l.addFreshEntity(b);
		r.avatar = b;
		b.addTag(TEMPLE_TAG);
		r.bar.setName(Component.literal("Avatar des Éléments").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
		l.sendParticles(ParticleTypes.EXPLOSION_EMITTER, b.getX(), b.getY() + 2, b.getZ(), 1, 0, 0, 0, 0);
		l.playSound(null, b.getX(), b.getY(), b.getZ(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 2f, 1.2f);
	}

	/** Seul l'Avatar de l'Épreuve du Temple compte pour la quête « L'appel des Éléments ». */
	public static final String TEMPLE_TAG = "rpg_avatar_temple";

	private static void end(Run r, boolean won, String why) {
		if (r.over) return;
		r.over = true;
		RUNS.remove(r);
		r.bar.removeAllPlayers();
		for (Mob m : r.alive) if (m.isAlive()) m.discard();
		if (!won && r.avatar != null && r.avatar.isAlive()) r.avatar.discard();
		List<ServerPlayer> ps = r.online();
		if (!won) {
			// Un échec ne coûte que la moitié de l'attente.
			for (UUID u : r.players) LAST.computeIfPresent(u, (k, v) -> v - COOLDOWN / 2);
			if (why != null) for (ServerPlayer p : ps) msg(p, why, ChatFormatting.RED);
			return;
		}
		ServerLevel l = r.level;
		for (ServerPlayer p : ps) {
			if (p.distanceToSqr(r.altar.getX(), r.altar.getY(), r.altar.getZ()) > 64 * 64) continue;
			reward(p);
			title(p, "Épreuve réussie", "Les sept éléments vous reconnaissent", ChatFormatting.GOLD);
		}
		l.playSound(null, r.altar, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 2f, 1f);
		l.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, r.altar.getX() + 0.5, r.altar.getY() + 3, r.altar.getZ() + 0.5, 120, 3, 2, 3, 0.4);
	}

	/** Matériau d'Ascension du palier du joueur. */
	public static Material tierMaterial(int level) {
		return level >= 193 ? Material.LARME_DIVINE : level >= 174 ? Material.CENDRE_D_ECLIPSE : level >= 153 ? Material.SABLE_DU_TEMPS
				: level >= 131 ? Material.POUSSIERE_D_ETOILE : Material.ECLAT_PRIMORDIAL;
	}

	static void reward(ServerPlayer p) {
		int lvl = RpgAttachments.get(p).level();
		var rnd = p.getRandom();
		give(p, new ItemStack(Materials.item(tierMaterial(lvl)), 4 + rnd.nextInt(4)));
		give(p, new ItemStack(Materials.item(Material.CRISTAL_ELEMENTAIRE), 3));
		give(p, new ItemStack(com.carlostm2.rpgmod.item.Economy.OR, 3 + lvl / 40));
		com.carlostm2.rpgmod.title.Titles.count(p, "epreuve_elements", 1);
		msg(p, "Récompense : matériaux d'Ascension, cristaux élémentaires et or.", ChatFormatting.GREEN);
	}

	private static void give(ServerPlayer p, ItemStack s) {
		if (!p.getInventory().add(s)) p.spawnAtLocation(p.level(), s);
	}

	private static void msg(ServerPlayer p, String s, ChatFormatting c) {
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal(s).withStyle(c));
	}

	private static void title(ServerPlayer p, String t, String sub, ChatFormatting c) {
		p.connection.send(new ClientboundSetTitleTextPacket(Component.literal(t).withStyle(c, ChatFormatting.BOLD)));
		p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(sub).withStyle(ChatFormatting.GRAY)));
	}

	public static boolean active() {
		return !RUNS.isEmpty();
	}

	static boolean inOverworld(ServerLevel l) {
		return l.dimension() == Level.OVERWORLD;
	}
}
