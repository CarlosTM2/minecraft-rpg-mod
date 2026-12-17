package com.carlostm2.rpgmod.event;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.item.Economy;
import com.carlostm2.rpgmod.item.Equipment;
import com.carlostm2.rpgmod.item.FreeGear;
import com.carlostm2.rpgmod.item.ItemRarity;
import com.carlostm2.rpgmod.item.Loot;
import com.carlostm2.rpgmod.item.RpgItems;
import com.carlostm2.rpgmod.mob.Bosses;
import com.carlostm2.rpgmod.mob.Monsters;
import com.carlostm2.rpgmod.rpg.Progression;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.world.MobLevels;
import com.carlostm2.rpgmod.world.RpgDims;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Événements du monde qui surprennent :
 * <ul>
 *   <li><b>Lune de sang</b> : certaines nuits (environ 1 sur 8), les monstres naissent 5 niveaux plus forts, les
 *   champions sont trois fois plus fréquents et le butin plus généreux.</li>
 *   <li><b>Boss mondial</b> : toutes les 2 à 3 heures de jeu, un boss géant apparaît loin d'un joueur. Tous ceux qui
 *   l'ont blessé sont récompensés.</li>
 * </ul>
 */
public final class WorldEvents {
	private static boolean bloodMoon;
	private static boolean wasNight;
	private static Mob worldBoss;
	private static long worldBossEnd;
	/** Dégâts infligés au boss mondial par joueur. */
	private static final Map<UUID, Float> CONTRIB = new HashMap<>();
	public static final String WORLD_BOSS_TAG = "rpgmod_boss_mondial";

	private WorldEvents() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(WorldEvents::tick);
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			worldBoss = null;
			CONTRIB.clear();
			bloodMoon = false;
			wasNight = false;
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (entity == worldBoss && source.getEntity() instanceof ServerPlayer p && taken > 0) CONTRIB.merge(p.getUUID(), taken, Float::sum);
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity == worldBoss) rewardWorldBoss((ServerLevel) entity.level());
			if (bloodMoon && source.getEntity() instanceof ServerPlayer p && entity instanceof Mob) com.carlostm2.rpgmod.title.Titles.count(p, "lune_de_sang", 1);
		});
	}

	/** Un boss géant est-il déjà en vie quelque part ? */
	public static boolean bossAlive() {
		return worldBoss != null && worldBoss.isAlive() && !worldBoss.isRemoved();
	}

	public static boolean bloodMoon() {
		return bloodMoon;
	}

	/** Niveaux en plus pour un monstre qui naît maintenant. */
	public static int levelBonus() {
		return bloodMoon ? 5 : 0;
	}

	public static float championFactor() {
		return bloodMoon ? 3f : 1f;
	}

	/** Chance en plus sur le butin. */
	public static int luckBonus() {
		return bloodMoon ? 40 : 0;
	}

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % 20 != 0) return;
		ServerLevel ow = server.overworld();
		boolean night = ow.isDarkOutside();
		if (night && !wasNight) {
			if (ow.getRandom().nextInt(8) == 0) startBloodMoon(ow);
		} else if (!night && wasNight && bloodMoon) {
			bloodMoon = false;
			for (ServerPlayer p : ow.players()) com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("L'aube chasse la lune de sang.").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
		}
		wasNight = night;
		worldBossTick(ow);
	}

	public static void startBloodMoon(ServerLevel ow) {
		bloodMoon = true;
		for (ServerPlayer p : ow.players()) {
			p.connection.send(new ClientboundSetTitleTextPacket(Component.literal("LUNE DE SANG").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)));
			p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal("Les monstres sont plus forts… et plus riches.").withStyle(ChatFormatting.RED)));
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("☾ La lune se teinte de sang. Monstres +5 niveaux, champions ×3, butin accru jusqu'à l'aube.")
					.withStyle(ChatFormatting.DARK_RED));
			ow.playSound(null, p.blockPosition(), SoundEvents.WITHER_AMBIENT, SoundSource.AMBIENT, 0.7f, 0.5f);
		}
	}

	// ------------------------------------------------------------------ boss mondial

	private static void worldBossTick(ServerLevel ow) {
		long now = ow.getGameTime();
		long nextBoss = WorldClock.next(ow, "boss_mondial", 120, 180);
		if (worldBoss != null) {
			if (worldBoss.isRemoved() || !worldBoss.isAlive()) {
				worldBoss = null;
			} else if (now > worldBossEnd) {
				for (ServerPlayer p : ow.players()) com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Le boss mondial ").append(worldBoss.getDisplayName()).append(" s'est retiré… pour cette fois.")
						.withStyle(ChatFormatting.GRAY));
				worldBoss.discard();
				worldBoss = null;
			}
			return;
		}
		if (now < nextBoss) return;
		WorldClock.reschedule(ow, "boss_mondial", 120, 180);
		List<ServerPlayer> ps = new ArrayList<>();
		for (ServerPlayer p : ow.players()) if (!RpgDims.inInstance(p) && !p.isSpectator()) ps.add(p);
		if (!ps.isEmpty()) spawnWorldBoss(ow, ps.get(ow.getRandom().nextInt(ps.size())));
	}

	private static String name(Mob m) {
		return m.getDisplayName().getString();
	}

	/** Fait apparaître un boss mondial à 250-450 blocs du joueur (public pour les tests). */
	public static Mob spawnWorldBoss(ServerLevel ow, ServerPlayer near) {
		RandomSource r = ow.getRandom();
		double ang = r.nextDouble() * Math.PI * 2, d = 250 + r.nextInt(200);
		int x = (int) (near.getX() + Math.cos(ang) * d), z = (int) (near.getZ() + Math.sin(ang) * d);
		ow.getChunk(x >> 4, z >> 4);
		int y = ow.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		return spawnWorldBossAt(ow, new BlockPos(x, y, z));
	}

	public static Mob spawnWorldBossAt(ServerLevel ow, BlockPos pos) {
		int zone = MobLevels.zoneLevel(ow, pos);
		int level = Math.min(com.carlostm2.rpgmod.rpg.Progression.MAX_LEVEL, zone + 10);
		List<EntityType<? extends Mob>> pool = List.of(Monsters.ROI_DES_GOULES, Monsters.COLOSSE_DE_LA_FORET, Monsters.YETI_ALPHA,
				Monsters.GARDIEN_DES_SABLES, Monsters.HERAUT_DU_NEANT);
		EntityType<? extends Mob> type = pool.get(Math.min(pool.size() - 1, level / 22));
		String title = List.of("le Fléau", "l'Ancien", "le Dévoreur", "l'Immortel", "le Titan").get(ow.getRandom().nextInt(5));
		Component name = Component.literal("⚔ ").append(type.getDescription().copy()).append(" " + title).withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
		return spawnBossAt(ow, pos, type, level, name, "BOSS MONDIAL", 10.0);
	}

	/** Boss géant partagé (boss mondial, Dévoreur des Abysses) : PV × {@code hpMult}, endurance au-delà de 1024 PV. */
	public static Mob spawnBossAt(ServerLevel ow, BlockPos pos, EntityType<? extends Mob> type, int level, Component customName, String banner, double hpMult) {
		Mob b = type.create(ow, EntitySpawnReason.EVENT);
		if (b == null) return null;
		b.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
		((AttachmentTarget) b).setAttached(MobLevels.LEVEL, level);
		MobLevels.apply(b, level);
		// PV ×10, mais Minecraft plafonne les PV à 1024 : le reste devient de l'« endurance » (dégâts reçus divisés).
		double desired = b.getMaxHealth() * hpMult;
		add(b, Attributes.MAX_HEALTH, Math.max(0, Math.min(hpMult - 1, 1024.0 / b.getMaxHealth() - 1.0)), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		double endurance = Math.max(1.0, desired / b.getMaxHealth());
		if (endurance > 1.05) b.addTag("rpgmod_endurance_" + Math.round(endurance * 10));
		add(b, Attributes.ATTACK_DAMAGE, 0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		add(b, Attributes.SCALE, 0.6, AttributeModifier.Operation.ADD_VALUE);
		add(b, Attributes.KNOCKBACK_RESISTANCE, 1.0, AttributeModifier.Operation.ADD_VALUE);
		b.setHealth(b.getMaxHealth());
		b.setPersistenceRequired();
		b.addTag(WORLD_BOSS_TAG);
		b.setCustomName(customName);
		ow.addFreshEntity(b);
		worldBoss = b;
		worldBossEnd = ow.getGameTime() + 20L * 60 * 30;
		CONTRIB.clear();
		ow.playSound(null, pos, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 4f, 0.6f);
		for (ServerPlayer p : ow.players()) {
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("⚔ " + banner + " : ").append(b.getDisplayName()).append(" (niv. " + level + ") est apparu en " + pos.getX() + " " + pos.getY() + " " + pos.getZ()
					+ ". Il repartira dans 30 minutes. Tous ceux qui le blessent seront récompensés !").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
			p.connection.send(new ClientboundSetTitleTextPacket(Component.literal(banner).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
			p.connection.send(new ClientboundSetSubtitleTextPacket(b.getDisplayName().copy().append(" — " + pos.getX() + " " + pos.getZ()).withStyle(ChatFormatting.YELLOW)));
		}
		RpgMod.LOGGER.info("Boss mondial {} niveau {} en {}", name(b), level, pos);
		return b;
	}

	private static void add(Mob m, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> a, double v, AttributeModifier.Operation op) {
		AttributeInstance inst = m.getAttribute(a);
		if (inst != null) inst.addOrReplacePermanentModifier(new AttributeModifier(RpgMod.id("boss_mondial_" + a.getRegisteredName().replace(":", "_")), v, op));
	}

	private static void rewardWorldBoss(ServerLevel ow) {
		Mob b = worldBoss;
		worldBoss = null;
		int level = MobLevels.get(b);
		float total = 0;
		for (float f : CONTRIB.values()) total += f;
		RandomSource r = ow.getRandom();
		for (Map.Entry<UUID, Float> e : CONTRIB.entrySet()) {
			ServerPlayer p = ow.getServer().getPlayerList().getPlayer(e.getKey());
			if (p == null) continue;
			float share = total <= 0 ? 0 : e.getValue() / total;
			if (share < 0.02f) continue;
			int lvl = Math.min(com.carlostm2.rpgmod.rpg.Progression.MAX_LEVEL, level);
			Economy.give(p, (int) ((500 + level * level * 8) * (0.5 + share)));
			Progression.addXp(p, Progression.xpToNext(Math.max(1, RpgAttachments.get(p).level())) / 2);
			ItemRarity rarity = r.nextFloat() < 0.12f ? ItemRarity.LEGENDAIRE : ItemRarity.EPIQUE;
			ItemStack prize;
			if (r.nextFloat() < 0.3f) {
				prize = FreeGear.randomUnique(lvl, r);
				if (prize.isEmpty()) prize = FreeGear.armor(r.nextInt(4), lvl, rarity, r);
			} else if (r.nextFloat() < 0.5f) {
				var set = Loot.randomSet(lvl, r, s -> !s.armorPieces().isEmpty());
				prize = Equipment.createArmor(set, set.armorPieces().get(r.nextInt(set.armorPieces().size())), lvl, rarity, r);
			} else prize = RpgItems.create(com.carlostm2.rpgmod.prof.Recipes.classWeapon(p), lvl, rarity, r);
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("⚔ Boss mondial vaincu ! Ta part (" + Math.round(share * 100) + " % des dégâts) : ")
					.withStyle(ChatFormatting.GOLD).append(prize.getHoverName()));
			java.util.List<ItemStack> chest = new java.util.ArrayList<>();
			chest.add(prize);
			com.carlostm2.rpgmod.mount.Mounts.bonusDrop(p, lvl, 0.08, chest);
			com.carlostm2.rpgmod.item.LootBags.addTo(chest, com.carlostm2.rpgmod.item.LootBags.Tier.COFFRET);
			com.carlostm2.rpgmod.item.SlotMachine.play(p, "Trésor du boss mondial", chest);
			com.carlostm2.rpgmod.title.Titles.count(p, "boss_mondiaux", 1);
			if (b.entityTags().contains("rpgmod_devoreur")) com.carlostm2.rpgmod.title.Titles.count(p, "devoreur", 1);
		}
		for (ServerPlayer p : ow.players()) {
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Le boss mondial ").append(b.getDisplayName()).append(" est tombé !").withStyle(ChatFormatting.GOLD));
		}
		CONTRIB.clear();
	}
}
