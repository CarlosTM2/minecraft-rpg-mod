package com.carlostm2.rpgmod.raid;

import com.carlostm2.rpgmod.dungeon.DungeonInstance;
import com.carlostm2.rpgmod.dungeon.Dungeons;
import com.carlostm2.rpgmod.item.Economy;
import com.carlostm2.rpgmod.item.Equipment;
import com.carlostm2.rpgmod.item.ItemRarity;
import com.carlostm2.rpgmod.item.Loot;
import com.carlostm2.rpgmod.item.RpgItems;
import com.carlostm2.rpgmod.mob.Bosses;
import com.carlostm2.rpgmod.rpg.Progression;
import com.carlostm2.rpgmod.world.MobLevels;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Une partie de raid : arène ronde (rayon 18) avec un mur et des piliers lumineux. Vagues successives
 * (5 s de répit entre chaque), puis les deux boss ensemble. Mort : retour au bord de l'arène.
 */
public final class RaidInstance {
	static final int RADIUS = 18, WALL = 6;
	private static final int FLAGS = 2 | 16;
	public static final String MOB_TAG = Dungeons.MOB_TAG;

	final Raid def;
	final ServerLevel level;
	final BlockPos center;
	final List<UUID> party = new ArrayList<>();
	private final Map<UUID, DungeonReturn> returns = new HashMap<>();
	private final Map<UUID, ServerPlayer> refs = new HashMap<>();
	private final List<Mob> alive = new ArrayList<>();
	private final List<Mob> bosses = new ArrayList<>();
	private final List<ServerBossEvent> eliteBars = new ArrayList<>();
	/** -1 : avant la première vague ; de 0 à waves-1 : vagues ; waves : boss. */
	private int wave = -1, pause = 60, age, closing = -1, empty;
	boolean finished;
	int slot = -1;
	/** Variante Blizzard : rafales périodiques, seuls les piliers protègent. */
	boolean blizzard;
	// Sanctuaire des Éléments : zones marquées sous les joueurs, puis boucliers à 66 % et 33 %.
	private int zoneCd = 160, zoneWarn = -1, shieldTicks = 0;
	private final List<double[]> zones = new ArrayList<>();
	private boolean shield66, shield33;
	public static final String SHIELD_TAG = "rpgmod_bouclier_elementaire";
	private int gustCd = 600, gustWarn = -1;

	record DungeonReturn(ServerLevel level, double x, double y, double z) {
	}

	RaidInstance(Raid def, ServerLevel level, BlockPos center) {
		this.def = def;
		this.level = level;
		this.center = center;
	}

	public ServerLevel level() {
		return level;
	}

	public boolean isFinished() {
		return finished;
	}

	public List<Mob> aliveMobs() {
		return List.copyOf(alive);
	}

	public int wave() {
		return wave;
	}

	public double[] entrance() {
		return new double[]{center.getX() - RADIUS + 3.5, center.getY() + 1, center.getZ() + 0.5};
	}

	boolean contains(net.minecraft.world.entity.Entity e) {
		double dx = e.getX() - center.getX() - 0.5, dz = e.getZ() - center.getZ() - 0.5;
		return e.level() == level && dx * dx + dz * dz < (RADIUS + 6) * (RADIUS + 6) && e.getY() > center.getY() - 8;
	}

	// ------------------------------------------------------------------ construction

	private com.carlostm2.rpgmod.world.BuildQueue.Ops ops;

	private void set(int x, int y, int z, Block b) {
		if (ops != null) ops.add(x, y, z, b.defaultBlockState());
		else level.setBlock(new BlockPos(x, y, z), b.defaultBlockState(), FLAGS);
	}

	/** Écritures de l'arène, faites ensuite par la file de construction. */
	com.carlostm2.rpgmod.world.BuildQueue.Ops plan() {
		ops = new com.carlostm2.rpgmod.world.BuildQueue.Ops();
		build();
		var out = ops;
		ops = null;
		return out;
	}

	void build() {
		Raid.Arena a = def.arena();
		int cx = center.getX(), cy = center.getY(), cz = center.getZ();
		int r2 = RADIUS * RADIUS, outer = (RADIUS + 1) * (RADIUS + 1);
		for (int x = -RADIUS - 2; x <= RADIUS + 2; x++) {
			for (int z = -RADIUS - 2; z <= RADIUS + 2; z++) {
				int d = x * x + z * z;
				if (d > outer + RADIUS) continue;
				boolean wall = d > r2;
				// Sol : anneaux concentriques et motif au centre.
				int ring = (int) Math.sqrt(d);
				set(cx + x, cy, cz + z, ring % 5 == 0 || (Math.abs(x) == Math.abs(z) && ring < 6) ? a.pattern() : a.floor());
				set(cx + x, cy - 1, cz + z, a.wall());
				for (int y = 1; y <= WALL + 2; y++) set(cx + x, cy + y, cz + z, wall && y <= WALL ? a.wall() : Blocks.AIR);
				// Créneaux.
				if (wall && (x + z) % 2 == 0) set(cx + x, cy + WALL + 1, cz + z, a.wall());
			}
		}
		// Piliers lumineux tout autour.
		for (int k = 0; k < 8; k++) {
			double ang = k * Math.PI / 4;
			int px = cx + (int) Math.round(Math.cos(ang) * (RADIUS - 2)), pz = cz + (int) Math.round(Math.sin(ang) * (RADIUS - 2));
			for (int y = 1; y <= 3; y++) set(px, cy + y, pz, a.wall());
			set(px, cy + 4, pz, a.light());
		}
		set(cx, cy, cz, a.light() == Blocks.END_ROD ? Blocks.CRYING_OBSIDIAN : a.light());
		if (def.id().equals("crepuscule")) eclipseDecor(cx, cy, cz);
	}

	/**
	 * Arène du Crépuscule : sol partagé entre le jour (pierre dorée) et la nuit (obsidienne pleureuse), huit obélisques
	 * au-delà du rempart, et une éclipse suspendue au-dessus de l'arène (disque noir et couronne de lumière).
	 */
	private void eclipseDecor(int cx, int cy, int cz) {
		for (int x = -RADIUS; x <= RADIUS; x++)
			for (int z = -RADIUS; z <= RADIUS; z++) {
				int d2 = x * x + z * z;
				if (d2 > RADIUS * RADIUS) continue;
				int ring = (int) Math.sqrt(d2);
				boolean day = x > 0;
				if (ring % 5 == 0 || Math.abs(x) <= 0) set(cx + x, cy, cz + z, day ? Blocks.GILDED_BLACKSTONE : Blocks.CRYING_OBSIDIAN);
				else if ((ring + Math.floorMod(x + z, 2)) % 3 == 0) set(cx + x, cy, cz + z, day ? Blocks.SMOOTH_SANDSTONE : Blocks.OBSIDIAN);
			}
		for (int k = 0; k < 8; k++) {
			double ang = k * Math.PI / 4 + Math.PI / 8;
			int ox = cx + (int) Math.round(Math.cos(ang) * (RADIUS + 5)), oz = cz + (int) Math.round(Math.sin(ang) * (RADIUS + 5));
			for (int y = 0; y <= 16; y++)
				for (int dx = -1; dx <= 1; dx++)
					for (int dz = -1; dz <= 1; dz++) {
						int w = y < 3 ? 1 : y < 13 ? (Math.abs(dx) + Math.abs(dz) <= 1 ? 1 : 0) : (dx == 0 && dz == 0 ? 1 : 0);
						if (w == 0) continue;
						set(ox + dx, cy + y, oz + dz, y % 4 == 0 ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.DEEPSLATE_BRICKS);
					}
			set(ox, cy + 17, oz, k % 2 == 0 ? Blocks.SHROOMLIGHT : Blocks.SEA_LANTERN);
		}
		// l'éclipse : disque sombre de rayon 9 et couronne lumineuse, 30 blocs au-dessus du sol
		int ey = cy + 30;
		for (int x = -13; x <= 13; x++)
			for (int z = -13; z <= 13; z++) {
				double d = Math.sqrt(x * x + z * z);
				if (d <= 9.4) set(cx + x, ey, cz + z, Blocks.BLACKSTONE);
				else if (d <= 11.4) set(cx + x, ey, cz + z, (int) (Math.atan2(z, x) * 6) % 2 == 0 ? Blocks.SHROOMLIGHT : Blocks.GLOWSTONE);
				else if (d <= 13 && Math.floorMod((int) Math.round(Math.atan2(z, x) * 8), 3) == 0) set(cx + x, ey, cz + z, Blocks.SHROOMLIGHT);
			}
	}

	// ------------------------------------------------------------------ déroulement

	void enter(List<ServerPlayer> players) {
		double[] e = entrance();
		for (ServerPlayer p : players) {
			party.add(p.getUUID());
			refs.put(p.getUUID(), p);
			returns.put(p.getUUID(), new DungeonReturn(p.level(), p.getX(), p.getY(), p.getZ()));
			DungeonInstance.tp(p, level, e[0], e[1], e[2]);
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("⚔ RAID : " + def.name() + " — niveau " + def.level()).withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal(def.lore()).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal(def.waves() + " vagues, puis deux boss. Première vague dans 3 secondes.").withStyle(ChatFormatting.GOLD));
			com.carlostm2.rpgmod.net.Ui.say(p, leaveButton());
		}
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

	private List<ServerPlayer> players() {
		List<ServerPlayer> out = new ArrayList<>();
		for (UUID id : party) {
			ServerPlayer p = player(id);
			if (p != null && !p.isRemoved() && !p.hasDisconnected() && p.isAlive() && contains(p)) out.add(p);
		}
		return out;
	}

	private BlockPos randomSpot(RandomSource r, double minR, double maxR) {
		double ang = r.nextDouble() * Math.PI * 2, d = minR + r.nextDouble() * (maxR - minR);
		return new BlockPos(center.getX() + (int) Math.round(Math.cos(ang) * d), center.getY() + 1, center.getZ() + (int) Math.round(Math.sin(ang) * d));
	}

	private void prepare(Mob m, int lvl) {
		lvl = Math.min(MobLevels.V1_MAX_LEVEL, lvl);
		((AttachmentTarget) m).setAttached(MobLevels.LEVEL, lvl);
		MobLevels.apply(m, lvl);
		m.setHealth(m.getMaxHealth());
		m.setPersistenceRequired();
		m.addTag(MOB_TAG);
		List<ServerPlayer> ps = players();
		if (!ps.isEmpty()) m.setTarget(ps.get(level.getRandom().nextInt(ps.size())));
	}

	private void spawnWave(int w) {
		wave = w;
		alive.clear();
		RandomSource r = level.getRandom();
		int n = Math.max(1, players().size());
		int count = 5 + w * 2 + n * 3;
		for (int k = 0; k < count; k++) {
			EntityType<? extends Mob> type = def.mobs().get(r.nextInt(def.mobs().size())).get();
			Mob m = type.create(level, EntitySpawnReason.MOB_SUMMONED);
			if (m == null) continue;
			BlockPos p = randomSpot(r, 6, RADIUS - 3);
			m.setPos(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
			prepare(m, def.level() - 2 + w);
			level.addFreshEntity(m);
			alive.add(m);
			level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, m.getX(), m.getY() + 0.5, m.getZ(), 10, 0.3, 0.5, 0.3, 0.02);
		}
		level.playSound(null, center, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 2f, 1f);
		for (ServerPlayer p : players()) {
			p.sendOverlayMessage(Component.literal("Vague " + (w + 1) + " / " + def.waves() + " — " + alive.size() + " ennemis").withStyle(ChatFormatting.RED));
		}
	}

	private void spawnBosses() {
		wave = def.waves();
		alive.clear();
		int n = Math.max(1, players().size());
		for (int i = 0; i < def.bosses().size(); i++) {
			Mob b = def.bosses().get(i).get().create(level, EntitySpawnReason.MOB_SUMMONED);
			if (b == null) continue;
			b.setPos(center.getX() + 0.5 + (i == 0 ? -5 : 5), center.getY() + 1, center.getZ() + 0.5);
			prepare(b, def.level() + 2);
			// Boss de raid : bien plus solides qu'en donjon, et un peu plus par joueur.
			double hp = (b instanceof Bosses.Boss ? 2.0 : 10.0) + 1.0 * (n - 1);
			add(b, Attributes.MAX_HEALTH, hp, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
			add(b, Attributes.ATTACK_DAMAGE, 0.4, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
			add(b, Attributes.KNOCKBACK_RESISTANCE, 0.8, AttributeModifier.Operation.ADD_VALUE);
			String name = def.bossNames().get(i);
			if (name != null) b.setCustomName(Component.literal(name));
			if (!(b instanceof Bosses.Boss)) {
				add(b, Attributes.SCALE, 1.4, AttributeModifier.Operation.ADD_VALUE);
				b.addTag(Dungeons.ELITE_TAG);
				b.setGlowingTag(true);
				ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), b.getDisplayName(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
				eliteBars.add(bar);
				b.addTag("rpgmod_raidbar_" + (eliteBars.size() - 1));
			}
			b.setHealth(b.getMaxHealth());
			level.addFreshEntity(b);
			bosses.add(b);
			alive.add(b);
			level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, b.getX(), b.getY() + 1, b.getZ(), 1, 0, 0, 0, 0);
		}
		level.playSound(null, center, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1.5f, 0.6f);
		for (ServerPlayer p : players()) {
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("☠ Les seigneurs du raid entrent dans l'arène !").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
		}
	}

	private static void add(Mob m, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> a, double v, AttributeModifier.Operation op) {
		AttributeInstance inst = m.getAttribute(a);
		if (inst != null) inst.addOrReplacePermanentModifier(new AttributeModifier(Identifier.fromNamespaceAndPath("rpgmod", "raid_boss"), v, op));
	}

	/** Appelé toutes les 10 ticks. Renvoie false quand la partie est terminée. */
	boolean tick() {
		age += 10;
		List<ServerPlayer> ps = players();
		if (blizzard && !finished && closing < 0 && wave >= 0) blizzardTick(ps);
		if (def.id().equals(Raids.SANCTUAIRE) && !finished && closing < 0 && wave >= def.waves()) elementalTick(ps);
		if (closing >= 0) {
			closing -= 10;
			if (closing <= 0) {
				close();
				return false;
			}
			return true;
		}
		empty = ps.isEmpty() ? empty + 10 : 0;
		if (empty > 600 || age > 20 * 60 * 40) {
			close();
			return false;
		}
		// Barres des boss « élites ».
		int bi = 0;
		for (Mob b : bosses) {
			if (b instanceof Bosses.Boss) continue;
			if (bi >= eliteBars.size()) break;
			ServerBossEvent bar = eliteBars.get(bi++);
			bar.setProgress(b.isAlive() ? Math.max(0, b.getHealth() / b.getMaxHealth()) : 0);
			if (!b.isAlive()) bar.removeAllPlayers();
			else for (ServerPlayer p : ps) if (!bar.getPlayers().contains(p)) bar.addPlayer(p);
		}
		alive.removeIf(m -> !m.isAlive() || m.isRemoved());
		// Un monstre ne doit pas rester sans cible, ni sortir de l'arène.
		for (Mob m : alive) {
			if (m.getTarget() == null && !ps.isEmpty()) m.setTarget(ps.get(level.getRandom().nextInt(ps.size())));
			if (!contains(m)) m.teleportTo(center.getX() + 0.5, center.getY() + 1, center.getZ() + 0.5);
		}
		if (wave >= def.waves()) {
			if (alive.isEmpty()) victory(ps);
			return true;
		}
		if (alive.isEmpty()) {
			if (pause > 0) {
				if (pause == 100 && wave >= 0) {
					for (ServerPlayer p : ps) p.sendOverlayMessage(Component.literal(wave + 1 < def.waves()
							? "Vague repoussée ! La suivante arrive dans 5 secondes…" : "Dernière vague repoussée… le sol tremble.").withStyle(ChatFormatting.GREEN));
				}
				pause -= 10;
				return true;
			}
			pause = 100;
			if (wave + 1 >= def.waves()) spawnBosses();
			else spawnWave(wave + 1);
		}
		return true;
	}

	/**
	 * Mécaniques du Sanctuaire (toutes les 10 ticks, pendant le combat de boss) :
	 * - toutes les 8 s, un cercle se dessine sous chaque joueur ; 2 s plus tard il explose (35 % des PV max) ;
	 * - à 66 % puis 33 % des PV, l'Avatar se couvre d'un bouclier (20 s max) : seul l'élément qui bat son élément
	 *   du moment le perce (les autres coups font 10 %). Il change d'élément toutes les 12 s : il faut suivre.
	 */
	private void elementalTick(List<ServerPlayer> ps) {
		Mob boss = bosses.isEmpty() ? null : bosses.get(0);
		if (boss == null || !boss.isAlive()) return;
		var el = com.carlostm2.rpgmod.rpg.ElementStats.elementOf(boss);
		// Zones à éviter.
		if (zoneWarn >= 0) {
			zoneWarn -= 10;
			for (double[] z : zones) ring(z[0], z[1], z[2], 2.5, el == null ? 0xFF4040 : el.color);
			if (zoneWarn <= 0) {
				zoneWarn = -1;
				for (double[] z : zones) {
					level.sendParticles(ParticleTypes.EXPLOSION, z[0], z[1] + 0.5, z[2], 1, 0, 0, 0, 0);
					for (ServerPlayer p : ps) {
						if (Math.pow(p.getX() - z[0], 2) + Math.pow(p.getZ() - z[2], 2) <= 2.5 * 2.5 && Math.abs(p.getY() - z[1]) < 3) {
							p.hurtServer(level, level.damageSources().magic(), p.getMaxHealth() * 0.35f);
							p.sendOverlayMessage(Component.literal("Tu étais dans la zone !").withStyle(ChatFormatting.RED));
						}
					}
				}
				level.playSound(null, center, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.2f, 1.2f);
				zones.clear();
			}
		} else if ((zoneCd -= 10) <= 0) {
			zoneCd = 160;
			zoneWarn = 40;
			zones.clear();
			for (ServerPlayer p : ps) zones.add(new double[]{p.getX(), p.getY(), p.getZ()});
			for (ServerPlayer p : ps) p.sendOverlayMessage(Component.literal("⚠ Un cercle se forme sous tes pieds : bouge !").withStyle(ChatFormatting.GOLD));
		}
		// Boucliers élémentaires.
		float ratio = boss.getHealth() / boss.getMaxHealth();
		if (!shield66 && ratio <= 0.66f || shield66 && !shield33 && ratio <= 0.33f) {
			if (!shield66) shield66 = true;
			else shield33 = true;
			shieldTicks = 400;
			boss.addTag(SHIELD_TAG);
		}
		if (boss.entityTags().contains(SHIELD_TAG)) {
			shieldTicks -= 10;
			var counter = el == null ? null : el.counter();
			ring(boss.getX(), boss.getY(), boss.getZ(), 2.2, el == null ? 0xFFFFFF : el.color);
			if (shieldTicks % 40 == 0 && counter != null) {
				for (ServerPlayer p : ps) p.sendOverlayMessage(Component.literal("◆ Bouclier de " + el.displayName + " : seul l'élément " + counter.displayName + " le perce !")
						.withStyle(st -> st.withColor(counter.color)));
			}
			if (shieldTicks <= 0) {
				boss.removeTag(SHIELD_TAG);
				for (ServerPlayer p : ps) p.sendOverlayMessage(Component.literal("Le bouclier se dissipe.").withStyle(ChatFormatting.GRAY));
			}
		}
	}

	private void ring(double x, double y, double z, double r, int color) {
		var dust = new net.minecraft.core.particles.DustParticleOptions(color, 1.5f);
		for (int k = 0; k < 20; k++) {
			double a = k * Math.PI / 10;
			level.sendParticles(dust, x + Math.cos(a) * r, y + 0.2, z + Math.sin(a) * r, 1, 0, 0, 0, 0);
		}
	}

	/** Pour les tests : déclenche le bouclier comme à 66 %. */
	public void forceShield(Mob boss) {
		shield66 = true;
		shieldTicks = 400;
		boss.addTag(SHIELD_TAG);
	}

	/** Les 8 piliers lumineux de l'arène. */
	private List<double[]> pillars() {
		List<double[]> l = new ArrayList<>();
		for (int k = 0; k < 8; k++) {
			double ang = k * Math.PI / 4;
			l.add(new double[]{center.getX() + Math.round(Math.cos(ang) * (RADIUS - 2)) + 0.5, center.getZ() + Math.round(Math.sin(ang) * (RADIUS - 2)) + 0.5});
		}
		return l;
	}

	private boolean sheltered(ServerPlayer p) {
		for (double[] c : pillars()) if (Math.pow(p.getX() - c[0], 2) + Math.pow(p.getZ() - c[1], 2) <= 3.2 * 3.2) return true;
		return false;
	}

	/** Toutes les 30 s environ : alerte 5 s avant, puis la rafale gèle et blesse ceux qui ne sont pas à l'abri d'un pilier. */
	private void blizzardTick(List<ServerPlayer> ps) {
		if (gustWarn >= 0) {
			gustWarn -= 10;
			for (double[] c : pillars())
				level.sendParticles(ParticleTypes.SNOWFLAKE, c[0], center.getY() + 1.2, c[1], 12, 1.6, 0.4, 1.6, 0.01);
			if (gustWarn <= 0) {
				gustWarn = -1;
				level.playSound(null, center, SoundEvents.ELYTRA_FLYING, SoundSource.HOSTILE, 2f, 0.5f);
				for (ServerPlayer p : ps) {
					level.sendParticles(ParticleTypes.SNOWFLAKE, p.getX(), p.getY() + 1, p.getZ(), 60, 1.5, 1, 1.5, 0.3);
					if (sheltered(p)) {
						p.sendOverlayMessage(Component.literal("Le pilier te protège de la rafale.").withStyle(ChatFormatting.AQUA));
						continue;
					}
					p.hurtServer(level, level.damageSources().freeze(), p.getMaxHealth() * 0.35f);
					p.setTicksFrozen(Math.min(400, p.getTicksFrozen() + 200));
					p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, 100, 2));
					p.sendOverlayMessage(Component.literal("La rafale de givre te transperce !").withStyle(ChatFormatting.RED));
				}
			}
			return;
		}
		gustCd -= 10;
		if (gustCd > 0) return;
		gustCd = 560 + level.getRandom().nextInt(120);
		gustWarn = 100;
		level.playSound(null, center, SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 2f, 0.7f);
		for (ServerPlayer p : ps) {
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("❄ Le blizzard se lève : abrite-toi près d'un pilier lumineux dans 5 secondes !").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
			p.sendOverlayMessage(Component.literal("❄ Rafale dans 5 s — va près d'un pilier !").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
		}
	}

	private void victory(List<ServerPlayer> ps) {
		finished = true;
		closing = 200;
		for (ServerBossEvent bar : eliteBars) bar.removeAllPlayers();
		RandomSource r = level.getRandom();
		for (ServerPlayer p : ps) {
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✔ RAID " + def.name() + (blizzard ? " (Blizzard)" : "") + " réussi ! Retour dans 10 secondes.").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
			if (blizzard) {
				com.carlostm2.rpgmod.title.Titles.count(p, "blizzard", 1);
				// Récompense en plus : un coffret du champion.
				ItemStack c = com.carlostm2.rpgmod.item.LootBags.stack(com.carlostm2.rpgmod.item.LootBags.Tier.COFFRET);
				if (!p.getInventory().add(c)) p.spawnAtLocation(level, c);
			}
			Progression.addXp(p, 4 * Progression.xpToNext(Math.min(Progression.MAX_LEVEL - 1, def.level())));
			Economy.give(p, def.level() * def.level() * 10 + 500);
			int lvl = Math.min(com.carlostm2.rpgmod.rpg.Progression.MAX_LEVEL, def.level() + 3);
			java.util.List<ItemStack> chest = new java.util.ArrayList<>();
			for (int k = 0; k < 2; k++) {
				ItemRarity rarity = Loot.rollRarity(r, lvl, 120);
				if (rarity.ordinal() < ItemRarity.EPIQUE.ordinal()) rarity = ItemRarity.EPIQUE;
				if (rarity.ordinal() > ItemRarity.MYTHIQUE.ordinal()) rarity = ItemRarity.MYTHIQUE;
				ItemStack prize;
				float f = r.nextFloat();
				if (f < 0.35f) prize = Equipment.createSetJewel(Loot.randomSet(lvl, r, s -> s.jewelCount() > 0), r.nextInt(4), lvl, rarity, r);
				else if (f < 0.7f) {
					var set = Loot.randomSet(lvl, r, s -> !s.armorPieces().isEmpty());
					var pcs = set.armorPieces();
					prize = Equipment.createArmor(set, pcs.get(r.nextInt(pcs.size())), lvl, rarity, r);
				} else prize = RpgItems.create(com.carlostm2.rpgmod.prof.Recipes.classWeapon(p), lvl, rarity, r);
				chest.add(prize);
			}
			// Trophée unique du raid (35 %).
			var trophy = com.carlostm2.rpgmod.item.FreeGear.byId("trophee_raid_" + def.id());
			if (trophy != null && r.nextFloat() < 0.35f) chest.add(com.carlostm2.rpgmod.item.FreeGear.unique(trophy));
			com.carlostm2.rpgmod.mount.Mounts.bonusDrop(p, lvl, 0.12, chest);
			com.carlostm2.rpgmod.item.LootBags.addTo(chest, r.nextFloat() < 0.1f ? com.carlostm2.rpgmod.item.LootBags.Tier.RELIQUAIRE : com.carlostm2.rpgmod.item.LootBags.Tier.COFFRET);
			com.carlostm2.rpgmod.item.SlotMachine.play(p, "Trésor du raid : " + def.name(), chest);
			if (def.id().equals(Raids.SANCTUAIRE)) {
				// Une pièce de panoplie élémentaire garantie.
				var els = new java.util.ArrayList<com.carlostm2.rpgmod.item.ArmorSet>();
				for (var as : com.carlostm2.rpgmod.item.ArmorSet.values()) if (as.element() != null) els.add(as);
				var es = els.get(r.nextInt(els.size()));
				var pcs = es.armorPieces();
				ItemStack piece = Equipment.createArmor(es, pcs.get(r.nextInt(pcs.size())), lvl, ItemRarity.LEGENDAIRE, r);
				if (!p.getInventory().add(piece)) p.spawnAtLocation(level, piece);
			}
			com.carlostm2.rpgmod.title.Titles.count(p, "raids", 1);
			com.carlostm2.rpgmod.title.Titles.count(p, "raid_" + def.id(), 1);
			// Raids d'Ascension : matériaux du palier du joueur en plus.
			if (def.level() >= 150) {
				ItemStack m = new ItemStack(com.carlostm2.rpgmod.item.Materials.item(com.carlostm2.rpgmod.dungeon.ElementTrial.tierMaterial(
						com.carlostm2.rpgmod.rpg.RpgAttachments.get(p).level())), 5 + r.nextInt(4));
				if (!p.getInventory().add(m)) p.spawnAtLocation(level, m);
			}
		}
		level.playSound(null, center, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.5f, 1f);
	}

	static Component leaveButton() {
		return Component.literal("[Quitter le raid]").withStyle(st -> st.withColor(ChatFormatting.RED).withUnderlined(true)
				.withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand("/rpg quitter"))
				.withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(Component.literal("Retour à ton point de départ (aussi : /rpg quitter)"))))
				.append(Component.literal("  (ou /rpg quitter)").withStyle(ChatFormatting.DARK_GRAY));
	}

	boolean respawn(ServerPlayer p) {
		if (!party.contains(p.getUUID()) || finished) return false;
		refs.put(p.getUUID(), p);
		double[] e = entrance();
		DungeonInstance.tp(p, level, e[0], e[1], e[2]);
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Tu reviens au bord de l'arène.").withStyle(ChatFormatting.GRAY));
		com.carlostm2.rpgmod.net.Ui.say(p, leaveButton());
		return true;
	}

	void leave(ServerPlayer p) {
		DungeonReturn ret = returns.get(p.getUUID());
		party.remove(p.getUUID());
		for (ServerBossEvent bar : eliteBars) bar.removePlayer(p);
		if (ret != null) DungeonInstance.tp(p, ret.level(), ret.x(), ret.y(), ret.z());
	}

	void close() {
		for (ServerBossEvent bar : eliteBars) bar.removeAllPlayers();
		for (Mob m : alive) if (!m.isRemoved()) m.discard();
		for (Mob m : level.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(center).inflate(RADIUS + 8),
				m -> m.entityTags().contains(MOB_TAG))) {
			m.discard();
		}
		for (UUID id : party) {
			ServerPlayer p = player(id);
			DungeonReturn ret = returns.get(id);
			if (p != null && ret != null && contains(p)) DungeonInstance.tp(p, ret.level(), ret.x(), ret.y(), ret.z());
		}
	}
}
