package com.carlostm2.rpgmod.mob;

import com.carlostm2.rpgmod.RpgMod;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.biome.v1.ModificationPhase;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.function.Supplier;

/**
 * Monstres du mod et leurs zones. Les monstres vanilla ne restent que dans les biomes de départ (palier 1) ;
 * ailleurs dans l'Overworld, ce sont les monstres du mod. Les Endermen restent partout (perles de l'Ender).
 */
public final class Monsters {
	public static EntityType<Mobs.GouleDesMarais> GOULE_DES_MARAIS;
	public static EntityType<Mobs.BrigandDesSteppes> BRIGAND_DES_STEPPES;
	public static EntityType<Mobs.AraigneeTisseuse> ARAIGNEE_TISSEUSE;
	public static EntityType<Mobs.ChampignonExplosif> CHAMPIGNON_EXPLOSIF;
	public static EntityType<Mobs.RodeurDeJungle> RODEUR_DE_JUNGLE;
	public static EntityType<Mobs.ArcherSylvestre> ARCHER_SYLVESTRE;
	public static EntityType<Mobs.AncienForetSombre> ANCIEN_FORET_SOMBRE;
	public static EntityType<Mobs.MomieDesSables> MOMIE_DES_SABLES;
	public static EntityType<Mobs.SpectreDeGivre> SPECTRE_DE_GIVRE;
	public static EntityType<Mobs.Yeti> YETI;
	public static EntityType<TurretEntity> TOURELLE;
	public static EntityType<NewMobs.ChevalierDechu> CHEVALIER_DECHU;
	public static EntityType<NewMobs.CultisteDuNeant> CULTISTE_DU_NEANT;
	public static EntityType<NewMobs.SorciereDesMarais> SORCIERE_DES_MARAIS;
	public static EntityType<NewMobs.BeteDesBadlands> BETE_DES_BADLANDS;
	public static EntityType<NewMobs.VaseToxique> VASE_TOXIQUE;
	public static EntityType<NewMobs.EspritDeBraise> ESPRIT_DE_BRAISE;
	public static EntityType<NewMobs.AraigneeDesCavernes> ARAIGNEE_DES_CAVERNES;
	public static EntityType<MobsV3.GobelinVoleur> GOBELIN_VOLEUR;
	public static EntityType<MobsV3.OgreDesCollines> OGRE_DES_COLLINES;
	public static EntityType<MobsV3.ScorpionGeant> SCORPION_GEANT;
	public static EntityType<MobsV3.Liche> LICHE;
	public static EntityType<MobsV3.PillardDesDunes> PILLARD_DES_DUNES;
	public static EntityType<MobsV3.RoiOgre> ROI_OGRE;
	public static EntityType<MobsV3.SeigneurDesTempetes> SEIGNEUR_DES_TEMPETES;
	public static EntityType<Bosses.RoiDesGoules> ROI_DES_GOULES;
	public static EntityType<Bosses.ColosseDeLaForet> COLOSSE_DE_LA_FORET;
	public static EntityType<Bosses.YetiAlpha> YETI_ALPHA;
	public static EntityType<Bosses.GardienDesSables> GARDIEN_DES_SABLES;
	public static EntityType<Bosses.HerautDuNeant> HERAUT_DU_NEANT;
	public static EntityType<Bosses.GardienDuTemps> GARDIEN_DU_TEMPS;
	public static EntityType<Bosses.AvatarDesElements> AVATAR_DES_ELEMENTS;
	public static EntityType<Bosses.RoiDuCrepuscule> ROI_DU_CREPUSCULE;
	public static EntityType<Bosses.DameDeLaNuit> DAME_DE_LA_NUIT;
	public static EntityType<Bosses.SouverainDesBraises> SOUVERAIN_DES_BRAISES;
	public static EntityType<Bosses.ArchonteDuVide> ARCHONTE_DU_VIDE;
	public static EntityType<Bosses.GardienDeLEspace> GARDIEN_DE_L_ESPACE;

	/** Biomes de départ : les seuls où les monstres vanilla apparaissent encore. */
	@SuppressWarnings("unchecked")
	static final ResourceKey<Biome>[] STARTING = new ResourceKey[]{Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS, Biomes.FOREST, Biomes.FLOWER_FOREST,
			Biomes.BEACH, Biomes.SNOWY_BEACH, Biomes.STONY_SHORE, Biomes.RIVER, Biomes.FROZEN_RIVER, Biomes.OCEAN, Biomes.LUKEWARM_OCEAN,
			Biomes.WARM_OCEAN, Biomes.COLD_OCEAN};

	private Monsters() {
	}

	private static <T extends Mob> EntityType<T> reg(String id, EntityType.EntityFactory<T> factory, float w, float h,
														  Supplier<AttributeSupplier.Builder> attributes) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, RpgMod.id(id));
		EntityType<T> type = FabricEntityType.Builder.createMob(factory, MobCategory.MONSTER, b -> b
						.spawnPlacement(SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules)
						.defaultAttributes(attributes))
				.sized(w, h).clientTrackingRange(8).build(key);
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, type);
	}

	/** Variante avec une règle d'apparition au choix (les vases ne sont pas des « Monster »). */
	private static <T extends Mob> EntityType<T> regRule(String id, EntityType.EntityFactory<T> factory, float w, float h,
															  Supplier<AttributeSupplier.Builder> attributes, net.minecraft.world.entity.SpawnPlacements.SpawnPredicate<T> rule) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, RpgMod.id(id));
		EntityType<T> type = FabricEntityType.Builder.createMob(factory, MobCategory.MONSTER, b -> b
						.spawnPlacement(SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, rule)
						.defaultAttributes(attributes))
				.sized(w, h).clientTrackingRange(8).build(key);
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, type);
	}

	private static Supplier<AttributeSupplier.Builder> zombie(double hp, double dmg, double speed) {
		return () -> Zombie.createAttributes().add(Attributes.MAX_HEALTH, hp).add(Attributes.ATTACK_DAMAGE, dmg).add(Attributes.MOVEMENT_SPEED, speed);
	}

	/** Tenue des monstres à leur apparition (purement visuelle : rien n'est lâché à leur mort). */
	public static void dress(Mob m) {
		if (m.entityTags().contains("rpgmod_tenue")) return;
		m.addTag("rpgmod_tenue");
		EntityType<?> t = m.getType();
		if (t == BRIGAND_DES_STEPPES) wear(m, net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.item.Items.LEATHER_HELMET);
		else if (t == ARCHER_SYLVESTRE) wear(m, net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.item.Items.LEATHER_HELMET);
		else if (t == CHEVALIER_DECHU) {
			wear(m, net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.item.Items.IRON_HELMET);
			wear(m, net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.item.Items.CHAINMAIL_CHESTPLATE);
			wear(m, net.minecraft.world.entity.EquipmentSlot.MAINHAND, net.minecraft.world.item.Items.IRON_AXE);
		} else if (t == GARDIEN_DES_SABLES) {
			wear(m, net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.item.Items.GOLDEN_CHESTPLATE);
		} else if (t == HERAUT_DU_NEANT) wear(m, net.minecraft.world.entity.EquipmentSlot.MAINHAND, net.minecraft.world.item.Items.END_ROD);
		else if (t == ROI_DES_GOULES) wear(m, net.minecraft.world.entity.EquipmentSlot.MAINHAND, net.minecraft.world.item.Items.SOUL_TORCH);
		else if (t == YETI_ALPHA) wear(m, net.minecraft.world.entity.EquipmentSlot.MAINHAND, net.minecraft.world.item.Items.BONE);
	}

	private static void wear(Mob m, net.minecraft.world.entity.EquipmentSlot slot, net.minecraft.world.item.Item item) {
		if (!m.getItemBySlot(slot).isEmpty() && slot != net.minecraft.world.entity.EquipmentSlot.MAINHAND) return;
		m.setItemSlot(slot, new net.minecraft.world.item.ItemStack(item));
		m.setDropChance(slot, 0f);
	}

	/** Sceaux de convocation des boss (ordre : Roi des goules, Colosse, Yéti alpha). */
	public static final java.util.List<net.minecraft.world.item.Item> SCEAUX = new java.util.ArrayList<>();

	private static net.minecraft.world.item.Item seal(String id, Supplier<EntityType<? extends Mob>> boss, int minLevel, String name) {
		ResourceKey<net.minecraft.world.item.Item> key = ResourceKey.create(Registries.ITEM, RpgMod.id(id));
		return Registry.register(BuiltInRegistries.ITEM, key, new com.carlostm2.rpgmod.item.SummonSealItem(
				new net.minecraft.world.item.Item.Properties().setId(key).stacksTo(16)
						.component(net.minecraft.core.component.DataComponents.TOOLTIP_STYLE, com.carlostm2.rpgmod.item.ItemRarity.LEGENDAIRE.tooltipStyle()),
				boss, minLevel, name));
	}

	public static void init() {
		ResourceKey<EntityType<?>> turretKey = ResourceKey.create(Registries.ENTITY_TYPE, RpgMod.id("tourelle"));
		TOURELLE = Registry.register(BuiltInRegistries.ENTITY_TYPE, turretKey, FabricEntityType.Builder.createMob(TurretEntity::new, MobCategory.MISC,
						b -> b.defaultAttributes(() -> Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.ARMOR, 4)))
				.sized(0.9f, 1.5f).clientTrackingRange(8).build(turretKey));
		GOULE_DES_MARAIS = reg("goule_des_marais", Mobs.GouleDesMarais::new, 0.6f, 1.95f, zombie(24, 3, 0.23));
		BRIGAND_DES_STEPPES = reg("brigand_des_steppes", Mobs.BrigandDesSteppes::new, 0.6f, 1.99f,
				() -> AbstractSkeleton.createAttributes().add(Attributes.MAX_HEALTH, 22));
		ARAIGNEE_TISSEUSE = reg("araignee_tisseuse", Mobs.AraigneeTisseuse::new, 1.4f, 0.9f,
				() -> Spider.createAttributes().add(Attributes.MAX_HEALTH, 18));
		CHAMPIGNON_EXPLOSIF = reg("champignon_explosif", Mobs.ChampignonExplosif::new, 0.6f, 1.7f, Creeper::createAttributes);
		RODEUR_DE_JUNGLE = reg("rodeur_de_jungle", Mobs.RodeurDeJungle::new, 0.6f, 1.95f, zombie(26, 4, 0.30));
		ARCHER_SYLVESTRE = reg("archer_sylvestre", Mobs.ArcherSylvestre::new, 0.6f, 1.99f,
				() -> AbstractSkeleton.createAttributes().add(Attributes.MAX_HEALTH, 26));
		ANCIEN_FORET_SOMBRE = reg("ancien_foret_sombre", Mobs.AncienForetSombre::new, 1.1f, 3.5f, zombie(90, 7, 0.22));
		MOMIE_DES_SABLES = reg("momie_des_sables", Mobs.MomieDesSables::new, 0.6f, 1.95f, zombie(30, 4, 0.21));
		SPECTRE_DE_GIVRE = reg("spectre_de_givre", Mobs.SpectreDeGivre::new, 0.6f, 1.99f,
				() -> AbstractSkeleton.createAttributes().add(Attributes.MAX_HEALTH, 28));
		YETI = reg("yeti", Mobs.Yeti::new, 0.85f, 2.7f, zombie(50, 6, 0.24));
		// Nouveaux monstres (v2).
		CHEVALIER_DECHU = reg("chevalier_dechu", NewMobs.ChevalierDechu::new, 0.6f, 1.95f,
				() -> net.minecraft.world.entity.monster.illager.Vindicator.createAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.ARMOR, 6));
		CULTISTE_DU_NEANT = reg("cultiste_du_neant", NewMobs.CultisteDuNeant::new, 0.6f, 1.95f,
				() -> net.minecraft.world.entity.monster.illager.Evoker.createAttributes().add(Attributes.MAX_HEALTH, 30));
		SORCIERE_DES_MARAIS = reg("sorciere_des_marais", NewMobs.SorciereDesMarais::new, 0.6f, 1.95f,
				() -> net.minecraft.world.entity.monster.Witch.createAttributes().add(Attributes.MAX_HEALTH, 26));
		BETE_DES_BADLANDS = reg("bete_des_badlands", NewMobs.BeteDesBadlands::new, 1.95f, 2.2f,
				() -> net.minecraft.world.entity.monster.Ravager.createAttributes().add(Attributes.MAX_HEALTH, 70));
		VASE_TOXIQUE = regRule("vase_toxique", NewMobs.VaseToxique::new, 0.52f, 0.52f,
				() -> Monster.createMonsterAttributes().add(Attributes.ATTACK_DAMAGE, 2),
				(t, l, reason, pos, rnd) -> l.getDifficulty() != net.minecraft.world.Difficulty.PEACEFUL && Mob.checkMobSpawnRules(t, l, reason, pos, rnd));
		ESPRIT_DE_BRAISE = reg("esprit_de_braise", NewMobs.EspritDeBraise::new, 0.6f, 1.8f,
				() -> net.minecraft.world.entity.monster.Blaze.createAttributes().add(Attributes.MAX_HEALTH, 24));
		ARAIGNEE_DES_CAVERNES = reg("araignee_des_cavernes", NewMobs.AraigneeDesCavernes::new, 0.7f, 0.5f,
				() -> Spider.createAttributes().add(Attributes.MAX_HEALTH, 14).add(Attributes.MOVEMENT_SPEED, 0.33));
		// Monstres v3 : petites et grandes tailles.
		GOBELIN_VOLEUR = reg("gobelin_voleur", MobsV3.GobelinVoleur::new, 0.42f, 1.2f, zombie(16, 2, 0.34));
		OGRE_DES_COLLINES = reg("ogre_des_collines", MobsV3.OgreDesCollines::new, 1.2f, 3.7f,
				() -> zombie(140, 11, 0.2).get().add(Attributes.KNOCKBACK_RESISTANCE, 0.7).add(Attributes.ARMOR, 6));
		SCORPION_GEANT = reg("scorpion_geant", MobsV3.ScorpionGeant::new, 1.4f, 0.9f,
				() -> Spider.createAttributes().add(Attributes.MAX_HEALTH, 45).add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.ARMOR, 8).add(Attributes.SCALE, 1.6));
		LICHE = reg("liche", MobsV3.Liche::new, 0.6f, 1.99f, () -> AbstractSkeleton.createAttributes().add(Attributes.MAX_HEALTH, 40));
		PILLARD_DES_DUNES = reg("pillard_des_dunes", MobsV3.PillardDesDunes::new, 0.6f, 1.95f,
				() -> net.minecraft.world.entity.monster.illager.Pillager.createAttributes().add(Attributes.MAX_HEALTH, 30));
		ROI_OGRE = reg("roi_ogre", MobsV3.RoiOgre::new, 1.7f, 5.6f,
				() -> zombie(700, 13, 0.23).get().add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.ARMOR, 9));
		SEIGNEUR_DES_TEMPETES = reg("seigneur_des_tempetes", MobsV3.SeigneurDesTempetes::new, 1.5f, 5.0f,
				() -> zombie(1600, 19, 0.27).get().add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.ARMOR, 12));
		// Boss (invoqués avec un Sceau de convocation).
		ROI_DES_GOULES = reg("roi_des_goules", Bosses.RoiDesGoules::new, 1.3f, 4.2f,
				() -> zombie(400, 9, 0.25).get().add(Attributes.KNOCKBACK_RESISTANCE, 0.8).add(Attributes.ARMOR, 6));
		COLOSSE_DE_LA_FORET = reg("colosse_de_la_foret", Bosses.ColosseDeLaForet::new, 1.8f, 5.8f,
				() -> zombie(283, 11, 0.22).get().add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.ARMOR, 10));
		YETI_ALPHA = reg("yeti_alpha", Bosses.YetiAlpha::new, 1.5f, 4.8f,
				() -> zombie(241, 8, 0.27).get().add(Attributes.KNOCKBACK_RESISTANCE, 0.9).add(Attributes.ARMOR, 12));
		GARDIEN_DES_SABLES = reg("gardien_des_sables", Bosses.GardienDesSables::new, 1.4f, 4.4f,
				() -> zombie(281, 9, 0.25).get().add(Attributes.KNOCKBACK_RESISTANCE, 0.9).add(Attributes.ARMOR, 10));
		HERAUT_DU_NEANT = reg("heraut_du_neant", Bosses.HerautDuNeant::new, 1.4f, 5.2f,
				() -> zombie(232, 7, 0.28).get().add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.ARMOR, 16));
		// Boss cachés : ils donnent les éléments cachés (temps, espace).
		GARDIEN_DU_TEMPS = reg("gardien_du_temps", Bosses.GardienDuTemps::new, 1.4f, 5.0f,
				() -> zombie(360, 8, 0.27).get().add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.ARMOR, 18));
		GARDIEN_DE_L_ESPACE = reg("gardien_de_l_espace", Bosses.GardienDeLEspace::new, 1.6f, 5.6f,
				() -> zombie(550, 9, 0.26).get().add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.ARMOR, 20));
		// Boss du Nether et de l'End (apparition rare près des joueurs de haut niveau).
		SOUVERAIN_DES_BRAISES = reg("souverain_des_braises", Bosses.SouverainDesBraises::new, 1.6f, 4.8f,
				() -> zombie(400, 7, 0.26).get().add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.ARMOR, 14));
		ARCHONTE_DU_VIDE = reg("archonte_du_vide", Bosses.ArchonteDuVide::new, 1.2f, 5.2f,
				() -> zombie(370, 9, 0.28).get().add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.ARMOR, 16));
		// Jumeaux du raid de la Citadelle du Crépuscule.
		ROI_DU_CREPUSCULE = reg("roi_du_crepuscule", Bosses.RoiDuCrepuscule::new, 1.4f, 5.0f,
				() -> zombie(90, 9, 0.26).get().add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.ARMOR, 16));
		DAME_DE_LA_NUIT = reg("dame_de_la_nuit", Bosses.DameDeLaNuit::new, 1.0f, 4.4f,
				() -> zombie(70, 8, 0.3).get().add(Attributes.KNOCKBACK_RESISTANCE, 0.8).add(Attributes.ARMOR, 10));
		// Boss de l'Épreuve des Éléments (Temple des Éléments).
		AVATAR_DES_ELEMENTS = reg("avatar_des_elements", Bosses.AvatarDesElements::new, 1.5f, 5.4f,
				() -> zombie(300, 11, 0.27).get().add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.ARMOR, 14));
		SCEAUX.add(seal("sceau_roi_des_goules", () -> ROI_DES_GOULES, 15, "le Roi des goules"));
		SCEAUX.add(seal("sceau_colosse_de_la_foret", () -> COLOSSE_DE_LA_FORET, 45, "le Colosse de la forêt"));
		SCEAUX.add(seal("sceau_yeti_alpha", () -> YETI_ALPHA, 80, "le Yéti alpha"));
		SCEAUX.add(seal("sceau_roi_ogre", () -> ROI_OGRE, 33, "le Roi ogre"));

		// Les monstres vanilla ne restent que dans les biomes de départ.
		BiomeModifications.create(RpgMod.id("monstres_vanilla_depart")).add(ModificationPhase.REMOVALS,
				BiomeSelectors.foundInOverworld().and(BiomeSelectors.excludeByKey(STARTING)), ctx -> {
					var spawns = ctx.getMobSpawnSettings();
					for (EntityType<?> t : new EntityType<?>[]{EntityTypes.ZOMBIE, EntityTypes.ZOMBIE_VILLAGER, EntityTypes.SKELETON,
							EntityTypes.SPIDER, EntityTypes.CREEPER, EntityTypes.WITCH, EntityTypes.HUSK, EntityTypes.STRAY, EntityTypes.BOGGED}) {
						spawns.removeSpawnsOfEntityType(t);
					}
				});

		// Palier 2.
		spawn(GOULE_DES_MARAIS, 100, 2, 4, Biomes.SWAMP, Biomes.TAIGA, Biomes.SNOWY_TAIGA, Biomes.OLD_GROWTH_PINE_TAIGA, Biomes.OLD_GROWTH_SPRUCE_TAIGA);
		spawn(BRIGAND_DES_STEPPES, 90, 1, 3, Biomes.SAVANNA, Biomes.SAVANNA_PLATEAU, Biomes.MEADOW, Biomes.TAIGA, Biomes.BIRCH_FOREST,
				Biomes.OLD_GROWTH_BIRCH_FOREST, Biomes.DAPPLED_FOREST);
		spawn(ARAIGNEE_TISSEUSE, 80, 1, 2, Biomes.BIRCH_FOREST, Biomes.OLD_GROWTH_BIRCH_FOREST, Biomes.DAPPLED_FOREST, Biomes.SWAMP,
				Biomes.SAVANNA, Biomes.DARK_FOREST, Biomes.JUNGLE);
		spawn(CHAMPIGNON_EXPLOSIF, 70, 1, 1, Biomes.SAVANNA, Biomes.TAIGA, Biomes.SWAMP, Biomes.BIRCH_FOREST, Biomes.DAPPLED_FOREST,
				Biomes.MEADOW, Biomes.JUNGLE, Biomes.DARK_FOREST, Biomes.PALE_GARDEN, Biomes.CHERRY_GROVE, Biomes.MANGROVE_SWAMP,
				Biomes.MUSHROOM_FIELDS, Biomes.DESERT, Biomes.BADLANDS);
		// Palier 3.
		spawn(RODEUR_DE_JUNGLE, 100, 2, 3, Biomes.JUNGLE, Biomes.SPARSE_JUNGLE, Biomes.BAMBOO_JUNGLE, Biomes.MANGROVE_SWAMP,
				Biomes.DARK_FOREST, Biomes.PALE_GARDEN, Biomes.CHERRY_GROVE, Biomes.LUSH_CAVES);
		spawn(ARCHER_SYLVESTRE, 90, 1, 2, Biomes.JUNGLE, Biomes.BAMBOO_JUNGLE, Biomes.DARK_FOREST, Biomes.PALE_GARDEN, Biomes.CHERRY_GROVE);
		spawn(ANCIEN_FORET_SOMBRE, 4, 1, 1, Biomes.DARK_FOREST, Biomes.PALE_GARDEN);
		// Palier 4.
		spawn(MOMIE_DES_SABLES, 110, 2, 4, Biomes.DESERT, Biomes.BADLANDS, Biomes.ERODED_BADLANDS, Biomes.WOODED_BADLANDS);
		spawn(SPECTRE_DE_GIVRE, 100, 1, 3, Biomes.SNOWY_PLAINS, Biomes.ICE_SPIKES, Biomes.SNOWY_SLOPES, Biomes.GROVE,
				Biomes.FROZEN_PEAKS, Biomes.DRIPSTONE_CAVES);
		// Palier 5.
		spawn(YETI, 60, 1, 2, Biomes.SNOWY_SLOPES, Biomes.GROVE, Biomes.FROZEN_PEAKS, Biomes.JAGGED_PEAKS, Biomes.STONY_PEAKS,
				Biomes.WINDSWEPT_HILLS, Biomes.WINDSWEPT_GRAVELLY_HILLS, Biomes.WINDSWEPT_FOREST);
		spawn(SPECTRE_DE_GIVRE, 60, 1, 2, Biomes.JAGGED_PEAKS, Biomes.STONY_PEAKS, Biomes.WINDSWEPT_HILLS);
		// Nouveaux monstres.
		spawn(CHEVALIER_DECHU, 50, 1, 2, Biomes.MEADOW, Biomes.BIRCH_FOREST, Biomes.OLD_GROWTH_BIRCH_FOREST, Biomes.DARK_FOREST, Biomes.CHERRY_GROVE);
		spawn(SORCIERE_DES_MARAIS, 35, 1, 1, Biomes.SWAMP, Biomes.MANGROVE_SWAMP);
		spawn(VASE_TOXIQUE, 50, 1, 3, Biomes.SWAMP, Biomes.MANGROVE_SWAMP, Biomes.LUSH_CAVES);
		spawn(ARAIGNEE_DES_CAVERNES, 70, 1, 3, Biomes.DRIPSTONE_CAVES, Biomes.LUSH_CAVES, Biomes.WINDSWEPT_HILLS, Biomes.STONY_PEAKS);
		spawn(ESPRIT_DE_BRAISE, 45, 1, 2, Biomes.DESERT, Biomes.BADLANDS, Biomes.ERODED_BADLANDS);
		spawn(BETE_DES_BADLANDS, 15, 1, 1, Biomes.BADLANDS, Biomes.WOODED_BADLANDS, Biomes.ERODED_BADLANDS, Biomes.SAVANNA_PLATEAU);
		spawn(CULTISTE_DU_NEANT, 25, 1, 1, Biomes.WINDSWEPT_HILLS, Biomes.WINDSWEPT_FOREST, Biomes.JAGGED_PEAKS, Biomes.STONY_PEAKS, Biomes.FROZEN_PEAKS,
				Biomes.SULFUR_CAVES);
		spawn(GOBELIN_VOLEUR, 40, 2, 4, Biomes.MEADOW, Biomes.BIRCH_FOREST, Biomes.SAVANNA, Biomes.TAIGA, Biomes.DARK_FOREST, Biomes.SPARSE_JUNGLE);
		spawn(OGRE_DES_COLLINES, 10, 1, 1, Biomes.WINDSWEPT_HILLS, Biomes.WINDSWEPT_GRAVELLY_HILLS, Biomes.SAVANNA_PLATEAU, Biomes.MEADOW, Biomes.STONY_PEAKS);
		spawn(SCORPION_GEANT, 45, 1, 2, Biomes.DESERT, Biomes.BADLANDS, Biomes.ERODED_BADLANDS, Biomes.WOODED_BADLANDS);
		spawn(PILLARD_DES_DUNES, 40, 1, 3, Biomes.DESERT, Biomes.BADLANDS, Biomes.SAVANNA_PLATEAU);
		spawn(LICHE, 30, 1, 1, Biomes.DEEP_DARK, Biomes.DRIPSTONE_CAVES, Biomes.DARK_FOREST, Biomes.PALE_GARDEN, Biomes.SNOWY_TAIGA);
		spawn(GOULE_DES_MARAIS, 60, 1, 3, Biomes.DEEP_OCEAN, Biomes.MUSHROOM_FIELDS, Biomes.SULFUR_CAVES, Biomes.WINDSWEPT_SAVANNA);
	}

	@SafeVarargs
	private static void spawn(EntityType<?> type, int weight, int min, int max, ResourceKey<Biome>... biomes) {
		BiomeModifications.addSpawn(BiomeSelectors.includeByKey(biomes), MobCategory.MONSTER, type, weight, min, max);
	}
}
