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
	}

	public static ProfessionData get(Player p) {
		return ((AttachmentTarget) p).getAttachedOrCreate(DATA);
	}

	public static int level(Player p, Profession prof) {
		return get(p).level(prof);
	}

	/** Paliers de maîtrise : 25, 50, 75, 100. */
	public static final int[] MASTERY = {25, 50, 75, 100};

	/** Bonus de maîtrise (fraction) : 0, 10, 20, 30, puis 45 % au niveau 100. */
	public static double mastery(int level) {
		return level >= 100 ? 0.45 : level >= 75 ? 0.30 : level >= 50 ? 0.20 : level >= 25 ? 0.10 : 0;
	}

	public static double mastery(Player p, Profession prof) {
		return mastery(level(p, prof));
	}

	/** Ce que donne la maîtrise d'un métier, en une phrase. */
	public static String masteryText(Profession prof, int level) {
		int pct = (int) Math.round(mastery(level) * 100);
		if (pct == 0) return "Maîtrise : aucune (premier palier au niveau 25)";
		return prof.crafting ? "Maîtrise " + pct + " % : chance de chef-d'œuvre " + pct / 2 + " % (lignes +15 %)"
				: "Maîtrise " + pct + " % : chance de récolte double " + pct + " %";
	}

	public static void addXp(ServerPlayer p, Profession prof, int amount) {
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
