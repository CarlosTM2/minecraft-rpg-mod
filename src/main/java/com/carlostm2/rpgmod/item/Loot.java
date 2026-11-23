package com.carlostm2.rpgmod.item;

import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.rpg.RpgClass;
import com.carlostm2.rpgmod.rpg.Stat;
import com.carlostm2.rpgmod.rpg.Stats;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Butin des monstres : armes de classe avec rareté et bonus de stats. */
public final class Loot {
	private Loot() {
	}

	public static void onKill(ServerPlayer killer, LivingEntity victim, int mobLevel) {
		RandomSource r = killer.getRandom();
		double luck = Stats.total(killer, Stat.CHANCE);
		double chance = 0.06 + 0.002 * mobLevel + 0.0005 * luck;
		if (r.nextDouble() >= chance) return;

		ItemRarity rarity = rollRarity(r, mobLevel, luck);
		RpgClass own = RpgAttachments.get(killer).clazz().orElse(null);
		List<WeaponKind> pool = new ArrayList<>();
		for (WeaponKind k : WeaponKind.values()) {
			if (own != null && r.nextFloat() < 0.6f) {
				if (k.clazz == own) pool.add(k);
			} else {
				pool.add(k);
			}
		}
		if (pool.isEmpty()) for (WeaponKind k : WeaponKind.values()) pool.add(k);
		WeaponKind kind = pool.get(r.nextInt(pool.size()));
		int level = Math.max(1, mobLevel + r.nextInt(3) - 1);

		ItemStack stack = RpgItems.create(kind, level, rarity, r);
		ItemEntity drop = new ItemEntity(victim.level(), victim.getX(), victim.getY() + 0.5, victim.getZ(), stack);
		drop.setDefaultPickUpDelay();
		victim.level().addFreshEntity(drop);

		if (rarity.ordinal() >= ItemRarity.EPIQUE.ordinal()) {
			killer.sendSystemMessage(Component.literal("Butin " + rarity.displayName.toLowerCase() + " : ")
					.withStyle(ChatFormatting.GRAY)
					.append(stack.getHoverName()));
		}
	}

	/** Tirage de la rareté : les monstres de haut niveau et la Chance améliorent un peu les chances. */
	static ItemRarity rollRarity(RandomSource r, int mobLevel, double luck) {
		double boost = 1 + mobLevel / 50.0 + luck / 200.0;
		double total = 0;
		double[] w = new double[ItemRarity.values().length];
		for (ItemRarity ra : ItemRarity.values()) {
			double weight = ra.weight;
			if (ra.ordinal() > 0) weight *= Math.pow(boost, ra.ordinal());
			w[ra.ordinal()] = weight;
			total += weight;
		}
		double roll = r.nextDouble() * total;
		for (ItemRarity ra : ItemRarity.values()) {
			roll -= w[ra.ordinal()];
			if (roll < 0) return ra;
		}
		return ItemRarity.COMMUN;
	}
}
