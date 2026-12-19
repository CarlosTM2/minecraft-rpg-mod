package com.carlostm2.rpgmod.prof;

import com.carlostm2.rpgmod.RpgMod;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public final class Professions {
	public static final AttachmentType<ProfessionData> DATA = AttachmentRegistry.create(RpgMod.id("professions"), b -> b
			.persistent(ProfessionData.CODEC)
			.initializer(() -> ProfessionData.EMPTY)
			.copyOnDeath()
			.syncWith(ProfessionData.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

	private Professions() {
	}

	public static void init() {
		Recipes.init();
		Orders.init();
	}

	public static ProfessionData get(Player p) {
		return ((AttachmentTarget) p).getAttachedOrCreate(DATA);
	}

	/** Niveau ramené sur 100 : sert aux anciens seuils et formules de récolte (niv. 200 → 100). */
	public static int level100(Player p, Profession prof) {
		return (level(p, prof) + 1) / 2;
	}

	public static int level(Player p, Profession prof) {
		return get(p).level(prof);
	}

	/** Paliers de maîtrise : 50, 100, 150, 200. */
	public static final int[] MASTERY = {50, 100, 150, 200};

	/** Bonus de maîtrise (fraction) : 0, 10, 20, 30, puis 45 % au niveau 100. */
	public static double mastery(int level) {
		return level >= 200 ? 0.45 : level >= 150 ? 0.30 : level >= 100 ? 0.20 : level >= 50 ? 0.10 : 0;
	}

	public static double mastery(Player p, Profession prof) {
		return mastery(level(p, prof));
	}

	/** Ce que donne la maîtrise d'un métier, en une phrase. */
	public static String masteryText(Profession prof, int level) {
		int pct = (int) Math.round(mastery(level) * 100);
		if (pct == 0) return "Maîtrise : aucune (premier palier au niveau 50)";
		return prof.crafting ? "Maîtrise " + pct + " % : chance de chef-d'œuvre " + pct / 2 + " % (lignes +15 %)"
				: "Maîtrise " + pct + " % : chance de récolte double " + pct + " %";
	}

	/** Cadence de récolte : chaque récolte enchaînée (moins de 8 s d'écart) ajoute +5 % d'XP, jusqu'à +50 %. */
	private static final java.util.Map<java.util.UUID, long[]> CADENCE = new java.util.concurrent.ConcurrentHashMap<>();
	public static final int CADENCE_MAX = 10;

	public static int cadence(ServerPlayer p, Profession prof) {
		long[] c = CADENCE.get(p.getUUID());
		return c == null || c[2] != prof.ordinal() || p.level().getGameTime() - c[0] > 160 ? 0 : (int) c[1];
	}

	private static int bumpCadence(ServerPlayer p, Profession prof) {
		int n = Math.min(CADENCE_MAX, cadence(p, prof) + 1);
		CADENCE.put(p.getUUID(), new long[] {p.level().getGameTime(), n, prof.ordinal()});
		return n;
	}

	public static void addXp(ServerPlayer p, Profession prof, int amount) {
		if (!prof.crafting && amount > 0 && amount < 1000) {
			int n = bumpCadence(p, prof);
			amount = (int) Math.round(amount * (1 + 0.05 * (n - 1)));
			if (n >= 3 && n % 3 == 0)
				p.sendOverlayMessage(Component.literal("Cadence ×" + n + " : +" + (n - 1) * 5 + " % XP de " + prof.displayName).withStyle(ChatFormatting.AQUA));
			// Trouvaille : petite chance de déterrer un trésor (pièces + XP), qui monte avec le niveau.
			int lvl = level100(p, prof);
			if (p.getRandom().nextDouble() < 0.004 + lvl * 0.00006) {
				int coins = 30 + lvl * lvl / 2;
				com.carlostm2.rpgmod.item.Economy.give(p, coins);
				amount += 40 + lvl * 2;
				com.carlostm2.rpgmod.title.Titles.count(p, "trouvailles", 1);
				com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✧ Trouvaille ! En " + (prof == Profession.PECHEUR ? "pêchant" : "récoltant")
						+ ", tu déterres un petit trésor (" + coins + " cuivre, XP bonus).").withStyle(ChatFormatting.YELLOW));
				p.level().playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.PLAYERS, 1f, 1.4f);
			}
		}
		ProfessionData before = get(p);
		int was = before.level(prof);
		ProfessionData after = before.plus(prof, amount);
		((AttachmentTarget) p).setAttached(DATA, after);
		int now = after.level(prof);
		if (now > was) {
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Métier " + prof.displayName + " : niveau " + now + " !").withStyle(ChatFormatting.GOLD));
			p.level().sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 1, p.getZ(), 20, 0.5, 0.6, 0.5, 0);
			for (int m : MASTERY)
				if (was < m && now >= m) {
					com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✦ Palier de maîtrise — " + prof.displayName + " " + m + " : " + masteryText(prof, now) + ".")
							.withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
					p.level().playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, net.minecraft.sounds.SoundSource.PLAYERS, 0.7f, 1.2f);
				}
		}
	}
}
