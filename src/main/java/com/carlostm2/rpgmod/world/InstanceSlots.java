package com.carlostm2.rpgmod.world;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.BitSet;
import java.util.HashMap;
import java.util.Map;

/**
 * Emplacements d'arène, par dimension : on ne réutilise jamais un emplacement encore occupé. Les emplacements
 * sont libérés à la fermeture de l'instance (et tous à l'arrêt du serveur).
 */
public final class InstanceSlots {
	public static final int CAPACITY = 64;
	private static final Map<ResourceKey<Level>, BitSet> USED = new HashMap<>();

	private InstanceSlots() {
	}

	/** Premier emplacement libre, ou -1 si la dimension est pleine. */
	public static synchronized int allocate(ResourceKey<Level> dim) {
		BitSet used = USED.computeIfAbsent(dim, k -> new BitSet(CAPACITY));
		int slot = used.nextClearBit(0);
		if (slot >= CAPACITY) return -1;
		used.set(slot);
		return slot;
	}

	public static synchronized void release(ResourceKey<Level> dim, int slot) {
		BitSet used = USED.get(dim);
		if (used != null && slot >= 0) used.clear(slot);
	}

	public static synchronized boolean isUsed(ResourceKey<Level> dim, int slot) {
		BitSet used = USED.get(dim);
		return used != null && used.get(slot);
	}

	public static synchronized void clear() {
		USED.clear();
	}
}
