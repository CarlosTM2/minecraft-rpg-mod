package com.carlostm2.rpgmod.net;

import java.util.List;

import com.carlostm2.rpgmod.RpgMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Serveur → client : état de la préparation de groupe (ouvre / met à jour / ferme l'écran). */
public record ReadyCheckPayload(String dungeon, int level, int seconds, boolean leader, boolean closed, String note, List<Row> rows)
		implements CustomPacketPayload {
	/** state : 0 en attente, 1 prêt, 2 passe, 3 hors ligne. */
	public record Row(String name, int state, String info, boolean levelOk) {
		public static final StreamCodec<RegistryFriendlyByteBuf, Row> CODEC = StreamCodec.composite(
				ByteBufCodecs.STRING_UTF8, Row::name, ByteBufCodecs.VAR_INT, Row::state,
				ByteBufCodecs.STRING_UTF8, Row::info, ByteBufCodecs.BOOL, Row::levelOk, Row::new);
	}

	public static final Type<ReadyCheckPayload> TYPE = new Type<>(RpgMod.id("preparation"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ReadyCheckPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, ReadyCheckPayload::dungeon, ByteBufCodecs.VAR_INT, ReadyCheckPayload::level,
			ByteBufCodecs.VAR_INT, ReadyCheckPayload::seconds, ByteBufCodecs.BOOL, ReadyCheckPayload::leader,
			ByteBufCodecs.BOOL, ReadyCheckPayload::closed, ByteBufCodecs.STRING_UTF8, ReadyCheckPayload::note,
			Row.CODEC.apply(ByteBufCodecs.list(8)), ReadyCheckPayload::rows, ReadyCheckPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
