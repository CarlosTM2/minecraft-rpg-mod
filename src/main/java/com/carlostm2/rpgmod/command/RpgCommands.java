package com.carlostm2.rpgmod.command;

import com.carlostm2.rpgmod.rpg.Progression;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.rpg.RpgData;
import com.carlostm2.rpgmod.rpg.StatEffects;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** /rpg info pour tous ; /rpg xp et /rpg reset pour les opérateurs (tests). */
public final class RpgCommands {
	private RpgCommands() {
	}

	public static void init() {
		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> dispatcher.register(
				Commands.literal("rpg")
						.then(Commands.literal("info").executes(ctx -> {
							ServerPlayer p = ctx.getSource().getPlayerOrException();
							RpgData d = RpgAttachments.get(p);
							String cls = d.clazz().map(c -> c.displayName).orElse("aucune");
							ctx.getSource().sendSuccess(() -> Component.literal(
									"Classe : " + cls + " | Niveau " + d.level() + " | XP " + d.xp() + "/" + Progression.xpToNext(d.level())
											+ " | Points : " + d.points()), false);
							return 1;
						}))
						.then(Commands.literal("xp")
								.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
								.then(Commands.argument("montant", IntegerArgumentType.integer(1)).executes(ctx -> {
									ServerPlayer p = ctx.getSource().getPlayerOrException();
									Progression.addXp(p, IntegerArgumentType.getInteger(ctx, "montant"));
									return 1;
								})))
						.then(Commands.literal("reset")
								.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
								.executes(ctx -> {
									ServerPlayer p = ctx.getSource().getPlayerOrException();
									RpgAttachments.set(p, RpgData.DEFAULT);
									com.carlostm2.rpgmod.spell.SpellEngine.reset(p);
									StatEffects.apply(p);
									ctx.getSource().sendSuccess(() -> Component.literal("Données RPG remises à zéro."), false);
									return 1;
								}))
		));
	}
}
