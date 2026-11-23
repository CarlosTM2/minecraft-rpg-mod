package com.carlostm2.rpgmod.spell;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;

/** Actions différées ou répétées (en ticks serveur). */
public final class Tasks {
	private static final class Task {
		long next;
		final int every;
		final int count;
		final IntPredicate body;
		int done;

		Task(long next, int every, int count, IntPredicate body) {
			this.next = next;
			this.every = every;
			this.count = count;
			this.body = body;
		}
	}

	private static final List<Task> TASKS = new ArrayList<>();
	private static final List<Task> PENDING = new ArrayList<>();

	private Tasks() {
	}

	/** Lance une action dans {@code delay} ticks (0 = au prochain passage). */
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
			if (now < t.next) return false;
			boolean go;
			try {
				go = t.body.test(t.done);
			} catch (RuntimeException ex) {
				com.carlostm2.rpgmod.SelfTest.error("action de sort", ex);
				return true;
			}
			t.done++;
			t.next = now + t.every;
			return !go || t.done >= t.count;
		});
	}

	public static void clear() {
		TASKS.clear();
		PENDING.clear();
	}
}
