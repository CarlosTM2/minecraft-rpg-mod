package com.carlostm2.rpgmod.item;

import com.carlostm2.rpgmod.rpg.Stat;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Rareté, niveau et bonus de stats d'un objet (composant de données). */
public record RpgItemData(String rarity, int level, Map<String, Integer> affixes) {
	public static final Codec<RpgItemData> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.optionalFieldOf("rarity", "COMMUN").forGetter(RpgItemData::rarity),
			Codec.INT.optionalFieldOf("level", 1).forGetter(RpgItemData::level),
			Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("affixes", Map.of()).forGetter(RpgItemData::affixes)
	).apply(i, RpgItemData::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, RpgItemData> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, RpgItemData::rarity,
			ByteBufCodecs.VAR_INT, RpgItemData::level,
			ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT), RpgItemData::affixes,
			RpgItemData::new);

	public ItemRarity rarityEnum() {
		return ItemRarity.byName(rarity);
	}

	public int affix(Stat s) {
		return affixes.getOrDefault(s.name(), 0);
	}

	/** Bonus dans l'ordre des stats, pour l'affichage. */
	public Map<Stat, Integer> ordered() {
		Map<Stat, Integer> m = new LinkedHashMap<>();
		for (Stat s : Stat.values()) if (affix(s) != 0) m.put(s, affix(s));
		return m;
	}
}
