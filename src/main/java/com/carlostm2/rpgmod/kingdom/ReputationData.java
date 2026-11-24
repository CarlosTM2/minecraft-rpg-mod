package com.carlostm2.rpgmod.kingdom;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.HashMap;
import java.util.Map;

/**
 * Réputation du joueur auprès de chaque royaume, prime en cours et capitales connues (copie pour l'interface).
 *
 * @param rep       royaume → points
 * @param bounty    royaume de la prime en cours ("" = aucune)
 * @param progress  monstres abattus pour la prime
 * @param goal      monstres à abattre
 * @param claimed   récompenses déjà reçues (anneau royal…)
 * @param capitals  royaume → position de sa capitale (BlockPos.asLong)
 */
public record ReputationData(Map<String, Integer> rep, String bounty, int progress, int goal, Map<String, Boolean> claimed,
							 Map<String, Long> capitals) {
	public static final ReputationData EMPTY = new ReputationData(Map.of(), "", 0, 0, Map.of(), Map.of());
	public static final Codec<ReputationData> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("rep", Map.of()).forGetter(ReputationData::rep),
			Codec.STRING.optionalFieldOf("bounty", "").forGetter(ReputationData::bounty),
			Codec.INT.optionalFieldOf("progress", 0).forGetter(ReputationData::progress),
			Codec.INT.optionalFieldOf("goal", 0).forGetter(ReputationData::goal),
			Codec.unboundedMap(Codec.STRING, Codec.BOOL).optionalFieldOf("claimed", Map.of()).forGetter(ReputationData::claimed),
			Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("capitals", Map.of()).forGetter(ReputationData::capitals)
	).apply(i, ReputationData::new));
	public static final StreamCodec<RegistryFriendlyByteBuf, ReputationData> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT), ReputationData::rep,
			ByteBufCodecs.STRING_UTF8, ReputationData::bounty,
			ByteBufCodecs.VAR_INT, ReputationData::progress,
			ByteBufCodecs.VAR_INT, ReputationData::goal,
			ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.BOOL), ReputationData::claimed,
			ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_LONG), ReputationData::capitals,
			ReputationData::new);

	public int of(Kingdom k) {
		return rep.getOrDefault(k.id, 0);
	}

	public ReputationData add(Kingdom k, int amount) {
		Map<String, Integer> m = new HashMap<>(rep);
		m.merge(k.id, amount, Integer::sum);
		return new ReputationData(m, bounty, progress, goal, claimed, capitals);
	}

	public ReputationData withBounty(String kingdom, int progress, int goal) {
		return new ReputationData(rep, kingdom, progress, goal, claimed, capitals);
	}

	public ReputationData claim(String key) {
		Map<String, Boolean> m = new HashMap<>(claimed);
		m.put(key, true);
		return new ReputationData(rep, bounty, progress, goal, m, capitals);
	}

	public ReputationData withCapitals(Map<String, Long> c) {
		return new ReputationData(rep, bounty, progress, goal, claimed, Map.copyOf(c));
	}
}
