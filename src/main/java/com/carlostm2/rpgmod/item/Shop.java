package com.carlostm2.rpgmod.item;

import com.carlostm2.rpgmod.prof.Recipes;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.ToIntFunction;

/**
 * Boutique des marchands : les villageois et marchands ambulants vendent potions, matériaux de base et
 * sacoches d'équipement contre la monnaie de la bourse, et rachètent l'équipement.
 */
public final class Shop {
	public interface Giver {
		ItemStack give(ServerPlayer p, RandomSource r);
	}

	public record Offer(String id, String name, String desc, ToIntFunction<Player> price, Function<Player, ItemStack> icon, Giver give) {
	}

	private static final List<Offer> OFFERS = new ArrayList<>();

	private Shop() {
	}

	public static List<Offer> offers() {
		if (OFFERS.isEmpty()) build();
		return OFFERS;
	}

	private static void simple(String id, String name, Item item, int count, int price) {
		OFFERS.add(new Offer(id, name + (count > 1 ? " x" + count : ""), "", p -> price, p -> new ItemStack(item),
				(p, r) -> new ItemStack(item, count)));
	}

	private static com.carlostm2.rpgmod.prof.Tools.Tool toolFor(Player p, com.carlostm2.rpgmod.prof.Profession prof) {
		int lv = com.carlostm2.rpgmod.rpg.RpgAttachments.get(p).level();
		com.carlostm2.rpgmod.prof.Tools.Tool best = null;
		for (var t : com.carlostm2.rpgmod.prof.Tools.ALL)
			if (t.prof() == prof && t.tier() != com.carlostm2.rpgmod.prof.Tools.Tier.PRIMORDIAL && (best == null || t.tier().level <= lv && t.tier().level > best.tier().level)) best = t;
		return best;
	}

	private static int toolPrice(com.carlostm2.rpgmod.prof.Tools.Tier t) {
		return new int[]{250, 2500, 9000, 30000, 90000, 220000}[t.ordinal()];
	}

	private static void build() {
		List<Item> pot = Recipes.POTIONS;
		// Ordre de Recipes : soin mineure, mana mineure, force, vitesse, soin, mana, soin majeure, mana majeure.
		int[] prices = {40, 40, 300, 300, 200, 200, 800, 800};
		for (int i = 0; i < pot.size() && i < prices.length; i++) {
			simple("potion_" + i, new ItemStack(pot.get(i)).getHoverName().getString(), pot.get(i), 1, prices[i]);
		}
		simple("fiole", "Fiole vide", Items.GLASS_BOTTLE, 4, 10);
		simple("herbe", "Herbe médicinale", Materials.item(Material.HERBE_MEDICINALE), 4, 40);
		simple("bois", "Bois ancien", Materials.item(Material.BOIS_ANCIEN), 2, 40);
		simple("soie", "Soie tisseuse", Materials.item(Material.SOIE_TISSEUSE), 2, 40);
		simple("fer", "Lingot de fer", Items.IRON_INGOT, 3, 60);
		simple("or", "Lingot d'or", Items.GOLD_INGOT, 2, 150);
		// Outils de métier : on reçoit le meilleur palier accessible à son niveau (prix selon le palier).
		for (com.carlostm2.rpgmod.prof.Profession prof : new com.carlostm2.rpgmod.prof.Profession[]{com.carlostm2.rpgmod.prof.Profession.MINEUR,
				com.carlostm2.rpgmod.prof.Profession.BUCHERON, com.carlostm2.rpgmod.prof.Profession.FERMIER, com.carlostm2.rpgmod.prof.Profession.PECHEUR}) {
			OFFERS.add(new Offer("outil_" + prof.name().toLowerCase(), "Outil de " + prof.displayName.toLowerCase(),
					"Meilleur palier pour ton niveau : plus de matériaux de métier récoltés.", p -> toolPrice(toolFor(p, prof).tier()),
					p -> new ItemStack(toolFor(p, prof).item()), (p, r) -> new ItemStack(toolFor(p, prof).item())));
		}
		String[] bosses = {"Sceau : Roi des goules", "Sceau : Colosse de la forêt", "Sceau : Yéti alpha", "Sceau : Roi ogre"};
		// Prix calés sur ≈ 20 min de chasse au niveau du boss (voir la bible, « Économie »).
		int[] bossPrice = {900, 8000, 25000, 2500};
		for (int i = 0; i < com.carlostm2.rpgmod.mob.Monsters.SCEAUX.size(); i++) {
			Item seal = com.carlostm2.rpgmod.mob.Monsters.SCEAUX.get(i);
			int price = bossPrice[i];
			OFFERS.add(new Offer("sceau_" + i, bosses[i], "Invoque un boss à ton niveau (minimum " + ((SummonSealItem) seal).minLevel + ").",
					p -> price, p -> new ItemStack(seal), (p, r) -> new ItemStack(seal)));
		}
		for (com.carlostm2.rpgmod.dungeon.Dungeon d : com.carlostm2.rpgmod.dungeon.Dungeons.all()) {
			if (d.story()) continue;
			int price = 200 + d.level() * d.level() * 2;
			OFFERS.add(new Offer("cle_" + d.id(), "Clé : " + d.name(), "Donjon de niveau " + d.level() + ". Entre avec les joueurs à 10 blocs.",
					p -> price, p -> com.carlostm2.rpgmod.dungeon.Dungeons.keyStack(d.id()), (p, r) -> com.carlostm2.rpgmod.dungeon.Dungeons.keyStack(d.id())));
		}
		OFFERS.add(new Offer("sceau_de_la_tour", "Sceau de la Tour", "Réutilisable. Ouvre la Tour (100 étages), puis les Abysses après le 50e.",
				p -> 1000, p -> new ItemStack(com.carlostm2.rpgmod.tower.Towers.SCEAU_DE_LA_TOUR), (p, r) -> new ItemStack(com.carlostm2.rpgmod.tower.Towers.SCEAU_DE_LA_TOUR)));
		for (com.carlostm2.rpgmod.raid.Raid rd : com.carlostm2.rpgmod.raid.Raids.all()) {
			int price = 2000 + rd.level() * rd.level() * 6;
			OFFERS.add(new Offer("raid_" + rd.id(), "Sceau de raid : " + rd.name(), "Raid de niveau " + rd.level() + " : " + rd.waves()
					+ " vagues puis deux boss. Entre avec les joueurs à 10 blocs.",
					p -> price, p -> com.carlostm2.rpgmod.raid.Raids.keyStack(rd.id()), (p, r) -> com.carlostm2.rpgmod.raid.Raids.keyStack(rd.id())));
		}
		for (var k : new com.carlostm2.rpgmod.mount.Mounts.Kind[]{com.carlostm2.rpgmod.mount.Mounts.Kind.CHEVAL_DE_TRAIT,
				com.carlostm2.rpgmod.mount.Mounts.Kind.CHAMEAU_DES_DUNES, com.carlostm2.rpgmod.mount.Mounts.Kind.DESTRIER}) {
			int price = switch (k) {
				// Première monture en ≈ 40 min de jeu, les suivantes en ≈ 1 h à leur niveau.
				case CHEVAL_DE_TRAIT -> 600;
				case CHAMEAU_DES_DUNES -> 5000;
				default -> 20000;
			};
			OFFERS.add(new Offer("monture_" + k.id, "Sifflet : " + k.displayName, "Monture de niveau " + k.level + ". Les plus rapides se trouvent "
					+ "dans les donjons, les raids et les ruines.", p -> price, p -> com.carlostm2.rpgmod.mount.Mounts.whistle(k),
					(p, r) -> com.carlostm2.rpgmod.mount.Mounts.whistle(k)));
		}
		// Objets insolites de l'aventurier.
		for (Object[] c : new Object[][]{{Curios.GRAPPIN, "Grappin", "Tire vers le bloc visé (24 blocs). Recharge 3 s.", 400},
				{Curios.LANTERNE_SPECTRALE, "Lanterne spectrale", "Fait luire les créatures à 32 blocs pendant 15 s.", 900},
				{Curios.CLOCHE_DU_VOYAGEUR, "Cloche du voyageur", "Après 4 s immobile, ramène au point d'apparition du monde. Recharge 10 min.", 1500},
				{Curios.PIERRE_DE_RAPPEL, "Pierre de rappel", "Ramène au lieu de ta dernière mort (usage unique).", 250},
				{Curios.AIMANT_A_BUTIN, "Aimant à butin", "Activé, attire les objets au sol à 7 blocs.", 1200},
				{Treasure.CARTE_AU_TRESOR, "Carte au trésor", "Enterre un coffre à 80-160 blocs ; suis la croix, déterre-le (butin ×3 de ton niveau).", 2500},
				{Treasure.FIOLE_D_ETOILE, "Fiole d'étoile", "Rend tout le mana et donne Vision nocturne 3 min.", 300},
				{Treasure.LONGUE_VUE, "Longue-vue", "Fait luire les monstres à 64 blocs dans la direction visée.", 1800},
				{Treasure.BAGUETTE_DE_SOURCIER, "Baguette de sourcier", "Révèle les minerais à 8 blocs autour de toi. Recharge 15 s.", 1400},
				{Storage.SAC_DE_TOILE, "Sac de toile", "Sac à dos de 18 places, 1 module. Clic droit : ouvrir ; accroupi : options.", 800},
				{Storage.SAC_DE_VOYAGEUR, "Sac de voyageur", "Sac à dos de 27 places, 2 modules. Clic droit : ouvrir ; accroupi : options.", 2500},
				{Storage.SAC_D_AVENTURIER, "Sac d'aventurier", "Grand sac de 45 places, 3 modules. Clic droit : ouvrir ; accroupi : options.", 15000},
				{Storage.MODULE_AGRANDISSEMENT, "Module : Agrandissement", "+1 rangée de 9 places (jusqu'à 6). Accroupi + clic droit avec le sac, module en main gauche.", 3000},
				{Storage.MODULE_COLLECTE, "Module : Collecte", "Range seul dans le sac les objets déjà présents dedans (hors barre rapide).", 4000},
				{Storage.MODULE_LIEN_D_AME, "Module : Lien d'âme", "Le sac reste avec toi à la mort.", 6000},
				{Storage.MODULE_TRI, "Module : Tri", "Regroupe et trie le contenu à chaque fermeture.", 1500},
				{com.carlostm2.rpgmod.quest.QuestNpcs.BOUSSOLE, "Boussole de quête", "Clic droit : l'aiguille pointe vers le donneur de quêtes le plus proche (crieur, aubergiste, Ysolde).", 300},
				{Consumables.FOYER, "Pierre de foyer", "Réutilisable. Accroupi + clic droit : fixer ton foyer ; clic droit : y retourner (3 s immobile, recharge 10 min).", 2000},
				{Consumables.RETOUR, "Parchemin de retour", "Après 3 s immobile, ramène à la capitale la plus proche. Recharge 30 s.", 150},
				{Consumables.GROUPE, "Parchemin de groupe", "Après 3 s immobile, téléporte auprès du chef de ton groupe.", 250},
				{com.carlostm2.rpgmod.world.UtilityBlocks.ETABLI.asItem(), "Établi d'artisan", "À poser chez toi : ouvre l'onglet Métiers (fabrication).", 600},
				{com.carlostm2.rpgmod.world.UtilityBlocks.PIERRE.asItem(), "Pierre de voyage", "Mène aux capitales déjà découvertes (50 cuivre le voyage).", 5000},
				{com.carlostm2.rpgmod.world.UtilityBlocks.AUTEL.asItem(), "Autel des runes", "Grave des runes de forgemagie, de purification et exotiques à partir de matériaux.", 4000},
				{com.carlostm2.rpgmod.world.UtilityBlocks.COFFRE.asItem(), "Coffre de guilde", "Ouvre le coffre commun de ta guilde.", 3000},
				{Pets.OEUF_MYSTERE, "Œuf mystère", "Éclot en un familier au hasard (commun à légendaire) qui flotte à ton épaule et donne des caractéristiques.", 8000}}) {
			Item it = (Item) c[0];
			int price = (int) c[3];
			OFFERS.add(new Offer("insolite_" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(it).getPath(), (String) c[1], (String) c[2], p -> price,
					p -> new ItemStack(it), (p, r) -> new ItemStack(it)));
		}
		OFFERS.add(new Offer("sceau_blizzard", "Sceau de raid : Le Cœur gelé — Blizzard", "Variante du raid (niveau 75) : rafales de givre, seuls les piliers protègent. Coffret en plus et titre à la clé.",
				p -> 1500 + 75 * 75 * 6, p -> com.carlostm2.rpgmod.raid.Raids.blizzardKey(), (p, r) -> com.carlostm2.rpgmod.raid.Raids.blizzardKey()));
		OFFERS.add(new Offer("paquet_de_cartes", "Paquet de cartes", "3 cartes de monstres pour ta collection.", p -> 1200,
				p -> com.carlostm2.rpgmod.card.Cards.pack(false), (p, r) -> com.carlostm2.rpgmod.card.Cards.pack(false)));
		OFFERS.add(new Offer("paquet_de_cartes_brillant", "Paquet de cartes brillant", "5 cartes, bien plus de chances d'en avoir des rares.", p -> 9000,
				p -> com.carlostm2.rpgmod.card.Cards.pack(true), (p, r) -> com.carlostm2.rpgmod.card.Cards.pack(true)));
		OFFERS.add(new Offer("boussole_celeste", "Boussole céleste", "Réutilisable. Ouvre le chemin de l'Archipel céleste (niveau " + com.carlostm2.rpgmod.world.Archipel.MIN_LEVEL + ").",
				p -> 20000, p -> new ItemStack(com.carlostm2.rpgmod.world.Archipel.BOUSSOLE), (p, r) -> new ItemStack(com.carlostm2.rpgmod.world.Archipel.BOUSSOLE)));
		OFFERS.add(new Offer("sceau_des_profondeurs", "Sceau des profondeurs", "Ouvre les Abysses profondes (niveau 185) : gouffre de sculk, cavernes de cristal, fournaise abyssale, monstres 185 à 200 et l'Engloutisseur.",
				p -> 600000, p -> new ItemStack(com.carlostm2.rpgmod.world.AbyssesProfondes.CLE), (p, r) -> new ItemStack(com.carlostm2.rpgmod.world.AbyssesProfondes.CLE)));
		OFFERS.add(new Offer("cle_du_crepuscule", "Clé du crépuscule", "Ouvre le Royaume des Ombres (niveau 150) : forêt d'ébène, marais des âmes, plaines de cendres, monstres 150 à 185.",
				p -> 300000, p -> new ItemStack(com.carlostm2.rpgmod.world.RoyaumeOmbres.CLE), (p, r) -> new ItemStack(com.carlostm2.rpgmod.world.RoyaumeOmbres.CLE)));
		OFFERS.add(new Offer("orbe_elementaire", "Orbe élémentaire", "Ouvre le passage vers le Plan élémentaire (niveau 100) : îles du feu, de la glace, de la terre et du ciel, monstres 100 à 150.",
				p -> 120000, p -> new ItemStack(com.carlostm2.rpgmod.world.PlanElementaire.ORBE), (p, r) -> new ItemStack(com.carlostm2.rpgmod.world.PlanElementaire.ORBE)));
		OFFERS.add(new Offer("pierre_element", "Pierre de réharmonisation", "Efface ton élément pour en choisir un autre.",
				p -> 500, p -> new ItemStack(Economy.PIERRE_ELEMENT), (p, r) -> new ItemStack(Economy.PIERRE_ELEMENT)));
		OFFERS.add(new Offer("sceau_renaissance", "Sceau de renaissance", "Change de classe en repartant au niveau 1 (tu gardes tes objets, quêtes, métiers et titres).",
				p -> 2000, p -> new ItemStack(Economy.SCEAU_RENAISSANCE), (p, r) -> new ItemStack(Economy.SCEAU_RENAISSANCE)));
		OFFERS.add(new Offer("sacoche", "Sacoche d'aventurier", "Une arme, une armure ou un bijou de ton niveau, rareté au hasard.",
				p -> 100 + RpgAttachments.get(p).level() * RpgAttachments.get(p).level() * 6,
				p -> new ItemStack(Items.BUNDLE),
				(p, r) -> {
					int lvl = Math.max(1, Math.min(com.carlostm2.rpgmod.kingdom.CityProgress.unlockedFor(p.level().getServer(),
							com.carlostm2.rpgmod.kingdom.Growth.Plot.ETAL),
							Math.min(com.carlostm2.rpgmod.rpg.Progression.MAX_LEVEL, RpgAttachments.get(p).level() + r.nextInt(5) - 2)));
					ItemRarity rarity = Loot.rollRarity(r, lvl, 0);
					float k = r.nextFloat();
					if (k < 0.2f) return FreeGear.armor(r.nextInt(4), lvl, rarity, r);
					if (k < 0.4f) {
						ArmorSet set = Loot.randomSet(lvl, r, s -> !s.armorPieces().isEmpty());
						List<Integer> pcs = set.armorPieces();
						return Equipment.createArmor(set, pcs.get(r.nextInt(pcs.size())), lvl, rarity, r);
					}
					if (k < 0.7f) {
						List<Item> j = Equipment.allJewels();
						return Equipment.createJewel(j.get(r.nextInt(j.size())), lvl, rarity, r);
					}
					return RpgItems.create(com.carlostm2.rpgmod.prof.Recipes.classWeapon(p), lvl, rarity, r);
				}));
	}

	/** Un villageois ou un marchand ambulant à moins de 8 blocs. */
	/** Prix réellement payé (remise de réputation comprise) : le même pour l'affichage et pour l'achat. */
	public static int effectivePrice(net.minecraft.world.entity.player.Player p, Offer o) {
		int base = o.price().applyAsInt(p);
		float off = com.carlostm2.rpgmod.kingdom.Kingdoms.discount(p);
		return off <= 0 ? base : Math.max(1, Math.round(base * (1 - off)));
	}

	public static boolean nearMerchant(Player p) {
		AABB box = p.getBoundingBox().inflate(8);
		return !p.level().getEntitiesOfClass(LivingEntity.class, box,
				e -> e.getType() == EntityTypes.VILLAGER || e.getType() == EntityTypes.WANDERING_TRADER).isEmpty();
	}

	public static void handle(ServerPlayer p, String id) {
		if (!nearMerchant(p)) {
			p.sendOverlayMessage(Component.literal("Il faut être près d'un villageois ou d'un marchand ambulant.").withStyle(ChatFormatting.RED));
			return;
		}
		if (id.equals("vendre")) {
			ItemStack held = p.getMainHandItem();
			int price = Economy.value(held);
			if (price <= 0) {
				p.sendOverlayMessage(Component.literal("Tiens en main un objet RPG pour le vendre.").withStyle(ChatFormatting.RED));
				return;
			}
			Component name = held.getHoverName();
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			Economy.give(p, price);
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Vendu ").withStyle(ChatFormatting.GRAY).append(name)
					.append(Component.literal(" pour " + Economy.format(price)).withStyle(ChatFormatting.GOLD)));
			return;
		}
		for (Offer o : offers()) {
			if (!o.id().equals(id)) continue;
			int price = effectivePrice(p, o);
			int purse = Economy.purse(p);
			if (purse < price) {
				p.sendOverlayMessage(Component.literal("Pas assez d'argent : il faut " + Economy.format(price) + ".").withStyle(ChatFormatting.RED));
				return;
			}
			Economy.setPurse(p, purse - price);
			ItemStack st = o.give().give(p, p.getRandom());
			Component name = st.getHoverName();
			if (!p.getInventory().add(st) && !st.isEmpty()) p.spawnAtLocation(p.level(), st);
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Acheté : ").withStyle(ChatFormatting.GRAY).append(name)
					.append(Component.literal(" (-" + Economy.format(price) + ")").withStyle(ChatFormatting.GOLD)));
			p.level().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8f, 1.4f);
			return;
		}
	}
}
