package com.carlostm2.rpgmod.spell;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;

/** Actions différées ou répétées (en ticks serveur). */
public final class Tasks {
	private record Task(long start, int every, int count, IntPredicate body) {
	}

	private static final List<Task> TASKS = new ArrayList<>();
	private static final List<Task> PENDING = new ArrayList<>();

	private Tasks() {
	}

	/** Lance une action dans {@code delay} ticks. */
	public static void later(int delay, Runnable r) {
		PENDING.add(new Task(Effects.now() + delay, 1, 1, i -> {
			r.run();
			return true;
		}));
	}

	/**
	 * Répète une action {@code count} fois, toutes les {@code every} ticks, en commençant tout de suite.
	 * L'action reçoit le numéro de la répétition et renvoie false pour s'arrêter avant la fin.
	 */
	public static void repeat(int every, int count, IntPredicate body) {
		PENDING.add(new Task(Effects.now(), Math.max(1, every), count, body));
	}

	public static void tick() {
		TASKS.addAll(PENDING);
		PENDING.clear();
		long now = Effects.now();
		TASKS.removeIf(t -> {
			if (now < t.start) return false;
			long elapsed = now - t.start;
			if (elapsed % t.every != 0) return false;
			int i = (int) (elapsed / t.every);
			if (i >= t.count) return true;
			boolean go;
			try {
				go = t.body.test(i);
			} catch (RuntimeException ex) {
				com.carlostm2.rpgmod.RpgMod.LOGGER.error("Erreur dans une action de sort", ex);
				return true;
			}
			return !go || i + 1 >= t.count;
		});
	}

	public static void clear() {
		TASKS.clear();
		PENDING.clear();
	}
}
