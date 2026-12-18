package com.carlostm2.rpgmod.rpg;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.spell.Spell;
import com.carlostm2.rpgmod.spell.Spells;
import com.carlostm2.rpgmod.spell.kit.UtilitySpells;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Arbre de talents : 1 point tous les 15 niveaux (13 au niveau 200), à répartir dans 7 talents de sa classe principale.
 * Les talents renforcent un sort précis (puissance, recharge), toute la classe (mana, éléments, utilitaires, ultime)
 * ou débloquent une clé de voûte propre à la classe (après 6 points dépensés). Réinitialisation gratuite hors combat.
 */
public final class Talents {
	public static final int LEVELS_PER_POINT = 15, KEYSTONE_GATE = 6;

	public enum Kind {
		PUISSANCE(3), CELERITE(3), ECONOMIE(3), HARMONIE(3), POLYVALENCE(2), ULTIME(2), CLE(1);

		public final int maxRank;

		Kind(int maxRank) {
			this.maxRank = maxRank;
		}
	}

	/** Un talent d'une classe ; {@code spell} : sort visé (puissance, célérité), sinon null. */
	public record Talent(String id, Kind kind, String name, String desc, Spell spell) {
		public int maxRank() {
			return kind.maxRank;
		}
	}

	/** "id:rang,id:rang" (talents de la classe principale). */
	public static final AttachmentType<String> DATA = AttachmentRegistry.create(RpgMod.id("talents"), b -> b
			.persistent(com.mojang.serialization.Codec.STRING)
			.initializer(() -> "")
			.copyOnDeath()
			.syncWith(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8, AttachmentSyncPredicate.targetOnly()));

	private static final Map<RpgClass, List<Talent>> TREES = new java.util.concurrent.ConcurrentHashMap<>();

	private Talents() {
	}

	public static void init() {
		// Le registre de sorts doit être prêt : arbre construit à la première demande.
		net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> CACHE.remove(h.getPlayer().getUUID()));
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s -> CACHE.clear());
	}

	/** Clés de voûte : un effet propre à chaque classe. */
	private static String[] keystone(RpgClass c) {
		return switch (c) {
			case GUERRIER -> new String[]{"Rage du berserker", "+15 % de dégâts sous 50 % de PV."};
			case GARDIEN -> new String[]{"Bastion", "-10 % de dégâts subis."};
			case VOLEUR -> new String[]{"Assassinat", "+25 % de dégâts sur une cible à plus de 80 % de PV."};
			case MOINE -> new String[]{"Paix intérieure", "Tes soins sont 20 % plus forts."};
			case CHASSEUR -> new String[]{"Œil du prédateur", "+20 % de dégâts sur une cible à plus de 10 blocs."};
			case MAGE -> new String[]{"Flux arcanique", "+12 % de dégâts des sorts tant que ton mana dépasse 70 %."};
			case LANCIER -> new String[]{"Allonge", "+15 % de dégâts sur une cible à 4 blocs ou plus."};
			case FAUCHEUR -> new String[]{"Moisson", "Tu te soignes de 3 % des dégâts que tu infliges."};
			case INVOCATEUR -> new String[]{"Lien spirituel", "Tes invocations font 20 % de dégâts en plus."};
			case MECANICIEN -> new String[]{"Surrégime", "-10 % de recharge sur tous tes sorts."};
			case SANS_CLASSE -> new String[]{"Polyvalence", "+5 % de dégâts par classe maîtrisée (max +25 %)."};
		};
	}

	public static List<Talent> tree(RpgClass c) {
		if (c == null) return List.of();
		return TREES.computeIfAbsent(c, Talents::build);
	}

	private static List<Talent> build(RpgClass c) {
		List<Spell> dmg = new ArrayList<>();
		for (Spell s : Spells.of(c)) {
			if (s.level() <= 50 && !s.ultimate() && !UtilitySpells.isUtility(s) && s.baseDamage() > 0) dmg.add(s);
		}
		Spell strong = null, slow = null;
		for (Spell s : dmg) if (strong == null || s.baseDamage() > strong.baseDamage()) strong = s;
		for (Spell s : dmg) if (s != strong && (slow == null || s.cooldown() > slow.cooldown())) slow = s;
		List<Talent> t = new ArrayList<>();
		if (strong != null) t.add(new Talent("puissance", Kind.PUISSANCE, "Maîtrise : " + strong.name(), "+10 % de dégâts de " + strong.name() + " par rang.", strong));
		if (slow != null) t.add(new Talent("celerite", Kind.CELERITE, "Célérité : " + slow.name(), "-8 % de recharge de " + slow.name() + " par rang.", slow));
		t.add(new Talent("economie", Kind.ECONOMIE, "Économie de mana", "-6 % de mana sur tous tes sorts par rang.", null));
		t.add(new Talent("harmonie", Kind.HARMONIE, "Harmonie élémentaire", "+5 % de dégâts élémentaires par rang.", null));
		t.add(new Talent("polyvalence", Kind.POLYVALENCE, "Polyvalence", "-10 % de recharge des utilitaires par rang.", null));
		t.add(new Talent("ultime", Kind.ULTIME, "Ultime aiguisé", "-8 % de recharge de l'ultime par rang.", null));
		String[] k = keystone(c);
		t.add(new Talent("cle", Kind.CLE, k[0], k[1] + " · 6 pts avant", null));
		return t;
	}

	// ------------------------------------------------------------------ données

	/** Cache des rangs décodés : la chaîne n'est relue que si elle change (ou si le nombre de points change). */
	private record Cached(String raw, int points, Map<String, Integer> ranks) {
	}

	private static final Map<java.util.UUID, Cached> CACHE = new java.util.concurrent.ConcurrentHashMap<>();

	/** Rangs du joueur (table en lecture seule, décodée une fois par changement). */
	public static Map<String, Integer> ranks(Player p) {
		String raw = ((AttachmentTarget) p).getAttachedOrElse(DATA, "");
		int pts = points(p);
		Cached c = CACHE.get(p.getUUID());
		if (c != null && c.raw().equals(raw) && c.points() == pts) return c.ranks();
		Map<String, Integer> m = java.util.Collections.unmodifiableMap(decode(p));
		CACHE.put(p.getUUID(), new Cached(((AttachmentTarget) p).getAttachedOrElse(DATA, ""), pts, m));
		return m;
	}

	private static Map<String, Integer> decode(Player p) {
		Map<String, Integer> m = new LinkedHashMap<>();
		String s = ((AttachmentTarget) p).getAttachedOrElse(DATA, "");
		for (String part : s.split(",")) {
			int i = part.indexOf(':');
			if (i <= 0) continue;
			try {
				m.put(part.substring(0, i), Integer.parseInt(part.substring(i + 1)));
			} catch (NumberFormatException ignored) {
			}
		}
		// Plus de rangs que de points (renaissance, perte de niveau) : les talents sont purgés.
		int total = 0;
		for (int v : m.values()) total += v;
		if (total > points(p)) {
			((AttachmentTarget) p).setAttached(DATA, "");
			return new LinkedHashMap<>();
		}
		return m;
	}

	private static void save(Player p, Map<String, Integer> m) {
		StringBuilder b = new StringBuilder();
		for (var e : m.entrySet()) {
			if (e.getValue() <= 0) continue;
			if (!b.isEmpty()) b.append(',');
			b.append(e.getKey()).append(':').append(e.getValue());
		}
		((AttachmentTarget) p).setAttached(DATA, b.toString());
	}

	public static int rank(Player p, String id) {
		return ranks(p).getOrDefault(id, 0);
	}

	public static int points(Player p) {
		return RpgAttachments.get(p).level() / LEVELS_PER_POINT;
	}

	public static int spent(Player p) {
		int n = 0;
		for (int v : ranks(p).values()) n += v;
		return n;
	}

	/** Dépense un point ; renvoie un message d'erreur ou null. */
	public static String spend(ServerPlayer p, String id) {
		RpgClass c = RpgAttachments.get(p).clazz().orElse(null);
		Talent t = null;
		for (Talent x : tree(c)) if (x.id().equals(id)) t = x;
		if (t == null) return "Talent inconnu.";
		Map<String, Integer> m = new LinkedHashMap<>(ranks(p));
		int cur = m.getOrDefault(id, 0);
		if (cur >= t.maxRank()) return "Ce talent est au maximum.";
		if (spent(p) >= points(p)) return "Plus de point de talent (1 tous les " + LEVELS_PER_POINT + " niveaux).";
		if (t.kind() == Kind.CLE && spent(p) < KEYSTONE_GATE) return "La clé de voûte demande " + KEYSTONE_GATE + " points déjà dépensés.";
		m.put(id, cur + 1);
		save(p, m);
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✦ Talent : " + t.name() + " (rang " + (cur + 1) + "/" + t.maxRank() + ")").withStyle(ChatFormatting.GOLD));
		return null;
	}

	/** Efface tous les rangs sans message (renaissance). */
	public static void wipe(Player p) {
		((AttachmentTarget) p).setAttached(DATA, "");
	}

	public static void reset(ServerPlayer p) {
		save(p, new LinkedHashMap<>());
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Talents réinitialisés : tes points sont rendus.").withStyle(ChatFormatting.GRAY));
	}

	// ------------------------------------------------------------------ effets

	private static Talent find(Player p, Kind k) {
		RpgClass c = RpgAttachments.get(p).clazz().orElse(null);
		for (Talent t : tree(c)) if (t.kind() == k) return t;
		return null;
	}

	public static boolean keystone(Player p, RpgClass c) {
		return key(p, c);
	}

	private static boolean key(Player p, RpgClass c) {
		return RpgAttachments.get(p).clazz().orElse(null) == c && rank(p, "cle") > 0;
	}

	/** Multiplicateur de dégâts d'un sort (Maîtrise, Flux arcanique). */
	public static float spellDamage(Player p, Spell s) {
		float m = 1f;
		Talent t = find(p, Kind.PUISSANCE);
		if (t != null && t.spell() == s) m *= 1f + 0.10f * rank(p, "puissance");
		if (key(p, RpgClass.MAGE)) {
			RpgData d = RpgAttachments.get(p);
			if (d.mana() > 0.7f * Stats.maxMana(p)) m *= 1.12f;
		}
		return m;
	}

	/** Multiplicateur de recharge. */
	public static float cooldown(Player p, Spell s) {
		float m = 1f;
		Talent t = find(p, Kind.CELERITE);
		if (t != null && t.spell() == s) m *= 1f - 0.08f * rank(p, "celerite");
		if (UtilitySpells.isUtility(s)) m *= 1f - 0.10f * rank(p, "polyvalence");
		if (s.ultimate()) m *= 1f - 0.08f * rank(p, "ultime");
		if (key(p, RpgClass.MECANICIEN)) m *= 0.9f;
		return m;
	}

	public static float mana(Player p) {
		return 1f - 0.06f * rank(p, "economie");
	}

	public static float elemental(Player p) {
		return 1f + 0.05f * rank(p, "harmonie");
	}


	/** Dégâts infligés (clés de voûte offensives). */
	public static float outgoing(ServerPlayer p, LivingEntity victim) {
		float m = 1f;
		if (key(p, RpgClass.GUERRIER) && p.getHealth() < p.getMaxHealth() * 0.5f) m *= 1.15f;
		if (key(p, RpgClass.VOLEUR) && victim.getHealth() > victim.getMaxHealth() * 0.8f) m *= 1.25f;
		if (key(p, RpgClass.CHASSEUR) && p.distanceTo(victim) > 10) m *= 1.2f;
		if (key(p, RpgClass.LANCIER) && p.distanceTo(victim) >= 4) m *= 1.15f;
		return m;
	}

	public static float incoming(ServerPlayer p) {
		return key(p, RpgClass.GARDIEN) ? 0.9f : 1f;
	}

	public static float leech(ServerPlayer p) {
		return key(p, RpgClass.FAUCHEUR) ? 0.03f : 0f;
	}

	public static float heal(Player p) {
		return key(p, RpgClass.MOINE) ? 1.2f : 1f;
	}

	public static float summon(Player p) {
		return key(p, RpgClass.INVOCATEUR) ? 1.2f : 1f;
	}
}
