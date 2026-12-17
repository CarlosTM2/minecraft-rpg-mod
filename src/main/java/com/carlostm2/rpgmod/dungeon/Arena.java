package com.carlostm2.rpgmod.dungeon;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.item.Equipment;
import com.carlostm2.rpgmod.item.ItemRarity;
import com.carlostm2.rpgmod.item.Loot;
import com.carlostm2.rpgmod.mob.Champions;
import com.carlostm2.rpgmod.rpg.Progression;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.world.MobLevels;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Arène des Champions : amphithéâtre ovale (gradins, façade à arcades, quatre portes). On sonne la cloche dorée au
 * bord de la piste pour lancer cinq vagues de monstres du bestiaire à son niveau, la dernière menée par un champion.
 * Récompense : XP, pièces, une pièce d'équipement épique ou mieux, parfois une carte au trésor. Ouvert à tous les
 * niveaux, recharge de 10 minutes.
 */
public final class Arena {
	/** Demi-axes de la piste (x, z), nombre de gradins. */
	public static final int RA = 24, RB = 18, TIERS = 9, WAVES = 5;
	static final String TAG = "rpgmod_arene";
	static final long COOLDOWN = 20L * 60 * 10;
	private static final List<Run> RUNS = new ArrayList<>();
	private static final Map<UUID, Long> LAST = new HashMap<>();

	private Arena() {
	}

	// ================================================================== construction

	/** Distance « elliptique » ramenée à l'échelle du grand axe. */
	static double ed(int dx, int dz) {
		return Math.sqrt((dx / (double) RA) * (dx / (double) RA) + (dz / (double) RB) * (dz / (double) RB)) * RA;
	}

	public static List<Runnable> steps(ServerLevel l, int x, int y, int z) {
		List<Runnable> s = new ArrayList<>();
		s.add(() -> ground(l, x, y, z));
		s.add(() -> stands(l, x, y, z));
		s.add(() -> facade(l, x, y, z));
		s.add(() -> details(l, x, y, z));
		return s;
	}

	private static void set(ServerLevel l, int x, int y, int z, BlockState st) {
		l.setBlock(new BlockPos(x, y, z), st, 2);
	}

	private static void set(ServerLevel l, int x, int y, int z, Block b) {
		set(l, x, y, z, b.defaultBlockState());
	}

	private static BlockState stair(Block b, Direction facing, boolean top) {
		return com.carlostm2.rpgmod.world.Interiors.prop(com.carlostm2.rpgmod.world.Interiors.prop(b.defaultBlockState(), "facing", facing.getSerializedName()),
				"half", top ? "top" : "bottom");
	}

	static Direction out(int dx, int dz) {
		// direction « vers l'extérieur » de l'ellipse (gradient normalisé)
		double gx = dx / (double) (RA * RA), gz = dz / (double) (RB * RB);
		if (Math.abs(gx) >= Math.abs(gz)) return gx >= 0 ? Direction.EAST : Direction.WEST;
		return gz >= 0 ? Direction.SOUTH : Direction.NORTH;
	}

	static boolean gate(int dx, int dz) {
		return Math.abs(dz) <= 1 && Math.abs(dx) > RA - 2 || Math.abs(dx) <= 1 && Math.abs(dz) > RB - 2;
	}

	static double noise(int x, int y, int z) {
		long h = x * 3129871L ^ z * 116129781L ^ y * 1431655765L;
		h = h * h * 42317861L + h * 11L;
		return ((h >> 16) & 0xFFFF) / 65535.0;
	}

	/** Rayon (elliptique) du pied de la façade, et sa hauteur. */
	static final int R0 = RA + 1 + TIERS, H = 19;

	private static void ground(ServerLevel l, int cx, int y, int cz) {
		// Génère d'abord les tronçons voisins : leurs arbres déborderaient sinon plus tard sur l'arène.
		for (int gx = (cx - 56) >> 4; gx <= (cx + 56) >> 4; gx++)
			for (int gz = (cz - 48) >> 4; gz <= (cz + 48) >> 4; gz++) l.getChunk(gx, gz);
		int R = R0 + 4;
		for (int dx = -R - 3; dx <= R + 3; dx++)
			for (int dz = -R - 3; dz <= R + 3; dz++) {
				double d = ed(dx, dz);
				if (d > R + 3) continue;
				int x = cx + dx, z = cz + dz;
				for (int yy = y; yy <= y + H + 8; yy++) {
					BlockPos p = new BlockPos(x, yy, z);
					if (!l.getBlockState(p).isAir()) l.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
				}
				if (d > R + 0.5) continue;
				for (int yy = y - 10; yy < y - 1; yy++) {
					var cur = l.getBlockState(new BlockPos(x, yy, z));
					if (cur.isAir() || cur.canBeReplaced() || cur.is(Blocks.WATER)) set(l, x, yy, z, Blocks.STONE);
				}
				double n = noise(x, y, z);
				Block floor;
				if (d <= 2.6) floor = Blocks.CHISELED_SANDSTONE;
				else if (d <= RA && Math.abs(d - 6) < 0.6) floor = Blocks.CUT_SANDSTONE;
				else if (d <= RA && Math.abs(d - RA + 1.5) < 0.6) floor = Blocks.SMOOTH_SANDSTONE;
				else if (d <= RA) {
					// taches larges (piétinement, gravier) plutôt qu'un semis de points
					double v = Math.sin(x * 0.31) * Math.cos(z * 0.27) + Math.sin((x + z) * 0.19) + (n - 0.5) * 0.5;
					floor = v > 1.15 ? Blocks.COARSE_DIRT : v < -1.25 ? Blocks.GRAVEL : Blocks.SAND;
				}
				else if (d > R0 + 1.5) floor = n < 0.3 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE;
				else floor = Blocks.STONE_BRICKS;
				set(l, x, y - 1, z, floor);
				if (d <= RA) set(l, x, y - 2, z, Blocks.SANDSTONE);
			}
		int rz = (int) Math.ceil(R * RB / (double) RA);
		com.carlostm2.rpgmod.world.BuildKit.skirt(l, cx - R, cz - rz, cx + R, cz + rz, y - 1, 6);
	}

	/** Angle « elliptique » (paramètre de l'ellipse) d'une case. */
	static double ang(int dx, int dz) {
		return Math.atan2(dz / (double) RB, dx / (double) RA);
	}

	private static void stands(ServerLevel l, int cx, int y, int cz) {
		for (int dx = -R0; dx <= R0; dx++)
			for (int dz = -R0; dz <= R0; dz++) {
				double d = ed(dx, dz);
				int x = cx + dx, z = cz + dz;
				boolean g = gate(dx, dz);
				boolean beasts = g && Math.abs(dz) <= 1; // portes des fauves (est et ouest)
				// mur de la piste : 3 de haut, soubassement moussu, couronnement de murets ; grilles aux portes des fauves
				if (d > RA && d <= RA + 1) {
					for (int yy = y; yy <= y + 2; yy++) {
						if (g) set(l, x, yy, z, beasts ? Blocks.IRON_BARS : Blocks.AIR);
						else set(l, x, yy, z, yy == y ? Blocks.MOSSY_STONE_BRICKS : yy == y + 2 ? Blocks.CHISELED_STONE_BRICKS : Blocks.STONE_BRICKS);
					}
					if (!g) set(l, x, y + 3, z, Blocks.STONE_BRICK_WALL);
					continue;
				}
				// gradins : un rang par bloc de rayon ; escaliers de circulation (plus clairs) tous les 30°
				if (d > RA + 1 && d <= R0) {
					int t = (int) Math.ceil(d - RA - 1);
					int top = y + 2 + t;
					if (g) {
						for (int yy = y; yy < y + 4; yy++) set(l, x, yy, z, Blocks.AIR);
						set(l, x, y + 4, z, stair(Blocks.STONE_BRICK_STAIRS, out(dx, dz), true));
						for (int yy = y + 5; yy <= top; yy++) set(l, x, yy, z, Blocks.STONE_BRICKS);
						set(l, x, top, z, stair(Blocks.SANDSTONE_STAIRS, out(dx, dz), false));
						continue;
					}
					double a = ang(dx, dz);
					boolean aisle = Math.abs(Math.sin(a * 6)) < 0.07;
					for (int yy = y; yy < top; yy++) set(l, x, yy, z, Blocks.STONE_BRICKS);
					Block seat = aisle ? Blocks.POLISHED_ANDESITE_STAIRS : t % 3 == 0 ? Blocks.SMOOTH_SANDSTONE_STAIRS : Blocks.SANDSTONE_STAIRS;
					set(l, x, top, z, stair(seat, out(dx, dz), false));
				}
			}
	}

	private static void facade(ServerLevel l, int cx, int y, int cz) {
		Block[] pal = {Blocks.MOSSY_STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.CUT_SANDSTONE};
		int bays = 36;
		for (int dx = -R0 - 4; dx <= R0 + 4; dx++)
			for (int dz = -R0 - 4; dz <= R0 + 4; dz++) {
				double d = ed(dx, dz);
				if (d <= R0 || d > R0 + 2.5) continue;
				int x = cx + dx, z = cz + dz;
				boolean outer = d > R0 + 1.5; // rang extérieur : pilastres en saillie
				double a = ang(dx, dz);
				// position dans la travée : 0 au centre de l'arche, 1 au pilier
				double u = Math.abs(((a / (2 * Math.PI) * bays) % 1 + 1) % 1 - 0.5) * 2;
				boolean pier = u > 0.62;
				if (outer && !pier) continue;
				double half = 0.62; // demi-largeur de l'arche en « u »
				double arc = Math.sqrt(Math.max(0, 1 - (u / half) * (u / half)));
				for (int yy = y; yy <= y + H; yy++) {
					int k = yy - y;
					boolean g = gate(dx, dz) && k <= 4;
					// trois niveaux : grandes arcades (1-5), arcades (8-11), attique à fenêtres carrées (15-16)
					boolean a1 = !pier && k >= 1 && k <= 3 + (int) Math.round(arc * 2);
					boolean a2 = !pier && k >= 8 && k <= 9 + (int) Math.round(arc * 2);
					boolean a3 = !pier && u < 0.3 && (k == 15 || k == 16);
					if (g || (!outer && (a1 || a2 || a3))) {
						set(l, x, yy, z, Blocks.AIR);
						continue;
					}
					BlockState st = com.carlostm2.rpgmod.world.BuildKit.grad(pal, x, yy, z, k / (double) H, 1.4);
					if (outer) st = (k == 6 || k == 13) ? Blocks.CHISELED_SANDSTONE.defaultBlockState() : Blocks.CUT_SANDSTONE.defaultBlockState();
					set(l, x, yy, z, st);
				}
				// cordons entre les niveaux, corniche finale
				if (!outer) {
					set(l, x, y + 6, z, Blocks.SMOOTH_SANDSTONE);
					set(l, x, y + 13, z, Blocks.SMOOTH_SANDSTONE);
				}
				set(l, x, y + H + 1, z, outer ? Blocks.SANDSTONE_WALL.defaultBlockState() : stair(Blocks.SANDSTONE_STAIRS, out(dx, dz).getOpposite(), false));
			}
	}

	private static void details(ServerLevel l, int cx, int y, int cz) {
		// braseros en couronne sur la corniche
		for (int k = 0; k < 18; k++) {
			double a = k * Math.PI / 9 + Math.PI / 18;
			int x = cx + (int) Math.round(Math.cos(a) * (R0 + 1)), z = cz + (int) Math.round(Math.sin(a) * (R0 + 1) * RB / RA);
			set(l, x, y + H + 2, z, Blocks.CAMPFIRE);
		}
		// lanternes sur le mur de la piste
		for (int k = 0; k < 24; k++) {
			double a = k * Math.PI / 12 + Math.PI / 24;
			int x = cx + (int) Math.round(Math.cos(a) * (RA + 0.6)), z = cz + (int) Math.round(Math.sin(a) * (RA + 0.6) * RB / RA);
			if (!gate(x - cx, z - cz)) set(l, x, y + 3, z, Blocks.LANTERN);
		}
		// colonnes brisées sur la piste (abris)
		int[][] cols = {{-11, -6, 4}, {11, 6, 3}, {-9, 8, 2}, {10, -7, 5}};
		for (int[] c : cols) {
			int x = cx + c[0], z = cz + c[1];
			set(l, x, y - 1, z, Blocks.CHISELED_SANDSTONE);
			for (int k = 0; k < c[2]; k++) set(l, x, y + k, z, k == c[2] - 1 ? Blocks.CHISELED_QUARTZ_BLOCK : Blocks.QUARTZ_PILLAR);
			for (Direction d : Direction.Plane.HORIZONTAL) set(l, x + d.getStepX(), y, z + d.getStepZ(), stair(Blocks.SANDSTONE_STAIRS, d.getOpposite(), false));
			set(l, x + 2, y, z + 1, Blocks.COBBLESTONE_SLAB);
			set(l, x - 1, y, z + 2, Blocks.COBBLESTONE_SLAB);
		}
		// loge d'honneur au nord, au-dessus de la cloche
		int bz = cz - RB + 2;
		int ly = y + 2 + 4, lz0 = cz - RB - 4, lz1 = cz - RB - 2;
		for (int x = cx - 4; x <= cx + 4; x++)
			for (int z = lz0 - 1; z <= lz1 + 1; z++) {
				set(l, x, ly, z, Math.abs(x - cx) == 4 || z == lz1 + 1 ? Blocks.GOLD_BLOCK : Blocks.RED_NETHER_BRICKS);
				for (int yy = ly + 1; yy <= ly + 4; yy++) set(l, x, yy, z, Blocks.AIR);
			}
		for (int x : new int[]{cx - 4, cx + 4})
			for (int z : new int[]{lz1 + 1, lz0 - 1})
				for (int yy = ly + 1; yy <= ly + 4; yy++) set(l, x, yy, z, Blocks.QUARTZ_PILLAR);
		for (int x = cx - 5; x <= cx + 5; x++)
			for (int z = lz0 - 2; z <= lz1 + 2; z++) set(l, x, ly + 5, z, Interiors2.slab(Blocks.SMOOTH_QUARTZ_SLAB));
		for (int x = cx - 3; x <= cx + 3; x += 2) set(l, x, ly + 1, lz0, stair(Blocks.DARK_OAK_STAIRS, Direction.NORTH, false));
		set(l, cx, ly + 1, lz0 - 1, Blocks.GOLD_BLOCK);
		set(l, cx, ly + 2, lz0 - 1, Blocks.LANTERN);
		// cloche dorée au bord nord de la piste, sur un socle
		set(l, cx, y - 1, bz, Blocks.GOLD_BLOCK);
		set(l, cx, y, bz, Blocks.GOLD_BLOCK);
		set(l, cx, y + 1, bz, com.carlostm2.rpgmod.world.Interiors.prop(com.carlostm2.rpgmod.world.Interiors.prop(Blocks.BELL.defaultBlockState(),
				"attachment", "floor"), "facing", "south"));
		for (Direction d : Direction.Plane.HORIZONTAL) set(l, cx + d.getStepX(), y, bz + d.getStepZ(), stair(Blocks.POLISHED_BLACKSTONE_STAIRS, d.getOpposite(), false));
		label(l, cx + 0.5, y + 3.4, bz + 0.5, Component.literal("Arène des Champions").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		label(l, cx + 0.5, y + 3.05, bz + 0.5, Component.literal("Sonne la cloche : 5 vagues à ton niveau").withStyle(ChatFormatting.GRAY));
		// râteliers et tonneaux près des portes des fauves
		for (int s : new int[]{-1, 1}) {
			int x = cx + s * (RA - 2);
			set(l, x, y, cz + 3, Blocks.BARREL);
			set(l, x, y, cz - 3, Blocks.GRINDSTONE);
			set(l, x, y, cz + 4, Blocks.HAY_BLOCK);
		}
	}

	/** Petits utilitaires de blocs. */
	static final class Interiors2 {
		static BlockState slab(Block b) {
			return com.carlostm2.rpgmod.world.Interiors.prop(b.defaultBlockState(), "type", "bottom");
		}
	}

	static void label(ServerLevel l, double x, double y, double z, Component text) {
		var a = net.minecraft.world.entity.EntityTypes.ARMOR_STAND.create(l, EntitySpawnReason.STRUCTURE);
		if (a == null) return;
		a.setPos(x, y - 1.8, z);
		a.setInvisible(true);
		a.setNoGravity(true);
		a.setSilent(true);
		a.setCustomName(text);
		a.setCustomNameVisible(true);
		a.addTag("rpgmod_label");
		l.addFreshEntity(a);
	}

	// ================================================================== combats

	public static final class Run {
		final ServerLevel level;
		final BlockPos bell, centre;
		final List<UUID> players = new ArrayList<>();
		final List<Mob> alive = new ArrayList<>();
		final ServerBossEvent bar;
		final int mobLevel;
		int wave = 0, pause = 60, away;
		final long started;
		boolean over;

		Run(ServerLevel level, BlockPos bell, List<ServerPlayer> ps, int mobLevel) {
			this.level = level;
			this.bell = bell;
			this.centre = bell.offset(0, -1, RB - 2);
			this.mobLevel = mobLevel;
			for (ServerPlayer p : ps) players.add(p.getUUID());
			bar = new ServerBossEvent(UUID.randomUUID(), Component.literal("Arène des Champions"), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_6);
			started = level.getGameTime();
		}

		public int wave() {
			return wave;
		}

		public int aliveCount() {
			alive.removeIf(m -> !m.isAlive());
			return alive.size();
		}

		List<ServerPlayer> online() {
			List<ServerPlayer> out = new ArrayList<>();
			for (UUID u : players) {
				ServerPlayer p = level.getServer().getPlayerList().getPlayer(u);
				if (p != null && p.level() == level) out.add(p);
			}
			return out;
		}
	}

	public static void init() {
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(Arena::tick);
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPING.register(srv -> {
			for (Run r : new ArrayList<>(RUNS)) end(r, false, null);
		});
		net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, lvl, hand, hit) -> {
			if (lvl.isClientSide() || !(player instanceof ServerPlayer sp) || !(lvl instanceof ServerLevel sl) || sp.isSpectator()) return InteractionResult.PASS;
			BlockPos pos = hit.getBlockPos();
			if (!sl.getBlockState(pos).is(Blocks.BELL) || !sl.getBlockState(pos.below()).is(Blocks.GOLD_BLOCK)) return InteractionResult.PASS;
			if (hand == net.minecraft.world.InteractionHand.MAIN_HAND) tryStart(sp, sl, pos);
			return InteractionResult.PASS; // la cloche sonne quand même
		});
	}

	public static void tryStart(ServerPlayer sp, ServerLevel l, BlockPos bell) {
		for (Run r : RUNS) if (r.level == l && r.bell.distSqr(bell) < 64 * 64) {
			msg(sp, "Un combat est déjà en cours dans l'arène.", ChatFormatting.GRAY);
			return;
		}
		long now = l.getGameTime(), last = LAST.getOrDefault(sp.getUUID(), Long.MIN_VALUE / 2);
		if (now - last < COOLDOWN) {
			msg(sp, "Le public reprend son souffle (" + ((COOLDOWN - (now - last)) / 1200 + 1) + " min).", ChatFormatting.GRAY);
			return;
		}
		List<ServerPlayer> ps = new ArrayList<>();
		int top = RpgAttachments.get(sp).level();
		for (ServerPlayer o : l.players())
			if (o.distanceToSqr(bell.getX() + 0.5, bell.getY(), bell.getZ() + 0.5) < 24 * 24 && !o.isSpectator()) {
				ps.add(o);
				top = Math.max(top, RpgAttachments.get(o).level());
			}
		if (!ps.contains(sp)) ps.add(sp);
		start(l, bell, ps, Math.max(1, Math.min(Progression.MAX_LEVEL, top)));
	}

	public static Run start(ServerLevel l, BlockPos bell, List<ServerPlayer> ps, int mobLevel) {
		Run r = new Run(l, bell, ps, mobLevel);
		RUNS.add(r);
		// coffre du champion de la victoire précédente : vidé et retiré
		if (l.getBlockState(r.centre).is(Blocks.CHEST)) {
			if (l.getBlockEntity(r.centre) instanceof net.minecraft.world.Container c) c.clearContent();
			l.setBlock(r.centre, Blocks.AIR.defaultBlockState(), 3);
		}
		for (ServerPlayer p : ps) {
			LAST.put(p.getUUID(), l.getGameTime());
			r.bar.addPlayer(p);
			title(p, "Arène des Champions", "Cinq vagues. Le public veut du sang !", ChatFormatting.GOLD);
		}
		l.playSound(null, bell, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 4f, 1f);
		RpgMod.LOGGER.info("Arène lancée en {} ({} joueurs, niveau {})", bell, ps.size(), mobLevel);
		return r;
	}

	/** Force la vague suivante (autotest). */
	public static void nextWave(Run r) {
		r.pause = 0;
		tickRun(r);
	}

	/** Retire les monstres de la vague en cours (autotest). */
	public static void clearWave(Run r) {
		for (Mob m : r.alive) m.discard();
		r.alive.clear();
	}

	public static void abort(Run r) {
		end(r, false, null);
	}

	private static void tick(MinecraftServer srv) {
		for (Run r : new ArrayList<>(RUNS)) tickRun(r);
	}

	static int waveSize(Run r) {
		return 3 + r.wave + 2 * Math.max(0, r.players.size() - 1);
	}

	private static void tickRun(Run r) {
		if (r.over) return;
		List<ServerPlayer> ps = r.online();
		boolean present = false;
		for (ServerPlayer p : ps) if (p.isAlive() && p.distanceToSqr(r.centre.getX(), r.centre.getY(), r.centre.getZ()) < 40 * 40) present = true;
		r.away = present ? 0 : r.away + 1;
		if (r.away > 400) {
			end(r, false, "Tu as quitté l'arène : le combat est perdu.");
			return;
		}
		if (r.wave > 0) {
			int left = r.aliveCount();
			r.bar.setProgress(Math.min(1f, left / (float) Math.max(1, waveSize(r))));
			if (left > 0) return;
			if (r.wave >= WAVES) {
				end(r, true, null);
				return;
			}
			if (r.pause == 60) for (ServerPlayer p : ps) msg(p, "La foule rugit ! Vague " + r.wave + "/" + WAVES + " vaincue.", ChatFormatting.GOLD);
		}
		if (--r.pause > 0) return;
		r.wave++;
		r.pause = 60;
		spawnWave(r, ps);
	}

	@SuppressWarnings("unchecked")
	private static List<EntityType<? extends Mob>> pool() {
		List<EntityType<? extends Mob>> out = new ArrayList<>();
		for (var e : com.carlostm2.rpgmod.mob.Bestiary.all().entrySet()) {
			var k = e.getKey().kind();
			if (e.getKey().weight() <= 0) continue;
			if (k == com.carlostm2.rpgmod.mob.Bestiary.Kind.ZOMBIE || k == com.carlostm2.rpgmod.mob.Bestiary.Kind.SKELETON
					|| k == com.carlostm2.rpgmod.mob.Bestiary.Kind.SPIDER || k == com.carlostm2.rpgmod.mob.Bestiary.Kind.VINDICATOR)
				out.add(e.getValue());
		}
		return out;
	}

	private static void spawnWave(Run r, List<ServerPlayer> ps) {
		ServerLevel l = r.level;
		var types = pool();
		if (types.isEmpty()) return;
		java.util.Random rnd = new java.util.Random(l.getGameTime() ^ r.bell.asLong());
		int n = waveSize(r);
		r.bar.setName(Component.literal("Vague " + r.wave + "/" + WAVES + (r.wave == WAVES ? " — le Champion" : "")).withStyle(ChatFormatting.BOLD));
		for (ServerPlayer p : ps) title(p, "Vague " + r.wave, r.wave == WAVES ? "Le Champion entre dans l'arène !" : "Les grilles se lèvent", ChatFormatting.WHITE);
		// une ou deux espèces par vague, entrées par les portes est et ouest
		EntityType<? extends Mob> a = types.get(rnd.nextInt(types.size())), b = types.get(rnd.nextInt(types.size()));
		for (int i = 0; i < n; i++) {
			Mob m = (i % 2 == 0 ? a : b).create(l, EntitySpawnReason.EVENT);
			if (m == null) continue;
			int side = i % 2 == 0 ? 1 : -1;
			double x = r.centre.getX() + 0.5 + side * (RA - 3) + rnd.nextGaussian(), z = r.centre.getZ() + 0.5 + rnd.nextGaussian() * 2;
			m.setPos(x, r.centre.getY() + 1.1, z);
			((AttachmentTarget) m).setAttached(MobLevels.LEVEL, r.mobLevel);
			MobLevels.apply(m, r.mobLevel);
			m.setHealth(m.getMaxHealth());
			m.addTag(TAG);
			m.setPersistenceRequired();
			l.addFreshEntity(m);
			if (r.wave == WAVES && i == 0) Champions.promote(m, Champions.Affix.values()[rnd.nextInt(Champions.Affix.values().length)]);
			if (!ps.isEmpty()) m.setTarget(ps.get(i % ps.size()));
			r.alive.add(m);
			l.sendParticles(ParticleTypes.CLOUD, x, r.centre.getY() + 1.5, z, 10, 0.4, 0.6, 0.4, 0.02);
		}
		l.playSound(null, r.centre, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 2f, 1.4f);
	}

	private static void end(Run r, boolean won, String why) {
		if (r.over) return;
		r.over = true;
		RUNS.remove(r);
		r.bar.removeAllPlayers();
		for (Mob m : r.alive) if (m.isAlive()) m.discard();
		List<ServerPlayer> ps = r.online();
		if (!won) {
			for (UUID u : r.players) LAST.computeIfPresent(u, (k, v) -> v - COOLDOWN / 2);
			if (why != null) for (ServerPlayer p : ps) msg(p, why, ChatFormatting.RED);
			return;
		}
		ServerLevel l = r.level;
		long secs = (l.getGameTime() - r.started) / 20;
		// coffre du champion au centre de la piste
		l.setBlock(r.centre, Blocks.CHEST.defaultBlockState(), 3);
		for (int k = 0; k < 3; k++) com.carlostm2.rpgmod.world.Ruins.fill(l, r.centre, r.mobLevel + 3, l.getRandom());
		com.carlostm2.rpgmod.mob.Mimics.unmark(l, r.centre);
		for (ServerPlayer p : ps) {
			if (p.distanceToSqr(r.centre.getX(), r.centre.getY(), r.centre.getZ()) > 64 * 64) continue;
			msg(p, "Temps : " + secs / 60 + " min " + secs % 60 + " s. Le coffre du champion t'attend au centre de la piste.", ChatFormatting.GOLD);
			reward(p, r.mobLevel);
			title(p, "Victoire !", "La foule scande ton nom", ChatFormatting.GOLD);
		}
		l.playSound(null, r.centre, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 2f, 1f);
		l.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, r.centre.getX() + 0.5, r.centre.getY() + 3, r.centre.getZ() + 0.5, 100, 4, 2, 4, 0.4);
	}

	public static void reward(ServerPlayer p, int lvl) {
		var rnd = p.getRandom();
		int xp = Progression.xpToNext(Math.max(1, lvl)) / 4;
		Progression.addXp(p, xp);
		com.carlostm2.rpgmod.item.Economy.give(p, Math.round(40 + lvl * lvl * 1.5f));
		ItemRarity rar = rnd.nextFloat() < 0.1f ? ItemRarity.LEGENDAIRE : ItemRarity.EPIQUE;
		var set = Loot.randomSet(lvl, rnd, s -> !s.armorPieces().isEmpty());
		var pcs = set.armorPieces();
		give(p, Equipment.createArmor(set, pcs.get(rnd.nextInt(pcs.size())), lvl, rar, rnd));
		if (rnd.nextFloat() < 0.35f) give(p, new ItemStack(com.carlostm2.rpgmod.item.Treasure.CARTE_AU_TRESOR));
		if (rnd.nextFloat() < 0.5f) give(p, new ItemStack(com.carlostm2.rpgmod.item.Treasure.FIOLE_D_ETOILE, 2));
		if (rnd.nextFloat() < 0.15f) give(p, new ItemStack(com.carlostm2.rpgmod.item.Pets.OEUF_MYSTERE));
		com.carlostm2.rpgmod.title.Titles.count(p, "arene", 1);
		msg(p, "Récompense de l'arène : " + xp + " XP, des pièces et une pièce d'équipement.", ChatFormatting.YELLOW);
	}

	private static void give(ServerPlayer p, ItemStack s) {
		if (!p.getInventory().add(s) && !s.isEmpty()) p.spawnAtLocation(p.level(), s);
	}

	private static void msg(ServerPlayer p, String s, ChatFormatting c) {
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal(s).withStyle(c));
	}

	private static void title(ServerPlayer p, String t, String sub, ChatFormatting c) {
		p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(Component.literal(t).withStyle(c, ChatFormatting.BOLD)));
		p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(Component.literal(sub).withStyle(ChatFormatting.GRAY)));
	}

	public static boolean active() {
		return !RUNS.isEmpty();
	}
}
