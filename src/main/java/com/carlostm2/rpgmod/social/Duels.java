package com.carlostm2.rpgmod.social;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.event.Discoveries;
import com.carlostm2.rpgmod.spell.Effects;
import com.carlostm2.rpgmod.spell.Fx;
import com.carlostm2.rpgmod.world.DuelArena;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Duels 1 contre 1 au Cercle des Duellistes.
 * <ul>
 *   <li>/rpg duel defier &lt;joueur&gt; (à 64 blocs ou moins de l'arène), /rpg duel accepter | refuser | abandonner | classement ;</li>
 *   <li>les deux joueurs sont placés sur les estrades, soignés, mana pleine ; 5 s de compte à rebours immobiles ;</li>
 *   <li>en duel, les sorts et les coups touchent l'adversaire (et seulement lui) ; dégâts entre joueurs à 50 % ;</li>
 *   <li>personne ne meurt : à 0 PV on perd le duel. Sortir de la lice, se déconnecter ou abandonner = défaite ;</li>
 *   <li>3 minutes au plus : ensuite le plus haut pourcentage de PV gagne ;</li>
 *   <li>cote de duel façon Elo (départ 1000, K = 32), classement du serveur, titres.</li>
 * </ul>
 */
public final class Duels {
	public static final int COUNTDOWN = 100, LIMIT = 20 * 180, RANGE = 64;
	public static final float PVP_DAMAGE = 0.5f;

	public record Rank(String name, int rating, int wins, int losses) {
		public static final Codec<Rank> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("nom").forGetter(Rank::name),
				Codec.INT.fieldOf("cote").forGetter(Rank::rating),
				Codec.INT.fieldOf("victoires").forGetter(Rank::wins),
				Codec.INT.fieldOf("defaites").forGetter(Rank::losses)
		).apply(i, Rank::new));
	}

	public static final AttachmentType<Map<String, Rank>> RANKS = AttachmentRegistry.create(RpgMod.id("duels"),
			b -> b.persistent(Codec.unboundedMap(Codec.STRING, Rank.CODEC)).initializer(HashMap::new));

	/** Duel en cours. */
	public static final class Duel {
		final ServerPlayer a, b;
		long start;
		boolean over;

		Duel(ServerPlayer a, ServerPlayer b, long start) {
			this.a = a;
			this.b = b;
			this.start = start;
		}

		ServerPlayer other(Player p) {
			return p == a ? b : a;
		}
	}

	private static final Map<UUID, UUID> INVITES = new HashMap<>();
	private static final Map<UUID, Duel> ACTIVE = new HashMap<>();
	private static BlockPos center;

	private Duels() {
	}

	public static void setCenter(ServerLevel l, BlockPos c) {
		center = c;
		Discoveries.register(l, "duels", c);
	}

	public static BlockPos center(ServerLevel l) {
		if (center == null) center = Discoveries.place(l, "duels");
		return center;
	}

	public static void init() {
		// État propre à la partie : vidé à la fermeture du monde (arène, combats, invitations).
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			clear();
			center = null;
		});
		ServerTickEvents.END_SERVER_TICK.register(Duels::tick);
		ServerLivingEntityEvents.ALLOW_DEATH.register((e, src, amount) -> {
			if (e instanceof ServerPlayer p && ACTIVE.containsKey(p.getUUID())) {
				p.setHealth(1f);
				end(ACTIVE.get(p.getUUID()), ACTIVE.get(p.getUUID()).other(p), "a fait tomber");
				return false;
			}
			return true;
		});
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amount) -> {
			// Pendant le compte à rebours, et entre un duelliste et un tiers, pas de dégâts entre joueurs.
			if (!(e instanceof ServerPlayer victim) || !(src.getEntity() instanceof ServerPlayer att)) return true;
			Duel dv = ACTIVE.get(victim.getUUID());
			Duel da = ACTIVE.get(att.getUUID());
			if (dv == null && da == null) return true;
			if (dv == null || dv != da) return false;
			return victim.level().getGameTime() - dv.start >= COUNTDOWN;
		});
		ServerPlayConnectionEvents.DISCONNECT.register((h, srv) -> {
			ServerPlayer p = h.getPlayer();
			Duel d = ACTIVE.get(p.getUUID());
			if (d != null) end(d, d.other(p), "a gagné par forfait contre");
		});
		UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			if (world.isClientSide() || hand != InteractionHand.MAIN_HAND || !entity.entityTags().contains(DuelArena.MASTER_TAG)) return InteractionResult.PASS;
			if (player instanceof ServerPlayer sp) board(sp);
			return InteractionResult.SUCCESS;
		});
	}

	/** Deux joueurs en duel l'un contre l'autre (les sorts peuvent alors se cibler). */
	public static boolean opponents(Player a, net.minecraft.world.entity.Entity b) {
		if (!(b instanceof Player pb)) return false;
		Duel d = ACTIVE.get(a.getUUID());
		return d != null && !d.over && d.other(a) == pb && a.level().getGameTime() - d.start >= COUNTDOWN;
	}

	public static boolean inDuel(Player p) {
		return ACTIVE.containsKey(p.getUUID());
	}

	private static void msg(ServerPlayer p, String s, ChatFormatting f) {
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal(s).withStyle(f));
	}

	public static String challenge(ServerPlayer p, ServerPlayer t) {
		if (p == t) return "Tu ne peux pas te défier toi-même.";
		BlockPos c = center(p.level());
		if (c == null) return "Le Cercle des Duellistes n'est pas encore construit.";
		if (p.blockPosition().distSqr(c) > RANGE * RANGE) return "Les duels se lancent au Cercle des Duellistes (" + c.getX() + ", " + c.getZ() + ").";
		if (inDuel(p) || inDuel(t)) return "Un duel est déjà en cours pour l'un de vous.";
		for (Duel d : ACTIVE.values()) if (!d.over) return "La lice est occupée : attends la fin du duel en cours.";
		INVITES.put(t.getUUID(), p.getUUID());
		msg(t, "⚔ " + p.getName().getString() + " (cote " + rank(p.level().getServer(), p).rating() + ") te défie en duel ! /rpg duel accepter ou /rpg duel refuser",
				ChatFormatting.GOLD);
		msg(p, "Défi envoyé à " + t.getName().getString() + ".", ChatFormatting.GREEN);
		return null;
	}

	public static String accept(ServerPlayer t) {
		UUID from = INVITES.remove(t.getUUID());
		MinecraftServer srv = t.level().getServer();
		ServerPlayer p = from == null ? null : srv.getPlayerList().getPlayer(from);
		if (p == null) return "Aucun défi en attente.";
		for (Duel d : ACTIVE.values()) if (!d.over) return "La lice est occupée.";
		BlockPos c = center(t.level());
		if (c == null) return "Le Cercle des Duellistes n'est pas encore construit.";
		start(srv.overworld(), p, t, c);
		return null;
	}

	public static String refuse(ServerPlayer t) {
		UUID from = INVITES.remove(t.getUUID());
		if (from == null) return "Aucun défi en attente.";
		ServerPlayer p = t.level().getServer().getPlayerList().getPlayer(from);
		if (p != null) msg(p, t.getName().getString() + " a refusé ton duel.", ChatFormatting.GRAY);
		return null;
	}

	public static String forfeit(ServerPlayer p) {
		Duel d = ACTIVE.get(p.getUUID());
		if (d == null) return "Tu n'es pas en duel.";
		end(d, d.other(p), "a gagné par abandon de");
		return null;
	}

	/** Place les duellistes, soigne, fige 5 s. Public pour les tests. */
	public static Duel start(ServerLevel l, ServerPlayer a, ServerPlayer b, BlockPos c) {
		Duel d = new Duel(a, b, l.getGameTime());
		int side = 0;
		for (ServerPlayer p : new ServerPlayer[]{a, b}) {
			BlockPos pad = DuelArena.pad(c, side);
			float yaw = side == 0 ? -90f : 90f;
			p.teleportTo(l, pad.getX() + 0.5, pad.getY(), pad.getZ() + 0.5, java.util.Set.of(), yaw, 0f, false);
			p.setHealth(p.getMaxHealth());
			com.carlostm2.rpgmod.rpg.RpgAttachments.set(p, com.carlostm2.rpgmod.rpg.RpgAttachments.get(p).withMana(com.carlostm2.rpgmod.rpg.Stats.maxMana(p)));
			p.removeAllEffects();
			Effects.apply(p, Fx.STUN, COUNTDOWN, 1, null);
			ACTIVE.put(p.getUUID(), d);
			side++;
		}
		for (ServerPlayer p : new ServerPlayer[]{a, b})
			msg(p, "⚔ Duel : " + a.getName().getString() + " contre " + b.getName().getString() + ". Début dans 5 secondes ! (3 minutes maximum)", ChatFormatting.GOLD);
		return d;
	}

	private static void tick(MinecraftServer srv) {
		if (ACTIVE.isEmpty()) return;
		for (Duel d : new ArrayList<>(new java.util.HashSet<>(ACTIVE.values()))) {
			if (d.over) continue;
			ServerLevel l = (ServerLevel) d.a.level();
			long t = l.getGameTime() - d.start;
			if (t < COUNTDOWN && t % 20 == 0) {
				int s = (int) ((COUNTDOWN - t) / 20);
				for (ServerPlayer p : new ServerPlayer[]{d.a, d.b}) {
					p.sendOverlayMessage(Component.literal("⚔ " + s).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
					l.playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 1f, 1f);
				}
			}
			if (t == COUNTDOWN) {
				for (ServerPlayer p : new ServerPlayer[]{d.a, d.b}) {
					p.sendOverlayMessage(Component.literal("⚔ Combattez !").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
					l.playSound(null, p.blockPosition(), SoundEvents.RAID_HORN.value(), SoundSource.PLAYERS, 0.6f, 1.2f);
				}
			}
			BlockPos c = center(l);
			for (ServerPlayer p : new ServerPlayer[]{d.a, d.b}) {
				if (c != null && t > COUNTDOWN && p.blockPosition().distSqr(c.atY(p.getBlockY())) > (DuelArena.R + 1.5) * (DuelArena.R + 1.5)) {
					end(d, d.other(p), "a gagné : " + p.getName().getString() + " a quitté la lice face à");
					break;
				}
			}
			if (!d.over && t >= LIMIT) {
				float ra = d.a.getHealth() / d.a.getMaxHealth(), rb = d.b.getHealth() / d.b.getMaxHealth();
				end(d, ra >= rb ? d.a : d.b, "a gagné aux points contre");
			}
		}
	}

	/** Fin du duel : cote, titres, soin, sortie de la lice. */
	public static void end(Duel d, ServerPlayer winner, String how) {
		if (d.over) return;
		d.over = true;
		ServerPlayer loser = d.other(winner);
		ACTIVE.remove(d.a.getUUID());
		ACTIVE.remove(d.b.getUUID());
		MinecraftServer srv = winner.level().getServer();
		Rank rw = rank(srv, winner), rl = rank(srv, loser);
		double expected = 1.0 / (1 + Math.pow(10, (rl.rating() - rw.rating()) / 400.0));
		int delta = (int) Math.round(32 * (1 - expected));
		delta = Math.max(1, delta);
		save(srv, winner, new Rank(winner.getName().getString(), rw.rating() + delta, rw.wins() + 1, rw.losses()));
		save(srv, loser, new Rank(loser.getName().getString(), Math.max(0, rl.rating() - delta), rl.wins(), rl.losses() + 1));
		com.carlostm2.rpgmod.title.Titles.count(winner, "duels_gagnes", 1);
		com.carlostm2.rpgmod.title.Titles.count(loser, "duels_joues", 1);
		com.carlostm2.rpgmod.title.Titles.count(winner, "duels_joues", 1);
		String line = "⚔ " + winner.getName().getString() + " " + how + " " + loser.getName().getString() + " ! (cote +" + delta + " / -" + delta + ")";
		for (ServerPlayer o : srv.getPlayerList().getPlayers()) {
			BlockPos c = center(srv.overworld());
			if (o == winner || o == loser || c != null && o.blockPosition().distSqr(c) < 80 * 80) msg(o, line, ChatFormatting.GOLD);
		}
		ServerLevel l = (ServerLevel) winner.level();
		l.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, winner.getX(), winner.getY() + 1, winner.getZ(), 40, 0.5, 1, 0.5, 0.3);
		for (ServerPlayer p : new ServerPlayer[]{winner, loser}) {
			Effects.remove(p, Fx.STUN);
			p.setHealth(p.getMaxHealth());
			p.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 60, 1));
			BlockPos c = center(l);
			if (c != null) {
				final ServerPlayer pp = p;
				com.carlostm2.rpgmod.spell.Tasks.later(40, () -> {
					if (pp.isAlive() && !inDuel(pp)) pp.teleportTo(l, c.getX() + 0.5, c.getY(), c.getZ() - DuelArena.R - 7.5, java.util.Set.of(), 0f, 0f, false);
				});
			}
		}
	}

	public static Rank rank(MinecraftServer s, Player p) {
		return ((AttachmentTarget) s.overworld()).getAttachedOrCreate(RANKS)
				.getOrDefault(p.getUUID().toString(), new Rank(p.getName().getString(), 1000, 0, 0));
	}

	private static void save(MinecraftServer s, Player p, Rank r) {
		Map<String, Rank> m = new HashMap<>(((AttachmentTarget) s.overworld()).getAttachedOrCreate(RANKS));
		m.put(p.getUUID().toString(), r);
		((AttachmentTarget) s.overworld()).setAttached(RANKS, m);
	}

	/** Classement : les 10 meilleures cotes. */
	public static void board(ServerPlayer p) {
		MinecraftServer s = p.level().getServer();
		List<Rank> all = new ArrayList<>(((AttachmentTarget) s.overworld()).getAttachedOrCreate(RANKS).values());
		all.sort((x, y) -> Integer.compare(y.rating(), x.rating()));
		msg(p, "⚔ Classement des duellistes", ChatFormatting.GOLD);
		if (all.isEmpty()) msg(p, "  Aucun duel pour l'instant. Défie quelqu'un : /rpg duel defier <joueur>", ChatFormatting.GRAY);
		for (int i = 0; i < Math.min(10, all.size()); i++) {
			Rank r = all.get(i);
			msg(p, "  " + (i + 1) + ". " + r.name() + " — " + r.rating() + " (" + r.wins() + " V / " + r.losses() + " D)", i == 0 ? ChatFormatting.YELLOW : ChatFormatting.GRAY);
		}
		Rank me = rank(s, p);
		msg(p, "  Toi : " + me.rating() + " (" + me.wins() + " V / " + me.losses() + " D). Dégâts entre joueurs à 50 % en duel.", ChatFormatting.AQUA);
	}

	/** Pour les tests : saute le compte à rebours. */
	public static void forceStarted(Duel d) {
		d.start -= COUNTDOWN;
		Effects.remove(d.a, Fx.STUN);
		Effects.remove(d.b, Fx.STUN);
	}

	/** Pour les tests. */
	public static void clear() {
		ACTIVE.clear();
		INVITES.clear();
	}
}
