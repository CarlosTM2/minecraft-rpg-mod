package com.carlostm2.rpgmod.party;

import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.world.RpgDims;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Groupes : on n'emmène plus tous les joueurs proches dans un donjon, mais seulement ceux qui ont accepté une
 * invitation. Invitation par commande (/rpg groupe inviter) ou accroupi + clic droit sur un joueur.
 */
public final class Parties {
	public static final int MAX = 6;
	/** Distance maximale au chef pour partir ensemble. */
	public static final double RANGE = 32;
	private static final long INVITE_MS = 60_000;

	private static final class Party {
		UUID leader;
		final Set<UUID> members = new LinkedHashSet<>();
	}

	private record Invite(UUID from, long at) {
	}

	private static final Map<UUID, Party> BY_PLAYER = new HashMap<>();
	private static final Map<UUID, Invite> INVITES = new HashMap<>();

	private Parties() {
	}

	public static void init() {
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (level.isClientSide() || !player.isShiftKeyDown() || !(player instanceof ServerPlayer p) || !(entity instanceof ServerPlayer target)) return InteractionResult.PASS;
			invite(p, target);
			return InteractionResult.SUCCESS;
		});
		ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> INVITES.remove(h.player.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			BY_PLAYER.clear();
			INVITES.clear();
		});
	}

	private static MutableComponent tag() {
		return Component.literal("[Groupe] ").withStyle(ChatFormatting.AQUA);
	}

	/** Chef du groupe du joueur (lui-même s'il n'a pas de groupe). */
	public static UUID leaderOf(ServerPlayer p) {
		Party party = BY_PLAYER.get(p.getUUID());
		return party == null ? p.getUUID() : party.leader;
	}

	/** Membres du groupe (lui seul s'il n'a pas de groupe). */
	public static List<UUID> memberIds(ServerPlayer p) {
		Party party = BY_PLAYER.get(p.getUUID());
		return party == null ? List.of(p.getUUID()) : List.copyOf(party.members);
	}

	private static void msg(ServerPlayer p, String s, ChatFormatting c) {
		com.carlostm2.rpgmod.net.Ui.say(p, tag().append(Component.literal(s).withStyle(c)));
	}

	private static String name(MinecraftServer s, UUID id) {
		ServerPlayer p = s.getPlayerList().getPlayer(id);
		return p == null ? "(hors ligne)" : p.getName().getString();
	}

	public static boolean inParty(ServerPlayer p) {
		return BY_PLAYER.containsKey(p.getUUID());
	}

	public static void invite(ServerPlayer from, ServerPlayer to) {
		if (from == to) return;
		Party party = BY_PLAYER.get(from.getUUID());
		if (party != null && !party.leader.equals(from.getUUID())) {
			msg(from, "Seul le chef du groupe peut inviter.", ChatFormatting.RED);
			return;
		}
		if (party != null && party.members.size() >= MAX) {
			msg(from, "Le groupe est complet (" + MAX + " joueurs).", ChatFormatting.RED);
			return;
		}
		if (BY_PLAYER.containsKey(to.getUUID())) {
			msg(from, to.getName().getString() + " est déjà dans un groupe.", ChatFormatting.RED);
			return;
		}
		INVITES.put(to.getUUID(), new Invite(from.getUUID(), System.currentTimeMillis()));
		msg(from, "Invitation envoyée à " + to.getName().getString() + ".", ChatFormatting.GRAY);
		MutableComponent m = tag().append(Component.literal(from.getName().getString() + " t'invite dans son groupe. ").withStyle(ChatFormatting.WHITE))
				.append(Component.literal("[Accepter]").withStyle(st -> st.withColor(ChatFormatting.GREEN).withBold(true)
						.withClickEvent(new ClickEvent.RunCommand("/rpg groupe accepter"))
						.withHoverEvent(new HoverEvent.ShowText(Component.literal("Rejoindre le groupe")))))
				.append(Component.literal(" "))
				.append(Component.literal("[Refuser]").withStyle(st -> st.withColor(ChatFormatting.RED)
						.withClickEvent(new ClickEvent.RunCommand("/rpg groupe refuser"))));
		com.carlostm2.rpgmod.net.Ui.say(to, m);
	}

	public static void accept(ServerPlayer p) {
		Invite inv = INVITES.remove(p.getUUID());
		if (inv == null || System.currentTimeMillis() - inv.at() > INVITE_MS) {
			msg(p, "Aucune invitation en attente.", ChatFormatting.GRAY);
			return;
		}
		ServerPlayer leader = p.level().getServer().getPlayerList().getPlayer(inv.from());
		if (leader == null) {
			msg(p, "Celui qui t'a invité n'est plus là.", ChatFormatting.GRAY);
			return;
		}
		// Revérifie les deux joueurs : entre-temps, l'invité a pu rejoindre un groupe, et l'invitant n'est peut-être plus chef.
		if (BY_PLAYER.containsKey(p.getUUID())) {
			msg(p, "Tu es déjà dans un groupe : quitte-le d'abord.", ChatFormatting.RED);
			return;
		}
		Party party = BY_PLAYER.get(leader.getUUID());
		if (party != null && !leader.getUUID().equals(party.leader)) {
			msg(p, leader.getName().getString() + " n'est plus chef de son groupe.", ChatFormatting.GRAY);
			return;
		}
		if (party == null) {
			party = new Party();
			party.leader = leader.getUUID();
			party.members.add(leader.getUUID());
			BY_PLAYER.put(leader.getUUID(), party);
		}
		if (party.members.size() >= MAX) {
			msg(p, "Le groupe est complet.", ChatFormatting.RED);
			return;
		}
		party.members.add(p.getUUID());
		BY_PLAYER.put(p.getUUID(), party);
		for (UUID id : party.members) {
			ServerPlayer m = p.level().getServer().getPlayerList().getPlayer(id);
			if (m != null) msg(m, p.getName().getString() + " rejoint le groupe (" + party.members.size() + "/" + MAX + ").", ChatFormatting.GREEN);
		}
	}

	public static void decline(ServerPlayer p) {
		Invite inv = INVITES.remove(p.getUUID());
		if (inv == null) return;
		msg(p, "Invitation refusée.", ChatFormatting.GRAY);
		ServerPlayer from = p.level().getServer().getPlayerList().getPlayer(inv.from());
		if (from != null) msg(from, p.getName().getString() + " a refusé l'invitation.", ChatFormatting.GRAY);
	}

	public static void leave(ServerPlayer p) {
		Party party = BY_PLAYER.remove(p.getUUID());
		if (party == null) {
			msg(p, "Tu n'es dans aucun groupe.", ChatFormatting.GRAY);
			return;
		}
		party.members.remove(p.getUUID());
		msg(p, "Tu quittes le groupe.", ChatFormatting.GRAY);
		if (party.leader.equals(p.getUUID()) && !party.members.isEmpty()) party.leader = party.members.iterator().next();
		for (UUID id : party.members) {
			ServerPlayer m = p.level().getServer().getPlayerList().getPlayer(id);
			if (m != null) msg(m, p.getName().getString() + " a quitté le groupe. Chef : " + name(p.level().getServer(), party.leader) + ".", ChatFormatting.YELLOW);
		}
		if (party.members.size() <= 1) for (UUID id : party.members) BY_PLAYER.remove(id);
	}

	public static void kick(ServerPlayer leader, ServerPlayer target) {
		Party party = BY_PLAYER.get(leader.getUUID());
		if (party == null || !party.leader.equals(leader.getUUID()) || !party.members.contains(target.getUUID()) || leader == target) {
			msg(leader, "Impossible : tu dois être chef et la personne doit être dans ton groupe.", ChatFormatting.RED);
			return;
		}
		leave(target);
	}

	/** Menu du groupe (fenêtre) : membres, niveaux, et boutons inviter / exclure / quitter. */
	public static void list(ServerPlayer p) {
		var server = p.level().getServer();
		Party party = BY_PLAYER.get(p.getUUID());
		List<com.carlostm2.rpgmod.net.UiPayload.Option> opts = new ArrayList<>();
		net.minecraft.network.chat.MutableComponent text;
		boolean leader = party == null || p.getUUID().equals(party.leader);
		if (party == null) text = Component.literal("Tu joues seul.\nInvite un joueur proche avec les boutons ci-dessous.").withStyle(ChatFormatting.GRAY);
		else {
			text = Component.literal("Groupe (" + party.members.size() + "/" + MAX + ")\n").withStyle(ChatFormatting.GOLD);
			for (UUID id : party.members) {
				ServerPlayer m = server.getPlayerList().getPlayer(id);
				text.append(Component.literal("• " + name(server, id) + (id.equals(party.leader) ? " (chef)" : "")
						+ (m == null ? " — hors ligne" : " — niveau " + RpgAttachments.get(m).level()) + "\n")
						.withStyle(m == null ? ChatFormatting.DARK_GRAY : ChatFormatting.WHITE));
				if (leader && m != null && m != p) opts.add(new com.carlostm2.rpgmod.net.UiPayload.Option("Exclure " + m.getName().getString(),
						"/rpg groupe exclure " + m.getName().getString(), "Retirer ce joueur du groupe"));
			}
		}
		if (leader && (party == null || party.members.size() < MAX))
			for (ServerPlayer o : server.getPlayerList().getPlayers()) {
				if (o == p || BY_PLAYER.containsKey(o.getUUID()) || o.level() != p.level() || o.distanceToSqr(p) > 64 * 64) continue;
				opts.add(new com.carlostm2.rpgmod.net.UiPayload.Option("Inviter " + o.getName().getString(), "/rpg groupe inviter " + o.getName().getString(),
						"Niveau " + RpgAttachments.get(o).level() + " · " + (int) Math.sqrt(o.distanceToSqr(p)) + " blocs"));
				if (opts.size() >= 10) break;
			}
		if (party != null) opts.add(new com.carlostm2.rpgmod.net.UiPayload.Option("Quitter le groupe", "/rpg groupe quitter", ""));
		opts.add(new com.carlostm2.rpgmod.net.UiPayload.Option("Fermer", "", ""));
		com.carlostm2.rpgmod.net.Ui.dialog(p, text, opts);
	}

	/**
	 * Joueurs qui partent avec {@code p} : lui seul s'il joue seul, sinon les membres de son groupe connectés, dans la
	 * même dimension, à moins de {@link #RANGE} blocs, libres et du niveau demandé. Chaque absent est prévenu.
	 */
	public static List<ServerPlayer> departing(ServerPlayer p, int minLevel, Predicate<ServerPlayer> free, String what) {
		List<ServerPlayer> out = new ArrayList<>();
		out.add(p);
		Party party = BY_PLAYER.get(p.getUUID());
		if (party == null) return out;
		MinecraftServer s = p.level().getServer();
		List<String> left = new ArrayList<>();
		for (UUID id : party.members) {
			if (id.equals(p.getUUID())) continue;
			ServerPlayer m = s.getPlayerList().getPlayer(id);
			String why = null;
			if (m == null) why = "hors ligne";
			else if (m.level() != p.level() || m.distanceToSqr(p) > RANGE * RANGE) why = "trop loin";
			else if (RpgDims.inInstance(m) || !free.test(m)) why = "déjà occupé";
			else if (RpgAttachments.get(m).level() < minLevel) why = "niveau " + minLevel + " requis";
			if (why == null) out.add(m);
			else left.add(name(s, id) + " (" + why + ")");
		}
		if (!left.isEmpty()) for (ServerPlayer m : out)
			msg(m, "Restent sur place pour " + what + " : " + String.join(", ", left) + ".", ChatFormatting.YELLOW);
		return out;
	}
}
