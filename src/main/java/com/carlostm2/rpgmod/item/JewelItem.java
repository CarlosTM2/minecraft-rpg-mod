package com.carlostm2.rpgmod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Bijou : clic droit pour l'équiper (il remplace le bijou déjà porté au même emplacement). */
public class JewelItem extends Item {
	public JewelItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer sp) equip(sp, hand);
		return InteractionResult.SUCCESS;
	}

	public static void equip(ServerPlayer sp, InteractionHand hand) {
		ItemStack inHand = sp.getItemInHand(hand);
		Jewel.Type type = Equipment.jewelType(inHand);
		if (type == null) return;
		JewelSlots slots = Equipment.jewels(sp);
		int target = -1;
		for (int i = 0; i < Jewel.SLOTS; i++) {
			if (Jewel.slotType(i) == type && slots.get(i).isEmpty()) {
				target = i;
				break;
			}
		}
		if (target < 0) for (int i = 0; i < Jewel.SLOTS; i++) if (Jewel.slotType(i) == type) {
			target = i;
			break;
		}
		ItemStack old = slots.get(target);
		Equipment.setJewels(sp, slots.with(target, inHand.copy()));
		sp.setItemInHand(hand, old);
		sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.ARMOR_EQUIP_GOLD, SoundSource.PLAYERS, 1f, 1.2f);
		sp.sendOverlayMessage(Component.literal(Jewel.SLOT_NAMES[target] + " équipé").withStyle(ChatFormatting.GOLD));
		com.carlostm2.rpgmod.rpg.StatEffects.apply(sp);
	}

	/** Retire un bijou et le remet dans l'inventaire. */
	public static void unequip(ServerPlayer sp, int slot) {
		if (slot < 0 || slot >= Jewel.SLOTS) return;
		JewelSlots slots = Equipment.jewels(sp);
		ItemStack st = slots.get(slot);
		if (st.isEmpty()) return;
		Equipment.setJewels(sp, slots.with(slot, ItemStack.EMPTY));
		if (!sp.getInventory().add(st)) sp.spawnAtLocation(sp.level(), st);
		com.carlostm2.rpgmod.rpg.StatEffects.apply(sp);
	}
}
