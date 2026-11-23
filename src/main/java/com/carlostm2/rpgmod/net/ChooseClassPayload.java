package com.carlostm2.rpgmod.net;

import com.carlostm2.rpgmod.RpgMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → serveur : le joueur choisit sa classe de départ. */
public record ChooseClassPayload(String classId) implements CustomPacketPayload {
	public static final Type<ChooseClassPayload> TYPE = new Type<>(RpgMod.id("choose_class"));
	public static final StreamCodec<ByteBuf, ChooseClassPayload> CODEC =
			StreamCodec.composite(ByteBufCodecs.STRING_UTF8, ChooseClassPayload::classId, ChooseClassPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
