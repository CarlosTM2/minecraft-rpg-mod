package com.carlostm2.rpgmod.event;

import com.carlostm2.rpgmod.RpgMod;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.level.ServerLevel;

import java.util.HashMap;
import java.util.Map;

/**
 * Calendrier des événements, sauvegardé avec le monde (Overworld) : chaque sauvegarde a ses propres échéances
 * (marchand mystérieux, boss mondial, portails, Dévoreur), comparées à sa propre horloge de jeu.
 */
public final class WorldClock {
	public static final AttachmentType<Map<String, Long>> SCHEDULE = AttachmentRegistry.create(RpgMod.id("calendrier"), b -> b
			.persistent(com.mojang.serialization.Codec.unboundedMap(com.mojang.serialization.Codec.STRING, com.mojang.serialization.Codec.LONG))
			.initializer(HashMap::new));

	private WorldClock() {
	}

	/** Échéance enregistrée, ou -1. */
	public static long get(ServerLevel ow, String key) {
		Long v = ((AttachmentTarget) ow).getAttachedOrCreate(SCHEDULE).get(key);
		return v == null ? -1 : v;
	}

	public static void set(ServerLevel ow, String key, long tick) {
		Map<String, Long> m = new HashMap<>(((AttachmentTarget) ow).getAttachedOrCreate(SCHEDULE));
		m.put(key, tick);
		((AttachmentTarget) ow).setAttached(SCHEDULE, m);
	}

	/** Échéance de ce monde, tirée entre {@code minMin} et {@code maxMin} minutes si elle n'existe pas encore. */
	public static long next(ServerLevel ow, String key, int minMin, int maxMin) {
		long v = get(ow, key);
		if (v < 0) {
			v = ow.getGameTime() + 20L * 60 * (minMin + ow.getRandom().nextInt(maxMin - minMin + 1));
			set(ow, key, v);
		}
		return v;
	}

	/** Tire la prochaine échéance à partir de maintenant. */
	public static void reschedule(ServerLevel ow, String key, int minMin, int maxMin) {
		set(ow, key, ow.getGameTime() + 20L * 60 * (minMin + ow.getRandom().nextInt(maxMin - minMin + 1)));
	}
}
