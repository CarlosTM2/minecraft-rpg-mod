package com.carlostm2.rpgmod.net;

import com.carlostm2.rpgmod.RpgMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Serveur → clients : un joueur lance un sort, jouer son animation. */
public record CastAnimPayload(int entityId, int anim) implements CustomPacketPayload {
	public static final int SWING = 0, THRUST = 1, CAST = 2, BOW = 3, RAISE = 4, SPIN = 5,
			/** Bras tendus sur les côtés. */ SPREAD = 6,
			/** Bras tendus vers le ciel. */ UP = 7,
			/** Bras écartés et rotation sur soi (faux du trépas). */ SPIN_SPREAD = 8,
			/** Garde : bras croisés devant soi. */ GUARD = 9,
			/** Élan vers l'avant, bras en arrière. */ DASH = 10;
	public static final Type<CastAnimPayload> TYPE = new Type<>(RpgMod.id("cast_anim"));
	public static final StreamCodec<ByteBuf, CastAnimPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, CastAnimPayload::entityId,
			ByteBufCodecs.VAR_INT, CastAnimPayload::anim,
			CastAnimPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
