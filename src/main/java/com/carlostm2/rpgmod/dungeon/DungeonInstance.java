package com.carlostm2.rpgmod.dungeon;

import com.carlostm2.rpgmod.item.Equipment;
import com.carlostm2.rpgmod.item.Economy;
import com.carlostm2.rpgmod.item.ItemRarity;
import com.carlostm2.rpgmod.item.Loot;
import com.carlostm2.rpgmod.item.LootBags;
import com.carlostm2.rpgmod.item.RpgItems;
import com.carlostm2.rpgmod.item.WeaponKind;
import com.carlostm2.rpgmod.mob.Bosses;
import com.carlostm2.rpgmod.quest.Quests;
import com.carlostm2.rpgmod.rpg.Progression;
import com.carlostm2.rpgmod.world.MobLevels;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Une partie de donjon : construite dans la dimension « rpgmod:donjons » (secours : x = 4 000 000, y = 290), une suite de salles séparées par
 * des grilles qui s'ouvrent quand la salle est vidée, puis la salle du boss. Le groupe est ramené à son point
 * de départ à la fin.
 */
public final class DungeonInstance {
	static final int ROOM = 15, BOSS_ROOM = 23, STEP = 20, H = 6, BOSS_H = 9;
	private static final int FLAGS = 2 | 16;

	final Dungeon def;
	final ServerLevel level;
	final BlockPos origin;
	final List<UUID> party = new ArrayList<>();
	final Map<UUID, Return> returns = new HashMap<>();
	private final Map<UUID, ServerPlayer> refs = new HashMap<>();
	private final List<Mob> alive = new ArrayList<>();
	private int room = -1;
	private boolean waiting;
	private Mob boss;
	private ServerBossEvent eliteBar;
	private int age, closing = -1, empty;
	boolean finished;
	Runnable onWin;
	int slot = -1;

	record Return(ServerLevel level, double x, double y, double z) {
	}

	DungeonInstance(Dungeon def, ServerLevel level, BlockPos origin) {
		this.def = def;
		this.level = level;
		this.origin = origin;
		this.event = ZoneEvent.of(this);
	}

	public ServerLevel level() {
		return level;
	}

	public boolean isFinished() {
		return finished;
	}

	public List<Mob> aliveMobs() {
		return List.copyOf(alive);
	}

	public int currentRoom() {
		return room;
	}

	public int roomMinX(int i) {
		return origin.getX() + i * STEP;
	}

	int size(int i) {
		return i >= def.rooms() ? BOSS_ROOM : ROOM;
	}

	int height(int i) {
		return i >= def.rooms() ? BOSS_H : H;
	}

	boolean contains(net.minecraft.world.entity.Entity e) {
		return e.level() == level && e.getX() >= origin.getX() - 4 && e.getX() <= roomMinX(def.rooms()) + BOSS_ROOM + 4
				&& Math.abs(e.getZ() - origin.getZ()) < 16 && e.getY() > origin.getY() - 6;
	}

	// ------------------------------------------------------------------ construction

	/** Écriture de bloc (immédiate, ou mise dans la file de construction pendant build()). */
	interface BlockSetter {
		void set(int x, int y, int z, BlockState s);
	}

	private com.carlostm2.rpgmod.world.BuildQueue.Ops ops;
	final ZoneEvent event;
	/** Faux tant que la salle n'est pas construite et le groupe entré. */
	boolean ready;

	private void set(int x, int y, int z, Block b) {
		set(x, y, z, b.defaultBlockState());
	}

	private void set(int x, int y, int z, BlockState s) {
		if (ops != null) ops.add(x, y, z, s);
		else level.setBlock(new BlockPos(x, y, z), s, FLAGS);
	}

	/** Prépare toutes les écritures de blocs sans les faire (elles passent par la file de construction). */
	com.carlostm2.rpgmod.world.BuildQueue.Ops plan() {
		ops = new com.carlostm2.rpgmod.world.BuildQueue.Ops();
		build();
		var out = ops;
		ops = null;
		return out;
	}

	/** Autotest des mécaniques de la mine. */
	public String testHook() {
		return event == null ? null : event.testAdvance();
	}

	Mob boss() {
		return boss;
	}

	void track(Mob m) {
		alive.add(m);
	}

	/** Chaque tick (mécaniques fines, comme le wagon de la mine). */
	void fastTick() {
		if (ready && !finished && event != null) event.tick();
	}

	void build() {
		Dungeon.Theme t = def.theme();
		RandomSource r = level.getRandom();
		int oy = origin.getY(), oz = origin.getZ();
		for (int i = 0; i <= def.rooms(); i++) {
			int x0 = roomMinX(i), s = size(i), h = height(i), half = s / 2;
			for (int x = x0 - 1; x <= x0 + s; x++) {
				for (int z = oz - half - 1; z <= oz + half + 1; z++) {
					boolean edge = x == x0 - 1 || x == x0 + s || z == oz - half - 1 || z == oz + half + 1;
					set(x, oy, z, (x + z) % 7 == 0 ? t.pillar() : t.floor());
					set(x, oy + h + 1, z, (x - x0) % 4 == 2 && (z - oz) % 4 == 0 && !edge ? t.light() : t.ceiling());
					for (int y = oy + 1; y <= oy + h; y++) set(x, y, z, edge ? ((y == oy + 1 || y == oy + h) ? t.pillar() : t.wall()) : Blocks.AIR);
				}
			}
			// Piliers dans les coins et décor au sol.
			for (int[] c : new int[][]{{x0 + 1, oz - half + 1}, {x0 + s - 2, oz - half + 1}, {x0 + 1, oz + half - 1}, {x0 + s - 2, oz + half - 1}}) {
				for (int y = oy + 1; y <= oy + h; y++) set(c[0], y, c[1], t.pillar());
				set(c[0], oy + h - 1, c[1] + (c[1] < oz ? 1 : -1), t.light());
			}
			if (t.deco() != null) {
				for (int k = 0; k < s; k++) {
					int x = x0 + 1 + r.nextInt(s - 2), z = oz - half + 1 + r.nextInt(s - 2);
					if (Math.abs(z - oz) > 2) set(x, oy + 1, z, t.deco());
				}
			}
			// Couloir vers la salle suivante, fermé par une grille.
			if (i < def.rooms()) {
				for (int x = x0 + s; x < roomMinX(i + 1); x++) {
					for (int z = oz - 2; z <= oz + 2; z++) {
						set(x, oy, z, t.floor());
						set(x, oy + 4, z, t.ceiling());
						for (int y = oy + 1; y <= oy + 3; y++) set(x, y, z, Math.abs(z - oz) == 2 ? t.wall() : Blocks.AIR);
					}
				}
				gate(i, true);
			}
		}
		// Entrée : une petite lumière.
		set(roomMinX(0) + 1, origin.getY() + 1, oz, Blocks.LANTERN);
		if (event != null) event.build(this::set);
	}

	/** Grille entre la salle i et la suivante. */
	private void gate(int i, boolean closed) {
		int x = roomMinX(i) + ROOM + 2;
		for (int z = origin.getZ() - 1; z <= origin.getZ() + 1; z++) {
			for (int y = origin.getY() + 1; y <= origin.getY() + 3; y++) set(x, y, z, closed ? Blocks.IRON_BARS : Blocks.AIR);
		}
	}

	// ------------------------------------------------------------------ déroulement

	void enter(List<ServerPlayer> players) {
		ready = true;
		for (ServerPlayer p : players) {
			if (p.hasDisconnected() || !p.isAlive()) continue;
			party.add(p.getUUID());
			refs.put(p.getUUID(), p);
			returns.put(p.getUUID(), new Return(p.level(), p.getX(), p.getY(), p.getZ()));
			tp(p, level, roomMinX(0) + 2.5, origin.getY() + 1, origin.getZ() + 0.5);
			p.sendSystemMessage(Component.literal("⚔ " + def.name() + " — niveau " + def.level()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
			p.sendSystemMessage(Component.literal(def.lore()).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
			p.sendSystemMessage(leaveButton());
		}
		spawnRoom(0);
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

	private void spawnRoom(int i) {
		room = i;
		waiting = false;
		alive.clear();
		RandomSource r = level.getRandom();
		int n = players().size();
		int x0 = roomMinX(i), half = size(i) / 2;
		if (i >= def.rooms()) {
			spawnBoss();
			return;
		}
		if (event != null && event.startRoom(i)) return;
		int count = 3 + i + n * 2;
		// Monstres propres au donjon (bestiaire « donjon_<id> »), mêlés aux habitués.
		List<EntityType<? extends Mob>> own = com.carlostm2.rpgmod.mob.Bestiary.pool("donjon_" + def.id());
		for (int k = 0; k < count; k++) {
			EntityType<? extends Mob> type = !own.isEmpty() && r.nextFloat() < 0.55f ? own.get(r.nextInt(own.size()))
					: def.mobs().get(r.nextInt(def.mobs().size())).get();
			Mob m = type.create(level, EntitySpawnReason.MOB_SUMMONED);
			if (m == null) continue;
			m.setPos(x0 + 3 + r.nextInt(ROOM - 5) + 0.5, origin.getY() + 1, origin.getZ() - half + 2 + r.nextInt(ROOM - 4) + 0.5);
			prepare(m, def.level() + i);
			// Des tailles variées : un grand par salle, des avortons, et un colosse possible à partir de la 2e salle.
			com.carlostm2.rpgmod.mob.Sizes.Size size = k == 0 ? com.carlostm2.rpgmod.mob.Sizes.Size.GRAND
					: k == 1 && i >= 1 && r.nextFloat() < 0.3f ? com.carlostm2.rpgmod.mob.Sizes.Size.COLOSSE
					: r.nextFloat() < 0.2f ? com.carlostm2.rpgmod.mob.Sizes.Size.MINUSCULE : null;
			if (size != null) com.carlostm2.rpgmod.mob.Sizes.force(m, size);
			level.addFreshEntity(m);
			alive.add(m);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, m.getX(), m.getY() + 0.5, m.getZ(), 6, 0.3, 0.4, 0.3, 0.02);
		}
		if (event != null) event.afterSpawn(i);
		for (ServerPlayer p : players()) {
			p.sendOverlayMessage(Component.literal("Salle " + (i + 1) + " / " + def.rooms() + " — " + alive.size() + " ennemis").withStyle(ChatFormatting.RED));
		}
	}

	void prepare(Mob m, int lvl) {
		((AttachmentTarget) m).setAttached(MobLevels.LEVEL, lvl);
		MobLevels.apply(m, lvl);
		m.setHealth(m.getMaxHealth());
		m.setPersistenceRequired();
		m.addTag(Dungeons.MOB_TAG);
		List<ServerPlayer> ps = players();
		if (!ps.isEmpty()) m.setTarget(ps.get(level.getRandom().nextInt(ps.size())));
	}

	private void spawnBoss() {
		Mob b = def.boss().get().create(level, EntitySpawnReason.MOB_SUMMONED);
		if (b == null) return;
		int cx = roomMinX(def.rooms()) + BOSS_ROOM / 2;
		b.setPos(cx + 0.5, origin.getY() + 1, origin.getZ() + 0.5);
		prepare(b, def.level() + 2);
		if (!(b instanceof Bosses.Boss)) {
			// Boss « élite » des donjons indépendants : un monstre géant, bien plus solide.
			add(b, Attributes.SCALE, 1.3, AttributeModifier.Operation.ADD_VALUE);
			add(b, Attributes.MAX_HEALTH, 11, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
			add(b, Attributes.ATTACK_DAMAGE, 0.7, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
			add(b, Attributes.KNOCKBACK_RESISTANCE, 0.8, AttributeModifier.Operation.ADD_VALUE);
			b.setHealth(b.getMaxHealth());
			b.addTag(Dungeons.ELITE_TAG);
			b.setGlowingTag(true);
			eliteBar = new ServerBossEvent(UUID.randomUUID(), Component.literal(def.bossName()), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
		}
		b.setCustomName(Component.literal(def.bossName()));
		level.addFreshEntity(b);
		boss = b;
		alive.add(b);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, b.getX(), b.getY() + 1, b.getZ(), 1, 0, 0, 0, 0);
		level.playSound(null, b.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1f, 0.7f);
		for (ServerPlayer p : players()) {
			p.sendSystemMessage(Component.literal("☠ " + def.bossName() + " se dresse devant vous !").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
		}
	}

	private static void add(Mob m, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> a, double v, AttributeModifier.Operation op) {
		AttributeInstance inst = m.getAttribute(a);
		if (inst != null) inst.addOrReplacePermanentModifier(new AttributeModifier(Identifier.fromNamespaceAndPath("rpgmod", "donjon_elite"), v, op));
	}

	/** Appelé toutes les 10 ticks. Renvoie false quand la partie est terminée. */
	boolean tick() {
		age += 10;
		// Pas encore prête : la construction est en cours (avec une limite de sécurité).
		if (!ready) return age < 20 * 120;
		List<ServerPlayer> ps = players();
		if (closing >= 0) {
			closing -= 10;
			if (closing <= 0) {
				close();
				return false;
			}
			return true;
		}
		// Tout le groupe est mort : on attend 30 s qu'il réapparaisse à l'entrée.
		empty = ps.isEmpty() ? empty + 10 : 0;
		if (empty > 600 || age > 20 * 60 * 30) {
			if (com.carlostm2.rpgmod.SelfTest.ACTIVE) {
				for (ServerPlayer p : refs.values()) com.carlostm2.rpgmod.RpgMod.LOGGER.info("SELFTEST donjon fermeture : {} vivant={} retiré={} dedans={} pos={}",
						p.getName().getString(), p.isAlive(), p.isRemoved(), contains(p), p.blockPosition());
			}
			close();
			return false;
		}
		if (eliteBar != null && boss != null) {
			eliteBar.setProgress(Math.max(0, boss.getHealth() / boss.getMaxHealth()));
			for (ServerPlayer p : ps) if (!eliteBar.getPlayers().contains(p)) eliteBar.addPlayer(p);
		}
		alive.removeIf(m -> !m.isAlive() || m.isRemoved());
		// Un monstre ne doit pas rester sans cible.
		for (Mob m : alive) if (m.getTarget() == null && !ps.isEmpty()) m.setTarget(ps.get(0));
		if (room >= def.rooms()) {
			if (boss != null && !boss.isAlive()) victory(ps);
			return true;
		}
		if (!waiting && alive.isEmpty() && (event == null || !event.blocksGate())) {
			waiting = true;
			gate(room, false);
			for (ServerPlayer p : ps) {
				p.sendOverlayMessage(Component.literal(room + 1 < def.rooms() ? "La grille s'ouvre…" : "La grille s'ouvre… le boss vous attend.")
						.withStyle(ChatFormatting.GREEN));
			}
			level.playSound(null, new BlockPos(roomMinX(room) + ROOM + 2, origin.getY() + 1, origin.getZ()), SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1f, 0.8f);
		}
		if (waiting) {
			int next = room + 1;
			for (ServerPlayer p : ps) {
				if (p.getX() >= roomMinX(next) + 1) {
					spawnRoom(next);
					break;
				}
			}
		}
		return true;
	}

	private void victory(List<ServerPlayer> ps) {
		finished = true;
		closing = 200;
		if (eliteBar != null) eliteBar.removeAllPlayers();
		RandomSource r = level.getRandom();
		for (ServerPlayer p : ps) {
			p.sendSystemMessage(Component.literal("✔ " + def.name() + " terminé ! Retour dans 10 secondes.").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
			Progression.addXp(p, 2 * Progression.xpToNext(Math.min(Progression.MAX_LEVEL - 1, def.level())));
			Economy.give(p, def.level() * def.level() * 4 + 100);
			int lvl = Math.min(100, def.level() + 2);
			ItemRarity rarity = Loot.rollRarity(r, lvl, 60);
			if (rarity.ordinal() < ItemRarity.RARE.ordinal()) rarity = ItemRarity.RARE;
			ItemStack prize;
			float k = r.nextFloat();
			if (k < 0.35f) prize = Equipment.createSetJewel(Loot.randomSet(lvl, r, s -> s.jewelCount() > 0), r.nextInt(4), lvl, rarity, r);
			else if (k < 0.7f) {
				var set = Loot.randomSet(lvl, r, s -> !s.armorPieces().isEmpty());
				var pcs = set.armorPieces();
				prize = Equipment.createArmor(set, pcs.get(r.nextInt(pcs.size())), lvl, rarity, r);
			} else prize = RpgItems.create(com.carlostm2.rpgmod.prof.Recipes.classWeapon(p), lvl, rarity, r);
			java.util.List<ItemStack> chest = new java.util.ArrayList<>();
			chest.add(prize);
			com.carlostm2.rpgmod.mount.Mounts.bonusDrop(p, lvl, 0.04, chest);
			LootBags.addTo(chest, r.nextFloat() < 0.2f ? LootBags.Tier.COFFRET : LootBags.Tier.SAC);
			com.carlostm2.rpgmod.item.SlotMachine.play(p, "Trésor : " + def.name(), chest);
			if (def.id().startsWith("portail")) {
				com.carlostm2.rpgmod.title.Titles.count(p, "portails", 1);
				continue;
			}
			Quests.onDungeon(p, def.id());
			// Mine abandonnée : la première victoire débloque le plan de la lanterne de mineur.
			if (event instanceof MineEvent && com.carlostm2.rpgmod.title.Titles.data(p).counter("plan_lanterne") == 0) {
				com.carlostm2.rpgmod.title.Titles.count(p, "plan_lanterne", 1);
				p.sendSystemMessage(Component.literal("📜 Nouveau plan : Lanterne de mineur !").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
				p.sendSystemMessage(Component.literal("À fabriquer chez le Forgeron (près d'une enclume, niveau 1) : 1 lingot de fer, 1 torche, 2 charbons → 2 lanternes. "
						+ "En voici une pour commencer.").withStyle(ChatFormatting.YELLOW));
				ItemStack lamp = new ItemStack(com.carlostm2.rpgmod.world.RpgBlocks.LANTERNE);
				if (!p.getInventory().add(lamp)) p.spawnAtLocation(level, lamp);
			}
			com.carlostm2.rpgmod.title.Titles.count(p, "donjons", 1);
			com.carlostm2.rpgmod.title.Titles.count(p, "donjon_" + def.id(), 1);
		}
		if (onWin != null) onWin.run();
		level.playSound(null, new BlockPos(roomMinX(def.rooms()) + BOSS_ROOM / 2, origin.getY() + 1, origin.getZ()),
				SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1f, 1f);
	}

	/** Message cliquable pour quitter le donjon. */
	static Component leaveButton() {
		return Component.literal("[Quitter le donjon]").withStyle(st -> st.withColor(ChatFormatting.RED).withUnderlined(true)
				.withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand("/rpg quitter"))
				.withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(Component.literal("Retour à ton point de départ (aussi : /rpg quitter)"))))
				.append(Component.literal("  (ou /rpg quitter)").withStyle(ChatFormatting.DARK_GRAY));
	}

	/** Le joueur est réapparu après une mort dans le donjon : retour à l'entrée. */
	boolean respawn(ServerPlayer p) {
		if (!party.contains(p.getUUID()) || finished) return false;
		refs.put(p.getUUID(), p);
		tp(p, level, roomMinX(0) + 2.5, origin.getY() + 1, origin.getZ() + 0.5);
		p.sendSystemMessage(Component.literal("Tu reviens à l'entrée du donjon.").withStyle(ChatFormatting.GRAY));
		p.sendSystemMessage(leaveButton());
		return true;
	}

	/** Téléporte un joueur (autre dimension possible), avec une méthode de secours dans la même dimension. */
	public static void tp(ServerPlayer p, ServerLevel to, double x, double y, double z) {
		to.getChunk((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4);
		boolean ok = p.teleportTo(to, x, y, z, Set.of(), p.getYRot(), p.getXRot(), true);
		if ((!ok || p.distanceToSqr(x, y, z) > 4) && p.level() == to) p.teleportTo(x, y, z);
		if (p.distanceToSqr(x, y, z) > 4 && p.level() == to) p.setPos(x, y, z);
	}

	/** Ramène le groupe et retire les monstres restants. */
	void close() {
		if (eliteBar != null) eliteBar.removeAllPlayers();
		if (event != null) event.close();
		for (Mob m : alive) if (!m.isRemoved()) m.discard();
		for (net.minecraft.world.entity.Entity e : level.getEntitiesOfClass(Mob.class,
				new net.minecraft.world.phys.AABB(origin.getX() - 4, origin.getY() - 4, origin.getZ() - 16,
						roomMinX(def.rooms()) + BOSS_ROOM + 4, origin.getY() + 14, origin.getZ() + 16), m -> m.entityTags().contains(Dungeons.MOB_TAG))) {
			e.discard();
		}
		for (UUID id : party) {
			ServerPlayer p = player(id);
			Return ret = returns.get(id);
			if (p != null && ret != null && contains(p)) tp(p, ret.level(), ret.x(), ret.y(), ret.z());
		}
	}
}
