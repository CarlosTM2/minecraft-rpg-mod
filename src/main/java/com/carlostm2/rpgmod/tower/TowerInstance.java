package com.carlostm2.rpgmod.tower;

import com.carlostm2.rpgmod.dungeon.DungeonInstance;
import com.carlostm2.rpgmod.dungeon.Dungeons;
import com.carlostm2.rpgmod.item.Economy;
import com.carlostm2.rpgmod.item.Equipment;
import com.carlostm2.rpgmod.item.FreeGear;
import com.carlostm2.rpgmod.item.ItemRarity;
import com.carlostm2.rpgmod.item.Loot;
import com.carlostm2.rpgmod.item.RpgItems;
import com.carlostm2.rpgmod.mob.Bosses;
import com.carlostm2.rpgmod.mob.Champions;
import com.carlostm2.rpgmod.mob.Monsters;
import com.carlostm2.rpgmod.rpg.Progression;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.world.MobLevels;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.resources.Identifier;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Une montée de la Tour : une salle (27 × 27) reconstruite à chaque étage, avec une épreuve selon l'étage :
 * combat, élite, parcours au-dessus du vide, survie, et un gardien tous les 10 étages. Quand l'épreuve est
 * réussie, la porte nord s'ouvre : on y entre pour monter. Mourir met fin à la montée (le record reste).
 */
public final class TowerInstance {
	static final int R = 13, H = 9;
	private static final int FLAGS = 2 | 16;
	public static final String MOB_TAG = Dungeons.MOB_TAG;

	public enum Trial { COMBAT, ELITE, PARCOURS, SURVIE, GARDIEN }

	final ServerLevel level;
	final BlockPos center;
	final List<UUID> party = new ArrayList<>();
	final Map<UUID, ServerPlayer> refs = new HashMap<>();
	private final Map<UUID, double[]> returns = new HashMap<>();
	private final Map<UUID, ServerLevel> returnLevels = new HashMap<>();
	private final List<Mob> alive = new ArrayList<>();
	int floor;
	Trial trial;
	private boolean open;
	private int timer, wave, empty;
	boolean finished;
	int slot = -1;

	TowerInstance(ServerLevel level, BlockPos center) {
		this.level = level;
		this.center = center;
	}

	public int floor() {
		return floor;
	}

	public Trial trial() {
		return trial;
	}

	public boolean isOpen() {
		return open;
	}

	public ServerLevel level() {
		return level;
	}

	public List<Mob> aliveMobs() {
		return List.copyOf(alive);
	}

	public double[] start() {
		return new double[]{center.getX() + 0.5, center.getY() + 1, center.getZ() + R - 2.5};
	}

	public double[] exit() {
		return new double[]{center.getX() + 0.5, center.getY() + 1, center.getZ() - R + 0.5};
	}

	boolean contains(net.minecraft.world.entity.Entity e) {
		return e.level() == level && Math.abs(e.getX() - center.getX()) < R + 6 && Math.abs(e.getZ() - center.getZ()) < R + 6
				&& e.getY() > center.getY() - 40 && e.getY() < center.getY() + 30;
	}

	static Trial trialFor(int floor) {
		if (floor % 10 == 0) return Trial.GARDIEN;
		return switch (floor % 5) {
			case 2 -> Trial.PARCOURS;
			case 3 -> Trial.ELITE;
			case 4 -> Trial.SURVIE;
			default -> Trial.COMBAT;
		};
	}

	/** Palette selon la dizaine : pierre, mousse, sable, grès rouge, ardoise, glace, pierre noire, purpur, prismarine, quartz et or. */
	private Block[] palette() {
		return switch (Math.min(9, (floor - 1) / 10)) {
			case 0 -> new Block[]{Blocks.STONE_BRICKS, Blocks.POLISHED_ANDESITE, Blocks.CHISELED_STONE_BRICKS, Blocks.LANTERN};
			case 1 -> new Block[]{Blocks.MOSSY_STONE_BRICKS, Blocks.MOSS_BLOCK, Blocks.MOSSY_COBBLESTONE, Blocks.SHROOMLIGHT};
			case 2 -> new Block[]{Blocks.CUT_SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.CHISELED_SANDSTONE, Blocks.LANTERN};
			case 3 -> new Block[]{Blocks.CUT_RED_SANDSTONE, Blocks.SMOOTH_RED_SANDSTONE, Blocks.CHISELED_RED_SANDSTONE, Blocks.LANTERN};
			case 4 -> new Block[]{Blocks.DEEPSLATE_BRICKS, Blocks.POLISHED_DEEPSLATE, Blocks.CHISELED_DEEPSLATE, Blocks.SOUL_LANTERN};
			case 5 -> new Block[]{Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.SNOW_BLOCK, Blocks.SEA_LANTERN};
			case 6 -> new Block[]{Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.POLISHED_BLACKSTONE, Blocks.GILDED_BLACKSTONE, Blocks.SOUL_LANTERN};
			case 7 -> new Block[]{Blocks.PURPUR_BLOCK, Blocks.END_STONE_BRICKS, Blocks.PURPUR_PILLAR, Blocks.END_ROD};
			case 8 -> new Block[]{Blocks.PRISMARINE_BRICKS, Blocks.DARK_PRISMARINE, Blocks.PRISMARINE, Blocks.SEA_LANTERN};
			default -> new Block[]{Blocks.QUARTZ_BRICKS, Blocks.SMOOTH_QUARTZ, Blocks.GOLD_BLOCK, Blocks.GLOWSTONE};
		};
	}

	private void set(int x, int y, int z, Block b) {
		level.setBlock(new BlockPos(center.getX() + x, center.getY() + y, center.getZ() + z), b.defaultBlockState(), FLAGS);
	}

	/** Construit la salle de l'étage courant. */
	void buildRoom() {
		Block[] p = palette();
		for (int x = -R - 1; x <= R + 1; x++) for (int z = -R - 1; z <= R + 1; z++) for (int y = -3; y <= H + 1; y++) set(x, y, z, Blocks.AIR);
		boolean parkour = trial == Trial.PARCOURS;
		for (int x = -R; x <= R; x++) {
			for (int z = -R; z <= R; z++) {
				boolean edge = Math.abs(x) == R || Math.abs(z) == R;
				if (!parkour || z >= R - 4 || z <= -R + 3) {
					set(x, 0, z, (Math.abs(x) + Math.abs(z)) % 4 == 0 ? p[2] : p[1]);
					set(x, -1, z, p[0]);
				}
				if (edge) {
					for (int y = 1; y <= H; y++) {
						boolean pillar = (Math.abs(x) % 6 == 0 && Math.abs(z) == R) || (Math.abs(z) % 6 == 0 && Math.abs(x) == R);
						set(x, y, z, pillar ? p[2] : y == H ? p[2] : p[0]);
					}
				}
			}
		}
		// Lumières au sommet des piliers.
		for (int t = -12; t <= 12; t += 6) {
			for (int[] c : new int[][]{{t, -R + 1}, {t, R - 1}, {-R + 1, t}, {R - 1, t}}) set(c[0], H - 1, c[1], p[3]);
		}
		// Porte nord (fermée par des barreaux tant que l'épreuve n'est pas réussie).
		for (int x = -1; x <= 1; x++) for (int y = 1; y <= 3; y++) set(x, y, -R, Blocks.IRON_BARS);
		for (int y = 1; y <= 4; y++) {
			set(-2, y, -R, p[2]);
			set(2, y, -R, p[2]);
		}
		for (int x = -2; x <= 2; x++) set(x, 4, -R, p[2]);
		if (parkour) buildParkour(p);
	}

	/** Parcours : plateformes au-dessus du vide, de plus en plus espacées avec les étages. */
	private void buildParkour(Block[] p) {
		RandomSource r = level.getRandom();
		int z = R - 5, x = 0, y = 0;
		int gap = floor < 30 ? 2 : floor < 70 ? 3 : 3;
		while (z > -R + 5) {
			z -= gap + (r.nextFloat() < 0.3f ? 1 : 0);
			x = Math.max(-8, Math.min(8, x + r.nextInt(7) - 3));
			y = Math.max(0, Math.min(4, y + r.nextInt(3) - 1));
			int size = floor < 50 ? 1 : 0;
			for (int dx = -size; dx <= size; dx++) for (int dz = -size; dz <= size; dz++) set(x + dx, y, z + dz, p[2]);
		}
	}

	void enter(List<ServerPlayer> players, int startFloor) {
		for (ServerPlayer p : players) {
			party.add(p.getUUID());
			refs.put(p.getUUID(), p);
			returns.put(p.getUUID(), new double[]{p.getX(), p.getY(), p.getZ()});
			returnLevels.put(p.getUUID(), (ServerLevel) p.level());
		}
		goTo(startFloor);
	}

	/** Joueur par UUID : la session connectée actuelle (après une reconnexion), sinon la dernière connue. */
	ServerPlayer player(java.util.UUID id) {
		ServerPlayer online = level.getServer().getPlayerList().getPlayer(id);
		if (online != null) {
			refs.put(id, online);
			return online;
		}
		return refs.get(id);
	}

	List<ServerPlayer> players() {
		List<ServerPlayer> out = new ArrayList<>();
		for (UUID id : party) {
			ServerPlayer p = player(id);
			if (p != null && !p.isRemoved() && !p.hasDisconnected() && p.isAlive() && contains(p)) out.add(p);
		}
		return out;
	}

	private void goTo(int f) {
		floor = f;
		trial = trialFor(f);
		open = false;
		wave = 0;
		timer = 0;
		for (Mob m : alive) if (!m.isRemoved()) m.discard();
		alive.clear();
		buildRoom();
		double[] s = start();
		for (UUID id : party) {
			ServerPlayer p = player(id);
			if (p == null || p.isRemoved()) continue;
			DungeonInstance.tp(p, level, s[0], s[1], s[2]);
			p.connection.send(new ClientboundSetTitleTextPacket(Component.literal("Étage " + f).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
			p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(describe()).withStyle(ChatFormatting.YELLOW)));
			Towers.record(p, f - 1);
		}
		level.playSound(null, center, SoundEvents.BEACON_ACTIVATE, SoundSource.AMBIENT, 1.5f, 0.8f);
		timer = trial == Trial.SURVIE ? (Towers.fastTrials ? 100 : 20 * (35 + Math.min(25, f / 4))) : 60;
	}

	String describe() {
		return switch (trial) {
			case COMBAT -> "Épreuve : combat — élimine tous les monstres";
			case ELITE -> "Épreuve : élite — abats le champion";
			case PARCOURS -> "Épreuve : parcours — atteins la porte sans tomber";
			case SURVIE -> "Épreuve : survie — tiens jusqu'à la fin du compte à rebours";
			case GARDIEN -> "Gardien de l'étage " + floor;
		};
	}

	// ------------------------------------------------------------------ monstres

	static List<EntityType<? extends Mob>> pool(int floor) {
		return switch (Math.min(9, (floor - 1) / 10)) {
			case 0 -> List.of(Monsters.GOULE_DES_MARAIS, Monsters.BRIGAND_DES_STEPPES, Monsters.ARAIGNEE_TISSEUSE);
			case 1 -> List.of(Monsters.RODEUR_DE_JUNGLE, Monsters.ARCHER_SYLVESTRE, Monsters.SORCIERE_DES_MARAIS, Monsters.VASE_TOXIQUE);
			case 2 -> List.of(Monsters.CHEVALIER_DECHU, Monsters.ANCIEN_FORET_SOMBRE, Monsters.ARCHER_SYLVESTRE);
			case 3 -> List.of(Monsters.MOMIE_DES_SABLES, Monsters.ESPRIT_DE_BRAISE, Monsters.BRIGAND_DES_STEPPES);
			case 4 -> List.of(Monsters.BETE_DES_BADLANDS, Monsters.MOMIE_DES_SABLES, Monsters.ESPRIT_DE_BRAISE);
			case 5 -> List.of(Monsters.YETI, Monsters.SPECTRE_DE_GIVRE, Monsters.ARAIGNEE_DES_CAVERNES);
			case 6 -> List.of(Monsters.CULTISTE_DU_NEANT, Monsters.SPECTRE_DE_GIVRE, Monsters.CHEVALIER_DECHU);
			default -> List.of(Monsters.CULTISTE_DU_NEANT, Monsters.CHEVALIER_DECHU, Monsters.YETI, Monsters.BETE_DES_BADLANDS,
					Monsters.ESPRIT_DE_BRAISE, Monsters.ARAIGNEE_DES_CAVERNES);
		};
	}

	static List<EntityType<? extends Mob>> guardians(int floor) {
		List<EntityType<? extends Mob>> all = List.of(Monsters.ROI_DES_GOULES, Monsters.COLOSSE_DE_LA_FORET, Monsters.GARDIEN_DES_SABLES,
				Monsters.YETI_ALPHA, Monsters.HERAUT_DU_NEANT);
		int i = (floor / 10 - 1) % all.size();
		// À partir de l'étage 60 : deux gardiens à la fois.
		return floor >= 60 ? List.of(all.get(i), all.get((i + 2) % all.size())) : List.of(all.get(i));
	}

	private Mob spawn(EntityType<? extends Mob> type, double x, double z, int lvl) {
		Mob m = type.create(level, EntitySpawnReason.MOB_SUMMONED);
		if (m == null) return null;
		m.setPos(center.getX() + x + 0.5, center.getY() + 1, center.getZ() + z + 0.5);
		lvl = Math.max(1, Math.min(MobLevels.V1_MAX_LEVEL, lvl));
		((AttachmentTarget) m).setAttached(MobLevels.LEVEL, lvl);
		MobLevels.apply(m, lvl);
		m.setHealth(m.getMaxHealth());
		m.setPersistenceRequired();
		m.addTag(MOB_TAG);
		List<ServerPlayer> ps = players();
		if (!ps.isEmpty()) m.setTarget(ps.get(level.getRandom().nextInt(ps.size())));
		level.addFreshEntity(m);
		alive.add(m);
		level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, m.getX(), m.getY() + 0.5, m.getZ(), 8, 0.3, 0.5, 0.3, 0.02);
		return m;
	}

	private void boost(Mob m, double hp, String id) {
		AttributeInstance inst = m.getAttribute(Attributes.MAX_HEALTH);
		if (inst != null) inst.addOrReplacePermanentModifier(new AttributeModifier(Identifier.fromNamespaceAndPath("rpgmod", id), hp, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		m.setHealth(m.getMaxHealth());
	}

	private void spawnWave() {
		RandomSource r = level.getRandom();
		var pool = pool(floor);
		int n = 4 + floor / 12 + players().size() * 2;
		for (int k = 0; k < n; k++) spawn(pool.get(r.nextInt(pool.size())), r.nextInt(19) - 9, r.nextInt(13) - 10, floor);
		wave++;
	}

	private void startTrial() {
		RandomSource r = level.getRandom();
		int ps = Math.max(1, players().size());
		switch (trial) {
			case COMBAT -> spawnWave();
			case ELITE -> {
				var pool = pool(floor);
				Mob e = spawn(pool.get(r.nextInt(pool.size())), 0, -6, floor + 2);
				if (e != null) {
					Champions.promote(e, Champions.Affix.values()[r.nextInt(Champions.Affix.values().length)]);
					boost(e, 1.0 + 0.5 * (ps - 1), "tour_elite");
				}
				for (int k = 0; k < 2 + ps; k++) spawn(pool.get(r.nextInt(pool.size())), r.nextInt(15) - 7, -4 - r.nextInt(6), floor);
			}
			case GARDIEN -> {
				int i = 0;
				for (var t : guardians(floor)) {
					Mob b = spawn(t, i == 0 ? -4 : 4, -6, floor + 2);
					i++;
					if (b == null) continue;
					boost(b, 1.0 + 0.6 * (ps - 1) + (b instanceof Bosses.Boss ? 0 : 6), "tour_gardien");
					b.setCustomName(Component.literal("Gardien de l'étage " + floor + " — ").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)
							.append(b.getType().getDescription().copy()));
				}
			}
			default -> {
			}
		}
	}

	/** Appelé toutes les 10 ticks. Renvoie false quand la montée est terminée. */
	boolean tick() {
		List<ServerPlayer> ps = players();
		empty = ps.isEmpty() ? empty + 10 : 0;
		if (empty > 400 || finished) {
			close();
			return false;
		}
		alive.removeIf(m -> !m.isAlive() || m.isRemoved());
		for (Mob m : alive) {
			if (m.getTarget() == null && !ps.isEmpty()) m.setTarget(ps.get(level.getRandom().nextInt(ps.size())));
			if (!contains(m) || m.getY() < center.getY() - 6) m.teleportTo(center.getX() + 0.5, center.getY() + 1, center.getZ() - 4.5);
		}
		// Chute dans le vide : retour au départ (pas de mort).
		for (ServerPlayer p : ps) {
			if (p.getY() < center.getY() - 8) {
				double[] s = start();
				DungeonInstance.tp(p, level, s[0], s[1], s[2]);
				p.fallDistance = 0;
				p.sendOverlayMessage(Component.literal("Tu es tombé… retour au départ.").withStyle(ChatFormatting.GRAY));
			}
		}
		if (open) {
			double[] e = exit();
			level.sendParticles(ParticleTypes.END_ROD, e[0], e[1] + 1, e[2], 6, 0.6, 0.8, 0.2, 0.01);
			for (ServerPlayer p : ps) {
				if (p.distanceToSqr(e[0], e[1], e[2]) < 3.0) {
					if (floor >= Towers.MAX_FLOOR) {
						summit(ps);
						return false;
					}
					goTo(floor + 1);
					return true;
				}
			}
			return true;
		}
		if (timer > 0) {
			timer -= 10;
			if (trial == Trial.SURVIE) {
				if (timer % 60 == 0) {
					var pool = pool(floor);
					RandomSource r = level.getRandom();
					for (int k = 0; k < 1 + ps.size(); k++) {
						int side = r.nextInt(4);
						int t = r.nextInt(21) - 10;
						spawn(pool.get(r.nextInt(pool.size())), side < 2 ? t : side == 2 ? -11 : 11, side < 2 ? (side == 0 ? -11 : 9) : t, floor);
					}
				}
				if (timer % 100 == 0) for (ServerPlayer p : ps) p.sendOverlayMessage(Component.literal("Survie : " + (timer / 20) + " s").withStyle(ChatFormatting.RED));
				if (timer <= 0) {
					for (Mob m : alive) m.discard();
					alive.clear();
					clear(ps);
				}
				return true;
			}
			if (timer <= 0 && trial != Trial.PARCOURS) startTrial();
			return true;
		}
		switch (trial) {
			case PARCOURS -> {
				double[] e = exit();
				for (ServerPlayer p : ps) if (p.getZ() < e[2] + 4 && p.getY() > center.getY() - 1) clear(ps);
			}
			case COMBAT -> {
				if (alive.isEmpty()) {
					if (wave < 2) spawnWave();
					else clear(ps);
				}
			}
			default -> {
				if (alive.isEmpty()) clear(ps);
			}
		}
		return true;
	}

	/** Épreuve réussie : récompenses de l'étage, la porte s'ouvre. */
	private void clear(List<ServerPlayer> ps) {
		if (open) return;
		open = true;
		for (int x = -1; x <= 1; x++) for (int y = 1; y <= 3; y++) set(x, y, -R, Blocks.AIR);
		level.playSound(null, center, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1f, 1.2f);
		RandomSource r = level.getRandom();
		for (ServerPlayer p : ps) {
			Towers.record(p, floor);
			int lvl = Math.max(1, RpgAttachments.get(p).level());
			Progression.addXp(p, Progression.xpToNext(Math.min(lvl, floor)) / (floor % 10 == 0 ? 2 : 8));
			int coins = 40 + floor * floor * (floor % 10 == 0 ? 6 : 1);
			Economy.give(p, coins);
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✔ Étage " + floor + " franchi ! +" + Economy.format(coins) + ". La porte nord est ouverte.")
					.withStyle(ChatFormatting.GREEN));
			if (floor % 10 == 0) {
				int il = Math.max(1, Math.min(com.carlostm2.rpgmod.rpg.Progression.MAX_LEVEL, floor));
				ItemRarity rarity = Loot.rollRarity(r, il, 60 + floor);
				if (rarity.ordinal() < ItemRarity.RARE.ordinal()) rarity = ItemRarity.RARE;
				if (rarity == ItemRarity.MYTHIQUE && r.nextFloat() > 0.3f) rarity = ItemRarity.LEGENDAIRE;
				ItemStack prize;
				float f = r.nextFloat();
				if (f < 0.4f) {
					var set = Loot.randomSet(il, r, s -> !s.armorPieces().isEmpty());
					prize = Equipment.createArmor(set, set.armorPieces().get(r.nextInt(set.armorPieces().size())), il, rarity, r);
				} else if (f < 0.75f) prize = RpgItems.create(com.carlostm2.rpgmod.prof.Recipes.classWeapon(p), il, rarity, r);
				else {
					prize = FreeGear.randomUniqueAtLeast(il, ItemRarity.RARE, r);
					if (prize.isEmpty()) prize = FreeGear.armor(r.nextInt(4), il, rarity, r);
				}
				com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Trésor du gardien : ").withStyle(ChatFormatting.GOLD).append(prize.getHoverName()));
				if (!p.getInventory().add(prize) && !prize.isEmpty()) p.spawnAtLocation(level, prize);
			}
		}
	}

	private void summit(List<ServerPlayer> ps) {
		for (ServerPlayer p : ps) {
			Towers.record(p, Towers.MAX_FLOOR);
			p.connection.send(new ClientboundSetTitleTextPacket(Component.literal("SOMMET DE LA TOUR").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Tu as atteint le sommet de la Tour. Peu d'Éveillés peuvent en dire autant.").withStyle(ChatFormatting.GOLD));
		}
		finished = true;
		close();
	}

	/** Mort : la montée s'arrête pour ce joueur. */
	boolean onRespawn(ServerPlayer p) {
		if (!party.contains(p.getUUID())) return false;
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Tu es tombé à l'étage " + floor + ". Ta montée s'arrête ici ; ton record est gardé.").withStyle(ChatFormatting.RED));
		leave(p);
		return true;
	}

	void leave(ServerPlayer p) {
		double[] ret = returns.get(p.getUUID());
		ServerLevel rl = returnLevels.get(p.getUUID());
		party.remove(p.getUUID());
		refs.remove(p.getUUID());
		if (ret != null && rl != null) DungeonInstance.tp(p, rl, ret[0], ret[1], ret[2]);
	}

	void close() {
		for (Mob m : alive) if (!m.isRemoved()) m.discard();
		alive.clear();
		for (UUID id : new ArrayList<>(party)) {
			ServerPlayer p = player(id);
			if (p != null && contains(p)) leave(p);
		}
		finished = true;
	}
}
