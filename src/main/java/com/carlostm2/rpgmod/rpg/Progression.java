package com.carlostm2.rpgmod.rpg;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Niveaux, XP et points de stats. */
public final class Progression {
	/** Niveau maximum (V2). */
	public static final int MAX_LEVEL = 100;

	private Progression() {
	}

	/** XP nécessaire pour passer du niveau donné au suivant. */
	public static int xpToNext(int level) {
		return 50 + 30 * level + 3 * level * level;
	}

	/** Points de stats gagnés en atteignant ce niveau : 3, plus 5 tous les 10 niveaux. */
	public static int pointsForLevel(int level) {
		return 3 + (level % 10 == 0 ? 5 : 0);
	}

	public static void addXp(ServerPlayer player, int amount) {
		RpgData d = RpgAttachments.get(player);
		if (!d.hasClass() || amount <= 0 || d.level() >= MAX_LEVEL) return;
		amount = (int) Math.round(amount * com.carlostm2.rpgmod.race.Races.xpFactor(player));

		int level = d.level();
		int xp = d.xp() + amount;
		int points = d.points();
		int gained = 0;
		while (level < MAX_LEVEL && xp >= xpToNext(level)) {
			xp -= xpToNext(level);
			level++;
			points += pointsForLevel(level);
			gained++;
		}
		if (level >= MAX_LEVEL) xp = 0;
		RpgAttachments.set(player, d.withProgress(level, xp, points));

		if (gained > 0) {
			player.sendSystemMessage(Component.literal("Niveau " + level + " ! ")
					.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
					.append(Component.literal("Points de stats à répartir : " + points + " (touche K)")
							.withStyle(ChatFormatting.YELLOW)));
			StatEffects.apply(player);
			com.carlostm2.rpgmod.spell.SpellEngine.autofill(player);
			player.setHealth(player.getMaxHealth());
		}
	}
}
