package com.carlostm2.rpgmod.spell;

import com.carlostm2.rpgmod.rpg.RpgClass;
import com.carlostm2.rpgmod.spell.kit.ChasseurSpells;
import com.carlostm2.rpgmod.spell.kit.FaucheurSpells;
import com.carlostm2.rpgmod.spell.kit.GardienSpells;
import com.carlostm2.rpgmod.spell.kit.GuerrierSpells;
import com.carlostm2.rpgmod.spell.kit.InvocateurSpells;
import com.carlostm2.rpgmod.spell.kit.LancierSpells;
import com.carlostm2.rpgmod.spell.kit.MageSpells;
import com.carlostm2.rpgmod.spell.kit.MecanicienSpells;
import com.carlostm2.rpgmod.spell.kit.MoineSpells;
import com.carlostm2.rpgmod.spell.kit.VoleurSpells;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Tous les sorts du mod. */
public final class Spells {
	private static final Map<String, Spell> ALL = new LinkedHashMap<>();

	private Spells() {
	}

	public static void init() {
		GuerrierSpells.register();
		GardienSpells.register();
		VoleurSpells.register();
		MoineSpells.register();
		ChasseurSpells.register();
		MageSpells.register();
		LancierSpells.register();
		FaucheurSpells.register();
		InvocateurSpells.register();
		MecanicienSpells.register();
		com.carlostm2.rpgmod.spell.kit.HighSpells.register();
		com.carlostm2.rpgmod.spell.kit.UtilitySpells.register();
		com.carlostm2.rpgmod.spell.kit.HiddenSpells.register();
		com.carlostm2.rpgmod.rpg.Myriade.registerUltimate();
	}

	/**
	 * Déclare un sort.
	 * @param cooldown recharge en secondes
	 */
	public static Spell add(RpgClass clazz, int level, String id, String name, int mana, double cooldown, float damage,
							boolean magic, String description, Spell.Action action) {
		Spell s = new Spell(clazz.id + "/" + id, name, clazz, level, false, mana, (int) Math.round(cooldown * 20), damage, magic, description, action);
		ALL.put(s.id(), s);
		return s;
	}

	public static Spell ultimate(RpgClass clazz, String id, String name, int mana, double cooldown, float damage,
								 boolean magic, String description, Spell.Action action) {
		Spell s = new Spell(clazz.id + "/" + id, name, clazz, 50, true, mana, (int) Math.round(cooldown * 20), damage, magic, description, action);
		ALL.put(s.id(), s);
		return s;
	}

	public static Spell get(String id) {
		return ALL.get(id);
	}

	/** Sorts de base de la classe (sans l'ultime), par niveau. */
	public static List<Spell> of(RpgClass clazz) {
		List<Spell> out = new ArrayList<>();
		for (Spell s : ALL.values())
			if (s.clazz() == clazz && !s.ultimate() && !com.carlostm2.rpgmod.spell.kit.HiddenSpells.is(s.id())) out.add(s);
		out.sort(Comparator.comparingInt(Spell::level));
		return out;
	}

	public static Spell ultimateOf(RpgClass clazz) {
		for (Spell s : ALL.values()) if (s.clazz() == clazz && s.ultimate()) return s;
		return null;
	}
}
