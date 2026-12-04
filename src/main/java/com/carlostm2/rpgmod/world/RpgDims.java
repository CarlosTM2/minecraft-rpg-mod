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
	/** Marque posée sur un joueur qu'on a mis en aventure (persistante, pour pouvoir le remettre en survie). */
	public static final String ADVENTURE_TAG = "rpgmod_aventure";

	private RpgDims() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 10 == 0) for (ServerPlayer p : server.getPlayerList().getPlayers()) updateMode(p);
		});
	}

	/** Le niveau des donjons, ou l'overworld si la dimension n'est pas chargée (monde trop ancien, pack désactivé). */
	public static ServerLevel donjons(MinecraftServer server) {
		ServerLevel l = server.getLevel(DONJONS);
		return l != null ? l : server.overworld();
	}

	public static ServerLevel raids(MinecraftServer server) {
		ServerLevel l = server.getLevel(RAIDS);
		return l != null ? l : server.overworld();
	}

	public static ServerLevel tour(MinecraftServer server) {
		ServerLevel l = server.getLevel(TOUR);
		return l != null ? l : server.overworld();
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
