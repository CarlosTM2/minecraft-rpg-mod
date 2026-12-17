package com.carlostm2.rpgmod.event;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.item.ArmorSet;
import com.carlostm2.rpgmod.item.Economy;
import com.carlostm2.rpgmod.item.Equipment;
import com.carlostm2.rpgmod.item.ItemRarity;
import com.carlostm2.rpgmod.mob.Monsters;
import com.carlostm2.rpgmod.rpg.Progression;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.world.MobLevels;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Boss mondial : le Titan des Éléments apparaît sur l'Autel du Titan toutes les 2 heures de jeu du serveur (annoncé
 * 5 minutes avant). Ses PV suivent le nombre de joueurs présents. Chaque joueur qui lui a infligé au moins 3 % de ses
 * PV reçoit sa part : XP, pièces, sceau du Sanctuaire et, une fois sur deux, une pièce de la panoplie de l'élément
 * qu'il portait à sa mort. Il repart au bout de 15 minutes s'il n'est pas vaincu.
 */
public final class WorldBoss {
	public static final int PERIOD = 20 * 60 * 120, WARN = 20 * 60 * 5, DURATION = 20 * 60 * 15, RADIUS = 16;
	public static final String TAG = "rpgmod_titan";
	private static Mob titan;
	private static long spawnedAt;
	private static final Map<UUID, Float> DAMAGE = new HashMap<>();
	/** Soins utiles aux alliés pendant le combat du Titan (plafonnés). */
	private static final Map<UUID, Float> SUPPORT = new HashMap<>();

	public static void onSupport(ServerPlayer healer, float useful) {
		if (useful <= 0 || titan == null || !titan.isAlive() || healer.level() != titan.level() || healer.distanceToSqr(titan) > 48 * 48) return;
		SUPPORT.merge(healer.getUUID(), useful, Float::sum);
	}
	public static int kills;

	private WorldBoss() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(WorldBoss::tick);
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (entity == titan && source.getEntity() instanceof ServerPlayer p) DAMAGE.merge(p.getUUID(), taken, Float::sum);
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity == titan) reward((ServerLevel) entity.level());
		});
	}

	/** Position de l'autel : 260 blocs au sud-est de la capitale. */
	public static BlockPos altar(ServerLevel l) {
		BlockPos saved = Discoveries.place(l, "autel_titan");
		if (saved != null) return saved;
		BlockPos c = com.carlostm2.rpgmod.world.Region.center != null ? com.carlostm2.rpgmod.world.Region.center : Discoveries.place(l, "capitale");
		if (c == null) c = new BlockPos(0, 64, 0);
		int x = c.getX() + 184, z = c.getZ() + 184;
		l.getChunk(x >> 4, z >> 4);
		int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		BlockPos pos = new BlockPos(x, y, z);
		build(l, pos);
		Discoveries.register(l, "autel_titan", pos);
		return pos;
	}

	/** Plate-forme ronde à motif des 7 éléments, 8 piliers à braseros et un cœur de cristal. */
	public static void build(ServerLevel l, BlockPos o) {
		for (int dx = -RADIUS - 2; dx <= RADIUS + 2; dx++) for (int dz = -RADIUS - 2; dz <= RADIUS + 2; dz++) l.getChunk((o.getX() + dx) >> 4, (o.getZ() + dz) >> 4);
		BlockState[] ring = {Blocks.MAGMA_BLOCK.defaultBlockState(), Blocks.PRISMARINE_BRICKS.defaultBlockState(), Blocks.CALCITE.defaultBlockState(),
				Blocks.PACKED_MUD.defaultBlockState(), Blocks.GOLD_BLOCK.defaultBlockState(), Blocks.QUARTZ_BLOCK.defaultBlockState(), Blocks.OBSIDIAN.defaultBlockState()};
		for (int dx = -RADIUS; dx <= RADIUS; dx++) {
			for (int dz = -RADIUS; dz <= RADIUS; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d > RADIUS + 0.5) continue;
				BlockPos p = o.offset(dx, 0, dz);
				// fondations jusqu'au sol, puis air au-dessus (8 blocs)
				for (int y = -1; y >= -8; y--) {
					BlockPos q = p.offset(0, y, 0);
					if (!l.getBlockState(q).isAir() && !l.getBlockState(q).canBeReplaced()) break;
					l.setBlock(q, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), 2);
				}
				BlockState floor;
				if (d > RADIUS - 1) floor = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
				else if (d > RADIUS - 3) {
					int sector = (int) Math.floor((Math.atan2(dz, dx) + Math.PI) / (2 * Math.PI) * 7) % 7;
					floor = ring[sector];
				} else if (d < 2.5) floor = Blocks.AMETHYST_BLOCK.defaultBlockState();
				else floor = (dx + dz) % 2 == 0 ? Blocks.POLISHED_DEEPSLATE.defaultBlockState() : Blocks.DEEPSLATE_TILES.defaultBlockState();
				l.setBlock(p, floor, 2);
				for (int y = 1; y <= 8; y++) l.setBlock(p.offset(0, y, 0), Blocks.AIR.defaultBlockState(), 2);
			}
		}
		// Dégage les arbres et le relief autour de la plate-forme (vue dégagée, pas de combat dans les feuilles).
		for (int dx = -RADIUS - 8; dx <= RADIUS + 8; dx++)
			for (int dz = -RADIUS - 8; dz <= RADIUS + 8; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d <= RADIUS + 0.5 || d > RADIUS + 8) continue;
				for (int y = 1; y <= 24; y++) {
					BlockPos q = o.offset(dx, y, dz);
					BlockState st = l.getBlockState(q);
					if (st.isAir()) continue;
					boolean tree = st.is(net.minecraft.tags.BlockTags.LOGS) || st.is(net.minecraft.tags.BlockTags.LEAVES) || st.canBeReplaced();
					boolean ground = y <= (d - RADIUS) * 0.8 + 1;
					if (tree || !ground) l.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
				}
			}
		for (int k = 0; k < 8; k++) {
			double a = k * Math.PI / 4;
			BlockPos b = o.offset((int) Math.round(Math.cos(a) * (RADIUS - 1)), 1, (int) Math.round(Math.sin(a) * (RADIUS - 1)));
			for (int y = 0; y < 5; y++) l.setBlock(b.above(y), (y == 0 || y == 4 ? Blocks.CHISELED_POLISHED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICK_WALL).defaultBlockState(), 2);
			l.setBlock(b.above(5), Blocks.SOUL_CAMPFIRE.defaultBlockState(), 2);
		}
		l.setBlock(o.above(), Blocks.AMETHYST_CLUSTER.defaultBlockState(), 2);
	}

	private static void tick(MinecraftServer server) {
		ServerLevel l = server.overworld();
		long t = server.getTickCount();
		if (titan != null) {
			if (!titan.isAlive() || titan.isRemoved()) {
				titan = null;
			} else if (l.getGameTime() - spawnedAt > DURATION) {
				titan.discard();
				titan = null;
				broadcast(server, Component.literal("Le Titan des Éléments se dissout dans la brume… il reviendra.").withStyle(ChatFormatting.GRAY));
			}
			return;
		}
		if (server.getPlayerList().getPlayers().isEmpty()) return;
		long phase = t % PERIOD;
		if (phase == PERIOD - WARN) {
			BlockPos a = altar(l);
			broadcast(server, Component.literal("⚠ Le Titan des Éléments s'éveillera dans 5 minutes sur l'Autel du Titan (" + a.getX() + ", " + a.getZ() + ") !")
					.withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
		}
		if (phase == 0 && t > 0) spawn(l);
	}

	private static void broadcast(MinecraftServer s, Component c) {
		for (ServerPlayer p : s.getPlayerList().getPlayers()) com.carlostm2.rpgmod.net.Ui.say(p, c);
	}

	public static Mob active() {
		return titan;
	}

	/** Fait apparaître le Titan (aussi avec /rpg titan). */
	public static Mob spawn(ServerLevel l) {
		if (titan != null && titan.isAlive()) return titan;
		BlockPos a = altar(l);
		Mob m = Monsters.AVATAR_DES_ELEMENTS.create(l, EntitySpawnReason.EVENT);
		if (m == null) return null;
		m.setPos(a.getX() + 0.5, a.getY() + 1, a.getZ() + 0.5);
		List<ServerPlayer> near = new ArrayList<>();
		int sum = 0;
		for (ServerPlayer p : l.players()) {
			if (p.distanceToSqr(a.getX(), a.getY(), a.getZ()) < 300 * 300) {
				near.add(p);
				sum += RpgAttachments.get(p).level();
			}
		}
		int lvl = near.isEmpty() ? 150 : Math.max(60, sum / near.size() + 5);
		((AttachmentTarget) m).setAttached(MobLevels.LEVEL, lvl);
		MobLevels.apply(m, lvl);
		add(m, Attributes.SCALE, 1.5, AttributeModifier.Operation.ADD_VALUE);
		add(m, Attributes.MAX_HEALTH, 6.0 + 3.0 * Math.max(0, near.size() - 1), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		add(m, Attributes.KNOCKBACK_RESISTANCE, 1.0, AttributeModifier.Operation.ADD_VALUE);
		m.setHealth(m.getMaxHealth());
		m.setCustomName(Component.literal("Titan des Éléments").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
		m.addTag(TAG);
		m.setPersistenceRequired();
		l.addFreshEntity(m);
		titan = m;
		spawnedAt = l.getGameTime();
		DAMAGE.clear();
		SUPPORT.clear();
		l.sendParticles(ParticleTypes.EXPLOSION_EMITTER, a.getX() + 0.5, a.getY() + 2, a.getZ() + 0.5, 3, 1, 1, 1, 0);
		l.playSound(null, a, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 4f, 0.6f);
		broadcast(l.getServer(), Component.literal("☠ Le Titan des Éléments s'est éveillé (niveau " + lvl + ") ! Il change d'élément : variez vos attaques.")
				.withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD));
		return m;
	}

	private static void add(Mob m, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> a, double v, AttributeModifier.Operation op) {
		var inst = m.getAttribute(a);
		if (inst != null) inst.addOrReplacePermanentModifier(new AttributeModifier(Identifier.fromNamespaceAndPath(RpgMod.MOD_ID, "titan"), v, op));
	}

	/** Part de chaque joueur selon ses dégâts. */
	static void reward(ServerLevel l) {
		Mob m = titan;
		if (m == null) return;
		kills++;
		var el = com.carlostm2.rpgmod.rpg.ElementStats.elementOf(m);
		ArmorSet set = null;
		for (ArmorSet s : ArmorSet.values()) if (s.element() == el) set = s;
		float max = m.getMaxHealth();
		int lvl = ((AttachmentTarget) m).getAttachedOrElse(MobLevels.LEVEL, 150);
		var r = l.getRandom();
		// Les soins utiles comptent comme des dégâts (×2), jusqu'à 10 % des PV du Titan.
		for (var s : SUPPORT.entrySet()) DAMAGE.merge(s.getKey(), Math.min(max * 0.10f, s.getValue() * 2f), Float::sum);
		SUPPORT.clear();
		for (var e : DAMAGE.entrySet()) {
			ServerPlayer p = l.getServer().getPlayerList().getPlayer(e.getKey());
			if (p == null) continue;
			float share = e.getValue() / max;
			if (share < 0.03f) {
				com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Le Titan est tombé, mais ta part est trop faible (moins de 3 % des dégâts).").withStyle(ChatFormatting.GRAY));
				continue;
			}
			Progression.addXp(p, Progression.xpToNext(Math.min(Progression.MAX_LEVEL - 1, Math.max(1, RpgAttachments.get(p).level()))) / 3);
			Economy.give(p, lvl * lvl * 3 + 1000);
			List<ItemStack> gifts = new ArrayList<>();
			gifts.add(com.carlostm2.rpgmod.raid.Raids.keyStack(com.carlostm2.rpgmod.raid.Raids.SANCTUAIRE));
			if (set != null && r.nextFloat() < 0.5f) {
				var pcs = set.armorPieces();
				gifts.add(Equipment.createArmor(set, pcs.get(r.nextInt(pcs.size())), Math.min(Progression.MAX_LEVEL, lvl), ItemRarity.EPIQUE, r));
			}
			for (ItemStack g : gifts) if (!p.getInventory().add(g) && !g.isEmpty()) p.spawnAtLocation(l, g);
			com.carlostm2.rpgmod.title.Titles.count(p, "titans", 1);
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✦ Titan vaincu ! Ta part : " + Math.round(share * 100) + " % des dégâts. Récompenses envoyées dans ton sac.")
					.withStyle(ChatFormatting.GOLD));
		}
		DAMAGE.clear();
		titan = null;
	}
}
