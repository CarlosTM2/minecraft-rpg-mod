package com.carlostm2.rpgmod.net;

import com.carlostm2.rpgmod.RpgMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → serveur : une action de menu générique (talents, guilde, hôtel des ventes…), avec un argument texte. */
public record ActionPayload(String kind, String arg) implements CustomPacketPayload {
	public static final Type<ActionPayload> TYPE = new Type<>(RpgMod.id("action"));
	public static final StreamCodec<ByteBuf, ActionPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, ActionPayload::kind, ByteBufCodecs.STRING_UTF8, ActionPayload::arg, ActionPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
