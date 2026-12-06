package com.carlostm2.rpgmod.item;

/** Matériau d'une arme, selon son niveau : il change son apparence et son nom. */
public enum WeaponTier {
	FER("", "", 1),
	MITHRIL("_mithril", " en mithril", 14),
	OBSIDIENNE("_obsidienne", " d'obsidienne", 29),
	DRACONIQUE("_draconique", " draconique", 43),
	RUNIQUE("_runique", " runique", 58),
	CELESTE("_celeste", " céleste", 76),
	ABYSSAL("_abyssal", " abyssal", 89),
	// Au-delà du niveau 100 (Ascension) : un matériau tous les ~20 niveaux, à des niveaux irréguliers.
	PRIMORDIAL("_primordial", " primordial", 112),
	STELLAIRE("_stellaire", " stellaire", 131),
	TEMPOREL("_temporel", " temporel", 153),
	ECLIPSE("_eclipse", " d'éclipse", 174),
	DIVIN("_divin", " divin", 193);

	public final String suffix;
	public final String nameSuffix;
	public final int minLevel;

	WeaponTier(String suffix, String nameSuffix, int minLevel) {
		this.suffix = suffix;
		this.nameSuffix = nameSuffix;
		this.minLevel = minLevel;
	}

	public static WeaponTier forLevel(int level) {
		WeaponTier best = FER;
		for (WeaponTier t : values()) if (level >= t.minLevel) best = t;
		return best;
	}
}
