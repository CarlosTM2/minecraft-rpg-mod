package com.carlostm2.rpgmod.event;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.List;

/**
 * Quêtes quotidiennes du « Système ».
 *
 * @param day      jour (depuis 1970) des quêtes en cours
 * @param tasks    identifiants des 3 tâches (voir {@link Daily.Task})
 * @param goals    objectif de chaque tâche
 * @param progress avancement de chaque tâche
 * @param claimed  récompense du jour reçue
 * @param streak   jours d'affilée réussis
 */
public record DailyData(long day, List<String> tasks, List<Integer> goals, List<Integer> progress, boolean claimed, int streak) {
	public static final DailyData EMPTY = new DailyData(-1, List.of(), List.of(), List.of(), false, 0);
	public static final Codec<DailyData> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.LONG.optionalFieldOf("day", -1L).forGetter(DailyData::day),
			Codec.STRING.listOf().optionalFieldOf("tasks", List.of()).forGetter(DailyData::tasks),
			Codec.INT.listOf().optionalFieldOf("goals", List.of()).forGetter(DailyData::goals),
			Codec.INT.listOf().optionalFieldOf("progress", List.of()).forGetter(DailyData::progress),
			Codec.BOOL.optionalFieldOf("claimed", false).forGetter(DailyData::claimed),
			Codec.INT.optionalFieldOf("streak", 0).forGetter(DailyData::streak)
	).apply(i, DailyData::new));
	public static final StreamCodec<RegistryFriendlyByteBuf, DailyData> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_LONG, DailyData::day,
			ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), DailyData::tasks,
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), DailyData::goals,
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), DailyData::progress,
			ByteBufCodecs.BOOL, DailyData::claimed,
			ByteBufCodecs.VAR_INT, DailyData::streak,
			DailyData::new);

	public boolean allDone() {
		if (tasks.isEmpty()) return false;
		for (int i = 0; i < tasks.size(); i++) if (progress.get(i) < goals.get(i)) return false;
		return true;
	}

	public DailyData add(int index, int amount) {
		List<Integer> p = new ArrayList<>(progress);
		p.set(index, Math.min(goals.get(index), p.get(index) + amount));
		return new DailyData(day, tasks, goals, p, claimed, streak);
	}

	public DailyData claim() {
		return new DailyData(day, tasks, goals, progress, true, streak + 1);
	}
}
