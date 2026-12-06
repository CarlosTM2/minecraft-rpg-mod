package com.carlostm2.rpgmod.world;

import com.carlostm2.rpgmod.mob.Monsters;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Grottes à la Wynncraft : une butte rocheuse, une entrée de mine boisée avec un panneau flottant (nom, qualité du
 * butin, progression), une galerie qui serpente en descendant, étayée tous les 5 blocs, puis une grande salle
 * (stalactites, mare, grue, plateforme). Trois coffres de butin à paliers (II, III, IV), gardés par des monstres et un
 * contremaître. Parois en roches mêlées par taches (pierre, andésite, tuf, pavés, terre grossière, mousse).
 * <p>
 * Repère : base = niveau du sol devant l'entrée ; la grotte s'enfonce vers le nord (z négatif).
 */
public final class Caves {
	private Caves() {
	}

	static final String[] NAMES = {"Grotte des Sources", "Mines abandonnées", "Gouffre des Échos", "Galeries du Contremaître", "Antre moussu", "Puits de la Vieille Veine"};
	static final int GUARDS = 9;

	public static String name(BlockPos b) {
		return NAMES[Math.floorMod((int) (b.asLong() ^ (b.asLong() >>> 21)), NAMES.length)];
	}

	private static void set(ServerLevel l, BlockPos b, int x, int y, int z, BlockState s) {
		l.setBlock(b.offset(x, y, z), s, 2);
	}

	private static void set(ServerLevel l, BlockPos b, int x, int y, int z, Block s) {
		set(l, b, x, y, z, s.defaultBlockState());
	}

	/** Roche des parois : grandes taches de 2 blocs, jamais un mélange bloc à bloc. */
	static BlockState rock(BlockPos b, int x, int y, int z) {
		double n = BuildKit.noise(Math.floorDiv(b.getX() + x, 2), Math.floorDiv(b.getY() + y, 2) + 300, Math.floorDiv(b.getZ() + z, 2));
		double m = BuildKit.noise(b.getX() + x, b.getY() + y + 77, b.getZ() + z);
		Block k;
		if (n < 0.2) k = Blocks.ANDESITE;
		else if (n < 0.34) k = Blocks.TUFF;
		else if (n < 0.46) k = Blocks.COBBLESTONE;
		else if (n < 0.56) k = Blocks.COARSE_DIRT;
		else if (n < 0.62) k = Blocks.MOSSY_COBBLESTONE;
		else if (n < 0.68) k = Blocks.GRAVEL;
		else k = Blocks.STONE;
		if (m < 0.012) k = Blocks.IRON_ORE;
		else if (m < 0.026) k = Blocks.COAL_ORE;
		return k.defaultBlockState();
	}

	static BlockState floor(BlockPos b, int x, int z) {
		double n = BuildKit.noise(Math.floorDiv(b.getX() + x, 2), 911, Math.floorDiv(b.getZ() + z, 2));
		return (n < 0.25 ? Blocks.COARSE_DIRT : n < 0.45 ? Blocks.GRAVEL : n < 0.62 ? Blocks.STONE : n < 0.78 ? Blocks.COBBLESTONE : n < 0.9 ? Blocks.DIRT_PATH : Blocks.MOSS_BLOCK).defaultBlockState();
	}

	/** Centre de la galerie au pas t (serpente en x, descend en y). */
	static int[] path(int t) {
		return new int[]{(int) Math.round(3 * Math.sin(t / 7.0)), -(int) Math.floor(t * 0.3), 6 - t};
	}

	static final int LEN = 26, CHAMBER_Z = -26, CHAMBER_Y = -8;

	public static void build(ServerLevel l, BlockPos b, RandomSource r) {
		// --- butte rocheuse (couronnée de gazon) au-dessus de la galerie et de la salle
		for (int x = -18; x <= 18; x++)
			for (int z = -40; z <= 8; z++) {
				double dx = x / 18.0, dz = (z + 16) / 24.0;
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d > 1) continue;
				int top = (int) Math.round(14 * Math.pow(1 - d * d, 0.7) + (BuildKit.noise(b.getX() + x, 5, b.getZ() + z) - 0.5) * 3);
				for (int y = -1; y <= top; y++) {
					BlockState cur = l.getBlockState(b.offset(x, y, z));
					if (!cur.isAir() && !cur.canBeReplaced()) continue;
					set(l, b, x, y, z, y == top ? (top > 3 ? (BuildKit.noise(b.getX() + x, 6, b.getZ() + z) < 0.3 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK).defaultBlockState() : rock(b, x, y, z)) : rock(b, x, y, z));
				}
				// sous la butte : roche pleine jusqu'à la salle
				for (int y = -14; y < -1; y++) {
					BlockState cur = l.getBlockState(b.offset(x, y, z));
					if (cur.isAir() || cur.canBeReplaced() || cur.is(Blocks.WATER)) set(l, b, x, y, z, rock(b, x, y, z));
				}
			}
		// --- galerie : section ovale bruitée, sol en terre et pierre mêlées
		for (int t = 0; t <= LEN; t++) {
			int[] c = path(t);
			for (int x = -5; x <= 5; x++)
				for (int y = -1; y <= 6; y++)
					for (int dz = 0; dz <= 0; dz++) {
						int wx = c[0] + x, wy = c[1] + y, wz = c[2];
						double w = 2.4 + BuildKit.noise(b.getX() + wx, 7, b.getZ() + wz) * 1.2, hgt = 3.6 + BuildKit.noise(b.getX() + wx, 8, b.getZ() + wz);
						double e = (x * x) / (w * w) + Math.pow(Math.max(0, y - 1.5), 2) / (hgt * hgt * 0.45);
						if (y >= 0 && e < 1) set(l, b, wx, wy, wz, Blocks.AIR);
						else if (y == -1 && Math.abs(x) <= w) set(l, b, wx, wy, wz, floor(b, wx, wz));
						else if (e < 1.7) set(l, b, wx, wy, wz, rock(b, wx, wy, wz));
					}
			// rails au centre, étais de mine tous les 5 blocs
			set(l, b, c[0], c[1], c[2], Blocks.RAIL);
			if (t % 5 == 2) {
				for (int sx : new int[]{-2, 2}) for (int y = 0; y <= 2; y++) set(l, b, c[0] + sx, c[1] + y, c[2], log(Blocks.STRIPPED_DARK_OAK_LOG, Direction.Axis.Y));
				for (int x = -2; x <= 2; x++) set(l, b, c[0] + x, c[1] + 3, c[2], log(Blocks.STRIPPED_DARK_OAK_LOG, Direction.Axis.X));
				set(l, b, c[0], c[1] + 2, c[2], Interiors.prop(Blocks.LANTERN.defaultBlockState(), "hanging", "true"));
			}
		}
		// --- grande salle : ellipsoïde bruité, voûte haute, sol plat mêlé
		int cy = CHAMBER_Y, cz = CHAMBER_Z;
		for (int x = -12; x <= 12; x++)
			for (int z = -11; z <= 11; z++)
				for (int y = -1; y <= 9; y++) {
					double n = BuildKit.noise(b.getX() + x, 9 + y, b.getZ() + z + cz);
					double e = (x * x) / (10.0 * 10.0) + (z * z) / (9.0 * 9.0) + Math.pow(Math.max(0, y - 1), 2) / 49.0 + (n - 0.5) * 0.35;
					if (y >= 0 && e < 1) set(l, b, x, cy + y, cz + z, Blocks.AIR);
					else if (y == -1 && e < 1.05) set(l, b, x, cy + y, cz + z, floor(b, x, cz + z));
					else if (e < 1.35) set(l, b, x, cy + y, cz + z, rock(b, x, cy + y, cz + z));
				}
		// stalactites et racines au plafond, stalagmites au sol
		for (int x = -9; x <= 9; x++)
			for (int z = -8; z <= 8; z++) {
				double n = BuildKit.noise(b.getX() + x, 13, b.getZ() + z + cz);
				if (n > 0.08) continue;
				for (int yy = cy + 9; yy > cy + 1; yy--) {
					if (!l.getBlockState(b.offset(x, yy, cz + z)).isAir() && l.getBlockState(b.offset(x, yy - 1, cz + z)).isAir()) {
						BlockState tip = Interiors.prop(Interiors.prop(Blocks.POINTED_DRIPSTONE.defaultBlockState(), "vertical_direction", "down"), "thickness", "tip");
						BlockState frus = Interiors.prop(Interiors.prop(Blocks.POINTED_DRIPSTONE.defaultBlockState(), "vertical_direction", "down"), "thickness", "frustum");
						if (n < 0.04) {
							set(l, b, x, yy - 1, cz + z, frus);
							set(l, b, x, yy - 2, cz + z, tip);
						} else set(l, b, x, yy - 1, cz + z, n < 0.06 ? tip : Blocks.HANGING_ROOTS.defaultBlockState());
						break;
					}
				}
			}
		// mare au fond à gauche
		for (int x = -8; x <= -4; x++)
			for (int z = -6; z <= -2; z++)
				if ((x + 6) * (x + 6) + (z + 4) * (z + 4) <= 5) {
					set(l, b, x, cy - 1, cz + z, Blocks.WATER);
					set(l, b, x, cy - 2, cz + z, Blocks.CLAY);
				}
		// grue de mine : mât, flèche, chaîne, tonneau suspendu
		for (int y = 0; y <= 6; y++) set(l, b, 7, cy + y, cz + 3, log(Blocks.DARK_OAK_LOG, Direction.Axis.Y));
		for (int x = 3; x <= 7; x++) set(l, b, x, cy + 6, cz + 3, log(Blocks.DARK_OAK_LOG, Direction.Axis.X));
		for (int y = 3; y <= 5; y++) set(l, b, 3, cy + y, cz + 3, Blocks.IRON_CHAIN);
		set(l, b, 3, cy + 2, cz + 3, Blocks.BARREL);
		// plateforme de bois au fond, avec garde-corps, échelle et le coffre de palier IV
		for (int x = -3; x <= 3; x++)
			for (int z = -9; z <= -6; z++) {
				set(l, b, x, cy + 2, cz + z, Blocks.SPRUCE_PLANKS);
				if (z == -6 && x != 0) set(l, b, x, cy + 3, cz + z, Blocks.SPRUCE_FENCE);
			}
		for (int x : new int[]{-3, 3}) for (int y = 0; y <= 1; y++) set(l, b, x, cy + y, cz - 6, log(Blocks.SPRUCE_LOG, Direction.Axis.Y));
		for (int y = 0; y <= 2; y++) set(l, b, 0, cy + y, cz - 5, Interiors.prop(Blocks.LADDER.defaultBlockState(), "facing", "south"));
		// caisses, foin, wagonnets renversés suggérés par des rails et des tonneaux
		int[][] crates = {{6, -4}, {7, -4}, {6, -3}, {-7, 4}, {-6, 5}, {5, 6}};
		for (int[] p : crates) set(l, b, p[0], cy, cz + p[1], Blocks.BARREL);
		set(l, b, 6, cy + 1, cz - 4, Blocks.BARREL);
		for (int x = -2; x <= 2; x++) set(l, b, x, cy, cz + 7, Blocks.RAIL);
		// lumière : lanternes sur chaînes et feux de camp aux bords (pénombre, flaques de lumière)
		for (int[] p : new int[][]{{-5, 0}, {5, -1}, {0, 5}}) {
			for (int y = 7; y >= 5; y--) if (l.getBlockState(b.offset(p[0], cy + y + 1, cz + p[1])).isAir()) set(l, b, p[0], cy + y, cz + p[1], Blocks.IRON_CHAIN);
			set(l, b, p[0], cy + 4, cz + p[1], Interiors.prop(Blocks.LANTERN.defaultBlockState(), "hanging", "true"));
		}
		set(l, b, -9, cy, cz + 2, Blocks.CAMPFIRE);
		// --- entrée de mine : portique en rondins, linteau étagé, garde-corps, lanternes
		for (int sx : new int[]{-3, 3}) {
			for (int y = 0; y <= 4; y++) {
				set(l, b, sx, y, 6, log(Blocks.DARK_OAK_LOG, Direction.Axis.Y));
				set(l, b, sx, y, 7, log(Blocks.DARK_OAK_LOG, Direction.Axis.Y));
			}
			set(l, b, sx + (sx > 0 ? 1 : -1), 0, 8, Blocks.SPRUCE_FENCE);
			set(l, b, sx + (sx > 0 ? 1 : -1), 1, 8, Blocks.SPRUCE_FENCE);
			set(l, b, sx, 5, 8, Blocks.SPRUCE_FENCE);
			set(l, b, sx, 4, 8, Interiors.prop(Blocks.LANTERN.defaultBlockState(), "hanging", "true"));
		}
		for (int x = -4; x <= 4; x++) {
			set(l, b, x, 5, 6, log(Blocks.DARK_OAK_LOG, Direction.Axis.X));
			set(l, b, x, 5, 7, Interiors.prop(Interiors.prop(Blocks.SPRUCE_STAIRS.defaultBlockState(), "facing", "north"), "half", "top"));
			set(l, b, x, 6, 6, Interiors.prop(Blocks.SPRUCE_SLAB.defaultBlockState(), "type", "bottom"));
		}
		for (int x = -2; x <= 2; x++) for (int z = 6; z <= 9; z++) set(l, b, x, -1, z, Blocks.SPRUCE_PLANKS);
		// --- coffres de butin à paliers
		int[] mid = path(13);
		lootChest(l, b.offset(mid[0] + 2, mid[1], mid[2]), 2, Direction.WEST, r);
		lootChest(l, b.offset(-8, cy, cz + 5), 3, Direction.EAST, r);
		lootChest(l, b.offset(0, cy + 3, cz - 8), 4, Direction.SOUTH, r);
		// --- panneau flottant à l'entrée
		sign(l, b, 0.5, 3.6, 9.5);
	}

	static BlockState log(Block b, Direction.Axis a) {
		return b.defaultBlockState().setValue(RotatedPillarBlock.AXIS, a);
	}

	/** Coffre de butin à palier (I à IV) : nommé, rempli selon le palier, marqué pour la machine à sous, texte flottant. */
	public static void lootChest(ServerLevel l, BlockPos p, int tier, Direction facing, RandomSource r) {
		l.setBlock(p, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing), 2);
		int lvl = MobLevels.zoneLevel(l, p) + tier * 3;
		for (int k = 0; k < Math.max(1, tier - 1); k++) Ruins.fill(l, p, lvl, r);
		Ruins.markChest(l, p);
		String[] roman = {"I", "II", "III", "IV"};
		ChatFormatting col = tier >= 4 ? ChatFormatting.LIGHT_PURPLE : tier == 3 ? ChatFormatting.GOLD : tier == 2 ? ChatFormatting.YELLOW : ChatFormatting.WHITE;
		label(l, p.getX() + 0.5, p.getY() + 1.1, p.getZ() + 0.5, Component.literal("✦ Coffre de butin " + roman[Math.max(0, Math.min(3, tier - 1))] + " ✦").withStyle(col, ChatFormatting.BOLD), null);
	}

	/** Étiquette flottante : porte-armure invisible, sans gravité, invulnérable, au nom toujours visible. */
	static ArmorStand label(ServerLevel l, double x, double y, double z, Component text, String tag) {
		ArmorStand a = EntityTypes.ARMOR_STAND.create(l, EntitySpawnReason.STRUCTURE);
		if (a == null) return null;
		a.setPos(x, y - 1.8, z);
		a.setInvisible(true);
		a.setNoGravity(true);
		a.setInvulnerable(true);
		a.setSilent(true);
		a.setCustomName(text);
		a.setCustomNameVisible(true);
		a.addTag("rpgmod_label");
		if (tag != null) a.addTag(tag);
		l.addFreshEntity(a);
		return a;
	}

	static Component bar(String title, int pct, ChatFormatting col) {
		int n = Math.round(pct / 10f);
		StringBuilder s = new StringBuilder("[");
		for (int i = 0; i < 10; i++) s.append(i < n ? '|' : '·');
		s.append("] ").append(pct).append('%');
		return Component.literal(title + " ").withStyle(ChatFormatting.GRAY).append(Component.literal(s.toString()).withStyle(col));
	}

	/** Panneau de la grotte : type, nom, qualité du butin, progression. */
	static void sign(ServerLevel l, BlockPos b, double x, double y, double z) {
		double X = b.getX() + x, Y = b.getY() + y, Z = b.getZ() + z;
		String tag = "rpgmod_cave_" + b.asLong();
		label(l, X, Y + 0.9, Z, Component.literal("GROTTE").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), tag);
		label(l, X, Y + 0.6, Z, Component.literal(name(b)).withStyle(ChatFormatting.YELLOW), tag);
		label(l, X, Y + 0.25, Z, bar("Qualité du butin", 100, ChatFormatting.GREEN), tag);
		label(l, X, Y - 0.05, Z, bar("Progression", 0, ChatFormatting.GOLD), tag + "_prog");
	}

	/** Met à jour la ligne « Progression » d'après les gardiens tombés. */
	static void progress(ServerLevel l, BlockPos b, int alive) {
		int pct = Math.max(0, Math.min(100, Math.round(100f * (GUARDS - alive) / GUARDS)));
		for (ArmorStand a : l.getEntitiesOfClass(ArmorStand.class, new net.minecraft.world.phys.AABB(b).inflate(16), a -> a.entityTags().contains("rpgmod_cave_" + b.asLong() + "_prog")))
			a.setCustomName(bar("Progression", pct, pct >= 100 ? ChatFormatting.GREEN : ChatFormatting.GOLD));
	}

	/** Gardiens : araignées et squelettes dans la galerie, morts-vivants dans la salle, le contremaître sur la plateforme. */
	static void guards(ServerLevel l, BlockPos b, String tag, int lvl) {
		RandomSource r = l.getRandom();
		for (int t : new int[]{6, 12, 18}) {
			int[] c = path(t);
			Sites.guard(l, t == 12 ? EntityTypes.SKELETON : Monsters.ARAIGNEE_TISSEUSE, b.offset(c[0], c[1], c[2]), lvl, tag);
		}
		for (int i = 0; i < 5; i++)
			Sites.guard(l, i % 2 == 0 ? EntityTypes.ZOMBIE : Monsters.GOULE_DES_MARAIS, b.offset(r.nextInt(11) - 5, CHAMBER_Y, CHAMBER_Z + r.nextInt(9) - 2), lvl + 1, tag);
		Mob boss = Sites.guard(l, Monsters.CHEVALIER_DECHU, b.offset(1, CHAMBER_Y + 3, CHAMBER_Z - 7), lvl + 3, tag);
		if (boss != null) Sites.boss(boss, "Contremaître maudit");
	}
}
