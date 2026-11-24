package com.carlostm2.rpgmod.race;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.rpg.Element;
import com.carlostm2.rpgmod.rpg.Stat;
import com.carlostm2.rpgmod.spell.Effects;
import com.carlostm2.rpgmod.spell.Fx;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

import java.util.Optional;

/** Race du joueur : stockage, bonus et pouvoirs passifs (appliqués chaque seconde). */
public final class Races {
	/** Race choisie ("" = pas encore choisie). */
	public static final AttachmentType<String> RACE = AttachmentRegistry.create(RpgMod.id("race"), b -> b
			.persistent(com.mojang.serialization.Codec.STRING)
			.initializer(() -> "")
			.copyOnDeath()
			.syncWith(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8, AttachmentSyncPredicate.all()));
	private static final Identifier SCALE_ID = RpgMod.id("race_taille");

	private Races() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 20 != 0) return;
			for (ServerPlayer p : server.getPlayerList().getPlayers()) tick(p);
		});
		ServerPlayerEvents.AFTER_RESPAWN.register((oldP, newP, alive) -> applyScale(newP));
		ServerPlayerEvents.JOIN.register(Races::applyScale);
	}

	public static Optional<Race> of(Player p) {
		return Race.byId(((AttachmentTarget) p).getAttachedOrElse(RACE, ""));
	}

	public static void set(ServerPlayer p, Race r) {
		((AttachmentTarget) p).setAttached(RACE, r == null ? "" : r.id);
		applyScale(p);
	}

	/** Choix de la race (une seule fois ; un Sceau de renaissance permet de recommencer). */
	public static void choose(ServerPlayer p, String id) {
		if (of(p).isPresent()) return;
		Race r = Race.byId(id).orElse(null);
		if (r == null) return;
		set(p, r);
		p.sendSystemMessage(Component.literal("Tu es né " + r.displayName + ". ").withStyle(st -> st.withColor(r.color).withBold(true))
				.append(Component.literal(r.passive).withStyle(ChatFormatting.GRAY)));
		p.level().sendParticles(net.minecraft.core.particles.ParticleTypes.TOTEM_OF_UNDYING, p.getX(), p.getY() + 1, p.getZ(), 30, 0.4, 0.8, 0.4, 0.2);
	}

	public static int bonus(Player p, Stat s) {
		return of(p).map(r -> r.stat(s)).orElse(0);
	}

	public static int elementDamage(Player p, Element e) {
		return of(p).filter(r -> r.element == e).map(r -> r.elementDamage).orElse(0);
	}

	public static int elementResist(Player p, Element e) {
		return of(p).filter(r -> r.element == e).map(r -> r.elementResist).orElse(0);
	}

	/** Multiplicateur d'XP (Humain : +10 %). */
	public static double xpFactor(Player p) {
		return of(p).orElse(null) == Race.HUMAIN ? 1.10 : 1.0;
	}

	static void applyScale(ServerPlayer p) {
		AttributeInstance inst = p.getAttribute(Attributes.SCALE);
		if (inst == null) return;
		double v = of(p).map(r -> r.scale - 1.0).orElse(0.0);
		if (v == 0) inst.removeModifier(SCALE_ID);
		else inst.addOrUpdateTransientModifier(new AttributeModifier(SCALE_ID, v, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
	}

	private static void effect(ServerPlayer p, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> e, int amp) {
		p.addEffect(new MobEffectInstance(e, 260, amp, true, false, true));
	}

	private static void tick(ServerPlayer p) {
		Race r = of(p).orElse(null);
		if (r == null) return;
		AttributeInstance scale = p.getAttribute(Attributes.SCALE);
		if (scale != null && scale.getModifier(SCALE_ID) == null && r.scale != 1.0) applyScale(p);
		switch (r) {
			case ELFE -> effect(p, MobEffects.NIGHT_VISION, 0);
			case NAIN -> effect(p, MobEffects.HASTE, 0);
			case DRACONIDE -> effect(p, MobEffects.FIRE_RESISTANCE, 0);
			case ORC -> {
				if (p.getHealth() < p.getMaxHealth() * 0.3f) {
					Effects.apply(p, Fx.DAMAGE_BUFF_2, 30, 0.3f, p);
					p.level().sendParticles(net.minecraft.core.particles.ParticleTypes.ANGRY_VILLAGER, p.getX(), p.getY() + 2, p.getZ(), 1, 0.2, 0.1, 0.2, 0);
				}
			}
			case OMBRELIN -> {
				if (p.isShiftKeyDown() && p.level().isDarkOutside()) p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 40, 0, true, false, true));
			}
			default -> {
			}
		}
	}
}
