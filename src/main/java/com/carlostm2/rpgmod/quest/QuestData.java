package com.carlostm2.rpgmod.quest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Quêtes en cours, terminées, progression des objectifs ("quete#index" → nombre) et quête suivie. */
public record QuestData(List<String> active, List<String> done, Map<String, Integer> progress, String tracked) {
	public static final QuestData EMPTY = new QuestData(List.of(), List.of(), Map.of(), "");
	public static final Codec<QuestData> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.listOf().optionalFieldOf("active", List.of()).forGetter(QuestData::active),
			Codec.STRING.listOf().optionalFieldOf("done", List.of()).forGetter(QuestData::done),
			Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("progress", Map.of()).forGetter(QuestData::progress),
			Codec.STRING.optionalFieldOf("tracked", "").forGetter(QuestData::tracked)
	).apply(i, QuestData::new));
	public static final StreamCodec<RegistryFriendlyByteBuf, QuestData> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), QuestData::active,
			ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), QuestData::done,
			ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT), QuestData::progress,
			ByteBufCodecs.STRING_UTF8, QuestData::tracked,
			QuestData::new);

	public boolean isActive(String id) {
		return active.contains(id);
	}

	public boolean isDone(String id) {
		return done.contains(id);
	}

	public int progress(String id, int objective) {
		return progress.getOrDefault(id + "#" + objective, 0);
	}

	public QuestData withProgress(String id, int objective, int value) {
		Map<String, Integer> m = new HashMap<>(progress);
		m.put(id + "#" + objective, value);
		return new QuestData(active, done, m, tracked);
	}

	public QuestData accept(String id) {
		List<String> a = new ArrayList<>(active);
		if (!a.contains(id)) a.add(id);
		return new QuestData(a, done, progress, tracked.isEmpty() ? id : tracked);
	}

	public QuestData finish(String id) {
		List<String> a = new ArrayList<>(active);
		a.remove(id);
		List<String> d = new ArrayList<>(done);
		if (!d.contains(id)) d.add(id);
		Map<String, Integer> m = new HashMap<>(progress);
		m.keySet().removeIf(k -> k.startsWith(id + "#"));
		String t = tracked.equals(id) ? (a.isEmpty() ? "" : a.get(0)) : tracked;
		return new QuestData(a, d, m, t);
	}

	public QuestData abandon(String id) {
		List<String> a = new ArrayList<>(active);
		a.remove(id);
		Map<String, Integer> m = new HashMap<>(progress);
		m.keySet().removeIf(k -> k.startsWith(id + "#"));
		return new QuestData(a, done, m, tracked.equals(id) ? "" : tracked);
	}

	public QuestData track(String id) {
		return new QuestData(active, done, progress, id);
	}
}
