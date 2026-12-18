package com.carlostm2.rpgmod.world;

import com.carlostm2.rpgmod.RpgMod;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;

import java.util.HashMap;
import java.util.Map;

/**
 * Niveau des monstres selon la zone (le biome), pas selon la distance au spawn.
 * Dans chaque palier, le niveau varie en douceur d'une région à l'autre ; autour du spawn,
 * les monstres restent en bas de leur palier pour bien démarrer.
 */
public final class MobLevels {
	/** Niveau maximum des zones : 200 comme les joueurs (Nether 100 à 140, End 150 à 200). */
	public static final int V1_MAX_LEVEL = 200;
	private static final int SPAWN_SAFE_RADIUS = 300;

	public static final AttachmentType<Integer> LEVEL = AttachmentRegistry.create(RpgMod.id("mob_level"), b -> b
			.persistent(Codec.INT)
			.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));

	private static final Identifier HEALTH = RpgMod.id("mob_level_health");
	private static final Identifier DAMAGE = RpgMod.id("mob_level_damage");
	private static final Identifier ARMOR = RpgMod.id("mob_level_armor");

	private static final Map<ResourceKey<Biome>, int[]> TIERS = new HashMap<>();

	private static void tier(int min, int max, ResourceKey<Biome>... biomes) {
		for (ResourceKey<Biome> b : biomes) TIERS.put(b, new int[]{min, max});
	}

	static {
		// Palier 1 : autour du spawn.
		tier(1, 20, Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS, Biomes.FOREST, Biomes.FLOWER_FOREST, Biomes.BEACH,
				Biomes.SNOWY_BEACH, Biomes.STONY_SHORE, Biomes.RIVER, Biomes.FROZEN_RIVER, Biomes.OCEAN,
				Biomes.LUKEWARM_OCEAN, Biomes.WARM_OCEAN, Biomes.COLD_OCEAN);
		// Palier 2.
		tier(20, 40, Biomes.SAVANNA, Biomes.SAVANNA_PLATEAU, Biomes.TAIGA, Biomes.SNOWY_TAIGA, Biomes.OLD_GROWTH_PINE_TAIGA,
				Biomes.OLD_GROWTH_SPRUCE_TAIGA, Biomes.BIRCH_FOREST, Biomes.OLD_GROWTH_BIRCH_FOREST, Biomes.SWAMP,
				Biomes.DAPPLED_FOREST, Biomes.MEADOW);
		// Palier 3.
		tier(40, 60, Biomes.JUNGLE, Biomes.SPARSE_JUNGLE, Biomes.BAMBOO_JUNGLE, Biomes.MANGROVE_SWAMP, Biomes.DARK_FOREST,
				Biomes.PALE_GARDEN, Biomes.CHERRY_GROVE, Biomes.LUSH_CAVES);
		// Palier 4.
		tier(60, 80, Biomes.DESERT, Biomes.BADLANDS, Biomes.ERODED_BADLANDS, Biomes.WOODED_BADLANDS, Biomes.SNOWY_PLAINS,
				Biomes.ICE_SPIKES, Biomes.DRIPSTONE_CAVES, Biomes.FROZEN_OCEAN);
		// Palier 5.
		tier(80, 100, Biomes.WINDSWEPT_HILLS, Biomes.WINDSWEPT_GRAVELLY_HILLS, Biomes.WINDSWEPT_FOREST, Biomes.WINDSWEPT_SAVANNA,
				Biomes.GROVE, Biomes.SNOWY_SLOPES, Biomes.FROZEN_PEAKS, Biomes.JAGGED_PEAKS, Biomes.STONY_PEAKS, Biomes.DEEP_OCEAN,
				Biomes.DEEP_LUKEWARM_OCEAN, Biomes.DEEP_COLD_OCEAN, Biomes.DEEP_FROZEN_OCEAN, Biomes.MUSHROOM_FIELDS,
				Biomes.SULFUR_CAVES);
		// Paliers 6 à 9 : Nether, Deep Dark, End.
		tier(100, 120, Biomes.NETHER_WASTES, Biomes.CRIMSON_FOREST, Biomes.WARPED_FOREST);
		tier(120, 150, Biomes.SOUL_SAND_VALLEY, Biomes.BASALT_DELTAS);
		tier(130, 150, Biomes.DEEP_DARK);
		tier(150, 180, Biomes.THE_END, Biomes.END_HIGHLANDS, Biomes.END_MIDLANDS, Biomes.SMALL_END_ISLANDS, Biomes.END_BARRENS);
	}

	private MobLevels() {
	}

	public static void init() {
		ServerEntityEvents.ENTITY_LOAD.register(MobLevels::onLoad);
	}

	public static int get(Entity e) {
		Integer l = ((AttachmentTarget) e).getAttached(LEVEL);
		return l == null ? 0 : l;
	}

	private static void onLoad(Entity entity, ServerLevel level) {
		if (!(entity instanceof Mob mob) || !(entity instanceof Enemy)) return;
		AttachmentTarget t = (AttachmentTarget) entity;
		Integer lvl = t.getAttached(LEVEL);
		boolean fresh = lvl == null;
		if (fresh) {
			lvl = Math.min(V1_MAX_LEVEL, zoneLevel(level, entity.blockPosition())
					+ (level.dimension() == Level.OVERWORLD ? com.carlostm2.rpgmod.event.WorldEvents.levelBonus() : 0));
			t.setAttached(LEVEL, lvl);
		}
		apply(mob, lvl);
		if (fresh) {
			mob.setHealth(mob.getMaxHealth());
			com.carlostm2.rpgmod.mob.Champions.maybePromote(mob, lvl);
			if (!mob.entityTags().contains(com.carlostm2.rpgmod.mob.Champions.TAG)) com.carlostm2.rpgmod.mob.Sizes.roll(mob, lvl, level.getRandom());
		} else {
			com.carlostm2.rpgmod.mob.Champions.onLoad(mob);
			com.carlostm2.rpgmod.mob.Sizes.reload(mob);
		}
		com.carlostm2.rpgmod.mob.Monsters.dress(mob);
	}

	/**
	 * Valeur d'un attribut sans le plafond de Minecraft (les PV max sont bornés à 1024) : base, puis ajouts, puis
	 * multiplicateurs de base, puis multiplicateurs totaux, comme le calcul vanilla.
	 */
	public static double rawValue(net.minecraft.world.entity.ai.attributes.AttributeInstance inst) {
		if (inst == null) return 0;
		double base = inst.getBaseValue();
		for (var m : inst.getModifiers()) if (m.operation() == AttributeModifier.Operation.ADD_VALUE) base += m.amount();
		double v = base;
		for (var m : inst.getModifiers()) if (m.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_BASE) v += base * m.amount();
		for (var m : inst.getModifiers()) if (m.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL) v *= 1 + m.amount();
		return v;
	}

	/**
	 * Endurance : quand les PV voulus dépassent le plafond de 1024, les dégâts reçus sont divisés d'autant (PV effectifs).
	 * Monstres ordinaires toujours ; boss seulement s'ils le demandent (les anciens boss sont réglés sur le plafond).
	 */
	public static float endurance(LivingEntity e) {
		if (e instanceof net.minecraft.world.entity.player.Player) return 1f;
		if (e instanceof com.carlostm2.rpgmod.mob.Bosses.Boss b && !b.usesEndurance()) return 1f;
		double raw = rawValue(e.getAttribute(Attributes.MAX_HEALTH));
		return raw > 1024 ? (float) (raw / 1024.0) : 1f;
	}

	/** PV +8 % par niveau, dégâts +3 % par niveau, un peu d'armure (équilibrage v2 : moins punitif). */
	public static void apply(LivingEntity mob, int level) {
		int l = Math.max(0, level - 1);
		// Courbes légèrement quadratiques : 3 coups pour tuer au début, 8-9 vers le niveau 90 (au lieu d'un plateau à 4-5),
		// et un danger qui monte avec les zones. Voir la bible, « Équilibrage ».
		set(mob, Attributes.MAX_HEALTH, HEALTH, HP_SCALE * healthMult(l) - 1, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		// Au-delà de 100, les dégâts ne gardent que leur part linéaire : le joueur gagne surtout de l'armure et des PV
		// par l'équipement et l'Éveil, il ne faut pas que les monstres le tuent en deux coups.
		int q = Math.min(l, 99);
		set(mob, Attributes.ATTACK_DAMAGE, DAMAGE, DMG_SCALE * (1 + 0.03 * l + 0.0002 * q * q) - 1, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		set(mob, Attributes.ARMOR, ARMOR, 0.10 * l, AttributeModifier.Operation.ADD_VALUE);
	}

	/** Multiplicateur de PV d'un monstre de niveau l (1 au niveau 0, ≈ 8 au niveau 50, ≈ 20 au niveau 100). */
	/** Difficulté générale : les monstres ont 85 % de leurs PV et 75 % de leurs dégâts calculés. */
	public static final double HP_SCALE = 0.85, DMG_SCALE = 0.75;

	public static double healthMult(int l) {
		return 1 + 0.08 * l + 0.0012 * l * l;
	}

	private static void set(LivingEntity e, Holder<net.minecraft.world.entity.ai.attributes.Attribute> a, Identifier id, double v, AttributeModifier.Operation op) {
		AttributeInstance inst = e.getAttribute(a);
		if (inst == null) return;
		if (v == 0) inst.removeModifier(id);
		else inst.addOrReplacePermanentModifier(new AttributeModifier(id, v, op));
	}

	/** Niveau de la zone à cette position. */
	public static int zoneLevel(ServerLevel level, BlockPos pos) {
		if (level.dimension() == RpgDims.ABYSSES) return com.carlostm2.rpgmod.tower.Abysses.zoneLevel(pos);
		if (level.dimension() == RpgDims.ARCHIPEL) return com.carlostm2.rpgmod.world.Archipel.zoneLevel(pos);
		if (level.dimension() == PlanElementaire.DIM) return PlanElementaire.zoneLevel(pos);
		if (level.dimension() == RoyaumeOmbres.DIM) return RoyaumeOmbres.zoneLevel(pos);
		if (level.dimension() == AbyssesProfondes.DIM) return AbyssesProfondes.zoneLevel(pos);
		int[] range = TIERS.get(level.getBiome(pos).unwrapKey().orElse(null));
		if (range == null) {
			if (level.dimension() == Level.NETHER) range = new int[]{100, 140};
			else if (level.dimension() == Level.END) range = new int[]{150, 200};
			else range = new int[]{1, 20};
		}
		double n = noise(level.getSeed(), pos.getX(), pos.getZ());
		int lvl = range[0] + (int) Math.round((range[1] - range[0]) * n);
		if (level.dimension() == Level.OVERWORLD) {
			BlockPos spawn = level.getRespawnData().pos();
			double dx = pos.getX() - spawn.getX(), dz = pos.getZ() - spawn.getZ();
			// Zone du point d'apparition : niveaux 1 à 10 sur 100 blocs, quel que soit le biome ; au-delà, le biome décide.
			lvl = Math.min(lvl, distanceCap(Math.sqrt(dx * dx + dz * dz)));
		}
		lvl += level.getRandom().nextInt(3) - 1;
		return Math.max(1, Math.min(V1_MAX_LEVEL, lvl));
	}

	/** Niveau maximum des monstres à cette distance du point d'apparition (aucun plafond hors de la zone de départ). */
	public static int distanceCap(double dist) {
		if (dist < 80) return 1 + (int) (dist / 20); // niveaux 1 à 4
		if (dist < SPAWN_ZONE) return 5 + (int) ((dist - 80) / 30); // puis 5 à 10
		return Integer.MAX_VALUE;
	}

	/** Rayon de la zone de départ (niveaux 1 à 10). */
	public static final int SPAWN_ZONE = 250;
	/** Bruit doux entre 0 et 1, en cellules de 384 blocs. */
	static double noise(long seed, int x, int z) {
		double fx = x / 384.0, fz = z / 384.0;
		int x0 = (int) Math.floor(fx), z0 = (int) Math.floor(fz);
		double tx = smooth(fx - x0), tz = smooth(fz - z0);
		double a = hash(seed, x0, z0), b = hash(seed, x0 + 1, z0), c = hash(seed, x0, z0 + 1), d = hash(seed, x0 + 1, z0 + 1);
		double top = a + (b - a) * tx, bottom = c + (d - c) * tx;
		return top + (bottom - top) * tz;
	}

	private static double smooth(double t) {
		return t * t * (3 - 2 * t);
	}

	private static double hash(long seed, int x, int z) {
		long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL);
		h ^= (h >>> 33);
		h *= 0xFF51AFD7ED558CCDL;
		h ^= (h >>> 33);
		return (h >>> 11) / (double) (1L << 53);
	}
}
