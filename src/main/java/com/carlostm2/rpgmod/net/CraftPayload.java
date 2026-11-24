package com.carlostm2.rpgmod.net;

import com.carlostm2.rpgmod.RpgMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → serveur : fabriquer une recette. */
public record CraftPayload(String recipeId) implements CustomPacketPayload {
	public static final Type<CraftPayload> TYPE = new Type<>(RpgMod.id("craft"));
	public static final StreamCodec<ByteBuf, CraftPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, CraftPayload::recipeId, CraftPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
