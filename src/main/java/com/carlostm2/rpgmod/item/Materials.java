package com.carlostm2.rpgmod.item;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.mob.Monsters;
import com.carlostm2.rpgmod.prof.Profession;
import com.carlostm2.rpgmod.prof.Professions;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** Enregistrement des matériaux, butin des monstres et récoltes (minage, bûcheronnage, herboristerie). */
public final class Materials {
	private static final Map<Material, Item> ITEMS = new EnumMap<>(Material.class);
	private static final Map<Item, Material> BY_ITEM = new IdentityHashMap<>();
	/** Matériaux propres à chaque espèce : {commun, rare (ou null)}. */
	private static final Map<EntityType<?>, Material[]> BY_MOB = new HashMap<>();
	private static final Map<EntityType<?>, Material[]> FAMILY = new HashMap<>();

	private static final java.util.Set<net.minecraft.world.level.block.Block> GEM_ORES = java.util.Set.of(
			Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE, Blocks.EMERALD_ORE, Blocks.DEEPSLATE_EMERALD_ORE,
			Blocks.LAPIS_ORE, Blocks.DEEPSLATE_LAPIS_ORE, Blocks.REDSTONE_ORE, Blocks.DEEPSLATE_REDSTONE_ORE);
	private static final java.util.Set<net.minecraft.world.level.block.Block> ORES = java.util.Set.of(
			Blocks.COAL_ORE, Blocks.DEEPSLATE_COAL_ORE, Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE, Blocks.COPPER_ORE,
			Blocks.DEEPSLATE_COPPER_ORE, Blocks.GOLD_ORE, Blocks.DEEPSLATE_GOLD_ORE, Blocks.NETHER_GOLD_ORE, Blocks.NETHER_QUARTZ_ORE,
			Blocks.ANCIENT_DEBRIS, Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE, Blocks.EMERALD_ORE, Blocks.DEEPSLATE_EMERALD_ORE,
			Blocks.LAPIS_ORE, Blocks.DEEPSLATE_LAPIS_ORE, Blocks.REDSTONE_ORE, Blocks.DEEPSLATE_REDSTONE_ORE);

	private Materials() {
	}

	public static void init() {
		for (Material m : Material.values()) {
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, RpgMod.id("mat_" + m.id));
			Item item = Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key).stacksTo(64)
					.component(DataComponents.TOOLTIP_STYLE, m.rarity.tooltipStyle())));
			ITEMS.put(m, item);
			BY_ITEM.put(item, m);
		}
		BY_MOB.put(Monsters.GOULE_DES_MARAIS, new Material[]{Material.CHAIR_PUTRIDE, Material.COEUR_DE_GOULE});
		BY_MOB.put(Monsters.BRIGAND_DES_STEPPES, new Material[]{Material.INSIGNE_DE_BRIGAND, Material.LAME_EBRECHEE});
		BY_MOB.put(Monsters.ARAIGNEE_TISSEUSE, new Material[]{Material.SOIE_TISSEUSE, Material.GLANDE_VENIMEUSE});
		BY_MOB.put(Monsters.CHAMPIGNON_EXPLOSIF, new Material[]{Material.SPORE_EXPLOSIVE, null});
		BY_MOB.put(Monsters.RODEUR_DE_JUNGLE, new Material[]{Material.CROC_DE_RODEUR, Material.PELAGE_TACHETE});
		BY_MOB.put(Monsters.ARCHER_SYLVESTRE, new Material[]{Material.PLUME_SYLVESTRE, null});
		BY_MOB.put(Monsters.ANCIEN_FORET_SOMBRE, new Material[]{Material.ECORCE_ANCIENNE, Material.COEUR_DE_L_ANCIEN});
		BY_MOB.put(Monsters.MOMIE_DES_SABLES, new Material[]{Material.BANDELETTES, Material.AMULETTE_DES_SABLES});
		BY_MOB.put(Monsters.SPECTRE_DE_GIVRE, new Material[]{Material.ESSENCE_DE_GIVRE, null});
		BY_MOB.put(Monsters.YETI, new Material[]{Material.FOURRURE_DE_YETI, Material.CORNE_DE_YETI});
		BY_MOB.put(Monsters.CHEVALIER_DECHU, new Material[]{Material.ECUSSON_DECHU, Material.ACIER_MAUDIT});
		BY_MOB.put(Monsters.SORCIERE_DES_MARAIS, new Material[]{Material.FIOLE_TROUBLE, Material.MANDRAGORE});
		BY_MOB.put(Monsters.VASE_TOXIQUE, new Material[]{Material.GELEE_TOXIQUE, null});
		BY_MOB.put(Monsters.ARAIGNEE_DES_CAVERNES, new Material[]{Material.CROC_VENIMEUX, Material.GLANDE_VENIMEUSE});
		BY_MOB.put(Monsters.ESPRIT_DE_BRAISE, new Material[]{Material.CENDRE_VIVE, Material.COEUR_DE_BRAISE});
		BY_MOB.put(Monsters.BETE_DES_BADLANDS, new Material[]{Material.CUIR_DES_BADLANDS, Material.CORNE_DE_BETE});
		BY_MOB.put(Monsters.CULTISTE_DU_NEANT, new Material[]{Material.PARCHEMIN_INTERDIT, Material.OEIL_DU_NEANT});
		BY_MOB.put(EntityTypes.ZOMBIE, new Material[]{Material.BANDELETTES, null});
		BY_MOB.put(EntityTypes.SKELETON, new Material[]{Material.PLUME_SYLVESTRE, null});
		BY_MOB.put(EntityTypes.SPIDER, new Material[]{Material.SOIE_TISSEUSE, null});
		BY_MOB.put(EntityTypes.CREEPER, new Material[]{Material.SPORE_EXPLOSIVE, null});
		// Ingrédients de famille (comme sur Wynncraft) : commun, puis rare et épique chez les monstres de plus haut niveau.
		FAMILY.put(EntityTypes.ZOMBIE, new Material[]{Material.CHAIR_RANCE, Material.CERVELLE_PUTREFIEE, Material.COEUR_DE_REVENANT});
		FAMILY.put(EntityTypes.HUSK, new Material[]{Material.CHAIR_RANCE, Material.CERVELLE_PUTREFIEE, Material.COEUR_DE_REVENANT});
		FAMILY.put(EntityTypes.DROWNED, new Material[]{Material.CHAIR_RANCE, Material.CERVELLE_PUTREFIEE, Material.COEUR_DE_REVENANT});
		FAMILY.put(EntityTypes.ZOMBIE_VILLAGER, new Material[]{Material.CHAIR_RANCE, Material.CERVELLE_PUTREFIEE, Material.COEUR_DE_REVENANT});
		FAMILY.put(EntityTypes.SKELETON, new Material[]{Material.OS_POLI, Material.MOELLE_SPECTRALE, Material.CRANE_DE_LICHE});
		FAMILY.put(EntityTypes.STRAY, new Material[]{Material.OS_POLI, Material.MOELLE_SPECTRALE, Material.CRANE_DE_LICHE});
		FAMILY.put(EntityTypes.BOGGED, new Material[]{Material.OS_POLI, Material.MOELLE_SPECTRALE, Material.CRANE_DE_LICHE});
		FAMILY.put(EntityTypes.SPIDER, new Material[]{Material.PATTE_D_ARAIGNEE, Material.OEIL_A_FACETTES, Material.SOIE_DE_REINE});
		FAMILY.put(EntityTypes.CAVE_SPIDER, new Material[]{Material.PATTE_D_ARAIGNEE, Material.OEIL_A_FACETTES, Material.SOIE_DE_REINE});
		FAMILY.put(EntityTypes.CREEPER, new Material[]{Material.POUDRE_INSTABLE, Material.NOYAU_D_ETINCELLES, Material.COEUR_DETONANT});
		FAMILY.put(EntityTypes.ENDERMAN, new Material[]{Material.PERLE_FISSUREE, Material.CRISTAL_DU_VIDE, Material.ESSENCE_D_ENDER});
		FAMILY.put(EntityTypes.ENDERMITE, new Material[]{Material.PERLE_FISSUREE, Material.CRISTAL_DU_VIDE, Material.ESSENCE_D_ENDER});
		FAMILY.put(EntityTypes.WITCH, new Material[]{Material.HERBE_MAUDITE, Material.FIOLE_DE_MALEFICE, Material.GRIMOIRE_DECHIRE});
		FAMILY.put(EntityTypes.SLIME, new Material[]{Material.GELEE_ELASTIQUE, Material.NOYAU_DE_GELEE, Material.MAGMA_CONDENSE});
		FAMILY.put(EntityTypes.MAGMA_CUBE, new Material[]{Material.GELEE_ELASTIQUE, Material.NOYAU_DE_GELEE, Material.MAGMA_CONDENSE});
		FAMILY.put(EntityTypes.PILLAGER, new Material[]{Material.INSIGNE_D_ILLAGEOIS, Material.HACHE_RUNIQUE, Material.TOTEM_BRISE});
		FAMILY.put(EntityTypes.VINDICATOR, new Material[]{Material.INSIGNE_D_ILLAGEOIS, Material.HACHE_RUNIQUE, Material.TOTEM_BRISE});
		FAMILY.put(EntityTypes.EVOKER, new Material[]{Material.INSIGNE_D_ILLAGEOIS, Material.HACHE_RUNIQUE, Material.TOTEM_BRISE});
		FAMILY.put(EntityTypes.RAVAGER, new Material[]{Material.INSIGNE_D_ILLAGEOIS, Material.HACHE_RUNIQUE, Material.TOTEM_BRISE});
		FAMILY.put(EntityTypes.VEX, new Material[]{Material.INSIGNE_D_ILLAGEOIS, Material.HACHE_RUNIQUE, Material.TOTEM_BRISE});
		FAMILY.put(EntityTypes.PHANTOM, new Material[]{Material.MEMBRANE_DECHIREE, Material.ECAILLE_NOCTURNE, Material.AILE_DU_CAUCHEMAR});
		FAMILY.put(EntityTypes.GUARDIAN, new Material[]{null, Material.ECAILLE_PRISMARINE, Material.OEIL_DU_GARDIEN});
		FAMILY.put(EntityTypes.ELDER_GUARDIAN, new Material[]{null, Material.ECAILLE_PRISMARINE, Material.OEIL_DU_GARDIEN});
		FAMILY.put(EntityTypes.BLAZE, new Material[]{null, Material.CENDRE_DE_BLAZE, Material.COEUR_DE_BLAZE});
		FAMILY.put(EntityTypes.WITHER_SKELETON, new Material[]{Material.OS_CARBONISE, Material.PEPITE_DE_BASTION, Material.DEFENSE_DE_HOGLIN});
		FAMILY.put(EntityTypes.PIGLIN, new Material[]{Material.OS_CARBONISE, Material.PEPITE_DE_BASTION, Material.DEFENSE_DE_HOGLIN});
		FAMILY.put(EntityTypes.ZOMBIFIED_PIGLIN, new Material[]{Material.OS_CARBONISE, Material.PEPITE_DE_BASTION, Material.DEFENSE_DE_HOGLIN});
		FAMILY.put(EntityTypes.PIGLIN_BRUTE, new Material[]{Material.OS_CARBONISE, Material.PEPITE_DE_BASTION, Material.DEFENSE_DE_HOGLIN});
		FAMILY.put(EntityTypes.HOGLIN, new Material[]{Material.OS_CARBONISE, Material.PEPITE_DE_BASTION, Material.DEFENSE_DE_HOGLIN});
		FAMILY.put(EntityTypes.ZOGLIN, new Material[]{Material.OS_CARBONISE, Material.PEPITE_DE_BASTION, Material.DEFENSE_DE_HOGLIN});

		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, be) -> {
			if (level instanceof ServerLevel sl && player instanceof ServerPlayer sp && !sp.isCreative()) onBreak(sl, sp, pos, state);
		});
	}

	public static Item item(Material m) {
		return ITEMS.get(m);
	}

	public static Material of(ItemStack stack) {
		return BY_ITEM.get(stack.getItem());
	}

	public static List<Item> all() {
		return List.copyOf(ITEMS.values());
	}

	// ------------------------------------------------------------------ monstres

	/** Donne à un monstre du bestiaire les ingrédients de famille d'un monstre vanilla. */
	public static void copyFamily(EntityType<?> t, EntityType<?> like) {
		Material[] f = FAMILY.get(like);
		if (f != null) FAMILY.put(t, f);
	}

	/** Famille du monstre (pour les trophées), ou null. */
	public static String family(EntityType<?> t) {
		Material[] f = FAMILY.get(t);
		if (f == null) return null;
		Material key = f[2];
		return switch (key) {
			case COEUR_DE_REVENANT -> "zombie";
			case CRANE_DE_LICHE -> "squelette";
			case SOIE_DE_REINE -> "araignee";
			case COEUR_DETONANT -> "creeper";
			case ESSENCE_D_ENDER -> "enderman";
			case GRIMOIRE_DECHIRE -> "sorciere";
			case MAGMA_CONDENSE -> "slime";
			case TOTEM_BRISE -> "illageois";
			case AILE_DU_CAUCHEMAR -> "phantom";
			case OEIL_DU_GARDIEN -> "gardien";
			case COEUR_DE_BLAZE -> "blaze";
			case DEFENSE_DE_HOGLIN -> "bastion";
			default -> null;
		};
	}

	public static void onKill(ServerPlayer killer, LivingEntity victim, int mobLevel) {
		RandomSource r = killer.getRandom();
		double luck = com.carlostm2.rpgmod.rpg.Stats.total(killer, com.carlostm2.rpgmod.rpg.Stat.CHANCE) / 300.0;
		Material[] own = BY_MOB.get(victim.getType());
		if (own != null) {
			if (r.nextDouble() < 0.45 + luck) drop(killer, victim, own[0], 1 + r.nextInt(2));
			if (own[1] != null && r.nextDouble() < 0.08 + luck) drop(killer, victim, own[1], 1);
		}
		Material[] fam = FAMILY.get(victim.getType());
		if (fam != null) {
			double mult = 1 + luck * 3;
			if (fam[0] != null && r.nextDouble() < 0.10 * mult) drop(killer, victim, fam[0], 1 + r.nextInt(2));
			if (fam[1] != null && mobLevel >= fam[1].level && r.nextDouble() < 0.03 * mult) drop(killer, victim, fam[1], 1);
			if (fam[2] != null && mobLevel >= fam[2].level && r.nextDouble() < 0.007 * mult) drop(killer, victim, fam[2], 1);
		}
		if (victim instanceof net.minecraft.world.entity.monster.Enemy) {
			if (mobLevel >= Material.RUNE_ANTIQUE.level && r.nextDouble() < 0.0015 + luck / 20) drop(killer, victim, Material.RUNE_ANTIQUE, 1);
			if (com.carlostm2.rpgmod.tower.Abysses.in(victim.level()) && r.nextDouble() < 0.004 + luck / 10) drop(killer, victim, Material.LARME_DE_L_ABYSSE, 1);
		}
		if (r.nextDouble() < 0.04 + luck) drop(killer, victim, Material.FRAGMENT_D_AME, 1);
		// Viande pour le Cuisinier : animaux et grosses bêtes.
		boolean beast = victim instanceof net.minecraft.world.entity.animal.Animal || victim.getType() == Monsters.BETE_DES_BADLANDS
				|| victim.getType() == Monsters.YETI || victim.getType() == Monsters.RODEUR_DE_JUNGLE;
		if (beast && r.nextDouble() < 0.35 + luck) drop(killer, victim, Material.VIANDE_DE_BETE, 1 + r.nextInt(2));
		if (mobLevel >= Material.ECLAT_RUNIQUE.level && r.nextDouble() < 0.10 + luck) drop(killer, victim, Material.ECLAT_RUNIQUE, 1);
		if (mobLevel >= Material.PLUME_CELESTE.level && r.nextDouble() < 0.06 + luck) drop(killer, victim, Material.PLUME_CELESTE, 1);
		if (mobLevel >= Material.FRAGMENT_ABYSSAL.level && r.nextDouble() < 0.05 + luck) drop(killer, victim, Material.FRAGMENT_ABYSSAL, 1);
		if (mobLevel >= Material.CRISTAL_ELEMENTAIRE.level && r.nextDouble() < 0.006 + luck / 10) drop(killer, victim, Material.CRISTAL_ELEMENTAIRE, 1);
		if (mobLevel >= Material.ETOILE_DU_NEANT.level && r.nextDouble() < 0.0015 + luck / 20) drop(killer, victim, Material.ETOILE_DU_NEANT, 1);
		if (mobLevel >= Material.ECLAT_PRIMORDIAL.level && r.nextDouble() < 0.06 + luck) drop(killer, victim, Material.ECLAT_PRIMORDIAL, 1);
		if (mobLevel >= Material.RUNE_DE_FORGEMAGIE.level && r.nextDouble() < 0.02 + luck / 4) drop(killer, victim, Material.RUNE_DE_FORGEMAGIE, 1);
		if (mobLevel >= 100 && victim.level().dimension() == net.minecraft.world.level.Level.NETHER && r.nextDouble() < 0.08 + luck) drop(killer, victim, Material.COEUR_DE_MAGMA, 1);
		if (mobLevel >= 150 && victim.level().dimension() == net.minecraft.world.level.Level.END && r.nextDouble() < 0.07 + luck) drop(killer, victim, Material.ECAILLE_D_OMBRE, 1);
		if (mobLevel >= Material.RUNE_EXOTIQUE.level && r.nextDouble() < 0.002 + luck / 20) drop(killer, victim, Material.RUNE_EXOTIQUE, 1);
		if (mobLevel >= Material.RUNE_DE_PURIFICATION.level && r.nextDouble() < 0.004 + luck / 15) drop(killer, victim, Material.RUNE_DE_PURIFICATION, 1);
		if (mobLevel >= Material.POUSSIERE_D_ETOILE.level && r.nextDouble() < 0.05 + luck) drop(killer, victim, Material.POUSSIERE_D_ETOILE, 1);
		if (mobLevel >= Material.SABLE_DU_TEMPS.level && r.nextDouble() < 0.04 + luck) drop(killer, victim, Material.SABLE_DU_TEMPS, 1);
		if (mobLevel >= Material.CENDRE_D_ECLIPSE.level && r.nextDouble() < 0.035 + luck) drop(killer, victim, Material.CENDRE_D_ECLIPSE, 1);
		if (mobLevel >= Material.LARME_DIVINE.level && r.nextDouble() < 0.02 + luck / 2) drop(killer, victim, Material.LARME_DIVINE, 1);
	}

	private static void drop(ServerPlayer killer, LivingEntity victim, Material m, int count) {
		spawn(victim.level(), victim.getX(), victim.getY() + 0.5, victim.getZ(), m, count);
		announce(killer, m);
	}

	private static void spawn(Level level, double x, double y, double z, Material m, int count) {
		ItemEntity e = new ItemEntity(level, x, y, z, new ItemStack(item(m), count));
		e.setDefaultPickUpDelay();
		level.addFreshEntity(e);
	}

	private static void announce(ServerPlayer p, Material m) {
		if (m.rarity.ordinal() < ItemRarity.RARE.ordinal()) return;
		p.sendOverlayMessage(Component.literal("Matériau " + m.rarity.displayName.toLowerCase() + " : ")
				.withStyle(ChatFormatting.GRAY)
				.append(Component.literal(m.displayName).withStyle(s -> s.withColor(m.rarity.color))));
	}

	// ------------------------------------------------------------------ récoltes

	private static void onBreak(ServerLevel level, ServerPlayer p, BlockPos pos, BlockState state) {
		RandomSource r = p.getRandom();
		double x = pos.getX() + 0.5, y = pos.getY() + 0.5, z = pos.getZ() + 0.5;
		var newOre = com.carlostm2.rpgmod.world.RpgBlocks.ORES.get(state.getBlock());
		if (newOre != null) {
			if (!p.hasCorrectToolForDrops(state)) return;
			int lv = Professions.level(p, Profession.MINEUR);
			Professions.addXp(p, Profession.MINEUR, newOre.xp());
			// Toujours au moins un morceau ; plus le Mineur est expérimenté, plus il en tire.
			int n = 1 + (r.nextDouble() < (lv - newOre.level()) / 60.0 ? 1 : 0);
			spawn(level, x, y, z, newOre.material(), n);
			announce(p, newOre.material());
			if (r.nextDouble() < 0.015 * (1 + com.carlostm2.rpgmod.prof.Tools.bonus(p, Profession.MINEUR))) gather(p, level, x, y, z, Material.GEMME_BRUTE, Profession.MINEUR);
			if (r.nextDouble() < com.carlostm2.rpgmod.prof.Tools.bonus(p, Profession.MINEUR) * 0.5) spawn(level, x, y, z, newOre.material(), 1);
			return;
		}
		var newWood = com.carlostm2.rpgmod.world.RpgBlocks.WOODS.get(state.getBlock());
		if (newWood != null) {
			Professions.addXp(p, Profession.BUCHERON, newWood.xp());
			double bonus = 1 + Professions.level(p, Profession.BUCHERON) / 50.0 + com.carlostm2.rpgmod.prof.Tools.bonus(p, Profession.BUCHERON);
			if (r.nextDouble() < 0.04 * bonus) gather(p, level, x, y, z, Material.SEVE_DOREE, Profession.BUCHERON);
			if (r.nextDouble() < 0.03 * bonus) gather(p, level, x, y, z, Material.RESINE_AMBREE, Profession.BUCHERON);
			return;
		}
		if (state.is(BlockTags.LOGS)) {
			double bonus = 1 + Professions.level(p, Profession.BUCHERON) / 50.0 + com.carlostm2.rpgmod.prof.Tools.bonus(p, Profession.BUCHERON);
			Professions.addXp(p, Profession.BUCHERON, 3);
			if (r.nextDouble() < 0.06 * bonus) gather(p, level, x, y, z, Material.BOIS_ANCIEN, Profession.BUCHERON);
			if (r.nextDouble() < 0.01 * bonus) gather(p, level, x, y, z, Material.SEVE_DOREE, Profession.BUCHERON);
			if (Professions.level(p, Profession.BUCHERON) >= 18 && r.nextDouble() < 0.012 * bonus) gather(p, level, x, y, z, Material.RESINE_AMBREE, Profession.BUCHERON);
			return;
		}
		boolean ore = ORES.contains(state.getBlock());
		if (ore || state.is(Blocks.OBSIDIAN)) {
			double bonus = 1 + Professions.level(p, Profession.MINEUR) / 50.0;
			Professions.addXp(p, Profession.MINEUR, ore ? 6 : 4);
			if ((state.is(Blocks.IRON_ORE) || state.is(Blocks.DEEPSLATE_IRON_ORE)) && r.nextDouble() < 0.10 * bonus) gather(p, level, x, y, z, Material.MINERAI_DE_MITHRIL, Profession.MINEUR);
			if ((state.is(Blocks.OBSIDIAN) || (ore && pos.getY() < 0)) && r.nextDouble() < 0.08 * bonus)
				gather(p, level, x, y, z, Material.ECLAT_D_OBSIDIENNE, Profession.MINEUR);
			if (GEM_ORES.contains(state.getBlock())
					&& r.nextDouble() < 0.12 * bonus) gather(p, level, x, y, z, Material.GEMME_BRUTE, Profession.MINEUR);
			if (ore && r.nextDouble() < 0.004 * bonus) gather(p, level, x, y, z, Material.CRISTAL_DRACONIQUE, Profession.MINEUR);
			if (ore && pos.getY() < -20 && Professions.level(p, Profession.MINEUR) >= 38 && r.nextDouble() < 0.02 * bonus)
				gather(p, level, x, y, z, Material.PEPITE_D_ASTRITE, Profession.MINEUR);
			return;
		}
		boolean herb = state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS) || state.is(Blocks.FERN) || state.is(Blocks.LARGE_FERN)
				|| state.is(BlockTags.FLOWERS);
		boolean shroom = state.is(Blocks.RED_MUSHROOM) || state.is(Blocks.BROWN_MUSHROOM) || state.is(Blocks.GLOW_LICHEN);
		// Nouveaux ingrédients : baies, varech, plantes du Nether et de l'End.
		{
			int hl = Professions.level(p, Profession.HERBORISTE);
			double hb = 1 + hl / 50.0;
			Material got = null;
			double chance = 0;
			if (state.is(Blocks.SWEET_BERRY_BUSH)) { got = Material.BAIE_SAUVAGE; chance = 0.3; }
			else if ((state.is(Blocks.KELP) || state.is(Blocks.KELP_PLANT) || state.is(Blocks.SEAGRASS) || state.is(Blocks.TALL_SEAGRASS)) && hl >= 15) { got = Material.VARECH_LUMINESCENT; chance = 0.12; }
			else if ((state.is(Blocks.CRIMSON_FUNGUS) || state.is(Blocks.WARPED_FUNGUS) || state.is(Blocks.CRIMSON_ROOTS) || state.is(Blocks.WARPED_ROOTS)
					|| state.is(Blocks.NETHER_SPROUTS) || state.is(Blocks.SHROOMLIGHT)) && hl >= 55) { got = Material.TRUFFE_DES_BRAISES; chance = 0.15; }
			else if (state.is(Blocks.CHORUS_FLOWER) && hl >= 90 && r.nextDouble() < 0.3) { got = Material.PETALE_D_ETHER; chance = 0.25; }
			else if ((state.is(Blocks.CHORUS_PLANT) || state.is(Blocks.CHORUS_FLOWER)) && hl >= 75) { got = Material.FRUIT_DU_VIDE; chance = 0.12; }
			if (got != null) {
				Professions.addXp(p, Profession.HERBORISTE, got.level >= 150 ? 8 : got.level >= 100 ? 5 : 2);
				if (r.nextDouble() < chance * hb) gather(p, level, x, y, z, got, Profession.HERBORISTE);
				return;
			}
		}
		if (herb || shroom) {
			double bonus = 1 + Professions.level(p, Profession.HERBORISTE) / 50.0;
			Professions.addXp(p, Profession.HERBORISTE, 1);
			if (herb && r.nextDouble() < 0.06 * bonus) gather(p, level, x, y, z, Material.HERBE_MEDICINALE, Profession.HERBORISTE);
			if (state.is(BlockTags.FLOWERS) && r.nextDouble() < 0.03 * bonus) gather(p, level, x, y, z, Material.FLEUR_DE_LUNE, Profession.HERBORISTE);
			if (shroom && r.nextDouble() < 0.25 * bonus) gather(p, level, x, y, z, Material.CHAMPIGNON_LUMINEUX, Profession.HERBORISTE);
			if (state.is(BlockTags.FLOWERS) && pos.getY() > 110 && Professions.level(p, Profession.HERBORISTE) >= 42 && r.nextDouble() < 0.05 * bonus)
				gather(p, level, x, y, z, Material.LOTUS_DES_CIMES, Profession.HERBORISTE);
			return;
		}
		// Ferme : seules les cultures mûres comptent (pas de triche en cassant les jeunes pousses).
		boolean crop = state.getBlock() instanceof net.minecraft.world.level.block.CropBlock c && c.isMaxAge(state);
		boolean wart = state.is(Blocks.NETHER_WART) && state.getValue(net.minecraft.world.level.block.NetherWartBlock.AGE) >= 3;
		boolean melon = state.is(Blocks.MELON) || state.is(Blocks.PUMPKIN);
		if (crop || wart || melon) {
			int lv = Professions.level(p, Profession.FERMIER);
			double bonus = 1 + lv / 50.0 + com.carlostm2.rpgmod.prof.Tools.bonus(p, Profession.FERMIER);
			Professions.addXp(p, Profession.FERMIER, melon ? 3 : 2);
			if (r.nextDouble() < 0.10 * bonus) gather(p, level, x, y, z, Material.BLE_DORE, Profession.FERMIER);
			if (lv >= 16 && r.nextDouble() < 0.025 * bonus) gather(p, level, x, y, z, Material.EPICE_SOLAIRE, Profession.FERMIER);
			if ((wart || state.is(Blocks.BEETROOTS)) && r.nextDouble() < 0.05 * bonus) gather(p, level, x, y, z, Material.RACINE_DE_SANG, Profession.FERMIER);
			if (lv >= 41 && r.nextDouble() < 0.006 * bonus) gather(p, level, x, y, z, Material.MIEL_ROYAL, Profession.FERMIER);
			// Récolte abondante : un peu plus de nourriture selon le niveau.
			if (r.nextDouble() < lv / 250.0) {
				ItemStack extra = new ItemStack(state.getBlock().asItem());
				if (crop && !extra.isEmpty()) {
					ItemEntity e = new ItemEntity(level, x, y, z, extra);
					e.setDefaultPickUpDelay();
					level.addFreshEntity(e);
				}
			}
		}
	}

	/** Pêche à la canne : XP de Pêcheur, poissons et trésors selon le niveau, la nuit et la dimension. */
	public static void onFish(ServerPlayer p, double x, double y, double z) {
		if (!(p.level() instanceof ServerLevel level)) return;
		RandomSource r = p.getRandom();
		int lv = Professions.level(p, Profession.PECHEUR);
		double bonus = 1 + lv / 50.0 + (p.hasEffect(net.minecraft.world.effect.MobEffects.LUCK) ? 0.3 : 0) + com.carlostm2.rpgmod.prof.Tools.bonus(p, Profession.PECHEUR);
		Professions.addXp(p, Profession.PECHEUR, 6);
		com.carlostm2.rpgmod.title.Titles.count(p, "poissons", 1);
		boolean night = level.isDarkOutside();
		if (r.nextDouble() < 0.30 * bonus) gather(p, level, x, y, z, Material.ECAILLE_IRISEE, Profession.PECHEUR);
		if (night && r.nextDouble() < 0.08 * bonus) gather(p, level, x, y, z, Material.POISSON_LUNE, Profession.PECHEUR);
		if (r.nextDouble() < 0.03 * bonus) gather(p, level, x, y, z, Material.PERLE_DES_PROFONDEURS, Profession.PECHEUR);
		if (lv >= 48 && r.nextDouble() < 0.02 * bonus) gather(p, level, x, y, z, Material.ANGUILLE_ABYSSALE, Profession.PECHEUR);
		// Trésors : un peu d'argent, et très rarement un sifflet de monture.
		if (r.nextDouble() < 0.04 * bonus) Economy.give(p, 50 + r.nextInt(30 + lv * 5));
		if (lv >= 33 && r.nextDouble() < 0.0015 * bonus) {
			ItemStack w = com.carlostm2.rpgmod.mount.Mounts.whistle(com.carlostm2.rpgmod.mount.Mounts.Kind.DESTRIER);
			spawnStack(level, x, y, z, w);
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Ta ligne a remonté un sifflet de monture !").withStyle(ChatFormatting.LIGHT_PURPLE));
		}
	}

	private static void spawnStack(Level level, double x, double y, double z, ItemStack st) {
		ItemEntity e = new ItemEntity(level, x, y, z, st);
		e.setDefaultPickUpDelay();
		level.addFreshEntity(e);
	}

	private static void gather(ServerPlayer p, ServerLevel level, double x, double y, double z, Material m, Profession prof) {
		spawn(level, x, y, z, m, 1);
		// Maîtrise du métier : chance de récolte double.
		if (level.getRandom().nextDouble() < Professions.mastery(p, prof)) {
			spawn(level, x, y, z, m, 1);
			p.sendOverlayMessage(Component.literal("Récolte double ! (maîtrise " + prof.displayName + ")").withStyle(ChatFormatting.GREEN));
		}
		Professions.addXp(p, prof, 8 + m.rarity.ordinal() * 12);
		com.carlostm2.rpgmod.title.Titles.count(p, "recoltes", 1);
		announce(p, m);
		level.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, x, y, z, 6, 0.3, 0.3, 0.3, 0);
	}
}
