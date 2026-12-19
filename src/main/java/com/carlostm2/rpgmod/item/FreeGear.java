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
		u("cape_du_braconnier", "Plastron du braconnier", R, 17, 1, b(Stat.AGILITE, 4, Stat.CHANCE, 3), "Taché de sang qui n'est pas le sien.");
		u("collier_aux_crocs", "Collier aux crocs", R, 18, 4, b(Stat.FORCE, 5, res(Element.VENT), 8), "Chaque croc est un trophée.");
		u("jambieres_du_veilleur", "Jambières du veilleur", R, 28, 2, b(Stat.VITALITE, 6, res(Element.OMBRE), 10), "Celui qui les portait n'a jamais dormi.");
		u("bracelet_de_braise", "Bracelet de braise", E, 37, 6, b(Stat.INTELLIGENCE, 7, Element.FEU, 15), "Toujours tiède, même dans la neige.");
		u("heaume_du_juge", "Heaume du juge", E, 42, 0, b(Stat.FORCE, 8, Stat.VITALITE, 6, Element.LUMIERE, 10), "Il ne voit que la vérité.");
		u("anneau_des_marees", "Anneau des marées", E, 51, 5, b(Stat.SAGESSE, 9, Element.EAU, 15, res(Element.EAU), 10), "On entend la mer en le portant à l'oreille.");
		u("plastron_de_l_ours", "Plastron de l'ours éternel", L, 58, 1, b(Stat.VITALITE, 14, Stat.FORCE, 8, res(Element.TERRE), 15), "Forgé autour du cœur d'un ours qui refusait de mourir.");
		u("bottes_de_l_orage", "Bottes de l'orage", L, 68, 3, b(Stat.AGILITE, 14, Element.FOUDRE, 20), "Chaque pas fait un bruit de tonnerre.");
		u("collier_du_dernier_roi", "Collier du dernier roi", L, 78, 4, b(Stat.CHANCE, 12, Stat.INTELLIGENCE, 10, res(Element.OMBRE), 15), "La couronne est perdue. Le collier est resté.");
		// v2 : plus d'objets uniques à tous les niveaux.
		u("bottes_du_pecheur", "Bottes du pêcheur", C, 2, 3, b(Stat.CHANCE, 1, Stat.AGILITE, 1), "Elles sentent encore la marée.");
		u("bague_de_paille", "Bague de paille", C, 7, 5, b(Stat.SAGESSE, 2), "Promesse d'enfant, tenue d'adulte.");
		u("casque_cabosse", "Casque cabossé", C, 8, 0, b(Stat.VITALITE, 3), "La bosse est sur le casque, pas sur la tête.");
		u("bracelet_du_meunier", "Bracelet du meunier", C, 12, 6, b(Stat.FORCE, 2, Stat.VITALITE, 1), "Toujours un peu de farine dans les mailles.");
		u("jambieres_de_patrouille", "Jambières de patrouille", C, 16, 2, b(Stat.AGILITE, 3, Stat.VITALITE, 1), "Le guet d'Aldoria ne s'arrête jamais.");
		u("pendentif_de_l_ecureuil", "Pendentif de l'écureuil", R, 18, 4, b(Stat.AGILITE, 4, Stat.CHANCE, 2), "Une noisette sculptée, polie par des années de poche.");
		u("bottes_des_marais", "Bottes des marais", R, 22, 3, b(Stat.VITALITE, 4, res(Element.EAU), 10), "Imperméables, pas imputrescibles.");
		u("anneau_de_la_sorciere", "Anneau de la sorcière", R, 27, 5, b(Stat.INTELLIGENCE, 5, Element.OMBRE, 8), "Il change de couleur selon ton humeur. Surtout vers le vert.");
		u("heaume_du_chevalier_dechu", "Heaume du chevalier déchu", R, 32, 0, b(Stat.FORCE, 5, Stat.VITALITE, 4, res(Element.LUMIERE), -5), "Son serment est rompu, pas son acier.");
		u("plastron_de_mousse", "Plastron de mousse", R, 38, 1, b(Stat.VITALITE, 6, res(Element.TERRE), 12), "La forêt a poussé dessus. Puis dedans.");
		u("collier_de_la_vase", "Collier de la vase", E, 42, 4, b(Stat.SAGESSE, 6, Element.EAU, 12), "Gluant au toucher. On s'y fait.");
		u("bottes_du_rodeur", "Bottes du rôdeur", E, 46, 3, b(Stat.AGILITE, 9, Element.VENT, 10), "On n'entend jamais celui qui les porte.");
		u("bracelet_des_lianes", "Bracelet des lianes", E, 48, 6, b(Stat.FORCE, 6, Stat.AGILITE, 5, Element.TERRE, 10), "Il serre un peu plus à chaque coup porté.");
		u("casque_du_pharaon", "Masque du pharaon", E, 56, 0, b(Stat.INTELLIGENCE, 8, Stat.SAGESSE, 6, res(Element.FEU), 12), "Le sable ne l'a jamais terni.");
		u("jambieres_de_braise", "Jambières de braise", E, 62, 2, b(Stat.FORCE, 9, Element.FEU, 15, res(Element.EAU), -10), "Elles fument encore.");
		u("anneau_du_givre", "Anneau du givre éternel", E, 66, 5, b(Stat.INTELLIGENCE, 9, Element.EAU, 15, res(Element.FEU), -8), "Il gèle le doigt qui le porte, puis le cœur.");
		u("plastron_de_la_bete", "Cuirasse de la bête", L, 68, 1, b(Stat.VITALITE, 14, Stat.FORCE, 6, Element.TERRE, 12), "Taillée dans le cuir d'une bête des badlands. Elle gronde parfois.");
		u("collier_du_cultiste", "Collier du cultiste", L, 74, 4, b(Stat.INTELLIGENCE, 14, Element.OMBRE, 20, res(Element.LUMIERE), -10), "Un œil y est enchâssé. Il cligne.");
		u("casque_du_yeti", "Heaume du yéti", L, 82, 0, b(Stat.VITALITE, 16, res(Element.EAU), 20, Element.EAU, 10), "Les cornes ne sont pas décoratives.");
		u("bottes_du_vent_du_nord", "Bottes du vent du nord", L, 86, 3, b(Stat.AGILITE, 18, Element.VENT, 20), "Chaque pas laisse une trace de givre.");
		u("bracelet_des_cimes", "Bracelet des cimes", L, 92, 6, b(Stat.FORCE, 12, Stat.AGILITE, 12, res(Element.VENT), 15), "Forgé là où l'air manque.");
		u("plastron_du_heraut", "Plastron du Héraut", M, 97, 1, b(Stat.VITALITE, 22, Stat.INTELLIGENCE, 12, Element.OMBRE, 25, res(Element.OMBRE), 20),
				"Arraché au Héraut du Néant. Le Néant le réclame chaque nuit.");
		u("larme_d_aldoria", "Larme d'Aldoria", M, 100, 4, b(Stat.SAGESSE, 20, Stat.VITALITE, 15, Element.LUMIERE, 30, res(Element.OMBRE), 20),
				"La dernière larme du Cœur, figée dans le cristal.");
		// v3 : encore plus d'objets uniques, dont des pièces liées aux métiers, aux montures et aux nouvelles régions.
		u("tablier_du_cuisinier", "Tablier du cuisinier", C, 4, 1, b(Stat.VITALITE, 2, Stat.SAGESSE, 1), "Les taches racontent cent recettes.");
		u("chapeau_de_paille", "Chapeau de paille", C, 7, 0, b(Stat.CHANCE, 2, Stat.VITALITE, 1), "Le soleil des champs ne l'a jamais vaincu.");
		u("eperons_rouilles", "Éperons rouillés", C, 9, 3, b(Stat.AGILITE, 2, Stat.FORCE, 1), "Ils ont encore du mordant.");
		u("bracelet_d_ecailles", "Bracelet d'écailles", C, 11, 6, b(Stat.SAGESSE, 2, res(Element.EAU), 5), "Des écailles irisées, cousues une à une.");
		u("collier_de_dents_de_loup", "Collier de dents de loup", C, 14, 4, b(Stat.FORCE, 3, Stat.AGILITE, 1), "La meute s'en souvient.");
		u("jambieres_du_fermier", "Jambières du fermier", C, 17, 2, b(Stat.VITALITE, 3, Stat.CHANCE, 2), "Raccommodées tant de fois qu'il ne reste rien de l'original.");
		u("casque_du_guet", "Casque du guet", R, 19, 0, b(Stat.VITALITE, 4, Stat.FORCE, 2, res(Element.FOUDRE), 6), "Le guet ne dort jamais. Le casque, si.");
		u("anneau_du_pecheur", "Anneau du pêcheur", R, 21, 5, b(Stat.CHANCE, 5, Element.EAU, 6), "On dit qu'il attire les gros poissons. Et les ennuis.");
		u("bottes_de_cavalier", "Bottes de cavalier", R, 24, 3, b(Stat.AGILITE, 5, Stat.VITALITE, 2), "Les étriers ont laissé leur marque.");
		u("bracelet_du_contrebandier", "Bracelet du contrebandier", R, 27, 6, b(Stat.AGILITE, 4, Stat.CHANCE, 4), "Il a un double fond.");
		u("plastron_du_garde_royal", "Plastron du garde royal", R, 33, 1, b(Stat.VITALITE, 6, Stat.FORCE, 3, res(Element.LUMIERE), 8), "Aux couleurs d'Aldoria, un peu passées.");
		u("pendentif_de_braise", "Pendentif de braise", R, 36, 4, b(Stat.INTELLIGENCE, 6, Element.FEU, 10), "Une braise qui ne s'éteint jamais, enfermée dans du verre.");
		u("jambieres_du_crypte", "Jambières de la crypte", E, 39, 2, b(Stat.VITALITE, 7, Element.OMBRE, 10, res(Element.OMBRE), 8), "Retirées à un roi qui n'en avait plus besoin.");
		u("anneau_de_perle", "Anneau à la perle des profondeurs", E, 44, 5, b(Stat.SAGESSE, 8, Stat.INTELLIGENCE, 4, Element.EAU, 10), "La perle luit faiblement dans le noir.");
		u("casque_de_la_tour", "Casque de la Tour", E, 47, 0, b(Stat.FORCE, 7, Stat.VITALITE, 7), "Trouvé au 30e étage. Son ancien porteur n'est jamais redescendu.");
		u("bottes_du_portail", "Bottes du portail", E, 52, 3, b(Stat.AGILITE, 10, Element.FOUDRE, 10), "Elles crépitent quand un portail s'ouvre.");
		u("collier_du_chasseur_de_rangs", "Collier du chasseur de rangs", E, 57, 4, b(Stat.FORCE, 8, Stat.CHANCE, 6, Element.OMBRE, 10), "Une plaque par portail fermé. Il en manque une.");
		u("plastron_d_ecorce", "Plastron d'écorce ancienne", E, 59, 1, b(Stat.VITALITE, 11, res(Element.TERRE), 12, res(Element.FEU), -8), "L'Ancien a donné son cœur. Et sa peau.");
		u("bracelet_solaire", "Bracelet solaire", E, 64, 6, b(Stat.INTELLIGENCE, 8, Element.LUMIERE, 14), "Chaud même la nuit.");
		u("jambieres_du_desert", "Jambières des dunes", L, 67, 2, b(Stat.AGILITE, 12, Stat.VITALITE, 8, res(Element.FEU), 15), "Le sable glisse dessus sans jamais entrer.");
		u("anneau_du_roi_brigand", "Anneau du roi brigand", L, 72, 5, b(Stat.CHANCE, 14, Stat.FORCE, 8), "Volé. Revolé. Volé encore.");
		u("casque_des_abysses", "Heaume des abysses", L, 78, 0, b(Stat.VITALITE, 15, Element.OMBRE, 15, res(Element.OMBRE), 15), "Il étouffe les murmures. Presque tous.");
		u("bottes_spectrales", "Bottes spectrales", L, 84, 3, b(Stat.AGILITE, 16, Stat.SAGESSE, 8, Element.OMBRE, 12), "On ne t'entend plus marcher. On ne te voit presque plus.");
		u("plastron_du_devoreur", "Carapace du Dévoreur", L, 91, 1, b(Stat.VITALITE, 20, Stat.FORCE, 10, res(Element.TERRE), 20), "Prise sur le Dévoreur des Abysses. Elle a encore faim.");
		u("collier_de_la_tour", "Sceau du 100e étage", M, 98, 4, b(Stat.FORCE, 15, Stat.AGILITE, 15, Stat.INTELLIGENCE, 15, Element.FOUDRE, 25),
				"Personne n'est censé atteindre le sommet. Toi, si.");
		u("bracelet_du_monarque", "Bracelet du Monarque", M, 99, 6, b(Stat.FORCE, 18, Stat.VITALITE, 18, Element.OMBRE, 25, res(Element.LUMIERE), -15),
				"« Lève-toi. » Et les ombres se levèrent.");
		// Trophées de famille : chaque famille de monstres a son objet, qu'elle seule peut lâcher (rare).
		u("trophee_zombie", "Couronne du roi des morts", E, 28, 0, b(Stat.VITALITE, 7, Stat.FORCE, 4, res(Element.OMBRE), 10), "Trophée des zombies. Elle sent encore la terre.");
		u("trophee_squelette", "Carquois-plastron d'os", E, 32, 1, b(Stat.AGILITE, 7, Stat.CHANCE, 4, Element.VENT, 10), "Trophée des squelettes. Chaque os est une flèche de rechange.");
		u("trophee_araignee", "Bracelet de la mère-araignée", E, 28, 6, b(Stat.AGILITE, 6, Element.TERRE, 10), "Trophée des araignées. Huit perles, huit yeux.");
		u("trophee_creeper", "Pendentif sifflant", E, 37, 4, b(Stat.FORCE, 8, Element.FEU, 12, res(Element.FEU), -5), "Trophée des creepers. Ne le secoue pas.");
		u("trophee_enderman", "Bottes du pas de côté", E, 44, 3, b(Stat.AGILITE, 10, Stat.INTELLIGENCE, 4, Element.OMBRE, 10), "Trophée des endermen. Ne les regarde pas trop longtemps.");
		u("trophee_sorciere", "Anneau du chaudron", E, 42, 5, b(Stat.INTELLIGENCE, 9, Stat.SAGESSE, 5), "Trophée des sorcières. Il bout quand on ment.");
		u("trophee_slime", "Jambières élastiques", E, 23, 2, b(Stat.VITALITE, 7, Stat.AGILITE, 3, res(Element.TERRE), 8), "Trophée des slimes. Ça colle un peu.");
		u("trophee_illageois", "Plastron de l'évocateur", E, 48, 1, b(Stat.INTELLIGENCE, 9, Stat.VITALITE, 7, Element.LUMIERE, 10), "Trophée des illageois. Des crocs sortent parfois du col.");
		u("trophee_phantom", "Casque de l'insomniaque", E, 57, 0, b(Stat.AGILITE, 9, Stat.SAGESSE, 6, res(Element.VENT), 12), "Trophée des phantoms. Celui qui le porte ne dort plus.");
		u("trophee_gardien", "Collier du temple englouti", E, 52, 4, b(Stat.SAGESSE, 9, Element.EAU, 15), "Trophée des gardiens. Il pulse comme un laser lointain.");
		u("trophee_blaze", "Bracelet de la tige ardente", L, 58, 6, b(Stat.INTELLIGENCE, 12, Element.FEU, 18), "Trophée des blazes. Brûlant, même pour son porteur.");
		u("trophee_bastion", "Couronne du bastion", L, 68, 0, b(Stat.FORCE, 13, Stat.CHANCE, 8, res(Element.FEU), 15), "Trophée des piglins. En or, évidemment.");
		// Anneaux royaux : offerts par les souverains (réputation Révéré), jamais trouvés sur les monstres.
		u("royal_aldoria", "Anneau royal d'Aldoria", E, 23, 5, b(Stat.VITALITE, 5, Stat.SAGESSE, 4, Element.LUMIERE, 10), "Le sceau de la Reine Elyndra. Les gardes s'inclinent sur ton passage.");
		u("royal_sylvaelle", "Anneau de Sylvaëlle", E, 36, 5, b(Stat.AGILITE, 7, Stat.INTELLIGENCE, 4, Element.VENT, 12), "Une feuille d'argent qui ne fane jamais.");
		u("royal_gor_thak", "Anneau du Chef de guerre", E, 52, 5, b(Stat.FORCE, 9, Stat.VITALITE, 5, Element.TERRE, 12), "Taillé dans la défense d'un ancien chef. Lourd, comme les dettes de sang.");
		u("royal_khaz_durim", "Anneau de Khaz-Durim", E, 62, 5, b(Stat.VITALITE, 10, Stat.FORCE, 6, res(Element.TERRE), 15), "Forgé dans la grande forge. Les nains reconnaissent le travail.");
		u("royal_pyrrhos", "Anneau impérial de Pyrrhos", E, 71, 5, b(Stat.INTELLIGENCE, 10, Stat.FORCE, 6, Element.FEU, 15, res(Element.FEU), 10), "Une écaille de dragon sertie d'or.");
		u("royal_umbra", "Anneau de l'Archonte", E, 81, 5, b(Stat.AGILITE, 10, Stat.CHANCE, 6, Element.OMBRE, 15, res(Element.OMBRE), 10), "Il est froid, même au soleil. Surtout au soleil.");
		u("couronne_d_aldoria", "Couronne d'Aldoria", M, 88, 0, b(Stat.FORCE, 12, Stat.AGILITE, 12, Stat.INTELLIGENCE, 12, Stat.VITALITE, 12, Stat.SAGESSE, 12, Stat.CHANCE, 12),
				"Portée par les rois du temps où le Cœur battait encore.");
		u("anneau_du_neant", "Anneau du Néant", M, 94, 5, b(Stat.INTELLIGENCE, 20, Element.OMBRE, 30, res(Element.LUMIERE), -20),
				"Il murmure. Il promet. Il ment.");
		// v3 : uniques du niveau 96 au niveau 200, toutes raretés (hors trophées).
		u("casque_du_veilleur_d_ether", "Casque du veilleur d'éther", R, 96, 0, b(Stat.SAGESSE, 14, Stat.VITALITE, 8, Element.LUMIERE, 14), "Il voit les étoiles même sous terre.");
		u("anneau_de_cendre_tiede", "Anneau de cendre tiède", E, 100, 5, b(Stat.INTELLIGENCE, 18, Stat.CHANCE, 10, Element.FEU, 18), "Ce qui reste d'un feu qui ne voulait pas mourir.");
		u("bottes_du_marcheur_d_iles", "Bottes du marcheur d'îles", R, 104, 3, b(Stat.AGILITE, 15, Stat.VITALITE, 8, Element.VENT, 15), "Un pas, une île. Un autre, le vide.");
		u("plastron_de_basalte", "Plastron de basalte vivant", E, 110, 1, b(Stat.VITALITE, 19, Stat.FORCE, 11, Element.TERRE, 19), "Il se fissure, puis se referme.");
		u("collier_du_givre_chantant", "Collier du givre chantant", L, 116, 4, b(Stat.SAGESSE, 24, Stat.INTELLIGENCE, 14, Element.EAU, 24), "On l'entend fredonner quand il gèle.");
		u("bracelet_de_la_tempete_captive", "Bracelet de la tempête captive", E, 122, 6, b(Stat.AGILITE, 21, Stat.CHANCE, 12, Element.FOUDRE, 20), "Une tempête entière, enroulée autour d'un poignet.");
		u("jambieres_du_pelerin", "Jambières du pèlerin des Seuils", R, 128, 2, b(Stat.VITALITE, 18, Stat.SAGESSE, 10, Element.LUMIERE, 17), "Usées par mille chemins, solides pour mille autres.");
		u("heaume_des_quatre_souffles", "Heaume des quatre souffles", L, 134, 0, b(Stat.FORCE, 27, Stat.VITALITE, 15, Element.VENT, 26), "Quatre visières, quatre regards.");
		u("anneau_du_brasier_dormant", "Anneau du brasier dormant", E, 140, 5, b(Stat.INTELLIGENCE, 24, Stat.FORCE, 13, Element.FEU, 22), "Ne le réveille pas.");
		u("bottes_de_la_nuit_douce", "Bottes de la nuit douce", R, 146, 3, b(Stat.AGILITE, 20, Stat.CHANCE, 11, Element.OMBRE, 18), "Elles ne font aucun bruit. Même pas pour toi.");
		u("collier_des_lanternes_d_ames", "Collier des lanternes d'âmes", L, 152, 4, b(Stat.SAGESSE, 30, Stat.VITALITE, 17, Element.LUMIERE, 28), "Chaque perle éclaire un nom oublié.");
		u("plastron_du_chevalier_d_ebene", "Plastron du chevalier d'ébène", E, 158, 1, b(Stat.VITALITE, 26, Stat.FORCE, 15, Element.OMBRE, 24), "Taillé dans un arbre qui n'a jamais vu le soleil.");
		u("bracelet_du_marais", "Bracelet des eaux mortes", R, 163, 6, b(Stat.CHANCE, 21, Stat.VITALITE, 12, Element.EAU, 19), "Il sent la vase. Et les secrets.");
		u("anneau_de_l_eclipse_lente", "Anneau de l'éclipse lente", M, 168, 5, b(Stat.INTELLIGENCE, 40, Stat.SAGESSE, 22, Element.OMBRE, 36), "Une éclipse qui dure depuis cent ans.");
		u("casque_des_cendres_froides", "Casque des cendres froides", L, 172, 0, b(Stat.FORCE, 34, Stat.AGILITE, 19, Element.FEU, 30), "La cendre ne brûle plus. Elle se souvient.");
		u("jambieres_de_la_garde_noire", "Jambières de la garde noire", E, 176, 2, b(Stat.VITALITE, 29, Stat.AGILITE, 16, Element.OMBRE, 26), "Elles n'ont jamais reculé.");
		u("collier_de_la_premiere_aube", "Collier de la première aube", M, 181, 4, b(Stat.SAGESSE, 43, Stat.CHANCE, 24, Element.LUMIERE, 38), "La seule lumière qui soit entrée dans le Royaume.");
		u("bottes_du_gouffre", "Bottes du gouffre", R, 186, 3, b(Stat.AGILITE, 24, Stat.VITALITE, 14, Element.TERRE, 21), "Elles connaissent le fond, et le chemin du retour.");
		u("bracelet_de_cristal_chantant", "Bracelet de cristal chantant", L, 189, 6, b(Stat.INTELLIGENCE, 37, Stat.SAGESSE, 21, Element.LUMIERE, 32), "Il chante une note que seul ton cœur entend.");
		u("plastron_de_la_fournaise", "Plastron de la fournaise", E, 192, 1, b(Stat.FORCE, 31, Stat.VITALITE, 17, Element.FEU, 27), "Forgé dans la chaleur d'un monde sans soleil.");
		u("anneau_du_sculk_muet", "Anneau du sculk muet", L, 194, 5, b(Stat.AGILITE, 37, Stat.CHANCE, 21, Element.OMBRE, 33), "Il écoute. Il n'oublie rien.");
		u("heaume_du_dernier_seuil", "Heaume du dernier Seuil", M, 198, 0, b(Stat.VITALITE, 46, Stat.FORCE, 26, Element.TERRE, 40), "Ceux qui l'ont porté sont tous revenus.");
		u("collier_des_trois_mondes", "Collier des trois mondes", M, 200, 4, b(Stat.INTELLIGENCE, 46, Stat.AGILITE, 26, Element.FOUDRE, 41), "Un éclat de feu, d'ombre et d'abîme.");
		u("jambieres_du_vagabond", "Jambières du vagabond éternel", C, 99, 2, b(Stat.VITALITE, 11, Stat.AGILITE, 6, Element.VENT, 11), "Rapiécées cent fois, jamais remplacées.");
		// Trophées de donjon et de raid, du niveau 12 au niveau 195 (lâchés dans le coffre de fin).
		u("trophee_donjon_mine_abandonnee", "Bottes de soie de la Reine tisseuse", R, 12, 3, b(Stat.AGILITE, 6, Stat.CHANCE, 3, Element.TERRE, 9), "Légères comme une toile, solides comme un serment.");
		u("trophee_donjon_crypte_des_marais", "Couronne du Roi des goules", R, 18, 0, b(Stat.VITALITE, 7, Stat.FORCE, 3, Element.OMBRE, 10), "Elle pulse encore d'une lueur noire.");
		u("trophee_donjon_repaire_des_brigands", "Bandeau de Varek le Borgne", R, 28, 0, b(Stat.AGILITE, 8, Stat.CHANCE, 4, Element.VENT, 11), "Il ne cache plus rien. Il voit tout.");
		u("trophee_donjon_ruines_de_la_jungle", "Griffe du Rôdeur alpha", E, 45, 6, b(Stat.AGILITE, 10, Stat.FORCE, 6, Element.TERRE, 12), "Elle se referme toute seule sur le poignet.");
		u("trophee_donjon_racines_de_l_ancien", "Écorce du Colosse", E, 46, 1, b(Stat.VITALITE, 10, Stat.FORCE, 6, Element.TERRE, 13), "Elle repousse quand on l'entaille.");
		u("trophee_donjon_caverne_de_cristal", "Prisme du Spectre de cristal", E, 62, 5, b(Stat.SAGESSE, 13, Stat.INTELLIGENCE, 7, Element.LUMIERE, 14), "Il chante quand on le tourne vers le soleil.");
		u("trophee_donjon_tombeau_des_sables", "Scarabée du Gardien des sables", E, 66, 4, b(Stat.INTELLIGENCE, 13, Stat.SAGESSE, 7, Element.FEU, 15), "Le serment est rompu. Le scarabée, lui, se souvient.");
		u("trophee_donjon_temple_englouti", "Étole du Prêtre noyé", E, 76, 4, b(Stat.SAGESSE, 15, Stat.VITALITE, 8, Element.EAU, 16), "Toujours humide. Toujours salée.");
		u("trophee_donjon_glacier_hurlant", "Croc du Yéti alpha", E, 86, 6, b(Stat.FORCE, 16, Stat.AGILITE, 9, Element.EAU, 17), "Il givre le cuir qu'il touche.");
		u("trophee_donjon_citadelle_du_neant", "Sceau du Héraut du Néant", L, 98, 5, b(Stat.INTELLIGENCE, 18, Stat.CHANCE, 10, Element.OMBRE, 18), "Il murmure ton nom, mais plus doucement qu'avant.");
		u("trophee_donjon_sanctuaire_des_quatre_vents", "Sandales de Zéphyr", L, 125, 3, b(Stat.AGILITE, 22, Stat.CHANCE, 12, Element.VENT, 20), "Elles ne touchent jamais tout à fait le sol.");
		u("trophee_donjon_cathedrale_du_crepuscule", "Mitre de l'Inquisiteur cendreux", M, 168, 0, b(Stat.SAGESSE, 28, Stat.VITALITE, 15, Element.LUMIERE, 25), "Elle sent l'encens froid et la cendre.");
		u("trophee_donjon_coeur_de_l_abime", "Cuirasse au cœur battant", M, 195, 1, b(Stat.VITALITE, 31, Stat.FORCE, 18, Element.TERRE, 28), "Elle bat contre ta poitrine. Pas au même rythme.");
		u("trophee_raid_assaut_des_fletris", "Bannière des Flétris", E, 40, 4, b(Stat.FORCE, 10, Stat.VITALITE, 5, Element.OMBRE, 12), "Les morts l'ont portée. Les vivants la gardent.");
		u("trophee_raid_coeur_gele", "Cœur de givre éternel", E, 75, 4, b(Stat.INTELLIGENCE, 15, Stat.SAGESSE, 8, Element.EAU, 16), "Il ne fond pas, même dans la main.");
		u("trophee_raid_eclipse_du_neant", "Couronne de l'Éclipse", L, 100, 0, b(Stat.INTELLIGENCE, 18, Stat.FORCE, 10, Element.OMBRE, 18), "Elle fait de l'ombre au soleil.");
		u("trophee_raid_sanctuaire_des_elements", "Anneau des Six Éléments", M, 150, 5, b(Stat.SAGESSE, 25, Stat.CHANCE, 14, Element.LUMIERE, 23), "Six pierres, six voix, un seul accord.");
		u("trophee_raid_crepuscule", "Ailes du Crépuscule", M, 190, 1, b(Stat.AGILITE, 31, Stat.SAGESSE, 17, Element.LUMIERE, 27), "La dernière lumière du monde, repliée dans le dos.");
		u("trophee_raid_trone_des_seuils", "Couronne des Seuils", M, 200, 0, b(Stat.FORCE, 22, Stat.INTELLIGENCE, 22, Stat.AGILITE, 22, Stat.VITALITE, 22,
				Stat.SAGESSE, 22, Stat.CHANCE, 22), "Le trône est resté vide. La couronne, elle, t'a choisi.");
		u("trophee_monde_tempetes", "Couronne des tempêtes", L, 82, 0, b(Stat.AGILITE, 16, Stat.INTELLIGENCE, 9, Element.FOUDRE, 20),
				"Des éclairs dansent entre ses pointes.");
		u("trophee_monde_devoreur", "Gueule du Dévoreur", L, 100, 4, b(Stat.FORCE, 18, Stat.VITALITE, 10, Element.OMBRE, 20, res(Element.OMBRE), 10),
				"Elle a mordu la Tour. La Tour a perdu.");
		u("trophee_monde_titan", "Cœur du Titan des Éléments", M, 150, 1, b(Stat.VITALITE, 26, Stat.FORCE, 16, res(Element.FEU), 10, res(Element.EAU), 10,
				res(Element.TERRE), 10, res(Element.VENT), 10), "Six éléments battent dans ce plastron. Aucun ne cède.");
		// Trophées des boss des nouveaux mondes (lâchés seulement par eux).
		u("trophee_plan_coeur", "Cœur des Quatre Éléments", M, 150, 4, b(Stat.FORCE, 14, Stat.INTELLIGENCE, 14, Stat.CHANCE, 14, Stat.AGILITE, 14,
				Element.FEU, 10, Element.EAU, 10, Element.TERRE, 10, Element.VENT, 10), "Il bat quatre fois, jamais au même rythme.");
		u("trophee_plan_couronne", "Couronne de l'Avatar", L, 140, 0, b(Stat.VITALITE, 20, Stat.SAGESSE, 14, res(Element.FEU), 15, res(Element.EAU), 15),
				"Elle change de couleur selon le temps qu'il fait.");
		u("trophee_plan_bottes", "Bottes des Courants d'air", L, 135, 3, b(Stat.AGILITE, 24, Element.VENT, 25), "On ne les entend jamais arriver.");
		u("trophee_plan_anneau", "Anneau de magma figé", L, 145, 5, b(Stat.INTELLIGENCE, 22, Element.FEU, 25, res(Element.EAU), -15),
				"Une goutte de lave qui a oublié de couler.");
		u("trophee_ombres_couronne", "Couronne du Roi des Ombres", M, 185, 0, b(Stat.VITALITE, 26, Stat.FORCE, 18, Element.OMBRE, 30, res(Element.LUMIERE), -20),
				"Elle ne reflète aucune lumière. Même pas la tienne.");
		u("trophee_ombres_plastron", "Plastron de la nuit sans fin", L, 175, 1, b(Stat.VITALITE, 30, res(Element.OMBRE), 20), "Doublé de ténèbres, cousu d'étoiles mortes.");
		u("trophee_ombres_anneau", "Anneau du crépuscule", L, 178, 5, b(Stat.CHANCE, 24, Stat.SAGESSE, 16, Element.OMBRE, 20), "L'heure entre chien et loup, pour toujours.");
		u("trophee_ombres_bracelet", "Bracelet des âmes", L, 172, 6, b(Stat.SAGESSE, 24, Element.LUMIERE, 20), "On y entend des voix qui remercient.");
		u("trophee_abysses_machoire", "Mâchoire de l'Engloutisseur", M, 200, 4, b(Stat.FORCE, 30, Stat.VITALITE, 30, Element.OMBRE, 25, Element.FEU, 25),
				"Elle claque encore, parfois, la nuit.");
		u("trophee_abysses_jambieres", "Jambières des profondeurs", L, 195, 2, b(Stat.VITALITE, 32, Stat.AGILITE, 16, res(Element.FEU), 20),
				"Taillées dans la peau d'une chose qui ne remonte jamais.");
		u("trophee_abysses_anneau", "Anneau d'améthyste vivante", L, 197, 5, b(Stat.INTELLIGENCE, 30, Element.LUMIERE, 25), "Il pousse. Lentement. Vers ton doigt.");
		u("trophee_abysses_bracelet", "Bracelet de sculk", L, 196, 6, b(Stat.AGILITE, 26, Element.OMBRE, 25, res(Element.OMBRE), 15), "Il écoute ton pouls.");
	}

	/** Objet unique non royal, de rareté au moins {@code min}, proche de ce niveau (sans tirage de rareté), ou vide. */
	public static ItemStack randomUniqueAtLeast(int level, ItemRarity min, RandomSource r) {
		List<Unique> ok = new ArrayList<>();
		for (Unique u : UNIQUES.values()) {
			if (!u.id().startsWith("royal_") && !u.id().startsWith("trophee_") && u.rarity().ordinal() >= min.ordinal() && u.rarity().ordinal() <= ItemRarity.LEGENDAIRE.ordinal()
					&& u.level() <= level + 5 && u.level() >= level - 20) ok.add(u);
		}
		return ok.isEmpty() ? ItemStack.EMPTY : unique(ok.get(r.nextInt(ok.size())));
	}

	public static Unique byId(String id) {
		return UNIQUES.get(id);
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
		for (Unique u : UNIQUES.values()) if (!u.id().startsWith("royal_") && !u.id().startsWith("trophee_") && u.level() <= level + 3 && u.level() >= level - 12) ok.add(u);
		if (ok.isEmpty()) return ItemStack.EMPTY;
		Unique pick = ok.get(r.nextInt(ok.size()));
		// Les plus rares sont plus difficiles à obtenir.
		double keep = switch (pick.rarity()) {
			case COMMUN -> 1.0;
			case RARE -> 0.5;
			case EPIQUE -> 0.2;
			case LEGENDAIRE -> 0.02;
			default -> 0.002;
		};
		if (r.nextDouble() >= keep) return ItemStack.EMPTY;
		return unique(pick);
	}
}
