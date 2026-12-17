package com.carlostm2.rpgmod.world;

import com.carlostm2.rpgmod.RpgMod;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;

/**
 * Les deux dimensions d'instances : « rpgmod:donjons » et « rpgmod:raids » (vides, sans soleil).
 * Dedans, les joueurs en survie passent en mode aventure ; ils repassent en survie dès qu'ils en sortent,
 * quel que soit le chemin (sortie, fin de partie, mort, déconnexion).
 */
public final class RpgDims {
	public static final ResourceKey<Level> DONJONS = ResourceKey.create(Registries.DIMENSION, RpgMod.id("donjons"));
	public static final ResourceKey<Level> RAIDS = ResourceKey.create(Registries.DIMENSION, RpgMod.id("raids"));
	public static final ResourceKey<Level> TOUR = ResourceKey.create(Registries.DIMENSION, RpgMod.id("tour"));
	public static final ResourceKey<Level> ABYSSES = ResourceKey.create(Registries.DIMENSION, RpgMod.id("abysses"));
	public static final ResourceKey<Level> ARCHIPEL = ResourceKey.create(Registries.DIMENSION, RpgMod.id("archipel"));
	/** Marque posée sur un joueur qu'on a mis en aventure (persistante, pour pouvoir le remettre en survie). */
	public static final String ADVENTURE_TAG = "rpgmod_aventure";

	private RpgDims() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 10 == 0) for (ServerPlayer p : server.getPlayerList().getPlayers()) updateMode(p);
		});
	}

	/**
	 * Le niveau des donjons, ou null si la dimension n'est pas chargée : l'instance est alors refusée (on ne
	 * construit jamais d'arène dans l'Overworld).
	 */
	public static ServerLevel donjons(MinecraftServer server) {
		return server.getLevel(DONJONS);
	}

	public static ServerLevel raids(MinecraftServer server) {
		return server.getLevel(RAIDS);
	}

	/** Message au joueur quand une dimension d'instance manque. */
	public static void missing(ServerPlayer p, String what) {
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Impossible d'ouvrir " + what + " : sa dimension n'est pas chargée sur ce monde. Rien n'a été consommé.")
				.withStyle(ChatFormatting.RED));
		RpgMod.LOGGER.warn("Dimension d'instance absente pour {}", what);
	}

	public static ServerLevel tour(MinecraftServer server) {
		return server.getLevel(TOUR);
	}

	/** Anciennes arènes de secours construites dans l'Overworld (versions précédentes). */
	public static boolean inLegacyArena(ServerPlayer p) {
		if (p.level().dimension() != Level.OVERWORLD || p.getY() < 240) return false;
		double x = p.getX(), z = p.getZ();
		return (x >= 3_999_900 && x < 4_030_000 && z >= 3_999_900 && z < 4_000_500)
				|| (x >= 4_999_900 && x < 5_020_000 && z >= 4_999_900 && z < 5_000_100)
				|| (x >= 5_999_900 && x < 6_014_000 && z >= 5_999_900 && z < 6_000_100);
	}

	public static boolean isInstanceDim(Level level) {
		return level.dimension() == DONJONS || level.dimension() == RAIDS || level.dimension() == TOUR;
	}

	/** Dans un donjon ou un raid (même hors des dimensions dédiées, en mode de secours). */
	public static boolean inInstance(ServerPlayer p) {
		return isInstanceDim(p.level()) || com.carlostm2.rpgmod.dungeon.Dungeons.instanceOf(p) != null
				|| com.carlostm2.rpgmod.raid.Raids.instanceOf(p) != null || com.carlostm2.rpgmod.tower.Towers.instanceOf(p) != null;
	}

	public static void updateMode(ServerPlayer p) {
		if (!p.isAlive()) return;
		GameType mode = p.gameMode();
		boolean in = inInstance(p);
		if (in && mode == GameType.SURVIVAL) {
			p.setGameMode(GameType.ADVENTURE);
			p.addTag(ADVENTURE_TAG);
			p.sendOverlayMessage(Component.literal("Mode aventure : on ne casse ni ne pose de blocs ici.").withStyle(ChatFormatting.GRAY));
		} else if (!in && p.entityTags().contains(ADVENTURE_TAG)) {
			p.removeTag(ADVENTURE_TAG);
			if (mode == GameType.ADVENTURE) p.setGameMode(GameType.SURVIVAL);
		}
	}
}
