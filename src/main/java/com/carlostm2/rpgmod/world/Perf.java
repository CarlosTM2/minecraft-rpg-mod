package com.carlostm2.rpgmod.world;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import java.util.Arrays;

/** Mesure de la durée de chaque tick serveur (dernière minute) : moyenne, 95e et 99e centiles, pire tick. */
public final class Perf {
	private static final long[] NS = new long[1200];
	private static int n, head;
	private static long start;

	private Perf() {
	}

	public static void init() {
		ServerTickEvents.START_SERVER_TICK.register(s -> start = System.nanoTime());
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			NS[head] = System.nanoTime() - start;
			head = (head + 1) % NS.length;
			n = Math.min(NS.length, n + 1);
		});
	}

	/** {moyenne, p95, p99, max} en millisecondes. */
	public static double[] stats() {
		if (n == 0) return new double[4];
		long[] c = Arrays.copyOf(NS, n);
		Arrays.sort(c);
		double sum = 0;
		for (long v : c) sum += v;
		return new double[]{sum / n / 1e6, c[Math.min(n - 1, (int) (n * 0.95))] / 1e6, c[Math.min(n - 1, (int) (n * 0.99))] / 1e6, c[n - 1] / 1e6};
	}

	public static String report() {
		double[] s = stats();
		return String.format("Ticks (dernière minute, %d mesures) : moyenne %.1f ms · 95 %% ≤ %.1f ms · 99 %% ≤ %.1f ms · pire %.1f ms · constructions en attente : %d · budget %.1f ms/tick",
				n, s[0], s[1], s[2], s[3], BuildQueue.pending(), BuildQueue.budgetMs);
	}
}
