package com.carlostm2.rpgmod.spell;

import com.carlostm2.rpgmod.rpg.RpgClass;

/**
 * Un sort : coût, recharge (en ticks), dégâts de base et action.
 * Les dégâts de base montent avec le niveau du lanceur et sa stat principale (Force ou Intelligence).
 */
public record Spell(
		String id,
		String name,
		RpgClass clazz,
		int level,
		boolean ultimate,
		int mana,
		int cooldown,
		float baseDamage,
		boolean magic,
		String description,
		Action action
) {
	public enum Result {
		/** Rien ne se passe, pas de coût. */
		FAIL,
		/** Lancé : coût en mana et recharge. */
		CAST,
		/** En cours (ex. tir chargé), pas encore de coût. */
		PENDING
	}

	@FunctionalInterface
	public interface Action {
		Result cast(Caster c);
	}

	/** Raccourci pour déclarer un sort qui réussit toujours. */
	public interface Simple extends Action {
		void run(Caster c);

		@Override
		default Result cast(Caster c) {
			run(c);
			return Result.CAST;
		}
	}

	public String shortName() {
		String[] w = name.split("[ '\\-]+");
		StringBuilder b = new StringBuilder();
		for (String s : w) {
			if (s.length() > 2 || w.length == 1) b.append(Character.toUpperCase(s.charAt(0)));
			if (b.length() == 2) break;
		}
		if (b.length() < 2 && name.length() > 1) b.append(name.charAt(1));
		return b.toString();
	}
}
