package com.carlostm2.rpgmod.net;

import com.carlostm2.rpgmod.RpgMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → serveur : action sur une quête (accept, turnin, track, abandon). */
public record QuestPayload(String action, String questId) implements CustomPacketPayload {
	public static final Type<QuestPayload> TYPE = new Type<>(RpgMod.id("quest"));
	public static final StreamCodec<ByteBuf, QuestPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, QuestPayload::action, ByteBufCodecs.STRING_UTF8, QuestPayload::questId, QuestPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
