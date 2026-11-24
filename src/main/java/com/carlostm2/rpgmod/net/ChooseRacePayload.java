package com.carlostm2.rpgmod.net;

import com.carlostm2.rpgmod.RpgMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → serveur : choisir sa race. */
public record ChooseRacePayload(String raceId) implements CustomPacketPayload {
	public static final Type<ChooseRacePayload> TYPE = new Type<>(RpgMod.id("choose_race"));
	public static final StreamCodec<ByteBuf, ChooseRacePayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, ChooseRacePayload::raceId, ChooseRacePayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
