package com.carlostm2.rpgmod.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Décoration intérieure générique. On lui donne le volume d'air d'une pièce (déjà construite) et un type ; elle lit les
 * murs réels (portes, fenêtres, ouvertures) et meuble seulement contre les murs pleins, sans boucher les passages :
 * <ul>
 * <li>sol marqueté en « tapis » (bordure sombre, centre clair) et poutres apparentes au plafond ;</li>
 * <li>un coin par fonction (foyer, table et chaises, rangement, couchage) selon le type de pièce ;</li>
 * <li>meubles « suggérés » : chaise = escalier tourné vers la table, table = dalle haute, lit de paille contre le mur ;</li>
 * <li>éclairage varié : lustre (chaîne + lanterne) au centre, bougies sur les tables et les tonneaux ;</li>
 * <li>petits objets avec retenue : pots décorés et fleurs en pot dans les coins, étagères murales.</li>
 * </ul>
 */
public final class Interiors {
	private Interiors() {
	}

	public enum Kind { MAISON, CHAMBRE, TAVERNE, FORGE, BIBLIOTHEQUE, BOUTIQUE }

	/** Bois de la pièce : planches, escalier (chaises), dalle (tables), étagère murale, rondin écorcé (poutres). */
	public record Wood(Block planks, Block dark, Block stairs, Block slab, Block shelf, Block beam, Block trapdoor, Block fence) {
		public static final Wood SPRUCE = new Wood(Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_PLANKS, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_SLAB, Blocks.SPRUCE_SHELF, Blocks.STRIPPED_SPRUCE_LOG,
				Blocks.SPRUCE_TRAPDOOR, Blocks.SPRUCE_FENCE);
		public static final Wood OAK = new Wood(Blocks.OAK_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.OAK_STAIRS, Blocks.OAK_SLAB, Blocks.OAK_SHELF, Blocks.STRIPPED_OAK_LOG,
				Blocks.OAK_TRAPDOOR, Blocks.OAK_FENCE);
		public static final Wood DARK = new Wood(Blocks.DARK_OAK_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB, Blocks.DARK_OAK_SHELF, Blocks.STRIPPED_DARK_OAK_LOG,
				Blocks.DARK_OAK_TRAPDOOR, Blocks.DARK_OAK_FENCE);
	}

	/** Une place libre contre un mur : la case d'air, la direction du mur (vers l'extérieur), et si le mur est plein sur 2 de haut. */
	private record Spot(BlockPos pos, Direction out, boolean tall, boolean corner) {
	}

	private static final class Room {
		final ServerLevel l;
		final int x0, y, z0, x1, z1, h;
		final Wood w;
		final Random r;
		Stash.Theme theme = Stash.Theme.MAISON;
		final Set<BlockPos> used = new HashSet<>();
		final Set<BlockPos> reserved = new HashSet<>();

		Room(ServerLevel l, int x0, int y, int z0, int x1, int z1, int h, Wood w, long seed) {
			this.l = l;
			this.x0 = x0;
			this.y = y;
			this.z0 = z0;
			this.x1 = x1;
			this.z1 = z1;
			this.h = h;
			this.w = w;
			this.r = new Random(seed);
		}

		BlockState get(BlockPos p) {
			return l.getBlockState(p);
		}

		void set(BlockPos p, BlockState s) {
			l.setBlock(p, s, 2);
			used.add(p.immutable());
		}

		boolean free(BlockPos p) {
			return !used.contains(p) && !reserved.contains(p) && get(p).isAir() && get(p.below()).isSolid();
		}

		/** Un mur « plein » : bloc solide qui n'est ni porte, ni vitre, ni barreaux. */
		boolean solidWall(BlockPos p) {
			BlockState s = get(p);
			Block b = s.getBlock();
			return s.isSolid() && s.canOcclude() && !(b instanceof DoorBlock) && !s.is(Blocks.LADDER);
		}

		boolean opening(BlockPos p) {
			BlockState s = get(p);
			// Une vitre n'est pas un passage ; un trou, une porte ou une échelle si.
			return s.isAir() || s.getBlock() instanceof DoorBlock || s.is(Blocks.LADDER);
		}
	}

	public static void furnish(ServerLevel l, int x0, int y, int z0, int x1, int z1, int h, Kind kind, Wood wood, long seed) {
		furnish(l, x0, y, z0, x1, z1, h, kind, wood, seed, true);
	}

	/** {@code under} : la pièce a un plancher au-dessus (un trou y est un accès à garder libre) ; false sous un toit. */
	public static void furnish(ServerLevel l, int x0, int y, int z0, int x1, int z1, int h, Kind kind, Wood wood, long seed, boolean under) {
		if (x1 - x0 < 2 || z1 - z0 < 2) return;
		Room rm = new Room(l, x0, y, z0, x1, z1, h, wood, seed);
		rm.theme = switch (kind) {
			case MAISON -> Stash.Theme.CUISINE;
			case CHAMBRE -> Stash.Theme.MAISON;
			case TAVERNE -> Stash.Theme.TAVERNE;
			case FORGE -> Stash.Theme.FORGE;
			case BIBLIOTHEQUE -> Stash.Theme.BIBLIOTHEQUE;
			case BOUTIQUE -> Stash.Theme.BOUTIQUE;
		};
		// 1. Passages : devant chaque ouverture (porte, trou, échelle) on garde un couloir libre jusqu'au centre.
		int mx = (x0 + x1) / 2, mz = (z0 + z1) / 2;
		List<Spot> spots = new ArrayList<>();
		for (int x = x0; x <= x1; x++)
			for (int z = z0; z <= z1; z++) {
				BlockPos p = new BlockPos(x, y, z);
				for (Direction d : Direction.Plane.HORIZONTAL) {
					BlockPos wp = p.relative(d);
					boolean border = x == x0 && d == Direction.WEST || x == x1 && d == Direction.EAST || z == z0 && d == Direction.NORTH || z == z1 && d == Direction.SOUTH;
					if (!border) continue;
					if (rm.opening(wp) || rm.get(p).is(Blocks.LADDER) || rm.get(p.above()).is(Blocks.LADDER)) reservePath(rm, p, mx, mz);
				}
				// Trou dans le plafond (accès à l'étage) : on garde la colonne libre.
				if (under && rm.get(new BlockPos(x, y + h, z)).isAir() || rm.get(p).is(Blocks.LADDER)) {
					rm.reserved.add(p);
					rm.reserved.add(p.above());
				}
			}
		for (int x = x0; x <= x1; x++)
			for (int z = z0; z <= z1; z++) {
				BlockPos p = new BlockPos(x, y, z);
				int n = 0;
				Direction out = null;
				for (Direction d : Direction.Plane.HORIZONTAL) {
					boolean border = x == x0 && d == Direction.WEST || x == x1 && d == Direction.EAST || z == z0 && d == Direction.NORTH || z == z1 && d == Direction.SOUTH;
					if (border && rm.solidWall(p.relative(d))) {
						n++;
						if (out == null) out = d;
					}
				}
				if (out == null || !rm.free(p)) continue;
				boolean tall = rm.solidWall(p.relative(out).above());
				spots.add(new Spot(p, out, tall, n >= 2));
			}
		java.util.Collections.shuffle(spots, rm.r);
		// Les coins d'abord pour les objets de coin, puis le reste.
		spots.sort((a, b) -> Boolean.compare(b.corner(), a.corner()));

		// 2. Sol marqueté et poutres.
		rug(rm);
		if (h >= 4) beams(rm);
		// 3. Le mobilier propre au type de pièce.
		switch (kind) {
			case MAISON -> {
				table(rm, mx, mz, true);
				place(rm, spots, 1, s -> hearth(rm, s));
				place(rm, spots, 1, s -> sofa(rm, s));
				place(rm, spots, 1, s -> cabinets(rm, s, 3));
				place(rm, spots, 1, s -> bed(rm, s));
				place(rm, spots, 3, s -> storage(rm, s));
				place(rm, spots, 2, s -> shelf(rm, s, true));
				place(rm, spots, 1, s -> single(rm, s, Blocks.CRAFTING_TABLE.defaultBlockState()));
				place(rm, spots, 1, s -> single(rm, s, facing(Blocks.SMOKER, s.out().getOpposite())));
				place(rm, spots, 2, s -> cornerPlant(rm, s));
			}
			case CHAMBRE -> {
				place(rm, spots, 2, s -> bed(rm, s));
				table(rm, mx, mz, false);
				place(rm, spots, 1, s -> lamp(rm, s));
				place(rm, spots, 1, s -> cabinets(rm, s, 2));
				place(rm, spots, 1, s -> single(rm, s, facing(Blocks.LECTERN, s.out().getOpposite())));
				place(rm, spots, 1, s -> single(rm, s, facing(Blocks.LOOM, s.out().getOpposite())));
				place(rm, spots, 2, s -> shelf(rm, s, true));
				place(rm, spots, 1, s -> storage(rm, s));
				place(rm, spots, 2, s -> cornerPlant(rm, s));
			}
			case TAVERNE -> {
				for (int x = x0 + 2; x <= x1 - 2; x += 4)
					for (int z = z0 + 2; z <= z1 - 2; z += 4) table(rm, x, z, false);
				place(rm, spots, 1, s -> cabinets(rm, s, 4));
				place(rm, spots, 4, s -> storage(rm, s));
				place(rm, spots, 2, s -> shelf(rm, s, false));
				place(rm, spots, 1, s -> hearth(rm, s));
				place(rm, spots, 1, s -> sofa(rm, s));
				place(rm, spots, 1, s -> cornerPlant(rm, s));
			}
			case FORGE -> {
				place(rm, spots, 1, s -> single(rm, s, Blocks.ANVIL.defaultBlockState()));
				place(rm, spots, 1, s -> single(rm, s, facing(Blocks.BLAST_FURNACE, s.out().getOpposite())));
				place(rm, spots, 1, s -> single(rm, s, Blocks.SMITHING_TABLE.defaultBlockState()));
				place(rm, spots, 1, s -> single(rm, s, facing(Blocks.GRINDSTONE, s.out().getOpposite())));
				place(rm, spots, 1, s -> single(rm, s, Blocks.LAVA_CAULDRON.defaultBlockState()));
				place(rm, spots, 3, s -> storage(rm, s));
				place(rm, spots, 1, s -> shelf(rm, s, false));
			}
			case BIBLIOTHEQUE -> {
				table(rm, mx, mz, true);
				place(rm, spots, 1, s -> single(rm, s, facing(Blocks.LECTERN, s.out().getOpposite())));
				for (int i = 0; i < 12; i++) place(rm, spots, 1, s -> books(rm, s));
				place(rm, spots, 2, s -> lamp(rm, s));
				place(rm, spots, 1, s -> sofa(rm, s));
				place(rm, spots, 2, s -> cornerPlant(rm, s));
			}
			case BOUTIQUE -> {
				counter(rm, spots);
				place(rm, spots, 3, s -> storage(rm, s));
				place(rm, spots, 2, s -> shelf(rm, s, false));
				place(rm, spots, 1, s -> cornerPlant(rm, s));
			}
		}
		// 4. Lumière : lustre au centre (et deux de plus dans les grandes pièces : ventilateurs de plafond en taverne).
		chandelier(rm, mx, mz);
		if (x1 - x0 >= 9) {
			if (kind == Kind.TAVERNE) {
				ceilingFan(rm, x0 + (x1 - x0) / 4, mz);
				ceilingFan(rm, x1 - (x1 - x0) / 4, mz);
			} else {
				chandelier(rm, x0 + (x1 - x0) / 4, mz);
				chandelier(rm, x1 - (x1 - x0) / 4, mz);
			}
		}
	}

	// ------------------------------------------------------------------ outils

	private interface Placer {
		boolean put(Spot s);
	}

	/** Place {@code n} objets sur les premières places libres qui les acceptent. */
	private static void place(Room rm, List<Spot> spots, int n, Placer p) {
		int done = 0;
		for (Spot s : spots) {
			if (done >= n) return;
			if (!rm.free(s.pos())) continue;
			if (p.put(s)) done++;
		}
	}

	private static void reservePath(Room rm, BlockPos from, int mx, int mz) {
		int x = from.getX(), z = from.getZ();
		for (int k = 0; k < 40; k++) {
			rm.reserved.add(new BlockPos(x, rm.y, z));
			if (x == mx && z == mz) return;
			if (Math.abs(x - mx) >= Math.abs(z - mz)) x += Integer.signum(mx - x);
			else z += Integer.signum(mz - z);
		}
	}

	public static BlockState prop(BlockState s, String name, String value) {
		for (net.minecraft.world.level.block.state.properties.Property<?> p : s.getProperties()) if (p.getName().equals(name)) return raw(s, p, value);
		return s;
	}

	private static <T extends Comparable<T>> BlockState raw(BlockState s, net.minecraft.world.level.block.state.properties.Property<T> p, String v) {
		return p.getValue(v).map(val -> s.setValue(p, val)).orElse(s);
	}

	private static BlockState facing(Block b, Direction d) {
		return prop(b.defaultBlockState(), "facing", d.getSerializedName());
	}

	// ------------------------------------------------------------------ sol, plafond, lumière

	/** Tapis marqueté : bordure en bois sombre, centre en rondins écorcés couchés, laissé tel quel sous les murs. */
	private static void rug(Room rm) {
		int ax = rm.x0 + 1, bx = rm.x1 - 1, az = rm.z0 + 1, bz = rm.z1 - 1;
		if (bx - ax < 2 || bz - az < 2) return;
		boolean alongX = bx - ax >= bz - az;
		for (int x = ax; x <= bx; x++)
			for (int z = az; z <= bz; z++) {
				BlockPos f = new BlockPos(x, rm.y - 1, z);
				if (!rm.get(f).isSolid()) continue;
				boolean edge = x == ax || x == bx || z == az || z == bz;
				rm.l.setBlock(f, edge ? rm.w.dark().defaultBlockState()
						: prop(rm.w.beam().defaultBlockState(), "axis", alongX ? "x" : "z"), 2);
			}
	}

	/** Poutres apparentes tous les 3 blocs sous le plafond, posées sur des consoles (escaliers renversés). */
	private static void beams(Room rm) {
		boolean alongX = rm.x1 - rm.x0 < rm.z1 - rm.z0; // les poutres franchissent la petite portée
		int yy = rm.y + rm.h - 1;
		if (alongX) {
			for (int z = rm.z0 + 1; z < rm.z1; z += 3)
				for (int x = rm.x0; x <= rm.x1; x++) {
					BlockPos p = new BlockPos(x, yy, z);
					if (rm.get(p).isAir() && rm.get(p.above()).isSolid()) rm.l.setBlock(p, prop(rm.w.beam().defaultBlockState(), "axis", "x"), 2);
				}
		} else {
			for (int x = rm.x0 + 1; x < rm.x1; x += 3)
				for (int z = rm.z0; z <= rm.z1; z++) {
					BlockPos p = new BlockPos(x, yy, z);
					if (rm.get(p).isAir() && rm.get(p.above()).isSolid()) rm.l.setBlock(p, prop(rm.w.beam().defaultBlockState(), "axis", "z"), 2);
				}
		}
	}

	/** Lustre : chaîne depuis le plafond, lanterne suspendue (à mi-hauteur, au-dessus des têtes). */
	private static void chandelier(Room rm, int x, int z) {
		int top = rm.y + rm.h - 1;
		BlockPos p = new BlockPos(x, top, z);
		if (!rm.get(p.above()).isSolid()) return;
		int low = Math.max(rm.y + 2, top - 1);
		for (int yy = top; yy > low; yy--) {
			BlockPos c = new BlockPos(x, yy, z);
			if (!rm.get(c).isAir() && !rm.get(c).is(rm.w.beam())) return;
			rm.l.setBlock(c, Blocks.IRON_CHAIN.defaultBlockState(), 2);
		}
		BlockPos lp = new BlockPos(x, low, z);
		if (rm.get(lp).isAir()) rm.l.setBlock(lp, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 2);
	}

	// ------------------------------------------------------------------ meubles

	/** Table (dalle haute) avec chaises (escaliers dos à la table) ; {@code big} : table de 2. */
	private static void table(Room rm, int px, int pz, boolean big) {
		boolean alongX = rm.x1 - rm.x0 >= rm.z1 - rm.z0;
		List<BlockPos> top = null;
		for (int rad = 0; rad <= 4 && top == null; rad++)
			for (int dx = -rad; dx <= rad && top == null; dx++)
				for (int dz = -rad; dz <= rad && top == null; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != rad) continue;
					int x = px + dx, z = pz + dz;
					List<BlockPos> c = new ArrayList<>();
					c.add(new BlockPos(x, rm.y, z));
					if (big) c.add(new BlockPos(x + (alongX ? 1 : 0), rm.y, z + (alongX ? 0 : 1)));
					boolean ok = true;
					for (BlockPos t : c) {
						ok &= t.getX() > rm.x0 && t.getX() < rm.x1 && t.getZ() > rm.z0 && t.getZ() < rm.z1 && rm.free(t);
						// la table ne colle pas un autre meuble : on garde au moins une case autour
						for (Direction d : Direction.Plane.HORIZONTAL) ok &= c.contains(t.relative(d)) || !rm.used.contains(t.relative(d));
					}
					if (ok) top = c;
				}
		if (top == null) return;
		for (BlockPos t : top) rm.set(t, prop(rm.w.slab().defaultBlockState(), "type", "top"));
		// Bougie et petit pot sur la table.
		rm.set(top.get(0).above(), prop(Blocks.CANDLE.defaultBlockState(), "lit", "true"));
		if (top.size() > 1) rm.set(top.get(1).above(), Blocks.POTTED_POPPY.defaultBlockState());
		for (BlockPos t : top)
			for (Direction d : Direction.Plane.HORIZONTAL) {
				BlockPos c = t.relative(d);
				if (top.contains(c) || !rm.free(c)) continue;
				if (rm.r.nextFloat() < 0.25f) continue; // pas toutes les chaises : une table vécue
				// L'escalier tourne le dos à la table : sa partie haute est du côté opposé.
				rm.set(c, prop(prop(rm.w.stairs().defaultBlockState(), "facing", d.getSerializedName()), "half", "bottom"));
			}
	}

	private static boolean isDoorPath(Room rm, BlockPos p) {
		return rm.reserved.contains(p);
	}

	/** Foyer : feu de camp encadré de briques avec une hotte en escaliers, chaudron à côté. */
	private static boolean hearth(Room rm, Spot s) {
		if (!s.tall() || rm.h < 3) return false;
		Direction side = s.out().getClockWise();
		BlockPos p = s.pos();
		if (!rm.free(p.relative(side)) || !rm.free(p.relative(side.getOpposite()))) return false;
		rm.set(p, Blocks.CAMPFIRE.defaultBlockState());
		rm.set(p.relative(side), Blocks.BRICKS.defaultBlockState());
		rm.set(p.relative(side.getOpposite()), Blocks.BRICKS.defaultBlockState());
		rm.set(p.relative(side).above(), Blocks.BRICKS.defaultBlockState());
		rm.set(p.relative(side.getOpposite()).above(), Blocks.BRICKS.defaultBlockState());
		// Hotte : escaliers renversés au-dessus, puis conduit plein jusqu'au plafond.
		rm.set(p.above(2), prop(prop(Blocks.BRICK_STAIRS.defaultBlockState(), "facing", s.out().getSerializedName()), "half", "top"));
		for (int yy = 3; yy < rm.h; yy++) rm.set(p.above(yy), Blocks.BRICKS.defaultBlockState());
		rm.set(p.relative(side).above(2), Blocks.BRICK_SLAB.defaultBlockState());
		rm.set(p.relative(side.getOpposite()).above(2), Blocks.BRICK_SLAB.defaultBlockState());
		BlockPos c = p.relative(side, 2);
		if (rm.free(c)) rm.set(c, Blocks.WATER_CAULDRON.defaultBlockState());
		return true;
	}

	/** Lit de paille, tête contre le mur ; une petite table de chevet (tonneau + bougie) à côté. */
	private static boolean bed(Room rm, Spot s) {
		BlockPos head = s.pos(), foot = head.relative(s.out().getOpposite());
		if (!rm.free(foot)) return false;
		BlockState b = prop(Blocks.STRAW_BED.defaultBlockState(), "facing", s.out().getSerializedName());
		rm.set(foot, prop(b, "part", "foot"));
		rm.set(head, prop(b, "part", "head"));
		BlockPos side = head.relative(s.out().getClockWise());
		if (rm.free(side)) {
			rm.set(side, facing(Blocks.BARREL, Direction.UP));
			Stash.fill(rm.l, side, Stash.Theme.MAISON, 0.4f);
			rm.set(side.above(), prop(Blocks.CANDLE.defaultBlockState(), "candles", "2"));
		}
		return true;
	}

	/** Rangement : tonneaux, caisse (tonneau + trappe), sacs de grain, parfois empilés. */
	private static boolean storage(Room rm, Spot s) {
		BlockPos p = s.pos();
		float f = rm.r.nextFloat();
		if (f < 0.4f) {
			rm.set(p, facing(Blocks.BARREL, s.out().getOpposite()));
			Stash.fill(rm.l, p, rm.theme, 0.7f);
			if (s.tall() && rm.r.nextBoolean()) {
				rm.set(p.above(), facing(Blocks.BARREL, Direction.UP));
				Stash.fill(rm.l, p.above(), rm.theme, 0.5f);
			} else rm.set(p.above(), Blocks.DECORATED_POT.defaultBlockState());
		} else if (f < 0.7f) {
			rm.set(p, Blocks.HAY_BLOCK.defaultBlockState());
		} else {
			rm.set(p, facing(Blocks.CHEST, s.out().getOpposite()));
			Stash.fill(rm.l, p, rm.theme, 0.8f);
		}
		return true;
	}

	/** Étagère murale à hauteur d'yeux ; {@code withPot} : un pot dessous sur un tonneau. */
	private static boolean shelf(Room rm, Spot s, boolean withPot) {
		if (!s.tall()) return false;
		BlockPos p = s.pos().above();
		if (!rm.get(p).isAir()) return false;
		rm.set(p, facing(rm.w.shelf(), s.out().getOpposite()));
		if (withPot && rm.free(s.pos())) rm.set(s.pos(), Blocks.DECORATED_POT.defaultBlockState());
		else rm.used.add(s.pos());
		return true;
	}

	private static boolean single(Room rm, Spot s, BlockState st) {
		rm.set(s.pos(), st);
		return true;
	}

	/** Bibliothèque : colonne de 2, une sur trois sculptée, une bougie de temps en temps. */
	private static boolean books(Room rm, Spot s) {
		if (!s.tall()) return false;
		rm.set(s.pos(), (rm.r.nextInt(3) == 0 ? facing(Blocks.CHISELED_BOOKSHELF, s.out().getOpposite()) : Blocks.BOOKSHELF.defaultBlockState()));
		if (rm.get(s.pos().above()).isAir()) rm.set(s.pos().above(), Blocks.BOOKSHELF.defaultBlockState());
		return true;
	}

	/** Coin de verdure : fleur en pot sur un tonneau, ou fougère au sol. */
	private static boolean cornerPlant(Room rm, Spot s) {
		if (!s.corner()) return false;
		Block[] pots = {Blocks.POTTED_FERN, Blocks.POTTED_AZALEA, Blocks.POTTED_RED_TULIP, Blocks.POTTED_CORNFLOWER, Blocks.POTTED_DANDELION};
		rm.set(s.pos(), facing(Blocks.BARREL, Direction.UP));
		rm.set(s.pos().above(), pots[rm.r.nextInt(pots.length)].defaultBlockState());
		return true;
	}

	/** Comptoir de boutique : rangée de dalles hautes devant un mur, avec une lanterne posée. */
	private static void counter(Room rm, List<Spot> spots) {
		for (Spot s : spots) {
			if (s.corner()) continue;
			BlockPos front = s.pos().relative(s.out().getOpposite(), 2);
			Direction along = s.out().getClockWise();
			List<BlockPos> cells = new ArrayList<>();
			for (int k = -1; k <= 1; k++) cells.add(front.relative(along, k));
			boolean ok = true;
			for (BlockPos c : cells) ok &= rm.free(c);
			if (!ok) continue;
			for (BlockPos c : cells) rm.set(c, prop(rm.w.slab().defaultBlockState(), "type", "top"));
			rm.set(cells.get(1).above(), Blocks.LANTERN.defaultBlockState());
			rm.set(cells.get(0).above(), Blocks.DECORATED_POT.defaultBlockState());
			return;
		}
	}

	// ------------------------------------------------------------------ astuces de builders

	/** Trappe ouverte plaquée contre le côté {@code side} de la case. */
	private static BlockState flatTrap(Room rm, Direction side) {
		// Une trappe ouverte orientée vers F a son panneau du côté opposé à F.
		return prop(prop(rm.w.trapdoor().defaultBlockState(), "open", "true"), "facing", side.getOpposite().getSerializedName());
	}

	/**
	 * Placards de cuisine : rangée de blocs contre le mur, une trappe fermée posée dessus (plan de travail) et une trappe
	 * ouverte plaquée devant (porte du placard). Un pot ou une bougie sur le plan de travail.
	 */
	private static boolean cabinets(Room rm, Spot s, int n) {
		Direction along = s.out().getClockWise(), in = s.out().getOpposite();
		List<BlockPos> cells = new ArrayList<>();
		for (int k = 0; k < n; k++) {
			BlockPos c = s.pos().relative(along, k);
			if (!rm.free(c) || !rm.solidWall(c.relative(s.out())) || !rm.free(c.relative(in))) break;
			cells.add(c);
		}
		if (cells.size() < 2) return false;
		for (BlockPos c : cells) {
			rm.set(c, rm.w.planks().defaultBlockState());
			rm.set(c.above(), prop(prop(rm.w.trapdoor().defaultBlockState(), "half", "bottom"), "facing", in.getSerializedName()));
			rm.l.setBlock(c.relative(in), flatTrap(rm, s.out()), 2);
			rm.used.add(c.relative(in).immutable());
		}
		// L'évier : un chaudron d'eau au bout du plan de travail.
		BlockPos end = cells.get(cells.size() - 1).relative(along);
		if (rm.free(end) && rm.solidWall(end.relative(s.out()))) rm.set(end, Blocks.WATER_CAULDRON.defaultBlockState());
		return true;
	}

	/** Canapé : 2 ou 3 escaliers dos au mur, accoudoirs en trappes ouvertes aux deux bouts, coussin = pot devant. */
	private static boolean sofa(Room rm, Spot s) {
		if (s.corner()) return false;
		Direction along = s.out().getClockWise();
		int n = rm.r.nextBoolean() ? 3 : 2;
		List<BlockPos> seat = new ArrayList<>();
		for (int k = 0; k < n; k++) {
			BlockPos c = s.pos().relative(along, k);
			if (!rm.free(c) || !rm.solidWall(c.relative(s.out()))) return false;
			seat.add(c);
		}
		BlockPos a = s.pos().relative(along, -1), b = s.pos().relative(along, n);
		if (!rm.free(a) || !rm.free(b)) return false;
		for (BlockPos c : seat) rm.set(c, prop(prop(rm.w.stairs().defaultBlockState(), "facing", s.out().getSerializedName()), "half", "bottom"));
		// accoudoirs : panneau du côté du canapé
		rm.set(a, flatTrap(rm, along));
		rm.set(b, flatTrap(rm, along.getOpposite()));
		// table basse devant : une dalle basse avec une bougie
		BlockPos front = seat.get(seat.size() / 2).relative(s.out().getOpposite(), 2);
		if (rm.free(front)) {
			rm.set(front, prop(rm.w.slab().defaultBlockState(), "type", "bottom"));
		}
		return true;
	}

	/** Lampadaire de coin : barrière surmontée d'une lanterne. */
	private static boolean lamp(Room rm, Spot s) {
		if (!s.corner() && rm.r.nextFloat() < 0.6f) return false;
		if (!rm.get(s.pos().above()).isAir()) return false;
		rm.set(s.pos(), rm.w.fence().defaultBlockState());
		rm.set(s.pos().above(), Blocks.LANTERN.defaultBlockState());
		return true;
	}

	/** « Ventilateur » de plafond : un bloc au plafond, quatre trappes fermées autour, une lanterne dessous. */
	private static void ceilingFan(Room rm, int x, int z) {
		int top = rm.y + rm.h - 1;
		BlockPos c = new BlockPos(x, top, z);
		if (!rm.get(c.above()).isSolid() || !rm.get(c).isAir()) return;
		rm.l.setBlock(c, rm.w.planks().defaultBlockState(), 2);
		for (Direction d : Direction.Plane.HORIZONTAL) {
			BlockPos t = c.relative(d);
			if (rm.get(t).isAir()) rm.l.setBlock(t, prop(prop(rm.w.trapdoor().defaultBlockState(), "half", "top"), "facing", d.getSerializedName()), 2);
		}
		if (rm.get(c.below()).isAir() && rm.y + 2 < top) rm.l.setBlock(c.below(), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 2);
	}

	// ------------------------------------------------------------------ patine des façades

	/**
	 * Patine (« weathering ») d'une façade en pierre sur la boîte x0..x1, y0..y1, z0..z1 : par amas (jamais en bandes
	 * horizontales), plus forte au pied des murs (mousse), aux angles et autour des ouvertures (fissures), comme le font
	 * les builders professionnels. Ne touche que les blocs qui ont une variante usée.
	 */
	public static void weather(ServerLevel l, int x0, int y0, int z0, int x1, int y1, int z1, long seed) {
		Random r = new Random(seed);
		for (int x = x0; x <= x1; x++)
			for (int z = z0; z <= z1; z++) {
				if (x != x0 && x != x1 && z != z0 && z != z1) continue;
				boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
				for (int y = y0; y <= y1; y++) {
					BlockPos p = new BlockPos(x, y, z);
					BlockState st = l.getBlockState(p);
					Block mossy = mossyOf(st.getBlock()), cracked = crackedOf(st.getBlock());
					if (mossy == null && cracked == null) continue;
					double base = 1.0 - Math.min(1.0, (y - y0) / 3.0);
					boolean nearCorner = corner || (x == x0 || x == x1) && (z <= z0 + 1 || z >= z1 - 1) || (z == z0 || z == z1) && (x <= x0 + 1 || x >= x1 - 1);
					boolean nearOpening = false;
					for (Direction d : Direction.values()) {
						BlockState n = l.getBlockState(p.relative(d));
						if (!n.canOcclude() && !n.isAir() || n.getBlock() instanceof DoorBlock) nearOpening = true;
					}
					// amas : bruit de valeur à grosse maille, pour des taches et non des bandes
					double cluster = BuildKit.noise(x / 2, y / 2 + 11, z / 2);
					double wgt = base * 0.55 + (nearCorner ? 0.25 : 0) + (nearOpening ? 0.3 : 0) + (cluster - 0.5) * 0.6;
					if (wgt < 0.45 || r.nextFloat() > 0.85f) continue;
					Block pick = base > 0.4 && mossy != null ? mossy : cracked != null ? cracked : mossy;
					if (pick != null) l.setBlock(p, pick.defaultBlockState(), 2);
				}
			}
	}

	private static Block mossyOf(Block b) {
		if (b == Blocks.STONE_BRICKS) return Blocks.MOSSY_STONE_BRICKS;
		if (b == Blocks.COBBLESTONE) return Blocks.MOSSY_COBBLESTONE;
		return null;
	}

	private static Block crackedOf(Block b) {
		if (b == Blocks.STONE_BRICKS) return Blocks.CRACKED_STONE_BRICKS;
		if (b == Blocks.DEEPSLATE_BRICKS) return Blocks.CRACKED_DEEPSLATE_BRICKS;
		if (b == Blocks.DEEPSLATE_TILES) return Blocks.CRACKED_DEEPSLATE_TILES;
		if (b == Blocks.POLISHED_BLACKSTONE_BRICKS) return Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS;
		if (b == Blocks.NETHER_BRICKS) return Blocks.CRACKED_NETHER_BRICKS;
		if (b == Blocks.MOSSY_STONE_BRICKS) return Blocks.CRACKED_STONE_BRICKS;
		if (b == Blocks.MUD_BRICKS) return Blocks.PACKED_MUD;
		if (b == Blocks.CUT_RED_SANDSTONE) return Blocks.RED_SANDSTONE;
		return null;
	}

	// ------------------------------------------------------------------ extérieur

	/**
	 * Habillage extérieur au pied des murs d'un bâtiment (murs sur x0..x1, z0..z1, sol en y) : fleurs et buissons sous les
	 * fenêtres, tonneau et lanterne à côté de la porte, tas de bûches, caisses. Rien devant les portes (2 cases gardées).
	 */
	public static void dressOutside(ServerLevel l, int x0, int y, int z0, int x1, int z1, long seed) {
		Room rm = new Room(l, x0, y, z0, x1, z1, 3, Wood.SPRUCE, seed);
		List<BlockPos[]> cells = new ArrayList<>(); // {case dehors, case du mur}
		for (int x = x0; x <= x1; x++) {
			cells.add(new BlockPos[]{new BlockPos(x, y, z0 - 1), new BlockPos(x, y, z0)});
			cells.add(new BlockPos[]{new BlockPos(x, y, z1 + 1), new BlockPos(x, y, z1)});
		}
		for (int z = z0; z <= z1; z++) {
			cells.add(new BlockPos[]{new BlockPos(x0 - 1, y, z), new BlockPos(x0, y, z)});
			cells.add(new BlockPos[]{new BlockPos(x1 + 1, y, z), new BlockPos(x1, y, z)});
		}
		// Portes : on garde la case devant et ses voisines, et on note les côtés de porte.
		List<BlockPos> doorSides = new ArrayList<>();
		for (BlockPos[] c : cells) {
			BlockState w = rm.get(c[1]);
			if (w.getBlock() instanceof DoorBlock || w.isAir()) {
				BlockPos out = c[0];
				Direction o = dirBetween(c[1], c[0]);
				Direction t = o.getClockWise();
				rm.reserved.add(out);
				rm.reserved.add(out.relative(o));
				doorSides.add(out.relative(t));
				doorSides.add(out.relative(t.getOpposite()));
			}
		}
		int lanterns = 0;
		for (BlockPos ds : doorSides) {
			if (lanterns >= 1 || !rm.free(ds) || rm.reserved.contains(ds)) continue;
			rm.set(ds, facing(Blocks.BARREL, Direction.UP));
			rm.set(ds.above(), Blocks.LANTERN.defaultBlockState());
			lanterns++;
		}
		for (BlockPos[] c : cells) {
			BlockPos p = c[0];
			if (!rm.free(p)) continue;
			Direction o = dirBetween(c[1], c[0]);
			boolean window = !rm.get(c[1].above()).canOcclude() && !rm.get(c[1].above()).isAir();
			float f = rm.r.nextFloat();
			if (window) {
				// Massif de fleurs sous la fenêtre.
				Block[] fl = {Blocks.FLOWERING_AZALEA, Blocks.AZALEA, Blocks.ROSE_BUSH, Blocks.PEONY, Blocks.LILAC};
				Block b = fl[rm.r.nextInt(fl.length)];
				if (b == Blocks.ROSE_BUSH || b == Blocks.PEONY || b == Blocks.LILAC) {
					rm.set(p, prop(b.defaultBlockState(), "half", "lower"));
					rm.set(p.above(), prop(b.defaultBlockState(), "half", "upper"));
				} else rm.set(p, b.defaultBlockState());
				// la terre en dessous, pour que ça pousse « vraiment »
				l.setBlock(p.below(), Blocks.ROOTED_DIRT.defaultBlockState(), 2);
			} else if (f < 0.12f) {
				// Tas de bûches le long du mur, avec un auvent en dalle.
				BlockPos q = p.relative(o.getClockWise());
				if (!rm.free(q)) continue;
				String axis = o.getAxis() == Direction.Axis.X ? "z" : "x";
				rm.set(p, prop(Blocks.SPRUCE_LOG.defaultBlockState(), "axis", axis));
				rm.set(q, prop(Blocks.SPRUCE_LOG.defaultBlockState(), "axis", axis));
				rm.set(p.above(), prop(Blocks.SPRUCE_LOG.defaultBlockState(), "axis", axis));
				rm.set(q.above(), Blocks.SPRUCE_SLAB.defaultBlockState());
			} else if (f < 0.2f) {
				if (rm.r.nextBoolean()) rm.set(p, Blocks.HAY_BLOCK.defaultBlockState());
				else {
					rm.set(p, facing(Blocks.BARREL, o));
					Stash.fill(l, p, Stash.Theme.MAISON, 0.35f);
				}
			} else if (f < 0.28f) {
				rm.set(p, Blocks.DECORATED_POT.defaultBlockState());
			} else if (f < 0.34f) {
				// Banc de jardin : deux escaliers dos au mur, accoudoirs en trappes ouvertes.
				Direction t = o.getClockWise();
				BlockPos q = p.relative(t), a = p.relative(t.getOpposite()), b = q.relative(t);
				if (!rm.free(q) || !rm.free(a) || !rm.free(b)) continue;
				BlockState seat = prop(prop(Blocks.SPRUCE_STAIRS.defaultBlockState(), "facing", o.getOpposite().getSerializedName()), "half", "bottom");
				rm.set(p, seat);
				rm.set(q, seat);
				rm.set(a, flatTrap(rm, t));
				rm.set(b, flatTrap(rm, t.getOpposite()));
			} else if (f < 0.44f) {
				rm.set(p, rm.r.nextBoolean() ? Blocks.FERN.defaultBlockState() : Blocks.SHORT_GRASS.defaultBlockState());
			}
		}
	}

	private static Direction dirBetween(BlockPos from, BlockPos to) {
		int dx = to.getX() - from.getX(), dz = to.getZ() - from.getZ();
		return Math.abs(dx) >= Math.abs(dz) ? (dx > 0 ? Direction.EAST : Direction.WEST) : (dz > 0 ? Direction.SOUTH : Direction.NORTH);
	}
}
