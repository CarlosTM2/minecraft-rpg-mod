package com.carlostm2.rpgmod.net;

import com.carlostm2.rpgmod.RpgMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → serveur : acheter une offre de la boutique (ou "vendre" l'objet en main). */
public record ShopPayload(String offerId) implements CustomPacketPayload {
	public static final Type<ShopPayload> TYPE = new Type<>(RpgMod.id("shop"));
	public static final StreamCodec<ByteBuf, ShopPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, ShopPayload::offerId, ShopPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
