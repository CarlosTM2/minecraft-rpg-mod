package com.carlostm2.rpgmod.net;

import com.carlostm2.rpgmod.RpgMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → serveur : placer un sort dans un emplacement (id vide = retirer). */
public record SetSlotPayload(int slot, String spellId) implements CustomPacketPayload {
	public static final Type<SetSlotPayload> TYPE = new Type<>(RpgMod.id("set_slot"));
	public static final StreamCodec<ByteBuf, SetSlotPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, SetSlotPayload::slot,
			ByteBufCodecs.STRING_UTF8, SetSlotPayload::spellId,
			SetSlotPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
