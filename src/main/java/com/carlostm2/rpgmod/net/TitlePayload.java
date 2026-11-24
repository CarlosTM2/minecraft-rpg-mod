package com.carlostm2.rpgmod.net;

import com.carlostm2.rpgmod.RpgMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → serveur : afficher un titre ("" = aucun). */
public record TitlePayload(String titleId) implements CustomPacketPayload {
	public static final Type<TitlePayload> TYPE = new Type<>(RpgMod.id("title"));
	public static final StreamCodec<ByteBuf, TitlePayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, TitlePayload::titleId, TitlePayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
