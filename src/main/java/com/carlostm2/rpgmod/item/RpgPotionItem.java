package com.carlostm2.rpgmod.item;

import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.rpg.RpgData;
import com.carlostm2.rpgmod.rpg.Stats;
import com.carlostm2.rpgmod.spell.Effects;
import com.carlostm2.rpgmod.spell.Fx;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Potion d'alchimiste : effet immédiat au clic droit, comme sur Wynncraft. */
public class RpgPotionItem extends Item {
	public enum Kind { SOIN, MANA, FORCE, VITESSE, REGEN, PROTECTION, CHANCE }

	public final Kind kind;
	public final float power;
	public final String effectText;

	public RpgPotionItem(Properties properties, Kind kind, float power, String effectText) {
		super(properties);
		this.kind = kind;
		this.power = power;
		this.effectText = effectText;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level instanceof ServerLevel sl && player instanceof ServerPlayer p) {
			switch (kind) {
				case SOIN -> p.heal(p.getMaxHealth() * power);
				case MANA -> {
					RpgData d = RpgAttachments.get(p);
					float max = Stats.maxMana(p);
					RpgAttachments.set(p, d.withMana(Math.min(max, d.mana() + max * power)));
				}
				case FORCE -> Effects.apply(p, Fx.DAMAGE_BUFF_2, 3600, power, p);
				case VITESSE -> p.addEffect(new MobEffectInstance(MobEffects.SPEED, 3600, (int) power, false, true, true));
				case REGEN -> p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 600, (int) power, false, true, true));
				case PROTECTION -> p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 3600, (int) power, false, true, true));
				case CHANCE -> p.addEffect(new MobEffectInstance(MobEffects.LUCK, 6000, 0, false, true, true));
			}
			sl.sendParticles(kind == Kind.MANA ? ParticleTypes.ENCHANT : kind == Kind.SOIN ? ParticleTypes.HEART : ParticleTypes.ANGRY_VILLAGER,
					p.getX(), p.getY() + 1.2, p.getZ(), 10, 0.4, 0.5, 0.4, 0.05);
			sl.playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.PLAYERS, 1f, 1f);
			if (!p.isCreative()) stack.shrink(1);
		}
		return InteractionResult.SUCCESS;
	}
}
