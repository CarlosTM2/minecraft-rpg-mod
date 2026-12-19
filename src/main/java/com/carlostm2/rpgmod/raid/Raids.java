package com.carlostm2.rpgmod.raid;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.item.ItemRarity;
import com.carlostm2.rpgmod.mob.Monsters;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.world.RpgDims;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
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
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Les raids : défis de groupe par vagues dans une arène, deux boss à la fin. */
public final class Raids {
	private static final Map<String, Raid> DEFS = new LinkedHashMap<>();
	private static final Map<String, Item> KEYS = new LinkedHashMap<>();
	private static final List<RaidInstance> RUNNING = new ArrayList<>();
	private static int nextSlot;

	private Raids() {
	}

	@SafeVarargs
	private static List<Supplier<EntityType<? extends Mob>>> mobs(Supplier<EntityType<? extends Mob>>... m) {
		return List.of(m);
	}

	private static void def(Raid r) {
		DEFS.put(r.id(), r);
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, RpgMod.id("sceau_raid_" + r.id()));
		KEYS.put(r.id(), Registry.register(BuiltInRegistries.ITEM, key, new RaidKeyItem(new Item.Properties().setId(key).stacksTo(16)
				.component(DataComponents.TOOLTIP_STYLE, ItemRarity.MYTHIQUE.tooltipStyle()), r.id())));
	}

	public static final String SANCTUAIRE = "sanctuaire_des_elements";

	/** Variante hebdomadaire du Cœur gelé : le Blizzard (sceau à part). */
	public static final String BLIZZARD = "coeur_gele#blizzard";

	/** Créature du bestiaire (rpgmod:id). */
	@SuppressWarnings("unchecked")
	private static Supplier<EntityType<? extends Mob>> seuil(String id) {
		return () -> (EntityType<? extends Mob>) BuiltInRegistries.ENTITY_TYPE.getValue(RpgMod.id(id));
	}

	public static void init() {
		def(new Raid("assaut_des_fletris", "L'Assaut des Flétris", 40, 5,
				new Raid.Arena(Blocks.MUD_BRICKS, Blocks.PACKED_MUD, Blocks.DEEPSLATE_BRICKS, Blocks.SOUL_LANTERN, 0x6B8E23),
				mobs(() -> Monsters.GOULE_DES_MARAIS, () -> Monsters.MOMIE_DES_SABLES, () -> Monsters.BRIGAND_DES_STEPPES, () -> EntityTypes.SKELETON),
				mobs(() -> Monsters.ROI_DES_GOULES, () -> Monsters.GARDIEN_DES_SABLES), Arrays.asList(null, null),
				"Les morts des marais et les gardiens des sables marchent ensemble sur Aldoria. Tenez l'arène, puis abattez leurs deux chefs."));
		def(new Raid("coeur_gele", "Le Cœur gelé", 75, 6,
				new Raid.Arena(Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.POLISHED_DIORITE, Blocks.SEA_LANTERN, 0x5DADE2),
				mobs(() -> Monsters.SPECTRE_DE_GIVRE, () -> Monsters.YETI, () -> EntityTypes.STRAY),
				mobs(() -> Monsters.YETI_ALPHA, () -> Monsters.SPECTRE_DE_GIVRE), Arrays.asList(null, "La Liche de givre"),
				"Au cœur du glacier bat quelque chose d'ancien. Ses gardiens ne laissent passer personne… ni repartir."));
		def(new Raid("eclipse_du_neant", "L'Éclipse du Néant", 100, 7,
				new Raid.Arena(Blocks.OBSIDIAN, Blocks.CRYING_OBSIDIAN, Blocks.BLACKSTONE, Blocks.END_ROD, 0x8E44AD),
				mobs(() -> Monsters.SPECTRE_DE_GIVRE, () -> Monsters.ANCIEN_FORET_SOMBRE, () -> Monsters.RODEUR_DE_JUNGLE, () -> EntityTypes.ENDERMAN),
				mobs(() -> Monsters.HERAUT_DU_NEANT, () -> Monsters.COLOSSE_DE_LA_FORET), Arrays.asList(null, "Le Colosse corrompu"),
				"Le soleil s'éteint. Le Héraut ouvre la dernière porte, et ce qui en sort n'a plus de nom."));
		// Raid à mécaniques : zones à éviter, boucliers que seul l'élément fort perce (voir RaidInstance.elementalTick).
		def(new Raid(SANCTUAIRE, "Le Sanctuaire des Éléments", 150, 6,
				new Raid.Arena(Blocks.POLISHED_DIORITE, Blocks.AMETHYST_BLOCK, Blocks.QUARTZ_BRICKS, Blocks.SEA_LANTERN, 0x48C9B0),
				mobs(() -> Monsters.ESPRIT_DE_BRAISE, () -> Monsters.SPECTRE_DE_GIVRE, () -> Monsters.ANCIEN_FORET_SOMBRE, () -> Monsters.CULTISTE_DU_NEANT),
				mobs(() -> Monsters.AVATAR_DES_ELEMENTS), java.util.Collections.singletonList("L'Avatar primordial"),
				"Les sept éléments tourbillonnent autour d'un cœur vivant. Il change de nature sans cesse : seul un groupe aux éléments variés le fera plier."));
		def(new Raid("crepuscule", "Le Crépuscule", 190, 8,
				new Raid.Arena(Blocks.DEEPSLATE_TILES, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.SOUL_LANTERN, 0x6A3A8A),
				mobs(() -> Monsters.CHEVALIER_DECHU, () -> Monsters.LICHE, () -> Monsters.CULTISTE_DU_NEANT, () -> Monsters.SPECTRE_DE_GIVRE),
				mobs(() -> Monsters.ROI_DU_CREPUSCULE, () -> Monsters.DAME_DE_LA_NUIT), Arrays.asList(null, null),
				"Au sommet de la Citadelle, le jour et la nuit règnent ensemble. Abattez-les ensemble : l'un ne tombe jamais seul."));
		// Raid final (200) : les trois boss des Seuils, réveillés ensemble.
		def(new Raid("trone_des_seuils", "Le Trône des Seuils", 200, 9,
				new Raid.Arena(Blocks.CRYING_OBSIDIAN, Blocks.AMETHYST_BLOCK, Blocks.REINFORCED_DEEPSLATE, Blocks.OCHRE_FROGLIGHT, 0xC9A0FF),
				mobs(seuil("golem_de_magma"), seuil("djinn_des_vents"), seuil("assassin_crepusculaire"), seuil("ame_dechiree"),
						seuil("traqueur_du_sculk"), seuil("chevalier_de_la_fournaise")),
				mobs(seuil("gardien_sylvestre"), seuil("chevalier_cendreux"), seuil("colosse_d_amethyste")),
				Arrays.asList("L'Avatar déchaîné", "Le Roi des Ombres déchu", "L'Engloutisseur affamé"),
				"Au-delà du dernier Seuil, un trône vide. Les trois gardiens que vous avez abattus s'y relèvent, ensemble, pour la dernière fois."));
		ResourceKey<Item> bk = ResourceKey.create(Registries.ITEM, RpgMod.id("sceau_raid_coeur_gele_blizzard"));
		KEYS.put(BLIZZARD, Registry.register(BuiltInRegistries.ITEM, bk, new RaidKeyItem(new Item.Properties().setId(bk).stacksTo(16)
				.component(DataComponents.TOOLTIP_STYLE, ItemRarity.MYTHIQUE.tooltipStyle()), BLIZZARD)));

		ServerTickEvents.END_SERVER_TICK.register(Raids::tick);
		// Le Sceau du Crépuscule, dans la grande salle de la Citadelle, ouvre le raid sans sceau (une fois toutes les 30 min).
		net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, lvl, hand, hit) -> {
			if (lvl.isClientSide() || !(player instanceof ServerPlayer sp) || hand != net.minecraft.world.InteractionHand.MAIN_HAND) return net.minecraft.world.InteractionResult.PASS;
			BlockPos pos = hit.getBlockPos();
			if (!lvl.getBlockState(pos).is(Blocks.REINFORCED_DEEPSLATE) || !isCitadelSeal(lvl, pos)) return net.minecraft.world.InteractionResult.PASS;
			long now = lvl.getGameTime(), last = SEAL_USED.getOrDefault(sp.getUUID(), Long.MIN_VALUE / 2);
			if (now - last < SEAL_COOLDOWN) {
				sp.sendOverlayMessage(Component.literal("Le Sceau est encore froid (" + ((SEAL_COOLDOWN - (now - last)) / 1200 + 1) + " min).").withStyle(ChatFormatting.GRAY));
				return net.minecraft.world.InteractionResult.SUCCESS;
			}
			if (start(sp, "crepuscule")) SEAL_USED.put(sp.getUUID(), now);
			return net.minecraft.world.InteractionResult.SUCCESS;
		});
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			RUNNING.clear();
			com.carlostm2.rpgmod.world.InstanceSlots.clear();
		});
		net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			for (RaidInstance r : RUNNING) if (r.respawn(newPlayer)) return;
		});
	}

	private static final java.util.Map<java.util.UUID, Long> SEAL_USED = new java.util.HashMap<>();
	static final long SEAL_COOLDOWN = 30 * 60 * 20;

	/** Le Sceau de la Citadelle : pierre renforcée flanquée de bougies, sous l'arche d'obsidienne pleureuse. */
	public static boolean isCitadelSeal(net.minecraft.world.level.Level l, BlockPos pos) {
		int candles = 0;
		for (BlockPos q : BlockPos.betweenClosed(pos.offset(-2, 1, -2), pos.offset(2, 1, 2))) if (l.getBlockState(q).is(Blocks.CANDLE)) candles++;
		return candles >= 2;
	}

	public static List<Raid> all() {
		return List.copyOf(DEFS.values());
	}

	public static List<Item> keys() {
		return List.copyOf(KEYS.values());
	}

	public static ItemStack blizzardKey() {
		return keyStack(BLIZZARD);
	}

	public static ItemStack keyStack(String id) {
		Item k = KEYS.get(id);
		return k == null ? ItemStack.EMPTY : new ItemStack(k);
	}

	public static RaidInstance partyOf(ServerPlayer p) {
		for (RaidInstance r : RUNNING) if (r.party.contains(p.getUUID())) return r;
		return null;
	}

	public static RaidInstance instanceOf(ServerPlayer p) {
		for (RaidInstance r : RUNNING) if (r.party.contains(p.getUUID()) && r.contains(p)) return r;
		return null;
	}

	/** Lance un raid pour le joueur et ses compagnons à moins de 10 blocs. */
	public static boolean start(ServerPlayer p, String id) {
		boolean blizzard = id.endsWith("#blizzard");
		if (blizzard) id = id.substring(0, id.indexOf('#'));
		Raid def = DEFS.get(id);
		if (def == null) return false;
		if (instanceOf(p) != null || RpgDims.inInstance(p)) {
			p.sendOverlayMessage(Component.literal("Tu es déjà dans une instance.").withStyle(ChatFormatting.RED));
			return false;
		}
		if (RpgAttachments.get(p).level() < def.level() - 5) {
			p.sendOverlayMessage(Component.literal("Niveau " + (def.level() - 5) + " requis pour ce raid.").withStyle(ChatFormatting.RED));
			return false;
		}
		MinecraftServer server = p.level().getServer();
		ServerLevel level = RpgDims.raids(server);
		if (level == null) {
			RpgDims.missing(p, "le raid");
			return false;
		}
		int slot = com.carlostm2.rpgmod.world.InstanceSlots.allocate(level.dimension());
		if (slot < 0) {
			p.sendOverlayMessage(Component.literal("Toutes les arènes de raid sont occupées.").withStyle(ChatFormatting.RED));
			return false;
		}
		List<ServerPlayer> group = com.carlostm2.rpgmod.party.Parties.departing(p, 0, o -> instanceOf(o) == null, "le raid");
		BlockPos center = new BlockPos(slot * 300, 64, 0);
		RaidInstance inst = new RaidInstance(def, level, center);
		inst.slot = slot;
		inst.blizzard = blizzard;
		for (ServerPlayer m : group) m.sendOverlayMessage(Component.literal("Préparation de l'arène…").withStyle(ChatFormatting.GRAY));
		com.carlostm2.rpgmod.world.BuildQueue.submit(level, inst.plan(), () -> {
			inst.enter(group);
			RUNNING.add(inst);
		});
		return true;
	}

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % 10 != 0) return;
		RUNNING.removeIf(r -> {
			if (r.tick()) return false;
			com.carlostm2.rpgmod.world.InstanceSlots.release(r.level.dimension(), r.slot);
			return true;
		});
	}

	/** /rpg quitter dans un raid. Renvoie false si le joueur n'est dans aucun raid. */
	public static boolean leave(ServerPlayer p) {
		RaidInstance r = partyOf(p);
		if (r == null) return false;
		r.leave(p);
		return true;
	}
}
