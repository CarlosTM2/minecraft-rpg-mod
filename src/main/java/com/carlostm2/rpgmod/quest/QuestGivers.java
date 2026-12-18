package com.carlostm2.rpgmod.quest;

import java.util.ArrayList;
import java.util.List;

import com.carlostm2.rpgmod.net.Ui;
import com.carlostm2.rpgmod.net.UiPayload;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;

/**
 * PNJ donneurs de quêtes : l'Aubergiste de chaque capitale (il garde ses rumeurs) et tout PNJ marqué {@link #TAG}. Un clic droit ouvre une fenêtre :
 * quêtes à rendre, quêtes disponibles (texte d'introduction au survol) et quêtes en cours, avec des boutons.
 */
public final class QuestGivers {
	public static final String TAG = "rpgmod_quetes";

	private QuestGivers() {
	}

	public static boolean isGiver(Entity e) {
		return e.entityTags().contains(TAG);
	}

	public static void init() {
		UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			if (world.isClientSide() || hand != InteractionHand.MAIN_HAND || !isGiver(entity) || !(player instanceof ServerPlayer sp))
				return InteractionResult.PASS;
			open(sp, entity, null);
			return InteractionResult.SUCCESS;
		});
		// Boutons de la fenêtre : accepter / rendre.
		net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((d, reg, env) -> d.register(
				net.minecraft.commands.Commands.literal("quete")
						.then(net.minecraft.commands.Commands.argument("action", com.mojang.brigadier.arguments.StringArgumentType.word())
								.then(net.minecraft.commands.Commands.argument("id", com.mojang.brigadier.arguments.StringArgumentType.word())
										.executes(ctx -> {
											ServerPlayer p = ctx.getSource().getPlayerOrException();
											String a = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "action");
											String id = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "id");
											if (a.equals("accepter")) Quests.action(p, "accept", id);
											else if (a.equals("rendre")) Quests.action(p, "turnin", id);
											return 1;
										})))));
	}

	public static void open(ServerPlayer p, Entity npc, String rumor) {
		QuestData d = Quests.data(p);
		int lv = RpgAttachments.get(p).level();
		List<UiPayload.Option> opts = new ArrayList<>();
		MutableComponent text = Component.literal(npc.getName().getString() + "\n").withStyle(ChatFormatting.GOLD);
		List<String> running = new ArrayList<>();
		for (Quest q : Quests.all()) {
			if (d.isActive(q.id())) {
				if (Quests.complete(p, q))
					opts.add(new UiPayload.Option("✔ Rendre : " + q.title(), "/quete rendre " + q.id(), q.done()));
				else running.add(q.title());
			}
		}
		for (Quest q : Quests.all()) {
			if (opts.size() >= 8) break;
			if (d.isActive(q.id()) || !Quests.unlocked(p, q)) continue;
			if (lv < q.level()) continue;
			opts.add(new UiPayload.Option((q.main() ? "✦ " : "+ ") + q.title() + " (niv. " + q.level() + ")", "/quete accepter " + q.id(),
					q.giver() + " : " + q.intro()));
		}
		if (opts.isEmpty() && running.isEmpty()) text.append(Component.literal("« Rien pour toi pour l'instant. Reviens plus fort. »").withStyle(ChatFormatting.GRAY));
		else text.append(Component.literal("« Voici ce que j'ai pour toi. »").withStyle(ChatFormatting.WHITE));
		if (rumor != null) text.append(Component.literal("\nRumeur : " + rumor).withStyle(ChatFormatting.DARK_AQUA));
		if (!running.isEmpty()) {
			text.append(Component.literal("\nEn cours :").withStyle(ChatFormatting.GRAY));
			for (String r : running.subList(0, Math.min(5, running.size()))) text.append(Component.literal("\n • " + r).withStyle(ChatFormatting.DARK_GRAY));
		}
		opts.add(new UiPayload.Option("Au revoir", "", ""));
		Ui.dialog(p, text, opts);
	}
}
