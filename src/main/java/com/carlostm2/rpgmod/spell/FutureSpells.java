package com.carlostm2.rpgmod.spell;

import com.carlostm2.rpgmod.rpg.RpgClass;

import java.util.ArrayList;
import java.util.List;

/** Sorts à venir (aucun pour l'instant : les niveaux 60 à 90 sont jouables). */
public final class FutureSpells {
	public record Entry(RpgClass clazz, int level, String name, String effect) {
	}

	private static final List<Entry> ALL = new ArrayList<>();

	static {
		// Tous les sorts 60 à 90 sont maintenant jouables (kit/HighSpells). Liste gardée pour de futurs paliers.
	}

	private FutureSpells() {
	}

	private static void add(RpgClass c, int level, String name, String effect) {
		ALL.add(new Entry(c, level, name, effect));
	}

	public static List<Entry> of(RpgClass c) {
		List<Entry> out = new ArrayList<>();
		for (Entry e : ALL) if (e.clazz() == c) out.add(e);
		return out;
	}
}
