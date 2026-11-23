package com.carlostm2.rpgmod.net;

import com.carlostm2.rpgmod.RpgMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → serveur : lancer le sort d'un emplacement (0 à 4, 5 = ultime). */
public record CastSpellPayload(int slot) implements CustomPacketPayload {
	public static final Type<CastSpellPayload> TYPE = new Type<>(RpgMod.id("cast_spell"));
	public static final StreamCodec<ByteBuf, CastSpellPayload> CODEC =
			StreamCodec.composite(ByteBufCodecs.VAR_INT, CastSpellPayload::slot, CastSpellPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
