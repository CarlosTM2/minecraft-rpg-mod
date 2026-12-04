package com.carlostm2.rpgmod.net;

import com.carlostm2.rpgmod.RpgMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Serveur → client : lancer la machine à sous (titre, objets gagnés, couleur de rareté de chacun). */
public record SlotRollPayload(String title, List<ItemStack> items, List<Integer> colors) implements CustomPacketPayload {
	public static final Type<SlotRollPayload> TYPE = new Type<>(RpgMod.id("slot_roll"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SlotRollPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, SlotRollPayload::title,
			ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(32)), SlotRollPayload::items,
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(32)), SlotRollPayload::colors,
			SlotRollPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
