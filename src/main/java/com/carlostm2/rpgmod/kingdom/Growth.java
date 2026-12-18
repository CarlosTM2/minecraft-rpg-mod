package com.carlostm2.rpgmod.kingdom;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.world.BuildKit;
import com.carlostm2.rpgmod.world.Interiors;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Croissance des capitales (inspirée des colonies qui s'étendent par quartiers) : autour du faubourg, les terres se
 * partagent en trois anneaux — le cœur (puits, étals, ateliers) à 64 blocs, les champs et enclos à 76, les confins
 * (scierie, mine) à 88. Toutes les 10 minutes de jeu passées près d'une capitale, une nouvelle parcelle se bâtit et
 * c'est annoncé ; chaque quartier a son panneau, chaque atelier son artisan nommé, les matériaux suivent le style du
 * peuple. Des réverbères éclairent le chemin circulaire.
 */
public final class Growth {
	public static final AttachmentType<Map<String, Integer>> STAGE = AttachmentRegistry.create(RpgMod.id("croissance"),
			b -> b.persistent(Codec.unboundedMap(Codec.STRING, Codec.INT)).initializer(HashMap::new));
	public static final AttachmentType<Map<String, Long>> LAST = AttachmentRegistry.create(RpgMod.id("croissance_temps"),
			b -> b.persistent(Codec.unboundedMap(Codec.STRING, Codec.LONG)).initializer(HashMap::new));
	static final long PERIOD = 20L * 60 * 10;

	public enum Plot {
		PUITS("un puits", 64), ETAL("un étal de marché", 64), ATELIER("un atelier", 64),
		CHAMP("un champ", 76), ENCLOS("un enclos", 76), SCIERIE("une scierie", 88), MINE("une mine", 88),
		TAVERNE("une taverne", 64), BIBLIOTHEQUE("une bibliothèque", 76);

		final String label;
		final int radius;

		Plot(String label, int radius) {
			this.label = label;
			this.radius = radius;
		}
	}

	/** Ordre de croissance ; les trois premières parcelles sont bâties avec le faubourg. */
	static final Plot[] ORDER = {Plot.PUITS, Plot.ATELIER, Plot.CHAMP, Plot.ETAL, Plot.TAVERNE, Plot.ENCLOS, Plot.SCIERIE, Plot.CHAMP,
			Plot.MINE, Plot.BIBLIOTHEQUE, Plot.ATELIER, Plot.ENCLOS, Plot.ETAL, Plot.CHAMP};
	static final String[] ZONE = {"Le Cœur", "Les Champs", "Les Confins"};

	public static void init() {
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(Growth::tick);
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(srv -> work());
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPING.register(srv -> flush());
	}

	static AttachmentTarget at(ServerLevel l) {
		return (AttachmentTarget) l.getServer().overworld();
	}

	public static int stage(ServerLevel l, Kingdom k) {
		return at(l).getAttachedOrCreate(STAGE).getOrDefault(k.id, 0);
	}

	/** Lance la parcelle suivante en chantier animé (comme la croissance en jeu). */
	public static boolean nextSite(ServerLevel l, Kingdom k, BlockPos capital) {
		return next(l, k, capital, true);
	}

	/** Bâtit les {@code n} premières parcelles d'une capitale (appelé avec le faubourg, ou par les tests). */
	public static void grow(ServerLevel l, Kingdom k, BlockPos capital, int n) {
		for (int i = 0; i < n; i++) if (!next(l, k, capital, false)) break;
	}

	private static void tick(MinecraftServer srv) {
		if (srv.getTickCount() % 400 != 17) return;
		ServerLevel ow = srv.overworld();
		Map<String, Boolean> built = ((AttachmentTarget) ow).getAttachedOrCreate(Kingdoms.BUILT);
		long now = ow.getGameTime();
		for (Kingdom k : Kingdom.values()) {
			if (!built.getOrDefault("faubourg_" + k.id, false)) continue;
			if (stage(ow, k) >= ORDER.length) continue;
			BlockPos c = Kingdoms.capital(ow, k);
			if (c == null) continue;
			boolean near = false;
			for (ServerPlayer p : ow.players()) if (p.blockPosition().distSqr(c.atY(p.getBlockY())) < 220 * 220) near = true;
			if (!near) continue;
			// Une parcelle se bâtit quand la commande de la ville est livrée (/rpg ville).
			if (!CityProgress.complete(ow, k)) continue;
			setLast(ow, k, now);
			if (next(ow, k, c, true)) CityProgress.reset(ow, k);
			CityProgress.outerWall(ow, k, c);
		}
	}

	private static void setLast(ServerLevel l, Kingdom k, long t) {
		Map<String, Long> m = new HashMap<>(at(l).getAttachedOrCreate(LAST));
		m.put(k.id, t);
		at(l).setAttached(LAST, m);
	}

	/** Angles libres (radians) d'un anneau : jamais à l'est (la merveille), décalés des maisons du faubourg. */
	static List<Double> angles(Plot p) {
		List<Double> out = new ArrayList<>();
		int n = p.radius == 64 ? 9 : p.radius == 76 ? 11 : 13;
		for (int i = 0; i < n; i++) {
			double a = i * 2 * Math.PI / n + 0.21;
			if (Math.cos(a) > 0.6) continue;
			out.add(a);
		}
		return out;
	}

	/** Bâtit la parcelle suivante ; renvoie false quand il n'y en a plus. */
	static boolean next(ServerLevel l, Kingdom k, BlockPos capital, boolean announce) {
		Map<String, Integer> st = new HashMap<>(at(l).getAttachedOrCreate(STAGE));
		int s = st.getOrDefault(k.id, 0);
		if (s >= ORDER.length) return false;
		Plot p = ORDER[s];
		int zoneFirst = 1;
		for (int i = 0; i < s; i++) if (ORDER[i].radius == p.radius) zoneFirst = 0;
		st.put(k.id, s + 1);
		// chaque anneau garde son propre curseur d'angle : un terrain impropre (eau, pente) passe à l'emplacement suivant
		String cur = k.id + "_a" + p.radius;
		List<Double> as = angles(p);
		int idx = st.getOrDefault(cur, 0);
		boolean ok = false;
		Growth g = null;
		int x = 0, z = 0;
		while (!ok && idx < as.size()) {
			double a = as.get(idx++);
			x = capital.getX() + (int) Math.round(Math.cos(a) * p.radius);
			z = capital.getZ() + (int) Math.round(Math.sin(a) * p.radius);
			g = new Growth(l, k, x, z, capital, RandomSource.create(capital.asLong() + s * 7919L + idx));
			if (announce) g.ops = new ArrayList<>();
			ok = g.build(p);
		}
		st.put(cur, idx);
		at(l).setAttached(STAGE, st);
		if (g == null) return true;
		if (ok && zoneFirst == 1) g.zoneSign(p);
		if (s == 0) g.lamps();
		if (ok && g.ops != null) g.startSite(p);
		if (ok && announce)
			for (ServerPlayer pl : l.players())
				if (pl.blockPosition().distSqr(capital.atY(pl.getBlockY())) < 300 * 300)
					com.carlostm2.rpgmod.net.Ui.say(pl, Component.literal("✦ " + k.name + " s'agrandit : les bâtisseurs commencent " + p.label + " (" + ZONE[zone(p)] + ").")
							.withStyle(st2 -> st2.withColor(k.color)));
		RpgMod.LOGGER.info("Croissance de {} : {} en {} {} ({})", k.name, p, x, z, ok ? "bâti" : "terrain impropre");
		return true;
	}

	static int zone(Plot p) {
		return p.radius == 64 ? 0 : p.radius == 76 ? 1 : 2;
	}

	// ================================================================== construction

	private final ServerLevel l;
	private final Kingdom k;
	private final Kingdom.Style s;
	private final int cx, cz;
	private int y;
	private final BlockPos capital;
	private final RandomSource r;
	private final Direction f;

	private Growth(ServerLevel l, Kingdom k, int cx, int cz, BlockPos capital, RandomSource r) {
		this.l = l;
		this.k = k;
		this.s = k.style;
		this.cx = cx;
		this.cz = cz;
		this.capital = capital;
		this.r = r;
		int dx = capital.getX() - cx, dz = capital.getZ() - cz;
		this.f = Math.abs(dx) >= Math.abs(dz) ? (dx > 0 ? Direction.EAST : Direction.WEST) : (dz > 0 ? Direction.SOUTH : Direction.NORTH);
	}

	private void set(int x, int yy, int z, BlockState st) {
		BlockPos q = new BlockPos(cx + x, y + yy, cz + z);
		if (ops != null) ops.add(new Object[]{q, st});
		else l.setBlock(q, st, 2);
	}

	// ------------------------------------------------------------------ chantiers (à la MineColonies)

	/** Blocs à poser un à un (chantier animé), ou null pour une construction immédiate. */
	private List<Object[]> ops;

	/** Chantier en cours : les blocs sont posés de bas en haut par le bâtisseur, quelques-uns par tick. */
	static final class Site {
		final ServerLevel l;
		final List<Object[]> ops;
		final BlockPos center;
		final Kingdom k;
		final String label, zone;
		final net.minecraft.world.entity.Entity builder;
		final List<BlockPos> scaffold;
		int i;

		Site(ServerLevel l, List<Object[]> ops, BlockPos center, Kingdom k, String label, String zone, net.minecraft.world.entity.Entity builder, List<BlockPos> scaffold) {
			this.l = l;
			this.ops = ops;
			this.center = center;
			this.k = k;
			this.label = label;
			this.zone = zone;
			this.builder = builder;
			this.scaffold = scaffold;
		}
	}

	static final List<Site> SITES = new ArrayList<>();
	/** Blocs posés par tick et par chantier : un atelier (~400 blocs) se monte en une trentaine de secondes. */
	static final int PER_TICK = 1;

	private static void work() {
		for (Site site : new ArrayList<>(SITES)) {
			for (int n = 0; n < PER_TICK && site.i < site.ops.size(); n++) {
				Object[] o = site.ops.get(site.i++);
				BlockPos q = (BlockPos) o[0];
				site.l.setBlock(q, (BlockState) o[1], 3);
				if (site.i % 6 == 0) {
					site.l.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, q.getX() + 0.5, q.getY() + 0.5, q.getZ() + 0.5, 2, 0.2, 0.2, 0.2, 0.01);
					site.l.playSound(null, q, ((BlockState) o[1]).getSoundType().getPlaceSound(), net.minecraft.sounds.SoundSource.BLOCKS, 0.6f, 1f);
				}
				if (site.builder != null && site.i % 20 == 0) site.builder.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, new net.minecraft.world.phys.Vec3(q.getX() + 0.5, q.getY() + 0.5, q.getZ() + 0.5));
			}
			if (site.i >= site.ops.size()) finish(site);
		}
	}

	private static void finish(Site site) {
		SITES.remove(site);
		for (BlockPos q : site.scaffold) if (site.l.getBlockState(q).is(Blocks.SCAFFOLDING)) site.l.setBlock(q, Blocks.AIR.defaultBlockState(), 3);
		if (site.builder != null) site.builder.discard();
		for (ServerPlayer pl : site.l.players())
			if (pl.blockPosition().distSqr(site.center.atY(pl.getBlockY())) < 300 * 300)
				com.carlostm2.rpgmod.net.Ui.say(pl, Component.literal("✦ " + site.k.name + " : " + site.label + " est terminé (" + site.zone + ").").withStyle(st -> st.withColor(site.k.color)));
	}

	/** Termine tous les chantiers d'un coup (arrêt du serveur). */
	static void flush() {
		for (Site site : new ArrayList<>(SITES)) {
			while (site.i < site.ops.size()) {
				Object[] o = site.ops.get(site.i++);
				site.l.setBlock((BlockPos) o[0], (BlockState) o[1], 3);
			}
			finish(site);
		}
	}

	public static void flushForTest() {
		flush();
	}

	public static int sites() {
		return SITES.size();
	}

	private void set(int x, int yy, int z, Block b) {
		set(x, yy, z, b.defaultBlockState());
	}

	private BlockState stair(Block b, Direction facing, boolean top) {
		BlockState st = b.defaultBlockState();
		if (!st.hasProperty(net.minecraft.world.level.block.StairBlock.FACING)) return st;
		return Interiors.prop(Interiors.prop(st, "facing", facing.getSerializedName()), "half", top ? "top" : "bottom");
	}

	private BlockState log(String axis) {
		BlockState st = s.log().defaultBlockState();
		return st.hasProperty(net.minecraft.world.level.block.RotatedPillarBlock.AXIS) ? Interiors.prop(st, "axis", axis) : st;
	}

	private void label(double yy, String text, ChatFormatting c) {
		com.carlostm2.rpgmod.world.Caves.label(l, cx + 0.5, y + yy, cz + 0.5, Component.literal(text).withStyle(c), "rpgmod_croissance");
	}

	/** Parcelle en cours de construction (pour étiqueter son habitant). */
	private Plot building;

	private boolean build(Plot p) {
		building = p;
		for (int gx = (cx - 10) >> 4; gx <= (cx + 10) >> 4; gx++)
			for (int gz = (cz - 10) >> 4; gz <= (cz + 10) >> 4; gz++) l.getChunk(gx, gz);
		y = (com.carlostm2.rpgmod.world.Terrain.ground(l, cx, cz) + 1);
		for (int a = -4; a <= 4; a += 4)
			for (int b = -4; b <= 4; b += 4) {
				int h = (com.carlostm2.rpgmod.world.Terrain.ground(l, cx + a, cz + b) + 1);
				if (com.carlostm2.rpgmod.world.Terrain.water(l, cx + a, cz + b) || Math.abs(h - y) > 6) return false;
			}
		// parcelle aplanie ; le soubassement descend dans la pente (fondation de pierre)
		for (int a = -5; a <= 5; a++)
			for (int b = -5; b <= 5; b++) {
				for (int yy = 0; yy <= 12; yy++) {
					BlockPos q = new BlockPos(cx + a, y + yy, cz + b);
					if (!l.getBlockState(q).isAir()) l.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
				}
				for (int yy = -6; yy < 0; yy++) {
					BlockPos q = new BlockPos(cx + a, y + yy, cz + b);
					var cur = l.getBlockState(q);
					if (cur.isAir() || cur.canBeReplaced() || cur.is(Blocks.WATER))
						l.setBlock(q, (yy == -1 ? Blocks.GRASS_BLOCK : Math.abs(a) == 5 || Math.abs(b) == 5 ? s.base() : Blocks.DIRT).defaultBlockState(), 2);
				}
			}
		BuildKit.skirt(l, cx - 5, cz - 5, cx + 5, cz + 5, y - 1, 4);
		switch (p) {
			case PUITS -> well();
			case ETAL -> stall();
			case ATELIER -> workshop();
			case CHAMP -> field();
			case ENCLOS -> pen();
			case SCIERIE -> sawmill();
			case MINE -> mine();
			case TAVERNE -> tavern();
			case BIBLIOTHEQUE -> library();
		}
		path();
		return true;
	}

	/** Lance le chantier : échafaudages aux angles, bâtisseur, blocs triés de bas en haut. */
	private void startSite(Plot p) {
		ops.sort(java.util.Comparator.comparingInt(o -> ((BlockPos) o[0]).getY()));
		List<BlockPos> scaffold = new ArrayList<>();
		for (int a : new int[]{-5, 5})
			for (int b : new int[]{-5, 5})
				for (int yy = 0; yy <= 6; yy++) {
					BlockPos q = new BlockPos(cx + a, y + yy, cz + b);
					if (l.getBlockState(q).isAir()) {
						l.setBlock(q, Blocks.SCAFFOLDING.defaultBlockState(), 3);
						scaffold.add(q);
					}
				}
		var v = EntityTypes.VILLAGER.create(l, EntitySpawnReason.STRUCTURE);
		if (v != null) {
			v.setPos(cx + f.getStepX() * 4 + 0.5, y, cz + f.getStepZ() * 4 + 0.5);
			v.setVillagerData(v.getVillagerData().withProfession(l.registryAccess(), net.minecraft.world.entity.npc.villager.VillagerProfession.MASON));
			v.setNoAi(true);
			v.setPersistenceRequired();
			v.setCustomName(Component.literal(name() + ", bâtisseur").withStyle(ChatFormatting.GOLD));
			v.setCustomNameVisible(true);
			v.addTag("rpgmod_batisseur");
			l.addFreshEntity(v);
		}
		SITES.add(new Site(l, ops, new BlockPos(cx, y, cz), k, Character.toUpperCase(p.label.charAt(0)) + p.label.substring(1), ZONE[zone(p)], v, scaffold));
		ops = null;
	}

	/** Allée vers le chemin circulaire (vers la capitale). */
	private void path() {
		for (int k2 = 5; k2 <= 26; k2++) {
			int px = cx + f.getStepX() * k2, pz = cz + f.getStepZ() * k2;
			if ((px - capital.getX()) * (px - capital.getX()) + (pz - capital.getZ()) * (pz - capital.getZ()) < 40 * 40) break;
			int py = (com.carlostm2.rpgmod.world.Terrain.ground(l, px, pz) + 1) - 1;
			BlockPos q = new BlockPos(px, py, pz);
			var st = l.getBlockState(q);
			if (st.is(Blocks.GRASS_BLOCK) || st.is(Blocks.DIRT) || st.is(Blocks.SAND) || st.is(Blocks.SNOW_BLOCK) || st.is(Blocks.RED_SAND) || st.is(Blocks.PODZOL))
				l.setBlock(q, Blocks.DIRT_PATH.defaultBlockState(), 2);
		}
	}

	private void zoneSign(Plot p) {
		int sx = f.getStepX() * 6, sz = f.getStepZ() * 6;
		set(sx, 0, sz, s.fence());
		set(sx, 1, sz, s.fence());
		set(sx, 2, sz, s.light());
		com.carlostm2.rpgmod.world.Caves.label(l, cx + sx + 0.5, y + 3.4, cz + sz + 0.5,
				Component.literal(ZONE[zone(p)] + " — " + k.name).withStyle(st -> st.withColor(k.color).withBold(true)), "rpgmod_croissance");
		// coffre du quartier et sa torche
		set(sx + (f.getAxis() == Direction.Axis.X ? 0 : 1), 0, sz + (f.getAxis() == Direction.Axis.X ? 1 : 0), Blocks.BARREL);
	}

	/** Réverbères tous les 30° sur le chemin circulaire. */
	private void lamps() {
		for (int i = 0; i < 12; i++) {
			double a = i * Math.PI / 6;
			int x = capital.getX() + (int) Math.round(Math.cos(a) * (Suburbs.RING + 2)), z = capital.getZ() + (int) Math.round(Math.sin(a) * (Suburbs.RING + 2));
			int yy = (com.carlostm2.rpgmod.world.Terrain.ground(l, x, z) + 1);
			if (l.getBlockState(new BlockPos(x, yy - 1, z)).is(Blocks.WATER)) continue;
			com.carlostm2.rpgmod.world.Village.lamp(l, x, yy, z);
		}
	}

	private net.minecraft.world.entity.npc.villager.Villager worker(int x, int z,
			net.minecraft.resources.ResourceKey<net.minecraft.world.entity.npc.villager.VillagerProfession> prof, String job) {
		var v = EntityTypes.VILLAGER.create(l, EntitySpawnReason.STRUCTURE);
		if (v == null) return null;
		v.setPos(cx + x + 0.5, y, cz + z + 0.5);
		v.setVillagerData(v.getVillagerData().withProfession(l.registryAccess(), prof));
		v.setNoAi(true);
		v.setPersistenceRequired();
		float yaw = f.toYRot();
		v.setYRot(yaw);
		v.setYHeadRot(yaw);
		v.setYBodyRot(yaw);
		v.setCustomName(Component.literal(name() + ", " + job).withStyle(ChatFormatting.YELLOW));
		v.setCustomNameVisible(true);
		v.addTag("rpgmod_habitant");
		if (building != null) {
			v.addTag(Upgrades.PLOT_TAG + building.name().toLowerCase());
			v.addTag(Upgrades.KINGDOM_TAG + k.id);
		}
		l.addFreshEntity(v);
		return v;
	}

	/** Taverne : salle couverte, comptoir, tonneaux, tables ; l'aubergiste (bâtiment) et un conteur qui donne des quêtes. */
	private void tavern() {
		for (int a = -4; a <= 4; a++)
			for (int b = -3; b <= 3; b++) {
				set(a, -1, b, s.floor());
				boolean edge = Math.abs(a) == 4 || Math.abs(b) == 3;
				for (int yy = 0; yy <= 3; yy++)
					if (edge && !(b == -3 && Math.abs(a) <= 1 && yy <= 1) && !(Math.abs(b) == 3 && yy == 2 && Math.abs(a) == 2))
					{
						if (Math.abs(a) == 4 && Math.abs(b) == 3) set(a, yy, b, log("y"));
						else set(a, yy, b, s.daub());
					}
				set(a, 4, b, s.planks());
			}
		for (int a = -5; a <= 5; a++) {
			set(a, 4, -4, stair(s.roofStairs(), Direction.SOUTH, false));
			set(a, 4, 4, stair(s.roofStairs(), Direction.NORTH, false));
			set(a, 5, -3, stair(s.roofStairs(), Direction.SOUTH, false));
			set(a, 5, 3, stair(s.roofStairs(), Direction.NORTH, false));
			for (int b = -2; b <= 2; b++) set(a, 5, b, s.planks());
		}
		for (int a = -3; a <= -1; a++) set(a, 0, 2, Interiors.prop(Blocks.SPRUCE_SLAB.defaultBlockState(), "type", "top"));
		set(-3, 0, 1, Blocks.BARREL);
		set(-3, 1, 2, Blocks.BARREL);
		set(3, 0, 2, Blocks.BARREL);
		for (int a : new int[]{1, 3}) {
			set(a, 0, -1, s.fence());
			set(a, 1, -1, Interiors.prop(Blocks.SPRUCE_PRESSURE_PLATE.defaultBlockState(), "powered", "false"));
		}
		set(0, 3, 0, Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
		set(2, 0, 2, Blocks.CAMPFIRE.defaultBlockState().setValue(net.minecraft.world.level.block.CampfireBlock.LIT, false));
		worker(-2, 1, net.minecraft.world.entity.npc.villager.VillagerProfession.BUTCHER, "tavernier");
		Plot keep = building;
		building = null;
		var teller = worker(2, 0, net.minecraft.world.entity.npc.villager.VillagerProfession.CARTOGRAPHER, "conteur");
		building = keep;
		if (teller != null) teller.addTag(com.carlostm2.rpgmod.quest.QuestGivers.TAG);
	}

	/** Bibliothèque : rayonnages, table d'enchantement, pupitre ; un bibliothécaire. */
	private void library() {
		for (int a = -4; a <= 4; a++)
			for (int b = -4; b <= 4; b++) {
				set(a, -1, b, s.floor());
				boolean edge = Math.abs(a) == 4 || Math.abs(b) == 4;
				for (int yy = 0; yy <= 4; yy++)
					if (edge && !(b == -4 && a == 0 && yy <= 1)) {
						if (Math.abs(a) == 4 && Math.abs(b) == 4) set(a, yy, b, log("y"));
						else if (yy == 2 && (a == 0 || b == 0)) set(a, yy, b, Blocks.GLASS_PANE);
						else set(a, yy, b, s.daub());
					}
				set(a, 5, b, s.planks());
			}
		for (int a = -3; a <= 3; a++)
			for (int yy = 0; yy <= 2; yy++) {
				set(a, yy, 3, Blocks.BOOKSHELF);
				if (Math.abs(a) >= 2) set(a, yy, -3, Blocks.BOOKSHELF);
			}
		for (int b = -2; b <= 2; b++) for (int yy = 0; yy <= 1; yy++) {
			set(-3, yy, b, Blocks.BOOKSHELF);
			set(3, yy, b, Blocks.BOOKSHELF);
		}
		set(0, 0, 0, Blocks.ENCHANTING_TABLE);
		set(1, 0, 2, Blocks.LECTERN);
		set(0, 4, 0, Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
		worker(-1, 1, net.minecraft.world.entity.npc.villager.VillagerProfession.LIBRARIAN, "bibliothécaire");
	}

	String name() {
		String[] n = switch (k) {
			case SYLVAELLE -> new String[]{"Aelar", "Lyria", "Thandor", "Ilyana", "Faelen", "Sylwen"};
			case GOR_THAK -> new String[]{"Grok", "Urzag", "Mograk", "Shaga", "Durbash", "Ghorza"};
			case KHAZ_DURIM -> new String[]{"Borin", "Dvalin", "Hilda", "Thrain", "Gunnhild", "Brokk"};
			case PYRRHOS -> new String[]{"Syrax", "Ignara", "Vhaedra", "Kaelor", "Ashka", "Pyrron"};
			case UMBRA -> new String[]{"Veyl", "Nyx", "Morwen", "Sable", "Ombryn", "Isolde"};
			default -> new String[]{"Aldric", "Maëlle", "Gauthier", "Ysolde", "Baudouin", "Clémence"};
		};
		return n[r.nextInt(n.length)];
	}

	// ------------------------------------------------------------------ parcelles

	private void well() {
		for (int a = -1; a <= 1; a++)
			for (int b = -1; b <= 1; b++) {
				set(a, -1, b, s.base());
				set(a, 0, b, a == 0 && b == 0 ? Blocks.WATER.defaultBlockState() : s.base().defaultBlockState());
				if (a == 0 && b == 0) for (int yy = -4; yy < 0; yy++) set(0, yy, 0, Blocks.WATER);
			}
		for (int a : new int[]{-1, 1}) for (int b : new int[]{-1, 1}) for (int yy = 1; yy <= 2; yy++) set(a, yy, b, s.fence());
		for (int a = -2; a <= 2; a++) {
			set(a, 3, -1, stair(s.roofStairs(), Direction.SOUTH, false));
			set(a, 3, 1, stair(s.roofStairs(), Direction.NORTH, false));
			set(a, 3, 0, s.planks());
		}
		set(0, 2, 0, Blocks.IRON_CHAIN);
		set(2, 0, 2, Blocks.BARREL);
		label(4.6, "Puits", ChatFormatting.GRAY);
		worker(2, 2, net.minecraft.world.entity.npc.villager.VillagerProfession.CLERIC, "porteur d'eau");
	}

	private void stall() {
		// comptoir et auvent en pente (escaliers du toit du peuple), marchandises
		for (int a = -2; a <= 2; a++) {
			set(a, 0, -1, Interiors.prop(Blocks.SPRUCE_SLAB.defaultBlockState(), "type", "top"));
			set(a, 3, -2, stair(s.roofStairs(), Direction.NORTH, true));
			set(a, 3, -1, stair(s.roofStairs(), Direction.SOUTH, false));
			set(a, 3, 0, stair(s.roofStairs(), Direction.SOUTH, false));
			set(a, 4, 1, s.planks());
		}
		for (int a : new int[]{-2, 2}) for (int yy = 0; yy <= 3; yy++) set(a, yy, 1, log("y"));
		for (int a : new int[]{-2, 2}) for (int yy = 0; yy <= 2; yy++) set(a, yy, -2, s.fence());
		Block[] goods = {Blocks.MELON, Blocks.PUMPKIN, Blocks.HAY_BLOCK, Blocks.BARREL, Blocks.DECORATED_POT};
		for (int a = -1; a <= 1; a++) set(a, 0, 1, goods[r.nextInt(goods.length)]);
		set(0, 1, -1, Interiors.prop(Interiors.prop(Blocks.CANDLE.defaultBlockState(), "candles", "2"), "lit", "true"));
		worker(0, 0, net.minecraft.world.entity.npc.villager.VillagerProfession.FARMER, "marchand");
	}

	private void workshop() {
		// atelier ouvert : quatre poteaux, toit à deux pans, établi, enclume, four
		for (int a : new int[]{-3, 3}) for (int b : new int[]{-2, 2}) for (int yy = 0; yy <= 3; yy++) set(a, yy, b, log("y"));
		for (int a = -4; a <= 4; a++) {
			set(a, 4, -3, stair(s.roofStairs(), Direction.SOUTH, false));
			set(a, 5, -2, stair(s.roofStairs(), Direction.SOUTH, false));
			set(a, 6, -1, stair(s.roofStairs(), Direction.SOUTH, false));
			set(a, 4, 3, stair(s.roofStairs(), Direction.NORTH, false));
			set(a, 5, 2, stair(s.roofStairs(), Direction.NORTH, false));
			set(a, 6, 1, stair(s.roofStairs(), Direction.NORTH, false));
			set(a, 6, 0, s.planks());
		}
		for (int b = -2; b <= 2; b++) for (int yy = 4; yy <= 5; yy++) if (Math.abs(b) < 6 - yy + 1) {
			set(-3, yy, b, s.daub());
			set(3, yy, b, s.daub());
		}
		for (int a = -3; a <= 3; a++) for (int b = -2; b <= 2; b++) set(a, -1, b, s.floor());
		set(-2, 0, 1, Blocks.ANVIL);
		set(-1, 0, 1, Blocks.SMITHING_TABLE);
		set(1, 0, 1, Blocks.BLAST_FURNACE);
		set(2, 0, 1, Blocks.GRINDSTONE);
		set(2, 0, -1, Blocks.BARREL);
		set(0, 3, 0, Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
		com.carlostm2.rpgmod.world.Caves.lootChest(l, new BlockPos(cx - 2, y, cz - 1), 1, Direction.EAST, r);
		worker(0, 0, net.minecraft.world.entity.npc.villager.VillagerProfession.ARMORER, "artisan");
	}

	private void field() {
		Block[] crops = {Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES, Blocks.BEETROOTS};
		Block crop = crops[r.nextInt(crops.length)];
		for (int a = -4; a <= 4; a++)
			for (int b = -4; b <= 4; b++) {
				boolean border = Math.abs(a) == 4 || Math.abs(b) == 4;
				if (border) {
					set(a, -1, b, Blocks.GRASS_BLOCK);
					boolean gate = b == -4 && a == 0;
					set(a, 0, b, gate ? Interiors.prop(Blocks.OAK_FENCE_GATE.defaultBlockState(), "facing", "north") : s.fence().defaultBlockState());
					continue;
				}
				if (a == 0 && b == 0) {
					set(0, -1, 0, Blocks.WATER);
					continue;
				}
				set(a, -1, b, Interiors.prop(Blocks.FARMLAND.defaultBlockState(), "moisture", "7"));
				BlockState c = crop.defaultBlockState();
				int max = crop == Blocks.BEETROOTS ? 3 : 7;
				set(a, 0, b, Interiors.prop(c, "age", String.valueOf(Math.max(2, max - r.nextInt(3)))));
			}
		// épouvantail
		set(3, 0, 3, Blocks.AIR);
		set(3, -1, 3, Blocks.DIRT);
		set(3, 0, 3, s.fence());
		set(3, 1, 3, Blocks.HAY_BLOCK);
		set(3, 2, 3, Interiors.prop(Blocks.CARVED_PUMPKIN.defaultBlockState(), "facing", "north"));
		set(-3, 1, -4, s.light());
		worker(0, 5, net.minecraft.world.entity.npc.villager.VillagerProfession.FARMER, "fermier");
	}

	private void pen() {
		for (int a = -4; a <= 4; a++)
			for (int b = -4; b <= 4; b++) {
				set(a, -1, b, Blocks.GRASS_BLOCK);
				if (Math.abs(a) == 4 || Math.abs(b) == 4)
					set(a, 0, b, b == -4 && a == 0 ? Interiors.prop(Blocks.OAK_FENCE_GATE.defaultBlockState(), "facing", "north") : s.fence().defaultBlockState());
			}
		set(-3, 0, 3, Blocks.HAY_BLOCK);
		set(-2, 0, 3, Blocks.HAY_BLOCK);
		set(3, 0, 3, Blocks.WATER_CAULDRON);
		set(4, 1, 4, s.light());
		var types = List.of(EntityTypes.SHEEP, EntityTypes.COW, EntityTypes.PIG, EntityTypes.CHICKEN);
		var t = types.get(r.nextInt(types.size()));
		for (int i = 0; i < 3; i++) {
			var m = t.create(l, EntitySpawnReason.STRUCTURE);
			if (m == null) continue;
			m.setPos(cx + 0.5 + i - 1, y, cz + 0.5);
			m.setPersistenceRequired();
			l.addFreshEntity(m);
		}
		worker(0, 5, net.minecraft.world.entity.npc.villager.VillagerProfession.SHEPHERD, "éleveur");
	}

	private void sawmill() {
		// piles de rondins, plancher, scie (tailleur de pierre), bûcheron
		for (int a = -4; a <= 4; a++) for (int b = -4; b <= 4; b++) set(a, -1, b, (a + b) % 3 == 0 ? Blocks.COARSE_DIRT : Blocks.DIRT_PATH);
		for (int a = -3; a <= 1; a++)
			for (int h = 0; h < 2; h++) {
				set(a, h, 2, log("x"));
				set(a, h, 3, log("x"));
			}
		set(-1, 2, 2, log("x"));
		set(-2, 2, 3, log("x"));
		for (int a = 1; a <= 3; a++) set(a, 0, -2, Interiors.prop(Blocks.SPRUCE_SLAB.defaultBlockState(), "type", "top"));
		set(2, 1, -2, Blocks.STONECUTTER);
		set(-3, 0, -2, log("y"));
		set(3, 0, 1, Blocks.BARREL);
		worker(0, 0, net.minecraft.world.entity.npc.villager.VillagerProfession.FLETCHER, "bûcheron");
		label(3.2, "Scierie", ChatFormatting.GRAY);
	}

	private void mine() {
		// entrée boisée qui plonge vers les filons : escalier, soutènements, rails, torches, minerais visibles
		Direction d = f.getOpposite();
		int dx = d.getStepX(), dz = d.getStepZ();
		int sx = d.getClockWise().getStepX(), sz = d.getClockWise().getStepZ();
		for (int k2 = 0; k2 < 12; k2++) {
			int depth = Math.min(k2, 9);
			for (int w = -1; w <= 1; w++) {
				int x = dx * (k2 - 3) + sx * w, z = dz * (k2 - 3) + sz * w;
				for (int yy = -depth; yy <= -depth + 3; yy++) set(x, yy, z, Blocks.AIR);
				set(x, -depth - 1, z, s.base());
				if (w == 0 && k2 < 10) set(x, -depth, z, stair(Blocks.COBBLESTONE_STAIRS, d.getOpposite(), false));
				// parois : pierre et minerais
				int wx = x + sx * (w < 0 ? -1 : 1) * (Math.abs(w) == 1 ? 1 : 0);
				int wz = z + sz * (w < 0 ? -1 : 1) * (Math.abs(w) == 1 ? 1 : 0);
				if (Math.abs(w) == 1) for (int yy = -depth; yy <= -depth + 2; yy++) {
					double n = BuildKit.noise(cx + wx, y + yy, cz + wz);
					set(wx, yy, wz, n < 0.12 ? Blocks.COAL_ORE : n < 0.2 ? Blocks.IRON_ORE : n < 0.23 ? Blocks.COPPER_ORE : Blocks.STONE);
				}
			}
			if (k2 % 3 == 0) {
				int x = dx * (k2 - 3), z = dz * (k2 - 3);
				for (int yy = -depth; yy <= -depth + 2; yy++) {
					set(x + sx * 2, yy, z + sz * 2, log("y"));
					set(x - sx * 2, yy, z - sz * 2, log("y"));
				}
				for (int w = -2; w <= 2; w++) set(x + sx * w, -depth + 3, z + sz * w, log(d.getAxis() == Direction.Axis.X ? "z" : "x"));
				set(x + sx, -depth + 2, z + sz, Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
			}
		}
		// palier du fond : rails, wagonnet, coffre
		int bx = dx * 9, bz = dz * 9;
		for (int k2 = 0; k2 < 3; k2++) set(bx + dx * k2, -9, bz + dz * k2, Blocks.RAIL);
		com.carlostm2.rpgmod.world.Caves.lootChest(l, new BlockPos(cx + bx + sx, y - 9, cz + bz + sz), 1, d.getOpposite(), r);
		// cadre d'entrée en surface
		for (int yy = 0; yy <= 3; yy++) {
			set(-dx * 3 + sx * 2, yy, -dz * 3 + sz * 2, log("y"));
			set(-dx * 3 - sx * 2, yy, -dz * 3 - sz * 2, log("y"));
		}
		for (int w = -2; w <= 2; w++) set(-dx * 3 + sx * w, 4, -dz * 3 + sz * w, log(d.getAxis() == Direction.Axis.X ? "z" : "x"));
		worker(-dx * 4 + sx * 3, -dz * 4 + sz * 3, net.minecraft.world.entity.npc.villager.VillagerProfession.TOOLSMITH, "mineur");
		label(5.2, "Mine", ChatFormatting.GRAY);
	}
}
