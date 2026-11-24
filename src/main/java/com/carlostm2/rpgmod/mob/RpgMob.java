package com.carlostm2.rpgmod.mob;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

import java.util.function.Consumer;

/** Monstre du mod : effet quand il touche (corps à corps ou flèche) et butin. */
public interface RpgMob {
	/** Appelé quand ce monstre blesse une cible. */
	default void onHit(LivingEntity target) {
	}

	/** Objets lâchés à sa mort (tué par un joueur). */
	void loot(RandomSource r, Consumer<ItemStack> drop);

	static void effect(LivingEntity target, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect, int ticks, int amp) {
		target.addEffect(new MobEffectInstance(effect, ticks, amp));
	}

	static void some(RandomSource r, Consumer<ItemStack> drop, ItemLike item, int min, int max) {
		int n = min + r.nextInt(max - min + 1);
		if (n > 0) drop.accept(new ItemStack(item, n));
	}

	static void chance(RandomSource r, Consumer<ItemStack> drop, ItemLike item, float chance) {
		if (r.nextFloat() < chance) drop.accept(new ItemStack(item));
	}
}
