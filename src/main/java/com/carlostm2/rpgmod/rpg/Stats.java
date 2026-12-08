package com.carlostm2.rpgmod.rpg;

import com.carlostm2.rpgmod.item.Gear;
import net.minecraft.world.entity.player.Player;

/** Stats totales d'un joueur : points répartis + bonus de l'arme tenue. */
public final class Stats {
	private Stats() {
	}

	public static int total(Player p, Stat s) {
		return RpgAttachments.get(p).stat(s) + Gear.bonus(p, s) + com.carlostm2.rpgmod.title.Titles.bonus(p, s) + com.carlostm2.rpgmod.card.Cards.statBonus(p, s)
				+ com.carlostm2.rpgmod.item.Pets.bonus(p, s);
	}

	public static float maxMana(Player p) {
		RpgData d = RpgAttachments.get(p);
		int bonus = d.clazz().map(c -> c.bonusMana).orElse(0);
		return 100f + 2f * total(p, Stat.INTELLIGENCE) + bonus;
	}

	public static float manaRegen(Player p) {
		float r = 2f + 0.1f * total(p, Stat.SAGESSE);
		if (com.carlostm2.rpgmod.item.Equipment.fullSet(p, com.carlostm2.rpgmod.item.ArmorSet.CELESTE)) r *= 1.3f;
		r *= 1f + com.carlostm2.rpgmod.item.Equipment.setEffect(p, com.carlostm2.rpgmod.item.ArmorSet.Effect.MANA) / 100f;
		return r;
	}
}
