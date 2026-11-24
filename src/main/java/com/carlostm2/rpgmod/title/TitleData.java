package com.carlostm2.rpgmod.title;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.HashMap;
import java.util.Map;

/** Titres obtenus (id → premier du monde ?), compteurs d'exploits et titre affiché. */
public record TitleData(Map<String, Boolean> unlocked, Map<String, Integer> counters, String shown) {
	public static final TitleData EMPTY = new TitleData(Map.of(), Map.of(), "");
	public static final Codec<TitleData> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.unboundedMap(Codec.STRING, Codec.BOOL).optionalFieldOf("unlocked", Map.of()).forGetter(TitleData::unlocked),
			Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("counters", Map.of()).forGetter(TitleData::counters),
			Codec.STRING.optionalFieldOf("shown", "").forGetter(TitleData::shown)
	).apply(i, TitleData::new));
	public static final StreamCodec<RegistryFriendlyByteBuf, TitleData> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.BOOL), TitleData::unlocked,
			ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT), TitleData::counters,
			ByteBufCodecs.STRING_UTF8, TitleData::shown,
			TitleData::new);

	public boolean has(String id) {
		return unlocked.containsKey(id);
	}

	public boolean first(String id) {
		return unlocked.getOrDefault(id, false);
	}

	public int counter(String key) {
		return counters.getOrDefault(key, 0);
	}

	public TitleData add(String key, int amount) {
		Map<String, Integer> m = new HashMap<>(counters);
		m.merge(key, amount, Integer::sum);
		return new TitleData(unlocked, m, shown);
	}

	public TitleData unlock(String id, boolean first) {
		Map<String, Boolean> m = new HashMap<>(unlocked);
		m.put(id, first);
		return new TitleData(m, counters, shown.isEmpty() ? id : shown);
	}

	public TitleData show(String id) {
		return new TitleData(unlocked, counters, id);
	}
}
