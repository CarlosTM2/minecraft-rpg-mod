package com.carlostm2.rpgmod.tower;

import com.carlostm2.rpgmod.dungeon.DungeonInstance;
import com.carlostm2.rpgmod.mob.Champions;
import com.carlostm2.rpgmod.mob.Monsters;
import com.carlostm2.rpgmod.world.MobLevels;
import com.carlostm2.rpgmod.world.RpgDims;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Les Abysses : dimension de fin de jeu (cavernes sans fin, sculk et stalactites, presque aucune lumière),
 * ouverte après le 50e étage de la Tour. Monstres de niveau 90 à 100, champions fréquents, meilleur butin.
 */
public final class Abysses {
	public static final String MOB_TAG = "rpgmod_abyssal";
	/** Point de retour sauvegardé sur le joueur : "dimension|x|y|z" (survit aux redémarrages). */
	public static final net.fabricmc.fabric.api.attachment.v1.AttachmentType<String> RETURN =
			net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry.create(com.carlostm2.rpgmod.RpgMod.id("abysses_retour"), b -> b
					.persistent(com.mojang.serialization.Codec.STRING)
					.copyOnDeath());

	private Abysses() {
	}


	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(Abysses::tick);
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 400 != 0) return;
			ServerLevel ab = server.getLevel(RpgDims.ABYSSES);
			if (ab == null) return;
			ServerLevel ow = server.overworld();
			long now = ow.getGameTime();
			long nextBoss = com.carlostm2.rpgmod.event.WorldClock.next(ow, "devoreur", 45, 60);
			if (now < nextBoss || ab.players().isEmpty() || com.carlostm2.rpgmod.event.WorldEvents.bossAlive()) return;
			com.carlostm2.rpgmod.event.WorldClock.reschedule(ow, "devoreur", 45, 60);
			ServerPlayer p = ab.players().get(ab.getRandom().nextInt(ab.players().size()));
			spawnDevourer(ab, p.blockPosition());
		});
	}

	/** Le Dévoreur des Abysses : boss géant de niveau 100, PV ×20, près de cette position. */
	public static Mob spawnDevourer(ServerLevel ab, BlockPos near) {
		RandomSource r = ab.getRandom();
		BlockPos spot = safeSpot(ab, near.getX() + (r.nextBoolean() ? 1 : -1) * (20 + r.nextInt(10)), near.getZ() + (r.nextBoolean() ? 1 : -1) * (20 + r.nextInt(10)));
		Mob b = com.carlostm2.rpgmod.event.WorldEvents.spawnBossAt(ab, spot, Monsters.HERAUT_DU_NEANT, 100,
				Component.literal("☠ Le Dévoreur des Abysses").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD), "BOSS DES ABYSSES", 20.0);
		if (b != null) b.addTag("rpgmod_devoreur");
		return b;
	}

	public static boolean in(net.minecraft.world.level.Level l) {
		return l.dimension() == RpgDims.ABYSSES;
	}

	/** Niveau des monstres : 90 au centre, jusqu'à 100 en s'éloignant. */
	public static int zoneLevel(BlockPos pos) {
		double d = Math.sqrt((double) pos.getX() * pos.getX() + (double) pos.getZ() * pos.getZ());
		return (int) Math.min(100, 90 + d / 150);
	}

	public static void enter(ServerPlayer p) {
		if (Towers.best(p) < 50) {
			p.sendOverlayMessage(Component.literal("Il faut avoir franchi le 50e étage de la Tour.").withStyle(ChatFormatting.RED));
			return;
		}
		ServerLevel ab = p.level().getServer().getLevel(RpgDims.ABYSSES);
		if (ab == null) {
			p.sendOverlayMessage(Component.literal("Les Abysses ne sont pas chargées sur ce monde.").withStyle(ChatFormatting.RED));
			return;
		}
		if (RpgDims.inInstance(p)) {
			p.sendOverlayMessage(Component.literal("Termine d'abord ton instance.").withStyle(ChatFormatting.RED));
			return;
		}
		if (!in(p.level())) {
			((AttachmentTarget) p).setAttached(RETURN, p.level().dimension().identifier() + "|" + p.getX() + "|" + p.getY() + "|" + p.getZ());
		}
		BlockPos spot = safeSpot(ab, ab.getRandom().nextInt(200) - 100, ab.getRandom().nextInt(200) - 100);
		DungeonInstance.tp(p, ab, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Tu descends dans les Abysses. Ici, rien ne te fera de cadeau.").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD));
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Pour remonter : /rpg abysses sortir (ou utilise le Sceau de la Tour).").withStyle(ChatFormatting.GRAY));
	}

	public static void leave(ServerPlayer p) {
		if (!in(p.level())) return;
		ServerLevel ow = p.level().getServer().overworld();
		ServerLevel dest = null;
		double[] r = null;
		String saved = ((AttachmentTarget) p).getAttached(RETURN);
		if (saved != null) {
			try {
				String[] f = saved.split("\\|");
				var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, net.minecraft.resources.Identifier.parse(f[0]));
				dest = p.level().getServer().getLevel(key);
				r = new double[]{Double.parseDouble(f[1]), Double.parseDouble(f[2]), Double.parseDouble(f[3])};
			} catch (RuntimeException ex) {
				dest = null;
			}
		}
		// Repli sûr : point d'apparition de l'Overworld (ancienne sauvegarde ou dimension disparue).
		if (dest == null || r == null || in(dest)) {
			dest = ow;
			BlockPos s = ow.getRespawnData().pos();
			r = new double[]{s.getX() + 0.5, ow.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, s.getX(), s.getZ()), s.getZ() + 0.5};
		}
		DungeonInstance.tp(p, dest, r[0], r[1], r[2]);
		if (!in(p.level())) ((AttachmentTarget) p).removeAttached(RETURN);
	}

	/** Trouve une poche d'air avec un sol solide (chunk chargé à la demande). */
	static BlockPos safeSpot(ServerLevel l, int x0, int z0) {
		for (int tries = 0; tries < 40; tries++) {
			int x = x0 + (tries == 0 ? 0 : l.getRandom().nextInt(64) - 32), z = z0 + (tries == 0 ? 0 : l.getRandom().nextInt(64) - 32);
			l.getChunk(x >> 4, z >> 4);
			for (int y = 30; y < 200; y++) {
				BlockPos p = new BlockPos(x, y, z);
				if (l.getBlockState(p.below()).isSolid() && l.getBlockState(p).isAir() && l.getBlockState(p.above()).isAir()
						&& l.getFluidState(p.below()).isEmpty()) return p;
			}
		}
		// Rien trouvé : on creuse une petite salle.
		BlockPos c = new BlockPos(x0, 60, z0);
		for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
			l.setBlock(c.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.DEEPSLATE_TILES.defaultBlockState(), 2);
			for (int dy = 0; dy < 3; dy++) l.setBlock(c.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
		}
		return c;
	}

	private static List<EntityType<? extends Mob>> pool;

	private static List<EntityType<? extends Mob>> pool() {
		if (pool == null) {
			List<EntityType<? extends Mob>> l = new java.util.ArrayList<>(List.of(Monsters.CULTISTE_DU_NEANT, Monsters.SPECTRE_DE_GIVRE,
			Monsters.CHEVALIER_DECHU, Monsters.ARAIGNEE_DES_CAVERNES, Monsters.ESPRIT_DE_BRAISE, Monsters.BETE_DES_BADLANDS, Monsters.ANCIEN_FORET_SOMBRE));
			List<EntityType<? extends Mob>> own = com.carlostm2.rpgmod.mob.Bestiary.pool("abysses");
			for (int k = 0; k < 2; k++) l.addAll(own);
			pool = l;
		}
		return pool;
	}

	/** Peuple les Abysses autour des joueurs (il n'y a pas d'apparition naturelle dans le sculk). */
	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % 40 != 0) return;
		ServerLevel ab = server.getLevel(RpgDims.ABYSSES);
		if (ab == null || ab.players().isEmpty()) return;
		RandomSource r = ab.getRandom();
		for (ServerPlayer p : ab.players()) {
			if (p.isSpectator() || p.isCreative()) continue;
			int near = ab.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(32), m -> m.entityTags().contains(MOB_TAG)).size();
			if (near >= 10) continue;
			for (int k = 0; k < 2; k++) {
				int x = p.getBlockX() + (r.nextBoolean() ? 1 : -1) * (12 + r.nextInt(14)), z = p.getBlockZ() + (r.nextBoolean() ? 1 : -1) * (12 + r.nextInt(14));
				if (!ab.hasChunk(x >> 4, z >> 4)) continue;
				BlockPos spot = null;
				for (int dy = -10; dy <= 10 && spot == null; dy++) {
					BlockPos q = new BlockPos(x, p.getBlockY() + dy, z);
					if (ab.getBlockState(q.below()).isSolid() && ab.getBlockState(q).isAir() && ab.getBlockState(q.above()).isAir()) spot = q;
				}
				if (spot == null) continue;
				Mob m = pool().get(r.nextInt(pool().size())).create(ab, EntitySpawnReason.NATURAL);
				if (m == null) continue;
				m.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
				int lvl = zoneLevel(spot);
				((AttachmentTarget) m).setAttached(MobLevels.LEVEL, lvl);
				MobLevels.apply(m, lvl);
				m.setHealth(m.getMaxHealth());
				m.addTag(MOB_TAG);
				ab.addFreshEntity(m);
				if (r.nextFloat() < 0.15f) Champions.promote(m, Champions.Affix.values()[r.nextInt(Champions.Affix.values().length)]);
			}
		}
	}
}
