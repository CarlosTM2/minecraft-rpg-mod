package com.carlostm2.rpgmod.net;

import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.rpg.RpgClass;
import com.carlostm2.rpgmod.rpg.RpgData;
import com.carlostm2.rpgmod.rpg.Stat;
import com.carlostm2.rpgmod.rpg.StatEffects;
import com.carlostm2.rpgmod.spell.SpellEngine;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class RpgNetwork {
	private RpgNetwork() {
	}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(ChooseClassPayload.TYPE, ChooseClassPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(AllocateStatPayload.TYPE, AllocateStatPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(CastSpellPayload.TYPE, CastSpellPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SetSlotPayload.TYPE, SetSlotPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(UnequipJewelPayload.TYPE, UnequipJewelPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ForgePayload.TYPE, ForgePayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(CastAnimPayload.TYPE, CastAnimPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SlotRollPayload.TYPE, SlotRollPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(BasicAttackPayload.TYPE, BasicAttackPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ChooseElementPayload.TYPE, ChooseElementPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(CraftPayload.TYPE, CraftPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ShopPayload.TYPE, ShopPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(QuestPayload.TYPE, QuestPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(TitlePayload.TYPE, TitlePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ActionPayload.TYPE, ActionPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(AuctionListPayload.TYPE, AuctionListPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ReadyCheckPayload.TYPE, ReadyCheckPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(UiPayload.TYPE, UiPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(InfoPayload.TYPE, InfoPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ActionPayload.TYPE, (payload, ctx) -> action(ctx.player(), payload.kind(), payload.arg()));
		ServerPlayNetworking.registerGlobalReceiver(TitlePayload.TYPE, (payload, ctx) -> com.carlostm2.rpgmod.title.Titles.show(ctx.player(), payload.titleId()));
		ServerPlayNetworking.registerGlobalReceiver(QuestPayload.TYPE, (payload, ctx) ->
				com.carlostm2.rpgmod.quest.Quests.action(ctx.player(), payload.action(), payload.questId()));
		ServerPlayNetworking.registerGlobalReceiver(ShopPayload.TYPE, (payload, ctx) -> com.carlostm2.rpgmod.item.Shop.handle(ctx.player(), payload.offerId()));
		ServerPlayNetworking.registerGlobalReceiver(CraftPayload.TYPE, (payload, ctx) -> com.carlostm2.rpgmod.prof.Crafting.craft(ctx.player(), payload.recipeId()));
		ServerPlayNetworking.registerGlobalReceiver(ChooseElementPayload.TYPE, (payload, ctx) -> chooseElement(ctx.player(), payload.elementId()));
		ServerPlayNetworking.registerGlobalReceiver(BasicAttackPayload.TYPE, (payload, ctx) ->
				com.carlostm2.rpgmod.spell.BasicAttacks.attack(ctx.player()));

		ServerPlayNetworking.registerGlobalReceiver(ChooseClassPayload.TYPE, (payload, ctx) -> chooseClass(ctx.player(), payload.classId()));
		ServerPlayNetworking.registerGlobalReceiver(AllocateStatPayload.TYPE, (payload, ctx) -> allocate(ctx.player(), payload.stat(), payload.amount()));
		ServerPlayNetworking.registerGlobalReceiver(CastSpellPayload.TYPE, (payload, ctx) -> SpellEngine.cast(ctx.player(), payload.slot()));
		ServerPlayNetworking.registerGlobalReceiver(UnequipJewelPayload.TYPE, (payload, ctx) ->
				com.carlostm2.rpgmod.item.JewelItem.unequip(ctx.player(), payload.slot()));
		ServerPlayNetworking.registerGlobalReceiver(ForgePayload.TYPE, (payload, ctx) -> com.carlostm2.rpgmod.prof.Forgemagie.fromBench(ctx.player()));
		ServerPlayNetworking.registerGlobalReceiver(SetSlotPayload.TYPE, (payload, ctx) -> SpellEngine.setSlot(ctx.player(), payload.slot(), payload.spellId()));
	}

	private static void chooseElement(ServerPlayer player, String id) {
		RpgData d = RpgAttachments.get(player);
		// Un essai d'élément (fragment) en cours ne bloque pas le vrai choix.
		com.carlostm2.rpgmod.rpg.Myriade.endTrial(player, true);
		d = RpgAttachments.get(player);
		if (com.carlostm2.rpgmod.rpg.Myriade.blocksElement(player)) {
			player.sendOverlayMessage(net.minecraft.network.chat.Component.literal("Tu as refusé tous les éléments.").withStyle(ChatFormatting.RED));
			return;
		}
		com.carlostm2.rpgmod.rpg.Element e = com.carlostm2.rpgmod.rpg.Element.byId(id).orElse(null);
		if (e == null || !d.hasClass() || d.level() < com.carlostm2.rpgmod.rpg.Element.UNLOCK_LEVEL) return;
		if (RpgAttachments.element(player).orElse(null) == e) return;
		if (RpgAttachments.element(player).isPresent() && !com.carlostm2.rpgmod.rpg.Fusion.hidden(player).isEmpty()) {
			player.sendOverlayMessage(net.minecraft.network.chat.Component.literal("Ton 2e emplacement contient un élément caché : vide-le d'abord (Pierre de réharmonisation, accroupi).")
					.withStyle(ChatFormatting.RED));
			return;
		}
		if (RpgAttachments.element(player).isPresent() && RpgAttachments.element2(player).isEmpty() && d.level() >= com.carlostm2.rpgmod.rpg.Element.SECOND_LEVEL) {
			RpgAttachments.setElement2(player, e);
			com.carlostm2.rpgmod.net.Ui.say(player, net.minecraft.network.chat.Component.literal("Deuxième élément choisi : ")
					.append(net.minecraft.network.chat.Component.literal(e.displayName).withStyle(st -> st.withColor(e.color)))
					.append(net.minecraft.network.chat.Component.literal(" (+8 % sur ses coups ; il compte pour les Éveils cachés et les fusions).").withStyle(ChatFormatting.GRAY)));
			player.level().sendParticles(net.minecraft.core.particles.ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY() + 1, player.getZ(), 40, 0.5, 0.8, 0.5, 0.3);
			com.carlostm2.rpgmod.rpg.Ascension.hint(player);
			com.carlostm2.rpgmod.rpg.Ascension.checkHidden(player);
			com.carlostm2.rpgmod.rpg.Fusion.offer(player);
			return;
		}
		if (RpgAttachments.element(player).isPresent()) {
			if (RpgAttachments.element2(player).isEmpty()) {
				player.sendOverlayMessage(net.minecraft.network.chat.Component.literal("Ton deuxième élément se débloque au niveau 150.").withStyle(ChatFormatting.RED));
				return;
			}
			player.sendOverlayMessage(net.minecraft.network.chat.Component.literal(
					"Ton élément est fixé. Utilise une Pierre de réharmonisation (marchand) pour en changer.").withStyle(ChatFormatting.RED));
			return;
		}
		RpgAttachments.setElement(player, e);
		// La stat qui renforce les sorts devient celle de l'élément : les points de stats sont rendus pour se réorganiser.
		RpgAttachments.set(player, RpgAttachments.get(player).withStatsRefunded());
		com.carlostm2.rpgmod.rpg.StatEffects.apply(player);
		com.carlostm2.rpgmod.net.Ui.say(player, net.minecraft.network.chat.Component.literal("Élément choisi : ")
				.append(net.minecraft.network.chat.Component.literal(e.displayName).withStyle(st -> st.withColor(e.color))));
		com.carlostm2.rpgmod.net.Ui.say(player, net.minecraft.network.chat.Component.literal("Tous tes dégâts (sorts et arme) sont maintenant renforcés par la stat ")
				.withStyle(ChatFormatting.GRAY)
				.append(net.minecraft.network.chat.Component.literal(e.affinity.displayName).withStyle(ChatFormatting.GOLD))
				.append(net.minecraft.network.chat.Component.literal(" (+1 % par point). Tes points de stats te sont rendus : place-les dans le menu Personnage.")
						.withStyle(ChatFormatting.GRAY)));
		player.level().sendParticles(net.minecraft.core.particles.ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY() + 1, player.getZ(), 40, 0.5, 0.8, 0.5, 0.3);
		com.carlostm2.rpgmod.rpg.Ascension.hint(player);
		com.carlostm2.rpgmod.rpg.Fusion.offer(player);
		if (d.level() >= com.carlostm2.rpgmod.rpg.Ascension.AWAKEN_LEVEL) com.carlostm2.rpgmod.rpg.Ascension.awaken(player);
	}

	private static void chooseClass(ServerPlayer player, String classId) {
		RpgData d = RpgAttachments.get(player);
		if (d.hasClass()) return; // la classe de base ne se change pas
		RpgClass c = RpgClass.byId(classId).orElse(null);
		if (c == null) return;
		RpgAttachments.set(player, d.withClass(c.id).withMana(100f + c.bonusMana));
		StatEffects.apply(player);
		SpellEngine.reset(player);
		SpellEngine.autofill(player);
		for (net.minecraft.world.item.ItemStack st : com.carlostm2.rpgmod.item.RpgItems.starter(c)) {
			if (!player.getInventory().add(st)) player.spawnAtLocation(player.level(), st);
		}
		player.setHealth(player.getMaxHealth());
		com.carlostm2.rpgmod.net.Ui.say(player, Component.literal("Tu es maintenant " + c.displayName + " !")
				.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		// Premier sort : où il est et comment le lancer, puis la première quête.
		var first = com.carlostm2.rpgmod.spell.Spells.get(com.carlostm2.rpgmod.spell.SpellEngine.spells(player).slot(0));
		if (first != null) com.carlostm2.rpgmod.net.Ui.say(player, Component.literal("Ton premier sort, ").withStyle(ChatFormatting.AQUA)
				.append(Component.literal(first.name()).withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD))
				.append(Component.literal(", est sur la touche ").withStyle(ChatFormatting.AQUA))
				.append(Component.keybind("key.rpgmod.spell1").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD))
				.append(Component.literal(" : " + first.description()).withStyle(ChatFormatting.GRAY)));
		com.carlostm2.rpgmod.quest.Quests.suggestFirst(player);
	}

	private static void allocate(ServerPlayer player, int statIndex, int amount) {
		if (statIndex < 0 || statIndex >= Stat.values().length || amount <= 0) return;
		RpgData d = RpgAttachments.get(player);
		if (!d.hasClass()) return;
		int spend = Math.min(amount, d.points());
		if (spend <= 0) return;
		Stat stat = Stat.values()[statIndex];
		RpgAttachments.set(player, d.withStat(stat, d.stat(stat) + spend).withPoints(d.points() - spend));
		StatEffects.apply(player);
	}

	/** Actions de menu génériques. */
	public static void action(net.minecraft.server.level.ServerPlayer p, String kind, String arg) {
		switch (kind) {
			case "talent" -> {
				String err = com.carlostm2.rpgmod.rpg.Talents.spend(p, arg);
				if (err != null) p.sendOverlayMessage(net.minecraft.network.chat.Component.literal(err).withStyle(net.minecraft.ChatFormatting.RED));
			}
			case "talent_reset" -> com.carlostm2.rpgmod.rpg.Talents.reset(p);
			case "myriade_refuse" -> com.carlostm2.rpgmod.rpg.Myriade.refuse(p);
			case "myriade_ult" -> com.carlostm2.rpgmod.rpg.Myriade.ultimate(p);
			case "myriade_forme" -> com.carlostm2.rpgmod.rpg.Myriade.switchFormKey(p);
			case "myriade_ult_suivant" -> com.carlostm2.rpgmod.rpg.Myriade.cycleUltimate(p);
			case "trier_inventaire" -> com.carlostm2.rpgmod.item.InventorySort.sort(p);
			case "pret" -> com.carlostm2.rpgmod.party.ReadyCheck.answer(p, true);
			case "passe" -> com.carlostm2.rpgmod.party.ReadyCheck.answer(p, false);
			case "lancer" -> com.carlostm2.rpgmod.party.ReadyCheck.launchNow(p);
			case "annuler_depart" -> com.carlostm2.rpgmod.party.ReadyCheck.cancel(p);
			case "ah_open" -> com.carlostm2.rpgmod.social.AuctionHouse.send(p);
			case "ah_buy", "ah_cancel" -> {
				String err = kind.equals("ah_buy") ? com.carlostm2.rpgmod.social.AuctionHouse.buy(p, arg) : com.carlostm2.rpgmod.social.AuctionHouse.cancel(p, arg);
				if (err != null) p.sendOverlayMessage(net.minecraft.network.chat.Component.literal(err).withStyle(net.minecraft.ChatFormatting.RED));
				com.carlostm2.rpgmod.social.AuctionHouse.send(p);
			}
			case "guild_open" -> com.carlostm2.rpgmod.social.Guilds.send(p);
			case "bank_open", "bank_guild", "bank_dep", "bank_wd" -> {
				if (!com.carlostm2.rpgmod.item.Storage.nearBanker(p)) {
					p.sendOverlayMessage(net.minecraft.network.chat.Component.literal("Il faut être près d'un banquier : dans les capitales ou au Sanctuaire de l'Éveil.")
							.withStyle(net.minecraft.ChatFormatting.RED));
					return;
				}
				if (kind.equals("bank_open")) {
					com.carlostm2.rpgmod.item.Storage.openBank(p);
					return;
				}
				if (kind.equals("bank_guild")) {
					com.carlostm2.rpgmod.item.Storage.openGuildChest(p);
					return;
				}
				int amount;
				try {
					amount = Integer.parseInt(arg);
				} catch (NumberFormatException e) {
					return;
				}
				boolean dep = kind.equals("bank_dep");
				if (amount < 0) amount = dep ? com.carlostm2.rpgmod.item.Economy.purse(p) : com.carlostm2.rpgmod.item.Storage.coins(p);
				if (amount <= 0) return;
				String err = dep ? com.carlostm2.rpgmod.item.Storage.deposit(p, amount) : com.carlostm2.rpgmod.item.Storage.withdraw(p, amount);
				if (err != null) p.sendOverlayMessage(net.minecraft.network.chat.Component.literal(err).withStyle(net.minecraft.ChatFormatting.RED));
			}
			default -> {
			}
		}
	}
}
