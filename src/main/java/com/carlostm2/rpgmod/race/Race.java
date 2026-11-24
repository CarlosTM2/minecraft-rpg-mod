package com.carlostm2.rpgmod.race;

import com.carlostm2.rpgmod.rpg.Element;
import com.carlostm2.rpgmod.rpg.Stat;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/**
 * Races jouables : choisies avant la classe. Chacune a une taille, des bonus de stats, une affinité
 * élémentaire (dégâts et résistance) et un pouvoir passif (voir {@link Races}).
 */
public enum Race {
	HUMAIN("humain", "Humain", 0xF0D9B5, 1.0, Element.LUMIERE, 5, 5,
			"Polyvalent et ambitieux. +10 % d'XP, +2 Chance.", "+10 % d'XP gagnée", Stat.CHANCE, 2),
	ELFE("elfe", "Elfe", 0x7DCEA0, 0.95, Element.VENT, 10, 5,
			"Agile et sensible à la magie. Voit dans le noir.", "Vision nocturne permanente", Stat.AGILITE, 3, Stat.INTELLIGENCE, 2),
	NAIN("nain", "Nain", 0xCA8A4A, 0.8, Element.TERRE, 5, 15,
			"Petit, têtu, increvable. Mine plus vite.", "Célérité de minage permanente", Stat.VITALITE, 3, Stat.FORCE, 2),
	ORC("orc", "Orc", 0x6E8B3D, 1.1, Element.TERRE, 10, 5,
			"Grand et brutal. Entre en rage quand il est blessé.", "Rage : +30 % de dégâts sous 30 % de PV", Stat.FORCE, 4, Stat.VITALITE, 1),
	DRACONIDE("draconide", "Draconide", 0xE67E22, 1.05, Element.FEU, 10, 20,
			"Sang de dragon : le feu ne le brûle pas.", "Immunisé au feu et à la lave", Stat.FORCE, 2, Stat.INTELLIGENCE, 2),
	OMBRELIN("ombrelin", "Ombrelin", 0x8E44AD, 0.9, Element.OMBRE, 10, 10,
			"Enfant de la nuit. Disparaît dans l'obscurité.", "Invisible la nuit en restant accroupi", Stat.AGILITE, 3, Stat.CHANCE, 2);

	public final String id;
	public final String displayName;
	public final int color;
	public final double scale;
	public final Element element;
	public final int elementDamage;
	public final int elementResist;
	public final String description;
	public final String passive;
	private final Map<Stat, Integer> stats = new EnumMap<>(Stat.class);

	Race(String id, String displayName, int color, double scale, Element element, int elementDamage, int elementResist,
		 String description, String passive, Object... stats) {
		this.id = id;
		this.displayName = displayName;
		this.color = color;
		this.scale = scale;
		this.element = element;
		this.elementDamage = elementDamage;
		this.elementResist = elementResist;
		this.description = description;
		this.passive = passive;
		for (int i = 0; i + 1 < stats.length; i += 2) this.stats.put((Stat) stats[i], (Integer) stats[i + 1]);
	}

	public int stat(Stat s) {
		return stats.getOrDefault(s, 0);
	}

	public Map<Stat, Integer> stats() {
		return stats;
	}

	public static Optional<Race> byId(String id) {
		for (Race r : values()) if (r.id.equals(id)) return Optional.of(r);
		return Optional.empty();
	}
}
