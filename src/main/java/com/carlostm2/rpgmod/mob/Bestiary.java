package com.carlostm2.rpgmod.mob;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.item.Economy;
import com.carlostm2.rpgmod.item.ItemRarity;
import com.carlostm2.rpgmod.world.MobLevels;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.illager.Evoker;
import net.minecraft.world.entity.monster.illager.Pillager;
import net.minecraft.world.entity.monster.illager.Vindicator;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Bestiaire : des dizaines de monstres décrits par une simple fiche (modèle de base, taille, statistiques, effet au
 * coup, rareté, région). Inspiré des zones de Wynncraft, des MMORPG classiques et des webtoons de chasseurs.
 * Les textures sont générées par tools (recoloration des textures vanilla) ; les noms sont dans les fichiers de langue.
 */
public final class Bestiary {
	public enum Kind { ZOMBIE, SKELETON, SPIDER, PILLAGER, VINDICATOR, EVOKER, WITCH, BLAZE, CREEPER }

	/** Effet de leurs coups. */
	public enum Hit { NONE, POISON, SLOW, WITHER, FIRE, WEAK, BLIND, DARK, HUNGER, LEVITATE, FREEZE, KNOCK, DRAIN, NAUSEA, BLEED, STEAL }

	public record Def(String id, Kind kind, float scale, double hp, double dmg, double speed, double armor, Hit hit, ItemRarity rarity, String zone, int weight) {
	}

	public static final List<Def> DEFS = List.of(
			new Def("epouvantail_maudit", Kind.ZOMBIE, 1.0f, 22, 3, 0.24, 2, Hit.WEAK, ItemRarity.COMMUN, "plaines", 30),
			new Def("hobgobelin", Kind.ZOMBIE, 1.1f, 30, 4, 0.26, 3, Hit.NONE, ItemRarity.COMMUN, "plaines", 30),
			new Def("gobelin_chaman", Kind.WITCH, 0.7f, 24, 3, 0.27, 0, Hit.POISON, ItemRarity.RARE, "foret", 18),
			new Def("gobelin_archer", Kind.SKELETON, 0.65f, 18, 3, 0.3, 0, Hit.NONE, ItemRarity.COMMUN, "foret", 28),
			new Def("loup_garou", Kind.ZOMBIE, 1.25f, 48, 7, 0.3, 3, Hit.BLEED, ItemRarity.RARE, "foret", 14),
			new Def("bandit_de_grand_chemin", Kind.VINDICATOR, 1.0f, 30, 5, 0.3, 2, Hit.STEAL, ItemRarity.COMMUN, "plaines", 22),
			new Def("arbaletrier_renegat", Kind.PILLAGER, 1.0f, 26, 4, 0.3, 2, Hit.NONE, ItemRarity.COMMUN, "foret", 22),
			new Def("fourmi_soldat", Kind.SPIDER, 0.6f, 16, 3, 0.34, 4, Hit.NONE, ItemRarity.COMMUN, "plaines", 30),
			new Def("fourmi_guerriere", Kind.SPIDER, 0.9f, 34, 6, 0.32, 7, Hit.BLEED, ItemRarity.RARE, "savane", 16),
			new Def("champignon_rodeur", Kind.CREEPER, 0.8f, 20, 0, 0.25, 0, Hit.NONE, ItemRarity.COMMUN, "foret_sombre", 20),
			new Def("esprit_des_bois", Kind.BLAZE, 0.8f, 20, 4, 0.28, 0, Hit.POISON, ItemRarity.RARE, "foret", 10),
			new Def("treant_corrompu", Kind.ZOMBIE, 1.7f, 90, 9, 0.2, 8, Hit.SLOW, ItemRarity.RARE, "foret_sombre", 10),
			new Def("sorciere_des_ronces", Kind.WITCH, 1.0f, 30, 4, 0.25, 0, Hit.POISON, ItemRarity.RARE, "foret_sombre", 14),
			new Def("veuve_noire", Kind.SPIDER, 1.1f, 32, 6, 0.32, 2, Hit.POISON, ItemRarity.RARE, "foret_sombre", 16),
			new Def("noyeur_des_marais", Kind.ZOMBIE, 1.0f, 34, 5, 0.24, 2, Hit.SLOW, ItemRarity.COMMUN, "marais", 26),
			new Def("crapaud_gobeur", Kind.CREEPER, 1.3f, 40, 0, 0.22, 2, Hit.NONE, ItemRarity.RARE, "marais", 12),
			new Def("hydre_des_vases", Kind.ZOMBIE, 1.6f, 85, 8, 0.22, 5, Hit.POISON, ItemRarity.EPIQUE, "marais", 6),
			new Def("moustique_geant", Kind.BLAZE, 0.6f, 14, 3, 0.3, 0, Hit.DRAIN, ItemRarity.COMMUN, "marais", 22),
			new Def("scarabee_des_sables", Kind.SPIDER, 0.7f, 22, 4, 0.33, 6, Hit.NONE, ItemRarity.COMMUN, "desert", 30),
			new Def("momie_royale", Kind.ZOMBIE, 1.2f, 60, 7, 0.22, 6, Hit.WEAK, ItemRarity.EPIQUE, "desert", 6),
			new Def("djinn_des_dunes", Kind.BLAZE, 1.1f, 40, 6, 0.3, 0, Hit.FIRE, ItemRarity.EPIQUE, "desert", 6),
			new Def("nomade_maudit", Kind.PILLAGER, 1.0f, 30, 5, 0.3, 2, Hit.FIRE, ItemRarity.COMMUN, "desert", 22),
			new Def("squelette_des_sables", Kind.SKELETON, 1.0f, 24, 4, 0.27, 1, Hit.SLOW, ItemRarity.COMMUN, "desert", 26),
			new Def("coyote_enrage", Kind.ZOMBIE, 0.8f, 24, 5, 0.36, 0, Hit.BLEED, ItemRarity.COMMUN, "badlands", 24),
			new Def("golem_d_argile", Kind.ZOMBIE, 1.8f, 110, 10, 0.18, 10, Hit.KNOCK, ItemRarity.RARE, "badlands", 8),
			new Def("pilleur_de_tombes", Kind.VINDICATOR, 1.0f, 32, 6, 0.32, 2, Hit.STEAL, ItemRarity.RARE, "badlands", 14),
			new Def("chasseur_de_tetes", Kind.VINDICATOR, 1.05f, 36, 7, 0.31, 2, Hit.BLEED, ItemRarity.RARE, "jungle", 14),
			new Def("singe_hurleur", Kind.ZOMBIE, 1.1f, 36, 6, 0.34, 1, Hit.NAUSEA, ItemRarity.COMMUN, "jungle", 24),
			new Def("serpent_emeraude", Kind.SPIDER, 0.8f, 26, 5, 0.34, 1, Hit.POISON, ItemRarity.COMMUN, "jungle", 24),
			new Def("chaman_de_la_jungle", Kind.EVOKER, 1.0f, 40, 5, 0.28, 1, Hit.POISON, ItemRarity.EPIQUE, "jungle", 6),
			new Def("lion_des_steppes", Kind.ZOMBIE, 1.15f, 44, 8, 0.34, 2, Hit.BLEED, ItemRarity.RARE, "savane", 12),
			new Def("hyene_rieuse", Kind.ZOMBIE, 0.85f, 24, 4, 0.36, 0, Hit.WEAK, ItemRarity.COMMUN, "savane", 26),
			new Def("orc_des_glaces", Kind.ZOMBIE, 1.2f, 54, 8, 0.27, 5, Hit.FREEZE, ItemRarity.RARE, "neige", 14),
			new Def("haut_orc", Kind.ZOMBIE, 1.35f, 80, 10, 0.26, 7, Hit.KNOCK, ItemRarity.EPIQUE, "montagne", 6),
			new Def("loup_de_givre", Kind.ZOMBIE, 0.9f, 30, 6, 0.36, 2, Hit.FREEZE, ItemRarity.COMMUN, "neige", 24),
			new Def("elementaire_de_glace", Kind.BLAZE, 1.0f, 36, 5, 0.27, 3, Hit.FREEZE, ItemRarity.RARE, "neige", 10),
			new Def("troll_des_montagnes", Kind.ZOMBIE, 1.9f, 130, 12, 0.2, 8, Hit.KNOCK, ItemRarity.EPIQUE, "montagne", 5),
			new Def("harpie", Kind.BLAZE, 0.9f, 26, 5, 0.3, 0, Hit.LEVITATE, ItemRarity.COMMUN, "montagne", 18),
			new Def("kobold_mineur", Kind.ZOMBIE, 0.7f, 20, 4, 0.3, 4, Hit.STEAL, ItemRarity.COMMUN, "montagne", 26),
			new Def("sentinelle_de_pierre", Kind.SKELETON, 1.2f, 50, 6, 0.24, 8, Hit.SLOW, ItemRarity.RARE, "montagne", 10),
			new Def("chasseur_de_la_taiga", Kind.PILLAGER, 1.0f, 30, 5, 0.3, 2, Hit.SLOW, ItemRarity.COMMUN, "taiga", 24),
			new Def("ours_berserker", Kind.ZOMBIE, 1.5f, 90, 10, 0.28, 4, Hit.BLEED, ItemRarity.EPIQUE, "taiga", 6),
			new Def("druide_dechu", Kind.EVOKER, 1.0f, 40, 5, 0.28, 1, Hit.SLOW, ItemRarity.RARE, "taiga", 10),
			new Def("naga", Kind.ZOMBIE, 1.15f, 46, 7, 0.3, 4, Hit.POISON, ItemRarity.RARE, "cote", 12),
			new Def("crabe_colosse", Kind.SPIDER, 1.4f, 60, 8, 0.26, 12, Hit.KNOCK, ItemRarity.RARE, "cote", 10),
			new Def("pirate_fantome", Kind.SKELETON, 1.0f, 32, 5, 0.28, 2, Hit.WEAK, ItemRarity.COMMUN, "cote", 22),
			new Def("sirene_des_recifs", Kind.WITCH, 1.0f, 30, 4, 0.28, 0, Hit.NAUSEA, ItemRarity.RARE, "cote", 12),
			new Def("troglodyte", Kind.ZOMBIE, 0.9f, 30, 5, 0.3, 2, Hit.BLIND, ItemRarity.COMMUN, "grottes", 28),
			new Def("ver_des_profondeurs", Kind.SPIDER, 1.3f, 50, 7, 0.28, 6, Hit.HUNGER, ItemRarity.RARE, "grottes", 12),
			new Def("chauve_souris_vampire", Kind.BLAZE, 0.5f, 14, 3, 0.32, 0, Hit.DRAIN, ItemRarity.COMMUN, "grottes", 22),
			new Def("golem_de_cristal", Kind.ZOMBIE, 1.1f, 100, 9, 0.2, 12, Hit.KNOCK, ItemRarity.EPIQUE, "grottes", 5),
			new Def("mineur_maudit", Kind.SKELETON, 1.0f, 28, 4, 0.27, 3, Hit.HUNGER, ItemRarity.COMMUN, "grottes", 24),
			new Def("fourmi_reine", Kind.SPIDER, 1.8f, 140, 10, 0.24, 10, Hit.POISON, ItemRarity.LEGENDAIRE, "grottes", 2),
			new Def("chevalier_de_l_ombre", Kind.VINDICATOR, 1.15f, 70, 10, 0.3, 8, Hit.DARK, ItemRarity.EPIQUE, "grottes", 5),
			new Def("demon_mineur", Kind.ZOMBIE, 1.0f, 40, 7, 0.3, 3, Hit.FIRE, ItemRarity.COMMUN, "nether", 24),
			new Def("diablotin", Kind.BLAZE, 0.6f, 22, 4, 0.32, 0, Hit.FIRE, ItemRarity.COMMUN, "nether", 26),
			new Def("chien_des_enfers", Kind.ZOMBIE, 0.9f, 36, 7, 0.36, 2, Hit.FIRE, ItemRarity.RARE, "nether", 16),
			new Def("seigneur_de_magma", Kind.ZOMBIE, 1.7f, 140, 13, 0.22, 10, Hit.FIRE, ItemRarity.EPIQUE, "nether", 5),
			new Def("squelette_cendreux", Kind.SKELETON, 1.0f, 34, 6, 0.28, 3, Hit.WITHER, ItemRarity.RARE, "nether", 16),
			new Def("araignee_de_lave", Kind.SPIDER, 1.0f, 36, 6, 0.32, 4, Hit.FIRE, ItemRarity.RARE, "nether", 14),
			new Def("pretre_des_flammes", Kind.EVOKER, 1.0f, 50, 6, 0.28, 2, Hit.FIRE, ItemRarity.EPIQUE, "nether", 6),
			new Def("rodeur_du_vide", Kind.ZOMBIE, 1.1f, 70, 10, 0.32, 5, Hit.DARK, ItemRarity.RARE, "end", 16),
			new Def("sentinelle_d_ender", Kind.SKELETON, 1.1f, 60, 8, 0.28, 6, Hit.LEVITATE, ItemRarity.RARE, "end", 14),
			new Def("devoreur_d_etoiles", Kind.SPIDER, 1.5f, 110, 12, 0.3, 8, Hit.DARK, ItemRarity.EPIQUE, "end", 6),
			new Def("oracle_du_neant", Kind.EVOKER, 1.0f, 80, 9, 0.28, 4, Hit.LEVITATE, ItemRarity.LEGENDAIRE, "end", 3),
			new Def("horreur_sans_visage", Kind.ZOMBIE, 1.3f, 60, 7.2, 0.28, 6, Hit.DARK, ItemRarity.EPIQUE, "abysses", 0),
			new Def("ame_errante", Kind.BLAZE, 0.9f, 39, 5.8, 0.3, 0, Hit.WEAK, ItemRarity.RARE, "abysses", 0),
			new Def("chevalier_abyssal", Kind.VINDICATOR, 1.2f, 48, 6.5, 0.3, 10, Hit.WITHER, ItemRarity.EPIQUE, "abysses", 0),
			new Def("rampant_abyssal", Kind.SPIDER, 1.2f, 39, 5.8, 0.33, 6, Hit.BLIND, ItemRarity.RARE, "abysses", 0),
			new Def("traqueur_du_sculk", Kind.SPIDER, 1.3f, 60, 7.2, 0.36, 8, Hit.DARK, ItemRarity.EPIQUE, "profond_sculk", 0),
			new Def("sentinelle_du_gouffre", Kind.SKELETON, 1.2f, 39, 5.8, 0.3, 12, Hit.BLIND, ItemRarity.RARE, "profond_sculk", 0),
			new Def("colosse_d_amethyste", Kind.ZOMBIE, 1.7f, 60, 7.2, 0.26, 16, Hit.KNOCK, ItemRarity.EPIQUE, "profond_cristal", 0),
			new Def("oracle_prismatique", Kind.EVOKER, 1.05f, 39, 5.8, 0.3, 6, Hit.NAUSEA, ItemRarity.RARE, "profond_cristal", 0),
			new Def("chevalier_de_la_fournaise", Kind.VINDICATOR, 1.3f, 60, 7.2, 0.3, 14, Hit.FIRE, ItemRarity.EPIQUE, "profond_fournaise", 0),
			new Def("demon_des_profondeurs", Kind.BLAZE, 1.2f, 39, 5.8, 0.33, 6, Hit.WITHER, ItemRarity.RARE, "profond_fournaise", 0),
			new Def("molosse_d_ombre", Kind.ZOMBIE, 1.1f, 39, 5.8, 0.38, 6, Hit.DARK, ItemRarity.RARE, "ombres_foret", 0),
			new Def("assassin_crepusculaire", Kind.VINDICATOR, 1.0f, 48, 6.5, 0.36, 6, Hit.BLEED, ItemRarity.EPIQUE, "ombres_foret", 0),
			new Def("ame_dechiree", Kind.BLAZE, 1.1f, 48, 6.5, 0.32, 4, Hit.DRAIN, ItemRarity.EPIQUE, "ombres_marais", 0),
			new Def("noye_des_marais", Kind.ZOMBIE, 1.25f, 39, 5.8, 0.28, 10, Hit.SLOW, ItemRarity.RARE, "ombres_marais", 0),
			new Def("chevalier_cendreux", Kind.SKELETON, 1.2f, 48, 6.5, 0.3, 12, Hit.WITHER, ItemRarity.EPIQUE, "ombres_cendres", 0),
			new Def("pretre_du_crepuscule", Kind.EVOKER, 1.05f, 39, 5.8, 0.3, 5, Hit.BLIND, ItemRarity.RARE, "ombres_cendres", 0),
			new Def("golem_de_magma", Kind.ZOMBIE, 1.5f, 60, 7.2, 0.26, 10, Hit.FIRE, ItemRarity.EPIQUE, "plan_feu", 0),
			new Def("salamandre_ardente", Kind.SPIDER, 1.1f, 39, 5.8, 0.36, 5, Hit.FIRE, ItemRarity.RARE, "plan_feu", 0),
			new Def("sentinelle_de_givre", Kind.SKELETON, 1.1f, 39, 5.8, 0.3, 7, Hit.FREEZE, ItemRarity.RARE, "plan_eau", 0),
			new Def("naiade_glaciale", Kind.WITCH, 1.0f, 48, 6.5, 0.3, 4, Hit.SLOW, ItemRarity.EPIQUE, "plan_eau", 0),
			new Def("gardien_sylvestre", Kind.VINDICATOR, 1.35f, 60, 7.2, 0.28, 11, Hit.WEAK, ItemRarity.EPIQUE, "plan_terre", 0),
			new Def("druide_corrompu", Kind.EVOKER, 1.0f, 39, 5.8, 0.3, 4, Hit.POISON, ItemRarity.RARE, "plan_terre", 0),
			new Def("djinn_des_vents", Kind.BLAZE, 1.2f, 48, 6.5, 0.32, 4, Hit.KNOCK, ItemRarity.EPIQUE, "plan_air", 0),
			new Def("harpie_celeste", Kind.BLAZE, 0.95f, 39, 5.8, 0.36, 3, Hit.LEVITATE, ItemRarity.RARE, "plan_air", 0),
			new Def("valkyrie_dechue", Kind.VINDICATOR, 1.05f, 48, 6.5, 0.32, 7, Hit.LEVITATE, ItemRarity.EPIQUE, "archipel", 0),
			new Def("griffon_sauvage", Kind.ZOMBIE, 1.3f, 49, 6.3, 0.34, 4, Hit.LEVITATE, ItemRarity.RARE, "archipel", 0),
			new Def("elementaire_de_foudre", Kind.BLAZE, 1.1f, 48, 6.5, 0.3, 2, Hit.KNOCK, ItemRarity.EPIQUE, "archipel", 0),
			new Def("archer_des_nuages", Kind.SKELETON, 1.0f, 39, 5.8, 0.3, 3, Hit.SLOW, ItemRarity.RARE, "archipel", 0),
			new Def("goule_rampante", Kind.ZOMBIE, 0.75f, 26, 4, 0.32, 1, Hit.POISON, ItemRarity.COMMUN, "donjon_crypte_des_marais", 0),
			new Def("fossoyeur_maudit", Kind.VINDICATOR, 1.1f, 40, 6, 0.28, 3, Hit.WEAK, ItemRarity.RARE, "donjon_crypte_des_marais", 0),
			new Def("nuee_de_sangsues", Kind.SPIDER, 0.55f, 14, 3, 0.34, 0, Hit.DRAIN, ItemRarity.COMMUN, "donjon_crypte_des_marais", 0),
			new Def("chevalier_squelette", Kind.SKELETON, 1.15f, 40, 6, 0.28, 6, Hit.NONE, ItemRarity.RARE, "donjon_mine_abandonnee", 0),
			new Def("mineur_fantome", Kind.ZOMBIE, 0.95f, 28, 4, 0.28, 2, Hit.BLIND, ItemRarity.COMMUN, "donjon_mine_abandonnee", 0),
			new Def("araignee_des_rails", Kind.SPIDER, 0.7f, 20, 4, 0.36, 2, Hit.POISON, ItemRarity.COMMUN, "donjon_mine_abandonnee", 0),
			new Def("brute_du_repaire", Kind.VINDICATOR, 1.4f, 70, 9, 0.26, 5, Hit.KNOCK, ItemRarity.RARE, "donjon_repaire_des_brigands", 0),
			new Def("lanceur_de_couteaux", Kind.PILLAGER, 0.95f, 28, 5, 0.32, 1, Hit.BLEED, ItemRarity.COMMUN, "donjon_repaire_des_brigands", 0),
			new Def("chien_de_garde", Kind.ZOMBIE, 0.7f, 22, 5, 0.38, 1, Hit.BLEED, ItemRarity.COMMUN, "donjon_repaire_des_brigands", 0),
			new Def("guerrier_jaguar", Kind.VINDICATOR, 1.1f, 50, 8, 0.34, 3, Hit.BLEED, ItemRarity.RARE, "donjon_ruines_de_la_jungle", 0),
			new Def("statue_vivante", Kind.ZOMBIE, 1.5f, 90, 9, 0.18, 12, Hit.SLOW, ItemRarity.RARE, "donjon_ruines_de_la_jungle", 0),
			new Def("liane_carnivore", Kind.CREEPER, 0.9f, 30, 0, 0.22, 2, Hit.NONE, ItemRarity.COMMUN, "donjon_ruines_de_la_jungle", 0),
			new Def("eclat_vivant", Kind.BLAZE, 0.6f, 26, 5, 0.3, 4, Hit.SLOW, ItemRarity.COMMUN, "donjon_caverne_de_cristal", 0),
			new Def("golem_d_amethyste", Kind.ZOMBIE, 1.8f, 130, 11, 0.18, 14, Hit.KNOCK, ItemRarity.EPIQUE, "donjon_caverne_de_cristal", 0),
			new Def("tisseur_de_quartz", Kind.SPIDER, 1.0f, 40, 7, 0.32, 6, Hit.BLIND, ItemRarity.RARE, "donjon_caverne_de_cristal", 0),
			new Def("pretre_des_profondeurs", Kind.EVOKER, 1.0f, 60, 7, 0.28, 3, Hit.NAUSEA, ItemRarity.EPIQUE, "donjon_temple_englouti", 0),
			new Def("homme_poisson", Kind.ZOMBIE, 1.05f, 44, 7, 0.3, 4, Hit.SLOW, ItemRarity.COMMUN, "donjon_temple_englouti", 0),
			new Def("crabe_des_abysses", Kind.SPIDER, 1.25f, 60, 8, 0.26, 12, Hit.KNOCK, ItemRarity.RARE, "donjon_temple_englouti", 0),
			new Def("dryade_corrompue", Kind.WITCH, 1.0f, 40, 5, 0.28, 1, Hit.POISON, ItemRarity.RARE, "donjon_racines_de_l_ancien", 0),
			new Def("larve_de_racine", Kind.SPIDER, 0.6f, 20, 4, 0.32, 3, Hit.HUNGER, ItemRarity.COMMUN, "donjon_racines_de_l_ancien", 0),
			new Def("gardien_d_ecorce", Kind.ZOMBIE, 1.6f, 100, 10, 0.2, 10, Hit.SLOW, ItemRarity.EPIQUE, "donjon_racines_de_l_ancien", 0),
			new Def("scarabee_sacre", Kind.SPIDER, 0.65f, 24, 5, 0.34, 8, Hit.NONE, ItemRarity.COMMUN, "donjon_tombeau_des_sables", 0),
			new Def("pretre_momifie", Kind.EVOKER, 1.0f, 60, 7, 0.26, 4, Hit.WEAK, ItemRarity.RARE, "donjon_tombeau_des_sables", 0),
			new Def("chacal_d_anubis", Kind.VINDICATOR, 1.15f, 64, 9, 0.32, 5, Hit.BLEED, ItemRarity.EPIQUE, "donjon_tombeau_des_sables", 0),
			new Def("golem_de_givre", Kind.ZOMBIE, 1.75f, 140, 12, 0.18, 12, Hit.FREEZE, ItemRarity.EPIQUE, "donjon_glacier_hurlant", 0),
			new Def("banshee_des_neiges", Kind.BLAZE, 0.9f, 40, 7, 0.3, 0, Hit.FREEZE, ItemRarity.RARE, "donjon_glacier_hurlant", 0),
			new Def("archer_givre", Kind.SKELETON, 1.0f, 40, 7, 0.28, 3, Hit.FREEZE, ItemRarity.COMMUN, "donjon_glacier_hurlant", 0),
			new Def("apotre_du_neant", Kind.EVOKER, 1.05f, 90, 10, 0.28, 4, Hit.DARK, ItemRarity.EPIQUE, "donjon_citadelle_du_neant", 0),
			new Def("ombre_devorante", Kind.ZOMBIE, 1.2f, 90, 12, 0.32, 4, Hit.DRAIN, ItemRarity.RARE, "donjon_citadelle_du_neant", 0),
			new Def("veilleur_de_l_abime", Kind.SKELETON, 1.25f, 80, 10, 0.28, 8, Hit.LEVITATE, ItemRarity.RARE, "donjon_citadelle_du_neant", 0),
			new Def("gnoll_pillard", Kind.ZOMBIE, 1.15f, 40, 6, 0.32, 2, Hit.BLEED, ItemRarity.COMMUN, "savane", 22),
			new Def("minotaure", Kind.ZOMBIE, 1.85f, 150, 13, 0.26, 8, Hit.KNOCK, ItemRarity.EPIQUE, "badlands", 4),
			new Def("feu_follet", Kind.BLAZE, 0.45f, 14, 3, 0.32, 0, Hit.BLIND, ItemRarity.COMMUN, "marais", 20),
			new Def("liche_mineure", Kind.EVOKER, 1.0f, 70, 8, 0.27, 4, Hit.WITHER, ItemRarity.EPIQUE, "foret_sombre", 4),
			new Def("yeti_juvenile", Kind.ZOMBIE, 0.8f, 34, 5, 0.3, 3, Hit.FREEZE, ItemRarity.COMMUN, "neige", 20),
			new Def("wyverne_des_falaises", Kind.BLAZE, 1.3f, 80, 10, 0.32, 3, Hit.KNOCK, ItemRarity.EPIQUE, "montagne", 4),
			new Def("kappa", Kind.ZOMBIE, 0.8f, 30, 5, 0.3, 4, Hit.NAUSEA, ItemRarity.COMMUN, "cote", 20),
			new Def("golem_de_mousse", Kind.ZOMBIE, 1.6f, 100, 9, 0.2, 8, Hit.SLOW, ItemRarity.RARE, "jungle", 8),
			new Def("bandit_masque", Kind.VINDICATOR, 0.95f, 32, 6, 0.33, 2, Hit.STEAL, ItemRarity.COMMUN, "taiga", 20),
			new Def("mante_geante", Kind.SPIDER, 1.35f, 60, 9, 0.34, 4, Hit.BLEED, ItemRarity.RARE, "plaines", 8),
			new Def("salamandre_de_feu", Kind.SPIDER, 0.85f, 40, 7, 0.34, 4, Hit.FIRE, ItemRarity.COMMUN, "nether", 20),
			new Def("basilic_des_sables", Kind.SPIDER, 1.6f, 110, 11, 0.28, 10, Hit.SLOW, ItemRarity.EPIQUE, "desert", 4),
			// Monstres entièrement custom (modèle propre, voir tools/formes.py et FormRenderer).
			new Def("scarabee_titan", Kind.SPIDER, 1.0f, 95, 9, 0.28, 14, Hit.KNOCK, ItemRarity.RARE, "desert", 8),
			new Def("rampant_des_abysses", Kind.SPIDER, 1.0f, 60, 8, 0.33, 4, Hit.POISON, ItemRarity.RARE, "grottes", 10),
			// Mimique : n'apparaît jamais seule, seulement quand on ouvre un coffre piégé (voir Mimics).
			new Def("mimique", Kind.ZOMBIE, 1.0f, 70, 8, 0.31, 8, Hit.BLEED, ItemRarity.EPIQUE, "aucune", 0)
	);

	/** Hitbox des monstres à forme custom (largeur, hauteur), quand celle du modèle de base ne colle pas. */
	private static final Map<String, float[]> BOX = Map.of(
			"golem_de_cristal", new float[]{1.5f, 2.5f},
			"scarabee_titan", new float[]{1.8f, 1.2f},
			"wyverne_des_falaises", new float[]{1.6f, 1.4f},
			"rampant_des_abysses", new float[]{1.2f, 0.7f},
			"mimique", new float[]{0.95f, 1.0f});

	private static final Map<Def, EntityType<? extends Mob>> TYPES = new LinkedHashMap<>();
	private static final Map<EntityType<?>, Def> BY_TYPE = new HashMap<>();
	private static final Map<Mob, Integer> STOLEN = new WeakHashMap<>();

	private Bestiary() {
	}

	public static Def def(EntityType<?> t) {
		return BY_TYPE.get(t);
	}

	public static EntityType<? extends Mob> type(Def d) {
		return TYPES.get(d);
	}

	public static Map<Def, EntityType<? extends Mob>> all() {
		return TYPES;
	}

	/** Monstres d'une région sans apparition naturelle (Abysses, Archipel) : tirés par le générateur de la dimension. */
	public static List<EntityType<? extends Mob>> pool(String zone) {
		List<EntityType<? extends Mob>> l = new ArrayList<>();
		for (var e : TYPES.entrySet()) if (e.getKey().zone().equals(zone)) l.add(e.getValue());
		return l;
	}

	private static Supplier<AttributeSupplier.Builder> attrs(Def d) {
		return () -> {
			AttributeSupplier.Builder b = switch (d.kind()) {
				case ZOMBIE -> Zombie.createAttributes();
				case SKELETON -> AbstractSkeleton.createAttributes();
				case SPIDER -> Spider.createAttributes();
				case PILLAGER -> Pillager.createAttributes();
				case VINDICATOR -> Vindicator.createAttributes();
				case EVOKER -> Evoker.createAttributes();
				case WITCH -> Witch.createAttributes();
				case BLAZE -> Blaze.createAttributes();
				case CREEPER -> Creeper.createAttributes();
			};
			return b.add(Attributes.MAX_HEALTH, d.hp()).add(Attributes.ATTACK_DAMAGE, d.dmg()).add(Attributes.MOVEMENT_SPEED, d.speed())
					.add(Attributes.ARMOR, d.armor()).add(Attributes.SCALE, d.scale()).add(Attributes.FOLLOW_RANGE, 32);
		};
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	private static EntityType<? extends Mob> reg(Def d) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, RpgMod.id(d.id()));
		EntityType.EntityFactory f = switch (d.kind()) {
			case ZOMBIE -> (EntityType.EntityFactory<BZombie>) BZombie::new;
			case SKELETON -> (EntityType.EntityFactory<BSkeleton>) BSkeleton::new;
			case SPIDER -> (EntityType.EntityFactory<BSpider>) BSpider::new;
			case PILLAGER -> (EntityType.EntityFactory<BPillager>) BPillager::new;
			case VINDICATOR -> (EntityType.EntityFactory<BVindicator>) BVindicator::new;
			case EVOKER -> (EntityType.EntityFactory<BEvoker>) BEvoker::new;
			case WITCH -> (EntityType.EntityFactory<BWitch>) BWitch::new;
			case BLAZE -> (EntityType.EntityFactory<BBlaze>) BBlaze::new;
			case CREEPER -> (EntityType.EntityFactory<BCreeper>) BCreeper::new;
		};
		float w = d.kind() == Kind.SPIDER ? 1.4f : 0.6f;
		float h = switch (d.kind()) {
			case SPIDER -> 0.9f;
			case BLAZE -> 1.8f;
			case CREEPER -> 1.7f;
			case SKELETON -> 1.99f;
			default -> 1.95f;
		};
		float[] box = BOX.get(d.id());
		if (box != null) {
			w = box[0];
			h = box[1];
		}
		EntityType type = FabricEntityType.Builder.createMob(f, MobCategory.MONSTER, b -> b
						.spawnPlacement(SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules)
						.defaultAttributes(attrs(d)))
				.sized(w, h).clientTrackingRange(8).build(key);
		return (EntityType<? extends Mob>) Registry.register(BuiltInRegistries.ENTITY_TYPE, key, type);
	}

	@SafeVarargs
	private static ResourceKey<Biome>[] b(ResourceKey<Biome>... k) {
		return k;
	}

	private static ResourceKey<Biome>[] biomes(String zone) {
		return switch (zone) {
			case "plaines" -> b(Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS, Biomes.MEADOW);
			case "foret" -> b(Biomes.FOREST, Biomes.BIRCH_FOREST, Biomes.FLOWER_FOREST, Biomes.OLD_GROWTH_BIRCH_FOREST);
			case "foret_sombre" -> b(Biomes.DARK_FOREST, Biomes.PALE_GARDEN);
			case "marais" -> b(Biomes.SWAMP, Biomes.MANGROVE_SWAMP);
			case "desert" -> b(Biomes.DESERT);
			case "badlands" -> b(Biomes.BADLANDS, Biomes.ERODED_BADLANDS, Biomes.WOODED_BADLANDS);
			case "savane" -> b(Biomes.SAVANNA, Biomes.SAVANNA_PLATEAU, Biomes.WINDSWEPT_SAVANNA);
			case "jungle" -> b(Biomes.JUNGLE, Biomes.SPARSE_JUNGLE, Biomes.BAMBOO_JUNGLE);
			case "taiga" -> b(Biomes.TAIGA, Biomes.OLD_GROWTH_PINE_TAIGA, Biomes.OLD_GROWTH_SPRUCE_TAIGA);
			case "neige" -> b(Biomes.SNOWY_PLAINS, Biomes.SNOWY_TAIGA, Biomes.ICE_SPIKES, Biomes.SNOWY_SLOPES, Biomes.GROVE, Biomes.FROZEN_PEAKS);
			case "montagne" -> b(Biomes.WINDSWEPT_HILLS, Biomes.WINDSWEPT_GRAVELLY_HILLS, Biomes.STONY_PEAKS, Biomes.WINDSWEPT_FOREST, Biomes.JAGGED_PEAKS);
			case "grottes" -> b(Biomes.DRIPSTONE_CAVES, Biomes.LUSH_CAVES, Biomes.DEEP_DARK);
			case "cote" -> b(Biomes.BEACH, Biomes.STONY_SHORE, Biomes.SNOWY_BEACH);
			case "nether" -> b(Biomes.NETHER_WASTES, Biomes.CRIMSON_FOREST, Biomes.WARPED_FOREST, Biomes.SOUL_SAND_VALLEY, Biomes.BASALT_DELTAS);
			case "end" -> b(Biomes.END_HIGHLANDS, Biomes.END_MIDLANDS, Biomes.SMALL_END_ISLANDS);
			default -> b();
		};
	}

	public static void init() {
		for (Def d : DEFS) {
			EntityType<? extends Mob> t = reg(d);
			TYPES.put(d, t);
			BY_TYPE.put(t, d);
			ResourceKey<Biome>[] where = biomes(d.zone());
			if (where.length > 0 && d.weight() > 0) {
				int max = d.rarity().ordinal() >= ItemRarity.EPIQUE.ordinal() ? 1 : d.scale() < 0.8f ? 4 : 2;
				BiomeModifications.addSpawn(BiomeSelectors.includeByKey(where), MobCategory.MONSTER, t, d.weight(), 1, max);
			}
			// Ingrédients de famille selon le modèle (zombie → famille zombie, etc.).
			com.carlostm2.rpgmod.item.Materials.copyFamily(t, switch (d.kind()) {
				case ZOMBIE -> net.minecraft.world.entity.EntityTypes.ZOMBIE;
				case SKELETON -> net.minecraft.world.entity.EntityTypes.SKELETON;
				case SPIDER -> net.minecraft.world.entity.EntityTypes.SPIDER;
				case PILLAGER, VINDICATOR, EVOKER -> net.minecraft.world.entity.EntityTypes.PILLAGER;
				case WITCH -> net.minecraft.world.entity.EntityTypes.WITCH;
				case BLAZE -> net.minecraft.world.entity.EntityTypes.BLAZE;
				case CREEPER -> net.minecraft.world.entity.EntityTypes.CREEPER;
			});
		}
	}

	// ------------------------------------------------------------------ comportement commun

	static void onHit(Mob self, LivingEntity target) {
		Def d = def(self.getType());
		if (d == null) return;
		switch (d.hit()) {
			case POISON -> RpgMob.effect(target, MobEffects.POISON, 80, 0);
			case SLOW -> RpgMob.effect(target, MobEffects.SLOWNESS, 60, 1);
			case WITHER -> RpgMob.effect(target, MobEffects.WITHER, 60, 0);
			case FIRE -> target.igniteForSeconds(4);
			case WEAK -> RpgMob.effect(target, MobEffects.WEAKNESS, 100, 0);
			case BLIND -> RpgMob.effect(target, MobEffects.BLINDNESS, 40, 0);
			case DARK -> RpgMob.effect(target, MobEffects.DARKNESS, 80, 0);
			case HUNGER -> RpgMob.effect(target, MobEffects.HUNGER, 120, 1);
			case LEVITATE -> RpgMob.effect(target, MobEffects.LEVITATION, 25, 1);
			case NAUSEA -> RpgMob.effect(target, MobEffects.NAUSEA, 100, 0);
			case BLEED -> RpgMob.effect(target, MobEffects.WITHER, 40, 1);
			case FREEZE -> {
				RpgMob.effect(target, MobEffects.SLOWNESS, 80, 2);
				target.setTicksFrozen(Math.min(300, target.getTicksFrozen() + 120));
			}
			case KNOCK -> {
				Vec3 push = target.position().subtract(self.position()).normalize().scale(1.2);
				target.setDeltaMovement(push.x, 0.45, push.z);
				if (target instanceof ServerPlayer sp) com.carlostm2.rpgmod.spell.Caster.setVelocity(sp, target.getDeltaMovement());
			}
			case DRAIN -> self.heal(2 + MobLevels.get(self) / 10f);
			case STEAL -> {
				if (target instanceof ServerPlayer p) {
					int take = Math.min(Economy.purse(p), 4 + MobLevels.get(self) * 2);
					if (take > 0) {
						Economy.setPurse(p, Economy.purse(p) - take);
						STOLEN.merge(self, take, Integer::sum);
						p.sendOverlayMessage(Component.literal("On t'a volé " + Economy.format(take) + " ! Récupère-les en l'abattant.").withStyle(ChatFormatting.GOLD));
					}
				}
			}
			default -> {
			}
		}
	}

	static void loot(Mob self, RandomSource r, Consumer<ItemStack> drop) {
		Def d = def(self.getType());
		if (d == null) return;
		Integer stolen = STOLEN.remove(self);
		if (stolen != null) for (ItemStack s : Economy.coins(stolen)) drop.accept(s);
		switch (d.kind()) {
			case ZOMBIE -> RpgMob.some(r, drop, Items.ROTTEN_FLESH, 0, 2);
			case SKELETON -> {
				RpgMob.some(r, drop, Items.BONE, 0, 2);
				RpgMob.some(r, drop, Items.ARROW, 0, 2);
			}
			case SPIDER -> {
				RpgMob.some(r, drop, Items.STRING, 0, 2);
				RpgMob.chance(r, drop, Items.SPIDER_EYE, 0.3f);
			}
			case PILLAGER, VINDICATOR, EVOKER -> RpgMob.chance(r, drop, Items.EMERALD, 0.2f);
			case WITCH -> {
				RpgMob.chance(r, drop, Items.GLOWSTONE_DUST, 0.4f);
				RpgMob.chance(r, drop, Items.REDSTONE, 0.4f);
			}
			case BLAZE -> RpgMob.chance(r, drop, Items.BLAZE_POWDER, 0.35f);
			case CREEPER -> RpgMob.some(r, drop, Items.GUNPOWDER, 0, 2);
		}
	}

	// ------------------------------------------------------------------ classes par modèle

	public static class BZombie extends Mobs.RpgZombie {
		public BZombie(EntityType<? extends Zombie> t, Level l) {
			super(t, l);
		}

		@Override
		public void onHit(LivingEntity target) {
			Bestiary.onHit(this, target);
		}

		@Override
		public void loot(RandomSource r, Consumer<ItemStack> drop) {
			Bestiary.loot(this, r, drop);
		}
	}

	public static class BSkeleton extends Skeleton implements RpgMob {
		public BSkeleton(EntityType<? extends Skeleton> t, Level l) {
			super(t, l);
		}

		@Override
		public void onHit(LivingEntity target) {
			Bestiary.onHit(this, target);
		}

		@Override
		public void loot(RandomSource r, Consumer<ItemStack> drop) {
			Bestiary.loot(this, r, drop);
		}
	}

	public static class BSpider extends Spider implements RpgMob {
		public BSpider(EntityType<? extends Spider> t, Level l) {
			super(t, l);
		}

		@Override
		public void onHit(LivingEntity target) {
			Bestiary.onHit(this, target);
		}

		@Override
		public void loot(RandomSource r, Consumer<ItemStack> drop) {
			Bestiary.loot(this, r, drop);
		}
	}

	public static class BPillager extends Pillager implements RpgMob {
		public BPillager(EntityType<? extends Pillager> t, Level l) {
			super(t, l);
		}

		@Override
		public void onHit(LivingEntity target) {
			Bestiary.onHit(this, target);
		}

		@Override
		public void loot(RandomSource r, Consumer<ItemStack> drop) {
			Bestiary.loot(this, r, drop);
		}
	}

	public static class BVindicator extends Vindicator implements RpgMob {
		public BVindicator(EntityType<? extends Vindicator> t, Level l) {
			super(t, l);
		}

		@Override
		public void onHit(LivingEntity target) {
			Bestiary.onHit(this, target);
		}

		@Override
		public void loot(RandomSource r, Consumer<ItemStack> drop) {
			Bestiary.loot(this, r, drop);
		}
	}

	public static class BEvoker extends Evoker implements RpgMob {
		public BEvoker(EntityType<? extends Evoker> t, Level l) {
			super(t, l);
		}

		@Override
		public void onHit(LivingEntity target) {
			Bestiary.onHit(this, target);
		}

		@Override
		public void loot(RandomSource r, Consumer<ItemStack> drop) {
			Bestiary.loot(this, r, drop);
		}
	}

	public static class BWitch extends Witch implements RpgMob {
		public BWitch(EntityType<? extends Witch> t, Level l) {
			super(t, l);
		}

		@Override
		public void onHit(LivingEntity target) {
			Bestiary.onHit(this, target);
		}

		@Override
		public void loot(RandomSource r, Consumer<ItemStack> drop) {
			Bestiary.loot(this, r, drop);
		}
	}

	public static class BBlaze extends Blaze implements RpgMob {
		public BBlaze(EntityType<? extends Blaze> t, Level l) {
			super(t, l);
		}

		@Override
		public void onHit(LivingEntity target) {
			Bestiary.onHit(this, target);
		}

		@Override
		public void loot(RandomSource r, Consumer<ItemStack> drop) {
			Bestiary.loot(this, r, drop);
		}
	}

	public static class BCreeper extends Creeper implements RpgMob {
		public BCreeper(EntityType<? extends Creeper> t, Level l) {
			super(t, l);
		}

		@Override
		public void onHit(LivingEntity target) {
			Bestiary.onHit(this, target);
		}

		@Override
		public void loot(RandomSource r, Consumer<ItemStack> drop) {
			Bestiary.loot(this, r, drop);
		}
	}
}
