package com.carlostm2.rpgmod.item;

/** Raretés du butin. Divin et Infernal ne tombent qu'en fin de jeu (pas en V1). */
public enum ItemRarity {
	COMMUN("Commun", 0xFFFFFF, 0, 1.0f, 600),
	RARE("Rare", 0x5DADE2, 1, 1.15f, 280),
	EPIQUE("Épique", 0xAF7AC5, 2, 1.3f, 90),
	LEGENDAIRE("Légendaire", 0xF39C12, 3, 1.5f, 25),
	MYTHIQUE("Mythique", 0xE74C3C, 4, 1.75f, 5),
	DIVIN("Divin", 0xF7DC6F, 5, 2.0f, 0),
	INFERNAL("Infernal", 0x922B21, 5, 2.0f, 0);

	public final String displayName;
	public final int color;
	public final int affixes;
	public final float power;
	/** Poids de tirage de base (sur 1000). */
	public final int weight;

	ItemRarity(String displayName, int color, int affixes, float power, int weight) {
		this.displayName = displayName;
		this.color = color;
		this.affixes = affixes;
		this.power = power;
		this.weight = weight;
	}

	public static ItemRarity byName(String name) {
		for (ItemRarity r : values()) if (r.name().equals(name)) return r;
		return COMMUN;
	}

	/** Style d'infobulle (cadre de couleur) : sprites rpgmod:tooltip/<rareté>_frame et _background. */
	public net.minecraft.resources.Identifier tooltipStyle() {
		return com.carlostm2.rpgmod.RpgMod.id(name().toLowerCase(java.util.Locale.ROOT));
	}
}
