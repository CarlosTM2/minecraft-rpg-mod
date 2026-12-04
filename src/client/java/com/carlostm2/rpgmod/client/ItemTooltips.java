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

	/** Vitesse d'attaque (coups par seconde) en libellé façon Wynncraft. */
	static String speedLabel(double perSecond) {
		if (perSecond >= 2.2) return "Attaque très rapide";
		if (perSecond >= 1.8) return "Attaque rapide";
		if (perSecond >= 1.4) return "Attaque normale";
		if (perSecond >= 1.0) return "Attaque lente";
		return "Attaque très lente";
	}

	/** Qualité du tirage d'un bonus (0 % = minimum possible, 100 % = maximum). */
	static int rollPercent(int value, RpgItemData data) {
		float base = (1 + data.level() / 4f) * data.rarityEnum().power;
		float min = Math.max(1, Math.round(base * 0.7f)), max = Math.max(1, Math.round(base * 1.3f));
		if (max <= min) return 100;
		return Math.max(0, Math.min(100, Math.round((value - min) * 100f / (max - min))));
	}

	public static void init() {
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
			com.carlostm2.rpgmod.item.Material mat = com.carlostm2.rpgmod.item.Materials.of(stack);
			if (mat != null) {
				if (!lines.isEmpty()) lines.set(0, Component.literal(mat.displayName).withStyle(st -> st.withColor(mat.rarity.color)));
				int i = Math.min(1, lines.size());
				lines.add(i++, Component.literal("Matériau " + mat.rarity.displayName.toLowerCase() + " · palier niv. " + mat.level)
						.withStyle(st -> st.withColor(mat.rarity.color)));
				lines.add(i++, Component.literal("Source : " + mat.source).withStyle(ChatFormatting.GRAY));
				java.util.Set<String> uses = new java.util.LinkedHashSet<>();
				for (com.carlostm2.rpgmod.prof.Profession pr : com.carlostm2.rpgmod.prof.Profession.values()) {
					for (com.carlostm2.rpgmod.prof.Recipe r : com.carlostm2.rpgmod.prof.Recipes.of(pr)) {
						for (com.carlostm2.rpgmod.prof.Recipe.Ingredient in : r.ingredients()) if (in.item() == stack.getItem()) uses.add(pr.displayName);
					}
				}
				if (!uses.isEmpty()) lines.add(i, Component.literal("Sert aux métiers : " + String.join(", ", uses)).withStyle(ChatFormatting.DARK_AQUA));
				return;
			}
			var card = com.carlostm2.rpgmod.card.Cards.byId(stack.getOrDefault(com.carlostm2.rpgmod.card.Cards.CARD, ""));
			if (card != null) {
				int i = Math.min(1, lines.size());
				var mc = net.minecraft.client.Minecraft.getInstance();
				int have = mc.player == null ? 0 : com.carlostm2.rpgmod.card.Cards.data(mc.player).count(card.id());
				int tier = com.carlostm2.rpgmod.card.Cards.tier(have);
				lines.add(i++, Component.literal("Carte " + card.rarity().displayName.toLowerCase()).withStyle(st -> st.withColor(card.rarity().color)));
				lines.add(i++, Component.literal("Dans ta collection : " + have + " · " + com.carlostm2.rpgmod.card.Cards.tierName(tier))
						.withStyle(st -> st.withColor(com.carlostm2.rpgmod.card.Cards.tierColor(tier) & 0xFFFFFF)));
				lines.add(i++, Component.literal("Bronze 1 · Argent " + com.carlostm2.rpgmod.card.Cards.ARGENT + " · Or " + com.carlostm2.rpgmod.card.Cards.OR
						+ " : plus de dégâts et de butin contre ce monstre").withStyle(ChatFormatting.GRAY));
				lines.add(i, Component.literal("Clic droit : ajouter à ta collection (accroupi : toute la pile)").withStyle(ChatFormatting.YELLOW));
				return;
			}
			if (stack.getItem() instanceof com.carlostm2.rpgmod.card.CardItem.PackItem pk) {
				int i = Math.min(1, lines.size());
				lines.add(i++, Component.literal(pk.shiny ? "5 cartes, dont beaucoup de rares" : "3 cartes de monstres").withStyle(ChatFormatting.GRAY));
				lines.add(i, Component.literal("Clic droit pour l'ouvrir").withStyle(ChatFormatting.YELLOW));
				return;
			}
			if (stack.getItem() instanceof com.carlostm2.rpgmod.item.LootBags.BagItem bag) {
				int i = Math.min(1, lines.size());
				lines.add(i++, Component.literal(bag.tier.text).withStyle(ChatFormatting.GRAY));
				lines.add(i++, Component.literal("Le contenu s'adapte à ton niveau.").withStyle(ChatFormatting.DARK_GRAY));
				lines.add(i, Component.literal("Clic droit pour l'ouvrir").withStyle(ChatFormatting.YELLOW));
				return;
			}
			if (stack.getItem() instanceof com.carlostm2.rpgmod.item.MealItem meal) {
				int i = Math.min(1, lines.size());
				lines.add(i++, Component.literal(meal.effectText).withStyle(ChatFormatting.GREEN));
				lines.add(i++, Component.literal("Un seul repas à la fois : le dernier remplace le précédent.").withStyle(ChatFormatting.GRAY));
				lines.add(i, Component.literal("Clic droit pour le manger · Cuisinier").withStyle(ChatFormatting.DARK_GRAY));
				return;
			}
			if (stack.getItem() instanceof com.carlostm2.rpgmod.mount.MountWhistleItem w) {
				var k = w.kind;
				int i = Math.min(1, lines.size());
				lines.add(i++, Component.literal("Monture : " + k.displayName).withStyle(st -> st.withColor(k.rarity.color)));
				lines.add(i++, Component.literal("Vitesse " + Math.round(k.speed / 0.1125 * 100) + " % · Saut " + String.format("%.1f", k.jump)
						+ " · " + (int) k.health + " PV").withStyle(ChatFormatting.GRAY));
				lines.add(i++, Component.literal("Niveau " + k.level + " requis").withStyle(ChatFormatting.GOLD));
				lines.add(i++, Component.literal(k.text).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
				lines.add(i, Component.literal("Clic droit : appeler / renvoyer la monture").withStyle(ChatFormatting.DARK_GRAY));
				return;
			}
			if (stack.getItem() instanceof com.carlostm2.rpgmod.item.RpgPotionItem pot) {
				int i = Math.min(1, lines.size());
				lines.add(i++, Component.literal(pot.effectText).withStyle(ChatFormatting.GREEN));
				lines.add(i, Component.literal("Clic droit pour la boire · Alchimiste").withStyle(ChatFormatting.DARK_GRAY));
				return;
			}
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
				if (kind.damage > 0 && data != null) {
					double dmg = 1 + (kind.damage + data.level() * 0.12) * data.rarityEnum().power;
					lines.add(at++, Component.literal(String.format("Dégâts : %.1f – %.1f", dmg * 0.85, dmg * 1.15)).withStyle(ChatFormatting.RED)
							.append(Component.literal("  ·  " + speedLabel(4 + kind.speed)).withStyle(ChatFormatting.GRAY)));
				}
			}
			if (data != null) {
				for (Map.Entry<Stat, Integer> e : data.ordered().entrySet()) {
					int pct = rollPercent(e.getValue(), data);
					ChatFormatting q = pct >= 95 ? ChatFormatting.AQUA : pct >= 70 ? ChatFormatting.GREEN : pct >= 30 ? ChatFormatting.YELLOW : ChatFormatting.RED;
					lines.add(at++, Component.literal("+" + e.getValue() + " " + e.getKey().displayName).withStyle(ChatFormatting.BLUE)
							.append(Component.literal(" [" + pct + "%]").withStyle(q)));
				}
				for (com.carlostm2.rpgmod.rpg.Element el : com.carlostm2.rpgmod.rpg.Element.values()) {
					int dmg = data.affixes().getOrDefault(com.carlostm2.rpgmod.rpg.ElementStats.dmgKey(el), 0);
					int res = data.affixes().getOrDefault(com.carlostm2.rpgmod.rpg.ElementStats.resKey(el), 0);
					if (dmg != 0) lines.add(at++, Component.literal("✦ " + el.displayName + " : " + (dmg > 0 ? "+" : "") + dmg + " % de dégâts").withStyle(st -> st.withColor(el.color)));
					if (res != 0) lines.add(at++, Component.literal("✚ " + el.displayName + " : " + (res > 0 ? "+" : "") + res + " % de résistance").withStyle(st -> st.withColor(el.color)));
				}
				if (kind != null && player != null && !Gear.usable(player, stack) && !data.affixes().isEmpty()) {
					lines.add(at++, Component.literal("Bonus inactifs (classe ou niveau)").withStyle(ChatFormatting.DARK_RED));
				}
			}
			com.carlostm2.rpgmod.item.ArmorSet set = com.carlostm2.rpgmod.item.Equipment.setOf(stack);
			if (set != null) {
				int n = player == null ? 0 : com.carlostm2.rpgmod.item.Equipment.pieces(player, set);
				lines.add(at++, Component.literal("Panoplie " + set.of() + " (" + n + "/" + set.size() + ")").withStyle(st -> st.withColor(set.color)));
				for (Object[] t : set.tiers()) {
					int need = (int) t[0];
					lines.add(at++, Component.literal("  " + need + " pièces : " + t[1])
							.withStyle(n >= need ? (need == set.size() && set.hasComplete() ? ChatFormatting.GOLD : ChatFormatting.GREEN) : ChatFormatting.DARK_GRAY));
				}
				lines.add(at++, Component.literal("  Pièces : " + set.composition()).withStyle(ChatFormatting.DARK_GRAY));
			}
			int price = com.carlostm2.rpgmod.item.Economy.value(stack);
			if (price > 0) {
				lines.add(at++, Component.literal("Valeur : " + com.carlostm2.rpgmod.item.Economy.format(price) + " (/rpg vendre)").withStyle(ChatFormatting.GOLD));
			}
			if (com.carlostm2.rpgmod.item.Equipment.jewelType(stack) != null) {
				lines.add(at, Component.literal("Clic droit pour l'équiper (menu K > Équipement pour le retirer)").withStyle(ChatFormatting.DARK_AQUA));
			}
		});
	}
}
