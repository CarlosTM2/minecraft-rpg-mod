package com.carlostm2.rpgmod.world;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * Prégénération douce autour d'un point : un chunk à la fois, et seulement quand le tick précédent a laissé de la
 * marge. Utile avant une soirée sur un serveur à disques mécaniques : l'exploration de terrain neuf coûte alors moins.
 */
public final class Pregen {
	private static ServerLevel level;
	private static int cx, cz, radius, ring, side, step, done, total;
	private static long lastTickStart, lastTickNs;
	private static CommandSourceStack source;

	private Pregen() {
	}

	public static void init() {
		ServerTickEvents.START_SERVER_TICK.register(s -> lastTickStart = System.nanoTime());
		ServerTickEvents.END_SERVER_TICK.register(Pregen::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> level = null);
	}

	public static void start(CommandSourceStack src, ServerLevel l, int centerX, int centerZ, int radiusChunks) {
		level = l;
		cx = centerX >> 4;
		cz = centerZ >> 4;
		radius = radiusChunks;
		ring = 0;
		side = 0;
		step = 0;
		done = 0;
		total = (2 * radius + 1) * (2 * radius + 1);
		source = src;
		src.sendSuccess(() -> Component.literal("Prégénération de " + total + " chunks (rayon " + radius + ") lancée. Elle s'adapte à la charge du serveur."), true);
	}

	public static void stop(CommandSourceStack src) {
		level = null;
		src.sendSuccess(() -> Component.literal("Prégénération arrêtée (" + done + "/" + total + ")."), true);
	}

	/** Prochain chunk sur une spirale carrée, ou null quand c'est fini. */
	private static int[] next() {
		if (ring == 0) {
			ring = 1;
			return new int[]{cx, cz};
		}
		if (ring > radius) return null;
		int len = 2 * ring;
		int x, z;
		switch (side) {
			case 0 -> { x = cx - ring + step; z = cz - ring; }
			case 1 -> { x = cx + ring; z = cz - ring + step; }
			case 2 -> { x = cx + ring - step; z = cz + ring; }
			default -> { x = cx - ring; z = cz + ring - step; }
		}
		if (++step >= len) {
			step = 0;
			if (++side == 4) {
				side = 0;
				ring++;
			}
		}
		return new int[]{x, z};
	}

	private static void tick(MinecraftServer server) {
		long tickNs = System.nanoTime() - lastTickStart;
		long prev = lastTickNs;
		lastTickNs = tickNs;
		if (level == null) return;
		// On ne génère que si le tick précédent était léger (moins de 30 ms) et qu'il n'y a pas de construction en cours.
		if (prev > 30_000_000L || BuildQueue.pending() > 0) return;
		int[] c = next();
		if (c == null) {
			int n = done;
			if (source != null) source.sendSuccess(() -> Component.literal("Prégénération terminée : " + n + " chunks.").withStyle(ChatFormatting.GREEN), true);
			level = null;
			return;
		}
		level.getChunk(c[0], c[1], ChunkStatus.FULL, true);
		done++;
		if (done % Math.max(1, total / 20) == 0 && source != null) {
			int pct = done * 100 / total;
			source.sendSuccess(() -> Component.literal("Prégénération : " + pct + " %").withStyle(ChatFormatting.GRAY), false);
		}
	}
}
