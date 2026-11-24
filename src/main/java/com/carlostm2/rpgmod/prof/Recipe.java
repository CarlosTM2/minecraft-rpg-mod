package com.carlostm2.rpgmod.prof;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.function.Function;

/** Recette d'artisanat. {@code result} fabrique l'objet (avec rareté) ; {@code preview} donne l'icône affichée. */
public record Recipe(String id, Profession profession, String name, int itemLevel, int professionLevel,
					 List<Ingredient> ingredients, Function<Player, ItemStack> preview, Result result) {
	public record Ingredient(Item item, int count) {
	}

	public interface Result {
		ItemStack make(ServerPlayer p, RandomSource r);
	}
}
