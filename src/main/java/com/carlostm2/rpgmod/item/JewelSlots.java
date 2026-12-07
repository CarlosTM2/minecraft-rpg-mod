package com.carlostm2.rpgmod.item;

import com.mojang.serialization.Codec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Les 4 emplacements de bijoux d'un joueur. */
public record JewelSlots(List<ItemStack> slots) {
	public static final JewelSlots EMPTY = new JewelSlots(List.of(ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY));

	public static final Codec<JewelSlots> CODEC = ItemStack.OPTIONAL_CODEC.listOf()
			.xmap(l -> new JewelSlots(pad(l)), JewelSlots::slots);

	public static final StreamCodec<RegistryFriendlyByteBuf, JewelSlots> STREAM_CODEC =
			ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()).map(l -> new JewelSlots(pad(l)), JewelSlots::slots);

	private static List<ItemStack> pad(List<ItemStack> in) {
		List<ItemStack> out = new ArrayList<>(in);
		while (out.size() < Jewel.SLOTS) out.add(ItemStack.EMPTY);
		return List.copyOf(out.subList(0, Jewel.SLOTS));
	}

	public ItemStack get(int i) {
		return i >= 0 && i < slots.size() ? slots.get(i) : ItemStack.EMPTY;
	}

	public JewelSlots with(int i, ItemStack stack) {
		List<ItemStack> out = new ArrayList<>(slots);
		out.set(i, stack);
		return new JewelSlots(List.copyOf(out));
	}
}
