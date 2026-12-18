package com.carlostm2.rpgmod.world;

import com.carlostm2.rpgmod.item.ArmorSet;
import com.carlostm2.rpgmod.item.Equipment;
import com.carlostm2.rpgmod.item.ItemProfiles;
import com.carlostm2.rpgmod.item.ItemRarity;
import com.carlostm2.rpgmod.rpg.RpgClass;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Panthéon des Classes : rotonde à coupole ajourée, dix niches où les panoplies de classe sont exposées sur des
 * supports d'armure, chacune sur un socle à la teinte de sa classe, avec son nom flottant. Autel central et deux
 * coffres de butin.
 */
public final class Pantheon {
	/** Rayon du dallage, des niches, de la colonnade, et hauteur de l'entablement. */
	static final int R = 15, NICHE = 10, COL = 13, H = 8;

	private Pantheon() {
	}

	/** Bloc d'accent (socle) de chaque classe : sans blocs teintés (absents en 26.3). */
	static Block accent(RpgClass c) {
		return switch (c) {
			case GUERRIER -> Blocks.RED_NETHER_BRICKS;
			case GARDIEN -> Blocks.IRON_BLOCK;
			case VOLEUR -> Blocks.POLISHED_BLACKSTONE_BRICKS;
			case MOINE -> Blocks.HONEYCOMB_BLOCK;
			case CHASSEUR -> Blocks.MOSS_BLOCK;
			case MAGE -> Blocks.LAPIS_BLOCK;
			case LANCIER -> Blocks.GOLD_BLOCK;
			case FAUCHEUR -> Blocks.AMETHYST_BLOCK;
			case INVOCATEUR -> Blocks.PRISMARINE_BRICKS;
			case MECANICIEN -> Blocks.CHISELED_TUFF;
			case SANS_CLASSE -> Blocks.POLISHED_ANDESITE;
		};
	}

	public static final String KEEPER_TAG = "rpgmod_gardien_pantheon";

	/** Le Gardien du Panthéon échange les emblèmes : 3 d'autres classes contre 1 de la sienne (accroupi : tout le stock). */
	public static void init() {
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amount) -> !e.entityTags().contains(KEEPER_TAG));
		net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (!entity.entityTags().contains(KEEPER_TAG)) return net.minecraft.world.InteractionResult.PASS;
			if (player instanceof net.minecraft.server.level.ServerPlayer sp && hand == net.minecraft.world.InteractionHand.MAIN_HAND) {
				var c = com.carlostm2.rpgmod.rpg.RpgAttachments.get(sp).clazz().orElse(null);
				if (c == null) {
					com.carlostm2.rpgmod.net.Ui.say(sp, Component.literal("« Choisis d'abord ta voie, voyageur. Je ne sers que ceux qui ont une classe. »").withStyle(ChatFormatting.GRAY));
				} else {
					int n = exchange(sp, c, sp.isShiftKeyDown());
					if (n > 0) {
						com.carlostm2.rpgmod.net.Ui.say(sp, Component.literal("« Les emblèmes se fondent et prennent ta couleur. » +" + n + " "
								+ com.carlostm2.rpgmod.item.Material.emblem(c).displayName).withStyle(ChatFormatting.GOLD));
						sp.level().playSound(null, entity.blockPosition(), net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_RESONATE, net.minecraft.sounds.SoundSource.NEUTRAL, 1f, 1.2f);
					} else
						com.carlostm2.rpgmod.net.Ui.say(sp, Component.literal("« Apporte-moi 3 emblèmes d'autres classes et je t'en forgerai un de la tienne"
								+ " (accroupi : j'échange tout ton stock). »").withStyle(ChatFormatting.GRAY));
				}
			}
			return net.minecraft.world.InteractionResult.SUCCESS;
		});
	}

	/** Échange 3 emblèmes d'autres classes contre 1 de la classe {@code c}. Renvoie le nombre d'emblèmes obtenus. */
	public static int exchange(net.minecraft.world.entity.player.Player p, RpgClass c, boolean all) {
		var inv = p.getInventory();
		var own = com.carlostm2.rpgmod.item.Materials.item(com.carlostm2.rpgmod.item.Material.emblem(c));
		java.util.Set<net.minecraft.world.item.Item> others = new java.util.HashSet<>();
		for (RpgClass o : RpgClass.values())
			if (o != c && o != RpgClass.SANS_CLASSE) others.add(com.carlostm2.rpgmod.item.Materials.item(com.carlostm2.rpgmod.item.Material.emblem(o)));
		int have = 0;
		for (int i = 0; i < inv.getContainerSize(); i++) if (others.contains(inv.getItem(i).getItem())) have += inv.getItem(i).getCount();
		int gain = all ? have / 3 : Math.min(1, have / 3);
		int toTake = gain * 3;
		for (int i = 0; i < inv.getContainerSize() && toTake > 0; i++) {
			var st = inv.getItem(i);
			if (!others.contains(st.getItem())) continue;
			int t = Math.min(toTake, st.getCount());
			st.shrink(t);
			toTake -= t;
		}
		if (gain > 0) {
			var give = new net.minecraft.world.item.ItemStack(own, gain);
			if (!inv.add(give) && !give.isEmpty() && p.level() instanceof ServerLevel sl) p.spawnAtLocation(sl, give);
		}
		return gain;
	}

	public static List<Runnable> steps(ServerLevel l, int x, int y, int z) {
		List<Runnable> s = new ArrayList<>();
		s.add(() -> platform(l, x, y, z));
		s.add(() -> colonnade(l, x, y, z));
		s.add(() -> dome(l, x, y, z));
		s.add(() -> niches(l, x, y, z));
		s.add(() -> centre(l, x, y, z));
		return s;
	}

	private static void set(ServerLevel l, int x, int y, int z, BlockState st) {
		l.setBlock(new BlockPos(x, y, z), st, 2);
	}

	private static void set(ServerLevel l, int x, int y, int z, Block b) {
		set(l, x, y, z, b.defaultBlockState());
	}

	private static BlockState stair(Block b, Direction facing, boolean top) {
		return Interiors.prop(Interiors.prop(b.defaultBlockState(), "facing", facing.getSerializedName()), "half", top ? "top" : "bottom");
	}

	private static Direction inward(int dx, int dz) {
		return Math.abs(dx) >= Math.abs(dz) ? (dx > 0 ? Direction.WEST : Direction.EAST) : (dz > 0 ? Direction.NORTH : Direction.SOUTH);
	}

	// ------------------------------------------------------------------ socle et dallage

	private static void platform(ServerLevel l, int cx, int y, int cz) {
		int out = R + 4;
		for (int dx = -out - 3; dx <= out + 3; dx++)
			for (int dz = -out - 3; dz <= out + 3; dz++) {
				int x = cx + dx, z = cz + dz;
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d > out + 3.5) continue;
				for (int yy = y; yy <= y + 26; yy++) {
					BlockPos p = new BlockPos(x, yy, z);
					if (!l.getBlockState(p).isAir()) l.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
				}
				if (d > out + 0.5) continue;
				// trois gradins autour du dallage
				int step = d <= R + 0.5 ? 0 : (int) Math.ceil(d - R - 0.5);
				int top = y - 1 - step;
				for (int yy = y - 14; yy <= top; yy++) {
					BlockPos p = new BlockPos(x, yy, z);
					var cur = l.getBlockState(p);
					if (cur.isAir() || cur.canBeReplaced() || cur.is(Blocks.WATER) || yy >= top - 3)
						l.setBlock(p, (yy == top ? Blocks.STONE_BRICKS : Blocks.STONE).defaultBlockState(), 2);
				}
				if (step > 0 && step <= 3) {
					set(l, x, top, z, Blocks.POLISHED_ANDESITE);
					set(l, x, top + 1, z, stair(Blocks.STONE_BRICK_STAIRS, inward(dx, dz), false));
					continue;
				}
				if (step > 0) continue;
				// dallage : rosace à dix rayons (un par classe), anneaux sombres
				double a = Math.atan2(dz, dx);
				int ray = (int) Math.floor((a + Math.PI) / (Math.PI / 5) + 0.5);
				double off = Math.abs((a + Math.PI) - ray * Math.PI / 5);
				Block floor;
				if (d < 2.5) floor = Blocks.CHISELED_QUARTZ_BLOCK;
				else if (Math.abs(d - 4.5) < 0.6 || Math.abs(d - R + 0.5) < 0.6) floor = Blocks.POLISHED_DEEPSLATE;
				else if (off * d < 0.7) floor = Blocks.QUARTZ_BRICKS;
				else floor = BuildKit.noise(x, y, z) < 0.15 ? Blocks.POLISHED_DIORITE : Blocks.CALCITE;
				set(l, x, y - 1, z, floor);
			}
		BuildKit.skirt(l, cx - R - 4, cz - R - 4, cx + R + 4, cz + R + 4, y - 5, 5);
	}

	// ------------------------------------------------------------------ colonnade et entablement

	private static void colonnade(ServerLevel l, int cx, int y, int cz) {
		Block[] shaft = {Blocks.POLISHED_ANDESITE, Blocks.SMOOTH_STONE, Blocks.CALCITE, Blocks.QUARTZ_BLOCK};
		for (int k = 0; k < 10; k++) {
			double an = Math.toRadians(k * 36 + 18);
			int x = cx + (int) Math.round(Math.cos(an) * COL), z = cz + (int) Math.round(Math.sin(an) * COL);
			Direction o = BuildKit.out(x - cx, z - cz);
			// base : bloc et escaliers tout autour
			set(l, x, y, z, Blocks.POLISHED_DEEPSLATE);
			for (Direction d : Direction.Plane.HORIZONTAL) set(l, x + d.getStepX(), y, z + d.getStepZ(), stair(Blocks.POLISHED_DEEPSLATE_STAIRS, d.getOpposite(), false));
			for (int yy = y + 1; yy < y + H - 1; yy++) set(l, x, yy, z, yy == y + 1 ? Blocks.QUARTZ_PILLAR.defaultBlockState()
					: BuildKit.grad(shaft, x, yy, z, (yy - y) / (double) H, 1.3));
			set(l, x, y + H - 1, z, Blocks.CHISELED_QUARTZ_BLOCK);
			for (Direction d : Direction.Plane.HORIZONTAL) set(l, x + d.getStepX(), y + H - 1, z + d.getStepZ(), stair(Blocks.QUARTZ_STAIRS, d.getOpposite(), true));
			// lanterne accrochée côté intérieur
			set(l, x - o.getStepX(), y + H - 2, z - o.getStepZ(), Blocks.LANTERN.defaultBlockState()
					.setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
		}
		// entablement circulaire : architrave, frise sombre, corniche en escaliers vers l'extérieur
		for (int dx = -COL - 2; dx <= COL + 2; dx++)
			for (int dz = -COL - 2; dz <= COL + 2; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				int x = cx + dx, z = cz + dz;
				if (d >= COL - 1.5 && d < COL + 1.5) {
					set(l, x, y + H, z, Blocks.QUARTZ_BRICKS);
					set(l, x, y + H + 1, z, d < COL - 0.5 || d >= COL + 0.5 ? Blocks.SMOOTH_QUARTZ : Blocks.POLISHED_DEEPSLATE);
				}
				if (d >= COL - 1.5 && d < COL - 0.5) set(l, x, y + H - 1, z, stair(Blocks.QUARTZ_STAIRS, BuildKit.out(dx, dz), true));
				if (d >= COL + 1.5 && d < COL + 2.5) {
					set(l, x, y + H + 1, z, stair(Blocks.QUARTZ_STAIRS, BuildKit.out(dx, dz).getOpposite(), false));
					set(l, x, y + H, z, stair(Blocks.QUARTZ_STAIRS, BuildKit.out(dx, dz).getOpposite(), true));
				}
			}
	}

	// ------------------------------------------------------------------ coupole ajourée

	private static void dome(ServerLevel l, int cx, int y, int cz) {
		Block[] pal = {Blocks.DEEPSLATE_TILES, Blocks.POLISHED_DEEPSLATE, Blocks.STONE_BRICKS, Blocks.CALCITE, Blocks.SMOOTH_QUARTZ};
		int base = y + H + 2;
		double rr = COL + 0.5;
		for (int dx = -COL - 1; dx <= COL + 1; dx++)
			for (int dz = -COL - 1; dz <= COL + 1; dz++)
				for (int dy = 0; dy <= 10; dy++) {
					double rho = Math.sqrt(dx * dx + dz * dz + 1.69 * dy * dy);
					if (rho < rr - 1.0 || rho > rr + 0.2) continue;
					double horiz = Math.sqrt(dx * dx + dz * dz);
					if (horiz < 3.2) continue; // oculus
					double a = Math.atan2(dz, dx);
					// côtes (dix nervures) pleines, panneaux ajourés en verre teinté sombre
					double rib = Math.abs(Math.sin(a * 5));
					BlockState st;
					// tambour plein en bas, nervures en dégradé, un seul anneau clair, panneaux vitrés au-dessus
					if (dy <= 1) st = (dy == 0 ? Blocks.QUARTZ_BRICKS : Blocks.SMOOTH_QUARTZ).defaultBlockState();
					else if (rib < 0.2) st = BuildKit.grad(pal, cx + dx, base + dy, cz + dz, 0.35 + dy / 15.0, 1.2);
					else if (dy == 6) st = Blocks.CALCITE.defaultBlockState();
					else st = Blocks.GLASS.defaultBlockState();
					set(l, cx + dx, base + dy, cz + dz, st);
				}
		// couronne de l'oculus
		for (int dx = -4; dx <= 4; dx++)
			for (int dz = -4; dz <= 4; dz++)
				if (BuildKit.onRing(dx, dz, 3.5)) {
					int top = base + 10;
					while (top > base && l.getBlockState(new BlockPos(cx + dx, top, cz + dz)).isAir()) top--;
					set(l, cx + dx, top + 1, cz + dz, Blocks.QUARTZ_BRICKS);
					set(l, cx + dx, top + 2, cz + dz, Blocks.END_ROD);
				}
	}

	// ------------------------------------------------------------------ niches des classes

	private static void niches(ServerLevel l, int cx, int y, int cz) {
		RandomSource rnd = RandomSource.create(130);
		RpgClass[] all = RpgClass.values();
		for (int k = 0; k < all.length; k++) {
			RpgClass c = all[k];
			ArmorSet set = ItemProfiles.classSet(c);
			if (set == null) continue;
			double an = Math.toRadians(k * 36);
			int x = cx + (int) Math.round(Math.cos(an) * NICHE), z = cz + (int) Math.round(Math.sin(an) * NICHE);
			Direction toCentre = inward(x - cx, z - cz);
			// socle à deux niveaux : marche, accent de classe, dalle
			for (Direction d : Direction.Plane.HORIZONTAL) set(l, x + d.getStepX(), y, z + d.getStepZ(), stair(Blocks.POLISHED_DEEPSLATE_STAIRS, d.getOpposite(), false));
			set(l, x, y, z, accent(c));
			set(l, x, y + 1, z, Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState());
			// bougies de part et d'autre
			Direction side = toCentre.getClockWise();
			for (int sgn : new int[]{-1, 1}) {
				int sx = x + side.getStepX() * 2 * sgn, sz = z + side.getStepZ() * 2 * sgn;
				set(l, sx, y, sz, Blocks.POLISHED_DEEPSLATE_WALL);
				set(l, sx, y + 1, sz, Interiors.prop(Interiors.prop(Blocks.CANDLE.defaultBlockState(), "candles", "3"), "lit", "true"));
			}
			var st = net.minecraft.world.entity.EntityTypes.ARMOR_STAND.create(l, net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
			if (st != null) {
				st.setPos(x + 0.5, y + 1.5, z + 0.5);
				float yaw = toCentre.toYRot();
				st.setYRot(yaw);
				st.setYBodyRot(yaw);
				st.setYHeadRot(yaw);
				st.setNoGravity(true);
				st.addTag("rpgmod_vitrine_armure");
				for (int i = 0; i < 4; i++)
					st.setItemSlot(Equipment.ARMOR_SLOTS[i], Equipment.createArmor(set, i, 130, ItemRarity.LEGENDAIRE, rnd));
				l.addFreshEntity(st);
			}
			Caves.label(l, x + 0.5, y + 4.4, z + 0.5, Component.literal("⚜ " + c.displayName + " — " + set.displayName)
					.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), "rpgmod_pantheon");
		}
	}

	// ------------------------------------------------------------------ autel central

	private static void centre(ServerLevel l, int cx, int y, int cz) {
		set(l, cx, y, cz, Blocks.CHISELED_QUARTZ_BLOCK);
		set(l, cx, y + 1, cz, Blocks.LODESTONE);
		set(l, cx, y + 2, cz, Blocks.END_ROD);
		for (Direction d : Direction.Plane.HORIZONTAL) {
			set(l, cx + d.getStepX(), y, cz + d.getStepZ(), stair(Blocks.QUARTZ_STAIRS, d.getOpposite(), false));
			int x2 = cx + d.getStepX() + d.getClockWise().getStepX(), z2 = cz + d.getStepZ() + d.getClockWise().getStepZ();
			set(l, x2, y, z2, Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState());
		}
		Caves.label(l, cx + 0.5, y + 4.2, cz + 0.5, Component.literal("Panthéon des Classes").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD), "rpgmod_pantheon");
		Caves.label(l, cx + 0.5, y + 3.85, cz + 0.5, Component.literal("Emblèmes sur les boss 120+ · Recettes chez l'Armurier et le Joaillier")
				.withStyle(ChatFormatting.GRAY), "rpgmod_pantheon");
		// deux coffres de butin entre les niches, côté est et ouest
		RandomSource r = RandomSource.create(cx * 31L + cz);
		Caves.lootChest(l, new BlockPos(cx + 5, y, cz), 3, Direction.WEST, r);
		Caves.lootChest(l, new BlockPos(cx - 5, y, cz), 3, Direction.EAST, r);
		// Gardien du Panthéon, immobile devant l'autel côté sud (l'entrée du chemin).
		var v = net.minecraft.world.entity.EntityTypes.VILLAGER.create(l, net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
		if (v != null) {
			v.setPos(cx + 0.5, y, cz + 3.5);
			v.setVillagerData(v.getVillagerData().withProfession(l.registryAccess(), net.minecraft.world.entity.npc.villager.VillagerProfession.CLERIC));
			v.setNoAi(true);
			v.setPersistenceRequired();
			v.setYRot(0f);
			v.setYHeadRot(0f);
			v.setYBodyRot(0f);
			v.setCustomName(Component.literal("Gardien du Panthéon").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
			v.setCustomNameVisible(true);
			v.addTag(KEEPER_TAG);
			l.addFreshEntity(v);
		}
	}

	/**
	 * Chemin sinueux (terre battue, bords de gravier et de terre grossière) de la route au sud du Panthéon jusqu'à ses
	 * marches, avec des réverbères.
	 */
	public static void path(ServerLevel l, int cx, int cz, int fromZ, int toZ) {
		int dir = toZ > fromZ ? 1 : -1;
		for (int zr = fromZ, t = 0; zr != toZ; zr += dir, t++) {
			int z = cz + zr;
			int mid = cx + (int) Math.round(Math.sin(t / 5.5) * 1.8);
			for (int w = -2; w <= 2; w++) {
				int x = mid + w;
				int y = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
				BlockPos p = new BlockPos(x, y, z);
				var cur = l.getBlockState(p);
				if (!(cur.is(Blocks.GRASS_BLOCK) || cur.is(Blocks.DIRT) || cur.is(Blocks.COARSE_DIRT) || cur.is(Blocks.PODZOL) || cur.is(Blocks.STONE))) continue;
				double n = BuildKit.noise(x, y, z);
				Block b = Math.abs(w) <= 1 ? Blocks.DIRT_PATH : n < 0.45 ? Blocks.COARSE_DIRT : n < 0.7 ? Blocks.GRAVEL : null;
				if (b != null) l.setBlock(p, b.defaultBlockState(), 2);
				var above = l.getBlockState(p.above());
				if (!above.isAir() && above.canBeReplaced()) l.setBlock(p.above(), Blocks.AIR.defaultBlockState(), 2);
			}
			if (t % 8 == 4) {
				int lx = mid + 3;
				int ly = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, lx, z);
				Village.lamp(l, lx, ly, z);
			}
		}
	}
}
