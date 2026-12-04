package com.carlostm2.rpgmod.item;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Sacs de butin : on les trouve sur les monstres, dans les donjons, les raids et sur les boss. Le contenu
 * s'adapte au niveau de celui qui l'ouvre ; plus le sac est rare, plus il contient d'objets et de bons tirages.
 */
public final class LootBags {
	public enum Tier {
		BOURSE("bourse_du_voyageur", "Bourse du voyageur", ItemRarity.COMMUN, 2, 0, "Un peu d'argent, des matériaux, parfois un objet."),
		SAC("sac_de_l_aventurier", "Sac de l'aventurier", ItemRarity.RARE, 3, 40, "Matériaux, potions et au moins de bonnes chances d'équipement."),
		COFFRET("coffret_du_champion", "Coffret du champion", ItemRarity.EPIQUE, 4, 90, "Un équipement Rare ou mieux garanti."),
		RELIQUAIRE("reliquaire_ancien", "Reliquaire ancien", ItemRarity.LEGENDAIRE, 5, 160, "Un équipement Épique ou mieux garanti. Peut contenir un objet unique ou une monture.");

		public final String id;
		public final String displayName;
		public final ItemRarity rarity;
		public final int rolls;
		/** Bonus de Chance appliqué aux tirages de rareté. */
		public final int luck;
		public final String text;

		Tier(String id, String displayName, ItemRarity rarity, int rolls, int luck, String text) {
			this.id = id;
			this.displayName = displayName;
			this.rarity = rarity;
			this.rolls = rolls;
			this.luck = luck;
			this.text = text;
		}
	}

	private static final Map<Tier, Item> ITEMS = new EnumMap<>(Tier.class);

	private LootBags() {
	}

	public static void init() {
		for (Tier t : Tier.values()) {
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, RpgMod.id(t.id));
			ITEMS.put(t, Registry.register(BuiltInRegistries.ITEM, key, new BagItem(new Item.Properties().setId(key).stacksTo(16)
					.component(DataComponents.TOOLTIP_STYLE, t.rarity.tooltipStyle()), t)));
		}
	}

	public static ItemStack stack(Tier t) {
		return new ItemStack(ITEMS.get(t));
	}

	public static List<Item> items() {
		return List.copyOf(ITEMS.values());
	}

	/** Sac lâché par un monstre (rare, et de plus en plus rare selon la qualité du sac). */
	public static ItemStack rollMobDrop(int mobLevel, double luck, RandomSource r) {
		double m = 1 + luck / 150;
		if (mobLevel >= 47 && r.nextDouble() < 0.0001 * m) return stack(Tier.RELIQUAIRE);
		if (mobLevel >= 23 && r.nextDouble() < 0.0008 * m) return stack(Tier.COFFRET);
		if (mobLevel >= 8 && r.nextDouble() < 0.004 * m) return stack(Tier.SAC);
		if (r.nextDouble() < 0.015 * m) return stack(Tier.BOURSE);
		return ItemStack.EMPTY;
	}

	/** Donne un sac en récompense (inventaire, sinon au sol). */
	public static void give(ServerPlayer p, Tier t) {
		ItemStack s = stack(t);
		p.sendSystemMessage(Component.literal("Récompense : ").withStyle(ChatFormatting.GRAY).append(s.getHoverName()));
		if (!p.getInventory().add(s) && !s.isEmpty()) p.spawnAtLocation(p.level(), s);
	}

	/** Contenu d'un sac pour ce joueur. */
	public static List<ItemStack> open(ServerPlayer p, Tier t, RandomSource r) {
		int lvl = Math.max(1, RpgAttachments.get(p).level());
		List<ItemStack> out = new ArrayList<>();
		int copper = (int) ((20 + lvl * lvl * 0.8) * (1 + t.ordinal()) * (0.6 + r.nextFloat() * 0.8));
		com.carlostm2.rpgmod.item.Economy.give(p, copper);
		// Garantie de qualité pour les gros sacs.
		if (t == Tier.COFFRET) out.add(gear(p, lvl, ItemRarity.RARE, t, r));
		if (t == Tier.RELIQUAIRE) {
			ItemStack u = r.nextFloat() < 0.35f ? FreeGear.randomUniqueAtLeast(lvl, ItemRarity.RARE, r) : ItemStack.EMPTY;
			out.add(u.isEmpty() ? gear(p, lvl, ItemRarity.EPIQUE, t, r) : u);
			if (r.nextFloat() < 0.08f) {
				ItemStack w = com.carlostm2.rpgmod.mount.Mounts.randomWhistle(lvl, r);
				if (!w.isEmpty()) out.add(w);
			}
		}
		for (int i = 0; i < t.rolls; i++) {
			float f = r.nextFloat();
			double gearChance = 0.15 + 0.1 * t.ordinal();
			if (f < gearChance) out.add(gear(p, lvl, ItemRarity.COMMUN, t, r));
			else if (f < gearChance + 0.15) {
				var pool = r.nextBoolean() ? com.carlostm2.rpgmod.prof.Recipes.POTIONS : com.carlostm2.rpgmod.prof.Recipes.MEALS;
				if (!pool.isEmpty()) out.add(new ItemStack(pool.get(r.nextInt(Math.min(pool.size(), 2 + lvl / 12))), 1 + r.nextInt(2)));
			} else out.add(material(lvl, t, r));
		}
		out.removeIf(ItemStack::isEmpty);
		return out;
	}

	private static ItemStack material(int lvl, Tier t, RandomSource r) {
		List<Material> ok = new ArrayList<>();
		for (Material m : Material.values()) {
			if (m.level > lvl + 5 || m.level < lvl - 30) continue;
			if (m.rarity.ordinal() > t.rarity.ordinal() || m.rarity.ordinal() >= ItemRarity.MYTHIQUE.ordinal()) continue;
			// Les matériaux de la rareté du sac restent moins fréquents que les plus communs.
			int w = m.rarity.ordinal() == t.rarity.ordinal() && t != Tier.BOURSE ? 1 : 3;
			for (int k = 0; k < w; k++) ok.add(m);
		}
		if (ok.isEmpty()) ok.add(Material.FRAGMENT_D_AME);
		Material m = ok.get(r.nextInt(ok.size()));
		int n = m.rarity == ItemRarity.COMMUN ? 2 + r.nextInt(4) : 1 + r.nextInt(2);
		return new ItemStack(Materials.item(m), n);
	}

	private static ItemStack gear(ServerPlayer p, int lvl, ItemRarity min, Tier t, RandomSource r) {
		ItemRarity ra = Loot.rollRarity(r, lvl, t.luck);
		if (ra.ordinal() < min.ordinal()) ra = min;
		int level = Math.max(1, Math.min(100, lvl + r.nextInt(5) - 2));
		float f = r.nextFloat();
		if (f < 0.35f) return RpgItems.create(com.carlostm2.rpgmod.prof.Recipes.classWeapon(p), level, ra, r);
		if (f < 0.7f) {
			if (r.nextBoolean()) return FreeGear.armor(r.nextInt(4), level, ra, r);
			ArmorSet set = Loot.randomSet(level, r, s -> !s.armorPieces().isEmpty());
			List<Integer> pcs = set.armorPieces();
			return Equipment.createArmor(set, pcs.get(r.nextInt(pcs.size())), level, ra, r);
		}
		List<Item> jewels = Equipment.allJewels();
		return Equipment.createJewel(jewels.get(r.nextInt(jewels.size())), level, ra, r);
	}

	public static class BagItem extends Item {
		public final Tier tier;

		public BagItem(Properties properties, Tier tier) {
			super(properties);
			this.tier = tier;
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			ItemStack bag = player.getItemInHand(hand);
			if (level instanceof ServerLevel sl && player instanceof ServerPlayer p) {
				List<ItemStack> loot = open(p, tier, p.getRandom());
				MutableComponent msg = Component.literal(tier.displayName + " ouvert : ").withStyle(st -> st.withColor(tier.rarity.color));
				for (int i = 0; i < loot.size(); i++) {
					ItemStack s = loot.get(i);
					if (i > 0) msg.append(Component.literal(", ").withStyle(ChatFormatting.GRAY));
					msg.append(s.getCount() > 1 ? Component.literal(s.getCount() + "× ").append(s.getHoverName()) : s.getHoverName());
					if (!p.getInventory().add(s) && !s.isEmpty()) p.spawnAtLocation(sl, s);
				}
				p.sendSystemMessage(msg);
				sl.sendParticles(tier.ordinal() >= 2 ? ParticleTypes.TOTEM_OF_UNDYING : ParticleTypes.HAPPY_VILLAGER,
						p.getX(), p.getY() + 1.2, p.getZ(), 15 + tier.ordinal() * 10, 0.4, 0.5, 0.4, 0.2);
				sl.playSound(null, p.blockPosition(), SoundEvents.BUNDLE_DROP_CONTENTS, SoundSource.PLAYERS, 1f, 1f);
				if (tier.ordinal() >= 2) sl.playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6f, 1.4f);
				com.carlostm2.rpgmod.title.Titles.count(p, "sacs", 1);
				if (!p.isCreative()) bag.shrink(1);
			}
			return InteractionResult.SUCCESS;
		}
	}
}
