package com.carlostm2.rpgmod.event;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.item.Economy;
import com.carlostm2.rpgmod.rpg.Progression;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Défis hebdomadaires : chaque semaine (lundi, heure de Paris), trois défis tirés d'une liste, les mêmes pour tout le
 * serveur. Chacun rapporte de l'XP et des pièces ; les trois faits, un coffret en plus et le titre « Héros de la semaine ».
 * La progression vient des compteurs des titres (Titles.count).
 */
public final class Weekly {
	public record Challenge(String key, String label, int goal) {
		public String text() {
			return String.format(label, goal);
		}
	}

	public static final List<Challenge> POOL = List.of(
			new Challenge("duels_gagnes", "Gagner %d duels (en solo : vaincre un champion compte aussi)", 3),
			new Challenge("donjons", "Terminer %d donjons", 5),
			new Challenge("failles", "Refermer %d failles dimensionnelles", 3),
			new Challenge("raids", "Réussir %d raid", 1),
			new Challenge("titans", "Abattre %d fois le Titan des Éléments", 1),
			new Challenge("kills", "Abattre %d monstres", 1000),
			new Challenge("champions", "Vaincre %d champions", 10),
			new Challenge("crafts", "Fabriquer %d objets", 30),
			new Challenge("coffres", "Ouvrir %d coffres de bâtiments", 15),
			new Challenge("primes", "Remplir %d primes de royaume", 5),
			new Challenge("recoltes", "Faire %d récoltes de métier", 300));

	/** "semaine|clé=n,clé=n|faits" (faits : bits des défis récompensés). */
	public static final AttachmentType<String> DATA = AttachmentRegistry.create(RpgMod.id("hebdo"), b -> b
			.persistent(com.mojang.serialization.Codec.STRING)
			.initializer(() -> "")
			.copyOnDeath()
			.syncWith(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8, AttachmentSyncPredicate.targetOnly()));

	private Weekly() {
	}

	public static void init() {
		ServerPlayConnectionEvents.JOIN.register((h, s, srv) -> {
			ServerPlayer p = h.getPlayer();
			srv.execute(() -> {
				if (RpgAttachments.get(p).hasClass()) com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✦ Défis de la semaine : /rpg hebdo").withStyle(ChatFormatting.AQUA));
			});
		});
	}

	/** Numéro de la semaine (lundis, heure de Paris). */
	public static long week() {
		return Math.floorDiv(LocalDate.now(ZoneId.of("Europe/Paris")).toEpochDay() + 3, 7);
	}

	public static List<Challenge> challenges(long week) {
		List<Challenge> pool = new ArrayList<>(POOL);
		java.util.Collections.shuffle(pool, new Random(week * 7919L + 13));
		return pool.subList(0, 3);
	}

	public static List<Challenge> current() {
		return challenges(week());
	}

	// ------------------------------------------------------------------ données

	private record State(long week, Map<String, Integer> progress, int done) {
	}

	private static State state(Player p) {
		String s = ((AttachmentTarget) p).getAttachedOrElse(DATA, "");
		String[] parts = s.split("\\|", -1);
		long w = week();
		try {
			if (parts.length == 3 && Long.parseLong(parts[0]) == w) {
				Map<String, Integer> m = new LinkedHashMap<>();
				for (String kv : parts[1].split(",")) {
					int i = kv.indexOf('=');
					if (i > 0) m.put(kv.substring(0, i), Integer.parseInt(kv.substring(i + 1)));
				}
				return new State(w, m, Integer.parseInt(parts[2]));
			}
		} catch (NumberFormatException ignored) {
		}
		return new State(w, new LinkedHashMap<>(), 0);
	}

	private static void save(Player p, State st) {
		StringBuilder b = new StringBuilder();
		for (var e : st.progress.entrySet()) {
			if (!b.isEmpty()) b.append(',');
			b.append(e.getKey()).append('=').append(e.getValue());
		}
		((AttachmentTarget) p).setAttached(DATA, st.week + "|" + b + "|" + st.done);
	}

	public static int progress(Player p, String key) {
		return state(p).progress.getOrDefault(key, 0);
	}

	public static boolean done(Player p, int index) {
		return (state(p).done & (1 << index)) != 0;
	}

	/** Appelé par Titles.count. */
	public static void onCount(ServerPlayer p, String key, int amount) {
		if (amount <= 0 || "hebdo".equals(key)) return;
		// Sans arène ou sans adversaire : un champion vaincu remplace un duel gagné.
		if ("champions".equals(key)) onCountOne(p, "duels_gagnes", amount);
		onCountOne(p, key, amount);
	}

	private static void onCountOne(ServerPlayer p, String key, int amount) {
		List<Challenge> cs = current();
		int idx = -1;
		for (int i = 0; i < cs.size(); i++) if (cs.get(i).key().equals(key)) idx = i;
		if (idx < 0) return;
		State st = state(p);
		if ((st.done & (1 << idx)) != 0) return;
		Challenge c = cs.get(idx);
		int v = Math.min(c.goal(), st.progress.getOrDefault(key, 0) + amount);
		st.progress.put(key, v);
		int done = st.done;
		if (v >= c.goal()) {
			done |= 1 << idx;
			int lvl = Math.max(1, RpgAttachments.get(p).level());
			Progression.addXp(p, Progression.xpToNext(Math.min(Progression.MAX_LEVEL - 1, lvl)) / 2);
			Economy.give(p, lvl * lvl * 2 + 500);
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✦ Défi de la semaine accompli : " + c.text() + " ! (XP et pièces)").withStyle(ChatFormatting.GOLD));
			if (done == 0b111) {
				ItemStack box = com.carlostm2.rpgmod.item.LootBags.stack(com.carlostm2.rpgmod.item.LootBags.Tier.COFFRET);
				if (!p.getInventory().add(box) && !box.isEmpty()) p.spawnAtLocation((net.minecraft.server.level.ServerLevel) p.level(), box);
				com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("★ Les trois défis de la semaine sont faits : un coffret en prime !").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
				save(p, new State(st.week, st.progress, done));
				com.carlostm2.rpgmod.title.Titles.count(p, "hebdo", 1);
				return;
			}
		} else if (v % Math.max(1, c.goal() / 10) == 0) {
			p.sendOverlayMessage(Component.literal("Défi hebdo : " + c.text() + " — " + v + "/" + c.goal()).withStyle(ChatFormatting.AQUA));
		}
		save(p, new State(st.week, st.progress, done));
	}

	public static void show(ServerPlayer p) {
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✦ Défis de la semaine").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		List<Challenge> cs = current();
		for (int i = 0; i < cs.size(); i++) {
			Challenge c = cs.get(i);
			boolean ok = done(p, i);
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal((ok ? " ✔ " : " • ") + c.text() + " — " + progress(p, c.key()) + "/" + c.goal())
					.withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.GRAY));
		}
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal(" Les trois faits : un coffret et le titre « Héros de la semaine ». Nouveaux défis chaque lundi.").withStyle(ChatFormatting.DARK_GRAY));
	}
}
