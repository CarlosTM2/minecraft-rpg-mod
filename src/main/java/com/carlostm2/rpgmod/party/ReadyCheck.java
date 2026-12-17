package com.carlostm2.rpgmod.party;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.carlostm2.rpgmod.dungeon.Dungeon;
import com.carlostm2.rpgmod.dungeon.Dungeons;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Préparation de groupe avant un donjon : chaque membre répond « prêt » ou « je passe » ; le chef voit le tableau
 * (réponse, distance, niveau) et peut lancer ou annuler. Sans réponse en 30 s, départ avec ceux qui sont prêts.
 */
public final class ReadyCheck {
	public static final int SECONDS = 30;

	private static final class Check {
		final UUID leader;
		final Dungeon dungeon;
		final Runnable onWin;
		final Map<UUID, Boolean> answers = new LinkedHashMap<>();
		final long deadline;
		ItemStack key;

		Check(UUID leader, Dungeon d, Runnable onWin, long deadline) {
			this.leader = leader;
			this.dungeon = d;
			this.onWin = onWin;
			this.deadline = deadline;
		}
	}

	private static final Map<UUID, Check> BY_LEADER = new HashMap<>();
	/** Membres qui ont dit « je passe » : exclus du départ en cours. */
	private static final java.util.Set<UUID> DECLINED = new java.util.HashSet<>();
	private static boolean launching;

	private ReadyCheck() {
	}

	public static void init() {
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(s -> {
			if (s.getTickCount() % 20 != 0 || BY_LEADER.isEmpty()) return;
			long now = s.overworld().getGameTime();
			for (Check c : List.copyOf(BY_LEADER.values())) if (now >= c.deadline) launch(s, c);
		});
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			BY_LEADER.clear();
			DECLINED.clear();
			launching = false;
		});
	}

	/** Vrai pendant le vrai départ (après la préparation) : le donjon part sans nouvelle préparation. */
	public static boolean launching() {
		return launching;
	}

	public static boolean declined(ServerPlayer p) {
		return DECLINED.contains(p.getUUID());
	}

	public static boolean pending(ServerPlayer leader) {
		return BY_LEADER.containsKey(leader.getUUID());
	}

	/** Le chef a utilisé une clé : elle est gardée, rendue si on annule ou si le départ échoue. */
	public static void attachKey(ServerPlayer leader, ItemStack key) {
		Check c = BY_LEADER.get(leader.getUUID());
		if (c != null) c.key = key.copyWithCount(1);
	}

	/** Faut-il une préparation ? (groupe d'au moins 2 joueurs en ligne) */
	public static boolean needed(ServerPlayer p) {
		if (launching) return false;
		List<UUID> ms = Parties.memberIds(p);
		if (ms.size() < 2) return false;
		int online = 0;
		for (UUID id : ms) if (p.level().getServer().getPlayerList().getPlayer(id) != null) online++;
		return online >= 2;
	}

	public static void begin(ServerPlayer leader, Dungeon d, Runnable onWin) {
		MinecraftServer s = leader.level().getServer();
		Check c = new Check(leader.getUUID(), d, onWin, s.overworld().getGameTime() + SECONDS * 20L);
		c.answers.put(leader.getUUID(), true);
		BY_LEADER.put(leader.getUUID(), c);
		for (UUID id : Parties.memberIds(leader)) {
			ServerPlayer m = s.getPlayerList().getPlayer(id);
			if (m == null || m == leader) continue;
			m.sendSystemMessage(Component.literal("⚔ " + leader.getName().getString() + " lance « " + d.name() + " » (niv. " + d.level() + "). ")
					.withStyle(ChatFormatting.GOLD)
					.append(button("[Prêt]", "/rpg groupe pret", ChatFormatting.GREEN, "Je pars avec le groupe"))
					.append(Component.literal(" "))
					.append(button("[Je passe]", "/rpg groupe passe", ChatFormatting.RED, "Je reste sur place")));
		}
		board(s, c);
	}

	private static MutableComponent button(String label, String cmd, ChatFormatting color, String hover) {
		return Component.literal(label).withStyle(st -> st.withColor(color).withBold(true)
				.withClickEvent(new ClickEvent.RunCommand(cmd)).withHoverEvent(new HoverEvent.ShowText(Component.literal(hover))));
	}

	private static Check checkOf(ServerPlayer p) {
		for (Check c : BY_LEADER.values()) if (Parties.memberIds(p).contains(c.leader)) return c;
		return null;
	}

	public static void answer(ServerPlayer p, boolean ready) {
		Check c = checkOf(p);
		if (c == null) {
			p.sendOverlayMessage(Component.literal("Aucun départ en préparation.").withStyle(ChatFormatting.GRAY));
			return;
		}
		c.answers.put(p.getUUID(), ready);
		MinecraftServer s = p.level().getServer();
		board(s, c);
		// Tout le monde a répondu : on part tout de suite.
		boolean all = true;
		for (UUID id : Parties.memberIds(p)) if (s.getPlayerList().getPlayer(id) != null && !c.answers.containsKey(id)) all = false;
		if (all) launch(s, c);
	}

	/** Tableau du chef : réponse, distance, niveau. */
	private static void board(MinecraftServer s, Check c) {
		ServerPlayer leader = s.getPlayerList().getPlayer(c.leader);
		if (leader == null) return;
		int min = c.dungeon.level() - 5;
		MutableComponent out = Component.literal("— Préparation : " + c.dungeon.name() + " —").withStyle(ChatFormatting.GOLD);
		for (UUID id : Parties.memberIds(leader)) {
			ServerPlayer m = s.getPlayerList().getPlayer(id);
			String name = m != null ? m.getName().getString() : "(hors ligne)";
			Boolean a = c.answers.get(id);
			String state = m == null ? "✖ hors ligne" : a == null ? "… en attente" : a ? "✔ prêt" : "✖ passe";
			ChatFormatting col = m == null || Boolean.FALSE.equals(a) ? ChatFormatting.RED : a == null ? ChatFormatting.YELLOW : ChatFormatting.GREEN;
			String extra = "";
			if (m != null) {
				if (m.level() != leader.level()) extra += " · autre dimension";
				else extra += " · " + (int) Math.sqrt(m.distanceToSqr(leader)) + " blocs";
				int lv = RpgAttachments.get(m).level();
				if (lv < min) extra += " · niveau " + min + " requis (" + lv + ")";
			}
			out.append(Component.literal("\n " + name + " : ").withStyle(ChatFormatting.WHITE))
					.append(Component.literal(state).withStyle(col)).append(Component.literal(extra).withStyle(ChatFormatting.GRAY));
		}
		out.append(Component.literal("\n ")).append(button("[Lancer maintenant]", "/rpg groupe lancer", ChatFormatting.GREEN, "Partir avec ceux qui sont prêts"))
				.append(Component.literal(" ")).append(button("[Annuler]", "/rpg groupe annuler", ChatFormatting.RED, "Annuler le départ (clé rendue)"));
		leader.sendSystemMessage(out);
	}

	public static void launchNow(ServerPlayer leader) {
		Check c = BY_LEADER.get(leader.getUUID());
		if (c != null) launch(leader.level().getServer(), c);
	}

	public static void cancel(ServerPlayer leader) {
		Check c = BY_LEADER.remove(leader.getUUID());
		if (c == null) return;
		refund(leader, c);
		for (UUID id : Parties.memberIds(leader)) {
			ServerPlayer m = leader.level().getServer().getPlayerList().getPlayer(id);
			if (m != null) m.sendSystemMessage(Component.literal("Départ annulé par le chef.").withStyle(ChatFormatting.GRAY));
		}
	}

	private static void refund(ServerPlayer leader, Check c) {
		if (c.key == null || leader == null || leader.isCreative()) return;
		if (!leader.getInventory().add(c.key)) leader.spawnAtLocation(leader.level(), c.key);
		c.key = null;
	}

	private static void launch(MinecraftServer s, Check c) {
		BY_LEADER.remove(c.leader);
		ServerPlayer leader = s.getPlayerList().getPlayer(c.leader);
		if (leader == null) return;
		DECLINED.clear();
		for (var e : c.answers.entrySet()) if (!e.getValue()) DECLINED.add(e.getKey());
		// Sans réponse : restent sur place aussi.
		for (UUID id : Parties.memberIds(leader)) if (!c.answers.containsKey(id)) DECLINED.add(id);
		launching = true;
		boolean ok;
		try {
			ok = Dungeons.start(leader, c.dungeon, c.onWin);
		} finally {
			launching = false;
			DECLINED.clear();
		}
		if (!ok) refund(leader, c);
		else if (c.key != null) Dungeons.attachRefundKey(leader, c.key);
	}
}
