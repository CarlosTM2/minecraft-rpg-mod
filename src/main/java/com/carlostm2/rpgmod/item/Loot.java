package com.carlostm2.rpgmod.item;

import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.rpg.RpgClass;
import com.carlostm2.rpgmod.rpg.Stat;
import com.carlostm2.rpgmod.rpg.Stats;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Butin des monstres : armes de classe avec rareté et bonus de stats. */
public final class Loot {
	private Loot() {
	}

	public static void onKill(ServerPlayer killer, LivingEntity victim, int mobLevel) {
		RandomSource r = killer.getRandom();
		Economy.dropOnKill(killer, victim, mobLevel);
		Materials.onKill(killer, victim, mobLevel);
		// Clés des donjons indépendants de ce niveau (rare).
		for (com.carlostm2.rpgmod.dungeon.Dungeon d : com.carlostm2.rpgmod.dungeon.Dungeons.all()) {
			if (d.story() || mobLevel < d.level() - 5 || mobLevel > d.level() + 12) continue;
			if (killer.getRandom().nextFloat() < 0.005f) {
				drop(killer, victim, com.carlostm2.rpgmod.dungeon.Dungeons.keyStack(d.id()), ItemRarity.EPIQUE);
				com.carlostm2.rpgmod.net.Ui.say(killer, Component.literal("Un monstre a lâché une clé : " + d.name() + " !").withStyle(ChatFormatting.LIGHT_PURPLE));
			}
		}
		// Très rarement, un sifflet de monture.
		if (r.nextFloat() < 0.0006f) {
			ItemStack w = com.carlostm2.rpgmod.mount.Mounts.randomWhistle(mobLevel, r);
			if (!w.isEmpty()) drop(killer, victim, w, ItemRarity.EPIQUE);
		}
		double luck = Stats.total(killer, Stat.CHANCE) + (killer.hasEffect(net.minecraft.world.effect.MobEffects.LUCK) ? 30 : 0)
				+ com.carlostm2.rpgmod.event.WorldEvents.luckBonus()
				+ (com.carlostm2.rpgmod.tower.Abysses.in(killer.level()) ? 30 : 0)
				+ com.carlostm2.rpgmod.rpg.ElementStats.gear(killer, ItemProfiles.PROSPECTION);
		ItemStack bag = LootBags.rollMobDrop(mobLevel, luck, r);
		if (!bag.isEmpty()) drop(killer, victim, bag, ((LootBags.BagItem) bag.getItem()).tier.rarity);
		// Trophée de famille (comme les objets propres à chaque monstre de Wynncraft).
		String fam = Materials.family(victim.getType());
		if (fam != null) {
			FreeGear.Unique t = FreeGear.byId("trophee_" + fam);
			if (t != null && mobLevel >= t.level() - 10 && r.nextDouble() < 0.0025 * (1 + luck / 100)) {
				drop(killer, victim, FreeGear.unique(t), t.rarity());
				return;
			}
		}
		// Arme unique hors panoplie : très rare, proche du niveau du monstre.
		if (r.nextDouble() < 0.0012 * (1 + luck / 100)) {
			ItemStack uw = UniqueWeapons.random(mobLevel, r);
			if (!uw.isEmpty()) {
				drop(killer, victim, uw, ItemRarity.LEGENDAIRE);
				return;
			}
		}
		ItemStack card = com.carlostm2.rpgmod.card.Cards.rollDrop(victim.getType(), victim instanceof com.carlostm2.rpgmod.mob.Bosses.Boss, luck, r);
		if (!card.isEmpty()) drop(killer, victim, card, ItemRarity.RARE);
		if (r.nextDouble() < 0.0025 * (1 + luck / 150)) drop(killer, victim, com.carlostm2.rpgmod.card.Cards.pack(false), ItemRarity.RARE);
		else if (mobLevel >= 23 && r.nextDouble() < 0.0003 * (1 + luck / 150)) drop(killer, victim, com.carlostm2.rpgmod.card.Cards.pack(true), ItemRarity.EPIQUE);
		double chance = (0.06 + 0.001 * mobLevel + 0.0005 * luck) * com.carlostm2.rpgmod.card.Cards.lootMultiplier(killer, victim.getType());
		if (r.nextDouble() >= chance) return;

		// Objet unique (rare) : bonus fixes, toutes classes.
		if (r.nextFloat() < 0.08f) {
			ItemStack u = FreeGear.randomUnique(mobLevel, r);
			if (!u.isEmpty()) {
				RpgItemData ud = u.get(RpgItems.DATA);
				drop(killer, victim, u, ud == null ? ItemRarity.EPIQUE : ud.rarityEnum());
				return;
			}
		}
		ItemRarity rarity = rollRarity(r, mobLevel, luck);
		// Niveau de l'objet ≈ niveau du monstre (de -2 à +1).
		int level = Math.max(1, Math.min(com.carlostm2.rpgmod.rpg.Progression.MAX_LEVEL, mobLevel + r.nextInt(4) - 2));
		float kind = r.nextFloat();
		if (kind < 0.30f) {
			// Pièce d'armure de panoplie.
			if (r.nextFloat() < 0.5f) {
				// Armure libre, pour toutes les classes.
				drop(killer, victim, FreeGear.armor(r.nextInt(4), level, rarity, r), rarity);
				return;
			}
			ArmorSet set = randomSet(level, r, s -> !s.armorPieces().isEmpty());
			List<Integer> pieces = set.armorPieces();
			drop(killer, victim, Equipment.createArmor(set, pieces.get(r.nextInt(pieces.size())), level, rarity, r), rarity);
			return;
		}
		if (kind < 0.45f) {
			// Bijou.
			java.util.List<net.minecraft.world.item.Item> jewels = Equipment.allJewels();
			if (r.nextFloat() < 0.3f) drop(killer, victim, Equipment.createSetJewel(randomSet(level, r, s -> s.jewelCount() > 0), r.nextInt(4), level, rarity, r), rarity);
			else drop(killer, victim, Equipment.createJewel(jewels.get(r.nextInt(jewels.size())), level, rarity, r), rarity);
			return;
		}
		RpgClass own = RpgAttachments.get(killer).clazz().orElse(null);
		List<WeaponKind> pool = new ArrayList<>();
		for (WeaponKind k : WeaponKind.values()) {
			if (own != null && r.nextFloat() < 0.6f) {
				if (k.clazz == own) pool.add(k);
			} else {
				pool.add(k);
			}
		}
		if (pool.isEmpty()) for (WeaponKind k : WeaponKind.values()) pool.add(k);
		WeaponKind weapon = pool.get(r.nextInt(pool.size()));
		ItemStack stack = RpgItems.create(weapon, level, rarity, r);
		if (weapon.modItem && r.nextFloat() < 0.2f) Equipment.makeSetPiece(stack, randomSet(level, r, ArmorSet::hasWeapon), weapon.displayName);
		drop(killer, victim, stack, rarity);
	}

	private static void drop(ServerPlayer killer, LivingEntity victim, ItemStack stack, ItemRarity rarity) {
		ItemEntity drop = new ItemEntity(victim.level(), victim.getX(), victim.getY() + 0.5, victim.getZ(), stack);
		drop.setDefaultPickUpDelay();
		victim.level().addFreshEntity(drop);

		if (rarity.ordinal() >= ItemRarity.EPIQUE.ordinal()) {
			com.carlostm2.rpgmod.net.Ui.say(killer, Component.literal("Butin " + rarity.displayName.toLowerCase() + " : ")
					.withStyle(ChatFormatting.GRAY)
					.append(stack.getHoverName()));
		}
	}

	/** Tirage de la rareté : les monstres de haut niveau et la Chance améliorent un peu les chances. */
	public static ArmorSet randomSet(int level, RandomSource r) {
		return randomSet(level, r, s -> true);
	}

	public static ArmorSet randomSet(int level, RandomSource r, java.util.function.Predicate<ArmorSet> filter) {
		List<ArmorSet> sets = new ArrayList<>();
		// Panoplies de la tranche de niveau du monstre (au plus 20 niveaux en dessous), sinon les plus proches.
		for (ArmorSet s : ArmorSet.values()) if (s.minLevel <= level && s.minLevel >= level - 20 && filter.test(s)) sets.add(s);
		if (sets.isEmpty()) for (ArmorSet s : ArmorSet.values()) if (s.minLevel <= level && filter.test(s)) sets.add(s);
		if (sets.isEmpty()) sets.add(ArmorSet.VAGABOND);
		return sets.get(r.nextInt(sets.size()));
	}

	public static ItemRarity rollRarity(RandomSource r, int mobLevel, double luck) {
		double boost = 1 + mobLevel / 100.0 + luck / 200.0;
		double total = 0;
		double[] w = new double[ItemRarity.values().length];
		for (ItemRarity ra : ItemRarity.values()) {
			double weight = ra.weight;
			// Le niveau et la Chance aident jusqu'à Épique ; Légendaire et Mythique restent très rares partout.
			if (ra.ordinal() > 0) weight *= Math.pow(boost, Math.min(ra.ordinal(), 2));
			w[ra.ordinal()] = weight;
			total += weight;
		}
		double roll = r.nextDouble() * total;
		for (ItemRarity ra : ItemRarity.values()) {
			roll -= w[ra.ordinal()];
			if (roll < 0) return ra;
		}
		return ItemRarity.COMMUN;
	}
}
