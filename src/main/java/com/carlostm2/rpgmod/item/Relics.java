package com.carlostm2.rpgmod.item;

import com.carlostm2.rpgmod.RpgMod;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Reliques : trophées ultimes des grands boss, portés dans un emplacement à part (le cinquième, sous les bijoux).
 * Chacune a des lignes fixes et un pouvoir unique. Une seule relique à la fois.
 */
public final class Relics {
	private Relics() {
	}

	public enum Relic {
		LARME_DU_NEANT("larme_du_neant", "Larme du Néant", 98, 0.04f, "Critique +10 %. Tes coups critiques infligent 25 % de plus.",
				() -> com.carlostm2.rpgmod.mob.Monsters.HERAUT_DU_NEANT),
		SABLIER_FIGE("sablier_fige", "Sablier figé", 110, 0.15f, "Tous tes sorts se rechargent 12 % plus vite.",
				() -> com.carlostm2.rpgmod.mob.Monsters.GARDIEN_DU_TEMPS),
		PRISME_DES_SEPT("prisme_des_sept", "Prisme des Sept", 150, 0.08f, "Tes sorts infligent 15 % de dégâts en plus.",
				() -> com.carlostm2.rpgmod.mob.Monsters.AVATAR_DES_ELEMENTS),
		BOUSSOLE_DU_VIDE("boussole_du_vide", "Boussole du Vide", 160, 0.15f, "Prospection +40. Tu ne subis plus de dégâts de chute.",
				() -> com.carlostm2.rpgmod.mob.Monsters.GARDIEN_DE_L_ESPACE),
		COEUR_DU_CREPUSCULE("coeur_du_crepuscule", "Cœur du Crépuscule", 190, 0.06f, "Sous 30 % de PV, tu récupères 30 % de tes PV (une fois toutes les 2 min).",
				() -> com.carlostm2.rpgmod.mob.Monsters.ROI_DU_CREPUSCULE);

		public final String id, name, power;
		public final int level;
		public final float chance;
		final Supplier<EntityType<?>> boss;

		Relic(String id, String name, int level, float chance, String power, Supplier<EntityType<?>> boss) {
			this.id = id;
			this.name = name;
			this.level = level;
			this.chance = chance;
			this.power = power;
			this.boss = boss;
		}

		/** Lignes fixes de la relique. */
		Map<String, Integer> lines() {
			Map<String, Integer> m = new LinkedHashMap<>();
			int s = 10 + level / 3;
			switch (this) {
				case LARME_DU_NEANT -> {
					m.put("CHANCE", s);
					m.put(ItemProfiles.CRITIQUE, 10);
				}
				case SABLIER_FIGE -> {
					m.put("SAGESSE", s);
					m.put("AGILITE", s / 2);
				}
				case PRISME_DES_SEPT -> {
					m.put("INTELLIGENCE", s);
					for (var e : com.carlostm2.rpgmod.rpg.Element.values()) m.put(com.carlostm2.rpgmod.rpg.ElementStats.dmgKey(e), 8);
				}
				case BOUSSOLE_DU_VIDE -> {
					m.put("AGILITE", s);
					m.put(ItemProfiles.PROSPECTION, 40);
				}
				case COEUR_DU_CREPUSCULE -> {
					m.put("VITALITE", s + 10);
					m.put("FORCE", s / 2);
					m.put(ItemProfiles.RENVOI, 6);
				}
			}
			return m;
		}
	}

	private static final Map<Relic, Item> ITEMS = new EnumMap<>(Relic.class);
	private static final Map<Item, Relic> BY_ITEM = new HashMap<>();

	public static void init() {
		for (Relic r : Relic.values()) {
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, RpgMod.id("relique_" + r.id));
			Item item = Registry.register(BuiltInRegistries.ITEM, key, new JewelItem(new Item.Properties().setId(key).stacksTo(1)));
			ITEMS.put(r, item);
			BY_ITEM.put(item, r);
			Equipment.registerJewelType(item, Jewel.Type.RELIQUE);
		}
	}

	public static Relic of(ItemStack st) {
		return st.isEmpty() ? null : BY_ITEM.get(st.getItem());
	}

	public static ItemStack create(Relic r) {
		ItemStack st = new ItemStack(ITEMS.get(r));
		st.set(RpgItems.DATA, new RpgItemData(ItemRarity.MYTHIQUE.name(), r.level, new HashMap<>(r.lines())));
		st.set(DataComponents.CUSTOM_NAME, Component.literal("Relique : " + r.name).withStyle(s -> s.withColor(0xFFB347).withItalic(false)));
		st.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		st.set(DataComponents.TOOLTIP_STYLE, ItemRarity.MYTHIQUE.tooltipStyle());
		return st;
	}

	/** Le joueur porte-t-il cette relique (et a-t-il son niveau) ? */
	public static boolean has(Player p, Relic r) {
		ItemStack st = Equipment.jewels(p).get(Jewel.RELIC_SLOT);
		if (of(st) != r) return false;
		RpgItemData d = st.get(RpgItems.DATA);
		return d == null || d.level() <= com.carlostm2.rpgmod.rpg.RpgAttachments.get(p).level();
	}

	/** Butin de boss : chance de relique. */
	public static void maybeDrop(EntityType<?> boss, RandomSource r, java.util.function.Consumer<ItemStack> drop) {
		for (Relic rel : Relic.values())
			if (rel.boss.get() == boss || (rel == Relic.COEUR_DU_CREPUSCULE && boss == com.carlostm2.rpgmod.mob.Monsters.DAME_DE_LA_NUIT))
				if (r.nextFloat() < rel.chance) drop.accept(create(rel));
	}
}
