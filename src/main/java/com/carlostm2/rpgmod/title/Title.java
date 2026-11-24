package com.carlostm2.rpgmod.title;

import com.carlostm2.rpgmod.item.ItemRarity;
import com.carlostm2.rpgmod.rpg.Stat;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.function.Predicate;

/**
 * Un titre : rareté, condition, petit bonus de stats. {@code hidden} : titre secret (nom et condition cachés
 * tant qu'on ne l'a pas). Le premier joueur du monde à l'obtenir reçoit 50 % de bonus en plus.
 */
public record Title(String id, String name, ItemRarity rarity, boolean hidden, String condition,
					Map<Stat, Integer> bonus, Predicate<ServerPlayer> test) {

	/** Bonus réel : x1,5 (arrondi au-dessus) pour le premier du monde. */
	public int bonus(Stat s, boolean first) {
		int v = bonus.getOrDefault(s, 0);
		return first ? (int) Math.ceil(v * 1.5) : v;
	}

	public String bonusText(boolean first) {
		StringBuilder b = new StringBuilder();
		for (Stat s : Stat.values()) {
			int v = bonus(s, first);
			if (v == 0) continue;
			if (!b.isEmpty()) b.append(", ");
			b.append("+").append(v).append(" ").append(s.displayName);
		}
		return b.toString();
	}
}
