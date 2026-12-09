package com.carlostm2.rpgmod.net;

import com.carlostm2.rpgmod.RpgMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Serveur → client : les annonces de l'hôtel des ventes. */
public record AuctionListPayload(List<Entry> entries) implements CustomPacketPayload {
	public record Entry(String id, ItemStack item, int price, String seller, boolean mine) {
		public static final StreamCodec<RegistryFriendlyByteBuf, Entry> CODEC = StreamCodec.composite(
				ByteBufCodecs.STRING_UTF8, Entry::id,
				ItemStack.OPTIONAL_STREAM_CODEC, Entry::item,
				ByteBufCodecs.VAR_INT, Entry::price,
				ByteBufCodecs.STRING_UTF8, Entry::seller,
				ByteBufCodecs.BOOL, Entry::mine,
				Entry::new);
	}

	public static final Type<AuctionListPayload> TYPE = new Type<>(RpgMod.id("hdv_liste"));
	public static final StreamCodec<RegistryFriendlyByteBuf, AuctionListPayload> CODEC = StreamCodec.composite(
			Entry.CODEC.apply(ByteBufCodecs.list(200)), AuctionListPayload::entries, AuctionListPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
