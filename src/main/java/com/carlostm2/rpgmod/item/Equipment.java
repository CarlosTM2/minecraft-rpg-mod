package com.carlostm2.rpgmod.item;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.rpg.Stat;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Armures de panoplie et bijoux, avec les emplacements de bijoux du joueur. */
public final class Equipment {
	public static final ArmorType[] PIECES = {ArmorType.HELMET, ArmorType.CHESTPLATE, ArmorType.LEGGINGS, ArmorType.BOOTS};
	public static final String[] PIECE_IDS = {"casque", "plastron", "jambieres", "bottes"};
	public static final String[] PIECE_NAMES = {"Casque", "Plastron", "Jambières", "Bottes"};

	private static final Map<Item, ArmorSet> SET_OF = new HashMap<>();
	private static final Map<ArmorSet, Item[]> SET_ITEMS = new EnumMap<>(ArmorSet.class);
	private static final Map<Item, Jewel.Type> JEWEL_TYPE = new HashMap<>();
	private static final Map<Item, Jewel.Gem> JEWEL_GEM = new HashMap<>();
	private static final List<Item> JEWELS = new ArrayList<>();

	/** Bijoux portés (4 emplacements), sauvegardés avec le joueur et synchronisés avec son client. */
	public static final AttachmentType<JewelSlots> JEWEL_SLOTS = AttachmentRegistry.create(RpgMod.id("jewels"), b -> b
			.persistent(JewelSlots.CODEC)
			.initializer(() -> JewelSlots.EMPTY)
			.copyOnDeath()
			.syncWith(JewelSlots.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

	private Equipment() {
	}

	public static void init() {
		for (ArmorSet set : ArmorSet.values()) {
			ResourceKey<EquipmentAsset> asset = ResourceKey.create(EquipmentAssets.ROOT_ID, RpgMod.id(set.id));
			Map<ArmorType, Integer> def = new EnumMap<>(ArmorType.class);
			for (int i = 0; i < 4; i++) def.put(PIECES[i], set.defense[i]);
			def.put(ArmorType.BODY, set.defense[1]);
			ArmorMaterial material = new ArmorMaterial(20 + set.defense[1] * 2, def, 12, SoundEvents.ARMOR_EQUIP_IRON,
					set == ArmorSet.CHEVALIER ? 1f : 0f, 0f, ItemTags.REPAIRS_IRON_ARMOR, asset);
			Item[] items = new Item[4];
			for (int i = 0; i < 4; i++) {
				ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, RpgMod.id(PIECE_IDS[i] + "_" + set.id));
				Item item = new Item(new Item.Properties().setId(key).humanoidArmor(material, PIECES[i]));
				Registry.register(BuiltInRegistries.ITEM, key, item);
				items[i] = item;
				SET_OF.put(item, set);
			}
			SET_ITEMS.put(set, items);
		}
		for (Jewel.Type t : Jewel.Type.values()) {
			if (t == Jewel.Type.RELIQUE) continue;
			for (Jewel.Gem g : Jewel.Gem.values()) {
				ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, RpgMod.id(t.id + "_" + g.id));
				Item item = new JewelItem(new Item.Properties().setId(key).stacksTo(1));
				Registry.register(BuiltInRegistries.ITEM, key, item);
				JEWEL_TYPE.put(item, t);
				JEWEL_GEM.put(item, g);
				JEWELS.add(item);
			}
		}
	}

	/** Panoplie d'un objet : armure de panoplie, ou bijou / arme marqués d'une panoplie. */
	public static ArmorSet setOf(ItemStack stack) {
		if (stack.isEmpty()) return null;
		ArmorSet s = SET_OF.get(stack.getItem());
		if (s != null) return s;
		RpgItemData d = stack.get(RpgItems.DATA);
		return d == null || d.set().isEmpty() ? null : ArmorSet.byId(d.set());
	}

	/** Transforme un bijou ou une arme en pièce de panoplie (nom et marque). */
	public static ItemStack makeSetPiece(ItemStack stack, ArmorSet set, String baseName) {
		RpgItemData d = stack.get(RpgItems.DATA);
		if (d == null) return stack;
		stack.set(RpgItems.DATA, d.withSet(set.id));
		ItemRarity r = d.rarityEnum();
		stack.set(DataComponents.CUSTOM_NAME, Component.literal(baseName + " " + set.of()).withStyle(st -> st.withColor(r.color).withItalic(false)));
		return stack;
	}

	/** Bijou de panoplie. */
	public static ItemStack createSetJewel(ArmorSet set, int typeIndex, int level, ItemRarity rarity, net.minecraft.util.RandomSource random) {
		List<Item> all = allJewels();
		List<Item> ofType = new ArrayList<>();
		List<Jewel.Type> types = set.jewelTypes();
		Jewel.Type wanted = types.isEmpty() ? Jewel.Type.ANNEAU : types.get(Math.floorMod(typeIndex, types.size()));
		for (Item j : all) if (JEWEL_TYPE.get(j) == wanted) ofType.add(j);
		Item pick = ofType.isEmpty() ? all.get(0) : ofType.get(random == null ? 0 : random.nextInt(ofType.size()));
		ItemStack js = makeSetPiece(createJewel(pick, level, rarity, random), set, wanted.displayName);
		if (ItemProfiles.classOf(set) != null) {
			RpgItemData d = js.get(RpgItems.DATA);
			if (d != null) {
				java.util.Map<String, Integer> aff = new java.util.HashMap<>(d.affixes());
				ItemProfiles.classSpellLine(aff, set, 4 + Math.floorMod(typeIndex, 4), rarity);
				js.set(RpgItems.DATA, new RpgItemData(d.rarity(), d.level(), aff, d.set()));
			}
		}
		return js;
	}

	public static Jewel.Type jewelType(ItemStack stack) {
		return stack.isEmpty() ? null : JEWEL_TYPE.get(stack.getItem());
	}

	public static Jewel.Gem jewelGem(ItemStack stack) {
		return stack.isEmpty() ? null : JEWEL_GEM.get(stack.getItem());
	}

	public static Item armor(ArmorSet set, int piece) {
		return SET_ITEMS.get(set)[piece];
	}

	/** Enregistre un objet porté dans un emplacement de bijou (reliques). */
	static void registerJewelType(Item item, Jewel.Type t) {
		JEWEL_TYPE.put(item, t);
	}

	public static List<Item> allJewels() {
		return JEWELS;
	}

	public static JewelSlots jewels(Player p) {
		return ((AttachmentTarget) p).getAttachedOrCreate(JEWEL_SLOTS);
	}

	public static void setJewels(Player p, JewelSlots j) {
		((AttachmentTarget) p).setAttached(JEWEL_SLOTS, j);
	}

	/** Crée une pièce d'armure de panoplie avec rareté, niveau et bonus. */
	public static ItemStack createArmor(ArmorSet set, int piece, int level, ItemRarity rarity, RandomSource random) {
		ItemStack stack = new ItemStack(armor(set, piece));
		// Lignes fixes de la panoplie (jets à la Dofus), puis lignes exotiques aléatoires selon la rareté.
		Map<String, Integer> armorAffixes = RpgItems.rollAffixes(level, rarity, random, null, Math.max(0, rarity.affixes - 2));
		ItemProfiles.roll(armorAffixes, set, piece, level, rarity, random);
		ItemProfiles.maybeSpellLine(armorAffixes, level, rarity, random);
		ItemProfiles.classSpellLine(armorAffixes, set, piece, rarity);
		com.carlostm2.rpgmod.rpg.ElementStats.roll(armorAffixes, level, rarity, random, 0.12f, 0.35f);
		stack.set(RpgItems.DATA, new RpgItemData(rarity.name(), level, armorAffixes));
		// Comme sur Wynncraft, chaque pièce d'armure donne des PV.
		net.minecraft.world.item.component.ItemAttributeModifiers mods = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS,
				net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY);
		stack.set(DataComponents.ATTRIBUTE_MODIFIERS, mods.withModifierAdded(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH,
				new net.minecraft.world.entity.ai.attributes.AttributeModifier(com.carlostm2.rpgmod.RpgMod.id("armure_pv_" + piece),
						armorHealth(level, rarity), net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE),
				net.minecraft.world.entity.EquipmentSlotGroup.bySlot(ARMOR_SLOTS[piece])));
		stack.set(DataComponents.CUSTOM_NAME, Component.literal(PIECE_NAMES[piece] + " " + set.of())
				.withStyle(s -> s.withColor(rarity.color).withItalic(false)));
		if (rarity.ordinal() >= ItemRarity.LEGENDAIRE.ordinal()) stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		stack.set(DataComponents.TOOLTIP_STYLE, rarity.tooltipStyle());
		return stack;
	}

	/** PV donnés par une pièce d'armure. */
	public static int armorHealth(int level, ItemRarity rarity) {
		return Math.max(1, Math.round((1 + level / 12f) * rarity.power));
	}

	/** Crée un bijou : sa pierre donne toujours un bonus dans sa stat, plus les bonus de rareté. */
	public static ItemStack createJewel(Item jewel, int level, ItemRarity rarity, RandomSource random) {
		ItemStack stack = new ItemStack(jewel);
		Jewel.Gem gem = JEWEL_GEM.get(jewel);
		Jewel.Type type = JEWEL_TYPE.get(jewel);
		Map<String, Integer> affixes = RpgItems.rollAffixes(level, rarity, random, null, Math.max(0, rarity.affixes - 1));
		int main = Math.max(1, Math.round((2 + level / 3f) * rarity.power));
		affixes.merge(gem.stat.name(), main, Integer::sum);
		// ligne secondaire fixe de la gemme (à la Dofus : chaque bijou a son identité)
		String sec = ItemProfiles.gemLine(gem);
		int[] rg = ItemProfiles.range(sec, 0.5, 1, level, rarity);
		affixes.merge(sec, random == null ? rg[1] : rg[0] + random.nextInt(rg[1] - rg[0] + 1), Integer::sum);
		ItemProfiles.maybeSpellLine(affixes, level, rarity, random);
		com.carlostm2.rpgmod.rpg.ElementStats.roll(affixes, level, rarity, random, 0.35f, 0.3f);
		stack.set(RpgItems.DATA, new RpgItemData(rarity.name(), level, affixes));
		stack.set(DataComponents.CUSTOM_NAME, Component.literal(type.displayName + " " + gem.suffix)
				.withStyle(s -> s.withColor(rarity.color).withItalic(false)));
		if (rarity.ordinal() >= ItemRarity.LEGENDAIRE.ordinal()) stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		stack.set(DataComponents.TOOLTIP_STYLE, rarity.tooltipStyle());
		return stack;
	}

	/** Bonus de stat des bijoux et des panoplies (bonus à 2 pièces). */
	public static int bonus(Player p, Stat s) {
		int total = 0;
		for (ItemStack st : jewels(p).slots()) total += affix(p, st, s);
		for (net.minecraft.world.entity.EquipmentSlot slot : ARMOR_SLOTS) total += affix(p, p.getItemBySlot(slot), s);
		for (ArmorSet set : ArmorSet.values()) {
			if (set.bonus2Stat != s) continue;
			int n = pieces(p, set);
			if (n >= 2) total += set.bonus2Value;
			if (n >= 6 && set.size() >= 6) total += set.bonus2Value;
		}
		return total;
	}

	private static int affix(Player p, ItemStack st, Stat s) {
		if (st.isEmpty()) return 0;
		RpgItemData data = st.get(RpgItems.DATA);
		if (data == null) return 0;
		if (data.level() > com.carlostm2.rpgmod.rpg.RpgAttachments.get(p).level()) return 0;
		return data.affix(s);
	}

	public static final net.minecraft.world.entity.EquipmentSlot[] ARMOR_SLOTS = {
			net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
			net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET};

	/** Pièces portées : 4 armures, 4 emplacements de bijoux et l'arme en main. */
	public static int pieces(Player p, ArmorSet set) {
		int n = 0;
		for (int i = 0; i < 4; i++) if (set.hasArmor(i) && setOf(p.getItemBySlot(ARMOR_SLOTS[i])) == set) n++;
		int jewels = 0;
		for (ItemStack j : jewels(p).slots()) if (setOf(j) == set) jewels++;
		n += Math.min(jewels, set.jewelCount());
		if (set.hasWeapon() && setOf(p.getMainHandItem()) == set) n++;
		return n;
	}

	/** Somme des effets génériques des panoplies actives (petites panoplies). */
	public static int setEffect(Player p, ArmorSet.Effect effect) {
		int total = 0;
		for (ArmorSet s : ArmorSet.values())
			if (s.effect == effect && pieces(p, s) >= s.effectAt() && ItemProfiles.setAppliesTo(p, s)) total += s.effectValue;
		return total;
	}

	/** Panoplie complète (9 pièces) portée, s'il y en a une. */
	public static ArmorSet completeSet(Player p) {
		for (ArmorSet s : ArmorSet.values()) if (s.hasComplete() && pieces(p, s) >= s.size()) return s;
		return null;
	}

	public static boolean fullSet(Player p, ArmorSet set) {
		return pieces(p, set) >= set.effectAt() && ItemProfiles.setAppliesTo(p, set);
	}
}
