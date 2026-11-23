package com.carlostm2.rpgmod.net;

import com.carlostm2.rpgmod.RpgMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → serveur : retirer le bijou d'un emplacement. */
public record UnequipJewelPayload(int slot) implements CustomPacketPayload {
	public static final Type<UnequipJewelPayload> TYPE = new Type<>(RpgMod.id("unequip_jewel"));
	public static final StreamCodec<ByteBuf, UnequipJewelPayload> CODEC =
			StreamCodec.composite(ByteBufCodecs.VAR_INT, UnequipJewelPayload::slot, UnequipJewelPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
