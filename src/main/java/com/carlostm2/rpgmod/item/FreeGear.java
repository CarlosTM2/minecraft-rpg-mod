package com.carlostm2.rpgmod.item;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.rpg.ElementStats;
import com.carlostm2.rpgmod.rpg.Element;
import com.carlostm2.rpgmod.rpg.Stat;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Équipement libre, utilisable par toutes les classes : armures hors panoplie (matériau selon le niveau) et
 * objets uniques nommés, à rareté et bonus fixes, de commun à mythique.
 */
public final class FreeGear {
	private FreeGear() {
	}

	/** Matériaux d'armure libre par niveau : {niveau minimum, nom, casque, plastron, jambières, bottes}. */
	private static final Object[][] MATERIALS = {
			{1, "en cuir", Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS},
			{12, "en cuivre", Items.COPPER_HELMET, Items.COPPER_CHESTPLATE, Items.COPPER_LEGGINGS, Items.COPPER_BOOTS},
			{25, "en mailles", Items.CHAINMAIL_HELMET, Items.CHAINMAIL_CHESTPLATE, Items.CHAINMAIL_LEGGINGS, Items.CHAINMAIL_BOOTS},
			{40, "en fer", Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS},
			{55, "dorée", Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS},
			{70, "en diamant", Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS},
			{85, "en netherite", Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS},
	};

	public static int materialCount() {
		return MATERIALS.length;
	}

	public static int materialLevel(int i) {
		return (int) MATERIALS[i][0];
	}

	private static Object[] materialFor(int level) {
		Object[] best = MATERIALS[0];
		for (Object[] m : MATERIALS) if (level >= (int) m[0]) best = m;
		return best;
	}

	/** Pièce d'armure libre : stats tirées au hasard, PV, parfois un élément. */
	public static ItemStack armor(int piece, int level, ItemRarity rarity, RandomSource random) {
		Object[] m = materialFor(level);
		ItemStack stack = new ItemStack((Item) m[2 + piece]);
		Map<String, Integer> affixes = RpgItems.rollAffixes(level, rarity, random, null);
		ElementStats.roll(affixes, level, rarity, random, 0.1f, 0.3f);
		stack.set(RpgItems.DATA, new RpgItemData(rarity.name(), level, affixes));
		addHealth(stack, piece, Equipment.armorHealth(level, rarity));
		String mat = (String) m[1];
		// Accord : « Casque doré », « Jambières dorées », « Bottes dorées ».
		if ("dorée".equals(mat)) mat = piece <= 1 ? "doré" : "dorées";
		String finalName = Equipment.PIECE_NAMES[piece] + " " + mat;
		stack.set(DataComponents.CUSTOM_NAME, Component.literal(finalName).withStyle(s -> s.withColor(rarity.color).withItalic(false)));
		if (rarity.ordinal() >= ItemRarity.LEGENDAIRE.ordinal()) stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		stack.set(DataComponents.TOOLTIP_STYLE, rarity.tooltipStyle());
		return stack;
	}

	private static void addHealth(ItemStack stack, int piece, int hp) {
		ItemAttributeModifiers mods = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
		stack.set(DataComponents.ATTRIBUTE_MODIFIERS, mods.withModifierAdded(Attributes.MAX_HEALTH,
				new AttributeModifier(RpgMod.id("libre_pv_" + piece), hp, AttributeModifier.Operation.ADD_VALUE),
				EquipmentSlotGroup.bySlot(Equipment.ARMOR_SLOTS[piece])));
	}

	// ------------------------------------------------------------------ objets uniques

	/** Objet unique : nom, base (pièce d'armure 0-3, ou bijou 4-6 : collier, anneau, bracelet), bonus fixes, histoire. */
	public record Unique(String id, String name, ItemRarity rarity, int level, int base, Map<String, Integer> bonus, String lore) {
	}

	private static final Map<String, Unique> UNIQUES = new LinkedHashMap<>();

	private static Map<String, Integer> b(Object... kv) {
		Map<String, Integer> m = new LinkedHashMap<>();
		for (int i = 0; i + 1 < kv.length; i += 2) {
			String k = kv[i] instanceof Stat s ? s.name() : kv[i] instanceof Element e ? ElementStats.dmgKey(e) : (String) kv[i];
			m.put(k, (Integer) kv[i + 1]);
		}
		return m;
	}

	private static String res(Element e) {
		return ElementStats.resKey(e);
	}

	private static void u(String id, String name, ItemRarity r, int level, int base, Map<String, Integer> bonus, String lore) {
		UNIQUES.put(id, new Unique(id, name, r, level, base, bonus, lore));
	}

	static {
		ItemRarity C = ItemRarity.COMMUN, R = ItemRarity.RARE, E = ItemRarity.EPIQUE, L = ItemRarity.LEGENDAIRE, M = ItemRarity.MYTHIQUE;
		u("bonnet_du_berger", "Bonnet du berger", C, 3, 0, b(Stat.VITALITE, 2, Stat.SAGESSE, 1), "Tricoté avec la laine de cent moutons.");
		u("bottes_de_la_route", "Bottes de la route", C, 6, 3, b(Stat.AGILITE, 3), "Elles connaissent le chemin mieux que toi.");
		u("anneau_de_cuivre_terni", "Anneau de cuivre terni", C, 8, 5, b(Stat.CHANCE, 2, Stat.FORCE, 1), "Il porte encore la marque d'un ancien propriétaire.");
		u("cape_du_braconnier", "Plastron du braconnier", R, 15, 1, b(Stat.AGILITE, 4, Stat.CHANCE, 3), "Taché de sang qui n'est pas le sien.");
		u("collier_aux_crocs", "Collier aux crocs", R, 20, 4, b(Stat.FORCE, 5, res(Element.VENT), 8), "Chaque croc est un trophée.");
		u("jambieres_du_veilleur", "Jambières du veilleur", R, 28, 2, b(Stat.VITALITE, 6, res(Element.OMBRE), 10), "Celui qui les portait n'a jamais dormi.");
		u("bracelet_de_braise", "Bracelet de braise", E, 35, 6, b(Stat.INTELLIGENCE, 7, Element.FEU, 15), "Toujours tiède, même dans la neige.");
		u("heaume_du_juge", "Heaume du juge", E, 42, 0, b(Stat.FORCE, 8, Stat.VITALITE, 6, Element.LUMIERE, 10), "Il ne voit que la vérité.");
		u("anneau_des_marees", "Anneau des marées", E, 50, 5, b(Stat.SAGESSE, 9, Element.EAU, 15, res(Element.EAU), 10), "On entend la mer en le portant à l'oreille.");
		u("plastron_de_l_ours", "Plastron de l'ours éternel", L, 60, 1, b(Stat.VITALITE, 14, Stat.FORCE, 8, res(Element.TERRE), 15), "Forgé autour du cœur d'un ours qui refusait de mourir.");
		u("bottes_de_l_orage", "Bottes de l'orage", L, 70, 3, b(Stat.AGILITE, 14, Element.FOUDRE, 20), "Chaque pas fait un bruit de tonnerre.");
		u("collier_du_dernier_roi", "Collier du dernier roi", L, 78, 4, b(Stat.CHANCE, 12, Stat.INTELLIGENCE, 10, res(Element.OMBRE), 15), "La couronne est perdue. Le collier est resté.");
		u("couronne_d_aldoria", "Couronne d'Aldoria", M, 88, 0, b(Stat.FORCE, 12, Stat.AGILITE, 12, Stat.INTELLIGENCE, 12, Stat.VITALITE, 12, Stat.SAGESSE, 12, Stat.CHANCE, 12),
				"Portée par les rois du temps où le Cœur battait encore.");
		u("anneau_du_neant", "Anneau du Néant", M, 95, 5, b(Stat.INTELLIGENCE, 20, Element.OMBRE, 30, res(Element.LUMIERE), -20),
				"Il murmure. Il promet. Il ment.");
	}

	public static List<Unique> uniques() {
		return List.copyOf(UNIQUES.values());
	}

	public static ItemStack unique(Unique u) {
		ItemStack stack;
		if (u.base() < 4) {
			Object[] m = materialFor(u.level());
			stack = new ItemStack((Item) m[2 + u.base()]);
			addHealth(stack, u.base(), Equipment.armorHealth(u.level(), u.rarity()));
		} else {
			Jewel.Type wanted = switch (u.base()) {
				case 4 -> Jewel.Type.COLLIER;
				case 5 -> Jewel.Type.ANNEAU;
				default -> Jewel.Type.BRACELET;
			};
			Item pick = Equipment.allJewels().get(0);
			for (Item j : Equipment.allJewels()) if (Equipment.jewelType(new ItemStack(j)) == wanted) {
				pick = j;
				break;
			}
			stack = new ItemStack(pick);
		}
		stack.set(RpgItems.DATA, new RpgItemData(u.rarity().name(), u.level(), new HashMap<>(u.bonus())));
		stack.set(DataComponents.CUSTOM_NAME, Component.literal(u.name()).withStyle(s -> s.withColor(u.rarity().color).withItalic(false).withBold(true)));
		List<Component> lore = new ArrayList<>();
		lore.add(Component.literal("Objet unique").withStyle(s -> s.withColor(u.rarity().color).withItalic(false)));
		lore.add(Component.literal(u.lore()).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
		stack.set(DataComponents.LORE, new ItemLore(lore));
		if (u.rarity().ordinal() >= ItemRarity.EPIQUE.ordinal()) stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		stack.set(DataComponents.TOOLTIP_STYLE, u.rarity().tooltipStyle());
		return stack;
	}

	/** Objet unique de ce niveau (± 10), au hasard, ou vide. */
	public static ItemStack randomUnique(int level, RandomSource r) {
		List<Unique> ok = new ArrayList<>();
		for (Unique u : UNIQUES.values()) if (Math.abs(u.level() - level) <= 10) ok.add(u);
		if (ok.isEmpty()) return ItemStack.EMPTY;
		Unique pick = ok.get(r.nextInt(ok.size()));
		// Les plus rares sont plus difficiles à obtenir.
		if (r.nextInt(pick.rarity().ordinal() + 1) != 0) return ItemStack.EMPTY;
		return unique(pick);
	}
}
