package com.carlostm2.rpgmod.event;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.rpg.Progression;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.title.Titles;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Carnet de découvertes : les grands lieux de la région (capitale, temple, citadelle, panthéon, tour, halle, arène,
 * phare, ponton…) sont enregistrés à leur construction (positions sauvegardées avec le monde). Entrer à moins de 24
 * blocs d'un lieu pour la première fois l'inscrit au carnet : titre à l'écran, son, XP (un dixième de niveau).
 * Titres : Explorateur (5 lieux), Cartographe du royaume (tous).
 */
public final class Discoveries {
	public static final AttachmentType<Map<String, Long>> PLACES = AttachmentRegistry.create(RpgMod.id("lieux"),
			b -> b.persistent(Codec.unboundedMap(Codec.STRING, Codec.LONG)).initializer(HashMap::new));

	/** Noms affichés, dans l'ordre du carnet. */
	public static final Map<String, String> NAMES = new LinkedHashMap<>();

	static {
		NAMES.put("capitale", "La Capitale");
		NAMES.put("temple", "Le Temple des Éléments");
		NAMES.put("citadelle", "La Citadelle du Crépuscule");
		NAMES.put("pantheon", "Le Panthéon des Classes");
		NAMES.put("observatoire", "La Tour de l'Astrologue");
		NAMES.put("halle", "La Halle du Carrefour");
		NAMES.put("arene", "L'Arène des Champions");
		NAMES.put("phare", "Le Phare des Brumes");
		NAMES.put("ponton", "Le Ponton du Lac");
		NAMES.put("duels", "Le Cercle des Duellistes");
		NAMES.put("plan_elementaire", "Le Plan élémentaire");
		NAMES.put("royaume_des_ombres", "Le Royaume des Ombres");
		NAMES.put("abysses_profondes", "Les Abysses profondes");
		for (var k : com.carlostm2.rpgmod.kingdom.Kingdom.values()) {
			if (k == com.carlostm2.rpgmod.kingdom.Kingdom.ALDORIA) continue;
			NAMES.put("capitale_" + k.id, k.name + ", capitale des " + k.people);
			String w = com.carlostm2.rpgmod.kingdom.Landmarks.name(k);
			if (w != null) NAMES.put("merveille_" + k.id, w + " (" + k.name + ")");
		}
	}

	private Discoveries() {
	}

	public static void init() {
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(Discoveries::tick);
	}

	static AttachmentTarget at(ServerLevel l) {
		return (AttachmentTarget) l.getServer().overworld();
	}

	public static void register(ServerLevel l, String id, BlockPos pos) {
		Map<String, Long> m = new HashMap<>(at(l).getAttachedOrCreate(PLACES));
		m.put(id, pos.asLong());
		at(l).setAttached(PLACES, m);
	}

	/** Position enregistrée d'un lieu, ou null. */
	public static BlockPos place(ServerLevel l, String id) {
		Map<String, Long> m = at(l).getAttached(PLACES);
		Long v = m == null ? null : m.get(id);
		return v == null ? null : BlockPos.of(v);
	}

	public static boolean known(ServerPlayer p, String id) {
		return Titles.counter(p, "decouverte_" + id) > 0;
	}

	public static int count(ServerPlayer p) {
		int n = 0;
		for (String id : NAMES.keySet()) if (known(p, id)) n++;
		return n;
	}

	private static void tick(MinecraftServer srv) {
		if (srv.getTickCount() % 40 != 0) return;
		ServerLevel ow = srv.overworld();
		Map<String, Long> m = at(ow).getAttached(PLACES);
		if (m == null || m.isEmpty()) return;
		for (ServerPlayer p : ow.players()) {
			if (p.isSpectator()) continue;
			for (var e : m.entrySet()) {
				if (!NAMES.containsKey(e.getKey()) || known(p, e.getKey())) continue;
				BlockPos c = BlockPos.of(e.getValue());
				double dx = p.getX() - c.getX(), dz = p.getZ() - c.getZ();
				double r = e.getKey().startsWith("capitale") ? 60 : 24;
				if (dx * dx + dz * dz < r * r) discover(p, e.getKey());
			}
		}
	}

	public static void discover(ServerPlayer p, String id) {
		if (known(p, id)) return;
		Titles.count(p, "decouverte_" + id, 1);
		Titles.count(p, "decouvertes", 1);
		int n = count(p), total = NAMES.size();
		int xp = Progression.xpToNext(Math.max(1, RpgAttachments.get(p).level())) / 10;
		Progression.addXp(p, xp);
		p.connection.send(new ClientboundSetTitleTextPacket(Component.literal(NAMES.get(id)).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
		p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal("Découverte " + n + "/" + total).withStyle(ChatFormatting.GRAY)));
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✦ Lieu découvert : " + NAMES.get(id) + " (" + n + "/" + total + ", +" + xp + " XP)").withStyle(ChatFormatting.GOLD));
		p.level().playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.7f, 1.3f);
	}
}
