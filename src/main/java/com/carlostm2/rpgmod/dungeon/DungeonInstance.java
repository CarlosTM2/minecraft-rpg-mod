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
import net.minecraft.core.Direction;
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
		this.extra = Decor.extra(def);
		this.trials = new Trials(this);
		this.event = ZoneEvent.of(this);
	}

	final Layout layout;
	final Decor.Style style;
	final Decor.Extra extra;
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
		if (organic() || solid(b, cornerRadius(room), (int) x, (int) z)) {
			x = b.cx() - (b.sx() - 2) / 3.0 + 0.5;
			z = b.cz() - (b.sz() - 2) / 3.0 + 0.5;
			y = origin.getY() + Math.min(b.h() - 2, 6);
		}
		double yaw = Math.toDegrees(Math.atan2(-(b.cx() + 0.5 - x), b.cz() + 0.5 - z));
		return new double[]{x, y, z, yaw, 28};
	}

	/** Point de vue du centre de la salle, vers le mur nord, en hauteur. */
	public double[] centerView(int room) {
		Layout.Box b = box(room);
		return new double[]{b.cx() + 0.5, origin.getY() + 4.5, b.cz() + (b.sz() - 2) / 3.0, 180, 22};
	}

	/** Point de vue face au k-ième secret : quatre blocs devant le mur fissuré, à hauteur d'yeux. */
	public double[] secretView(int k) {
		if (k >= secretSpots.size()) return null;
		int[] sp = secretSpots.get(k);
		int ox = sp[3], oz = sp[4];
		double x = sp[0] - ox * 6 + 0.5, z = sp[2] - oz * 6 + 0.5;
		double yaw = Math.toDegrees(Math.atan2(-ox, oz));
		return new double[]{x, sp[1] + 1.2, z, yaw, 12};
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

	/** Coffres secrets (une alcôve murée par salle) et ceux déjà trouvés. */
	final List<Long> secrets = new ArrayList<>();
	private final List<int[]> secretSpots = new ArrayList<>();
	private final java.util.Set<Long> secretsFound = new java.util.HashSet<>();

	void build() {
		secrets.clear();
		secretSpots.clear();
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

	/** Rayon d'arrondi des coins de la salle i (les salles ne sont pas des boîtes : coins coupés, arène presque ronde). */
	private int cornerRadius(int i) {
		if (i == layout.rooms.size() - 1) return 8;
		if (i == 0) return 3;
		return 2 + Math.floorMod(def.id().hashCode() + i * 7, 3);
	}

	/** Univers « naturels » : grottes aux parois irrégulières plutôt que salles bâties. */
	boolean organic() {
		return switch (def.id()) {
			case "mine_abandonnee", "caverne_de_cristal", "glacier_hurlant", "racines_de_l_ancien" -> true;
			default -> false;
		};
	}

	/** Distance normalisée au centre (super-ellipse) : 0 au centre, 1 sur le mur. */
	private static double shapeDist(Layout.Box b, int x, int z) {
		double hx = (b.sx() - 2) / 2.0, hz = (b.sz() - 2) / 2.0;
		double ax = Math.abs(x - b.cx()) / hx, az = Math.abs(z - b.cz()) / hz;
		return Math.pow(Math.pow(ax, 2.6) + Math.pow(az, 2.6), 1 / 2.6);
	}

	/**
	 * Vrai si la case (x, z) est pleine. Salles bâties : coins arrondis. Grottes : parois en super-ellipse déformées par un
	 * bruit doux (pas deux mètres de mur pareils), sauf dans l'axe des portes.
	 */
	private boolean solid(Layout.Box b, int rc, int x, int z) {
		if (x <= b.x0() || x >= b.x1() || z <= b.z0() || z >= b.z1()) return true;
		if (organic()) {
			// Dans l'axe des portes, le passage reste ouvert jusqu'au mur.
			if (Math.abs(x - b.cx()) <= 2 || Math.abs(z - b.cz()) <= 2) return false;
			double n = smooth(x, z) - 0.5;
			return shapeDist(b, x, z) + n * 0.32 > 0.98;
		}
		int hx = (b.sx() - 2) / 2, hz = (b.sz() - 2) / 2;
		int dx = Math.max(0, Math.abs(x - b.cx()) - (hx - rc)), dz = Math.max(0, Math.abs(z - b.cz()) - (hz - rc));
		return dx * dx + dz * dz > rc * rc;
	}

	/** Bruit lissé (interpolation d'une grille de 4 blocs) pour des parois qui ondulent au lieu de grésiller. */
	private static double smooth(int x, int z) {
		int gx = Math.floorDiv(x, 4), gz = Math.floorDiv(z, 4);
		double fx = (Math.floorMod(x, 4)) / 4.0, fz = (Math.floorMod(z, 4)) / 4.0;
		double a = noise(gx, 7, gz), b2 = noise(gx + 1, 7, gz), c = noise(gx, 7, gz + 1), d = noise(gx + 1, 7, gz + 1);
		fx = fx * fx * (3 - 2 * fx);
		fz = fz * fz * (3 - 2 * fz);
		return (a * (1 - fx) + b2 * fx) * (1 - fz) + (c * (1 - fx) + d * fx) * fz;
	}

	/** Hauteur de plafond au-dessus du niveau h (voûte en gradins, ou dôme irrégulier pour les grottes). */
	private int lift(Layout.Box b, int x, int z, int vault) {
		if (organic()) {
			double d = Math.min(1, shapeDist(b, x, z));
			return (int) Math.round(Math.max(0, (1 - d * d) * (vault + 1) + (smooth(x + 31, z - 17) - 0.5) * 2));
		}
		int dw = Math.min(Math.min(x - b.x0(), b.x1() - x), Math.min(z - b.z0(), b.z1() - z));
		return Math.min(vault, Math.max(0, (dw - 2) / 2));
	}

	/** Bruit déterministe 0..1 (pour les dégradés : jamais de bandes régulières). */
	private static double noise(int x, int y, int z) {
		long h = x * 3129871L ^ z * 116129781L ^ y * 1431655765L;
		h = h * h * 42317861L + h * 11L;
		return ((h >> 16) & 0xFFFF) / 65535.0;
	}

	/** Bloc de mur dégradé : plus sombre et plus usé en bas et dans les angles, plus propre en haut. */
	private BlockState wallAt(int x, int y, int z, int h, boolean corner) {
		BlockState[] pal = extra.palette();
		double t = (y - origin.getY() - 1) / (double) Math.max(1, h - 1);
		double v = (1 - t) * (pal.length - 1) * 0.75 + (noise(x, y, z) - 0.5) * 2.2 + (corner ? 1 : 0);
		return pal[Math.max(0, Math.min(pal.length - 1, (int) Math.round(v)))];
	}

	private BlockState stair(Direction facing, boolean top) {
		BlockState st = extra.stairs().defaultBlockState();
		if (st.hasProperty(net.minecraft.world.level.block.StairBlock.FACING)) st = st.setValue(net.minecraft.world.level.block.StairBlock.FACING, facing);
		if (top && st.hasProperty(net.minecraft.world.level.block.StairBlock.HALF))
			st = st.setValue(net.minecraft.world.level.block.StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP);
		return st;
	}

	/** Direction du mur le plus proche (vers l'extérieur de la salle). */
	private static Direction wallSide(Layout.Box b, int x, int z) {
		int w = x - b.x0(), e = b.x1() - x, n = z - b.z0(), so = b.z1() - z;
		int m = Math.min(Math.min(w, e), Math.min(n, so));
		if (m == w) return Direction.WEST;
		if (m == e) return Direction.EAST;
		if (m == n) return Direction.NORTH;
		return Direction.SOUTH;
	}

	/**
	 * Une salle « vivante » : coins arrondis, murs en dégradé usé, corniche sur consoles, piliers avec base et chapiteau,
	 * voûte en gradins au plafond, poutres dans le sens de la plus petite portée, mosaïque, objets et petites scènes.
	 */
	private void buildRoom(int i, java.util.Random r) {
		Layout.Box b = layout.rooms.get(i);
		boolean boss = i == layout.rooms.size() - 1, hall = i == 0;
		int oy = origin.getY(), h = b.h(), rc = cornerRadius(i);
		int vault = h >= 9 ? 3 : 2;
		int top = oy + h + vault + (organic() ? 2 : 0);
		for (int x = b.x0(); x <= b.x1(); x++) {
			for (int z = b.z0(); z <= b.z1(); z++) {
				boolean edge = x == b.x0() || x == b.x1() || z == b.z0() || z == b.z1();
				boolean full = edge || solid(b, rc, x, z);
				int dw = Math.min(Math.min(x - b.x0(), b.x1() - x), Math.min(z - b.z0(), b.z1() - z));
				set(x, oy - 1, z, style.wall());
				if (full) {
					// Masse murale (pleine dans les coins arrondis) jusqu'au sommet de la voûte.
					set(x, oy, z, style.wall());
					boolean corner = !edge;
					for (int y = oy + 1; y <= top + 1; y++) set(x, y, z, wallAt(x, y, z, h, corner));
					continue;
				}
				// Usure du sol près des murs.
				set(x, oy, z, dw == 1 && noise(x, oy, z) < 0.35 ? extra.palette()[extra.palette().length - 1]
						: (boss && dw == 3) || dw == 1 ? style.trim() : floorAt(r));
				// Voûte en gradins (ou dôme de grotte) : plus haute vers le centre.
				int lift = lift(b, x, z, vault);
				int ceil = oy + h + 1 + lift;
				// Grottes : sol bosselé contre les parois.
				if (organic() && shapeDist(b, x, z) > 0.8 && noise(x, oy + 2, z) < 0.4) set(x, oy + 1, z, wallAt(x, oy + 1, z, h, true));
				for (int y = oy + 1; y < ceil; y++) set(x, y, z, Blocks.AIR.defaultBlockState());
				boolean lamp = Math.floorMod(x - b.cx(), 4) == 2 && Math.floorMod(z - b.cz(), 4) == 2 && lift >= vault - (organic() ? 1 : 0);
				set(x, ceil, z, lamp ? style.light() : style.ceiling());
				for (int y = ceil + 1; y <= top + 1; y++) set(x, y, z, style.ceiling());
			}
		}
		// Bords des gradins de la voûte : escaliers à l'envers (moulure). Grottes : stalactites.
		if (organic()) {
			for (int k = 0; k < (b.sx() * b.sz()) / 25; k++) {
				int x = b.x0() + 2 + r.nextInt(b.sx() - 4), z = b.z0() + 2 + r.nextInt(b.sz() - 4);
				if (solid(b, rc, x, z)) continue;
				int ceilY = oy + h + 1 + lift(b, x, z, vault);
				int len = 1 + r.nextInt(3);
				for (int k2 = 0; k2 < len; k2++) set(x, ceilY - 1 - k2, z, k2 == len - 1 ? style.hanging() : wallAt(x, ceilY - 1 - k2, z, h, true));
			}
		}
		for (int x = b.x0() + 1; x < b.x1() && !organic(); x++) {
			for (int z = b.z0() + 1; z < b.z1(); z++) {
				if (solid(b, rc, x, z)) continue;
				int dw = Math.min(Math.min(x - b.x0(), b.x1() - x), Math.min(z - b.z0(), b.z1() - z));
				int lift = Math.min(vault, Math.max(0, (dw - 2) / 2));
				if (lift == 0 || (dw - 2) % 2 != 0) continue;
				// Première case d'un nouveau gradin : on habille la marche du gradin d'en dessous.
				set(x, oy + h + lift, z, stair(wallSide(b, x, z).getOpposite(), true));
			}
		}
		// Corniche sur consoles le long des murs, à deux blocs sous le plafond.
		for (int x = b.x0() + 1; x < b.x1() && !organic(); x++) {
			for (int z = b.z0() + 1; z < b.z1(); z++) {
				if (solid(b, rc, x, z)) continue;
				boolean nextToWall = solid(b, rc, x + 1, z) || solid(b, rc, x - 1, z) || solid(b, rc, x, z + 1) || solid(b, rc, x, z - 1)
						|| x == b.x0() + 1 || x == b.x1() - 1 || z == b.z0() + 1 || z == b.z1() - 1;
				if (!nextToWall) continue;
				Direction side = wallSide(b, x, z);
				set(x, oy + h, z, style.trim());
				if (Math.floorMod(x + z, 3) == 0) set(x, oy + h - 1, z, stair(side.getOpposite(), true));
			}
		}
		// Poutres dans le sens de la plus petite portée (plus crédible), tous les 5 blocs.
		boolean alongZ = b.sz() <= b.sx();
		int span = alongZ ? b.sx() : b.sz();
		boolean beams = !organic() || def.id().equals("mine_abandonnee");
		for (int k = -span / 2 + 3; k <= span / 2 - 3 && beams; k++) {
			if (Math.floorMod(k, 5) != 0) continue;
			int len = alongZ ? b.sz() : b.sx();
			for (int t = 1; t < len - 1; t++) {
				int x = alongZ ? b.cx() + k : (alongZ ? 0 : b.x0() + t), z = alongZ ? b.z0() + t : b.cz() + k;
				if (solid(b, rc, x, z)) continue;
				set(x, oy + h + 1, z, style.pillar());
				// Mine : étais de bois sous les poutres, contre les parois.
				if (organic() && (solid(b, rc, x + (alongZ ? 0 : 1), z + (alongZ ? 1 : 0)) || solid(b, rc, x - (alongZ ? 0 : 1), z - (alongZ ? 1 : 0))))
					for (int y = oy + 1; y <= oy + h; y++) set(x, y, z, style.pillar());
			}
		}
		// Mosaïque au centre : losange de frise et rosace (au sol, ne gêne pas les combats).
		for (int dx = -4; dx <= 4; dx++)
			for (int dz = -4; dz <= 4; dz++) {
				int m = Math.abs(dx) + Math.abs(dz);
				if (m == 4 || m == 2) set(b.cx() + dx, oy, b.cz() + dz, style.trim());
				else if (m == 0) set(b.cx(), oy, b.cz(), style.light());
			}
		// Piliers engagés le long des murs droits (pas devant les portes) : base, fût avec lumière, chapiteau.
		for (int x = b.x0() + 2; x <= b.x1() - 2 && !organic(); x += 4) {
			if (Math.abs(x - b.cx()) <= 3) continue;
			for (int z : new int[]{b.z0() + 1, b.z1() - 1}) if (!solid(b, rc, x, z)) column(b, x, z, h, oy);
		}
		for (int z = b.z0() + 2; z <= b.z1() - 2 && !organic(); z += 4) {
			if (Math.abs(z - b.cz()) <= 3) continue;
			for (int x : new int[]{b.x0() + 1, b.x1() - 1}) if (!solid(b, rc, x, z)) column(b, x, z, h, oy);
		}
		// Grottes : taches lumineuses incrustées dans les parois (lichen, cristaux, givre…).
		if (organic()) {
			for (int x = b.x0() + 1; x < b.x1(); x++)
				for (int z = b.z0() + 1; z < b.z1(); z++) {
					if (!solid(b, rc, x, z) || noise(x, oy + 9, z) > 0.07) continue;
					boolean face = !solid(b, rc, x + 1, z) || !solid(b, rc, x - 1, z) || !solid(b, rc, x, z + 1) || !solid(b, rc, x, z - 1);
					if (face) set(x, oy + 2 + (int) (noise(x, 3, z) * (h - 3)), z, style.light());
				}
		}
		// Appliques lumineuses dans les murs, entre les piliers.
		for (int x = b.x0() + 4; x <= b.x1() - 4 && !organic(); x += 4) {
			if (Math.abs(x - b.cx()) <= 2) continue;
			if (!solid(b, rc, x, b.z0() + 1)) set(x, oy + 3, b.z0(), style.light());
			if (!solid(b, rc, x, b.z1() - 1)) set(x, oy + 3, b.z1(), style.light());
		}
		for (int z = b.z0() + 4; z <= b.z1() - 4 && !organic(); z += 4) {
			if (Math.abs(z - b.cz()) <= 2) continue;
			if (!solid(b, rc, b.x0() + 1, z)) set(b.x0(), oy + 3, z, style.light());
			if (!solid(b, rc, b.x1() - 1, z)) set(b.x1(), oy + 3, z, style.light());
		}
		// Suspensions au plafond (lanternes au bout de leur chaîne, racines, toiles…).
		int hangs = (b.sx() * b.sz()) / 40;
		for (int k = 0; k < hangs; k++) {
			int x = b.x0() + 3 + r.nextInt(b.sx() - 6), z = b.z0() + 3 + r.nextInt(b.sz() - 6);
			if (solid(b, rc, x, z)) continue;
			int dwh = Math.min(Math.min(x - b.x0(), b.x1() - x), Math.min(z - b.z0(), b.z1() - z));
			int ceilY = oy + h + 1 + lift(b, x, z, vault);
			int len = 1 + r.nextInt(Math.max(1, h / 3)) + (ceilY - oy - h - 1);
			BlockState hs = style.hanging();
			boolean lantern = hs.hasProperty(net.minecraft.world.level.block.LanternBlock.HANGING);
			for (int k2 = 0; k2 < len; k2++) {
				BlockState put = lantern ? (k2 == len - 1 ? hs : Blocks.IRON_CHAIN.defaultBlockState()) : hs;
				set(x, ceilY - 1 - k2, z, put);
			}
		}
		// Objets au sol sur le pourtour (jamais dans les allées qui mènent aux portes).
		int props = b.sx() + b.sz();
		for (int k = 0; k < props; k++) {
			int x = b.x0() + 2 + r.nextInt(b.sx() - 4), z = b.z0() + 2 + r.nextInt(b.sz() - 4);
			int dw = Math.min(Math.min(x - b.x0(), b.x1() - x), Math.min(z - b.z0(), b.z1() - z));
			if (dw > 3 || Math.abs(x - b.cx()) <= 3 || Math.abs(z - b.cz()) <= 3 || solid(b, rc, x, z)) continue;
			if ((x - b.x0() == 2 || b.x1() - x == 2) && (z - b.z0()) % 4 == 2) continue;
			BlockState[] ps = style.props();
			set(x, oy + 1, z, ps[r.nextInt(ps.length)]);
		}
		// Pièces de décor près des coins, et une petite scène qui raconte quelque chose.
		int off = boss ? 7 : 4 + rc / 2;
		int[][] corners = {{b.x0() + off, b.z0() + off}, {b.x1() - off, b.z0() + off}, {b.x0() + off, b.z1() - off}, {b.x1() - off, b.z1() - off}};
		if (organic()) {
			int ox = (b.sx() - 2) / 4, oz2 = (b.sz() - 2) / 4;
			corners = new int[][]{{b.cx() - ox - 1, b.cz() - oz2 - 1}, {b.cx() + ox + 1, b.cz() - oz2 - 1}, {b.cx() - ox - 1, b.cz() + oz2 + 1}, {b.cx() + ox + 1, b.cz() + oz2 + 1}};
		}
		int story = r.nextInt(4);
		for (int k = 0; k < 4; k++) {
			int[] c = corners[k];
			if (solid(b, rc, c[0], c[1])) continue;
			if (k == story && !boss) extra.story().place(this::set, c[0], oy + 1, c[1], r);
			else if (boss || r.nextInt(4) != 0) style.piece().place(this::set, c[0], oy + 1, c[1], r);
		}
		if (hall) style.hall().place(this::set, b.cx(), oy + 1, b.cz(), r);
		if (!boss && i >= 1) {
			// Salle à rôle (bibliothèque, ossuaire, armurerie, rituel, salle du sang) et son secret.
			final int frc = rc;
			RoomRoles.Solid sol = (x, z) -> solid(b, frc, x, z);
			RoomRoles.decorate(RoomRoles.role(def.id(), i, def.rooms()), this::set, b, oy, h, sol, r);
			int[] sp = RoomRoles.secret(this::set, b, oy, sol, style.wall(), style.wallAlt(), r, layout.rooms);
			if (sp != null) {
				secrets.add(BlockPos.asLong(sp[0], sp[1], sp[2]));
				secretSpots.add(sp);
			}
		}
		if (boss) {
			// Arène : quatre grandes colonnes lumineuses avec base et chapiteau en escaliers.
			int q = b.sx() / 2 - 8;
			for (int[] c : new int[][]{{-q, -q}, {q, -q}, {-q, q}, {q, q}}) {
				int x0 = b.cx() + c[0], z0 = b.cz() + c[1];
				for (int dx = 0; dx <= 1; dx++)
					for (int dz = 0; dz <= 1; dz++)
						for (int y = oy + 1; y <= oy + h + 1; y++)
							set(x0 + dx, y, z0 + dz, (y - oy) % 4 == 0 ? style.light() : style.pillar());
				for (Direction d : Direction.Plane.HORIZONTAL) {
					for (int k = 0; k <= 1; k++) {
						int bx = x0 + (d.getStepX() > 0 ? 2 : d.getStepX() < 0 ? -1 : k), bz = z0 + (d.getStepZ() > 0 ? 2 : d.getStepZ() < 0 ? -1 : k);
						set(bx, oy + 1, bz, stair(d.getOpposite(), false));
						set(bx, oy + h, bz, stair(d.getOpposite(), true));
					}
				}
			}
		}
	}

	/** Pilier engagé : base en escalier, fût avec une lumière, chapiteau en console. */
	private void column(Layout.Box b, int x, int z, int h, int oy) {
		for (int y = oy + 1; y <= oy + h; y++) set(x, y, z, y == oy + Math.max(3, h / 2) ? style.light() : style.pillar());
		Direction in = wallSide(b, x, z).getOpposite();
		int ix = x + in.getStepX(), iz = z + in.getStepZ();
		set(ix, oy + 1, iz, stair(in.getOpposite(), false));
		set(ix, oy + h - 1, iz, stair(in.getOpposite(), true));
	}

	/** Couloir de 3 blocs de large et 4 de haut le long de sa ligne centrale. */
	private void buildCorridor(Layout.Corridor c, java.util.Random r) {
		int oy = origin.getY();
		java.util.Set<Long> in = new java.util.HashSet<>();
		for (int[] cell : c.cells())
			for (int dx = -1; dx <= 1; dx++)
				for (int dz = -1; dz <= 1; dz++) in.add(BlockPos.asLong(cell[0] + dx, 0, cell[1] + dz));
		int n = 0;
		List<int[]> cells = c.cells();
		for (int ci = 0; ci < cells.size(); ci++) {
			int[] cell = cells.get(ci);
			n++;
			int[] nb = cells.get(ci + 1 < cells.size() ? ci + 1 : Math.max(0, ci - 1));
			int ddx = Integer.signum(nb[0] - cell[0]), ddz = Integer.signum(nb[1] - cell[1]);
			for (int dx = -1; dx <= 1; dx++)
				for (int dz = -1; dz <= 1; dz++) {
					int x = cell[0] + dx, z = cell[1] + dz;
					set(x, oy, z, dx == 0 && dz == 0 ? style.trim() : floorAt(r));
					// Arches régulières : escaliers à l'envers dans les angles du plafond (arc en plein cintre).
					int lat = ddx != 0 ? dz : dx;
					boolean across = ddx != 0 ? dx == 0 : dz == 0;
					if (n % 4 == 0 && across && lat != 0) {
						Direction toWall = ddx != 0 ? (lat > 0 ? Direction.SOUTH : Direction.NORTH) : (lat > 0 ? Direction.EAST : Direction.WEST);
						set(x, oy + 4, z, stair(toWall, true));
					}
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

	/** Clé rendue si personne n'entre (chantier expiré, joueurs déconnectés). */
	net.minecraft.world.item.ItemStack refundKey;
	java.util.UUID initiator;
	volatile boolean expired;
	List<ServerPlayer> pendingGroup;

	void refundIfUnused(net.minecraft.server.MinecraftServer server) {
		if (refundKey == null || !party.isEmpty() || initiator == null) return;
		ServerPlayer p = server.getPlayerList().getPlayer(initiator);
		if (p == null) return;
		if (p.isCreative()) return;
		if (!p.getInventory().add(refundKey)) p.spawnAtLocation(p.level(), refundKey);
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Le départ a échoué : ta clé t'est rendue.").withStyle(ChatFormatting.YELLOW));
		refundKey = null;
	}

	void enter(List<ServerPlayer> players) {
		if (expired) return;
		ready = true;
		for (ServerPlayer p : players) {
			if (p.hasDisconnected() || !p.isAlive()) continue;
			party.add(p.getUUID());
			refs.put(p.getUUID(), p);
			returns.put(p.getUUID(), new Return(p.level(), p.getX(), p.getY(), p.getZ()));
			double[] e0 = entryPoint(0);
			tp(p, level, e0[0], e0[1], e0[2]);
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("⚔ " + def.name() + " — niveau " + def.level()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal(def.lore()).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
			com.carlostm2.rpgmod.rpg.Element dom = Dungeons.dominant(def.id());
			if (dom != null) {
				com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("◆ Élément dominant : " + dom.displayName + " — les créatures résistent au " + dom.displayName
						+ " (+40 %) mais craignent l'élément " + dom.counter().displayName + " (-30 %), et frappent en " + dom.displayName + ".")
						.withStyle(st -> st.withColor(dom.color)));
				int myRes = com.carlostm2.rpgmod.rpg.ElementStats.resist(p, dom);
				com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("  Ta résistance au " + dom.displayName + " : " + myRes + " %"
						+ (myRes < 10 ? " — prévois de l'équipement adapté !" : "")).withStyle(myRes < 10 ? ChatFormatting.RED : ChatFormatting.GREEN));
			}
			com.carlostm2.rpgmod.net.Ui.say(p, leaveButton());
		}
		// Les coffres secrets se remplissent maintenant que les blocs sont posés.
		for (long key : secrets) com.carlostm2.rpgmod.world.Ruins.fill(level, BlockPos.of(key), def.level() + 5, level.getRandom());
		if (!secrets.isEmpty())
			for (ServerPlayer p : players)
				com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✦ " + secrets.size() + " secrets sont cachés dans ces salles. Une bougie seule au pied d'un mur fissuré…")
						.withStyle(ChatFormatting.LIGHT_PURPLE));
		spawnRoom(0);
	}

	/** Un joueur ouvre un coffre : si c'est un secret pas encore trouvé, on l'annonce au groupe. */
	boolean secretOpened(ServerPlayer opener, BlockPos pos) {
		long key = pos.asLong();
		if (!secrets.contains(key) || !secretsFound.add(key)) return false;
		for (ServerPlayer p : players()) {
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✦ " + opener.getName().getString() + " a trouvé un secret ! (" + secretsFound.size() + "/" + secrets.size() + ")")
					.withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
			level.playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP, net.minecraft.sounds.SoundSource.PLAYERS, 0.6f, 1.6f);
		}
		return true;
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
			p.sendOverlayMessage(Component.literal((i >= 1 ? RoomRoles.role(def.id(), i, def.rooms()).title + " — " : "") + "Salle " + (i + 1) + " / " + def.rooms() + " — " + alive.size() + " ennemis").withStyle(ChatFormatting.RED));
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
		// Donjon élémentaire : chaque créature porte l'aura de l'élément dominant.
		com.carlostm2.rpgmod.rpg.Element dom = Dungeons.dominant(def.id());
		if (dom != null) com.carlostm2.rpgmod.rpg.RpgAttachments.setAura(m, dom);
		MobLevels.apply(m, lvl);
		// Groupe : plus de PV par joueur en plus (les salles ont déjà plus de monstres ; le boss tient la distance).
		int n = Math.max(1, players().size());
		if (n > 1) {
			var hp = m.getAttribute(Attributes.MAX_HEALTH);
			double per = m instanceof Bosses.Boss || def.boss() != null && m.getType() == def.boss().get() ? 0.75 : 0.35;
			if (hp != null) hp.addOrReplacePermanentModifier(new AttributeModifier(com.carlostm2.rpgmod.RpgMod.id("groupe_pv"), per * (n - 1),
					AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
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
			// ≈ 1 min seul, ≈ 1 min à 4 avec le bonus de groupe (voir « Équilibrage » dans la bible).
			add(b, Attributes.MAX_HEALTH, 23, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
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
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("☠ " + def.bossName() + " se dresse devant vous !").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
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
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✔ " + def.name() + " terminé ! Retour dans 10 secondes.").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
			Progression.addXp(p, 2 * Progression.xpToNext(Math.min(Progression.MAX_LEVEL - 1, def.level())));
			Economy.give(p, def.level() * def.level() * 4 + 100);
			int lvl = Math.min(com.carlostm2.rpgmod.rpg.Progression.MAX_LEVEL, def.level() + 2);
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
			// Trophée unique du donjon (1 chance sur 5).
			var trophy = com.carlostm2.rpgmod.item.FreeGear.byId("trophee_donjon_" + def.id());
			if (trophy != null && r.nextFloat() < 0.2f) chest.add(com.carlostm2.rpgmod.item.FreeGear.unique(trophy));
			if (r.nextFloat() < 0.125f) {
				ItemStack uw = com.carlostm2.rpgmod.item.UniqueWeapons.random(lvl, r);
				if (!uw.isEmpty()) chest.add(uw);
			}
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
				com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("📜 Nouveau plan : Lanterne de mineur !").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
				com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("À fabriquer chez le Forgeron (près d'une enclume, niveau 1) : 1 lingot de fer, 1 torche, 2 charbons → 2 lanternes. "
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
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Tu reviens à l'entrée du donjon.").withStyle(ChatFormatting.GRAY));
		com.carlostm2.rpgmod.net.Ui.say(p, leaveButton());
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
