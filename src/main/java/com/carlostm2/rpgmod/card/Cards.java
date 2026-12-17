package com.carlostm2.rpgmod.card;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.item.ItemRarity;
import com.carlostm2.rpgmod.mob.Monsters;
import com.carlostm2.rpgmod.rpg.Stat;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Collection de cartes de monstres (façon bestiaire d'Hypixel SkyBlock). Chaque carte se monte en Bronze, Argent puis
 * Or en ajoutant des doubles ; chaque palier renforce le joueur contre ce monstre, et le score total de la collection
 * donne des points de caractéristiques permanents.
 */
public final class Cards {
	/** Paliers : nombre de cartes nécessaires. */
	public static final int BRONZE = 1, ARGENT = 4, OR = 11;
	/** Score total de collection → +1 à toutes les caractéristiques à chaque seuil franchi. */
	public static final int[] MILESTONES = {7, 19, 38, 64, 97, 133, 171};

	public record Card(String id, Supplier<EntityType<?>> type, ItemRarity rarity) {
		public EntityType<?> entity() {
			return type.get();
		}

		public Component name() {
			return entity().getDescription();
		}
	}

	public static final DataComponentType<String> CARD = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, RpgMod.id("carte"),
			DataComponentType.<String>builder().persistent(com.mojang.serialization.Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8).build());

	public static final AttachmentType<CardData> DATA = AttachmentRegistry.create(RpgMod.id("cartes"), b -> b
			.initializer(() -> CardData.EMPTY)
			.persistent(CardData.CODEC)
			.copyOnDeath()
			.syncWith(CardData.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

	private static final Map<ItemRarity, Item> CARD_ITEMS = new EnumMap<>(ItemRarity.class);
	private static Item pack, rarePack;
	private static List<Card> all;
	private static Map<String, Card> byId;
	private static Map<EntityType<?>, Card> byType;

	private Cards() {
	}

	public static void init() {
		for (ItemRarity r : new ItemRarity[]{ItemRarity.COMMUN, ItemRarity.RARE, ItemRarity.EPIQUE, ItemRarity.LEGENDAIRE}) {
			String id = "carte_" + r.name().toLowerCase();
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, RpgMod.id(id));
			CARD_ITEMS.put(r, Registry.register(BuiltInRegistries.ITEM, key, new CardItem(new Item.Properties().setId(key).stacksTo(64)
					.component(DataComponents.TOOLTIP_STYLE, r.tooltipStyle()))));
		}
		ResourceKey<Item> pk = ResourceKey.create(Registries.ITEM, RpgMod.id("paquet_de_cartes"));
		pack = Registry.register(BuiltInRegistries.ITEM, pk, new CardItem.PackItem(new Item.Properties().setId(pk).stacksTo(16)
				.component(DataComponents.TOOLTIP_STYLE, ItemRarity.RARE.tooltipStyle()), false));
		ResourceKey<Item> rk = ResourceKey.create(Registries.ITEM, RpgMod.id("paquet_de_cartes_brillant"));
		rarePack = Registry.register(BuiltInRegistries.ITEM, rk, new CardItem.PackItem(new Item.Properties().setId(rk).stacksTo(16)
				.component(DataComponents.TOOLTIP_STYLE, ItemRarity.EPIQUE.tooltipStyle()), true));
	}

	private static void card(List<Card> l, String id, Supplier<EntityType<?>> t, ItemRarity r) {
		l.add(new Card(id, t, r));
	}

	/** Liste construite à la première utilisation (les types de monstres du mod existent alors des deux côtés). */
	public static synchronized List<Card> all() {
		if (all != null) return all;
		ItemRarity C = ItemRarity.COMMUN, R = ItemRarity.RARE, E = ItemRarity.EPIQUE, L = ItemRarity.LEGENDAIRE;
		List<Card> l = new ArrayList<>();
		// Monstres vanilla.
		card(l, "zombie", () -> EntityTypes.ZOMBIE, C);
		card(l, "zombie_du_desert", () -> EntityTypes.HUSK, C);
		card(l, "noye", () -> EntityTypes.DROWNED, C);
		card(l, "squelette", () -> EntityTypes.SKELETON, C);
		card(l, "vagabond", () -> EntityTypes.STRAY, C);
		card(l, "embourbe", () -> EntityTypes.BOGGED, C);
		card(l, "araignee", () -> EntityTypes.SPIDER, C);
		card(l, "araignee_venimeuse", () -> EntityTypes.CAVE_SPIDER, C);
		card(l, "creeper", () -> EntityTypes.CREEPER, C);
		card(l, "slime", () -> EntityTypes.SLIME, C);
		card(l, "poisson_d_argent", () -> EntityTypes.SILVERFISH, C);
		card(l, "phantom", () -> EntityTypes.PHANTOM, C);
		card(l, "enderman", () -> EntityTypes.ENDERMAN, R);
		card(l, "sorciere", () -> EntityTypes.WITCH, R);
		card(l, "pillard", () -> EntityTypes.PILLAGER, C);
		card(l, "vindicateur", () -> EntityTypes.VINDICATOR, R);
		card(l, "evocateur", () -> EntityTypes.EVOKER, E);
		card(l, "ravageur", () -> EntityTypes.RAVAGER, E);
		card(l, "gardien", () -> EntityTypes.GUARDIAN, R);
		card(l, "grand_gardien", () -> EntityTypes.ELDER_GUARDIAN, E);
		card(l, "breeze", () -> EntityTypes.BREEZE, R);
		card(l, "cube_de_magma", () -> EntityTypes.MAGMA_CUBE, C);
		card(l, "blaze", () -> EntityTypes.BLAZE, R);
		card(l, "ghast", () -> EntityTypes.GHAST, R);
		card(l, "piglin_zombifie", () -> EntityTypes.ZOMBIFIED_PIGLIN, C);
		card(l, "brute_piglin", () -> EntityTypes.PIGLIN_BRUTE, E);
		card(l, "hoglin", () -> EntityTypes.HOGLIN, R);
		card(l, "squelette_wither", () -> EntityTypes.WITHER_SKELETON, R);
		card(l, "shulker", () -> EntityTypes.SHULKER, E);
		card(l, "warden", () -> EntityTypes.WARDEN, L);
		// Monstres du mod.
		card(l, "goule_des_marais", () -> Monsters.GOULE_DES_MARAIS, C);
		card(l, "brigand_des_steppes", () -> Monsters.BRIGAND_DES_STEPPES, C);
		card(l, "araignee_tisseuse", () -> Monsters.ARAIGNEE_TISSEUSE, C);
		card(l, "champignon_explosif", () -> Monsters.CHAMPIGNON_EXPLOSIF, C);
		card(l, "rodeur_de_jungle", () -> Monsters.RODEUR_DE_JUNGLE, R);
		card(l, "archer_sylvestre", () -> Monsters.ARCHER_SYLVESTRE, C);
		card(l, "ancien_foret_sombre", () -> Monsters.ANCIEN_FORET_SOMBRE, E);
		card(l, "momie_des_sables", () -> Monsters.MOMIE_DES_SABLES, R);
		card(l, "spectre_de_givre", () -> Monsters.SPECTRE_DE_GIVRE, R);
		card(l, "yeti", () -> Monsters.YETI, R);
		card(l, "chevalier_dechu", () -> Monsters.CHEVALIER_DECHU, R);
		card(l, "cultiste_du_neant", () -> Monsters.CULTISTE_DU_NEANT, E);
		card(l, "sorciere_des_marais", () -> Monsters.SORCIERE_DES_MARAIS, R);
		card(l, "bete_des_badlands", () -> Monsters.BETE_DES_BADLANDS, R);
		card(l, "vase_toxique", () -> Monsters.VASE_TOXIQUE, C);
		card(l, "esprit_de_braise", () -> Monsters.ESPRIT_DE_BRAISE, R);
		card(l, "araignee_des_cavernes", () -> Monsters.ARAIGNEE_DES_CAVERNES, C);
		card(l, "gobelin_voleur", () -> Monsters.GOBELIN_VOLEUR, C);
		card(l, "ogre_des_collines", () -> Monsters.OGRE_DES_COLLINES, R);
		card(l, "scorpion_geant", () -> Monsters.SCORPION_GEANT, R);
		card(l, "liche", () -> Monsters.LICHE, E);
		card(l, "pillard_des_dunes", () -> Monsters.PILLARD_DES_DUNES, C);
		// Boss de donjon.
		card(l, "roi_des_goules", () -> Monsters.ROI_DES_GOULES, E);
		card(l, "colosse_de_la_foret", () -> Monsters.COLOSSE_DE_LA_FORET, E);
		card(l, "yeti_alpha", () -> Monsters.YETI_ALPHA, E);
		card(l, "gardien_des_sables", () -> Monsters.GARDIEN_DES_SABLES, L);
		card(l, "heraut_du_neant", () -> Monsters.HERAUT_DU_NEANT, L);
		card(l, "roi_ogre", () -> Monsters.ROI_OGRE, E);
		card(l, "seigneur_des_tempetes", () -> Monsters.SEIGNEUR_DES_TEMPETES, L);
		// Bestiaire.
		for (var d : com.carlostm2.rpgmod.mob.Bestiary.DEFS) card(l, d.id(), () -> com.carlostm2.rpgmod.mob.Bestiary.type(d), d.rarity());
		card(l, "wither", () -> EntityTypes.WITHER, L);
		card(l, "dragon_de_l_end", () -> EntityTypes.ENDER_DRAGON, L);
		Map<String, Card> ids = new LinkedHashMap<>();
		Map<EntityType<?>, Card> types = new HashMap<>();
		for (Card c : l) {
			ids.put(c.id(), c);
			if (c.entity() != null) types.putIfAbsent(c.entity(), c);
		}
		byId = ids;
		byType = types;
		all = List.copyOf(l);
		return all;
	}

	public static Card byId(String id) {
		all();
		return byId.get(id);
	}

	public static Card of(EntityType<?> t) {
		all();
		return byType.get(t);
	}

	public static CardData data(Player p) {
		return ((AttachmentTarget) p).getAttachedOrElse(DATA, CardData.EMPTY);
	}

	public static int tier(int count) {
		return count >= OR ? 3 : count >= ARGENT ? 2 : count >= BRONZE ? 1 : 0;
	}

	public static String tierName(int tier) {
		return switch (tier) {
			case 3 -> "Or";
			case 2 -> "Argent";
			case 1 -> "Bronze";
			default -> "Non découverte";
		};
	}

	public static int tierColor(int tier) {
		return switch (tier) {
			case 3 -> 0xFFFFD34D;
			case 2 -> 0xFFD8DEE6;
			case 1 -> 0xFFCD7F45;
			default -> 0xFF4A4438;
		};
	}

	/** Bonus de dégâts contre ce monstre, en %. */
	public static int damagePct(int tier) {
		return switch (tier) {
			case 3 -> 12;
			case 2 -> 7;
			case 1 -> 3;
			default -> 0;
		};
	}

	/** Bonus de butin contre ce monstre, en %. */
	public static int lootPct(int tier) {
		return switch (tier) {
			case 3 -> 12;
			case 2 -> 5;
			default -> 0;
		};
	}

	public static int tierOf(Player p, EntityType<?> t) {
		Card c = of(t);
		return c == null ? 0 : tier(data(p).count(c.id()));
	}

	public static float damageMultiplier(Player p, EntityType<?> t) {
		return 1f + damagePct(tierOf(p, t)) / 100f;
	}

	public static float lootMultiplier(Player p, EntityType<?> t) {
		return 1f + lootPct(tierOf(p, t)) / 100f;
	}

	public static int score(Player p) {
		CardData d = data(p);
		int s = 0;
		for (Card c : all()) s += tier(d.count(c.id()));
		return s;
	}

	public static int milestones(int score) {
		int n = 0;
		for (int m : MILESTONES) if (score >= m) n++;
		return n;
	}

	/** Bonus de caractéristique de la collection (identique pour toutes). */
	public static int statBonus(Player p, Stat s) {
		return milestones(score(p));
	}

	// ------------------------------------------------------------------ objets

	public static ItemStack cardStack(Card c) {
		ItemStack s = new ItemStack(CARD_ITEMS.get(c.rarity()));
		s.set(CARD, c.id());
		s.set(DataComponents.ITEM_NAME, Component.translatable("item.rpgmod.carte_de", c.name()));
		return s;
	}

	public static ItemStack pack(boolean shiny) {
		return new ItemStack(shiny ? rarePack : pack);
	}

	public static List<Item> items() {
		List<Item> l = new ArrayList<>(CARD_ITEMS.values());
		l.add(pack);
		l.add(rarePack);
		return l;
	}

	/** Carte au hasard : les plus rares sont bien moins fréquentes (encore plus dans un paquet ordinaire). */
	public static Card random(RandomSource r, boolean shiny) {
		double roll = r.nextDouble();
		ItemRarity want = shiny
				? (roll < 0.06 ? ItemRarity.LEGENDAIRE : roll < 0.30 ? ItemRarity.EPIQUE : roll < 0.70 ? ItemRarity.RARE : ItemRarity.COMMUN)
				: (roll < 0.01 ? ItemRarity.LEGENDAIRE : roll < 0.08 ? ItemRarity.EPIQUE : roll < 0.33 ? ItemRarity.RARE : ItemRarity.COMMUN);
		List<Card> pool = new ArrayList<>();
		for (Card c : all()) if (c.rarity() == want) pool.add(c);
		if (pool.isEmpty()) pool = all();
		return pool.get(r.nextInt(pool.size()));
	}

	public static List<ItemStack> openPack(boolean shiny, RandomSource r) {
		List<ItemStack> out = new ArrayList<>();
		for (int i = 0; i < (shiny ? 5 : 3); i++) out.add(cardStack(random(r, shiny)));
		return out;
	}

	/** Ajoute des cartes à la collection d'un joueur. */
	public static void add(ServerPlayer p, Card c, int n) {
		CardData before = data(p);
		int oldTier = tier(before.count(c.id()));
		int oldScore = score(p);
		CardData after = before.add(c.id(), n);
		((AttachmentTarget) p).setAttached(DATA, after);
		int count = after.count(c.id()), t = tier(count);
		String next = t >= 3 ? "collection complète pour ce monstre" : count + "/" + (t == 0 ? BRONZE : t == 1 ? ARGENT : OR) + " pour " + tierName(t + 1);
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Carte ajoutée : ").withStyle(ChatFormatting.GRAY).append(c.name().copy().withStyle(st -> st.withColor(c.rarity().color)))
				.append(Component.literal(" (" + next + ")").withStyle(ChatFormatting.DARK_GRAY)));
		if (t > oldTier) {
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("★ Carte " + tierName(t) + " : +" + damagePct(t) + " % de dégâts" + (lootPct(t) > 0 ? ", +" + lootPct(t) + " % de butin" : "")
					+ " contre ce monstre.").withStyle(st -> st.withColor(tierColor(t) & 0xFFFFFF)));
			if (t == 3) com.carlostm2.rpgmod.title.Titles.count(p, "cartes_or", 1);
		}
		int newScore = score(p);
		if (milestones(newScore) > milestones(oldScore))
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✦ Palier de collection atteint : +1 à toutes les caractéristiques !").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		com.carlostm2.rpgmod.title.Titles.count(p, "cartes", n);
	}

	/** Carte lâchée par un monstre tué (rare ; plus fréquente sur les boss). */
	public static ItemStack rollDrop(EntityType<?> type, boolean boss, double luck, RandomSource r) {
		Card c = of(type);
		if (c == null) return ItemStack.EMPTY;
		double base = boss ? 0.35 : switch (c.rarity()) {
			case COMMUN -> 0.008;
			case RARE -> 0.012;
			case EPIQUE -> 0.03;
			default -> 0.08;
		};
		return r.nextDouble() < base * (1 + luck / 150) ? cardStack(c) : ItemStack.EMPTY;
	}
}
