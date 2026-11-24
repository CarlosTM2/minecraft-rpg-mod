package com.carlostm2.rpgmod.quest;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Une quête : texte d'introduction, objectifs, récompenses. On l'accepte et on la rend auprès d'un
 * villageois (les villages sont les relais de l'histoire). {@code main} : quête de l'histoire principale.
 */
public record Quest(String id, String title, boolean main, int chapter, int level, String prereq, String giver,
					String intro, String done, List<Objective> objectives, int xp, int copper,
					Supplier<ItemStack> reward, String rewardText) {

	public enum Type { KILL, COLLECT, DUNGEON }

	/** Objectif : tuer (filtre sur la victime), rapporter des objets, ou terminer un donjon. */
	public record Objective(Type type, String label, int count, Predicate<LivingEntity> victim, Supplier<Item> item, String dungeon) {
		public static Objective kill(String label, int count, Predicate<LivingEntity> victim) {
			return new Objective(Type.KILL, label, count, victim, null, null);
		}

		public static Objective collect(String label, int count, Supplier<Item> item) {
			return new Objective(Type.COLLECT, label, count, null, item, null);
		}

		public static Objective dungeon(String label, String dungeonId) {
			return new Objective(Type.DUNGEON, label, 1, null, null, dungeonId);
		}
	}
}
