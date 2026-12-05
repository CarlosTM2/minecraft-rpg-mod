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
	static final int H = 8;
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
		this.layout = Layout.generate(def.id(), def.rooms(), origin);
		this.style = Decor.style(def);
		this.trials = new Trials(this);
		this.event = ZoneEvent.of(this);
	}

	final Layout layout;
	final Decor.Style style;
	final Trials trials;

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

	Layout.Box box(int i) {
		return layout.rooms.get(Math.max(0, Math.min(i, layout.rooms.size() - 1)));
	}

	/** Premier bloc intérieur (x) de la salle i. */
	public int roomMinX(int i) {
		return box(i).x0() + 1;
	}

	/** Premier bloc intérieur (z) de la salle i. */
	public int roomMinZ(int i) {
		return box(i).z0() + 1;
	}

	/** Largeur intérieure en x. */
	int sizeX(int i) {
		return box(i).sx() - 2;
	}

	/** Largeur intérieure en z. */
	int sizeZ(int i) {
		return box(i).sz() - 2;
	}

	int cx(int i) {
		return box(i).cx();
	}

	int cz(int i) {
		return box(i).cz();
	}

	int height(int i) {
		return box(i).h();
	}

	/** Point d'arrivée dans la salle i (juste après la porte), pour l'autotest et les retours à l'entrée. */
	public double[] entryPoint(int i) {
		if (i <= 0 || i - 1 >= layout.corridors.size()) return new double[]{cx(0) + 0.5, origin.getY() + 1, cz(0) + 5.5};
		Layout.Corridor c = layout.corridors.get(i - 1);
		int[] last = c.cells().get(c.cells().size() - 1);
		return new double[]{last[0] + c.out().dx * 2 + 0.5, origin.getY() + 1, last[1] + c.out().dz * 2 + 0.5};
	}

	boolean contains(net.minecraft.world.entity.Entity e) {
		return e.level() == level && e.getX() >= layout.minX - 4 && e.getX() <= layout.maxX + 4
				&& e.getZ() >= layout.minZ - 4 && e.getZ() <= layout.maxZ + 4 && e.getY() > origin.getY() - 14;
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
	/** Point de vue pour les captures : d'un coin de la salle vers son centre (x, y, z, lacet, tangage). */
	public double[] view(int room) {
		Layout.Box b = box(room);
		double x = b.x0() + 2.5, z = b.z0() + 2.5, y = origin.getY() + Math.min(b.h() - 1, 7);
		double yaw = Math.toDegrees(Math.atan2(-(b.cx() + 0.5 - x), b.cz() + 0.5 - z));
		return new double[]{x, y, z, yaw, 28};
	}

	/** Point de vue d'une épreuve : depuis l'entrée, dans l'axe de la salle. */
	public double[] trialView(int k) {
		if (k >= layout.trials.size()) return null;
		Layout.Trial t = layout.trials.get(k);
		int[] a = Trials.at(t, 0, 0), b = Trials.at(t, Trials.length(t) - 1, 0);
		double yaw = Math.toDegrees(Math.atan2(-(b[0] - a[0]), b[1] - a[1]));
		return new double[]{a[0] + 0.5, origin.getY() + 4, a[1] + 0.5, yaw, 22};
	}

	public int trialCount() {
		return layout.trials.size();
	}

	/** Autotest des épreuves facultatives. */
	public String testTrials(ServerPlayer p) {
		return trials.test(p);
	}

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
		if (!ready || finished) return;
		if (event != null) event.tick();
		trials.tick();
	}

	void build() {
		java.util.Random r = new java.util.Random(def.id().hashCode() * 7L + 3);
		for (int i = 0; i < layout.rooms.size(); i++) buildRoom(i, r);
		for (Layout.Corridor c : layout.corridors) buildCorridor(c, r);
		for (Layout.Trial t : layout.trials) buildCorridor(t.corridor(), r);
		trials.build(this::set, style, r);
		for (int i = 0; i < def.rooms() && i < layout.corridors.size(); i++) gate(i, true);
		if (event != null) event.build(this::set);
	}

	private BlockState floorAt(java.util.Random r) {
		BlockState[] f = style.floor();
		return f[r.nextInt(f.length)];
	}

	/** Une salle : sol varié et frise, murs avec soubassement et bandeau, piliers, lumières, suspensions, objets et pièces de décor. */
	private void buildRoom(int i, java.util.Random r) {
		Layout.Box b = layout.rooms.get(i);
		boolean boss = i == layout.rooms.size() - 1, hall = i == 0;
		int oy = origin.getY(), h = b.h();
		for (int x = b.x0(); x <= b.x1(); x++) {
			for (int z = b.z0(); z <= b.z1(); z++) {
				boolean edge = x == b.x0() || x == b.x1() || z == b.z0() || z == b.z1();
				int dw = Math.min(Math.min(x - b.x0(), b.x1() - x), Math.min(z - b.z0(), b.z1() - z));
				set(x, oy, z, dw == 1 || (boss && dw == 3) ? style.trim() : floorAt(r));
				set(x, oy - 1, z, style.wall());
				boolean lamp = !edge && Math.floorMod(x - b.cx(), 4) == 2 && Math.floorMod(z - b.cz(), 4) == 2;
				set(x, oy + h + 1, z, lamp ? style.light() : style.ceiling());
				for (int y = oy + 1; y <= oy + h; y++) {
					BlockState w = y == oy + 1 ? style.wallAlt() : y == oy + h ? style.trim() : style.wall();
					set(x, y, z, edge ? w : Blocks.AIR.defaultBlockState());
				}
			}
		}
		// Mosaïque au centre : losange de frise et rosace (au sol, ne gêne pas les combats).
		for (int dx = -4; dx <= 4; dx++)
			for (int dz = -4; dz <= 4; dz++) {
				int m = Math.abs(dx) + Math.abs(dz);
				if (m == 4 || m == 2) set(b.cx() + dx, oy, b.cz() + dz, style.trim());
				else if (m == 0) set(b.cx(), oy, b.cz(), style.light());
			}
		// Poutres au plafond et corniche le long des murs.
		for (int x = b.x0() + 1; x <= b.x1() - 1; x++) {
			for (int z = b.z0() + 1; z <= b.z1() - 1; z++) {
				int dw = Math.min(Math.min(x - b.x0(), b.x1() - x), Math.min(z - b.z0(), b.z1() - z));
				if (Math.floorMod(x - b.cx(), 5) == 0 && dw > 0) set(x, oy + h, z, style.pillar());
				if (dw == 1) set(x, oy + h - 1, z, style.trim());
			}
		}
		// Appliques lumineuses dans les murs, entre les piliers.
		for (int x = b.x0() + 4; x <= b.x1() - 4; x += 4) {
			if (Math.abs(x - b.cx()) <= 2) continue;
			set(x, oy + 3, b.z0(), style.light());
			set(x, oy + 3, b.z1(), style.light());
		}
		for (int z = b.z0() + 4; z <= b.z1() - 4; z += 4) {
			if (Math.abs(z - b.cz()) <= 2) continue;
			set(b.x0(), oy + 3, z, style.light());
			set(b.x1(), oy + 3, z, style.light());
		}
		// Piliers engagés le long des murs (pas devant les portes), avec une lumière à mi-hauteur.
		for (int x = b.x0() + 2; x <= b.x1() - 2; x += 4) {
			if (Math.abs(x - b.cx()) <= 3) continue;
			for (int z : new int[]{b.z0() + 1, b.z1() - 1}) column(x, z, h, oy);
		}
		for (int z = b.z0() + 2; z <= b.z1() - 2; z += 4) {
			if (Math.abs(z - b.cz()) <= 3) continue;
			for (int x : new int[]{b.x0() + 1, b.x1() - 1}) column(x, z, h, oy);
		}
		// Suspensions au plafond.
		int hangs = (b.sx() * b.sz()) / 40;
		for (int k = 0; k < hangs; k++) {
			int x = b.x0() + 2 + r.nextInt(b.sx() - 4), z = b.z0() + 2 + r.nextInt(b.sz() - 4);
			int len = 1 + r.nextInt(Math.max(1, h / 3));
			BlockState hs = style.hanging();
			boolean lantern = hs.hasProperty(net.minecraft.world.level.block.LanternBlock.HANGING);
			for (int k2 = 0; k2 < len; k2++) {
				BlockState put = lantern ? (k2 == len - 1 ? hs : Blocks.IRON_CHAIN.defaultBlockState()) : hs;
				set(x, oy + h - k2, z, put);
			}
		}
		// Objets au sol sur le pourtour.
		int props = b.sx() + b.sz();
		for (int k = 0; k < props; k++) {
			int x = b.x0() + 2 + r.nextInt(b.sx() - 4), z = b.z0() + 2 + r.nextInt(b.sz() - 4);
			int dw = Math.min(Math.min(x - b.x0(), b.x1() - x), Math.min(z - b.z0(), b.z1() - z));
			if (dw > 3 || Math.abs(x - b.cx()) <= 3 || Math.abs(z - b.cz()) <= 3) continue;
			if ((x - b.x0() == 2 || b.x1() - x == 2) && (z - b.z0()) % 4 == 2) continue;
			BlockState[] ps = style.props();
			set(x, oy + 1, z, ps[r.nextInt(ps.length)]);
		}
		// Pièces de décor dans les coins.
		int off = boss ? 6 : 4;
		int[][] corners = {{b.x0() + off, b.z0() + off}, {b.x1() - off, b.z0() + off}, {b.x0() + off, b.z1() - off}, {b.x1() - off, b.z1() - off}};
		for (int[] c : corners) if (boss || r.nextInt(4) != 0) style.piece().place(this::set, c[0], oy + 1, c[1], r);
		if (hall) style.hall().place(this::set, b.cx(), oy + 1, b.cz(), r);
		if (boss) {
			// Arène : quatre grandes colonnes lumineuses.
			int q = b.sx() / 2 - 5;
			for (int[] c : new int[][]{{-q, -q}, {q, -q}, {-q, q}, {q, q}}) {
				for (int dx = 0; dx <= 1; dx++)
					for (int dz = 0; dz <= 1; dz++)
						for (int y = oy + 1; y <= oy + h; y++)
							set(b.cx() + c[0] + dx, y, b.cz() + c[1] + dz, (y - oy) % 4 == 0 ? style.light() : style.pillar());
			}
		}
	}

	private void column(int x, int z, int h, int oy) {
		for (int y = oy + 1; y <= oy + h; y++) set(x, y, z, y == oy + Math.max(3, h / 2) ? style.light() : style.pillar());
	}

	/** Couloir de 3 blocs de large et 4 de haut le long de sa ligne centrale. */
	private void buildCorridor(Layout.Corridor c, java.util.Random r) {
		int oy = origin.getY();
		java.util.Set<Long> in = new java.util.HashSet<>();
		for (int[] cell : c.cells())
			for (int dx = -1; dx <= 1; dx++)
				for (int dz = -1; dz <= 1; dz++) in.add(BlockPos.asLong(cell[0] + dx, 0, cell[1] + dz));
		int n = 0;
		for (int[] cell : c.cells()) {
			n++;
			for (int dx = -1; dx <= 1; dx++)
				for (int dz = -1; dz <= 1; dz++) {
					int x = cell[0] + dx, z = cell[1] + dz;
					set(x, oy, z, dx == 0 && dz == 0 ? style.trim() : floorAt(r));
					// Arches régulières le long du couloir.
					if (n % 4 == 0 && (dx != 0 || dz != 0) && !(dx == 0 && dz == 0)) set(x, oy + 4, z, style.trim());
					set(x, oy + 5, z, n % 5 == 0 && dx == 0 && dz == 0 ? style.light() : style.ceiling());
					for (int y = oy + 1; y <= oy + 4; y++) set(x, y, z, Blocks.AIR.defaultBlockState());
				}
		}
		for (long key : in) {
			int x = BlockPos.getX(key), z = BlockPos.getZ(key);
			for (int dx = -1; dx <= 1; dx++)
				for (int dz = -1; dz <= 1; dz++) {
					int qx = x + dx, qz = z + dz;
					if (in.contains(BlockPos.asLong(qx, 0, qz)) || insideRoom(qx, qz)) continue;
					set(qx, oy, qz, style.wall());
					set(qx, oy + 5, qz, style.wall());
					for (int y = oy + 1; y <= oy + 4; y++) set(qx, y, qz, y == oy + 1 ? style.wallAlt() : style.wall());
				}
		}
	}

	/** Vrai si (x, z) est dans une salle (murs compris). */
	private boolean insideRoom(int x, int z) {
		for (Layout.Box b : layout.rooms) if (x >= b.x0() && x <= b.x1() && z >= b.z0() && z <= b.z1()) return true;
		for (Layout.Trial t : layout.trials) {
			Layout.Box b = t.box();
			if (x >= b.x0() && x <= b.x1() && z >= b.z0() && z <= b.z1()) return true;
		}
		return false;
	}

	/** Grille du couloir qui part de la salle i (deux blocs après la porte). */
	private void gate(int i, boolean closed) {
		Layout.Corridor c = layout.corridors.get(i);
		int[] g = c.cells().get(Math.min(2, c.cells().size() - 1));
		int px = c.out().dz != 0 ? 1 : 0, pz = c.out().dx != 0 ? 1 : 0;
		for (int k = -1; k <= 1; k++)
			for (int y = origin.getY() + 1; y <= origin.getY() + 4; y++)
				set(g[0] + px * k, y, g[1] + pz * k, closed ? Blocks.IRON_BARS.defaultBlockState() : Blocks.AIR.defaultBlockState());
	}

	private BlockPos gatePos(int i) {
		Layout.Corridor c = layout.corridors.get(i);
		int[] g = c.cells().get(Math.min(2, c.cells().size() - 1));
		return new BlockPos(g[0], origin.getY() + 1, g[1]);
	}

	// ------------------------------------------------------------------ déroulement

	void enter(List<ServerPlayer> players) {
		ready = true;
		for (ServerPlayer p : players) {
			if (p.hasDisconnected() || !p.isAlive()) continue;
			party.add(p.getUUID());
			refs.put(p.getUUID(), p);
			returns.put(p.getUUID(), new Return(p.level(), p.getX(), p.getY(), p.getZ()));
			double[] e0 = entryPoint(0);
			tp(p, level, e0[0], e0[1], e0[2]);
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
			double[] at = freeSpot(i, r);
			m.setPos(at[0], at[1], at[2]);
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

	/** Case libre (pieds et tête dans l'air, sol dessous) dans la salle i. */
	double[] freeSpot(int i, RandomSource r) {
		Layout.Box b = box(i);
		int oy = origin.getY();
		for (int k = 0; k < 12; k++) {
			int x = b.x0() + 3 + r.nextInt(Math.max(1, b.sx() - 6)), z = b.z0() + 3 + r.nextInt(Math.max(1, b.sz() - 6));
			BlockPos p = new BlockPos(x, oy + 1, z);
			if (level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir() && !level.getBlockState(p.below()).isAir())
				return new double[]{x + 0.5, oy + 1, z + 0.5};
		}
		return new double[]{b.cx() + 0.5, oy + 1, b.cz() + 0.5};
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
		b.setPos(cx(def.rooms()) + 0.5, origin.getY() + 1, cz(def.rooms()) + 0.5);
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
			level.playSound(null, gatePos(room), SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1f, 0.8f);
		}
		if (waiting) {
			int next = room + 1;
			for (ServerPlayer p : ps) {
				if (box(next).inside(p.getX(), p.getZ(), 0.5)) {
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
		level.playSound(null, new BlockPos(cx(def.rooms()), origin.getY() + 1, cz(def.rooms())),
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
		double[] e0 = entryPoint(0);
		tp(p, level, e0[0], e0[1], e0[2]);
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
		trials.close();
		for (Mob m : alive) if (!m.isRemoved()) m.discard();
		for (net.minecraft.world.entity.Entity e : level.getEntitiesOfClass(Mob.class,
				new net.minecraft.world.phys.AABB(layout.minX - 4, origin.getY() - 14, layout.minZ - 4,
						layout.maxX + 4, origin.getY() + 20, layout.maxZ + 4), m -> m.entityTags().contains(Dungeons.MOB_TAG))) {
			e.discard();
		}
		for (UUID id : party) {
			ServerPlayer p = player(id);
			Return ret = returns.get(id);
			if (p != null && ret != null && contains(p)) tp(p, ret.level(), ret.x(), ret.y(), ret.z());
		}
	}
}
