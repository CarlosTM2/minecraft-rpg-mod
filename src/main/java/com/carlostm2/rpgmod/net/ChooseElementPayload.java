package com.carlostm2.rpgmod.net;

import com.carlostm2.rpgmod.RpgMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → serveur : choisir son élément (niveau 50+). */
public record ChooseElementPayload(String elementId) implements CustomPacketPayload {
	public static final Type<ChooseElementPayload> TYPE = new Type<>(RpgMod.id("choose_element"));
	public static final StreamCodec<ByteBuf, ChooseElementPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, ChooseElementPayload::elementId, ChooseElementPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
