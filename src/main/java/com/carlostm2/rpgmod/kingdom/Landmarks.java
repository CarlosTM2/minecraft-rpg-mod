package com.carlostm2.rpgmod.kingdom;

import com.carlostm2.rpgmod.world.BuildKit;
import com.carlostm2.rpgmod.world.Interiors;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Merveilles des royaumes : un monument par capitale, bâti à l'est de ses remparts. Chacune a son coffre (palier
 * III) et un panneau.
 * <ul>
 * <li>Sylvaëlle : l'Arbre-Monde, chêne géant aux racines arc-boutées, escalier en colimaçon autour du tronc,
 * plateforme sous la canopée, lumières dans le feuillage.</li>
 * <li>Gor'Thak : la Fosse des Crocs, arène creusée, palissade de pieux, défenses d'os en arche, grand totem.</li>
 * <li>Khaz-Durim : la Grande Forge, montagne taillée, portail monumental, salle aux coulées de lave et enclumes.</li>
 * <li>Pyrrhos : le Sanctuaire du Dragon, ziggourat de grès rouge à arêtes d'or, braseros et autel de feu.</li>
 * <li>Umbra : la Flèche d'Ombre, aiguille torsadée de pierre noire, éclats d'améthyste, lueurs violettes.</li>
 * </ul>
 */
public final class Landmarks {
	private final ServerLevel l;
	private final int cx, y, cz;
	private final RandomSource r;

	private Landmarks(ServerLevel l, int cx, int y, int cz) {
		this.l = l;
		this.cx = cx;
		this.y = y;
		this.cz = cz;
		this.r = RandomSource.create(cx * 41L + cz);
	}

	public static String name(Kingdom k) {
		return switch (k) {
			case SYLVAELLE -> "L'Arbre-Monde";
			case GOR_THAK -> "La Fosse des Crocs";
			case KHAZ_DURIM -> "La Grande Forge";
			case PYRRHOS -> "Le Sanctuaire du Dragon";
			case UMBRA -> "La Flèche d'Ombre";
			default -> null;
		};
	}

	/** Position de la merveille d'une capitale (à l'est des remparts). */
	public static BlockPos site(BlockPos capital) {
		return capital.offset(Capital.HALF + 26, 0, 0);
	}

	/** Construit la merveille du royaume ; renvoie son centre, ou null s'il n'y en a pas. */
	public static BlockPos build(ServerLevel l, Kingdom k, BlockPos capital) {
		if (name(k) == null) return null;
		BlockPos s = site(capital);
		for (int gx = (s.getX() - 32) >> 4; gx <= (s.getX() + 32) >> 4; gx++)
			for (int gz = (s.getZ() - 32) >> 4; gz <= (s.getZ() + 32) >> 4; gz++) l.getChunk(gx, gz);
		int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, s.getX(), s.getZ());
		Landmarks m = new Landmarks(l, s.getX(), y, s.getZ());
		m.ground(k == Kingdom.GOR_THAK ? 14 : 13);
		switch (k) {
			case SYLVAELLE -> m.worldTree();
			case GOR_THAK -> m.fightingPit();
			case KHAZ_DURIM -> m.greatForge();
			case PYRRHOS -> m.dragonShrine();
			case UMBRA -> m.shadowSpire();
			default -> {
			}
		}
		return new BlockPos(s.getX(), y, s.getZ());
	}

	// ------------------------------------------------------------------ outils

	private void set(int x, int yy, int z, BlockState st) {
		l.setBlock(new BlockPos(cx + x, y + yy, cz + z), st, 2);
	}

	private void set(int x, int yy, int z, Block b) {
		set(x, yy, z, b.defaultBlockState());
	}

	private BlockState stair(Block b, Direction facing, boolean top) {
		return Interiors.prop(Interiors.prop(b.defaultBlockState(), "facing", facing.getSerializedName()), "half", top ? "top" : "bottom");
	}

	private BlockState axis(Block b, String a) {
		return Interiors.prop(b.defaultBlockState(), "axis", a);
	}

	private BlockState leaves(Block b) {
		return Interiors.prop(b.defaultBlockState(), "persistent", "true");
	}

	private void chest(int x, int yy, int z, Direction facing) {
		com.carlostm2.rpgmod.world.Caves.lootChest(l, new BlockPos(cx + x, y + yy, cz + z), 3, facing, r);
	}

	private void label(int x, double yy, int z, String text, int color) {
		var a = net.minecraft.world.entity.EntityTypes.ARMOR_STAND.create(l, net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
		if (a == null) return;
		a.setPos(cx + x + 0.5, y + yy - 1.8, cz + z + 0.5);
		a.setInvisible(true);
		a.setNoGravity(true);
		a.setSilent(true);
		a.setCustomName(Component.literal(text).withStyle(st -> st.withColor(color).withBold(true)));
		a.setCustomNameVisible(true);
		a.addTag("rpgmod_label");
		l.addFreshEntity(a);
	}

	/** Terrain dégagé et aplani sur un disque, raccordé par un talus. */
	private void ground(int R) {
		for (int dx = -R - 4; dx <= R + 4; dx++)
			for (int dz = -R - 4; dz <= R + 4; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d > R + 4) continue;
				for (int yy = 0; yy <= 40; yy++) {
					BlockPos p = new BlockPos(cx + dx, y + yy, cz + dz);
					if (!l.getBlockState(p).isAir()) l.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
				}
				if (d > R + 0.5) continue;
				for (int yy = -6; yy < 0; yy++) {
					var cur = l.getBlockState(new BlockPos(cx + dx, y + yy, cz + dz));
					if (cur.isAir() || cur.canBeReplaced() || cur.is(Blocks.WATER)) set(dx, yy, dz, yy == -1 ? Blocks.GRASS_BLOCK : Blocks.DIRT);
				}
			}
		BuildKit.skirt(l, cx - R - 2, cz - R - 2, cx + R + 2, cz + R + 2, y - 1, 5);
		// Talus en pente douce autour du chantier (au lieu d'une falaise verticale), puis on retire les morceaux de
		// terrain restés suspendus dans le vide (les « falaises flottantes »).
		for (int dx = -R - 14; dx <= R + 14; dx++)
			for (int dz = -R - 14; dz <= R + 14; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d <= R + 4 || d > R + 14) continue;
				int from = (int) Math.ceil((d - (R + 4)) * 1.2);
				for (int yy = from; yy <= 40; yy++) {
					BlockPos p = new BlockPos(cx + dx, y + yy, cz + dz);
					if (natural(l.getBlockState(p))) l.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
				}
			}
		unfloat(R + 16);
	}

	/** Terrain naturel (on ne touche jamais aux constructions). */
	private static boolean natural(BlockState st) {
		return st.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD) || st.is(net.minecraft.tags.BlockTags.DIRT)
				|| st.is(net.minecraft.tags.BlockTags.SAND) || st.is(Blocks.GRAVEL) || st.is(Blocks.SNOW_BLOCK) || st.is(Blocks.SNOW)
				|| st.is(Blocks.SHORT_GRASS) || st.is(Blocks.TALL_GRASS) || st.is(Blocks.FERN) || st.is(Blocks.COAL_ORE) || st.is(Blocks.IRON_ORE)
				|| st.is(Blocks.COPPER_ORE) || st.is(Blocks.CLAY) || st.is(Blocks.TERRACOTTA) || st.is(net.minecraft.tags.BlockTags.TERRACOTTA)
				|| st.is(net.minecraft.tags.BlockTags.LOGS) || st.is(net.minecraft.tags.BlockTags.LEAVES);
	}

	/** Pour les tests et la réparation des mondes existants : retire le terrain suspendu autour d'un point. */
	public static int unfloatAt(ServerLevel l, int x, int y, int z, int radius) {
		return new Landmarks(l, x, y, z).unfloat(radius);
	}

	/**
	 * Retire les blocs de terrain naturels suspendus : dans chaque colonne, au-dessus du sol du chantier, tout bloc
	 * naturel qui a de l'air en dessous (et ce qu'il porte) disparaît.
	 */
	public int unfloat(int radius) {
		int removed = 0;
		for (int dx = -radius; dx <= radius; dx++)
			for (int dz = -radius; dz <= radius; dz++) {
				if (dx * dx + dz * dz > radius * radius) continue;
				boolean gap = false;
				for (int yy = 0; yy <= 48; yy++) {
					BlockPos p = new BlockPos(cx + dx, y + yy, cz + dz);
					BlockState st = l.getBlockState(p);
					if (st.isAir()) {
						gap = true;
						continue;
					}
					boolean ground = natural(st) && !st.is(net.minecraft.tags.BlockTags.LOGS) && !st.is(net.minecraft.tags.BlockTags.LEAVES);
					if (gap && ground) {
						l.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
						removed++;
					} else if (!ground) gap = false;
				}
			}
		return removed;
	}

	// ------------------------------------------------------------------ Sylvaëlle : l'Arbre-Monde

	private void worldTree() {
		int H = 26;
		// sol de mousse et de racines
		for (int dx = -12; dx <= 12; dx++)
			for (int dz = -12; dz <= 12; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d > 12.5) continue;
				double n = BuildKit.noise(cx + dx, y, cz + dz);
				set(dx, -1, dz, d < 6 ? (n < 0.5 ? Blocks.MOSS_BLOCK : Blocks.ROOTED_DIRT) : n < 0.2 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK);
				if (d > 6 && d < 12 && n > 0.86) set(dx, 0, dz, Blocks.MOSS_CARPET);
			}
		// tronc : rayon 3,5 qui s'affine, écorce de chêne foncé
		for (int yy = 0; yy < H; yy++) {
			double rr = 3.6 - yy * 0.06;
			for (int dx = -5; dx <= 5; dx++)
				for (int dz = -5; dz <= 5; dz++)
					if (Math.sqrt(dx * dx + dz * dz) <= rr) set(dx, yy, dz, axis(Blocks.DARK_OAK_WOOD, "y"));
		}
		// racines arc-boutées : huit contreforts qui plongent vers le sol
		for (int k = 0; k < 8; k++) {
			double a = k * Math.PI / 4 + 0.2;
			for (int s = 0; s < 8; s++) {
				int x = (int) Math.round(Math.cos(a) * (3.5 + s)), z = (int) Math.round(Math.sin(a) * (3.5 + s));
				int top = Math.max(0, 5 - (int) (s * 0.8));
				for (int yy = -1; yy <= top; yy++) set(x, yy, z, axis(Blocks.DARK_OAK_WOOD, "y"));
			}
		}
		// escalier en colimaçon autour du tronc, jusqu'à la plateforme
		int P = 16;
		java.util.Set<Long> hole = new java.util.HashSet<>();
		for (int yy = 0; yy < P; yy++) {
			double a = yy * 0.26;
			for (double rr = 4.6; rr <= 5.6; rr += 0.5) {
				int x = (int) Math.round(Math.cos(a) * rr), z = (int) Math.round(Math.sin(a) * rr);
				Direction f = Math.abs(Math.cos(a + Math.PI / 2)) > Math.abs(Math.sin(a + Math.PI / 2))
						? (Math.cos(a + Math.PI / 2) > 0 ? Direction.EAST : Direction.WEST) : (Math.sin(a + Math.PI / 2) > 0 ? Direction.SOUTH : Direction.NORTH);
				set(x, yy, z, stair(Blocks.SPRUCE_STAIRS, f, false));
				set(x, yy - 1, z, Blocks.SPRUCE_PLANKS);
				if (yy >= P - 3) hole.add(BlockPos.asLong(x, 0, z));
			}
			if (yy % 4 == 2) {
				int x = (int) Math.round(Math.cos(a) * 6.4), z = (int) Math.round(Math.sin(a) * 6.4);
				set(x, yy, z, Blocks.SPRUCE_FENCE);
				set(x, yy + 1, z, Blocks.LANTERN);
			}
		}
		// plateforme circulaire à mi-hauteur, garde-corps
		for (int dx = -8; dx <= 8; dx++)
			for (int dz = -8; dz <= 8; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d > 8.4 || d <= 3.4) continue;
				if (hole.contains(BlockPos.asLong(dx, 0, dz))) continue; // trémie au-dessus des dernières marches
				set(dx, P, dz, Blocks.SPRUCE_PLANKS);
				if (d > 7.5) set(dx, P + 1, dz, Blocks.SPRUCE_FENCE);
				if (d > 7.5 && d < 8.4) set(dx, P - 1, dz, stair(Blocks.SPRUCE_STAIRS, BuildKit.out(dx, dz).getOpposite(), true));
			}
		chest(6, P + 1, 0, Direction.WEST);
		set(-6, P + 1, 0, Blocks.LECTERN);
		// branches maîtresses et canopée (feuilles persistantes, lumières suspendues)
		for (int k = 0; k < 6; k++) {
			double a = k * Math.PI / 3 + 0.5;
			int by = H - 6 + (k % 2) * 3;
			for (int s = 0; s < 9; s++) {
				int x = (int) Math.round(Math.cos(a) * (2 + s)), z = (int) Math.round(Math.sin(a) * (2 + s));
				set(x, by + s / 3, z, axis(Blocks.DARK_OAK_WOOD, Math.abs(Math.cos(a)) > 0.7 ? "x" : "z"));
			}
		}
		for (int dx = -14; dx <= 14; dx++)
			for (int dz = -14; dz <= 14; dz++)
				for (int dy = -5; dy <= 7; dy++) {
					double e = (dx * dx + dz * dz) / 196.0 + (dy * dy) / 42.0;
					double n = BuildKit.noise(cx + dx, y + dy, cz + dz);
					if (e > 1 || e > 0.75 && n < 0.5) continue;
					int yy = H + dy;
					var cur = l.getBlockState(new BlockPos(cx + dx, y + yy, cz + dz));
					if (!cur.isAir()) continue;
					BlockState lf = n < 0.08 ? Blocks.SHROOMLIGHT.defaultBlockState() : leaves(n < 0.55 ? Blocks.OAK_LEAVES : Blocks.AZALEA_LEAVES);
					set(dx, yy, dz, lf);
				}
		for (int k = 0; k < 10; k++) {
			double a = k * Math.PI / 5;
			int x = (int) Math.round(Math.cos(a) * 9), z = (int) Math.round(Math.sin(a) * 9);
			int yy = H - 6;
			while (yy > P + 3 && !l.getBlockState(new BlockPos(cx + x, y + yy, cz + z)).isAir()) yy--;
			set(x, yy, z, Blocks.IRON_CHAIN);
			set(x, yy - 1, z, Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
		}
		label(0, 2.5, 7, "L'Arbre-Monde", 0x7DCEA0);
	}

	// ------------------------------------------------------------------ Gor'Thak : la Fosse des Crocs

	private void fightingPit() {
		int R = 9, D = 4;
		for (int dx = -R - 4; dx <= R + 4; dx++)
			for (int dz = -R - 4; dz <= R + 4; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d <= R) {
					for (int yy = -D; yy <= 0; yy++) set(dx, yy, dz, Blocks.AIR);
					double n = BuildKit.noise(cx + dx, y, cz + dz);
					set(dx, -D - 1, dz, n < 0.3 ? Blocks.COARSE_DIRT : n < 0.55 ? Blocks.PACKED_MUD : Blocks.DIRT);
				} else if (d <= R + 1) {
					for (int yy = -D; yy <= 0; yy++) set(dx, yy, dz, yy == 0 ? Blocks.MUD_BRICKS : Blocks.COBBLESTONE);
				} else if (d <= R + 2.2) {
					// palissade de pieux appointés
					boolean gate = Math.abs(dz) <= 1 && dx < 0;
					if (!gate) {
						int h = 3 + (int) (BuildKit.noise(cx + dx, 7, cz + dz) * 2);
						for (int yy = 0; yy < h; yy++) set(dx, yy, dz, axis(Blocks.STRIPPED_SPRUCE_LOG, "y"));
						set(dx, h, dz, Blocks.SPRUCE_FENCE);
					}
				} else set(dx, -1, dz, BuildKit.noise(cx + dx, 3, cz + dz) < 0.4 ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK);
			}
		// rampe d'accès côté ouest
		for (int k = 0; k <= D; k++) for (int w = -1; w <= 1; w++) {
			set(-R - 2 + k, -k, w, stair(Blocks.MUD_BRICK_STAIRS, Direction.WEST, false));
			for (int yy = -k + 1; yy <= 2; yy++) set(-R - 2 + k, yy, w, Blocks.AIR);
		}
		// arche de défenses d'os à l'entrée
		for (int s : new int[]{-2, 2}) {
			for (int yy = 0; yy < 5; yy++) set(-R - 3, yy, s, Blocks.BONE_BLOCK);
			set(-R - 3, 5, s - Integer.signum(s), Blocks.BONE_BLOCK);
		}
		set(-R - 3, 6, 0, Blocks.SKELETON_SKULL);
		// grand totem au centre de la fosse
		Block[] t = {Blocks.STRIPPED_DARK_OAK_LOG, Blocks.JACK_O_LANTERN, Blocks.RED_NETHER_BRICKS, Blocks.CARVED_PUMPKIN, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.JACK_O_LANTERN};
		for (int k = 0; k < t.length; k++) set(0, -D + k, 0, t[k] == Blocks.CARVED_PUMPKIN || t[k] == Blocks.JACK_O_LANTERN
				? Interiors.prop(t[k].defaultBlockState(), "facing", "west") : t[k].defaultBlockState());
		for (int s : new int[]{-1, 1}) set(0, -D + 4, s, stair(Blocks.DARK_OAK_STAIRS, s < 0 ? Direction.SOUTH : Direction.NORTH, true));
		set(0, -D + t.length, 0, Blocks.SKELETON_SKULL);
		// braseros et râteliers
		for (int k = 0; k < 6; k++) {
			double a = k * Math.PI / 3 + 0.4;
			int x = (int) Math.round(Math.cos(a) * (R + 3)), z = (int) Math.round(Math.sin(a) * (R + 3));
			set(x, 0, z, Blocks.CAMPFIRE);
		}
		set(5, -D, 4, Blocks.GRINDSTONE);
		set(6, -D, 3, Blocks.HAY_BLOCK);
		chest(-5, -D, -5, Direction.EAST);
		label(-R - 3, 8, 0, "La Fosse des Crocs", 0xC0392B);
	}

	// ------------------------------------------------------------------ Khaz-Durim : la Grande Forge

	private void greatForge() {
		// montagne : massif en gradins, strates de roche (bandes horizontales), front ouest taillé à pic
		for (int dx = -14; dx <= 14; dx++)
			for (int dz = -14; dz <= 14; dz++) {
				double d = Math.sqrt(dx * dx * 0.8 + dz * dz);
				double n0 = BuildKit.noise(cx + dx, 0, cz + dz);
				int top = (int) Math.round(18 - d * 1.15 + (n0 - 0.5) * 2);
				top = top - Math.floorMod(top, 3) + 1; // gradins de 3
				if (dx <= -8) top = Math.min(top, 11); // front taillé
				if (dx < -8) continue;
				for (int yy = -1; yy <= top; yy++) {
					int band = Math.floorMod(yy + (int) (n0 * 2), 7);
					Block b = band < 2 ? Blocks.DEEPSLATE : band < 4 ? Blocks.STONE : band < 5 ? Blocks.TUFF : Blocks.ANDESITE;
					if (yy == top && top > 12) b = Blocks.SNOW_BLOCK;
					else if (yy == top) b = n0 < 0.5 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE;
					set(dx, yy, dz, b);
				}
			}
		// façade taillée : parement de pierre de deepslate, deux colonnes géantes, linteau orné d'or
		for (int dz = -7; dz <= 7; dz++)
			for (int yy = 0; yy <= 11; yy++) set(-8, yy, dz, Math.abs(dz) >= 6 ? Blocks.DEEPSLATE_BRICKS : yy % 4 == 3 ? Blocks.DEEPSLATE_TILES : Blocks.POLISHED_DEEPSLATE);
		for (int s2 : new int[]{-4, 4})
			for (int yy = 0; yy <= 10; yy++) {
				set(-9, yy, s2, yy == 0 || yy == 10 ? Blocks.CHISELED_DEEPSLATE : Blocks.POLISHED_BASALT);
				set(-9, yy, s2 - Integer.signum(s2), yy == 10 ? Blocks.CHISELED_DEEPSLATE : Blocks.AIR);
			}
		for (int dz = -5; dz <= 5; dz++) {
			set(-9, 8, dz, Blocks.CHISELED_DEEPSLATE);
			set(-9, 9, dz, Math.abs(dz) % 2 == 0 ? Blocks.GOLD_BLOCK : Blocks.POLISHED_DEEPSLATE);
		}
		for (int dz = -7; dz <= 7; dz++) set(-9, 12, dz, stair(Blocks.DEEPSLATE_BRICK_STAIRS, Direction.EAST, false));
		// salle intérieure 9 × 13, voûtée
		for (int dx = -4; dx <= 4; dx++)
			for (int dz = -6; dz <= 6; dz++)
				for (int yy = 0; yy <= 6 - (Math.abs(dx) >= 4 ? 1 : 0); yy++) set(dx, yy, dz, Blocks.AIR);
		for (int dx = -4; dx <= 4; dx++) for (int dz = -6; dz <= 6; dz++) set(dx, -1, dz, (dx + dz) % 2 == 0 ? Blocks.POLISHED_DEEPSLATE : Blocks.DEEPSLATE_TILES);
		// portail : passage de 5 × 6 du parvis à la salle, grille relevée en haut
		for (int dx = -9; dx <= -5; dx++)
			for (int dz = -2; dz <= 2; dz++)
				for (int yy = 0; yy <= 5; yy++) set(dx, yy, dz, Blocks.AIR);
		for (int dz = -2; dz <= 2; dz++) set(-8, 5, dz, Blocks.IRON_BARS);
		for (int dz = -2; dz <= 2; dz++) set(-8, 6, dz, Blocks.CHISELED_DEEPSLATE);
		for (int s2 : new int[]{-6, 6}) {
			set(-10, 0, s2, Blocks.POLISHED_DEEPSLATE);
			set(-10, 1, s2, Blocks.CAMPFIRE);
		}
		// parvis dallé
		for (int dx = -14; dx <= -9; dx++) for (int dz = -5; dz <= 5; dz++) set(dx, -1, dz, (dx + dz) % 2 == 0 ? Blocks.POLISHED_DEEPSLATE : Blocks.DEEPSLATE_TILES);
		// statues de gardiens nains (blocs) de part et d'autre du portail
		for (int s : new int[]{-4, 4}) {
			set(-12, 0, s, Blocks.POLISHED_ANDESITE);
			set(-12, 1, s, Blocks.POLISHED_ANDESITE);
			set(-12, 2, s, Blocks.CHISELED_STONE_BRICKS);
			set(-12, 3, s, Interiors.prop(Blocks.STONE_BRICK_STAIRS.defaultBlockState(), "facing", "east"));
		}
		// coulée de lave au fond, derrière une rambarde, forge et enclumes
		for (int dx = -2; dx <= 2; dx++) {
			set(dx, -1, 6, Blocks.LAVA);
			set(dx, 0, 5, Blocks.IRON_BARS);
		}
		// mur du fond : colonne de magma (une vraie coulée déborderait dans la salle)
		for (int yy = 0; yy <= 6; yy++) set(0, yy, 7, Blocks.MAGMA_BLOCK);
		set(-3, 0, 3, Blocks.ANVIL);
		set(3, 0, 3, Blocks.ANVIL);
		set(-3, 0, -2, Blocks.BLAST_FURNACE);
		set(3, 0, -2, Blocks.BLAST_FURNACE);
		set(-3, 0, 0, Blocks.SMITHING_TABLE);
		set(3, 0, 0, Blocks.GRINDSTONE);
		for (int dz : new int[]{-4, 0, 4}) {
			set(0, 5, dz, Blocks.IRON_CHAIN);
			set(0, 4, dz, Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
		}
		chest(3, 0, -5, Direction.WEST);
		label(-11, 8, 0, "La Grande Forge", 0xCA8A4A);
	}

	// ------------------------------------------------------------------ Pyrrhos : le Sanctuaire du Dragon

	private void dragonShrine() {
		int levels = 5;
		for (int k = 0; k < levels; k++) {
			int R = 11 - k * 2;
			int yy = k * 2;
			for (int dx = -R; dx <= R; dx++)
				for (int dz = -R; dz <= R; dz++) {
					boolean edge = Math.abs(dx) == R || Math.abs(dz) == R;
					boolean stairs = Math.abs(dx) <= 1 && dz == -R;
					for (int h = 0; h < 2; h++) {
						Block b = edge && h == 1 ? Blocks.CUT_RED_SANDSTONE : (Math.abs(dx) == R && Math.abs(dz) == R ? Blocks.GOLD_BLOCK : Blocks.RED_SANDSTONE);
						if (stairs) set(dx, yy + h, dz, h == 0 ? stair(Blocks.RED_SANDSTONE_STAIRS, Direction.SOUTH, false) : Blocks.AIR.defaultBlockState());
						else set(dx, yy + h, dz, b);
					}
				}
			// escalier frontal (nord) entre les gradins
			for (int w = -1; w <= 1; w++) {
				set(w, yy, -R, stair(Blocks.RED_SANDSTONE_STAIRS, Direction.SOUTH, false));
				set(w, yy + 1, -R + 1, stair(Blocks.RED_SANDSTONE_STAIRS, Direction.SOUTH, false));
			}
			// braseros aux angles
			set(R, yy + 2, R, Blocks.CAMPFIRE);
			set(-R, yy + 2, R, Blocks.CAMPFIRE);
			set(R, yy + 2, -R, Blocks.CAMPFIRE);
			set(-R, yy + 2, -R, Blocks.CAMPFIRE);
		}
		int top = levels * 2;
		// autel de feu : couronne de magma, feu éternel (feu de camp d'âme), piliers dorés
		for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) set(dx, top - 1, dz, Blocks.MAGMA_BLOCK);
		set(0, top, 0, Blocks.SOUL_CAMPFIRE);
		for (int[] p : new int[][]{{-2, -2}, {2, -2}, {-2, 2}, {2, 2}}) {
			for (int yy = top; yy < top + 3; yy++) set(p[0], yy, p[1], yy == top + 2 ? Blocks.GOLD_BLOCK : Blocks.CUT_RED_SANDSTONE);
			set(p[0], top + 3, p[1], Blocks.LANTERN);
		}
		// tête de dragon stylisée face au nord, au sommet
		set(0, top + 1, 2, Blocks.NETHER_BRICKS);
		set(0, top + 2, 2, Blocks.NETHER_BRICKS);
		set(0, top + 2, 1, stair(Blocks.NETHER_BRICK_STAIRS, Direction.SOUTH, false));
		set(-1, top + 3, 2, Blocks.NETHER_BRICK_FENCE);
		set(1, top + 3, 2, Blocks.NETHER_BRICK_FENCE);
		chest(0, top, -2, Direction.NORTH);
		label(0, top + 5, 0, "Le Sanctuaire du Dragon", 0xE67E22);
	}

	// ------------------------------------------------------------------ Umbra : la Flèche d'Ombre

	private void shadowSpire() {
		int H = 34;
		// parvis de pierre noire à motif
		for (int dx = -9; dx <= 9; dx++)
			for (int dz = -9; dz <= 9; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d > 9.4) continue;
				set(dx, -1, dz, Math.abs(d - 6) < 0.6 ? Blocks.CRYING_OBSIDIAN : (dx + dz) % 2 == 0 ? Blocks.POLISHED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS);
			}
		// aiguille torsadée : section carrée qui tourne et s'affine
		for (int yy = 0; yy < H; yy++) {
			double rr = 4.2 * (1 - yy / (double) (H + 4));
			double a = yy * 0.12;
			for (int dx = -5; dx <= 5; dx++)
				for (int dz = -5; dz <= 5; dz++) {
					double u = dx * Math.cos(a) + dz * Math.sin(a), v = -dx * Math.sin(a) + dz * Math.cos(a);
					if (Math.max(Math.abs(u), Math.abs(v)) > rr) continue;
					boolean edge = Math.max(Math.abs(u), Math.abs(v)) > rr - 1;
					boolean window = edge && yy % 6 == 3 && Math.abs(Math.min(Math.abs(u), Math.abs(v))) < 0.8;
					set(dx, yy, dz, window ? Blocks.TINTED_GLASS.defaultBlockState()
							: (yy < 3 ? Blocks.POLISHED_BLACKSTONE_BRICKS : edge ? Blocks.BLACKSTONE : Blocks.POLISHED_BLACKSTONE).defaultBlockState());
				}
		}
		set(0, H, 0, Blocks.CRYING_OBSIDIAN);
		set(0, H + 1, 0, Blocks.END_ROD);
		// chambre au pied, porte au sud
		for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int yy = 0; yy <= 3; yy++) set(dx, yy, dz, Blocks.AIR);
		for (int yy = 0; yy <= 2; yy++) for (int dz = 3; dz <= 5; dz++) set(0, yy, dz, Blocks.AIR);
		set(0, 3, 0, Blocks.IRON_CHAIN);
		set(0, 2, 0, Blocks.SOUL_LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
		chest(-2, 0, -2, Direction.SOUTH);
		set(2, 0, -2, Blocks.ENCHANTING_TABLE);
		// éclats d'améthyste et lueurs autour
		for (int k = 0; k < 8; k++) {
			double a = k * Math.PI / 4 + 0.3;
			int x = (int) Math.round(Math.cos(a) * 7.5), z = (int) Math.round(Math.sin(a) * 7.5);
			set(x, 0, z, Blocks.AMETHYST_BLOCK);
			set(x, 1, z, Interiors.prop(Blocks.AMETHYST_CLUSTER.defaultBlockState(), "facing", "up"));
			if (k % 2 == 0) {
				set(x, -1, z, Blocks.CRYING_OBSIDIAN);
				set(Math.round(x * 0.8f), 0, Math.round(z * 0.8f), Blocks.SOUL_LANTERN);
			}
		}
		label(0, 5, 6, "La Flèche d'Ombre", 0x9B59B6);
	}
}
