package com.carlostm2.rpgmod.item;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Économie façon Wynncraft : l'émeraude est la monnaie. Les monstres en lâchent, l'équipement se revend
 * (/rpg vendre), et 9 émeraudes = 1 bloc d'émeraude (conversion vanilla à l'établi).
 */
public final class Economy {
	private Economy() {
	}

	/** Prix de revente d'un objet RPG, en émeraudes (0 si ce n'est pas un objet RPG). */
	public static int value(ItemStack stack) {
		RpgItemData d = stack.get(RpgItems.DATA);
		if (d == null) return 0;
		ItemRarity r = d.rarityEnum();
		return Math.max(1, Math.round((1 + d.level() / 5f) * (1 + r.ordinal() * 1.5f)));
	}

	/** Émeraudes lâchées par un monstre de ce niveau (35 % de chances). */
	public static void dropOnKill(ServerPlayer killer, LivingEntity victim, int mobLevel) {
		if (killer.getRandom().nextFloat() >= 0.35f) return;
		int n = 1 + mobLevel / 10 + killer.getRandom().nextInt(1 + mobLevel / 8);
		ItemEntity e = new ItemEntity(victim.level(), victim.getX(), victim.getY() + 0.5, victim.getZ(), new ItemStack(Items.EMERALD, n));
		e.setDefaultPickUpDelay();
		victim.level().addFreshEntity(e);
	}

	/** Donne {@code amount} émeraudes au joueur (en blocs quand c'est possible). */
	public static void give(ServerPlayer p, int amount) {
		int blocks = amount / 9;
		int rest = amount % 9;
		while (blocks > 0) {
			int n = Math.min(64, blocks);
			add(p, new ItemStack(Items.EMERALD_BLOCK, n));
			blocks -= n;
		}
		if (rest > 0) add(p, new ItemStack(Items.EMERALD, rest));
	}

	private static void add(ServerPlayer p, ItemStack st) {
		if (!p.getInventory().add(st) && !st.isEmpty()) p.spawnAtLocation(p.level(), st);
	}
}
