package com.carlostm2.rpgmod.prof;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.HashMap;
import java.util.Map;

/** XP totale de chaque métier (clé = id du métier). */
public record ProfessionData(Map<String, Integer> xp) {
	public static final ProfessionData EMPTY = new ProfessionData(Map.of());
	public static final Codec<ProfessionData> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("xp", Map.of()).forGetter(ProfessionData::xp)
	).apply(i, ProfessionData::new));
	public static final StreamCodec<RegistryFriendlyByteBuf, ProfessionData> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT), ProfessionData::xp,
			ProfessionData::new);

	public int total(Profession p) {
		return xp.getOrDefault(p.id, 0);
	}

	public int level(Profession p) {
		int left = total(p), lvl = 1;
		while (lvl < Profession.MAX_LEVEL && left >= Profession.xpToNext(lvl)) {
			left -= Profession.xpToNext(lvl);
			lvl++;
		}
		return lvl;
	}

	/** XP dans le niveau actuel. */
	public int progress(Profession p) {
		int left = total(p), lvl = 1;
		while (lvl < Profession.MAX_LEVEL && left >= Profession.xpToNext(lvl)) {
			left -= Profession.xpToNext(lvl);
			lvl++;
		}
		return left;
	}

	public ProfessionData plus(Profession p, int amount) {
		Map<String, Integer> m = new HashMap<>(xp);
		m.merge(p.id, amount, Integer::sum);
		return new ProfessionData(m);
	}
}
