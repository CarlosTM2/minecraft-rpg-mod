package com.carlostm2.rpgmod.social;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.item.Economy;
import com.carlostm2.rpgmod.net.InfoPayload;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Guildes : un nom, un chef, des membres, une banque commune. Créer une guilde coûte 5 000 pièces.
 * Bonus : +5 % d'XP (+1 % par tranche de 5 membres, jusqu'à +10 %) quand un membre de ta guilde est à moins de
 * 64 blocs. Commandes : /rpg guilde creer|inviter|rejoindre|quitter|deposer|retirer|exclure|membres, et /rpg g pour le canal.
 */
public final class Guilds {
	public static final int COST = 5000, MAX_MEMBERS = 30;

	public record Guild(String name, UUID leader, List<UUID> members, List<String> names, int bank) {
		public static final Codec<Guild> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("nom").forGetter(Guild::name),
				UUIDUtil.CODEC.fieldOf("chef").forGetter(Guild::leader),
				UUIDUtil.CODEC.listOf().fieldOf("membres").forGetter(Guild::members),
				Codec.STRING.listOf().fieldOf("noms").forGetter(Guild::names),
				Codec.INT.fieldOf("banque").forGetter(Guild::bank)
		).apply(i, Guild::new));
	}

	public static final AttachmentType<Map<String, Guild>> GUILDS = AttachmentRegistry.create(RpgMod.id("guildes"),
			b -> b.persistent(Codec.unboundedMap(Codec.STRING, Guild.CODEC)).initializer(HashMap::new));
	/** Guilde du joueur ("" = aucune), synchronisée avec son client. */
	public static final AttachmentType<String> MEMBER = AttachmentRegistry.create(RpgMod.id("guilde"), b -> b
			.persistent(Codec.STRING)
			.initializer(() -> "")
			.copyOnDeath()
			.syncWith(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8, AttachmentSyncPredicate.targetOnly()));
	private static final Map<UUID, String> INVITES = new HashMap<>();

	private Guilds() {
	}

	public static void init() {
		// Classe chargée : attachements enregistrés.
	}

	private static AttachmentTarget at(MinecraftServer s) {
		return (AttachmentTarget) s.overworld();
	}

	private static Map<String, Guild> all(MinecraftServer s) {
		return new HashMap<>(at(s).getAttachedOrCreate(GUILDS));
	}

	private static void put(MinecraftServer s, Guild g) {
		Map<String, Guild> m = all(s);
		if (g.members().isEmpty()) m.remove(g.name().toLowerCase());
		else m.put(g.name().toLowerCase(), g);
		at(s).setAttached(GUILDS, m);
	}

	/** Nom de guilde du joueur ; le registre des membres fait foi (une exclusion hors ligne est appliquée ici). */
	public static String nameOf(Player p) {
		String n = ((AttachmentTarget) p).getAttachedOrElse(MEMBER, "");
		if (!n.isEmpty() && p instanceof ServerPlayer sp && sp.level().getServer() != null) {
			Guild g = all(sp.level().getServer()).get(n.toLowerCase());
			if (g == null || !g.members().contains(sp.getUUID())) {
				((AttachmentTarget) p).setAttached(MEMBER, "");
				return "";
			}
		}
		return n;
	}

	public static Guild of(ServerPlayer p) {
		String n = nameOf(p);
		return n.isEmpty() ? null : all(p.level().getServer()).get(n.toLowerCase());
	}

	private static void msg(ServerPlayer p, String s, ChatFormatting f) {
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal(s).withStyle(f));
	}

	/** Tous les noms de guilde déjà donnés sur le serveur (en minuscules). */
	public static final net.fabricmc.fabric.api.attachment.v1.AttachmentType<java.util.List<String>> USED_NAMES =
			net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry.create(com.carlostm2.rpgmod.RpgMod.id("noms_de_guilde"),
					b -> b.persistent(com.mojang.serialization.Codec.STRING.listOf()).initializer(java.util.ArrayList::new));

	public static String create(ServerPlayer p, String name) {
		if (!nameOf(p).isEmpty()) return "Tu es déjà dans une guilde.";
		if (!name.matches("[\\p{L}0-9 '_-]{3,20}")) return "Nom de 3 à 20 lettres ou chiffres.";
		MinecraftServer s = p.level().getServer();
		var w = (AttachmentTarget) s.overworld();
		java.util.List<String> used = w.getAttachedOrCreate(USED_NAMES);
		// Un nom de guilde est unique pour toujours : une guilde dissoute ne cède ni son nom, ni son coffre, ni ses invitations.
		if (all(s).containsKey(name.toLowerCase()) || used.contains(name.toLowerCase())) return "Ce nom est déjà pris (ou a déjà servi).";
		if (Economy.purse(p) < COST) return "Créer une guilde coûte " + Economy.format(COST) + ".";
		Economy.setPurse(p, Economy.purse(p) - COST);
		put(s, new Guild(name, p.getUUID(), List.of(p.getUUID()), List.of(p.getName().getString()), 0));
		java.util.List<String> nu = new java.util.ArrayList<>(used);
		nu.add(name.toLowerCase());
		w.setAttached(USED_NAMES, nu);
		((AttachmentTarget) p).setAttached(MEMBER, name);
		for (ServerPlayer o : s.getPlayerList().getPlayers())
			msg(o, "⚑ La guilde « " + name + " » est fondée par " + p.getName().getString() + " !", ChatFormatting.GOLD);
		return null;
	}

	public static String invite(ServerPlayer p, ServerPlayer target) {
		Guild g = of(p);
		if (g == null) return "Tu n'as pas de guilde.";
		if (!g.leader().equals(p.getUUID())) return "Seul le chef peut inviter.";
		if (!nameOf(target).isEmpty()) return target.getName().getString() + " est déjà dans une guilde.";
		INVITES.put(target.getUUID(), g.name());
		msg(target, "⚑ " + p.getName().getString() + " t'invite dans la guilde « " + g.name() + " ». Tape /rpg guilde rejoindre " + g.name(), ChatFormatting.AQUA);
		msg(p, "Invitation envoyée à " + target.getName().getString() + ".", ChatFormatting.GREEN);
		return null;
	}

	public static String join(ServerPlayer p, String name) {
		if (!nameOf(p).isEmpty()) return "Tu es déjà dans une guilde.";
		String inv = INVITES.get(p.getUUID());
		if (inv == null || !inv.equalsIgnoreCase(name)) return "Tu n'as pas d'invitation de cette guilde.";
		MinecraftServer s = p.level().getServer();
		Guild g = all(s).get(name.toLowerCase());
		if (g == null) return "Cette guilde n'existe plus.";
		if (g.members().size() >= MAX_MEMBERS) return "La guilde est pleine.";
		List<UUID> m = new ArrayList<>(g.members());
		List<String> n = new ArrayList<>(g.names());
		m.add(p.getUUID());
		n.add(p.getName().getString());
		put(s, new Guild(g.name(), g.leader(), m, n, g.bank()));
		((AttachmentTarget) p).setAttached(MEMBER, g.name());
		INVITES.remove(p.getUUID());
		broadcast(s, g.name(), "⚑ " + p.getName().getString() + " rejoint la guilde !");
		return null;
	}

	public static String leave(ServerPlayer p) {
		Guild g = of(p);
		if (g == null) return "Tu n'as pas de guilde.";
		MinecraftServer s = p.level().getServer();
		removeMember(s, g, p.getUUID());
		((AttachmentTarget) p).setAttached(MEMBER, "");
		msg(p, "Tu as quitté la guilde « " + g.name() + " ».", ChatFormatting.GRAY);
		return null;
	}

	private static void removeMember(MinecraftServer s, Guild g, UUID u) {
		List<UUID> m = new ArrayList<>(g.members());
		List<String> n = new ArrayList<>(g.names());
		int i = m.indexOf(u);
		if (i >= 0) {
			m.remove(i);
			n.remove(i);
		}
		UUID leader = g.leader().equals(u) && !m.isEmpty() ? m.get(0) : g.leader();
		put(s, new Guild(g.name(), leader, m, n, g.bank()));
		if (!m.isEmpty()) broadcast(s, g.name(), "⚑ Un membre a quitté la guilde." + (leader.equals(g.leader()) ? "" : " Nouveau chef : " + n.get(0) + "."));
	}

	public static String kick(ServerPlayer p, String who) {
		Guild g = of(p);
		if (g == null || !g.leader().equals(p.getUUID())) return "Seul le chef peut exclure.";
		int i = -1;
		for (int k = 0; k < g.names().size(); k++) if (g.names().get(k).equalsIgnoreCase(who)) i = k;
		if (i < 0 || g.members().get(i).equals(p.getUUID())) return "Membre introuvable.";
		UUID u = g.members().get(i);
		MinecraftServer s = p.level().getServer();
		removeMember(s, g, u);
		ServerPlayer t = s.getPlayerList().getPlayer(u);
		if (t != null) {
			((AttachmentTarget) t).setAttached(MEMBER, "");
			msg(t, "Tu as été exclu de la guilde « " + g.name() + " ».", ChatFormatting.RED);
		}
		return null;
	}

	public static String deposit(ServerPlayer p, int amount) {
		Guild g = of(p);
		if (g == null) return "Tu n'as pas de guilde.";
		if (amount <= 0 || Economy.purse(p) < amount) return "Montant invalide.";
		Economy.setPurse(p, Economy.purse(p) - amount);
		put(p.level().getServer(), new Guild(g.name(), g.leader(), g.members(), g.names(), g.bank() + amount));
		broadcast(p.level().getServer(), g.name(), "⚑ " + p.getName().getString() + " dépose " + Economy.format(amount) + " dans la banque.");
		return null;
	}

	public static String withdraw(ServerPlayer p, int amount) {
		Guild g = of(p);
		if (g == null || !g.leader().equals(p.getUUID())) return "Seul le chef peut retirer de la banque.";
		if (amount <= 0 || g.bank() < amount) return "Montant invalide.";
		put(p.level().getServer(), new Guild(g.name(), g.leader(), g.members(), g.names(), g.bank() - amount));
		Economy.give(p, amount);
		return null;
	}

	public static void chat(ServerPlayer p, String text) {
		Guild g = of(p);
		if (g == null) {
			msg(p, "Tu n'as pas de guilde.", ChatFormatting.RED);
			return;
		}
		broadcast(p.level().getServer(), g.name(), "[" + g.name() + "] " + p.getName().getString() + " : " + text);
	}

	private static void broadcast(MinecraftServer s, String guild, String text) {
		for (ServerPlayer o : s.getPlayerList().getPlayers())
			if (nameOf(o).equalsIgnoreCase(guild)) msg(o, text, ChatFormatting.DARK_AQUA);
	}

	/** Bonus d'XP de guilde (1.0 sans guilde ou seul). */
	public static float xpBonus(ServerPlayer p) {
		String n = nameOf(p);
		if (n.isEmpty()) return 1f;
		boolean mate = false;
		for (ServerPlayer o : p.level().players()) {
			if (o != p && nameOf(o).equalsIgnoreCase(n) && o.distanceToSqr(p) < 64 * 64) mate = true;
		}
		if (!mate) return 1f;
		Guild g = of(p);
		int size = g == null ? 1 : g.members().size();
		return 1f + Math.min(0.10f, 0.05f + 0.01f * (size / 5));
	}

	/** Envoie le panneau de guilde au client. */
	public static void send(ServerPlayer p) {
		Guild g = of(p);
		List<String> lines = new ArrayList<>();
		if (g == null) {
			lines.add("");
		} else {
			MinecraftServer s = p.level().getServer();
			lines.add(g.name());
			lines.add(g.names().get(Math.max(0, g.members().indexOf(g.leader()))));
			lines.add(Economy.format(g.bank()));
			lines.add(Math.round((xpBonus(p) - 1) * 100) + "");
			for (int i = 0; i < g.members().size(); i++) {
				ServerPlayer o = s.getPlayerList().getPlayer(g.members().get(i));
				lines.add((o != null ? "1" : "0") + g.names().get(i)
						+ (o != null ? " · niv. " + com.carlostm2.rpgmod.rpg.RpgAttachments.get(o).level() : ""));
			}
		}
		ServerPlayNetworking.send(p, new InfoPayload("guilde", lines));
	}
}
