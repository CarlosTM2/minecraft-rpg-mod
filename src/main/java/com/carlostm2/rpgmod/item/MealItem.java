package com.carlostm2.rpgmod.item;

import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.rpg.RpgData;
import com.carlostm2.rpgmod.rpg.Stats;
import com.carlostm2.rpgmod.spell.Effects;
import com.carlostm2.rpgmod.spell.Fx;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Repas du Cuisinier : nourrit et donne des bonus pendant plusieurs minutes. Comme dans les MMO, un seul repas
 * fait effet à la fois : en manger un nouveau remplace le précédent.
 */
public class MealItem extends Item {
	/** Effet vanilla et son amplificateur. */
	public record Buff(Holder<MobEffect> effect, int amplifier) {
	}

	public final int food;
	public final float saturation;
	public final int durationTicks;
	/** Bonus de dégâts (0,1 = +10 %). */
	public final float damage;
	/** Part du mana rendue tout de suite. */
	public final float mana;
	public final List<Buff> buffs;
	public final String effectText;

	public MealItem(Properties properties, int food, float saturation, int durationTicks, float damage, float mana, List<Buff> buffs, String effectText) {
		super(properties);
		this.food = food;
		this.saturation = saturation;
		this.durationTicks = durationTicks;
		this.damage = damage;
		this.mana = mana;
		this.buffs = buffs;
		this.effectText = effectText;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level instanceof ServerLevel sl && player instanceof ServerPlayer p) {
			p.getFoodData().eat(food, saturation);
			// Le repas précédent cesse : on retire ses effets avant de poser les nouveaux.
			for (Holder<MobEffect> e : List.of(net.minecraft.world.effect.MobEffects.REGENERATION, net.minecraft.world.effect.MobEffects.RESISTANCE,
					net.minecraft.world.effect.MobEffects.SPEED, net.minecraft.world.effect.MobEffects.HASTE, net.minecraft.world.effect.MobEffects.ABSORPTION,
					net.minecraft.world.effect.MobEffects.NIGHT_VISION, net.minecraft.world.effect.MobEffects.WATER_BREATHING,
					net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, net.minecraft.world.effect.MobEffects.LUCK)) {
				MobEffectInstance cur = p.getEffect(e);
				if (cur != null && cur.isAmbient()) p.removeEffect(e);
			}
			for (Buff b : buffs) p.addEffect(new MobEffectInstance(b.effect(), durationTicks, b.amplifier(), true, false, true));
			if (damage > 0) Effects.apply(p, Fx.DAMAGE_BUFF_2, durationTicks, damage, p);
			if (mana > 0) {
				RpgData d = RpgAttachments.get(p);
				float max = Stats.maxMana(p);
				RpgAttachments.set(p, d.withMana(Math.min(max, d.mana() + max * mana)));
			}
			com.carlostm2.rpgmod.title.Titles.count(p, "repas", 1);
			sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 1.2, p.getZ(), 12, 0.4, 0.5, 0.4, 0.05);
			sl.playSound(null, p.blockPosition(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 0.6f, 1f);
			p.sendOverlayMessage(net.minecraft.network.chat.Component.literal("Repas : " + effectText)
					.withStyle(net.minecraft.ChatFormatting.GREEN));
			if (!p.isCreative()) stack.shrink(1);
		}
		return InteractionResult.SUCCESS;
	}
}
