package com.carlostm2.rpgmod.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Bâtiments de village tous différents, générés à partir d'une graine : gabarit (largeur, profondeur, 1 à 3 étages),
 * palette de matériaux, motif des pans de bois, forme du toit (deux pans parallèles ou perpendiculaires à la rue, croupe,
 * toit croisé avec pignon sur rue, pente raide), encorbellement, fenêtres (volets, pots de fleurs, appuis), porche,
 * cheminée, lucarnes, jardin à l'arrière, cave. Plus des bâtiments à rôle : échoppe, boulangerie, taverne, forge,
 * écurie, chapelle, et le mobilier de rue (étals de marché, puits, lampadaires, caisses).
 * <p>
 * Tout est décrit dans un repère local : façade en z = 0 tournée vers le nord (la rue est en z négatif), x de -hw à hw,
 * z de 0 à d-1 vers l'arrière. Le repère est ensuite tourné pour que la façade donne sur sa rue.
 */
public final class Village {
	private Village() {
	}

	public enum Type { CHAUMIERE, MAISON, HAUTE, ECHOPPE, BOULANGERIE, TAVERNE, FORGE, ECURIE, CHAPELLE }

	/** Palette : soubassement (dégradé), remplissage, poteaux, écharpes, toit, plancher, bois des meubles et menuiseries. */
	public record Style(Block[] base, Block wall, Block post, Block brace, Block roof, Block roofSlab, Block roofBlock, Block floor,
						Interiors.Wood wood, Block door, Block shutter, Block fence, Block woodStairs, boolean framed) {
	}

	static final Style[] STYLES = {
			// colombages de sapin, enduit blanc, toit de chêne noir
			new Style(new Block[]{Blocks.MOSSY_COBBLESTONE, Blocks.COBBLESTONE, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS}, Blocks.CALCITE,
					Blocks.STRIPPED_SPRUCE_LOG, Blocks.STRIPPED_SPRUCE_WOOD, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB, Blocks.DARK_OAK_PLANKS,
					Blocks.SPRUCE_PLANKS, Interiors.Wood.SPRUCE, Blocks.SPRUCE_DOOR, Blocks.SPRUCE_TRAPDOOR, Blocks.SPRUCE_FENCE, Blocks.SPRUCE_STAIRS, true),
			// brique et chêne, tuiles rouges
			new Style(new Block[]{Blocks.MUD_BRICKS, Blocks.BRICKS, Blocks.BRICKS, Blocks.BRICKS}, Blocks.CALCITE,
					Blocks.STRIPPED_OAK_LOG, Blocks.STRIPPED_OAK_WOOD, Blocks.BRICK_STAIRS, Blocks.BRICK_SLAB, Blocks.BRICKS,
					Blocks.OAK_PLANKS, Interiors.Wood.OAK, Blocks.OAK_DOOR, Blocks.OAK_TRAPDOOR, Blocks.OAK_FENCE, Blocks.OAK_STAIRS, true),
			// pierre et ardoise, sans pans de bois
			new Style(new Block[]{Blocks.MOSSY_STONE_BRICKS, Blocks.COBBLESTONE, Blocks.STONE_BRICKS, Blocks.ANDESITE}, Blocks.STONE_BRICKS,
					Blocks.STRIPPED_DARK_OAK_LOG, Blocks.STRIPPED_DARK_OAK_WOOD, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILE_SLAB, Blocks.DEEPSLATE_TILES,
					Blocks.DARK_OAK_PLANKS, Interiors.Wood.DARK, Blocks.DARK_OAK_DOOR, Blocks.DARK_OAK_TRAPDOOR, Blocks.DARK_OAK_FENCE, Blocks.DARK_OAK_STAIRS, false),
			// torchis brun, chaume de sapin
			new Style(new Block[]{Blocks.COBBLESTONE, Blocks.MUD_BRICKS, Blocks.PACKED_MUD, Blocks.MUD_BRICKS}, Blocks.PACKED_MUD,
					Blocks.STRIPPED_DARK_OAK_LOG, Blocks.STRIPPED_DARK_OAK_WOOD, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_SLAB, Blocks.SPRUCE_PLANKS,
					Blocks.SPRUCE_PLANKS, Interiors.Wood.SPRUCE, Blocks.SPRUCE_DOOR, Blocks.SPRUCE_TRAPDOOR, Blocks.SPRUCE_FENCE, Blocks.SPRUCE_STAIRS, true),
			// tuf et palétuvier rouge
			new Style(new Block[]{Blocks.TUFF, Blocks.TUFF_BRICKS, Blocks.TUFF_BRICKS, Blocks.COBBLESTONE}, Blocks.CALCITE,
					Blocks.STRIPPED_MANGROVE_LOG, Blocks.STRIPPED_MANGROVE_WOOD, Blocks.MANGROVE_STAIRS, Blocks.MANGROVE_SLAB, Blocks.MANGROVE_PLANKS,
					Blocks.OAK_PLANKS, Interiors.Wood.OAK, Blocks.MANGROVE_DOOR, Blocks.MANGROVE_TRAPDOOR, Blocks.MANGROVE_FENCE, Blocks.MANGROVE_STAIRS, true),
			// bardage de bouleau clair, ardoise
			new Style(new Block[]{Blocks.STONE_BRICKS, Blocks.POLISHED_ANDESITE, Blocks.COBBLESTONE, Blocks.STONE_BRICKS}, Blocks.BIRCH_PLANKS,
					Blocks.STRIPPED_SPRUCE_LOG, Blocks.STRIPPED_SPRUCE_WOOD, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILE_SLAB, Blocks.DEEPSLATE_TILES,
					Blocks.BIRCH_PLANKS, Interiors.Wood.SPRUCE, Blocks.BIRCH_DOOR, Blocks.BIRCH_TRAPDOOR, Blocks.BIRCH_FENCE, Blocks.SPRUCE_STAIRS, true),
	};

	/** Couleurs des auvents rayés (deux demi-dalles alternées). */
	static final Block[][] AWNINGS = {
			{Blocks.CHERRY_SLAB, Blocks.BIRCH_SLAB}, {Blocks.CRIMSON_SLAB, Blocks.OAK_SLAB}, {Blocks.WARPED_SLAB, Blocks.BIRCH_SLAB},
			{Blocks.MANGROVE_SLAB, Blocks.BAMBOO_SLAB}, {Blocks.DARK_OAK_SLAB, Blocks.CHERRY_SLAB}};

	static final int RX = 0, RZ = 1, HIP = 2, CROSS = 3;

	public record Spec(Type type, int hw, int d, int floors, boolean jetty, int roof, boolean steep, Style style, long seed) {
	}

	/** Gabarit d'un bâtiment, entièrement déterminé par son type et sa graine. */
	public static Spec spec(Type t, long seed) {
		return spec(t, seed, -1);
	}

	/**
	 * Gabarit avec une palette dominante de quartier ({@code district} ≥ 0) : 7 bâtiments sur 10 la prennent, les autres
	 * piochent ailleurs. Comme dans les villes des grands serveurs, chaque quartier a son identité sans être uniforme.
	 */
	public static Spec spec(Type t, long seed, int district) {
		Random r = new Random(seed * 0x9E3779B97F4A7C15L + t.ordinal());
		Style st = STYLES[r.nextInt(STYLES.length)];
		if (district >= 0 && r.nextInt(10) < 7) st = STYLES[district % STYLES.length];
		Spec s = switch (t) {
			case CHAUMIERE -> new Spec(t, 3, 7, 1, false, r.nextInt(3), r.nextBoolean(), st, seed);
			case MAISON -> new Spec(t, 3 + r.nextInt(3), 7 + 2 * r.nextInt(2), 2, r.nextBoolean(), r.nextInt(4), false, st, seed);
			case HAUTE -> new Spec(t, 3, 9, 3, true, RZ, r.nextBoolean(), st, seed);
			case ECHOPPE -> new Spec(t, 3 + r.nextInt(2), 7, 2, r.nextBoolean(), r.nextInt(2), false, st, seed);
			case BOULANGERIE -> new Spec(t, 4, 7, 2, false, RX, false, STYLES[r.nextBoolean() ? 1 : 3], seed);
			case TAVERNE -> new Spec(t, 6, 11, 2, true, CROSS, false, STYLES[r.nextBoolean() ? 0 : 4], seed);
			case FORGE -> new Spec(t, 4, 7, 1, false, RX, false, STYLES[2], seed);
			case ECURIE -> new Spec(t, 6, 7, 1, false, RX, false, STYLES[r.nextBoolean() ? 3 : 0], seed);
			case CHAPELLE -> new Spec(t, 4, 15, 1, false, RZ, true, STYLES[2], seed);
		};
		if (s.roof == CROSS && s.hw < 4) s = new Spec(s.type, s.hw, s.d, s.floors, s.jetty, RZ, s.steep, s.style, s.seed);
		return s;
	}

	/** Emprise locale réservée (x0, z0, x1, z1), marges comprises : parvis devant, jardin derrière, annexes. */
	public static int[] bounds(Spec s) {
		int x0 = -s.hw - 2, x1 = s.hw + 2, z0 = -3, z1 = s.d + 2;
		if (s.type == Type.FORGE) x1 = s.hw + 7;
		if (s.type == Type.CHAPELLE) z0 = -7;
		if (s.type == Type.TAVERNE) z0 = -6;
		return new int[]{x0, z0, x1, z1};
	}

	static Rotation rot(Direction face) {
		return switch (face) {
			case EAST -> Rotation.CLOCKWISE_90;
			case SOUTH -> Rotation.CLOCKWISE_180;
			case WEST -> Rotation.COUNTERCLOCKWISE_90;
			default -> Rotation.NONE;
		};
	}

	/** Rectangle monde (x0, z0, x1, z1) occupé par un bâtiment dont le milieu de façade est en (px, pz). */
	public static int[] worldRect(Spec s, int px, int pz, Direction face) {
		Frame f = new Frame(null, px, 0, pz, rot(face));
		int[] b = bounds(s);
		return f.box(b[0], b[1], b[2], b[3]);
	}

	// ------------------------------------------------------------------ repère tourné

	static final class Frame {
		final ServerLevel l;
		final int ox, oy, oz;
		final Rotation rot;

		Frame(ServerLevel l, int ox, int oy, int oz, Rotation rot) {
			this.l = l;
			this.ox = ox;
			this.oy = oy;
			this.oz = oz;
			this.rot = rot;
		}

		int wx(int x, int z) {
			return ox + switch (rot) {
				case NONE -> x;
				case CLOCKWISE_90 -> -z;
				case CLOCKWISE_180 -> -x;
				case COUNTERCLOCKWISE_90 -> z;
			};
		}

		int wz(int x, int z) {
			return oz + switch (rot) {
				case NONE -> z;
				case CLOCKWISE_90 -> x;
				case CLOCKWISE_180 -> -z;
				case COUNTERCLOCKWISE_90 -> -x;
			};
		}

		BlockPos pos(int x, int y, int z) {
			return new BlockPos(wx(x, z), oy + y, wz(x, z));
		}

		void set(int x, int y, int z, BlockState s) {
			l.setBlock(pos(x, y, z), s.rotate(rot), 2);
		}

		void set(int x, int y, int z, Block b) {
			set(x, y, z, b.defaultBlockState());
		}

		BlockState get(int x, int y, int z) {
			return l.getBlockState(pos(x, y, z));
		}

		/** Boîte monde triée (x0, z0, x1, z1) d'une boîte locale. */
		int[] box(int x0, int z0, int x1, int z1) {
			int a = wx(x0, z0), b = wz(x0, z0), c = wx(x1, z1), d = wz(x1, z1);
			return new int[]{Math.min(a, c), Math.min(b, d), Math.max(a, c), Math.max(b, d)};
		}
	}

	// ------------------------------------------------------------------ petits outils

	static BlockState stair(Block b, Direction facing, boolean top) {
		return b.defaultBlockState().setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, top ? Half.TOP : Half.BOTTOM);
	}

	static BlockState slab(Block b, boolean top) {
		return b.defaultBlockState().setValue(SlabBlock.TYPE, top ? SlabType.TOP : SlabType.BOTTOM);
	}

	static BlockState log(Block b, Direction.Axis a) {
		return b.defaultBlockState().setValue(RotatedPillarBlock.AXIS, a);
	}

	static BlockState grad(Block[] pal, int x, int y, int z, double t) {
		double n = BuildKit.noise(x, y * 7 + 3, z);
		int i = (int) Math.floor(Math.max(0, Math.min(0.999, t + (n - 0.5) * 0.7)) * pal.length);
		return pal[Math.max(0, Math.min(pal.length - 1, i))].defaultBlockState();
	}

	static BlockState hanging() {
		return Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
	}

	/** Variante proche d'un matériau, pour texturer par taches (toits, enduits) comme les builders pros. */
	static Block alt(Block b) {
		if (b == Blocks.DARK_OAK_STAIRS) return Blocks.SPRUCE_STAIRS;
		if (b == Blocks.SPRUCE_STAIRS) return Blocks.DARK_OAK_STAIRS;
		if (b == Blocks.BRICK_STAIRS) return Blocks.GRANITE_STAIRS;
		if (b == Blocks.DEEPSLATE_TILE_STAIRS) return Blocks.DEEPSLATE_BRICK_STAIRS;
		if (b == Blocks.DARK_OAK_SLAB) return Blocks.SPRUCE_SLAB;
		if (b == Blocks.SPRUCE_SLAB) return Blocks.DARK_OAK_SLAB;
		if (b == Blocks.BRICK_SLAB) return Blocks.GRANITE_SLAB;
		if (b == Blocks.DEEPSLATE_TILE_SLAB) return Blocks.DEEPSLATE_BRICK_SLAB;
		if (b == Blocks.CALCITE) return Blocks.POLISHED_DIORITE;
		if (b == Blocks.PACKED_MUD) return Blocks.MUD_BRICKS;
		if (b == Blocks.BIRCH_PLANKS) return Blocks.STRIPPED_BIRCH_WOOD;
		if (b == Blocks.STONE_BRICKS) return Blocks.CRACKED_STONE_BRICKS;
		return b;
	}

	/** Remplace par la variante dans des taches de bruit (pas au hasard bloc par bloc : en grappes). */
	static BlockState texture(Frame f, int x, int y, int z, BlockState st, double amount) {
		Block a = alt(st.getBlock());
		if (a == st.getBlock()) return st;
		double n = BuildKit.noise(Math.floorDiv(f.wx(x, z), 2), y / 2 + 50, Math.floorDiv(f.wz(x, z), 2));
		if (n >= amount) return st;
		BlockState o = a.defaultBlockState();
		for (var p : st.getProperties()) o = copy(st, o, p);
		return o;
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	static BlockState copy(BlockState from, BlockState to, net.minecraft.world.level.block.state.properties.Property p) {
		return to.hasProperty(p) ? to.setValue(p, (Comparable) from.getValue(p)) : to;
	}

	/** Escalier assorti au soubassement (plinthe en saillie). */
	static Block baseStairs(Style st) {
		Block b = st.base[1];
		if (b == Blocks.BRICKS) return Blocks.BRICK_STAIRS;
		if (b == Blocks.MUD_BRICKS || b == Blocks.PACKED_MUD) return Blocks.MUD_BRICK_STAIRS;
		if (b == Blocks.TUFF_BRICKS || b == Blocks.TUFF) return Blocks.TUFF_BRICK_STAIRS;
		if (b == Blocks.STONE_BRICKS || b == Blocks.POLISHED_ANDESITE) return Blocks.STONE_BRICK_STAIRS;
		return Blocks.COBBLESTONE_STAIRS;
	}

	static Block pick(Random r, Block... b) {
		return b[r.nextInt(b.length)];
	}

	// ------------------------------------------------------------------ point d'entrée

	/** Construit le bâtiment, façade (milieu, niveau du seuil {@code y}) en (px, pz), tournée vers {@code face}. */
	public static void build(ServerLevel l, Spec s, int px, int y, int pz, Direction face) {
		Frame f = new Frame(l, px, y, pz, rot(face));
		prepare(f, s);
		if (s.type == Type.CHAPELLE) chapel(f, s);
		else house(f, s);
	}

	/** Dégage le volume, monte les fondations jusqu'au sol, parvis empierré devant, gazon derrière. */
	static void prepare(Frame f, Spec s) {
		int[] b = bounds(s);
		for (int x = b[0]; x <= b[2]; x++)
			for (int z = b[1]; z <= b[3]; z++) {
				for (int y = 0; y < 36; y++) {
					BlockPos p = f.pos(x, y, z);
					if (!f.l.getBlockState(p).isAir()) f.l.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
				}
				boolean foot = Math.abs(x) <= s.hw + 1 && z >= -1 && z <= s.d;
				for (int y = -2; y > -40; y--) {
					BlockState st = f.get(x, y, z);
					if (!Terrain.fillable(st)) break; // jusqu'au sol solide, à travers feuillage et eau
					f.set(x, y, z, foot ? grad(s.style.base, f.wx(x, z), y, f.wz(x, z), 0.3) : (y < -4 ? Blocks.STONE : Blocks.DIRT).defaultBlockState());
				}
				double n = BuildKit.noise(f.wx(x, z), 11, f.wz(x, z));
				BlockState top = z < 0 && Math.abs(x) <= s.hw + 1 ? (n < 0.45 ? Blocks.COBBLESTONE : n < 0.7 ? Blocks.GRAVEL : Blocks.DIRT_PATH).defaultBlockState()
						: foot ? grad(s.style.base, f.wx(x, z), -1, f.wz(x, z), 0.2) : (n < 0.12 ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK).defaultBlockState();
				f.set(x, -1, z, top);
			}
	}

	// ------------------------------------------------------------------ maison générique

	static void house(Frame f, Spec s) {
		Style st = s.style;
		Random r = new Random(s.seed);
		int hw = s.hw, d = s.d, F = s.floors;
		int pattern = r.nextInt(3), windowKind = r.nextInt(3), porch = r.nextInt(3);
		boolean shop = s.type == Type.ECHOPPE || s.type == Type.BOULANGERIE;
		boolean stable = s.type == Type.ECURIE;
		int fz0 = s.jetty && F > 1 ? -1 : 0;
		int doorX = shop ? -hw + 1 : (hw >= 5 && r.nextBoolean() ? -2 : 0);

		// --- rez-de-chaussée : soubassement en pierre (ou pans de bois pour les maisons modestes)
		boolean groundFramed = st.framed && s.type == Type.CHAUMIERE && r.nextBoolean();
		for (int x = -hw; x <= hw; x++)
			for (int z = 0; z <= d - 1; z++) {
				boolean edge = Math.abs(x) == hw || z == 0 || z == d - 1;
				boolean corner = Math.abs(x) == hw && (z == 0 || z == d - 1);
				f.set(x, -1, z, edge ? grad(st.base, f.wx(x, z), -1, f.wz(x, z), 0.1) : (stable ? Blocks.COARSE_DIRT : st.floor).defaultBlockState());
				for (int y = 0; y <= 3; y++) {
					BlockState b;
					if (!edge) b = Blocks.AIR.defaultBlockState();
					else if (groundFramed) b = frame(st, pattern, Math.abs(x) == hw ? z : x, y, corner, Math.abs(x) == hw ? Direction.Axis.Z : Direction.Axis.X);
					else if (corner && st.framed) b = log(st.post, Direction.Axis.Y);
					else b = grad(st.base, f.wx(x, z), y, f.wz(x, z), 0.25 + y * 0.2);
					f.set(x, y, z, b);
				}
			}
		// --- étages, avec encorbellement éventuel sur la rue
		for (int i = 1; i <= F; i++) {
			int y1 = 4 * i, z0 = i == 1 && F == 1 ? 0 : fz0;
			for (int x = -hw; x <= hw; x++)
				for (int z = z0; z <= d - 1; z++) {
					boolean edge = Math.abs(x) == hw || z == z0 || z == d - 1;
					f.set(x, y1, z, edge ? log(st.post, Math.abs(x) == hw ? Direction.Axis.Z : Direction.Axis.X) : st.floor.defaultBlockState());
					if (i == F) continue;
					for (int j = 1; j <= 3; j++) {
						boolean corner = Math.abs(x) == hw && (z == z0 || z == d - 1);
						BlockState b = !edge ? Blocks.AIR.defaultBlockState()
								: frame(st, pattern, Math.abs(x) == hw ? z : x, j, corner, Math.abs(x) == hw ? Direction.Axis.Z : Direction.Axis.X);
						f.set(x, y1 + j, z, texture(f, x, y1 + j, z, b, 0.16));
					}
				}
			// consoles sous l'encorbellement
			if (i == 1 && fz0 < 0 && F > 1)
				for (int x = -hw; x <= hw; x += 2) f.set(x, 3, -1, stair(st.woodStairs, Direction.SOUTH, true));
		}
		// --- lignes d'ombre : plinthe en saillie au pied des murs, bandeau à chaque plancher
		if (!stable) {
			Block plinth = baseStairs(st);
			for (int x = -hw; x <= hw; x++) {
				if (!shop && Math.abs(x - doorX) > 0) f.set(x, 0, -1, stair(plinth, Direction.SOUTH, false));
				f.set(x, 0, d, stair(plinth, Direction.NORTH, false));
			}
			for (int z = 0; z <= d - 1; z++) {
				f.set(-hw - 1, 0, z, stair(plinth, Direction.EAST, false));
				f.set(hw + 1, 0, z, stair(plinth, Direction.WEST, false));
			}
			for (int i = 1; i < F; i++) {
				int y1 = 4 * i;
				for (int x = -hw; x <= hw; x++) {
					if (fz0 == 0) f.set(x, y1, -1, stair(st.woodStairs, Direction.SOUTH, true));
					f.set(x, y1, d, stair(st.woodStairs, Direction.NORTH, true));
				}
				for (int z = fz0; z <= d - 1; z++) {
					f.set(-hw - 1, y1, z, stair(st.woodStairs, Direction.EAST, true));
					f.set(hw + 1, y1, z, stair(st.woodStairs, Direction.WEST, true));
				}
			}
		}
		// --- profondeur à la Wynncraft : les poteaux des étages avancent d'un bloc devant l'enduit, et chaque plancher
		// montre ses bouts de poutres (face ronde du rondin) sous les poteaux.
		if (st.framed && !stable) {
			int m = pattern == 1 ? 2 : pattern == 2 ? 4 : 3;
			if (windowKind == 0) windowKind = 1; // pas de volets contre des poteaux saillants
			java.util.Set<Integer> wins = new java.util.HashSet<>();
			for (int a2 : spots(hw)) wins.add(a2);
			if (hw >= 4) wins.add(0);
			for (int i = 1; i < F; i++) {
				int y1 = 4 * i;
				for (int x = -hw + 1; x <= hw - 1; x++) {
					if (Math.floorMod(x, m) != 0 || wins.contains(x)) continue;
					for (int[] w : new int[][]{{fz0, -1}, {d - 1, 1}}) {
						int oz = w[0] + w[1];
						f.set(x, y1, oz, log(st.post, Direction.Axis.Z));
						for (int j = 1; j <= 3; j++) f.set(x, y1 + j, oz, log(st.post, Direction.Axis.Y));
					}
				}
				for (int z = fz0 + 1; z <= d - 2; z++) {
					boolean win = (z - 2) % 3 == 0 && z >= 2 && z <= d - 3;
					if (Math.floorMod(z, m) != 0 || win) continue;
					for (int sx : new int[]{-1, 1}) {
						int ox = sx * (hw + 1);
						f.set(ox, y1, z, log(st.post, Direction.Axis.X));
						for (int j = 1; j <= 3; j++) f.set(ox, y1 + j, z, log(st.post, Direction.Axis.Y));
					}
				}
			}
		}
		// --- fenêtres
		for (int i = 0; i < F; i++) {
			int yw = i == 0 ? 1 : 4 * i + 1, zf = i == 0 ? 0 : fz0;
			for (int a : spots(hw)) {
				if (i == 0 && (Math.abs(a - doorX) <= 1 || shop)) continue;
				window(f, s, a, yw, zf, Direction.NORTH, windowKind);
			}
			if (i > 0 && hw >= 4 && r.nextBoolean()) window(f, s, 0, yw, zf, Direction.NORTH, windowKind);
			for (int a : spots(hw)) window(f, s, a, yw, d - 1, Direction.SOUTH, windowKind);
			for (int zc = 2; zc <= d - 3; zc += 3) {
				window(f, s, -hw, yw, zc, Direction.WEST, windowKind);
				window(f, s, hw, yw, zc, Direction.EAST, windowKind);
			}
		}
		// --- porte, seuil, lanterne
		if (!stable) {
			BlockState door = st.door.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH);
			f.set(doorX, 0, 0, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
			f.set(doorX, 1, 0, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
			f.set(doorX, 2, 0, log(st.post, Direction.Axis.X));
			f.set(doorX, -1, -1, stair(Blocks.COBBLESTONE_STAIRS, Direction.SOUTH, false));
			int lx = doorX + (doorX <= 0 ? 2 : -2);
			if (porch == 1) {
				// auvent sur deux poteaux
				for (int x = doorX - 1; x <= doorX + 1; x++)
					for (int z = -2; z <= -1; z++) f.set(x, 3, z, slab(st.roofSlab, false));
				for (int sx : new int[]{-1, 1})
					for (int y = 0; y <= 2; y++) f.set(doorX + sx, y, -2, st.fence);
				f.set(doorX, 2, -1, hanging());
			} else {
				f.set(lx, 3, -1, st.fence);
				f.set(lx, 2, -1, hanging());
				if (porch == 2) {
					f.set(lx, 0, -1, stair(st.woodStairs, Direction.SOUTH, false));
					f.set(lx + (lx > doorX ? 1 : -1), 0, -1, Blocks.BARREL);
				}
			}
		}
		// --- jeux de lumière : lanternes sous l'encorbellement, lanterne à chaîne à un angle du toit
		if (fz0 < 0 && F > 1)
			for (int x = -hw + 1; x <= hw - 1; x += 4) if (Math.abs(x - doorX) > 1) f.set(x, 3, -1, hanging());
		if (shop) shopFront(f, s, r);
		if (stable) stableFront(f, s);
		// --- échelle intérieure
		if (F > 1)
			for (int y = 0; y <= 4 * (F - 1); y++)
				f.set(-hw + 1, y, d - 2, Interiors.prop(Blocks.LADDER.defaultBlockState(), "facing", "north"));
		// --- toit
		int base = 4 * F + 1;
		List<int[]> parts = new ArrayList<>();
		int rx0 = -hw - 1, rx1 = hw + 1, rz0 = (F > 1 ? fz0 : 0) - 1, rz1 = d;
		switch (s.roof) {
			case RX -> parts.add(new int[]{rx0, rz0, rx1, rz1, RX});
			case RZ -> parts.add(new int[]{rx0, rz0, rx1, rz1, RZ});
			case HIP -> parts.add(new int[]{rx0, rz0, rx1, rz1, HIP});
			default -> {
				parts.add(new int[]{rx0, rz0, rx1, rz1, RX});
				int cw = hw / 2;
				parts.add(new int[]{-cw - 1, rz0, cw + 1, (rz0 + rz1) / 2 + 1, RZ});
			}
		}
		Block gable = st.framed ? st.wall : st.base[2];
		int top = roof(f, parts, base, s.steep, -hw, rz0 + 1, hw, d - 1, gable, st);
		if (!stable && r.nextBoolean()) {
			int cxr = r.nextBoolean() ? -hw - 1 : hw + 1;
			f.set(cxr, base - 1, rz0, Blocks.IRON_CHAIN);
			f.set(cxr, base - 2, rz0, hanging());
		}
		// fenêtre de pignon
		if (s.roof == RZ || s.roof == CROSS) gableWindow(f, 0, base, rz0 + 1, st);
		if (s.roof == RX) {
			gableWindow(f, -hw, base, d / 2, st);
			gableWindow(f, hw, base, d / 2, st);
			if (!s.steep && d >= 7 && r.nextBoolean())
				for (int a : hw >= 4 ? new int[]{-(hw - 2), hw - 2} : new int[]{0}) dormer(f, st, a, base, rz0 + 1);
		}
		// --- cheminée
		if (!stable) {
			int side = r.nextBoolean() ? hw : -hw, zc = d / 2 + (d % 4 == 1 ? 1 : 0);
			Block ch = s.type == Type.FORGE ? Blocks.COBBLESTONE : pick(r, Blocks.BRICKS, Blocks.BRICKS, Blocks.COBBLESTONE, Blocks.STONE_BRICKS);
			if (s.type == Type.FORGE) side = -hw;
			int sgn = side > 0 ? 1 : -1;
			// hauteur du toit à l'endroit de la cheminée : elle le dépasse de deux blocs, pas plus
			int local = base;
			for (int y = top; y >= base; y--)
				if (!f.get(side, y, zc).isAir()) {
					local = y;
					break;
				}
			top = local;
			for (int y = 0; y <= top + 2; y++) f.set(side, y, zc, ch);
			for (int y = 0; y <= base; y++) f.set(side + sgn, y, zc, ch);
			f.set(side + sgn, base + 1, zc, stair(s.type == Type.FORGE ? Blocks.COBBLESTONE_STAIRS : Blocks.BRICK_STAIRS, sgn > 0 ? Direction.WEST : Direction.EAST, false));
			f.set(side, top + 3, zc, Blocks.CAMPFIRE);
		}
		// --- intérieurs, cave, abords
		Interiors.Kind ground = switch (s.type) {
			case ECHOPPE, BOULANGERIE -> Interiors.Kind.BOUTIQUE;
			case TAVERNE -> Interiors.Kind.TAVERNE;
			case FORGE -> Interiors.Kind.FORGE;
			default -> Interiors.Kind.MAISON;
		};
		if (s.type == Type.BOULANGERIE) {
			f.set(hw - 1, 0, d - 2, Blocks.SMOKER);
			f.set(hw - 2, 0, d - 2, Blocks.FURNACE);
			f.set(hw - 1, 1, d - 2, Blocks.BRICKS);
			f.set(hw - 2, 1, d - 2, Blocks.BRICKS);
		}
		int[] g = f.box(-hw + 1, 1, hw - 1, d - 2);
		if (!stable) Interiors.furnish(f.l, g[0], f.oy, g[1], g[2], g[3], 4, ground, st.wood, s.seed, F > 1);
		else stableInside(f, s);
		for (int i = 1; i < F; i++) {
			int[] u = f.box(-hw + 1, fz0 + 1, hw - 1, d - 2);
			Interiors.Kind k = i == 2 && r.nextBoolean() ? Interiors.Kind.BIBLIOTHEQUE : Interiors.Kind.CHAMBRE;
			if (s.type == Type.TAVERNE) k = Interiors.Kind.CHAMBRE;
			Interiors.furnish(f.l, u[0], f.oy + 4 * i + 1, u[1], u[2], u[3], 3, k, st.wood, s.seed + i, i < F - 1);
		}
		int[] w = f.box(-hw, 0, hw, d - 1);
		if (!stable) Interiors.dressOutside(f.l, w[0], f.oy, w[1], w[2], w[3], s.seed + 7);
		Interiors.weather(f.l, w[0], f.oy, w[1], w[2], f.oy + 3, w[3], s.seed + 8);
		if (s.type == Type.TAVERNE || (!shop && !stable && s.type != Type.FORGE && r.nextInt(3) == 0)) {
			int[] h = f.box(hw - 1, d - 2, hw - 1, d - 2);
			Underground.cellar(f.l, g[0], g[1], g[2], g[3], f.oy, h[0], h[1], s.type == Type.TAVERNE ? Underground.Kind.TAVERNE : Underground.Kind.CELLIER, s.seed + 9);
		}
		if (s.type == Type.TAVERNE) terrace(f, s, r);
		if (s.type == Type.FORGE) forgeShed(f, s, r);
		if (!shop && !stable && s.type != Type.TAVERNE && s.type != Type.FORGE && r.nextInt(5) < 3) garden(f, s, r);
		landscape(f, s);
	}

	/** Abords plantés : buissons aux angles, herbes et fleurs sur les marges en gazon. Le bâtiment s'ancre dans le sol. */
	static void landscape(Frame f, Spec s) {
		int[] b = bounds(s);
		for (int x = b[0]; x <= b[2]; x++)
			for (int z = b[1]; z <= b[3]; z++) {
				if (!f.get(x, -1, z).is(Blocks.GRASS_BLOCK) || !f.get(x, 0, z).isAir()) continue;
				double n = BuildKit.noise(f.wx(x, z), 31, f.wz(x, z));
				boolean corner = (Math.abs(x) == s.hw + 1 || Math.abs(x) == s.hw + 2) && (z == -1 || z == s.d || z == s.d + 1);
				if (corner && n < 0.6 || n < 0.06) {
					f.set(x, 0, z, Interiors.prop((n < 0.3 ? Blocks.AZALEA_LEAVES : Blocks.OAK_LEAVES).defaultBlockState(), "persistent", "true"));
					if (n < 0.15 && f.get(x, 1, z).isAir()) f.set(x, 1, z, Interiors.prop(Blocks.OAK_LEAVES.defaultBlockState(), "persistent", "true"));
				} else if (n < 0.3) f.set(x, 0, z, Blocks.SHORT_GRASS);
				else if (n < 0.36) f.set(x, 0, z, n < 0.33 ? Blocks.OXEYE_DAISY : Blocks.CORNFLOWER);
				else if (n < 0.4) f.set(x, 0, z, Blocks.FERN);
			}
	}

	/** Positions des fenêtres le long d'une façade de demi-largeur hw. */
	static int[] spots(int hw) {
		return switch (hw) {
			case 3 -> new int[]{-2, 2};
			case 4 -> new int[]{-2, 2};
			case 5 -> new int[]{-3, 3};
			default -> new int[]{-4, -2, 2, 4};
		};
	}

	/** Bloc de mur à pans de bois : poteaux, lisse, écharpes (motif 0 croix, 1 poteaux serrés et lisse, 2 contre-fiches). */
	static BlockState frame(Style st, int pattern, int a, int j, boolean corner, Direction.Axis along) {
		if (!st.framed) return corner ? log(st.post, Direction.Axis.Y) : st.wall.defaultBlockState();
		int m = pattern == 1 ? 2 : pattern == 2 ? 4 : 3;
		if (corner || Math.floorMod(a, m) == 0) return log(st.post, Direction.Axis.Y);
		if (pattern == 1 && j == 2) return log(st.post, along);
		if (pattern == 0 && j < 3 && (Math.floorMod(a, 3) == j || Math.floorMod(-a, 3) == j)) return st.brace.defaultBlockState();
		if (pattern == 2 && j == 3 && Math.floorMod(a, 2) == 1) return st.brace.defaultBlockState();
		return st.wall.defaultBlockState();
	}

	static void window(Frame f, Spec s, int a, int y, int wallCoord, Direction out, int kind) {
		boolean alongX = out == Direction.NORTH || out == Direction.SOUTH;
		int x = alongX ? a : wallCoord, z = alongX ? wallCoord : a;
		int ox = x + out.getStepX(), oz = z + out.getStepZ();
		f.set(x, y, z, Blocks.GLASS_PANE);
		f.set(x, y + 1, z, Blocks.GLASS_PANE);
		f.set(ox, y - 1, oz, stair(s.style.woodStairs, out.getOpposite(), true));
		if (kind == 0) {
			for (int sgn : new int[]{-1, 1}) {
				int sx = alongX ? ox + sgn : ox, sz = alongX ? oz : oz + sgn;
				for (int yy = y; yy <= y + 1; yy++)
					f.set(sx, yy, sz, s.style.shutter.defaultBlockState().setValue(TrapDoorBlock.FACING, out).setValue(TrapDoorBlock.OPEN, true));
			}
		} else if (kind == 1) {
			long n = (long) (BuildKit.noise(f.wx(x, z), y, f.wz(x, z)) * 4);
			f.set(ox, y, oz, n == 0 ? Blocks.POTTED_RED_TULIP : n == 1 ? Blocks.POTTED_OXEYE_DAISY : n == 2 ? Blocks.POTTED_CORNFLOWER : Blocks.POTTED_AZALEA);
		}
	}

	static void gableWindow(Frame f, int x, int base, int z, Style st) {
		boolean onX = Math.abs(x) > 0;
		BlockState cur = f.get(x, base + 2, z);
		if (cur.isAir() || cur.getBlock() instanceof StairBlock || cur.getBlock() instanceof SlabBlock) return;
		f.set(x, base + 1, z, Blocks.GLASS_PANE);
		f.set(x, base + 2, z, Blocks.GLASS_PANE);
		if (!onX) f.set(x, base, z - 1, stair(st.woodStairs, Direction.SOUTH, true));
	}

	/**
	 * Toit en carte de hauteurs : chaque pan (rectangle, faîte selon x, selon z, ou croupe) donne une hauteur par colonne ;
	 * on garde la plus haute, ce qui crée tout seul les noues et les pignons des toits croisés. Les murs extérieurs sont
	 * prolongés jusque sous la couverture (pignons). Renvoie l'altitude locale du faîtage.
	 */
	static int roof(Frame f, List<int[]> parts, int base, boolean steep, int fx0, int fz0, int fx1, int fz1, Block gable, Style st) {
		int mx0 = Integer.MAX_VALUE, mz0 = Integer.MAX_VALUE, mx1 = Integer.MIN_VALUE, mz1 = Integer.MIN_VALUE;
		for (int[] p : parts) {
			mx0 = Math.min(mx0, p[0]);
			mz0 = Math.min(mz0, p[1]);
			mx1 = Math.max(mx1, p[2]);
			mz1 = Math.max(mz1, p[3]);
		}
		int top = base;
		for (int x = mx0; x <= mx1; x++)
			for (int z = mz0; z <= mz1; z++) {
				int best = -1;
				Direction face = null;
				for (int[] p : parts) {
					if (x < p[0] || x > p[2] || z < p[1] || z > p[3]) continue;
					int k;
					Direction fc;
					if (p[4] == RX) {
						int a = z - p[1], b = p[3] - z;
						k = Math.min(a, b);
						fc = a < b ? Direction.SOUTH : a > b ? Direction.NORTH : null;
					} else if (p[4] == RZ) {
						int a = x - p[0], b = p[2] - x;
						k = Math.min(a, b);
						fc = a < b ? Direction.EAST : a > b ? Direction.WEST : null;
					} else {
						int n = z - p[1], so = p[3] - z, w = x - p[0], e = p[2] - x;
						k = Math.min(Math.min(n, so), Math.min(w, e));
						if ((n == k && so == k) || (w == k && e == k)) fc = null;
						else fc = k == n ? Direction.SOUTH : k == so ? Direction.NORTH : k == w ? Direction.EAST : Direction.WEST;
					}
					if (k > best) {
						best = k;
						face = fc;
					}
				}
				if (best < 0) continue;
				int y = base + (steep ? 2 * best : best);
				if (steep && best > 0) f.set(x, y - 1, z, st.roofBlock);
				boolean inside = x >= fx0 && x <= fx1 && z >= fz0 && z <= fz1;
				if (face == null) f.set(x, y, z, texture(f, x, y, z, slab(st.roofSlab, false), 0.3));
				else {
					f.set(x, y, z, texture(f, x, y, z, stair(st.roof, face, false), 0.3));
					// sous-face du débord : la jonction mur-toit disparaît dans l'ombre
					if (!inside && best == 0 && f.get(x, y - 1, z).isAir()) f.set(x, y - 1, z, stair(st.woodStairs == null ? st.roof : st.woodStairs, face, true));
				}
				top = Math.max(top, y);
				boolean edge = x >= fx0 && x <= fx1 && z >= fz0 && z <= fz1 && (x == fx0 || x == fx1 || z == fz0 || z == fz1);
				if (edge) for (int yy = base; yy < y - (steep && best > 0 ? 1 : 0); yy++) f.set(x, yy, z, yy == base ? log(st.post, x == fx0 || x == fx1 ? Direction.Axis.Z : Direction.Axis.X) : gable.defaultBlockState());
			}
		return top;
	}

	/** Lucarne sur le pan avant : fenêtre en avancée, joues, petit toit à deux pans. */
	static void dormer(Frame f, Style st, int a, int base, int zf) {
		for (int j = 0; j <= 3; j++) {
			int z = zf + j;
			for (int y = base + 1; y <= base + 2; y++) {
				f.set(a - 1, y, z, j == 0 ? log(st.post, Direction.Axis.Y) : st.wall.defaultBlockState());
				f.set(a + 1, y, z, j == 0 ? log(st.post, Direction.Axis.Y) : st.wall.defaultBlockState());
				f.set(a, y, z, j == 0 ? Blocks.GLASS_PANE.defaultBlockState() : Blocks.AIR.defaultBlockState());
			}
			f.set(a, base + 3, z, j == 0 ? log(st.post, Direction.Axis.X) : Blocks.AIR.defaultBlockState());
		}
		for (int j = -1; j <= 3; j++) {
			int z = zf + j;
			f.set(a - 1, base + 3, z, stair(st.roof, Direction.EAST, false));
			f.set(a + 1, base + 3, z, stair(st.roof, Direction.WEST, false));
			f.set(a - 2, base + 2, z, stair(st.roof, Direction.EAST, false));
			f.set(a + 2, base + 2, z, stair(st.roof, Direction.WEST, false));
			f.set(a, base + 4, z, slab(st.roofSlab, false));
		}
	}

	// ------------------------------------------------------------------ variantes de rez-de-chaussée

	/** Devanture d'échoppe : comptoir ouvert sur la rue, auvent rayé, marchandises. */
	static void shopFront(Frame f, Spec s, Random r) {
		int hw = s.hw;
		Block[] aw = AWNINGS[r.nextInt(AWNINGS.length)];
		for (int x = -hw + 2; x <= hw - 1; x++) {
			f.set(x, 0, 0, slab(s.style.roofSlab == Blocks.BRICK_SLAB ? Blocks.SPRUCE_SLAB : Blocks.OAK_SLAB, true));
			f.set(x, 1, 0, Blocks.AIR);
			f.set(x, 2, 0, Blocks.AIR);
		}
		for (int x = -hw; x <= hw; x++) {
			Block c = aw[Math.floorMod(x, 2)];
			f.set(x, 3, -1, slab(c, false));
			f.set(x, 2, -2, slab(c, true));
		}
		f.set(-hw, 2, -1, s.style.fence);
		f.set(hw, 2, -1, s.style.fence);
		f.set(-hw + 2, 2, -1, hanging());
		f.set(hw - 1, 2, -1, hanging());
		// marchandises sur le comptoir et devant
		for (int x = -hw + 2; x <= hw - 1; x++) {
			int k = r.nextInt(6);
			if (k == 0) f.set(x, 1, 0, s.type == Type.BOULANGERIE ? Blocks.CAKE : Blocks.MELON);
			else if (k == 1) f.set(x, 1, 0, Blocks.POTTED_RED_TULIP);
			else if (k == 2) f.set(x, 1, 0, Blocks.DECORATED_POT);
		}
		f.set(hw - 1, 0, -2, Blocks.BARREL);
		f.set(hw, 0, -2, s.type == Type.BOULANGERIE ? Blocks.HAY_BLOCK : Blocks.BARREL);
		if (s.type == Type.BOULANGERIE) f.set(hw, 1, -2, Blocks.HAY_BLOCK);
	}

	static void stableFront(Frame f, Spec s) {
		int hw = s.hw;
		for (int x = -hw + 1; x <= hw - 1; x++) {
			boolean post = Math.floorMod(x, 3) == 0;
			for (int y = 0; y <= 3; y++)
				f.set(x, y, 0, post ? log(s.style.post, Direction.Axis.Y)
						: y == 0 ? Interiors.prop(Blocks.SPRUCE_FENCE_GATE.defaultBlockState(), "facing", "north") : y == 3 ? log(s.style.post, Direction.Axis.X) : Blocks.AIR.defaultBlockState());
		}
	}

	static void stableInside(Frame f, Spec s) {
		int hw = s.hw, d = s.d;
		for (int x = -hw + 1; x <= hw - 1; x++) {
			if (Math.floorMod(x, 3) == 0) for (int z = 1; z <= d - 3; z++) f.set(x, 0, z, s.style.fence);
			f.set(x, 0, d - 2, Math.floorMod(x, 3) == 1 ? Interiors.prop(Blocks.WATER_CAULDRON.defaultBlockState(), "level", "3") : Blocks.HAY_BLOCK.defaultBlockState());
			if (Math.floorMod(x, 2) == 0) f.set(x, 1, d - 2, Blocks.HAY_BLOCK);
		}
		f.set(0, 3, 2, hanging());
		// abreuvoir et foin dehors
		f.set(hw + 1, 0, 1, Blocks.HAY_BLOCK);
		f.set(hw + 1, 0, 2, Blocks.HAY_BLOCK);
		f.set(hw + 1, 1, 1, Blocks.HAY_BLOCK);
	}

	/** Terrasse de taverne : tables, bancs, tonneaux, lanternes sur poteaux. */
	static void terrace(Frame f, Spec s, Random r) {
		for (int x = -s.hw; x <= s.hw; x++)
			for (int z = -5; z <= -1; z++) f.set(x, -1, z, (x + z) % 2 == 0 ? s.style.floor : Blocks.STONE_BRICKS);
		for (int tx : new int[]{-4, 4}) {
			f.set(tx, 0, -3, s.style.fence);
			f.set(tx, 1, -3, Blocks.OAK_PRESSURE_PLATE);
			f.set(tx - 1, 0, -3, stair(s.style.woodStairs, Direction.WEST, false));
			f.set(tx + 1, 0, -3, stair(s.style.woodStairs, Direction.EAST, false));
		}
		for (int sx : new int[]{-s.hw, s.hw}) {
			for (int y = 0; y <= 2; y++) f.set(sx, y, -5, s.style.fence);
			f.set(sx, 3, -5, Blocks.LANTERN);
		}
		f.set(-1, 0, -5, Blocks.BARREL);
		f.set(1, 0, -5, Blocks.BARREL);
		f.set(1, 1, -5, Blocks.BARREL);
		// enseigne : potence et lanterne au-dessus de la porte
		f.set(0, 3, -1, s.style.fence);
		f.set(0, 3, -2, s.style.fence);
		f.set(0, 2, -2, hanging());
	}

	/** Appentis de forge : enclume, meule, cuve de trempe, chaudron de lave, chaînes. */
	static void forgeShed(Frame f, Spec s, Random r) {
		int hw = s.hw, d = s.d;
		for (int x = hw + 1; x <= hw + 6; x++)
			for (int z = -1; z <= d; z++) {
				if (x <= hw + 5 && z >= 0 && z <= d - 1) f.set(x, -1, z, BuildKit.noise(f.wx(x, z), 4, f.wz(x, z)) < 0.5 ? Blocks.COARSE_DIRT : Blocks.GRAVEL);
				int y = x <= hw + 3 ? 4 : 3;
				f.set(x, y, z, stair(s.style.roof, Direction.WEST, false));
			}
		for (int z : new int[]{0, d / 2, d - 1})
			for (int y = 0; y <= 2; y++) f.set(hw + 5, y, z, log(s.style.post, Direction.Axis.Y));
		for (int z = 2; z <= d - 3; z++)
			for (int y = 0; y <= 2; y++) f.set(hw, y, z, Blocks.AIR);
		f.set(hw + 3, 0, 1, Blocks.ANVIL);
		f.set(hw + 3, 0, d - 2, Blocks.GRINDSTONE);
		f.set(hw + 2, 0, d - 2, Blocks.LAVA_CAULDRON);
		f.set(hw + 2, 0, 1, Interiors.prop(Blocks.WATER_CAULDRON.defaultBlockState(), "level", "3"));
		f.set(hw + 4, 0, d / 2, Blocks.SMITHING_TABLE);
		f.set(hw + 1, 0, d - 1, Blocks.BLAST_FURNACE);
		f.set(hw + 4, 0, d - 2, Blocks.COAL_BLOCK);
		f.set(hw + 4, 0, 1, Blocks.BARREL);
		for (int y = 2; y <= 3; y++) f.set(hw + 3, y, d / 2, Blocks.IRON_CHAIN);
		f.set(hw + 3, 1, d / 2, hanging());
		Stash.fill(f.l, f.pos(hw + 4, 0, 1), Stash.Theme.FORGE, 0.8f);
	}

	/** Potager derrière la maison : légumes, composteur, clôture et portillon. */
	static void garden(Frame f, Spec s, Random r) {
		int hw = s.hw, d = s.d;
		Block crop = pick(r, Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES, Blocks.BEETROOTS);
		for (int x = -hw; x <= hw; x++) {
			f.set(x, -1, d + 1, Blocks.FARMLAND);
			BlockState c = crop.defaultBlockState();
			c = Interiors.prop(c, "age", crop == Blocks.BEETROOTS ? "3" : String.valueOf(4 + r.nextInt(4)));
			f.set(x, 0, d + 1, c);
			if (BuildKit.noise(f.wx(x, d), 6, f.wz(x, d)) < 0.3) f.set(x, 0, d + 1, Blocks.SWEET_BERRY_BUSH);
		}
		for (int x = -hw - 1; x <= hw + 1; x++) f.set(x, 0, d + 2, x == 0 ? Interiors.prop(s.style.fence == Blocks.OAK_FENCE ? Blocks.OAK_FENCE_GATE.defaultBlockState() : Blocks.SPRUCE_FENCE_GATE.defaultBlockState(), "facing", "north") : s.style.fence.defaultBlockState());
		for (int z = d; z <= d + 1; z++) {
			f.set(-hw - 1, 0, z, s.style.fence);
			f.set(hw + 1, 0, z, s.style.fence);
		}
		f.set(hw, 0, d, Blocks.COMPOSTER);
	}

	// ------------------------------------------------------------------ chapelle

	static void chapel(Frame f, Spec s) {
		int hw = s.hw, d = s.d, H = 6;
		Block[] stone = {Blocks.MOSSY_STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.STONE_BRICKS};
		for (int x = -hw; x <= hw; x++)
			for (int z = 0; z <= d - 1; z++) {
				boolean edge = Math.abs(x) == hw || z == 0 || z == d - 1;
				f.set(x, -1, z, Math.abs(x) <= 1 ? Blocks.POLISHED_ANDESITE : (x + z) % 2 == 0 ? Blocks.STONE_BRICKS : Blocks.POLISHED_ANDESITE);
				for (int y = 0; y <= H; y++) f.set(x, y, z, edge ? grad(stone, f.wx(x, z), y, f.wz(x, z), y / (double) H) : Blocks.AIR.defaultBlockState());
			}
		// contreforts et hautes fenêtres
		for (int sgn : new int[]{-1, 1}) {
			for (int z : new int[]{0, 4, 8, 12, d - 1}) {
				int x = sgn * (hw + 1);
				for (int y = 0; y <= 3; y++) f.set(x, y, z, y == 0 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS);
				f.set(x, 4, z, stair(Blocks.STONE_BRICK_STAIRS, sgn > 0 ? Direction.WEST : Direction.EAST, false));
			}
			for (int z : new int[]{2, 6, 10}) for (int y = 1; y <= 4; y++) f.set(sgn * hw, y, z, Blocks.GLASS_PANE);
		}
		// cierges allumés au pied des hautes fenêtres : la lumière chaude sort par les vitraux la nuit
		for (int sgn : new int[]{-1, 1})
			for (int z : new int[]{2, 6, 10})
				f.set(sgn * (hw - 1), 0, z, Interiors.prop(Interiors.prop(Blocks.CANDLE.defaultBlockState(), "candles", "4"), "lit", "true"));
		// rosace au chevet
		for (int[] p : new int[][]{{0, 3}, {0, 4}, {0, 5}, {-1, 4}, {1, 4}}) f.set(p[0], p[1], d - 1, Blocks.GLASS_PANE);
		// toit raide
		List<int[]> parts = new ArrayList<>();
		parts.add(new int[]{-hw - 1, -1, hw + 1, d, RZ});
		roof(f, parts, H + 1, true, -hw, 0, hw, d - 1, Blocks.STONE_BRICKS, s.style);
		// entraits et lustres
		for (int z = 2; z <= d - 3; z += 4) {
			for (int x = -hw + 1; x <= hw - 1; x++) f.set(x, H, z, log(Blocks.STRIPPED_DARK_OAK_LOG, Direction.Axis.X));
			f.set(0, H - 1, z, Blocks.IRON_CHAIN);
			f.set(0, H - 2, z, hanging());
		}
		// bancs, autel, cierges, lutrin
		for (int z = 2; z <= d - 6; z += 2)
			for (int x : new int[]{-3, -2, 2, 3}) f.set(x, 0, z, stair(Blocks.SPRUCE_STAIRS, Direction.NORTH, false));
		for (int x = -1; x <= 1; x++) {
			f.set(x, 0, d - 3, Blocks.CHISELED_STONE_BRICKS);
			f.set(x, 1, d - 3, Interiors.prop(Interiors.prop(Blocks.CANDLE.defaultBlockState(), "candles", "3"), "lit", "true"));
		}
		f.set(0, 0, d - 5, Interiors.prop(Blocks.LECTERN.defaultBlockState(), "facing", "north"));
		f.set(-hw + 1, 0, d - 2, Blocks.DECORATED_POT);
		f.set(hw - 1, 0, d - 2, Blocks.DECORATED_POT);
		Stash.fill(f.l, f.pos(hw - 1, 0, d - 4), Stash.Theme.CRYPTE, 0.5f);
		// clocher-porche en façade
		int T = 13;
		for (int x = -2; x <= 2; x++)
			for (int z = -5; z <= -1; z++) {
				boolean edge = Math.abs(x) == 2 || z == -5 || z == -1;
				f.set(x, -1, z, Blocks.POLISHED_ANDESITE);
				for (int y = 0; y <= T; y++) {
					boolean belfry = y >= 9 && y <= 11 && (x == 0 || z == -3) && edge;
					f.set(x, y, z, edge && !belfry ? grad(stone, f.wx(x, z), y, f.wz(x, z), y / (double) T) : y == 8 && !edge ? Blocks.SPRUCE_PLANKS.defaultBlockState() : Blocks.AIR.defaultBlockState());
				}
			}
		f.set(0, 12, -3, Blocks.DARK_OAK_PLANKS);
		f.set(0, 11, -3, Interiors.prop(Interiors.prop(Blocks.BELL.defaultBlockState(), "attachment", "ceiling"), "facing", "north"));
		for (int x = -1; x <= 1; x++) for (int y = 0; y <= 2; y++) f.set(x, y, 0, Blocks.AIR);
		BlockState door = Blocks.DARK_OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH);
		f.set(0, 0, -5, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
		f.set(0, 1, -5, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
		f.set(0, 2, -5, stair(Blocks.STONE_BRICK_STAIRS, Direction.SOUTH, true));
		f.set(0, -1, -6, stair(Blocks.STONE_BRICK_STAIRS, Direction.SOUTH, false));
		for (int sx : new int[]{-1, 1}) {
			f.set(sx * 2, 0, -6, Blocks.STONE_BRICK_WALL);
			f.set(sx * 2, 1, -6, Blocks.SOUL_LANTERN);
		}
		// lueur du clocher : lanterne dans la chambre des cloches, visible par les baies
		f.set(1, 9, -2, Blocks.LANTERN);
		f.set(-1, 9, -4, Blocks.LANTERN);
		List<int[]> spire = new ArrayList<>();
		spire.add(new int[]{-3, -6, 3, 0, HIP});
		int top = roof(f, spire, T + 1, true, -2, -5, 2, -1, Blocks.STONE_BRICKS, s.style);
		f.set(0, top + 1, -3, Blocks.STONE_BRICK_WALL);
		f.set(0, top + 2, -3, Blocks.END_ROD);
		int[] w = f.box(-hw, 0, hw, d - 1);
		Interiors.dressOutside(f.l, w[0], f.oy, w[1], w[2], w[3], s.seed + 7);
	}

	// ------------------------------------------------------------------ mobilier de rue

	/** Étal de marché 3 × 3 : poteaux, auvent rayé, comptoir et marchandises, coffre du marchand. */
	public static void stall(ServerLevel l, int x, int y, int z, Direction face, long seed) {
		Frame f = new Frame(l, x, y, z, rot(face));
		Random r = new Random(seed);
		Block[] aw = AWNINGS[r.nextInt(AWNINGS.length)];
		for (int dx = -1; dx <= 1; dx++)
			for (int dz = 0; dz <= 2; dz++)
				for (int yy = 0; yy <= 4; yy++) f.set(dx, yy, dz, Blocks.AIR);
		for (int dx : new int[]{-1, 1})
			for (int dz : new int[]{0, 2})
				for (int yy = 0; yy <= 2; yy++) f.set(dx, yy, dz, Blocks.SPRUCE_FENCE);
		for (int dx = -2; dx <= 2; dx++)
			for (int dz = -1; dz <= 3; dz++) f.set(dx, dz == -1 || dz == 3 ? 2 : 3, dz, slab(aw[Math.floorMod(dx, 2)], dz == -1 || dz == 3));
		f.set(0, 0, 0, slab(Blocks.SPRUCE_SLAB, true));
		Block goods = pick(r, Blocks.MELON, Blocks.PUMPKIN, Blocks.HAY_BLOCK, Blocks.CAKE, Blocks.DECORATED_POT, Blocks.POTTED_RED_TULIP, Blocks.POTTED_CORNFLOWER);
		f.set(0, 1, 0, goods);
		f.set(-1, 0, 1, Blocks.BARREL);
		f.set(1, 0, 1, pick(r, Blocks.PUMPKIN, Blocks.MELON, Blocks.HAY_BLOCK, Blocks.BARREL));
		f.set(0, 0, 2, Blocks.CHEST);
		Stash.fill(l, f.pos(0, 0, 2), Stash.Theme.BOUTIQUE, 0.6f);
		f.set(0, 2, 1, hanging());
	}

	/** Puits couvert : margelle, eau, quatre poteaux, toit en pyramide, chaîne. */
	public static void well(ServerLevel l, int x, int y, int z) {
		Frame f = new Frame(l, x, y, z, Rotation.NONE);
		for (int dx = -2; dx <= 2; dx++)
			for (int dz = -2; dz <= 2; dz++) {
				boolean in = Math.abs(dx) <= 1 && Math.abs(dz) <= 1;
				for (int yy = -6; yy <= -1; yy++) f.set(dx, yy, dz, in && yy > -6 ? Blocks.WATER.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState());
				if (!in) f.set(dx, 0, dz, Blocks.MOSSY_STONE_BRICKS);
				for (int yy = 1; yy <= 4; yy++) f.set(dx, yy, dz, Blocks.AIR);
				if (Math.abs(dx) == 2 && Math.abs(dz) == 2) for (int yy = 1; yy <= 2; yy++) f.set(dx, yy, dz, Blocks.SPRUCE_FENCE);
				boolean ring = Math.abs(dx) == 2 || Math.abs(dz) == 2;
				if (ring) f.set(dx, 3, dz, stair(Blocks.SPRUCE_STAIRS, Math.abs(dx) >= Math.abs(dz) ? (dx > 0 ? Direction.WEST : Direction.EAST) : (dz > 0 ? Direction.NORTH : Direction.SOUTH), false));
				else f.set(dx, 3, dz, Blocks.SPRUCE_PLANKS);
			}
		f.set(0, 4, 0, slab(Blocks.SPRUCE_SLAB, false));
		f.set(0, 2, 0, Blocks.IRON_CHAIN);
		f.set(0, 1, 0, hanging());
	}

	/** Réverbère : socle de pierre, poteau, lanterne. */
	public static void lamp(ServerLevel l, int x, int y, int z) {
		l.setBlock(new BlockPos(x, y, z), Blocks.STONE_BRICK_WALL.defaultBlockState(), 2);
		l.setBlock(new BlockPos(x, y + 1, z), Blocks.SPRUCE_FENCE.defaultBlockState(), 2);
		l.setBlock(new BlockPos(x, y + 2, z), Blocks.SPRUCE_FENCE.defaultBlockState(), 2);
		l.setBlock(new BlockPos(x, y + 3, z), Blocks.LANTERN.defaultBlockState(), 2);
	}

	/** Petit décor de rue au hasard : caisses et tonneaux, foin, banc, massif fleuri. */
	public static void clutter(ServerLevel l, int x, int y, int z, long seed) {
		Random r = new Random(seed);
		switch (r.nextInt(5)) {
			case 0 -> lamp(l, x, y, z);
			case 1 -> {
				l.setBlock(new BlockPos(x, y, z), Blocks.BARREL.defaultBlockState(), 2);
				l.setBlock(new BlockPos(x + 1, y, z), Blocks.BARREL.defaultBlockState(), 2);
				l.setBlock(new BlockPos(x, y + 1, z), Blocks.BARREL.defaultBlockState(), 2);
			}
			case 2 -> {
				l.setBlock(new BlockPos(x, y, z), Blocks.HAY_BLOCK.defaultBlockState(), 2);
				l.setBlock(new BlockPos(x, y, z + 1), Blocks.HAY_BLOCK.defaultBlockState(), 2);
			}
			case 3 -> {
				l.setBlock(new BlockPos(x, y, z), Blocks.SPRUCE_STAIRS.defaultBlockState(), 2);
				l.setBlock(new BlockPos(x + 1, y, z), Blocks.SPRUCE_STAIRS.defaultBlockState(), 2);
			}
			default -> {
				l.setBlock(new BlockPos(x, y, z), Blocks.FLOWERING_AZALEA.defaultBlockState(), 2);
				l.setBlock(new BlockPos(x + 1, y, z), Blocks.POPPY.defaultBlockState(), 2);
				l.setBlock(new BlockPos(x, y, z + 1), Blocks.OXEYE_DAISY.defaultBlockState(), 2);
			}
		}
	}
}
