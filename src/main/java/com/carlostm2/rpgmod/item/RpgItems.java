package com.carlostm2.rpgmod.item;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.rpg.RpgClass;
import com.carlostm2.rpgmod.rpg.Stat;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.util.RandomSource;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/** Armes du mod, composant de rareté et onglet du mode créatif. */
public final class RpgItems {
	public static final DataComponentType<RpgItemData> DATA = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
			RpgMod.id("rpg_item"),
			DataComponentType.<RpgItemData>builder().persistent(RpgItemData.CODEC).networkSynchronized(RpgItemData.STREAM_CODEC).build());

	private static final Map<WeaponKind, Item> ITEMS = new EnumMap<>(WeaponKind.class);
	private static final Map<WeaponKind, Map<WeaponTier, Item>> TIERED = new EnumMap<>(WeaponKind.class);
	private static final Map<Item, WeaponKind> KINDS = new HashMap<>();
	private static final Identifier REACH_ID = RpgMod.id("weapon_reach");

	private RpgItems() {
	}

	public static void init() {
		for (WeaponKind k : WeaponKind.values()) {
			Item item;
			if (k.modItem) {
				Map<WeaponTier, Item> tiers = new EnumMap<>(WeaponTier.class);
				item = null;
				for (WeaponTier t : WeaponTier.values()) {
					ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, RpgMod.id(k.id + t.suffix));
					Item.Properties props = new Item.Properties().setId(key).stacksTo(1).durability(600 + 400 * t.ordinal())
							.attributes(attributes(k, t.minLevel, ItemRarity.COMMUN));
					Item it = k == WeaponKind.PISTOLET ? new PistolItem(props.useCooldown(0.6f)) : new Item(props);
					Registry.register(BuiltInRegistries.ITEM, key, it);
					tiers.put(t, it);
					KINDS.put(it, k);
					if (t == WeaponTier.FER) item = it;
				}
				TIERED.put(k, tiers);
			} else {
				item = switch (k) {
					case ARC -> Items.BOW;
					case ARBALETE -> Items.CROSSBOW;
					default -> Items.SHIELD;
				};
			}
			ITEMS.put(k, item);
			KINDS.put(item, k);
		}

		tab("armes", "RPG — Armes", () -> new ItemStack(item(WeaponKind.EPEE)), out -> {
			for (WeaponKind k : WeaponKind.values()) {
				if (!k.modItem) continue;
				for (WeaponTier t : WeaponTier.values()) out.accept(create(k, t.minLevel, ItemRarity.COMMUN, null));
			}
		});
		tab("armures", "RPG — Panoplies", () -> new ItemStack(Equipment.armor(ArmorSet.CHEVALIER, 1)), out -> {
			for (ArmorSet set : ArmorSet.values()) {
				for (int i : set.armorPieces()) out.accept(Equipment.createArmor(set, i, Math.max(1, set.minLevel), ItemRarity.COMMUN, null));
				java.util.List<Jewel.Type> types = set.jewelTypes();
				for (int i = 0; i < types.size(); i++) {
					if (i > 0 && types.get(i) == types.get(i - 1)) continue;
					out.accept(Equipment.createSetJewel(set, i, Math.max(1, set.minLevel), ItemRarity.COMMUN, null));
				}
				if (set.hasWeapon()) out.accept(Equipment.makeSetPiece(create(WeaponKind.EPEE, Math.max(1, set.minLevel), ItemRarity.COMMUN, null), set, WeaponKind.EPEE.displayName));
			}
		});
		tab("libre", "RPG — Équipement libre", () -> new ItemStack(net.minecraft.world.item.Items.IRON_CHESTPLATE), out -> {
			for (int m = 0; m < FreeGear.materialCount(); m++) {
				for (int i = 0; i < 4; i++) out.accept(FreeGear.armor(i, FreeGear.materialLevel(m), ItemRarity.COMMUN, null));
			}
			for (FreeGear.Unique u : FreeGear.uniques()) out.accept(FreeGear.unique(u));
		});
		tab("bijoux", "RPG — Bijoux", () -> new ItemStack(Equipment.allJewels().get(0)), out -> {
			for (Item j : Equipment.allJewels()) out.accept(Equipment.createJewel(j, 1, ItemRarity.COMMUN, null));
		});
		tab("materiaux", "RPG — Matériaux", () -> new ItemStack(Materials.item(Material.CRISTAL_ELEMENTAIRE)), out -> {
			for (Item m : Materials.all()) out.accept(new ItemStack(m));
		});
		tab("potions", "RPG — Consommables, sceaux et clés", () -> new ItemStack(com.carlostm2.rpgmod.prof.Recipes.POTIONS.isEmpty()
				? net.minecraft.world.item.Items.POTION : com.carlostm2.rpgmod.prof.Recipes.POTIONS.get(0)), out -> {
			for (Item m : com.carlostm2.rpgmod.prof.Recipes.POTIONS) out.accept(new ItemStack(m));
			for (Item m : com.carlostm2.rpgmod.prof.Recipes.MEALS) out.accept(new ItemStack(m));
			for (Item m : com.carlostm2.rpgmod.world.RpgBlocks.BLOCK_ITEMS) out.accept(new ItemStack(m));
			for (Item m : LootBags.items()) out.accept(new ItemStack(m));
			out.accept(new ItemStack(com.carlostm2.rpgmod.world.Archipel.BOUSSOLE));
			out.accept(new ItemStack(com.carlostm2.rpgmod.world.PlanElementaire.ORBE));
			out.accept(new ItemStack(com.carlostm2.rpgmod.world.RoyaumeOmbres.CLE));
			out.accept(new ItemStack(com.carlostm2.rpgmod.world.AbyssesProfondes.CLE));
			for (Item c : Curios.ALL) out.accept(new ItemStack(c));
			for (var rel : Relics.Relic.values()) out.accept(Relics.create(rel));
			out.accept(com.carlostm2.rpgmod.card.Cards.pack(false));
			out.accept(com.carlostm2.rpgmod.card.Cards.pack(true));
			for (var c : com.carlostm2.rpgmod.card.Cards.all()) out.accept(com.carlostm2.rpgmod.card.Cards.cardStack(c));
			for (com.carlostm2.rpgmod.mount.Mounts.Kind k : com.carlostm2.rpgmod.mount.Mounts.Kind.values()) out.accept(com.carlostm2.rpgmod.mount.Mounts.whistle(k));
			out.accept(new ItemStack(Economy.CUIVRE));
			out.accept(new ItemStack(Economy.ARGENT));
			out.accept(new ItemStack(Economy.OR));
			out.accept(new ItemStack(Economy.PIERRE_ELEMENT));
			out.accept(new ItemStack(Economy.SCEAU_RENAISSANCE));
			for (Item s : com.carlostm2.rpgmod.mob.Monsters.SCEAUX) out.accept(new ItemStack(s));
			for (Item k : com.carlostm2.rpgmod.dungeon.Dungeons.keys()) out.accept(new ItemStack(k));
			for (Item k : com.carlostm2.rpgmod.raid.Raids.keys()) out.accept(new ItemStack(k));
			out.accept(new ItemStack(com.carlostm2.rpgmod.tower.Towers.SCEAU_DE_LA_TOUR));
		});
	}

	private static void tab(String id, String title, java.util.function.Supplier<ItemStack> icon,
							java.util.function.Consumer<net.minecraft.world.item.CreativeModeTab.Output> items) {
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, RpgMod.id(id), FabricCreativeModeTab.builder()
				.title(Component.literal(title))
				.icon(icon)
				.displayItems((params, out) -> items.accept(out))
				.build());
	}

	public static Item item(WeaponKind k) {
		return ITEMS.get(k);
	}

	/** Type d'arme d'un objet (les épées, haches, tridents et masses vanilla comptent aussi). */
	public static WeaponKind kindOf(ItemStack stack) {
		if (stack == null || stack.isEmpty()) return null;
		WeaponKind k = KINDS.get(stack.getItem());
		if (k != null) return k;
		if (stack.is(ItemTags.SWORDS)) return WeaponKind.EPEE;
		if (stack.is(ItemTags.AXES)) return WeaponKind.HACHE;
		if (stack.is(Items.MACE)) return WeaponKind.MASSE;
		if (stack.is(Items.TRIDENT)) return WeaponKind.LANCE;
		return null;
	}

	/** Attributs d'une arme selon son niveau et sa rareté. */
	public static ItemAttributeModifiers attributes(WeaponKind k, int level, ItemRarity rarity) {
		ItemAttributeModifiers.Builder b = ItemAttributeModifiers.builder();
		if (k.damage > 0) {
			double dmg = (k.damage + level * 0.12) * rarity.power;
			b.add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, dmg, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
			b.add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, k.speed, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
		}
		if (k.reach > 0) {
			b.add(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(REACH_ID, k.reach, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
		}
		return b.build();
	}

	/** Crée une arme avec rareté, niveau et bonus de stats tirés au hasard. */
	public static ItemStack create(WeaponKind k, int level, ItemRarity rarity, RandomSource random) {
		WeaponTier tier = WeaponTier.forLevel(level);
		Item it = k.modItem && TIERED.containsKey(k) ? TIERED.get(k).get(tier) : item(k);
		ItemStack stack = new ItemStack(it);
		Map<String, Integer> affixes = rollAffixes(level, rarity, random, null, Math.max(0, rarity.affixes - 1));
		ItemProfiles.rollWeapon(affixes, k, level, rarity, random);
		if (k.damage > 0 || k == WeaponKind.ARC || k == WeaponKind.ARBALETE) com.carlostm2.rpgmod.rpg.ElementStats.roll(affixes, level, rarity, random, 0.45f, 0f);
		stack.set(DATA, new RpgItemData(rarity.name(), level, affixes));
		if (k.damage > 0) stack.set(DataComponents.ATTRIBUTE_MODIFIERS, attributes(k, level, rarity));
		stack.set(DataComponents.CUSTOM_NAME, Component.literal(k.displayName + (k.modItem ? tier.nameSuffix : ""))
				.withStyle(s -> s.withColor(rarity.color).withItalic(false)));
		if (rarity.ordinal() >= ItemRarity.LEGENDAIRE.ordinal()) stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		stack.set(DataComponents.TOOLTIP_STYLE, rarity.tooltipStyle());
		return stack;
	}

	/** Tire les bonus de stats d'un objet selon sa rareté (1 par niveau de rareté au-dessus de Commun). */
	public static Map<String, Integer> rollAffixes(int level, ItemRarity rarity, RandomSource random, Stat forced) {
		return rollAffixes(level, rarity, random, forced, rarity.affixes);
	}

	/** {@code count} lignes aléatoires (les armures de panoplie en ont une de moins : leurs lignes fixes la remplacent). */
	public static Map<String, Integer> rollAffixes(int level, ItemRarity rarity, RandomSource random, Stat forced, int count) {
		Map<String, Integer> affixes = new HashMap<>();
		if (random == null || count <= 0) return affixes;
		Stat[] stats = Stat.values();
		for (int i = 0; i < count; i++) {
			Stat s = forced != null && i == 0 ? forced : stats[random.nextInt(stats.length)];
			int value = Math.max(1, Math.round((1 + level / 4f) * rarity.power * (0.7f + random.nextFloat() * 0.6f)));
			affixes.merge(s.name(), value, Integer::sum);
		}
		return affixes;
	}

	/** Armes de départ données au choix de la classe. */
	public static ItemStack[] starter(RpgClass c) {
		return switch (c) {
			case GUERRIER -> new ItemStack[]{create(WeaponKind.EPEE, 1, ItemRarity.COMMUN, null)};
			case GARDIEN -> new ItemStack[]{create(WeaponKind.MASSE, 1, ItemRarity.COMMUN, null), create(WeaponKind.BOUCLIER, 1, ItemRarity.COMMUN, null)};
			case VOLEUR -> new ItemStack[]{create(WeaponKind.DAGUES, 1, ItemRarity.COMMUN, null)};
			case MOINE -> new ItemStack[]{create(WeaponKind.GANTELETS, 1, ItemRarity.COMMUN, null)};
			case CHASSEUR -> new ItemStack[]{create(WeaponKind.ARC, 1, ItemRarity.COMMUN, null)};
			case MAGE -> new ItemStack[]{create(WeaponKind.BATON_MAGE, 1, ItemRarity.COMMUN, null)};
			case LANCIER -> new ItemStack[]{create(WeaponKind.LANCE, 1, ItemRarity.COMMUN, null)};
			case FAUCHEUR -> new ItemStack[]{create(WeaponKind.FAUX, 1, ItemRarity.COMMUN, null)};
			case INVOCATEUR -> new ItemStack[]{create(WeaponKind.ORBE, 1, ItemRarity.COMMUN, null)};
			case MECANICIEN -> new ItemStack[]{create(WeaponKind.PISTOLET, 1, ItemRarity.COMMUN, null), create(WeaponKind.CLE_MARTEAU, 1, ItemRarity.COMMUN, null)};
			case SANS_CLASSE -> new ItemStack[]{create(WeaponKind.EPEE, 1, ItemRarity.COMMUN, null), create(WeaponKind.BATON_MAGE, 1, ItemRarity.COMMUN, null)};
		};
	}
}
