package com.carlostm2.rpgmod.spell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Sorts équipés (5 emplacements + ultime), recharges (en temps de jeu) et ressource de classe
 * (âmes du Faucheur, combos du Moine).
 */
public record SpellData(List<String> slots, Map<String, Long> cooldowns, int resource) {
	public static final int SLOTS = 6;
	public static final int ULT_SLOT = 5;

	public static final SpellData DEFAULT = new SpellData(List.of("", "", "", "", "", ""), Map.of(), 0);

	public static final Codec<SpellData> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.listOf().optionalFieldOf("slots", DEFAULT.slots).forGetter(SpellData::slots),
			Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("cooldowns", Map.of()).forGetter(SpellData::cooldowns),
			Codec.INT.optionalFieldOf("resource", 0).forGetter(SpellData::resource)
	).apply(i, SpellData::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, SpellData> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), SpellData::slots,
			ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_LONG), SpellData::cooldowns,
			ByteBufCodecs.VAR_INT, SpellData::resource,
			SpellData::new);

	public String slot(int i) {
		return i >= 0 && i < slots.size() ? slots.get(i) : "";
	}

	public SpellData withSlot(int index, String spellId) {
		List<String> s = new ArrayList<>(slots);
		while (s.size() < SLOTS) s.add("");
		for (int i = 0; i < s.size(); i++) if (!spellId.isEmpty() && s.get(i).equals(spellId)) s.set(i, "");
		s.set(index, spellId);
		return new SpellData(List.copyOf(s), cooldowns, resource);
	}

	public long cooldownEnd(String spellId) {
		return cooldowns.getOrDefault(spellId, 0L);
	}

	public SpellData withCooldown(String spellId, long end, long now) {
		Map<String, Long> m = new HashMap<>();
		cooldowns.forEach((k, v) -> {
			if (v > now) m.put(k, v);
		});
		if (end > now) m.put(spellId, end);
		else m.remove(spellId);
		return new SpellData(slots, Map.copyOf(m), resource);
	}

	public SpellData withResource(int r) {
		return new SpellData(slots, cooldowns, r);
	}
}
