package com.carlostm2.rpgmod.item;

import com.carlostm2.rpgmod.rpg.Stat;

/** Bijoux : type (emplacement) et pierre (stat principale). */
public final class Jewel {
	public enum Type {
		COLLIER("collier", "Collier"), ANNEAU("anneau", "Anneau"), BRACELET("bracelet", "Bracelet"), RELIQUE("relique", "Relique");

		public final String id;
		public final String displayName;

		Type(String id, String displayName) {
			this.id = id;
			this.displayName = displayName;
		}
	}

	public enum Gem {
		RUBIS("rubis", "de rubis", Stat.FORCE, 0xDC2832),
		EMERAUDE("emeraude", "d'émeraude", Stat.AGILITE, 0x28BE5A),
		SAPHIR("saphir", "de saphir", Stat.INTELLIGENCE, 0x326EE6),
		AMBRE("ambre", "d'ambre", Stat.VITALITE, 0xF0961E),
		AMETHYSTE("amethyste", "d'améthyste", Stat.SAGESSE, 0xA050D2),
		TOPAZE("topaze", "de topaze", Stat.CHANCE, 0xF5D73C),
		JASPE("jaspe", "de jaspe", Stat.DEXTERITE, 0xE8B020);

		public final String id;
		public final String suffix;
		public final Stat stat;
		public final int color;

		Gem(String id, String suffix, Stat stat, int color) {
			this.id = id;
			this.suffix = suffix;
			this.stat = stat;
			this.color = color;
		}
	}

	/** Emplacements de bijoux : 0 collier, 1 et 2 anneaux, 3 bracelet. */
	public static final int SLOTS = 5, RELIC_SLOT = 4;
	public static final String[] SLOT_NAMES = {"Collier", "Anneau", "Anneau", "Bracelet", "Relique"};

	public static Type slotType(int slot) {
		return switch (slot) {
			case 0 -> Type.COLLIER;
			case 3 -> Type.BRACELET;
			case 4 -> Type.RELIQUE;
			default -> Type.ANNEAU;
		};
	}

	private Jewel() {
	}
}
