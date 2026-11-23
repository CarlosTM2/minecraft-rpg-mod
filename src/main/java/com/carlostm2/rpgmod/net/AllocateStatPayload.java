package com.carlostm2.rpgmod.net;

import com.carlostm2.rpgmod.RpgMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → serveur : mettre des points dans une stat. */
public record AllocateStatPayload(int stat, int amount) implements CustomPacketPayload {
	public static final Type<AllocateStatPayload> TYPE = new Type<>(RpgMod.id("allocate_stat"));
	public static final StreamCodec<ByteBuf, AllocateStatPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, AllocateStatPayload::stat,
			ByteBufCodecs.VAR_INT, AllocateStatPayload::amount,
			AllocateStatPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
