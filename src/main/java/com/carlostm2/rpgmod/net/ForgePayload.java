package com.carlostm2.rpgmod.net;

import com.carlostm2.rpgmod.RpgMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → serveur : forger depuis l'écran de l'établi de forgemagie (rune en main droite, objet en main gauche). */
public record ForgePayload() implements CustomPacketPayload {
	public static final Type<ForgePayload> TYPE = new Type<>(RpgMod.id("forgemagie"));
	public static final StreamCodec<ByteBuf, ForgePayload> CODEC = StreamCodec.unit(new ForgePayload());

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
