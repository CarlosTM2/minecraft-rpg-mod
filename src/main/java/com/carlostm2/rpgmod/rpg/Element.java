package com.carlostm2.rpgmod.rpg;

import java.util.Optional;

/** Les 7 éléments, choisis au niveau 50. Ils s'ajoutent à tous les sorts et, plus faiblement, aux attaques de base. */
public enum Element {
	FEU("feu", "Feu", 0xE74C3C, "flame"),
	EAU("eau", "Eau", 0x3498DB, "drop"),
	VENT("vent", "Vent", 0xA3E4D7, "tornado"),
	TERRE("terre", "Terre", 0xA0522D, "rock"),
	FOUDRE("foudre", "Foudre", 0xF4D03F, "bolt"),
	LUMIERE("lumiere", "Lumière", 0xFDFEFE, "crown"),
	OMBRE("ombre", "Ombre", 0x6C3483, "swirl");

	public static final int UNLOCK_LEVEL = 50;

	public final String id;
	public final String displayName;
	public final int color;
	public final String icon;

	Element(String id, String displayName, int color, String icon) {
		this.id = id;
		this.displayName = displayName;
		this.color = color;
		this.icon = icon;
	}

	public static Optional<Element> byId(String id) {
		for (Element e : values()) if (e.id.equals(id)) return Optional.of(e);
		return Optional.empty();
	}
}
