package com.carlostm2.rpgmod.world;

import com.carlostm2.rpgmod.RpgMod;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Constructions des instances (donjons, raids) étalées sur plusieurs ticks, avec un budget de temps partagé entre
 * toutes les constructions en cours : on évite les gros pics quand deux groupes partent en même temps.
 */
public final class BuildQueue {
	/** Budget par tick, en millisecondes (réglable : /rpg admin budget). */
	public static double budgetMs = 2.0;
	private static final int FLAGS = 2 | 16;

	/** Liste d'écritures de blocs à faire. */
	public static final class Ops {
		final List<BlockPos> pos = new ArrayList<>();
		final List<BlockState> states = new ArrayList<>();

		public void add(int x, int y, int z, BlockState s) {
			pos.add(new BlockPos(x, y, z));
			states.add(s);
		}

		public int size() {
			return pos.size();
		}
	}

	private static final class Job {
		final ServerLevel level;
		final Ops ops;
		final Runnable done;
		/** Faux : le chantier est annulé (instance expirée) ; plus aucun bloc ni rappel. */
		final java.util.function.BooleanSupplier alive;
		int i;
		long started = System.nanoTime();

		Job(ServerLevel level, Ops ops, Runnable done, java.util.function.BooleanSupplier alive) {
			this.level = level;
			this.ops = ops;
			this.done = done;
			this.alive = alive;
		}
	}

	private static final Deque<Job> JOBS = new ArrayDeque<>();

	private BuildQueue() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(s -> tick());
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
			// Arrêt du serveur : on termine tout ce qui reste (les mondes doivent rester cohérents).
			while (!JOBS.isEmpty()) {
				Job j = JOBS.poll();
				if (!j.alive.getAsBoolean()) continue;
				for (; j.i < j.ops.size(); j.i++) j.level.setBlock(j.ops.pos.get(j.i), j.ops.states.get(j.i), FLAGS);
			}
		});
	}

	public static void submit(ServerLevel level, Ops ops, Runnable done) {
		submit(level, ops, done, () -> true);
	}

	public static void submit(ServerLevel level, Ops ops, Runnable done, java.util.function.BooleanSupplier alive) {
		if (!ops.pos.isEmpty()) {
			int x0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
			for (var p : ops.pos) {
				x0 = Math.min(x0, p.getX()); z0 = Math.min(z0, p.getZ()); x1 = Math.max(x1, p.getX()); z1 = Math.max(z1, p.getZ());
			}
			DropSweep.zone(level, new net.minecraft.world.phys.AABB(x0, level.getMinY(), z0, x1 + 1, level.getMaxY(), z1 + 1));
		}
		JOBS.add(new Job(level, ops, done, alive));
	}

	public static int pending() {
		return JOBS.size();
	}

	private static void tick() {
		if (JOBS.isEmpty()) return;
		long deadline = System.nanoTime() + (long) (budgetMs * 1_000_000);
		while (!JOBS.isEmpty()) {
			Job j = JOBS.peek();
			if (!j.alive.getAsBoolean()) {
				JOBS.poll();
				continue;
			}
			int end = Math.min(j.ops.size(), j.i + 128);
			for (; j.i < end; j.i++) j.level.setBlock(j.ops.pos.get(j.i), j.ops.states.get(j.i), FLAGS);
			if (j.i >= j.ops.size()) {
				JOBS.poll();
				if (com.carlostm2.rpgmod.SelfTest.ACTIVE)
					RpgMod.LOGGER.info("Construction : {} blocs en {} ms", j.ops.size(), (System.nanoTime() - j.started) / 1_000_000);
				try {
					j.done.run();
				} catch (RuntimeException ex) {
					RpgMod.LOGGER.error("Fin de construction en erreur", ex);
				}
			}
			if (System.nanoTime() >= deadline) return;
		}
	}
}
