package com.carlostm2.rpgmod.rpg;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Niveaux, XP et points de stats. */
public final class Progression {
	/** Niveau maximum : deuxième classe au 150, Éveil ou Maîtrise au 200 (voir {@link Ascension}). */
	public static final int MAX_LEVEL = 200;

	private Progression() {
	}

	/**
	 * XP nécessaire pour passer du niveau donné au suivant. Calibré pour ≈ 8 monstres de son niveau au niveau 1, ≈ 40 au
	 * niveau 50 et ≈ 64 au niveau 99 (le nombre de combats monte doucement, comme dans les MMO classiques).
	 */
	public static int xpToNext(int level) {
		// Au-delà de 100, le terme cubique devient linéaire : ≈ 64 combats de son niveau au 99, ≈ 72 au 150, ≈ 71 au 199.
		int c = Math.min(level, 100);
		return (int) Math.round(60 + 40 * level + 4.0 * level * level + 0.04 * c * c * c + 0.12 * Math.max(0, level - 100) * c * c);
	}

	/** Points de stats gagnés en atteignant ce niveau : 3, plus 5 tous les 10 niveaux. */
	public static int pointsForLevel(int level) {
		return 3 + (level % 10 == 0 ? 5 : 0);
	}

	public static void addXp(ServerPlayer player, int amount) {
		amount = Math.round(amount * com.carlostm2.rpgmod.social.Guilds.xpBonus(player)
				* (RpgAttachments.get(player).clazz().orElse(null) == RpgClass.SANS_CLASSE ? 1.1f : 1f));
		RpgData d = RpgAttachments.get(player);
		if (!d.hasClass() || amount <= 0 || d.level() >= MAX_LEVEL) return;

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
		if (gained > 0) Ascension.onLevelUp(player, level - gained, level);

		if (gained > 0) {
			com.carlostm2.rpgmod.net.Ui.say(player, Component.literal("Niveau " + level + " ! ")
					.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
					.append(Component.literal("Points de stats à répartir : " + points + " (menu : ").append(Component.keybind("key.rpgmod.stats")).append(")")
							.withStyle(ChatFormatting.YELLOW)));
			StatEffects.apply(player);
			com.carlostm2.rpgmod.spell.SpellEngine.autofill(player);
			player.setHealth(player.getMaxHealth());
		}
	}
}
