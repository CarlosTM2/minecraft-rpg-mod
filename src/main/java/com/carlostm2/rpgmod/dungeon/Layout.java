package com.carlostm2.rpgmod.dungeon;

import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Plan d'un donjon : de grandes salles reliées par des couloirs qui tournent (le chemin serpente vers l'est, le nord
 * et le sud), plus des salles d'épreuve facultatives (parcours, mini-jeux) greffées sur le côté. Le plan est tiré
 * d'une graine fixe par donjon : chaque donjon a toujours la même carte, comme un donjon « dessiné ».
 */
final class Layout {
	/** Boîte murs compris : murs en x0 / x1 / z0 / z1, intérieur entre les deux. */
	record Box(int x0, int z0, int sx, int sz, int h) {
		int x1() {
			return x0 + sx - 1;
		}

		int z1() {
			return z0 + sz - 1;
		}

		int cx() {
			return x0 + sx / 2;
		}

		int cz() {
			return z0 + sz / 2;
		}

		boolean overlaps(Box o, int m) {
			return x0 - m <= o.x1() && x1() + m >= o.x0 && z0 - m <= o.z1() && z1() + m >= o.z0;
		}

		/** Point à l'intérieur (à {@code margin} blocs des murs au moins). */
		boolean inside(double x, double z, double margin) {
			return x >= x0 + 1 + margin && x < x1() - margin && z >= z0 + 1 + margin && z < z1() - margin;
		}
	}

	enum Dir {
		E(1, 0), W(-1, 0), N(0, -1), S(0, 1);
		final int dx, dz;

		Dir(int dx, int dz) {
			this.dx = dx;
			this.dz = dz;
		}

		Dir opposite() {
			return switch (this) {
				case E -> W;
				case W -> E;
				case N -> S;
				case S -> N;
			};
		}
	}

	/** Couloir : cases de la ligne centrale, de la porte de la salle A (sur son mur) à celle de la salle B. */
	record Corridor(List<int[]> cells, Dir out, int from, int to) {
	}

	enum TrialKind {PARCOURS, MEMOIRE, ORBES}

	/** Salle d'épreuve facultative, reliée à la salle {@code from}. */
	record Trial(Box box, TrialKind kind, Dir side, int from, Corridor corridor) {
	}

	final List<Box> rooms = new ArrayList<>();
	final List<Corridor> corridors = new ArrayList<>();
	final List<Trial> trials = new ArrayList<>();
	int minX, maxX, minZ, maxZ;

	private final List<Box> taken = new ArrayList<>();
	private final BlockPos origin;

	private Layout(BlockPos origin) {
		this.origin = origin;
	}

	static Layout generate(String id, int roomCount, BlockPos origin) {
		Layout l = new Layout(origin);
		Random r = new Random(id.hashCode() * 31L + 17);
		int oz = origin.getZ();
		// Hall d'entrée.
		Box first = new Box(origin.getX(), oz - 8, 17, 17, 7);
		l.add(first);
		Dir last = Dir.E;
		for (int i = 1; i <= roomCount; i++) {
			boolean boss = i == roomCount;
			int sx = boss ? 31 : 19 + 2 * r.nextInt(4), sz = boss ? 31 : 19 + 2 * r.nextInt(4);
			int h = boss ? 13 : 8 + r.nextInt(4);
			Box prev = l.rooms.get(i - 1);
			Box placed = null;
			Corridor cor = null;
			List<Dir> tries = new ArrayList<>(List.of(Dir.E, Dir.N, Dir.S));
			// On évite de repartir deux fois de suite vers le nord ou le sud : le chemin serpente.
			java.util.Collections.shuffle(tries, r);
			if (last != Dir.E) {
				tries.remove(Dir.E);
				tries.add(0, Dir.E);
				tries.remove(last);
			}
			for (int attempt = 0; attempt < 6 && placed == null; attempt++) {
				for (Dir d : tries) {
					int gap = 6 + r.nextInt(5) + attempt * 3, lateral = r.nextInt(9) - 4;
					Box b = l.next(prev, d, sx, sz, h, gap, lateral);
					if (l.fits(b, 3)) {
						Corridor c = l.corridor(prev, b, d, i - 1, i, lateral);
						if (l.crosses(c, prev)) continue;
						placed = b;
						cor = c;
						last = d;
						break;
					}
				}
			}
			if (placed == null) {
				// Secours : tout droit vers l'est, loin.
				placed = l.next(prev, Dir.E, sx, sz, h, 14, 0);
				cor = l.corridor(prev, placed, Dir.E, i - 1, i, 0);
				last = Dir.E;
			}
			l.add(placed);
			l.corridors.add(cor);
			for (int[] c : cor.cells()) l.taken.add(new Box(c[0] - 2, c[1] - 2, 5, 5, 5));
		}
		// Épreuves facultatives : une près du début, une vers le milieu du donjon.
		TrialKind[] kinds = TrialKind.values();
		int k0 = Math.floorMod(id.hashCode(), kinds.length);
		int[] at = roomCount >= 4 ? new int[]{1, roomCount - 2} : new int[]{0, 2};
		for (int n = 0; n < at.length; n++) {
			TrialKind kind = n == 0 ? TrialKind.PARCOURS : kinds[1 + Math.floorMod(k0 + n, kinds.length - 1)];
			l.trial(at[n], kind, r);
		}
		l.minX = Integer.MAX_VALUE;
		l.minZ = Integer.MAX_VALUE;
		l.maxX = Integer.MIN_VALUE;
		l.maxZ = Integer.MIN_VALUE;
		for (Box b : l.taken) {
			l.minX = Math.min(l.minX, b.x0());
			l.minZ = Math.min(l.minZ, b.z0());
			l.maxX = Math.max(l.maxX, b.x1());
			l.maxZ = Math.max(l.maxZ, b.z1());
		}
		return l;
	}

	private void add(Box b) {
		rooms.add(b);
		taken.add(b);
	}

	/** La zone d'une instance : 380 blocs vers l'est depuis l'origine, ±170 en z. */
	private boolean fits(Box b, int margin) {
		if (b.x0() < origin.getX() - 4 || b.x1() > origin.getX() + 375) return false;
		if (b.z0() < origin.getZ() - 170 || b.z1() > origin.getZ() + 170) return false;
		for (Box t : taken) if (t.overlaps(b, margin)) return false;
		return true;
	}

	/** Vrai si le couloir passe dans une salle déjà posée (autre que celle d'où il part). */
	private boolean crosses(Corridor c, Box from) {
		for (int[] cell : c.cells()) {
			for (Box t : taken) {
				if (t == from || t.sx() == 5) continue;
				if (cell[0] >= t.x0() - 2 && cell[0] <= t.x1() + 2 && cell[1] >= t.z0() - 2 && cell[1] <= t.z1() + 2) return true;
			}
		}
		return false;
	}

	private Box next(Box prev, Dir d, int sx, int sz, int h, int gap, int lateral) {
		return switch (d) {
			case E -> new Box(prev.x1() + gap + 1, prev.cz() + lateral - sz / 2, sx, sz, h);
			case W -> new Box(prev.x0() - gap - sx, prev.cz() + lateral - sz / 2, sx, sz, h);
			case N -> new Box(prev.cx() + lateral - sx / 2, prev.z0() - gap - sz, sx, sz, h);
			case S -> new Box(prev.cx() + lateral - sx / 2, prev.z1() + gap + 1, sx, sz, h);
		};
	}

	/** Ligne centrale du couloir : sortie du mur de A, moitié du trajet, décalage latéral, puis jusqu'au mur de B. */
	private Corridor corridor(Box a, Box b, Dir d, int from, int to, int lateral) {
		List<int[]> cells = new ArrayList<>();
		int x, z, ex, ez;
		if (d.dx != 0) {
			x = d == Dir.E ? a.x1() : a.x0();
			z = a.cz();
			ex = d == Dir.E ? b.x0() : b.x1();
			ez = b.cz();
			int mid = (x + ex) / 2;
			for (; x != mid; x += d.dx) cells.add(new int[]{x, z});
			int sz = Integer.signum(ez - z);
			for (; z != ez; z += sz) cells.add(new int[]{x, z});
			for (; x != ex + d.dx; x += d.dx) cells.add(new int[]{x, z});
		} else {
			x = a.cx();
			z = d == Dir.S ? a.z1() : a.z0();
			ex = b.cx();
			ez = d == Dir.S ? b.z0() : b.z1();
			int mid = (z + ez) / 2;
			for (; z != mid; z += d.dz) cells.add(new int[]{x, z});
			int sx = Integer.signum(ex - x);
			for (; x != ex; x += sx) cells.add(new int[]{x, z});
			for (; z != ez + d.dz; z += d.dz) cells.add(new int[]{x, z});
		}
		return new Corridor(cells, d, from, to);
	}

	private void trial(int roomIdx, TrialKind kind, Random r) {
		Box from = rooms.get(roomIdx);
		List<Dir> sides = new ArrayList<>(List.of(Dir.N, Dir.S, Dir.W, Dir.E));
		java.util.Collections.shuffle(sides, r);
		for (Dir side : sides) {
			boolean along = side.dz != 0; // salle longue dans la direction de la sortie
			int lng = kind == TrialKind.PARCOURS ? 33 : 21, shrt = kind == TrialKind.PARCOURS ? 13 : 21;
			int sx = along ? shrt : lng, sz = along ? lng : shrt;
			Box b = next(from, side, sx, sz, kind == TrialKind.PARCOURS ? 12 : 9, 5, 0);
			if (!fits(b, 3)) continue;
			// La porte de la salle d'origine ne doit pas tomber sur un couloir existant.
			Corridor cor = corridor(from, b, side, roomIdx, -1, 0);
			boolean clash = false;
			for (Corridor c : corridors) {
				for (int[] cell : c.cells()) {
					for (int[] mine : cor.cells()) if (Math.abs(cell[0] - mine[0]) <= 4 && Math.abs(cell[1] - mine[1]) <= 4) clash = true;
				}
			}
			if (clash) continue;
			taken.add(b);
			for (int[] c : cor.cells()) taken.add(new Box(c[0] - 2, c[1] - 2, 5, 5, 5));
			trials.add(new Trial(b, kind, side, roomIdx, cor));
			return;
		}
	}
}
