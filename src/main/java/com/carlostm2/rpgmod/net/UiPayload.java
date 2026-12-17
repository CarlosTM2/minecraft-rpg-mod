package com.carlostm2.rpgmod.net;

import java.util.List;

import com.carlostm2.rpgmod.RpgMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Serveur → client : message hors du chat. Sans option : notification à l'écran. Avec options (ou texte long) :
 * fenêtre de dialogue avec des boutons (chaque bouton lance une commande).
 */
public record UiPayload(Component text, int color, List<Option> options) implements CustomPacketPayload {
	public record Option(String label, String command, String hover) {
		public static final StreamCodec<RegistryFriendlyByteBuf, Option> CODEC = StreamCodec.composite(
				ByteBufCodecs.STRING_UTF8, Option::label, ByteBufCodecs.STRING_UTF8, Option::command, ByteBufCodecs.STRING_UTF8, Option::hover, Option::new);
	}

	public static final Type<UiPayload> TYPE = new Type<>(RpgMod.id("ui"));
	public static final StreamCodec<RegistryFriendlyByteBuf, UiPayload> CODEC = StreamCodec.composite(
			ComponentSerialization.STREAM_CODEC, UiPayload::text, ByteBufCodecs.INT, UiPayload::color,
			Option.CODEC.apply(ByteBufCodecs.list(24)), UiPayload::options, UiPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
