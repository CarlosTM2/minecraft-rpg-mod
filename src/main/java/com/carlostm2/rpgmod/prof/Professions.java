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

	public static void addXp(ServerPlayer p, Profession prof, int amount) {
		ProfessionData before = get(p);
		int was = before.level(prof);
		ProfessionData after = before.plus(prof, amount);
		((AttachmentTarget) p).setAttached(DATA, after);
		int now = after.level(prof);
		if (now > was) {
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Métier " + prof.displayName + " : niveau " + now + " !").withStyle(ChatFormatting.GOLD));
			p.level().sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 1, p.getZ(), 20, 0.5, 0.6, 0.5, 0);
		}
	}
}
