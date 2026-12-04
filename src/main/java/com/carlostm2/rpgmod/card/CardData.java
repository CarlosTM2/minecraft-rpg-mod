package com.carlostm2.rpgmod.card;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.HashMap;
import java.util.Map;

/** Nombre de cartes ajoutées à la collection, par monstre (clé = id de la carte). */
public record CardData(Map<String, Integer> counts) {
	public static final CardData EMPTY = new CardData(Map.of());
	public static final Codec<CardData> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("cartes", Map.of()).forGetter(CardData::counts)
	).apply(i, CardData::new));
	public static final StreamCodec<RegistryFriendlyByteBuf, CardData> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT), CardData::counts,
			CardData::new);

	public int count(String id) {
		return counts.getOrDefault(id, 0);
	}

	public CardData add(String id, int n) {
		Map<String, Integer> m = new HashMap<>(counts);
		m.merge(id, n, Integer::sum);
		return new CardData(m);
	}
}
