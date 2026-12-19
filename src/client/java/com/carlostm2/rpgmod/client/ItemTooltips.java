package com.carlostm2.rpgmod.client;

import com.carlostm2.rpgmod.item.Gear;
import com.carlostm2.rpgmod.item.ItemRarity;
import com.carlostm2.rpgmod.item.RpgItemData;
import com.carlostm2.rpgmod.item.RpgItems;
import com.carlostm2.rpgmod.item.WeaponKind;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.rpg.Stat;
import net.minecraft.world.item.ItemStack;
import java.util.List;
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
			var tool = com.carlostm2.rpgmod.prof.Tools.of(stack);
			if (tool != null) {
				lines.add(Math.min(1, lines.size()), Component.literal("Outil de " + tool.prof().displayName.toLowerCase() + " — niveau " + tool.tier().level)
						.withStyle(net.minecraft.ChatFormatting.GOLD));
				lines.add(Math.min(2, lines.size()), Component.literal(tool.prof().crafting
						? "Dans l'inventaire : XP +" + tool.tier().bonus / 2 + " %, chef-d'œuvre +" + String.format("%.1f", tool.tier().bonus * 0.08) + " %"
						: "En main : +" + tool.tier().bonus + " % de matériaux de métier").withStyle(net.minecraft.ChatFormatting.GRAY));
			}
			if (stack.getItem() instanceof com.carlostm2.rpgmod.dungeon.DungeonKeyItem key) {
				var dom = com.carlostm2.rpgmod.dungeon.Dungeons.dominant(key.dungeon);
				if (dom != null) {
					lines.add(Math.min(1, lines.size()), Component.literal("◆ Élément dominant : " + dom.displayName + " (craint " + dom.counter().displayName + ")")
							.withStyle(st -> st.withColor(dom.color)));
				}
			}
			var pet = com.carlostm2.rpgmod.item.Pets.of(stack);
			if (pet != null) {
				if (!lines.isEmpty()) lines.set(0, Component.literal("Œuf de familier : " + pet.name).withStyle(st -> st.withColor(pet.rarity.color)));
				int i = Math.min(1, lines.size());
				lines.add(i++, Component.literal("Familier " + pet.rarity.displayName.toLowerCase()).withStyle(st -> st.withColor(pet.rarity.color)));
				int plv = com.carlostm2.rpgmod.item.Pets.level(stack), pxp = com.carlostm2.rpgmod.item.Pets.xp(stack);
				String prog = plv >= com.carlostm2.rpgmod.item.Pets.MAX_LEVEL ? "max"
						: (pxp - com.carlostm2.rpgmod.item.Pets.xpFor(plv)) + "/" + (com.carlostm2.rpgmod.item.Pets.xpFor(plv + 1) - com.carlostm2.rpgmod.item.Pets.xpFor(plv)) + " XP";
				lines.add(i++, Component.literal("Niveau " + plv + "/" + com.carlostm2.rpgmod.item.Pets.MAX_LEVEL + " · " + prog).withStyle(ChatFormatting.AQUA));
				lines.add(i++, Component.literal("Bonus : " + com.carlostm2.rpgmod.item.Pets.bonusText(pet, plv)).withStyle(ChatFormatting.GREEN));
				lines.add(i++, Component.literal("Capacité : " + pet.ability).withStyle(ChatFormatting.GOLD));
				lines.add(i++, Component.literal("Gagne de l'XP quand tu tues des monstres (boss : ×20).").withStyle(ChatFormatting.DARK_GRAY));
				lines.add(i, Component.literal(com.carlostm2.rpgmod.item.Pets.active(stack) ? "✦ Actif — clic droit pour le renvoyer" : "Clic droit pour l'appeler (un seul à la fois)")
						.withStyle(ChatFormatting.GRAY));
				return;
			}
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
			// Les lignes vanilla « Aux pieds : +4 Armure… » doublent les nôtres : on les retire.
			lines.removeIf(c -> c.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
					&& (t.getKey().startsWith("item.modifiers.") || t.getKey().startsWith("attribute.modifier.")));
			for (int k = lines.size() - 1; k >= 1; k--) if (lines.get(k).getString().isEmpty()) lines.remove(k);
			int at = Math.min(1, lines.size());
			var player = Minecraft.getInstance().player;
			// Deux pages : l'essentiel, et les détails en maintenant Maj.
			boolean details = Minecraft.getInstance().hasShiftDown();
			if (data != null) {
				ItemRarity r = data.rarityEnum();
				boolean tooHigh = player != null && data.level() > RpgAttachments.get(player).level();
				lines.add(at++, Component.literal(r.displayName).withStyle(s -> s.withColor(r.color))
						.append(Component.literal(" · Niv. " + data.level() + (tooHigh ? " (trop haut)" : "")).withStyle(tooHigh ? ChatFormatting.RED : ChatFormatting.GRAY)));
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
				// Lignes naturelles (panoplie, arme, bijou) avec leur fourchette de jet, à la Dofus ; les autres sont exotiques.
				var nat = com.carlostm2.rpgmod.item.ItemProfiles.natural(stack);
				int piece = nat.isEmpty() ? -1 : 0;
				net.minecraft.network.chat.MutableComponent row = null;
				int inRow = 0;
				for (Map.Entry<Stat, Integer> e : data.ordered().entrySet()) {
					int[] rg = nat.get(e.getKey().name());
					if (rg != null) {
						// Deux caractéristiques par ligne ; en bleu clair si le jet est au maximum.
						var part = Component.literal("+" + e.getValue() + " " + e.getKey().displayName
								+ (details ? " (" + rg[0] + "–" + rg[1] + ")" : "")).withStyle(e.getValue() >= rg[1] ? ChatFormatting.AQUA : ChatFormatting.BLUE);
						if (row == null) {
							row = part;
							inRow = 1;
						} else {
							row.append(Component.literal("  ·  ").withStyle(ChatFormatting.DARK_GRAY)).append(part);
							inRow++;
						}
						if (inRow == 2) {
							lines.add(at++, row);
							row = null;
						}
						continue;
					}
					int pct = rollPercent(e.getValue(), data);
					ChatFormatting q = pct >= 95 ? ChatFormatting.AQUA : pct >= 70 ? ChatFormatting.GREEN : pct >= 30 ? ChatFormatting.YELLOW : ChatFormatting.RED;
					lines.add(at++, Component.literal((piece >= 0 ? "✧ +" : "+") + e.getValue() + " " + e.getKey().displayName).withStyle(piece >= 0 ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.BLUE)
							.append(Component.literal(" [" + pct + "%]").withStyle(q)));
				}
				if (row != null) lines.add(at++, row);
				for (String sk : new String[]{com.carlostm2.rpgmod.item.ItemProfiles.PUISSANCE, com.carlostm2.rpgmod.item.ItemProfiles.CRITIQUE,
						com.carlostm2.rpgmod.item.ItemProfiles.RENVOI, com.carlostm2.rpgmod.item.ItemProfiles.PROSPECTION}) {
					int v = data.affixes().getOrDefault(sk, 0);
					if (v == 0) continue;
					String lab = com.carlostm2.rpgmod.item.ItemProfiles.label(sk);
					lines.add(at++, Component.literal("+" + v + (lab.startsWith("%") ? " " : " ") + lab).withStyle(ChatFormatting.DARK_GREEN));
				}
				var csSet = com.carlostm2.rpgmod.item.Equipment.setOf(stack);
				var csClass = csSet == null ? null : com.carlostm2.rpgmod.item.ItemProfiles.classOf(csSet);
				if (csClass != null)
					lines.add(at++, Component.literal("⚜ Panoplie de classe : " + csClass.displayName + " (bonus réservé à cette classe)").withStyle(ChatFormatting.GOLD));
				var relic = com.carlostm2.rpgmod.item.Relics.of(stack);
				if (relic != null) {
					lines.add(at++, Component.literal("✹ Pouvoir : " + relic.power).withStyle(ChatFormatting.GOLD));
					lines.add(at++, Component.literal("Se porte dans l'emplacement Relique (clic droit).").withStyle(ChatFormatting.DARK_GRAY));
				}
				// lignes de sort (objets de classe à la Dofus)
				for (var e : data.affixes().entrySet()) {
					String sl = com.carlostm2.rpgmod.item.ItemProfiles.spellLine(e.getKey(), e.getValue());
					if (sl != null) lines.add(at++, Component.literal("✦ " + sl).withStyle(ChatFormatting.GOLD));
				}
				for (com.carlostm2.rpgmod.rpg.Element el : com.carlostm2.rpgmod.rpg.Element.values()) {
					int dmg = data.affixes().getOrDefault(com.carlostm2.rpgmod.rpg.ElementStats.dmgKey(el), 0);
					int res = data.affixes().getOrDefault(com.carlostm2.rpgmod.rpg.ElementStats.resKey(el), 0);
					int pts = data.affixes().getOrDefault(com.carlostm2.rpgmod.rpg.ElementStats.ptsKey(el), 0);
					if (dmg == 0 && res == 0 && pts == 0) continue;
					String txt = "✦ " + el.displayName + " :" + (pts != 0 ? " +" + pts + " pts" + (dmg != 0 || res != 0 ? " ·" : "") : "")
							+ (dmg != 0 ? " " + (dmg > 0 ? "+" : "") + dmg + " % dégâts" : "")
							+ (dmg != 0 && res != 0 ? " ·" : "") + (res != 0 ? " " + (res > 0 ? "+" : "") + res + " % rés." : "");
					lines.add(at++, Component.literal(txt).withStyle(res < 0 ? net.minecraft.network.chat.Style.EMPTY.withColor(ChatFormatting.RED) : net.minecraft.network.chat.Style.EMPTY.withColor(el.color)));
				}
				if (kind != null && player != null && !Gear.usable(player, stack) && !data.affixes().isEmpty()) {
					lines.add(at++, Component.literal("Bonus inactifs (classe ou niveau)").withStyle(ChatFormatting.DARK_RED));
				}
			}
			com.carlostm2.rpgmod.item.ArmorSet set = com.carlostm2.rpgmod.item.Equipment.setOf(stack);
			if (set != null) {
				int n = player == null ? 0 : com.carlostm2.rpgmod.item.Equipment.pieces(player, set);
				lines.add(at++, Component.literal("Panoplie " + set.of() + " " + n + "/" + set.size()).withStyle(st -> st.withColor(set.color)));
				// Seulement le palier suivant (les autres sont dans le menu Personnage).
				for (Object[] t : set.tiers()) {
					int need = (int) t[0];
					if (!details && n >= need) continue;
					lines.add(at++, Component.literal("  " + need + " pièces : " + t[1]).withStyle(n >= need ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY));
					if (!details) break;
				}
				if (details) lines.add(at++, Component.literal("  Pièces : " + set.composition()).withStyle(ChatFormatting.DARK_GRAY));
			}
			if (data != null && player != null) at = compare(lines, at, stack, data, kind, player);
			int price = com.carlostm2.rpgmod.item.Economy.value(stack);
			if (price > 0 && details) {
				lines.add(at++, Component.literal("Vente : " + com.carlostm2.rpgmod.item.Economy.format(price)).withStyle(ChatFormatting.GOLD));
			}
			if (!details) lines.add(at++, Component.literal("Maj : détails").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
			if (com.carlostm2.rpgmod.item.Equipment.jewelType(stack) != null) {
				lines.add(at, Component.literal("Clic droit pour l'équiper (menu K > Équipement pour le retirer)").withStyle(ChatFormatting.DARK_AQUA));
			}
		});
	}

	/** Pièce équipée comparable (même emplacement), ou vide. */
	private static ItemStack equippedCounterpart(ItemStack stack, WeaponKind kind, net.minecraft.world.entity.player.Player p) {
		if (kind != null) {
			ItemStack main = p.getMainHandItem();
			return RpgItems.kindOf(main) != null ? main : ItemStack.EMPTY;
		}
		var eq = stack.get(net.minecraft.core.component.DataComponents.EQUIPPABLE);
		if (eq != null) return p.getItemBySlot(eq.slot());
		var jt = com.carlostm2.rpgmod.item.Equipment.jewelType(stack);
		if (jt != null) {
			for (ItemStack j : com.carlostm2.rpgmod.item.Equipment.jewels(p).slots()) if (!j.isEmpty() && com.carlostm2.rpgmod.item.Equipment.jewelType(j) == jt) return j;
		}
		return ItemStack.EMPTY;
	}

	/** Différences de caractéristiques avec la pièce portée au même emplacement. */
	private static int compare(List<Component> lines, int at, ItemStack stack, RpgItemData data, WeaponKind kind, net.minecraft.world.entity.player.Player p) {
		ItemStack other = equippedCounterpart(stack, kind, p);
		if (other == stack) return at;
		RpgItemData od = other.isEmpty() ? null : other.get(RpgItems.DATA);
		List<Component> diff = new java.util.ArrayList<>();
		if (kind != null && kind.damage > 0) {
			WeaponKind ok = RpgItems.kindOf(other);
			double mine = 1 + (kind.damage + data.level() * 0.12) * data.rarityEnum().power;
			double theirs = ok == null || od == null ? 0 : 1 + (ok.damage + od.level() * 0.12) * od.rarityEnum().power;
			double dd = mine - theirs;
			if (Math.abs(dd) >= 0.05) diff.add(Component.literal(String.format("%s%.1f dégâts", dd > 0 ? "+" : "", dd)).withStyle(dd > 0 ? ChatFormatting.GREEN : ChatFormatting.RED));
		}
		java.util.Map<String, Integer> keys = new java.util.LinkedHashMap<>();
		for (String k : data.affixes().keySet()) keys.put(k, 0);
		if (od != null) for (String k : od.affixes().keySet()) keys.put(k, 0);
		for (String k : keys.keySet()) {
			int dv = data.affixes().getOrDefault(k, 0) - (od == null ? 0 : od.affixes().getOrDefault(k, 0));
			if (dv == 0) continue;
			String label = label(k);
			if (label == null) continue;
			diff.add(Component.literal((dv > 0 ? "+" : "") + dv + " " + label).withStyle(dv > 0 ? ChatFormatting.GREEN : ChatFormatting.RED));
		}
		if (other.isEmpty()) return at; // rien d'équipé : les lignes du dessus suffisent
		var line = Component.literal("vs équipé : ").withStyle(ChatFormatting.DARK_GRAY);
		if (diff.isEmpty()) line.append(Component.literal("identique").withStyle(ChatFormatting.GRAY));
		for (int k = 0; k < Math.min(4, diff.size()); k++) {
			if (k > 0) line.append(Component.literal(", ").withStyle(ChatFormatting.DARK_GRAY));
			line.append(diff.get(k));
		}
		if (diff.size() > 4) line.append(Component.literal(" …").withStyle(ChatFormatting.DARK_GRAY));
		lines.add(at++, line);
		return at;
	}

	private static String label(String key) {
		for (Stat s : Stat.values()) if (key.equals(s.name())) return s.displayName;
		if (com.carlostm2.rpgmod.item.ItemProfiles.label(key) != null) return com.carlostm2.rpgmod.item.ItemProfiles.label(key);
		for (com.carlostm2.rpgmod.rpg.Element el : com.carlostm2.rpgmod.rpg.Element.values()) {
			if (key.equals(com.carlostm2.rpgmod.rpg.ElementStats.dmgKey(el))) return "% dégâts " + el.displayName;
			if (key.equals(com.carlostm2.rpgmod.rpg.ElementStats.ptsKey(el))) return " points " + el.displayName;
			if (key.equals(com.carlostm2.rpgmod.rpg.ElementStats.resKey(el))) return "% résistance " + el.displayName;
		}
		return null;
	}
}
