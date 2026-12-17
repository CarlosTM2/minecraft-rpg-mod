package com.carlostm2.rpgmod.item;

import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.rpg.RpgData;
import com.carlostm2.rpgmod.rpg.StatEffects;
import com.carlostm2.rpgmod.spell.SpellEngine;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/**
 * Pierre de réharmonisation : efface l'élément pour en choisir un autre.
 * Sceau de renaissance : change de classe en repartant au niveau 1 (stats, sorts et élément remis à zéro ;
 * objets, quêtes, métiers, titres et bourse sont gardés).
 */
public class ResetItem extends Item {
	public enum Kind { ELEMENT, CLASSE }

	public final Kind kind;

	public ResetItem(Properties properties, Kind kind) {
		super(properties);
		this.kind = kind;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
		RpgData d = RpgAttachments.get(p);
		if (kind == Kind.ELEMENT) {
			if (RpgAttachments.element(p).isEmpty()) {
				p.sendOverlayMessage(Component.literal("Tu n'as pas encore d'élément.").withStyle(ChatFormatting.RED));
				return InteractionResult.FAIL;
			}
			if (p.isShiftKeyDown()) {
				if (com.carlostm2.rpgmod.rpg.Fusion.slot2Free(p)) {
					p.sendOverlayMessage(Component.literal("Ton 2e emplacement d'élément est déjà vide.").withStyle(ChatFormatting.RED));
					return InteractionResult.FAIL;
				}
				com.carlostm2.rpgmod.rpg.Fusion.clearSlot2(p);
				StatEffects.apply(p);
				com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Ton 2e emplacement d'élément est libre : choisis un élément (menu Personnage) ou utilise une rune.")
						.withStyle(ChatFormatting.AQUA));
				sl.sendParticles(ParticleTypes.ENCHANT, p.getX(), p.getY() + 1, p.getZ(), 60, 0.6, 0.8, 0.6, 0.6);
				sl.playSound(null, p.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1f, 1.2f);
				if (!p.isCreative()) player.getItemInHand(hand).shrink(1);
				return InteractionResult.SUCCESS;
			}
			com.carlostm2.rpgmod.rpg.Fusion.clearSlot2(p);
			RpgAttachments.setElement(p, null);
			// L'Éveil suit l'élément : il se réoriente quand le nouvel élément est choisi (la Maîtrise reste).
			if (!RpgAttachments.mastery(p)) RpgAttachments.setAwakening(p, "");
			StatEffects.apply(p);
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Ton élément s'est dissipé. Choisis-en un nouveau dans le menu (K > Personnage).")
					.withStyle(ChatFormatting.AQUA));
			sl.sendParticles(ParticleTypes.ENCHANT, p.getX(), p.getY() + 1, p.getZ(), 60, 0.6, 0.8, 0.6, 0.6);
		} else {
			if (!d.hasClass()) {
				p.sendOverlayMessage(Component.literal("Tu n'as pas encore de classe.").withStyle(ChatFormatting.RED));
				return InteractionResult.FAIL;
			}
			RpgAttachments.set(p, RpgData.DEFAULT);
			com.carlostm2.rpgmod.rpg.Talents.wipe(p);
			RpgAttachments.setElement(p, null);
			RpgAttachments.setSecondClass(p, null);
			RpgAttachments.setAwakening(p, "");
			SpellEngine.reset(p);
			StatEffects.apply(p);
			p.setHealth(p.getMaxHealth());
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Tu renais… Niveau 1. Appuie sur ").append(Component.keybind("key.rpgmod.stats")).append(" pour choisir ta nouvelle classe.")
					.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
			sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, p.getX(), p.getY() + 1, p.getZ(), 80, 0.6, 1, 0.6, 0.4);
		}
		sl.playSound(null, p.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1f, 1.2f);
		if (!p.isCreative()) player.getItemInHand(hand).shrink(1);
		return InteractionResult.SUCCESS;
	}
}
