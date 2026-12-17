package com.carlostm2.rpgmod.item;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;

/** Tri de l'inventaire (cases 9 à 35, la barre d'action ne bouge pas) : piles regroupées, rangées par catégorie. */
public final class InventorySort {
	private InventorySort() {
	}

	private static int category(ItemStack s) {
		if (s.has(net.minecraft.core.component.DataComponents.WEAPON) || s.has(net.minecraft.core.component.DataComponents.EQUIPPABLE)) return 0;
		if (s.has(net.minecraft.core.component.DataComponents.FOOD)) return 2;
		if (s.getItem() instanceof BlockItem) return 4;
		if (BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace().equals("rpgmod")) return 1;
		return 3;
	}

	public static void sort(ServerPlayer p) {
		var inv = p.getInventory();
		List<ItemStack> items = new ArrayList<>();
		for (int i = 9; i < 36; i++) {
			ItemStack s = inv.getItem(i);
			if (s.isEmpty()) continue;
			s = s.copy();
			inv.setItem(i, ItemStack.EMPTY);
			// Regroupe avec une pile identique incomplète.
			for (ItemStack o : items) {
				if (s.isEmpty()) break;
				if (ItemStack.isSameItemSameComponents(o, s) && o.getCount() < o.getMaxStackSize()) {
					int move = Math.min(s.getCount(), o.getMaxStackSize() - o.getCount());
					o.grow(move);
					s.shrink(move);
				}
			}
			if (!s.isEmpty()) items.add(s);
		}
		items.sort(Comparator.comparingInt(InventorySort::category)
				.thenComparing(s -> BuiltInRegistries.ITEM.getKey(s.getItem()).toString())
				.thenComparing(Comparator.comparingInt(ItemStack::getCount).reversed()));
		for (int i = 0; i < items.size() && i < 27; i++) inv.setItem(9 + i, items.get(i));
		for (int i = 27; i < items.size(); i++) if (!inv.add(items.get(i))) p.spawnAtLocation(p.level(), items.get(i));
		p.containerMenu.broadcastChanges();
		p.sendOverlayMessage(net.minecraft.network.chat.Component.literal("Inventaire trié.").withStyle(net.minecraft.ChatFormatting.GREEN));
	}
}
