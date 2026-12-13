package com.carlostm2.rpgmod.rpg;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

import java.util.Optional;

/**
 * Données RPG d'un joueur, attachées à son entité (sauvegardées et synchronisées avec son client).
 * Immuable : chaque changement crée une nouvelle instance.
 */
public record RpgData(
		String rpgClass,
		int level,
		int xp,
		int points,
		int force,
		int agilite,
		int intelligence,
		int vitalite,
		int sagesse,
		int chance,
		float mana,
		int dexterite
) {
	public static final RpgData DEFAULT = new RpgData("", 1, 0, 0, 0, 0, 0, 0, 0, 0, 100f, 0);

	public static final Codec<RpgData> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.optionalFieldOf("class", "").forGetter(RpgData::rpgClass),
			Codec.INT.optionalFieldOf("level", 1).forGetter(RpgData::level),
			Codec.INT.optionalFieldOf("xp", 0).forGetter(RpgData::xp),
			Codec.INT.optionalFieldOf("points", 0).forGetter(RpgData::points),
			Codec.INT.optionalFieldOf("force", 0).forGetter(RpgData::force),
			Codec.INT.optionalFieldOf("agilite", 0).forGetter(RpgData::agilite),
			Codec.INT.optionalFieldOf("intelligence", 0).forGetter(RpgData::intelligence),
			Codec.INT.optionalFieldOf("vitalite", 0).forGetter(RpgData::vitalite),
			Codec.INT.optionalFieldOf("sagesse", 0).forGetter(RpgData::sagesse),
			Codec.INT.optionalFieldOf("chance", 0).forGetter(RpgData::chance),
			Codec.FLOAT.optionalFieldOf("mana", 100f).forGetter(RpgData::mana),
			Codec.INT.optionalFieldOf("dexterite", 0).forGetter(RpgData::dexterite)
	).apply(i, RpgData::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, RpgData> STREAM_CODEC = StreamCodec.of(
			(buf, d) -> {
				buf.writeUtf(d.rpgClass);
				buf.writeVarInt(d.level);
				buf.writeVarInt(d.xp);
				buf.writeVarInt(d.points);
				buf.writeVarInt(d.force);
				buf.writeVarInt(d.agilite);
				buf.writeVarInt(d.intelligence);
				buf.writeVarInt(d.vitalite);
				buf.writeVarInt(d.sagesse);
				buf.writeVarInt(d.chance);
				buf.writeFloat(d.mana);
				buf.writeVarInt(d.dexterite);
			},
			buf -> new RpgData(buf.readUtf(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
					buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
					buf.readVarInt(), buf.readFloat(), buf.readVarInt())
	);

	public Optional<RpgClass> clazz() {
		return RpgClass.byId(rpgClass);
	}

	public boolean hasClass() {
		return clazz().isPresent();
	}

	public int stat(Stat stat) {
		return switch (stat) {
			case FORCE -> force;
			case AGILITE -> agilite;
			case INTELLIGENCE -> intelligence;
			case VITALITE -> vitalite;
			case SAGESSE -> sagesse;
			case CHANCE -> chance;
			case DEXTERITE -> dexterite;
		};
	}

	public RpgData withStat(Stat stat, int value) {
		return new RpgData(rpgClass, level, xp, points,
				stat == Stat.FORCE ? value : force,
				stat == Stat.AGILITE ? value : agilite,
				stat == Stat.INTELLIGENCE ? value : intelligence,
				stat == Stat.VITALITE ? value : vitalite,
				stat == Stat.SAGESSE ? value : sagesse,
				stat == Stat.CHANCE ? value : chance,
				mana, stat == Stat.DEXTERITE ? value : dexterite);
	}

	public RpgData withClass(String c) {
		return new RpgData(c, level, xp, points, force, agilite, intelligence, vitalite, sagesse, chance, mana, dexterite);
	}

	public RpgData withProgress(int newLevel, int newXp, int newPoints) {
		return new RpgData(rpgClass, newLevel, newXp, newPoints, force, agilite, intelligence, vitalite, sagesse, chance, mana, dexterite);
	}

	/** Rend tous les points de stats (réattribution gratuite). */
	public RpgData withStatsRefunded() {
		int spent = 0;
		RpgData d = this;
		for (Stat s : Stat.values()) {
			spent += stat(s);
			d = d.withStat(s, 0);
		}
		return d.withPoints(points() + spent);
	}

	public RpgData withPoints(int newPoints) {
		return new RpgData(rpgClass, level, xp, newPoints, force, agilite, intelligence, vitalite, sagesse, chance, mana, dexterite);
	}

	public RpgData withMana(float newMana) {
		return new RpgData(rpgClass, level, xp, points, force, agilite, intelligence, vitalite, sagesse, chance, newMana, dexterite);
	}


}
