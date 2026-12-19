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
				() -> com.carlostm2.rpgmod.mob.Monsters.ROI_DU_CREPUSCULE),
		COURONNE_FLETRIE("couronne_fletrie", "Couronne flétrie", 100, 0.25f, "Tes coups infligent Flétrissement pendant 3 s.",
				() -> net.minecraft.world.entity.EntityTypes.WITHER),
		BRAISE_ETERNELLE("braise_eternelle", "Braise éternelle", 120, 0.12f, "Tu ne crains plus le feu ni la lave, et tes coups enflamment.",
				() -> com.carlostm2.rpgmod.mob.Monsters.SOUVERAIN_DES_BRAISES),
		ECAILLE_DU_DRAGON("ecaille_du_dragon", "Écaille du Dragon", 160, 0.5f, "Tu subis 15 % de dégâts en moins.",
				() -> net.minecraft.world.entity.EntityTypes.ENDER_DRAGON),
		OEIL_DE_L_ARCHONTE("oeil_de_l_archonte", "Œil de l'Archonte", 175, 0.10f, "+20 % de dégâts contre les boss.",
				() -> com.carlostm2.rpgmod.mob.Monsters.ARCHONTE_DU_VIDE),
		COEUR_DU_COLOSSE("coeur_du_colosse", "Cœur du Colosse", 60, 0.08f, "Tu subis 10 % de dégâts en moins.",
				() -> com.carlostm2.rpgmod.mob.Monsters.COLOSSE_DE_LA_FORET),
		CROC_DU_YETI("croc_du_yeti", "Croc du Yéti", 80, 0.08f, "Tes coups ralentissent la cible pendant 2 s.",
				() -> com.carlostm2.rpgmod.mob.Monsters.YETI_ALPHA),
		AMULETTE_DES_DUNES("amulette_des_dunes", "Amulette des dunes", 70, 0.08f, "Chaque coup te donne Vitesse I pendant 3 s.",
				() -> com.carlostm2.rpgmod.mob.Monsters.GARDIEN_DES_SABLES),
		DENT_DE_GOULE("dent_de_goule", "Dent de goule", 18, 0.10f, "Chaque coup te soigne d'1 PV.",
				() -> com.carlostm2.rpgmod.mob.Monsters.ROI_DES_GOULES),
		PLUME_DES_CIEUX("plume_des_cieux", "Plume des cieux", 82, 0.10f, "Tu subis moitié moins de dégâts de chute.",
				() -> com.carlostm2.rpgmod.mob.Monsters.SEIGNEUR_DES_TEMPETES),
		ESSENCE_PRIMORDIALE("essence_primordiale", "Essence primordiale", 150, 0.08f, "Tes sorts infligent 12 % de dégâts en plus (Avatar élémentaire).", () -> null),
		LARME_DU_ROI_DES_OMBRES("larme_du_roi_des_ombres", "Larme du Roi des Ombres", 185, 0.08f, "Tes coups aveuglent la cible 1 s (Roi des Ombres).", () -> null),
		COEUR_DE_L_ENGLOUTISSEUR("coeur_de_l_engloutisseur", "Cœur de l'Engloutisseur", 200, 0.08f,
				"Tu subis 12 % de dégâts en moins, et chaque coup te soigne de 2 PV (Engloutisseur).", () -> null);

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
				case COURONNE_FLETRIE -> {
					m.put("FORCE", s);
					m.put(com.carlostm2.rpgmod.rpg.ElementStats.resKey(com.carlostm2.rpgmod.rpg.Element.OMBRE), 10);
				}
				case BRAISE_ETERNELLE -> {
					m.put("FORCE", s);
					m.put(com.carlostm2.rpgmod.rpg.ElementStats.dmgKey(com.carlostm2.rpgmod.rpg.Element.FEU), 15);
				}
				case ECAILLE_DU_DRAGON -> {
					m.put("VITALITE", s + 10);
					m.put(ItemProfiles.RENVOI, 8);
				}
				case OEIL_DE_L_ARCHONTE -> {
					m.put("INTELLIGENCE", s);
					m.put("AGILITE", s / 2);
					m.put(ItemProfiles.CRITIQUE, 6);
				}
				case COEUR_DU_COLOSSE -> {
					m.put("VITALITE", s + 8);
					m.put(ItemProfiles.RENVOI, 5);
				}
				case CROC_DU_YETI -> {
					m.put("FORCE", s);
					m.put(com.carlostm2.rpgmod.rpg.ElementStats.dmgKey(com.carlostm2.rpgmod.rpg.Element.EAU), 12);
				}
				case AMULETTE_DES_DUNES -> {
					m.put("AGILITE", s);
					m.put(ItemProfiles.PROSPECTION, 20);
				}
				case DENT_DE_GOULE -> {
					m.put("VITALITE", s);
					m.put("FORCE", s / 2);
				}
				case PLUME_DES_CIEUX -> {
					m.put("AGILITE", s);
					m.put(com.carlostm2.rpgmod.rpg.ElementStats.dmgKey(com.carlostm2.rpgmod.rpg.Element.FOUDRE), 15);
				}
				case ESSENCE_PRIMORDIALE -> {
					m.put("INTELLIGENCE", s);
					m.put("SAGESSE", s / 2);
				}
				case LARME_DU_ROI_DES_OMBRES -> {
					m.put("CHANCE", s);
					m.put(com.carlostm2.rpgmod.rpg.ElementStats.dmgKey(com.carlostm2.rpgmod.rpg.Element.OMBRE), 20);
				}
				case COEUR_DE_L_ENGLOUTISSEUR -> {
					m.put("VITALITE", s + 10);
					m.put("FORCE", s);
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
		// Le Wither et le Dragon de l'End (boss vanilla) : relique au sol à leur mort.
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.register((e, src) -> {
			if (e.getType() != net.minecraft.world.entity.EntityTypes.WITHER && e.getType() != net.minecraft.world.entity.EntityTypes.ENDER_DRAGON) return;
			maybeDrop(e.getType(), e.getRandom(), st -> {
				var it = new net.minecraft.world.entity.item.ItemEntity(e.level(), e.getX(), e.getY() + 1, e.getZ(), st);
				it.setGlowingTag(true);
				e.level().addFreshEntity(it);
			});
		});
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
			if ((boss != null && rel.boss.get() == boss) || (rel == Relic.COEUR_DU_CREPUSCULE && boss == com.carlostm2.rpgmod.mob.Monsters.DAME_DE_LA_NUIT))
				if (r.nextFloat() < rel.chance) drop.accept(create(rel));
	}
}
