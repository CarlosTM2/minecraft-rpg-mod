package com.carlostm2.rpgmod.net;

import com.carlostm2.rpgmod.RpgMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

/** Serveur → client : un panneau d'informations texte (guilde…), identifié par {@code kind}. */
public record InfoPayload(String kind, List<String> lines) implements CustomPacketPayload {
	public static final Type<InfoPayload> TYPE = new Type<>(RpgMod.id("info"));
	public static final StreamCodec<ByteBuf, InfoPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, InfoPayload::kind,
			ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(256)), InfoPayload::lines, InfoPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
