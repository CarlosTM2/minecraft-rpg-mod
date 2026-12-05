package com.carlostm2.rpgmod.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Grand paysage sculpté (240 × 110 blocs) : un canyon aux falaises stratifiées (bancs de roche inclinés, surplombs,
 * dessous assombris, coulures, corniches végétalisées), une rivière qui serpente sur un lit de sable et de graviers,
 * une cascade, une grotte aux parois organiques (stalactites effilées, stalagmites trapues, lac, lichen, filons,
 * géode), un pont de pierre à arches et un village avec son donjon sur le plateau.
 */
public final class Landscape {
	private static final int FLAGS = 2 | 16;
	static final int LEN = 240, HALF_W = 55;

	private final ServerLevel level;
	private final int ox, oz, y0;
	private final Random r = new Random(4242);
	private final int[][] top = new int[LEN][HALF_W * 2 + 1];

	private Landscape(ServerLevel level, int ox, int oz, int y0) {
		this.level = level;
		this.ox = ox;
		this.oz = oz;
		this.y0 = y0;
	}

	// ------------------------------------------------------------------ bruit

	private static double hash(int x, int y, int z) {
		return BuildKit.noise(x, y, z);
	}

	private static double smooth(double t) {
		return t * t * (3 - 2 * t);
	}

	/** Bruit de valeur 3D lissé (0..1). */
	private static double value3(double x, double y, double z) {
		int xi = (int) Math.floor(x), yi = (int) Math.floor(y), zi = (int) Math.floor(z);
		double fx = smooth(x - xi), fy = smooth(y - yi), fz = smooth(z - zi);
		double c = 0;
		for (int dx = 0; dx <= 1; dx++)
			for (int dy = 0; dy <= 1; dy++)
				for (int dz = 0; dz <= 1; dz++)
					c += hash(xi + dx, yi + dy, zi + dz) * (dx == 1 ? fx : 1 - fx) * (dy == 1 ? fy : 1 - fy) * (dz == 1 ? fz : 1 - fz);
		return c;
	}

	/** Bruit fractal (-1..1) : trois octaves, pour des parois qui ondulent à plusieurs échelles. */
	private static double fbm(double x, double y, double z) {
		return (value3(x, y, z) - 0.5) * 1.2 + (value3(x * 2.1 + 17, y * 2.1, z * 2.1) - 0.5) * 0.6 + (value3(x * 4.3, y * 4.3 + 9, z * 4.3) - 0.5) * 0.3;
	}

	// ------------------------------------------------------------------ forme du canyon

	double riverZ(int x) {
		return 10 * Math.sin(x / 37.0) + 6 * Math.sin(x / 13.0 + 1);
	}

	int bedY() {
		return y0 - 5;
	}

	/** Demi-largeur du canyon à la hauteur y (s'évase vers le haut, avec des replats en gradins). */
	double halfWidth(int x, int y) {
		double w0 = 8 + 4 * Math.sin(x / 23.0) + 2 * Math.sin(x / 9.0);
		double h = y - bedY();
		// Quelques replats irréguliers (pas d'escalier régulier : la hauteur des gradins varie avec x).
		double step = 10 + 3 * Math.sin(x / 31.0);
		double terrace = 1.6 * Math.floor(h / step);
		return w0 + h * 0.32 + terrace;
	}

	/** Hauteur du plateau, qui redescend au terrain naturel sur les bords de la zone. */
	int plateau(int x, int z, int ground) {
		double hill = y0 + 30 + 6 * (value3(x / 40.0, 3, z / 40.0) - 0.5) * 2;
		double ex = Math.min(x, LEN - 1 - x) / 28.0, ez = (HALF_W - Math.abs(z)) / 22.0;
		double f = smooth(Math.max(0, Math.min(1, Math.min(ex, ez))));
		return (int) Math.round(ground + (hill - ground) * f);
	}

	boolean solidAt(int x, int y, int z, int topY) {
		if (y > topY) return false;
		if (y < bedY()) return true;
		double d = Math.abs(z - riverZ(x));
		double wobble = 5.5 * fbm(x / 11.0, y / 8.0, z / 11.0);
		return d > halfWidth(x, y) + wobble;
	}

	// ------------------------------------------------------------------ matières

	/** Bancs de roche inclinés : épaisseurs variables, quelques bandes claires (calcite) ou rosées (granite). */
	BlockState rock(int x, int y, int z) {
		double warp = y + 3 * Math.sin(x / 29.0) + 2 * Math.sin(z / 17.0) + fbm(x / 20.0, y / 20.0, z / 20.0) * 2;
		int band = (int) Math.floor(warp / 4.0);
		double h = hash(band, 77, 5);
		if (y < bedY() + 4) return (hash(x, y, z) < 0.5 ? Blocks.DEEPSLATE : Blocks.COBBLED_DEEPSLATE).defaultBlockState();
		// Bancs cohérents, peu de couleurs vives (la calcite blanche lit comme de la neige : rare et fine).
		Block b = h < 0.42 ? Blocks.STONE : h < 0.64 ? Blocks.ANDESITE : h < 0.80 ? Blocks.TUFF : h < 0.86 ? Blocks.GRANITE : h < 0.88 ? Blocks.CALCITE
				: h < 0.95 ? Blocks.DRIPSTONE_BLOCK : Blocks.STONE;
		// Grain de la roche : de rares blocs voisins dans le même banc.
		if (hash(x, y, z) < 0.06) b = b == Blocks.STONE ? Blocks.ANDESITE : Blocks.STONE;
		return b.defaultBlockState();
	}

	// ------------------------------------------------------------------ construction

	private void set(int x, int y, int z, BlockState s) {
		level.setBlock(new BlockPos(ox + x, y, oz + z), s, FLAGS);
	}

	private void set(int x, int y, int z, Block b) {
		set(x, y, z, b.defaultBlockState());
	}

	private BlockState get(int x, int y, int z) {
		return level.getBlockState(new BlockPos(ox + x, y, oz + z));
	}

	private boolean air(int x, int y, int z) {
		return get(x, y, z).isAir();
	}

	/** Construit tout et renvoie des points de vue pour les captures (x, y, z, lacet, tangage). */
	public static List<double[]> build(ServerLevel level, int x, int z) {
		for (int cx = (x - 8) >> 4; cx <= (x + LEN + 8) >> 4; cx++)
			for (int cz = (z - HALF_W - 8) >> 4; cz <= (z + HALF_W + 8) >> 4; cz++) level.getChunk(cx, cz);
		int y0 = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + LEN / 2, z);
		y0 = Math.max(level.getSeaLevel() + 4, Math.min(y0, level.getSeaLevel() + 20));
		Landscape l = new Landscape(level, x, z, y0);
		l.terrain();
		l.river();
		l.cliffDetail();
		l.plateauLife();
		int caveX = 58;
		l.cave(caveX);
		l.waterfall(118);
		l.bridge(172);
		l.village(200);
		List<double[]> views = new ArrayList<>();
		views.add(l.view(-24, l.bedY() + 34, (int) l.riverZ(0), 110, l.bedY() + 6, (int) l.riverZ(110)));
		views.add(l.view(20, l.bedY() + 3, (int) l.riverZ(20), 90, l.bedY() + 14, (int) l.riverZ(90)));
		int wfz = (int) (l.riverZ(118) - l.halfWidth(118, y0 + 20));
		views.add(l.view(104, l.bedY() + 6, (int) l.riverZ(104) + 6, 118, y0 + 12, wfz));
		int cz = (int) (l.riverZ(caveX) + l.halfWidth(caveX, l.bedY() + 8));
		views.add(l.view(caveX - 4, l.bedY() + 9, cz - 12, caveX, l.bedY() + 8, cz + 6));
		views.add(l.view(caveX - 10, l.bedY() + 12, cz + 22, caveX + 10, l.bedY() + 5, cz + 36));
		views.add(l.view(150, l.bedY() + 4, (int) l.riverZ(150), 172, l.bedY() + 20, (int) l.riverZ(172)));
		views.add(l.view(185, y0 + 48, -40, 205, y0 + 30, -20));
		return views;
	}

	private double[] view(int x, int y, int z, int tx, int ty, int tz) {
		double dx = tx - x, dy = ty - y, dz = tz - z;
		double yaw = Math.toDegrees(Math.atan2(-dx, dz)), pitch = -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
		return new double[]{ox + x + 0.5, y, oz + z + 0.5, yaw, pitch};
	}

	/** Roche, sol, vide : sculpte tout le volume colonne par colonne. */
	private void terrain() {
		for (int x = 0; x < LEN; x++) {
			for (int z = -HALF_W; z <= HALF_W; z++) {
				int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ox + x, oz + z) - 1;
				int pt = plateau(x, z, ground);
				int hi = Math.max(pt, ground) + 18;
				int surface = Integer.MIN_VALUE;
				for (int y = hi; y >= bedY() - 6; y--) {
					boolean solid = solidAt(x, y, z, pt);
					if (!solid) {
						if (!air(x, y, z)) set(x, y, z, Blocks.AIR);
						continue;
					}
					if (surface == Integer.MIN_VALUE) surface = y;
					int depth = surface - y;
					boolean exposedBelow = !solidAt(x, y - 1, z, pt);
					boolean exposedSide = !solidAt(x + 1, y, z, pt) || !solidAt(x - 1, y, z, pt) || !solidAt(x, y, z + 1, pt) || !solidAt(x, y, z - 1, pt);
					BlockState st;
					// Sol : herbe puis terre sur les replats ; roche nue sur les parois.
					if (depth == 0 && y >= bedY() + 3) st = hash(x, y, z) < 0.12 ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState();
					// La terre ne se voit jamais sur une paroi : sous un replat, la face reste en roche.
					else if (depth <= 2 && y >= bedY() + 3 && !exposedBelow && !exposedSide) st = Blocks.DIRT.defaultBlockState();
					else if (exposedBelow) st = (hash(x, y, z) < 0.6 ? Blocks.COBBLED_DEEPSLATE : Blocks.DEEPSLATE).defaultBlockState(); // dessous des surplombs : plus sombre
					else st = rock(x, y, z);
					set(x, y, z, st);
					if (depth > 4 && y < bedY() - 2) break;
				}
				top[x][z + HALF_W] = surface;
			}
		}
	}

	/** Rivière : eau sur un lit de sable et de graviers, berges érodées. */
	private void river() {
		for (int x = 0; x < LEN; x++) {
			double rz = riverZ(x);
			for (int z = -HALF_W; z <= HALF_W; z++) {
				double d = Math.abs(z - rz);
				double w = halfWidth(x, bedY()) + 5.5 * fbm(x / 11.0, bedY() / 8.0, z / 11.0);
				if (d > w + 2) continue;
				int bed = bedY() - (d < w * 0.5 ? 2 : 1);
				set(x, bed - 1, z, hash(x, 3, z) < 0.5 ? Blocks.GRAVEL : Blocks.SAND);
				for (int y = bed; y <= bedY() + 1; y++) if (d <= w) set(x, y, z, Blocks.WATER);
				if (d > w && d <= w + 2 && air(x, bedY() + 2, z)) {
					// Berge : sable, gravier et terre grossière, quelques herbes et roseaux.
					set(x, bedY() + 1, z, hash(x, 4, z) < 0.4 ? Blocks.COARSE_DIRT : hash(x, 4, z) < 0.7 ? Blocks.GRAVEL : Blocks.SAND);
					if (hash(x, 5, z) < 0.25) set(x, bedY() + 2, z, Blocks.SHORT_GRASS);
				}
			}
		}
	}

	/** Parois : coulures verticales, mousse sur les replats, racines et lianes sous les surplombs, filons. */
	private void cliffDetail() {
		for (int x = 0; x < LEN; x++) {
			for (int z = -HALF_W; z <= HALF_W; z++) {
				boolean streak = hash(x, 91, z) < 0.06;
				int t = top[x][z + HALF_W];
				for (int y = bedY() + 2; y <= t; y++) {
					BlockState s = get(x, y, z);
					if (s.isAir() || s.is(Blocks.WATER)) continue;
					boolean face = air(x + 1, y, z) || air(x - 1, y, z) || air(x, y, z + 1) || air(x, y, z - 1);
					if (!face) continue;
					double n = hash(x, y, z);
					if (streak && !s.is(Blocks.GRASS_BLOCK)) set(x, y, z, n < 0.5 ? Blocks.DRIPSTONE_BLOCK : Blocks.TUFF);
					else if (air(x, y + 1, z) && !s.is(Blocks.GRASS_BLOCK) && n < 0.55) {
						// Petit replat sur la paroi : la végétation s'y accroche.
						set(x, y, z, n < 0.3 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK);
						if (n < 0.12) set(x, y + 1, z, Blocks.FERN);
						else if (n < 0.2) set(x, y + 1, z, Blocks.MOSS_CARPET);
					} else if (n < 0.03) set(x, y, z, y < y0 ? Blocks.DEEPSLATE_IRON_ORE : Blocks.COPPER_ORE);
					else if (n > 0.93 && y > y0) set(x, y, z, Blocks.MOSSY_COBBLESTONE);
					if (air(x, y - 1, z) && hash(x, y, 13) < 0.25 && y > y0) set(x, y - 1, z, y > t - 4 ? Blocks.HANGING_ROOTS : Blocks.CAVE_VINES_PLANT);
				}
			}
		}
	}

	/** Plateau : sapins faits main, rochers moussus, fougères. */
	private void plateauLife() {
		for (int x = 4; x < LEN - 4; x += 1) {
			for (int z = -HALF_W + 4; z <= HALF_W - 4; z++) {
				int t = top[x][z + HALF_W];
				if (t <= y0 + 4 || !get(x, t, z).is(Blocks.GRASS_BLOCK)) continue;
				if (Math.abs(z - riverZ(x)) < halfWidth(x, t) + 7) continue;
				double n = hash(x, 50, z);
				// Arbres custom : épicéas de tailles variées, quelques bouleaux en lisière.
				if (n < 0.012) Trees.grow(level, ox + x, t + 1, oz + z, n < 0.003 ? Trees.Kind.BOULEAU : Trees.Kind.EPICEA, n < 0.006 ? 2 : n < 0.009 ? 1 : 0, (long) x * 7919 + z);
				else if (n < 0.016) boulder(x, t, z, 1.6 + r.nextDouble() * 1.6);
				else if (n < 0.09) set(x, t + 1, z, n < 0.05 ? Blocks.SHORT_GRASS : Blocks.FERN);
			}
		}
	}

	private void spruce(int x, int y, int z, int h) {
		for (int k = 0; k < h; k++) set(x, y + k, z, Blocks.SPRUCE_LOG);
		for (int k = 2; k <= h + 1; k++) {
			double rad = (h + 2 - k) * 0.42 + (k % 2 == 0 ? 0.6 : 0);
			int R = (int) Math.ceil(rad);
			for (int dx = -R; dx <= R; dx++)
				for (int dz = -R; dz <= R; dz++) {
					if (dx == 0 && dz == 0 && k < h) continue;
					if (dx * dx + dz * dz > rad * rad + 0.3) continue;
					if (air(x + dx, y + k, z + dz)) set(x + dx, y + k, z + dz, Blocks.SPRUCE_LEAVES.defaultBlockState()
							.setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
				}
		}
	}

	private void boulder(int x, int y, int z, double rad) {
		int R = (int) Math.ceil(rad) + 1;
		for (int dx = -R; dx <= R; dx++)
			for (int dy = -1; dy <= R; dy++)
				for (int dz = -R; dz <= R; dz++) {
					double d = Math.sqrt(dx * dx + dy * dy * 1.6 + dz * dz) + (hash(x + dx, y + dy, z + dz) - 0.5) * 0.9;
					if (d > rad) continue;
					set(x + dx, y + dy, z + dz, dy >= R - 1 || hash(x + dx, y + dy + 1, z + dz) < 0.3 ? Blocks.MOSSY_COBBLESTONE : Blocks.ANDESITE);
				}
	}

	// ------------------------------------------------------------------ grotte

	/** Pose une propriété par son nom (l'épaisseur des concrétions a changé de classe selon les versions). */
	static BlockState withProp(BlockState s, String name, String value) {
		for (net.minecraft.world.level.block.state.properties.Property<?> p : s.getProperties()) if (p.getName().equals(name)) return setRaw(s, p, value);
		return s;
	}

	private static <T extends Comparable<T>> BlockState setRaw(BlockState s, net.minecraft.world.level.block.state.properties.Property<T> p, String v) {
		return p.getValue(v).map(val -> s.setValue(p, val)).orElse(s);
	}

	/** Concrétion : base épaisse, milieu, tronc, pointe (stalactite effilée vers le bas, stalagmite vers le haut). */
	private void dripstone(int x, int y, int z, int len, boolean down) {
		Direction dir = down ? Direction.DOWN : Direction.UP;
		for (int k = 0; k < len; k++) {
			String th = k == len - 1 ? "tip" : k == len - 2 ? "frustum" : k == 0 ? "base" : "middle";
			int yy = down ? y - k : y + k;
			if (!air(x, yy, z)) return;
			set(x, yy, z, withProp(Blocks.POINTED_DRIPSTONE.defaultBlockState().setValue(PointedDripstoneBlock.TIP_DIRECTION, dir), "thickness", th));
		}
	}

	/**
	 * Grotte creusée dans la falaise nord : entrée irrégulière qui se fond dans la paroi, grande salle aux parois
	 * bruitées, plafond hérissé de stalactites, stalagmites trapues (base en bloc de concrétion), lac souterrain,
	 * mousse, lichen, filons et une petite géode.
	 */
	private void cave(int cx) {
		int base = bedY() + 2;
		int wall = (int) Math.round(riverZ(cx) + halfWidth(cx, base + 4));
		// La salle est creusée loin derrière la paroi et sous le plateau, pour garder un vrai plafond rocheux.
		int ccz = wall + 30, ccy = base + 8;
		double RX = 18, RY = 9, RZ = 13;
		int minY = Integer.MAX_VALUE;
		for (int dx = -26; dx <= 26; dx++)
			for (int dz = -24; dz <= 22; dz++)
				for (int dy = -12; dy <= 14; dy++) {
					int x = cx + dx, y = ccy + dy, z = ccz + dz;
					double e = Math.sqrt(dx * dx / (RX * RX) + dy * dy / (RY * RY) + dz * dz / (RZ * RZ));
					// Tunnel d'entrée : ellipse qui rejoint la paroi, bord déchiqueté.
					double tz = (z - wall) / 22.0;
					boolean tunnel = z <= ccz - 8 && z >= wall - 3 && Math.sqrt(dx * dx / 36.0 + (y - (base + 4)) * (y - (base + 4)) / 25.0) < 1 + 0.25 * fbm(x / 5.0, y / 5.0, z / 5.0) - tz * 0.1;
					if (e + 0.35 * fbm(x / 9.0, y / 7.0, z / 9.0) < 1 || tunnel) {
						if (y < base) continue;
						set(x, y, z, Blocks.AIR);
						minY = Math.min(minY, y);
					}
				}
		// Habillage des parois, du sol et du plafond.
		for (int dx = -28; dx <= 28; dx++)
			for (int dz = -26; dz <= 24; dz++)
				for (int dy = -13; dy <= 16; dy++) {
					int x = cx + dx, y = ccy + dy, z = ccz + dz;
					if (z < wall - 2) continue;
					BlockState s = get(x, y, z);
					if (s.isAir() || s.is(Blocks.WATER)) continue;
					boolean up = air(x, y + 1, z), down = air(x, y - 1, z);
					boolean side = air(x + 1, y, z) || air(x - 1, y, z) || air(x, y, z + 1) || air(x, y, z - 1);
					if (!up && !down && !side) continue;
					double n = hash(x, y, z);
					if (up) set(x, y, z, n < 0.35 ? Blocks.MOSS_BLOCK : n < 0.55 ? Blocks.GRAVEL : n < 0.7 ? Blocks.CLAY : Blocks.STONE);
					else if (down) set(x, y, z, n < 0.4 ? Blocks.DRIPSTONE_BLOCK : rock(x, y, z).getBlock());
					else set(x, y, z, n < 0.04 ? Blocks.DEEPSLATE_COPPER_ORE : n < 0.07 ? Blocks.DEEPSLATE_COAL_ORE : n < 0.25 ? Blocks.TUFF : rock(x, y, z).getBlock());
				}
		// Lac au point bas, stalactites et stalagmites, lumière naturelle (lichen lumineux, fleurs de spores).
		for (int dx = -24; dx <= 24; dx++)
			for (int dz = -22; dz <= 20; dz++) {
				int x = cx + dx, z = ccz + dz;
				for (int y = ccy + 14; y >= base - 1; y--) {
					if (!air(x, y, z)) continue;
					if (!air(x, y + 1, z) && hash(x, y, z) < 0.09) {
						dripstone(x, y, z, 1 + (int) (hash(x, 1, z) * 6), true);
						if (hash(x, 2, z) < 0.15) set(x, y, z, Blocks.SPORE_BLOSSOM);
					}
					if (!air(x, y - 1, z) && !get(x, y - 1, z).is(Blocks.WATER)) {
						if (y <= minY + 1 && Math.abs(dx) < 12 && Math.abs(dz) < 9) {
							set(x, y, z, Blocks.WATER);
							continue;
						}
						double n = hash(x, 3, z);
						if (n < 0.04) {
							// Stalagmite trapue : socle en bloc de concrétion, pointe courte.
							set(x, y, z, Blocks.DRIPSTONE_BLOCK);
							if (n < 0.02) set(x, y + 1, z, Blocks.DRIPSTONE_BLOCK);
							dripstone(x, y + (n < 0.02 ? 2 : 1), z, 1 + (int) (hash(x, 4, z) * 3), false);
						} else if (n < 0.08) set(x, y, z, Blocks.MOSS_CARPET);
						else if (n < 0.095) set(x, y, z, Blocks.AZALEA);
						else if (n < 0.11) set(x, y, z, Blocks.GLOW_LICHEN.defaultBlockState()
								.setValue(net.minecraft.world.level.block.MultifaceBlock.getFaceProperty(Direction.DOWN), true));
					}
				}
			}
		// Lumières discrètes : quelques blocs lumineux incrustés (lichen lumineux) dans les parois.
		for (int k = 0; k < 40; k++) {
			int x = cx + r.nextInt(44) - 22, y = base + 2 + r.nextInt(14), z = ccz + r.nextInt(36) - 18;
			if (air(x, y, z)) continue;
			for (Direction d : Direction.values()) {
				if (air(x + d.getStepX(), y + d.getStepY(), z + d.getStepZ())) {
					set(x + d.getStepX(), y + d.getStepY(), z + d.getStepZ(), Blocks.GLOW_LICHEN.defaultBlockState()
							.setValue(net.minecraft.world.level.block.MultifaceBlock.getFaceProperty(d.getOpposite()), true));
					break;
				}
			}
		}
		// Géode dans la paroi du fond.
		int gx = cx + 16, gy = ccy + 2, gz = ccz + 14;
		if (air(gx, gy, gz)) gx += 4;
		for (int dx = -3; dx <= 3; dx++)
			for (int dy = -3; dy <= 3; dy++)
				for (int dz = -3; dz <= 3; dz++) {
					double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
					if (d > 3.4) continue;
					BlockState cur = get(gx + dx, gy + dy, gz + dz);
					if (cur.isAir()) continue; // la géode reste dans la roche, visible seulement par une fissure
					if (d > 2.6) set(gx + dx, gy + dy, gz + dz, Blocks.SMOOTH_BASALT);
					else if (d > 1.8) set(gx + dx, gy + dy, gz + dz, Blocks.CALCITE);
					else if (d > 1.0) set(gx + dx, gy + dy, gz + dz, hash(dx, dy, dz) < 0.3 ? Blocks.BUDDING_AMETHYST : Blocks.AMETHYST_BLOCK);
					else set(gx + dx, gy + dy, gz + dz, Blocks.AMETHYST_CLUSTER);
				}
		// Un ancien campement d'explorateur : histoire du lieu.
		int fx = cx - 6, fz = ccz - 4;
		int fy = firstAir(fx, fz, base, ccy + 6);
		if (fy > 0) {
			set(fx, fy, fz, Blocks.CAMPFIRE.defaultBlockState().setValue(net.minecraft.world.level.block.CampfireBlock.LIT, false));
			set(fx + 2, fy, fz, Blocks.BARREL);
			Stash.fill(level, new BlockPos(fx + 2, fy, fz), Stash.Theme.EXPLORATEUR, 1f);
			set(fx + 2, fy + 1, fz, Blocks.LANTERN);
			set(fx - 2, fy, fz + 1, Blocks.SKELETON_SKULL);
		}
	}

	private int firstAir(int x, int z, int from, int to) {
		for (int y = from; y <= to; y++) if (air(x, y, z) && !air(x, y - 1, z) && !get(x, y - 1, z).is(Blocks.WATER)) return y;
		return -1;
	}

	// ------------------------------------------------------------------ cascade

	private void waterfall(int x) {
		int dir = -1; // depuis le plateau sud
		double edge = riverZ(x) - halfWidth(x, y0 + 20);
		for (int z = (int) edge - 1; z >= -HALF_W + 8; z--) {
			int t = top[x][z + HALF_W];
			if (t < y0) break;
			for (int dx = -1; dx <= 1; dx++) {
				set(x + dx, t - 1, z, hash(x + dx, 7, z) < 0.5 ? Blocks.GRAVEL : Blocks.STONE);
				set(x + dx, t, z, Blocks.AIR);
				set(x + dx, t + 1, z, Blocks.AIR);
				// Les sources d'eau sont posées avec mise à jour : l'eau s'écoule vraiment jusqu'au bord, puis tombe.
				level.setBlock(new BlockPos(ox + x + dx, t, oz + z), Blocks.WATER.defaultBlockState(), 3);
				if (Math.abs(dx) == 1 && hash(x, 8, z) < 0.3) set(x + dx * 2, t + 1, z, Blocks.FERN);
			}
		}
	}

	// ------------------------------------------------------------------ pont

	/** Pont de pierre à arches en plein cintre : piles avec avant-becs, tympans, tablier pavé, parapets et lanternes. */
	private void bridge(int x) {
		double rz = riverZ(x);
		int deck = y0 + 22;
		int za = (int) Math.floor(rz - halfWidth(x, deck) - 6), zb = (int) Math.ceil(rz + halfWidth(x, deck) + 6);
		int span = 12;
		Block[] pal = {Blocks.MOSSY_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.STONE_BRICKS};
		for (int z = za; z <= zb; z++) {
			int rel = Math.floorMod(z - za, span);
			boolean pier = rel < 2;
			double m = rel - span / 2.0;
			double R = span / 2.0 - 1;
			int soffit = pier ? bedY() - 2 : deck - 1 - (int) Math.round(Math.sqrt(Math.max(0, R * R - m * m)));
			for (int dx = -3; dx <= 3; dx++) {
				boolean deckWidth = Math.abs(dx) <= 2;
				if (deckWidth) {
					for (int y = Math.max(soffit, bedY() - 2); y <= deck; y++) {
						if (!solidAt(x + dx, y, z, Integer.MAX_VALUE) || y >= soffit) {
							double t = (y - bedY()) / (double) (deck - bedY());
							set(x + dx, y, z, y == deck ? (Math.abs(dx) == 2 ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState())
									: BuildKit.grad(pal, ox + x + dx, y, oz + z, t, 1.6));
						}
					}
					// Rouleau de l'arc (voussoirs) dans une pierre plus claire, clé au sommet.
					if (!pier && soffit > bedY()) set(x + dx, soffit, z, Math.abs(m) < 1 ? Blocks.CHISELED_STONE_BRICKS : Blocks.POLISHED_ANDESITE);
					for (int y = deck + 1; y <= deck + 4; y++) set(x + dx, y, z, Blocks.AIR);
				}
				if (Math.abs(dx) == 3) {
					// Parapet en muret, corniche en escaliers dessous.
					set(x + dx, deck, z, BuildKit.stair(Blocks.STONE_BRICK_STAIRS, dx < 0 ? Direction.EAST : Direction.WEST, true));
					set(x + (dx < 0 ? -2 : 2), deck + 1, z, rel == 0 ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.STONE_BRICK_WALL.defaultBlockState());
					if (rel == 0) set(x + (dx < 0 ? -2 : 2), deck + 2, z, Blocks.LANTERN);
				}
			}
			// Avant-becs : les piles sont pointues côté amont (vers l'ouest) pour fendre le courant.
			if (pier) for (int y = bedY() - 2; y < deck - 4; y++) {
				set(x - 3, y, z, Blocks.STONE_BRICKS);
				set(x - 4, y, z, BuildKit.stair(Blocks.STONE_BRICK_STAIRS, Direction.EAST, false));
				set(x + 3, y, z, Blocks.STONE_BRICKS);
			}
		}
	}

	// ------------------------------------------------------------------ village du pont

	private void village(int x) {
		double rz = riverZ(x);
		int zEdge = (int) Math.floor(rz - halfWidth(x, y0 + 26)) - 14;
		Showcase.towerAt(level, ox + x + 8, oz + zEdge - 8);
		Showcase.houseAt(level, ox + x - 14, oz + zEdge - 4);
		Showcase.houseAt(level, ox + x - 6, oz + zEdge - 26);
		Showcase.pathAt(level, ox + x - 14, oz + zEdge + 4, ox + 172, oz + (int) Math.floor(riverZ(172) - halfWidth(172, y0 + 22)) - 6);
	}
}
