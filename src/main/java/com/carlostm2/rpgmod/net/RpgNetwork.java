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
		PayloadTypeRegistry.clientboundPlay().register(CastAnimPayload.TYPE, CastAnimPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(BasicAttackPayload.TYPE, BasicAttackPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(BasicAttackPayload.TYPE, (payload, ctx) ->
				com.carlostm2.rpgmod.spell.BasicAttacks.attack(ctx.player()));

		ServerPlayNetworking.registerGlobalReceiver(ChooseClassPayload.TYPE, (payload, ctx) -> chooseClass(ctx.player(), payload.classId()));
		ServerPlayNetworking.registerGlobalReceiver(AllocateStatPayload.TYPE, (payload, ctx) -> allocate(ctx.player(), payload.stat(), payload.amount()));
		ServerPlayNetworking.registerGlobalReceiver(CastSpellPayload.TYPE, (payload, ctx) -> SpellEngine.cast(ctx.player(), payload.slot()));
		ServerPlayNetworking.registerGlobalReceiver(UnequipJewelPayload.TYPE, (payload, ctx) ->
				com.carlostm2.rpgmod.item.JewelItem.unequip(ctx.player(), payload.slot()));
		ServerPlayNetworking.registerGlobalReceiver(SetSlotPayload.TYPE, (payload, ctx) -> SpellEngine.setSlot(ctx.player(), payload.slot(), payload.spellId()));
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
		player.sendSystemMessage(Component.literal("Tu es maintenant " + c.displayName + " !")
				.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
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
}
