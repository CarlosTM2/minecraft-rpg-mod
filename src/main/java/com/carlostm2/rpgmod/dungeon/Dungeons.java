package com.carlostm2.rpgmod.dungeon;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.item.ItemRarity;
import com.carlostm2.rpgmod.mob.Monsters;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Les donjons : 5 liés à l'histoire (avec les grands boss) et 5 indépendants (avec un chef géant).
 * Chaque partie est construite à la demande dans une zone isolée et nettoyée à la fin.
 */
public final class Dungeons {
	public static final String MOB_TAG = "rpgmod_donjon";
	public static final String ELITE_TAG = "rpgmod_elite";
	private static final int BASE = 4_000_000, Y = 290;

	private static final Map<String, Dungeon> DEFS = new LinkedHashMap<>();
	private static final Map<String, Item> KEYS = new LinkedHashMap<>();
	private static final List<DungeonInstance> RUNNING = new ArrayList<>();
	private static int nextSlot;

	private Dungeons() {
	}

	/** Créature du bestiaire (enregistrée dans le registre des entités sous rpgmod:id). */
	@SuppressWarnings("unchecked")
	private static java.util.function.Supplier<net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.Mob>> bestiary(String id) {
		return () -> (net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.Mob>) net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
				.getValue(com.carlostm2.rpgmod.RpgMod.id(id));
	}

	@SafeVarargs
	private static List<Supplier<EntityType<? extends Mob>>> mobs(Supplier<EntityType<? extends Mob>>... m) {
		return List.of(m);
	}

	private static void def(Dungeon d) {
		DEFS.put(d.id(), d);
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, RpgMod.id("cle_" + d.id()));
		KEYS.put(d.id(), Registry.register(BuiltInRegistries.ITEM, key, new DungeonKeyItem(new Item.Properties().setId(key).stacksTo(16)
				.component(DataComponents.TOOLTIP_STYLE, (d.story() ? ItemRarity.LEGENDAIRE : ItemRarity.EPIQUE).tooltipStyle()), d.id())));
	}

	public static void init() {
		// Coffres secrets des donjons : annoncés au groupe à la première ouverture.
		net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, lvl, hand, hit) -> {
			if (!lvl.isClientSide() && player instanceof ServerPlayer sp) {
				DungeonInstance inst = instanceOf(sp);
				if (inst != null) inst.secretOpened(sp, hit.getBlockPos());
			}
			return net.minecraft.world.InteractionResult.PASS;
		});
		// ---------------- Donjons de l'histoire
		def(new Dungeon("crypte_des_marais", "Crypte des marais", 18, true,
				new Dungeon.Theme(Blocks.MOSSY_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.MUD_BRICKS, Blocks.STONE_BRICKS, Blocks.SHROOMLIGHT, Blocks.COBWEB, 0x6B8E23),
				3, mobs(() -> Monsters.GOULE_DES_MARAIS, () -> EntityTypes.ZOMBIE, () -> Monsters.ARAIGNEE_TISSEUSE),
				() -> Monsters.ROI_DES_GOULES, "Le Roi des goules",
				"L'air pue la vase et la mort. Quelque part en dessous, une couronne pulse d'une lueur noire."));
		def(new Dungeon("racines_de_l_ancien", "Racines de l'Ancien", 46, true,
				new Dungeon.Theme(Blocks.DARK_OAK_LOG, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.ROOTED_DIRT, Blocks.DARK_OAK_PLANKS, Blocks.OCHRE_FROGLIGHT, Blocks.FERN, 0x6E4B2A),
				4, mobs(() -> Monsters.RODEUR_DE_JUNGLE, () -> Monsters.ANCIEN_FORET_SOMBRE, () -> Monsters.ARCHER_SYLVESTRE),
				() -> Monsters.COLOSSE_DE_LA_FORET, "Le Colosse de la forêt",
				"Les racines se tordent autour de vous comme des serpents. Le cœur de l'arbre bat lentement, très lentement."));
		def(new Dungeon("tombeau_des_sables", "Tombeau des sables", 66, true,
				new Dungeon.Theme(Blocks.CUT_SANDSTONE, Blocks.CHISELED_SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.SANDSTONE, Blocks.GLOWSTONE, Blocks.DEAD_BUSH, 0xE1C16E),
				4, mobs(() -> Monsters.MOMIE_DES_SABLES, () -> Monsters.BRIGAND_DES_STEPPES, () -> EntityTypes.HUSK),
				() -> Monsters.GARDIEN_DES_SABLES, "Le Gardien des sables",
				"Des hiéroglyphes couvrent les murs. Ils racontent un serment : garder l'Éclat de Feu jusqu'à la fin des temps."));
		def(new Dungeon("glacier_hurlant", "Glacier hurlant", 86, true,
				new Dungeon.Theme(Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.SNOW_BLOCK, Blocks.PACKED_ICE, Blocks.SEA_LANTERN, Blocks.SNOW, 0x9BD7F0),
				4, mobs(() -> Monsters.YETI, () -> Monsters.SPECTRE_DE_GIVRE, () -> EntityTypes.STRAY),
				() -> Monsters.YETI_ALPHA, "Le Yéti alpha",
				"Le vent hurle entre les parois de glace. Chaque souffle vous gèle un peu plus les os."));
		def(new Dungeon("citadelle_du_neant", "Citadelle du Néant", 98, true,
				new Dungeon.Theme(Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CRYING_OBSIDIAN, Blocks.OBSIDIAN, Blocks.BLACKSTONE, Blocks.END_ROD, Blocks.SCULK, 0x6C3483),
				5, mobs(() -> Monsters.SPECTRE_DE_GIVRE, () -> Monsters.ANCIEN_FORET_SOMBRE, () -> EntityTypes.ENDERMAN, () -> Monsters.GOULE_DES_MARAIS),
				() -> Monsters.HERAUT_DU_NEANT, "Le Héraut du Néant",
				"Le silence est total. Les murs pleurent des larmes violettes. Une voix murmure votre nom."));
		// ---------------- Donjons indépendants
		def(new Dungeon("mine_abandonnee", "Mine abandonnée", 12, false,
				new Dungeon.Theme(Blocks.DEEPSLATE_BRICKS, Blocks.OAK_LOG, Blocks.COBBLED_DEEPSLATE, Blocks.OAK_PLANKS, Blocks.LANTERN, Blocks.COBWEB, 0x7F8C8D),
				3, mobs(() -> Monsters.ARAIGNEE_TISSEUSE, () -> EntityTypes.SPIDER, () -> EntityTypes.SKELETON),
				() -> Monsters.ARAIGNEE_TISSEUSE, "La Reine tisseuse",
				"Des rails rouillés s'enfoncent dans le noir. Partout, des toiles épaisses comme des draps."));
		def(new Dungeon("repaire_des_brigands", "Repaire des brigands", 28, false,
				new Dungeon.Theme(Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_LOG, Blocks.COARSE_DIRT, Blocks.SPRUCE_PLANKS, Blocks.LANTERN, Blocks.BARREL, 0x8B5A2B),
				3, mobs(() -> Monsters.BRIGAND_DES_STEPPES, () -> Monsters.ARCHER_SYLVESTRE),
				() -> Monsters.BRIGAND_DES_STEPPES, "Varek le Borgne",
				"Des tonneaux de butin, des armes partout… et des rires qui se taisent quand vous entrez."));
		def(new Dungeon("ruines_de_la_jungle", "Ruines de la jungle", 45, false,
				new Dungeon.Theme(Blocks.MOSSY_COBBLESTONE, Blocks.CHISELED_STONE_BRICKS, Blocks.MOSS_BLOCK, Blocks.MOSSY_STONE_BRICKS, Blocks.GLOWSTONE, Blocks.FERN, 0x27AE60),
				4, mobs(() -> Monsters.RODEUR_DE_JUNGLE, () -> Monsters.ARCHER_SYLVESTRE, () -> EntityTypes.SPIDER),
				() -> Monsters.RODEUR_DE_JUNGLE, "Le Rôdeur alpha",
				"La jungle a avalé le temple. Des yeux brillent entre les lianes."));
		def(new Dungeon("caverne_de_cristal", "Caverne de cristal", 62, false,
				new Dungeon.Theme(Blocks.CALCITE, Blocks.AMETHYST_BLOCK, Blocks.SMOOTH_BASALT, Blocks.CALCITE, Blocks.SEA_LANTERN, Blocks.AMETHYST_CLUSTER, 0xA569BD),
				4, mobs(() -> Monsters.SPECTRE_DE_GIVRE, () -> EntityTypes.SKELETON, () -> Monsters.ARAIGNEE_TISSEUSE),
				() -> Monsters.SPECTRE_DE_GIVRE, "Le Spectre de cristal",
				"Les cristaux chantent quand on les frôle. Le froid, lui, ne chante pas."));
		def(new Dungeon("temple_englouti", "Temple englouti", 76, false,
				new Dungeon.Theme(Blocks.PRISMARINE_BRICKS, Blocks.DARK_PRISMARINE, Blocks.PRISMARINE, Blocks.PRISMARINE_BRICKS, Blocks.SEA_LANTERN, Blocks.SEA_PICKLE, 0x16A085),
				4, mobs(() -> EntityTypes.DROWNED, () -> Monsters.GOULE_DES_MARAIS, () -> Monsters.SPECTRE_DE_GIVRE),
				() -> Monsters.ROI_DES_GOULES, "Le Prêtre noyé",
				"L'eau s'est retirée, mais l'odeur de la mer est restée. Les statues ont toutes les yeux ouverts."));
		// ---------------- Donjons des Seuils (100 → 200), peuplés des créatures des nouveaux mondes
		def(new Dungeon("sanctuaire_des_quatre_vents", "Sanctuaire des Quatre Vents", 125, false,
				new Dungeon.Theme(Blocks.SMOOTH_QUARTZ, Blocks.CHISELED_QUARTZ_BLOCK, Blocks.CALCITE, Blocks.QUARTZ_BRICKS, Blocks.END_ROD, Blocks.AMETHYST_CLUSTER, 0xC9A0FF),
				5, mobs(bestiary("salamandre_ardente"), bestiary("sentinelle_de_givre"), bestiary("druide_corrompu"), bestiary("harpie_celeste")),
				bestiary("djinn_des_vents"), "Zéphyr, le Djinn des Quatre Vents",
				"Quatre autels, quatre souffles : le feu, la glace, la terre et le ciel. Au centre, le vent s'est fait chair."));
		def(new Dungeon("cathedrale_du_crepuscule", "Cathédrale du Crépuscule", 168, false,
				new Dungeon.Theme(Blocks.DEEPSLATE_TILES, Blocks.CRYING_OBSIDIAN, Blocks.POLISHED_BLACKSTONE, Blocks.DEEPSLATE_BRICKS, Blocks.SOUL_LANTERN, Blocks.SCULK_VEIN, 0x4A2A6A),
				5, mobs(bestiary("molosse_d_ombre"), bestiary("assassin_crepusculaire"), bestiary("ame_dechiree"), bestiary("pretre_du_crepuscule")),
				bestiary("chevalier_cendreux"), "Le Grand Inquisiteur cendreux",
				"Les vitraux sont noirs. On chante encore, quelque part, une messe pour un soleil mort."));
		def(new Dungeon("coeur_de_l_abime", "Cœur de l'Abîme", 195, false,
				new Dungeon.Theme(Blocks.SCULK, Blocks.REINFORCED_DEEPSLATE, Blocks.DEEPSLATE_TILES, Blocks.SCULK, Blocks.OCHRE_FROGLIGHT, Blocks.SCULK_SENSOR, 0x0B3A44),
				6, mobs(bestiary("traqueur_du_sculk"), bestiary("sentinelle_du_gouffre"), bestiary("oracle_prismatique"), bestiary("demon_des_profondeurs")),
				bestiary("colosse_d_amethyste"), "Le Colosse au cœur battant",
				"Le sol palpite. Chaque pas résonne jusqu'au centre, où quelque chose d'énorme écoute."));

		ServerTickEvents.END_SERVER_TICK.register(Dungeons::tick);
		// Le wagon de la mine ne se casse pas et ne se monte pas.
		net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register((pl, lv, hand, e, hit) ->
				e.entityTags().contains(MineEvent.WAGON_TAG) ? net.minecraft.world.InteractionResult.FAIL : net.minecraft.world.InteractionResult.PASS);
		net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.register((pl, lv, hand, e, hit) ->
				e.entityTags().contains(MineEvent.WAGON_TAG) ? net.minecraft.world.InteractionResult.FAIL : net.minecraft.world.InteractionResult.PASS);
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			RUNNING.clear();
			com.carlostm2.rpgmod.world.InstanceSlots.clear();
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> rescue(handler.getPlayer()));
		// Mort dans un donjon : on réapparaît à son entrée.
		net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			for (DungeonInstance d : RUNNING) if (d.respawn(newPlayer)) return;
		});
	}

	public static List<Dungeon> all() {
		return List.copyOf(DEFS.values());
	}

	/** Élément dominant de chaque donjon (null = donjon neutre). */
	private static final Map<String, com.carlostm2.rpgmod.rpg.Element> DOMINANT = Map.of(
			"crypte_des_marais", com.carlostm2.rpgmod.rpg.Element.EAU,
			"racines_de_l_ancien", com.carlostm2.rpgmod.rpg.Element.TERRE,
			"tombeau_des_sables", com.carlostm2.rpgmod.rpg.Element.FEU,
			"glacier_hurlant", com.carlostm2.rpgmod.rpg.Element.VENT,
			"citadelle_du_neant", com.carlostm2.rpgmod.rpg.Element.OMBRE,
			"mine_abandonnee", com.carlostm2.rpgmod.rpg.Element.TERRE,
			"ruines_de_la_jungle", com.carlostm2.rpgmod.rpg.Element.FOUDRE,
			"caverne_de_cristal", com.carlostm2.rpgmod.rpg.Element.LUMIERE,
			"temple_englouti", com.carlostm2.rpgmod.rpg.Element.EAU);

	public static com.carlostm2.rpgmod.rpg.Element dominant(String id) {
		return DOMINANT.get(id);
	}

	public static Dungeon get(String id) {
		return DEFS.get(id);
	}

	public static List<Item> keys() {
		return List.copyOf(KEYS.values());
	}

	public static ItemStack keyStack(String id) {
		Item k = KEYS.get(id);
		return k == null ? ItemStack.EMPTY : new ItemStack(k);
	}

	/** Partie dont le joueur fait partie (même s'il est mort ou ailleurs). */
	public static DungeonInstance partyOf(ServerPlayer p) {
		for (DungeonInstance d : RUNNING) if (d.party.contains(p.getUUID())) return d;
		return null;
	}

	public static DungeonInstance instanceOf(ServerPlayer p) {
		for (DungeonInstance d : RUNNING) if (d.party.contains(p.getUUID()) && d.contains(p)) return d;
		return null;
	}

	/** Lance une partie pour le joueur et ses compagnons à moins de 10 blocs. */
	public static boolean start(ServerPlayer p, String id) {
		Dungeon d = DEFS.get(id);
		if (d == null) return false;
		return start(p, d, null);
	}

	/** Joueurs en cours de départ (chantier pas encore prêt) : pas de second départ en parallèle. */
	static final java.util.Set<java.util.UUID> PENDING = new java.util.HashSet<>();

	static {
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s -> PENDING.clear());
	}

	/** Départ avec une clé : la clé n'est perdue que si le groupe entre vraiment ; sinon elle est rendue. */
	public static boolean startWithKey(ServerPlayer p, String id, net.minecraft.world.item.ItemStack key) {
		Dungeon d = DEFS.get(id);
		if (d == null || !start(p, d, null)) return false;
		if (com.carlostm2.rpgmod.party.ReadyCheck.pending(p)) {
			com.carlostm2.rpgmod.party.ReadyCheck.attachKey(p, key);
			return true;
		}
		attachRefundKey(p, key);
		return true;
	}

	/** La clé du départ est rendue si personne n'entre dans le donjon le plus récent. */
	public static void attachRefundKey(ServerPlayer p, net.minecraft.world.item.ItemStack key) {
		if (RUNNING.isEmpty()) return;
		DungeonInstance inst = RUNNING.get(RUNNING.size() - 1);
		inst.refundKey = key.copyWithCount(1);
		inst.initiator = p.getUUID();
	}

	/** Lance une partie d'un donjon quelconque (aussi ceux des portails) ; {@code onWin} est appelé à la victoire. */
	public static boolean start(ServerPlayer p, Dungeon d, Runnable onWin) {
		if (instanceOf(p) != null || PENDING.contains(p.getUUID())) {
			p.sendOverlayMessage(Component.literal("Tu es déjà dans un donjon (ou en route).").withStyle(ChatFormatting.RED));
			return false;
		}
		if (com.carlostm2.rpgmod.tower.Towers.instanceOf(p) != null) {
			p.sendOverlayMessage(Component.literal("Impossible depuis la Tour.").withStyle(ChatFormatting.RED));
			return false;
		}
		if (RpgAttachments.get(p).level() < d.level() - 5) {
			p.sendOverlayMessage(Component.literal("Niveau " + (d.level() - 5) + " requis pour ce donjon.").withStyle(ChatFormatting.RED));
			return false;
		}
		// En groupe : préparation (prêt / je passe) avant le vrai départ.
		if (com.carlostm2.rpgmod.party.ReadyCheck.needed(p)) {
			if (com.carlostm2.rpgmod.party.ReadyCheck.pending(p)) {
				p.sendOverlayMessage(Component.literal("Une préparation est déjà en cours.").withStyle(ChatFormatting.RED));
				return false;
			}
			com.carlostm2.rpgmod.party.ReadyCheck.begin(p, d, onWin);
			return true;
		}
		if (com.carlostm2.rpgmod.raid.Raids.instanceOf(p) != null) {
			p.sendOverlayMessage(Component.literal("Tu es déjà dans un raid.").withStyle(ChatFormatting.RED));
			return false;
		}
		// Dimension dédiée « rpgmod:donjons » ; en secours, loin dans l'overworld.
		ServerLevel dim = com.carlostm2.rpgmod.world.RpgDims.donjons(p.level().getServer());
		if (dim == null) {
			com.carlostm2.rpgmod.world.RpgDims.missing(p, "le donjon");
			return false;
		}
		int slot = com.carlostm2.rpgmod.world.InstanceSlots.allocate(dim.dimension());
		if (slot < 0) {
			p.sendOverlayMessage(Component.literal("Tous les donjons sont occupés, réessaie dans un instant.").withStyle(ChatFormatting.RED));
			return false;
		}
		List<ServerPlayer> group = com.carlostm2.rpgmod.party.Parties.departing(p, d.level() - 5,
				o -> instanceOf(o) == null && !PENDING.contains(o.getUUID()) && !com.carlostm2.rpgmod.party.ReadyCheck.declined(o), d.name());
		for (ServerPlayer m : group) PENDING.add(m.getUUID());
		BlockPos origin = new BlockPos(slot * 400, 64, 0);
		DungeonInstance inst = new DungeonInstance(d, dim, origin);
		inst.slot = slot;
		inst.onWin = onWin;
		// Construction étalée sur quelques ticks, puis entrée du groupe quand la salle est prête.
		for (ServerPlayer m : group) m.sendOverlayMessage(Component.literal("Préparation du donjon…").withStyle(ChatFormatting.GRAY));
		com.carlostm2.rpgmod.world.BuildQueue.submit(dim, inst.plan(), () -> {
			for (ServerPlayer m : group) PENDING.remove(m.getUUID());
			inst.enter(group);
		}, () -> !inst.expired);
		inst.pendingGroup = group;
		RUNNING.add(inst);
		return true;
	}

	private static void tick(MinecraftServer server) {
		for (DungeonInstance d : RUNNING) d.fastTick();
		if (server.getTickCount() % 10 != 0) return;
		RUNNING.removeIf(d -> {
			if (d.tick()) return false;
			d.expired = true;
			if (d.pendingGroup != null) for (ServerPlayer m : d.pendingGroup) PENDING.remove(m.getUUID());
			d.refundIfUnused(server);
			com.carlostm2.rpgmod.world.InstanceSlots.release(d.level().dimension(), d.slot);
			return true;
		});
	}

	/** Un joueur qui se reconnecte dans la zone des donjons (partie perdue) est ramené au point d'apparition. */
	private static void rescue(ServerPlayer p) {
		boolean inDim = com.carlostm2.rpgmod.world.RpgDims.isInstanceDim(p.level());
		if (!inDim && !com.carlostm2.rpgmod.world.RpgDims.inLegacyArena(p)) return;
		// Toujours membre d'une instance active (donjon, raid ou Tour) : on le rattache, sans le renvoyer.
		for (DungeonInstance d : RUNNING) if (d.party.contains(p.getUUID())) return;
		if (com.carlostm2.rpgmod.raid.Raids.partyOf(p) != null) return;
		if (com.carlostm2.rpgmod.tower.Towers.instanceOf(p) != null) return;
		ServerLevel ow = p.level().getServer().overworld();
		BlockPos spawn = ow.getRespawnData().pos();
		DungeonInstance.tp(p, ow, spawn.getX() + 0.5, spawn.getY() + 1, spawn.getZ() + 0.5);
	}

	/** Commande /rpg quitter : sortir d'un donjon (le groupe garde la partie). */
	public static void leave(ServerPlayer p) {
		DungeonInstance d = partyOf(p);
		if (d == null && com.carlostm2.rpgmod.raid.Raids.leave(p)) return;
		if (d == null) {
			if (com.carlostm2.rpgmod.world.RpgDims.isInstanceDim(p.level())) {
				rescue(p);
				return;
			}
			p.sendOverlayMessage(Component.literal("Tu n'es pas dans un donjon.").withStyle(ChatFormatting.GRAY));
			return;
		}
		DungeonInstance.Return r = d.returns.get(p.getUUID());
		d.party.remove(p.getUUID());
		if (r != null) DungeonInstance.tp(p, r.level(), r.x(), r.y(), r.z());
	}
}
