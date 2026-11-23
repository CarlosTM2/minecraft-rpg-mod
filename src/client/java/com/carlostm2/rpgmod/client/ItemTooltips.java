package com.carlostm2.rpgmod.client;

import com.carlostm2.rpgmod.item.Gear;
import com.carlostm2.rpgmod.item.ItemRarity;
import com.carlostm2.rpgmod.item.RpgItemData;
import com.carlostm2.rpgmod.item.RpgItems;
import com.carlostm2.rpgmod.item.WeaponKind;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.rpg.Stat;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.Map;

/** Infobulle des armes : rareté, niveau, classe et bonus de stats. */
public final class ItemTooltips {
	private ItemTooltips() {
	}

	public static void init() {
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
			WeaponKind kind = RpgItems.kindOf(stack);
			RpgItemData data = stack.get(RpgItems.DATA);
			if (kind == null && data == null && com.carlostm2.rpgmod.item.Equipment.setOf(stack) == null) return;
			int at = Math.min(1, lines.size());
			var player = Minecraft.getInstance().player;
			if (data != null) {
				ItemRarity r = data.rarityEnum();
				boolean tooHigh = player != null && data.level() > RpgAttachments.get(player).level();
				lines.add(at++, Component.literal(r.displayName).withStyle(s -> s.withColor(r.color))
						.append(Component.literal(" — Niveau " + data.level()).withStyle(tooHigh ? ChatFormatting.RED : ChatFormatting.GRAY)));
			}
			if (kind != null) {
				boolean wrongClass = player != null && RpgAttachments.get(player).clazz().orElse(null) != kind.clazz;
				lines.add(at++, Component.literal("Arme de " + kind.clazz.displayName + " (" + kind.displayName + ")")
						.withStyle(wrongClass ? ChatFormatting.RED : ChatFormatting.DARK_AQUA));
			}
			if (data != null) {
				for (Map.Entry<Stat, Integer> e : data.ordered().entrySet()) {
					lines.add(at++, Component.literal("+" + e.getValue() + " " + e.getKey().displayName).withStyle(ChatFormatting.BLUE));
				}
				if (kind != null && player != null && !Gear.usable(player, stack) && !data.affixes().isEmpty()) {
					lines.add(at++, Component.literal("Bonus inactifs (classe ou niveau)").withStyle(ChatFormatting.DARK_RED));
				}
			}
			com.carlostm2.rpgmod.item.ArmorSet set = com.carlostm2.rpgmod.item.Equipment.setOf(stack);
			if (set != null) {
				int n = player == null ? 0 : com.carlostm2.rpgmod.item.Equipment.pieces(player, set);
				lines.add(at++, Component.literal("Panoplie du " + set.displayName + " (" + n + "/4)").withStyle(s -> s.withColor(set.color)));
				lines.add(at++, Component.literal("  2 pièces : +" + set.bonus2Value + " " + set.bonus2Stat.displayName)
						.withStyle(n >= 2 ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY));
				lines.add(at++, Component.literal("  4 pièces : " + set.bonus4).withStyle(n >= 4 ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY));
			}
			if (com.carlostm2.rpgmod.item.Equipment.jewelType(stack) != null) {
				lines.add(at, Component.literal("Clic droit pour l'équiper (menu K > Équipement pour le retirer)").withStyle(ChatFormatting.DARK_AQUA));
			}
		});
	}
}
