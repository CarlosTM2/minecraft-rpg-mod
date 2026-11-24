package com.carlostm2.rpgmod.net;

import com.carlostm2.rpgmod.RpgMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → serveur : clic gauche avec une arme à distance (bâton de mage, grimoire). */
public record BasicAttackPayload() implements CustomPacketPayload {
	public static final Type<BasicAttackPayload> TYPE = new Type<>(RpgMod.id("basic_attack"));
	public static final StreamCodec<ByteBuf, BasicAttackPayload> CODEC = StreamCodec.unit(new BasicAttackPayload());

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
