package com.carlostm2.rpgmod.dungeon;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Mécaniques propres à un donjon : objectifs de salle et attaques télégraphiées du boss (zones au sol qui se
 * remplissent avant de frapper, lignes, ondes de choc à sauter). Chaque donjon a sa sous-classe (voir {@link ZoneEvents}).
 */
abstract class ZoneEvent {
	final DungeonInstance d;
	private final List<Tele> teles = new ArrayList<>();
	ServerBossEvent bar;

	ZoneEvent(DungeonInstance d) {
		this.d = d;
	}

	static ZoneEvent of(DungeonInstance d) {
		return switch (d.def.id()) {
			case MineEvent.ID -> new MineEvent(d);
			case "crypte_des_marais" -> new ZoneEvents.Crypte(d);
			case "repaire_des_brigands" -> new ZoneEvents.Repaire(d);
			case "ruines_de_la_jungle" -> new ZoneEvents.Jungle(d);
			case "caverne_de_cristal" -> new ZoneEvents.Cristal(d);
			case "temple_englouti" -> new ZoneEvents.Temple(d);
			case "racines_de_l_ancien" -> new ZoneEvents.Racines(d);
			case "tombeau_des_sables" -> new ZoneEvents.Tombeau(d);
			case "glacier_hurlant" -> new ZoneEvents.Glacier(d);
			case "citadelle_du_neant" -> new ZoneEvents.Citadelle(d);
			default -> null;
		};
	}

	// ------------------------------------------------------------------ points d'accroche

	/** Blocs propres au donjon (pendant la construction). */
	void build(DungeonInstance.BlockSetter set) {
	}

	/** Entrée dans une salle ; vrai si la mécanique remplace la vague classique. */
	boolean startRoom(int i) {
		return false;
	}

	/** Après la vague classique d'une salle. */
	void afterSpawn(int i) {
	}

	/** Vrai tant que la grille de la salle courante doit rester fermée. */
	boolean blocksGate() {
		return false;
	}

	void roomTick(int room) {
	}

	void bossTick(Mob boss) {
	}

	/** Chaque tick. */
	void tick() {
		tickTeles();
		int r = d.currentRoom();
		if (r < 0) return;
		if (r < d.def.rooms()) roomTick(r);
		else if (d.boss() != null && d.boss().isAlive()) bossTick(d.boss());
	}

	/** Autotest : termine l'objectif en cours (null s'il n'y a rien à faire). */
	String testAdvance() {
		return null;
	}

	void close() {
		if (bar != null) bar.removeAllPlayers();
		teles.clear();
	}

	// ------------------------------------------------------------------ outils

	ServerLevel level() {
		return d.level;
	}

	int oy() {
		return d.origin.getY();
	}

	int oz() {
		return d.origin.getZ();
	}

	List<ServerPlayer> players() {
		return d.players();
	}

	RandomSource rnd() {
		return d.level.getRandom();
	}

	/** Centre d'une salle (au sol). */
	Vec3 center(int room) {
		return new Vec3(d.roomMinX(room) + d.size(room) / 2.0 + 0.5, oy() + 1, oz() + 0.5);
	}

	/** Point au hasard dans une salle, à au moins 1 bloc des murs. */
	Vec3 randomIn(int room) {
		int s = d.size(room), half = s / 2;
		return new Vec3(d.roomMinX(room) + 1.5 + rnd().nextInt(s - 3), oy() + 1, oz() - half + 1.5 + rnd().nextInt(s - 3));
	}

	ServerPlayer randomPlayer() {
		List<ServerPlayer> ps = players();
		return ps.isEmpty() ? null : ps.get(rnd().nextInt(ps.size()));
	}

	void say(String title, String text, ChatFormatting color) {
		for (ServerPlayer p : players()) {
			p.sendSystemMessage(Component.literal(title + " ").withStyle(color, ChatFormatting.BOLD)
					.append(Component.literal(text).withStyle(ChatFormatting.YELLOW)));
		}
	}

	void overlay(String text, ChatFormatting color) {
		for (ServerPlayer p : players()) p.sendOverlayMessage(Component.literal(text).withStyle(color, ChatFormatting.BOLD));
	}

	void sound(Vec3 at, SoundEvent s, float vol, float pitch) {
		level().playSound(null, at.x, at.y, at.z, s, SoundSource.HOSTILE, vol, pitch);
	}

	void sound(Vec3 at, Holder<SoundEvent> s, float vol, float pitch) {
		level().playSound(null, at.x, at.y, at.z, s, SoundSource.HOSTILE, vol, pitch);
	}

	static void effect(LivingEntity e, Holder<MobEffect> eff, int ticks, int amp) {
		e.addEffect(new MobEffectInstance(eff, ticks, amp));
	}

	/** Dégâts en part des PV max (le danger reste lisible à tous les niveaux). */
	void hurtPct(ServerPlayer p, float pct) {
		p.hurtServer(level(), level().damageSources().magic(), Math.max(1f, p.getMaxHealth() * pct));
	}

	void push(Entity e, Vec3 v) {
		e.setDeltaMovement(v);
		if (e instanceof ServerPlayer sp) com.carlostm2.rpgmod.spell.Caster.setVelocity(sp, v);
	}

	/** Fait apparaître un renfort suivi par le donjon (la grille attend sa mort). */
	Mob add(EntityType<? extends Mob> t, Vec3 at, int lvl, String name) {
		Mob m = t.create(level(), EntitySpawnReason.MOB_SUMMONED);
		if (m == null) return null;
		m.setPos(at.x, at.y, at.z);
		d.prepare(m, lvl);
		if (name != null) {
			m.setCustomName(Component.literal(name));
			m.setCustomNameVisible(true);
		}
		level().addFreshEntity(m);
		d.track(m);
		level().sendParticles(ParticleTypes.LARGE_SMOKE, m.getX(), m.getY() + 0.5, m.getZ(), 8, 0.3, 0.4, 0.3, 0.02);
		return m;
	}

	void invulnerable(LivingEntity e, int ticks) {
		com.carlostm2.rpgmod.spell.Effects.apply(e, com.carlostm2.rpgmod.spell.Fx.INVULNERABLE, ticks);
	}

	void vulnerable(LivingEntity e) {
		com.carlostm2.rpgmod.spell.Effects.remove(e, com.carlostm2.rpgmod.spell.Fx.INVULNERABLE);
	}

	void newBar(String name, net.minecraft.world.BossEvent.BossBarColor color) {
		if (bar != null) bar.removeAllPlayers();
		bar = new ServerBossEvent(UUID.randomUUID(), Component.literal(name), color, net.minecraft.world.BossEvent.BossBarOverlay.PROGRESS);
	}

	/** Met à jour la barre d'objectif (et y inscrit les joueurs présents). */
	void showBar(String name, float progress) {
		if (bar == null) return;
		bar.setName(Component.literal(name));
		bar.setProgress(Math.max(0, Math.min(1, progress)));
		for (ServerPlayer p : players()) if (!bar.getPlayers().contains(p)) bar.addPlayer(p);
	}

	void hideBar() {
		if (bar != null) bar.removeAllPlayers();
	}

	// ------------------------------------------------------------------ télégraphes

	enum Shape { CIRCLE, LINE, RING, POOL }

	static final class Tele {
		Shape shape;
		Vec3 c, a, b;
		double r, w, maxR;
		int delay, age, life, color;
		Entity follow;
		Consumer<ServerPlayer> hit;
		final Set<UUID> done = new HashSet<>();
	}

	/** Cercle au sol qui se remplit pendant {@code delay} ticks, puis frappe ceux qui sont dedans. */
	Tele circle(Vec3 c, double r, int delay, int color, Consumer<ServerPlayer> hit) {
		Tele t = new Tele();
		t.shape = Shape.CIRCLE;
		t.c = c;
		t.r = r;
		t.delay = delay;
		t.color = color;
		t.hit = hit;
		teles.add(t);
		return t;
	}

	/** Cercle qui suit une entité (le marqué), puis frappe là où elle se trouve. */
	Tele follow(Entity e, double r, int delay, int color, Consumer<ServerPlayer> hit) {
		Tele t = circle(e.position(), r, delay, color, hit);
		t.follow = e;
		return t;
	}

	/** Bande de {@code width} blocs de large entre a et b. */
	Tele line(Vec3 a, Vec3 b, double width, int delay, int color, Consumer<ServerPlayer> hit) {
		Tele t = new Tele();
		t.shape = Shape.LINE;
		t.a = a;
		t.b = b;
		t.w = width;
		t.delay = delay;
		t.color = color;
		t.hit = hit;
		teles.add(t);
		return t;
	}

	/** Onde de choc qui s'élargit depuis c : seuls ceux qui sont au sol au passage sont touchés (il faut sauter). */
	Tele ring(Vec3 c, double maxR, int delay, int color, Consumer<ServerPlayer> hit) {
		Tele t = new Tele();
		t.shape = Shape.RING;
		t.c = c;
		t.maxR = maxR;
		t.delay = delay;
		t.color = color;
		t.hit = hit;
		teles.add(t);
		return t;
	}

	/** Flaque persistante : frappe chaque seconde ceux qui y restent. */
	Tele pool(Vec3 c, double r, int life, int color, Consumer<ServerPlayer> each) {
		Tele t = new Tele();
		t.shape = Shape.POOL;
		t.c = c;
		t.r = r;
		t.life = life;
		t.color = color;
		t.hit = each;
		teles.add(t);
		return t;
	}

	boolean inside(Tele t, ServerPlayer p) {
		if (Math.abs(p.getY() - (t.shape == Shape.LINE ? t.a.y : t.c.y)) > 2.5) return false;
		return switch (t.shape) {
			case CIRCLE, POOL -> horiz(p.position(), t.c) <= t.r;
			case LINE -> {
				Vec3 ab = t.b.subtract(t.a), ap = p.position().subtract(t.a);
				double len2 = ab.x * ab.x + ab.z * ab.z;
				double k = len2 < 1e-6 ? 0 : Math.max(0, Math.min(1, (ap.x * ab.x + ap.z * ab.z) / len2));
				double dx = t.a.x + ab.x * k - p.getX(), dz = t.a.z + ab.z * k - p.getZ();
				yield Math.sqrt(dx * dx + dz * dz) <= t.w / 2;
			}
			case RING -> false;
		};
	}

	static double horiz(Vec3 a, Vec3 b) {
		double dx = a.x - b.x, dz = a.z - b.z;
		return Math.sqrt(dx * dx + dz * dz);
	}

	private void tickTeles() {
		if (teles.isEmpty()) return;
		List<ServerPlayer> ps = players();
		for (int i = teles.size() - 1; i >= 0; i--) {
			Tele t = teles.get(i);
			t.age++;
			if (t.follow != null && t.follow.isAlive() && t.age < t.delay) t.c = t.follow.position();
			DustParticleOptions dust = new DustParticleOptions(t.color, 1.3f);
			switch (t.shape) {
				case CIRCLE -> {
					if (t.age % 3 == 0) {
						drawCircle(dust, t.c, t.r, 0.15);
						drawCircle(dust, t.c, t.r * Math.min(1, t.age / (double) t.delay), 0.12);
					}
					if (t.age >= t.delay) {
						for (ServerPlayer p : ps) if (inside(t, p)) t.hit.accept(p);
						level().sendParticles(ParticleTypes.EXPLOSION, t.c.x, t.c.y + 0.3, t.c.z, Math.max(1, (int) t.r), t.r / 2, 0.2, t.r / 2, 0);
						teles.remove(i);
					}
				}
				case LINE -> {
					if (t.age % 3 == 0) {
						Vec3 ab = t.b.subtract(t.a);
						double len = Math.max(0.1, Math.sqrt(ab.x * ab.x + ab.z * ab.z));
						Vec3 side = new Vec3(-ab.z / len, 0, ab.x / len).scale(t.w / 2);
						double fill = Math.min(1, t.age / (double) t.delay);
						for (double s = 0; s <= len; s += 0.8) {
							Vec3 m = t.a.add(ab.scale(s / len));
							level().sendParticles(dust, m.x + side.x, m.y + 0.15, m.z + side.z, 1, 0, 0, 0, 0);
							level().sendParticles(dust, m.x - side.x, m.y + 0.15, m.z - side.z, 1, 0, 0, 0, 0);
							if (s / len <= fill) level().sendParticles(dust, m.x, m.y + 0.12, m.z, 1, side.x * 0.4, 0, side.z * 0.4, 0);
						}
					}
					if (t.age >= t.delay) {
						for (ServerPlayer p : ps) if (inside(t, p)) t.hit.accept(p);
						Vec3 ab = t.b.subtract(t.a);
						for (double k = 0; k <= 1; k += 0.1) {
							Vec3 m = t.a.add(ab.scale(k));
							level().sendParticles(ParticleTypes.CRIT, m.x, m.y + 0.6, m.z, 3, 0.2, 0.3, 0.2, 0.1);
						}
						teles.remove(i);
					}
				}
				case RING -> {
					if (t.age < t.delay) {
						if (t.age % 4 == 0) drawCircle(dust, t.c, 1.5, 0.2);
						continue;
					}
					double rad = (t.age - t.delay) * 0.4;
					drawCircle(dust, t.c, rad, 0.3);
					if (t.age % 2 == 0) drawCircle(new DustParticleOptions(0xFFFFFF, 1f), t.c, rad, 0.6);
					for (ServerPlayer p : ps) {
						if (t.done.contains(p.getUUID())) continue;
						double dist = horiz(p.position(), t.c);
						if (Math.abs(dist - rad) < 0.7) {
							t.done.add(p.getUUID());
							if (p.onGround() && Math.abs(p.getY() - t.c.y) < 1.2) t.hit.accept(p);
						}
					}
					if (rad >= t.maxR) teles.remove(i);
				}
				case POOL -> {
					if (t.age % 5 == 0) {
						drawCircle(dust, t.c, t.r, 0.12);
						level().sendParticles(dust, t.c.x, t.c.y + 0.1, t.c.z, (int) (t.r * 3), t.r / 2, 0.05, t.r / 2, 0);
					}
					if (t.age % 20 == 0) for (ServerPlayer p : ps) if (inside(t, p)) t.hit.accept(p);
					if (t.age >= t.life) teles.remove(i);
				}
			}
		}
	}

	private void drawCircle(DustParticleOptions dust, Vec3 c, double r, double y) {
		if (r < 0.2) return;
		int n = Math.max(8, (int) (r * 7));
		for (int k = 0; k < n; k++) {
			double a = Math.PI * 2 * k / n;
			level().sendParticles(dust, c.x + Math.cos(a) * r, c.y + y, c.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
		}
	}

	// ------------------------------------------------------------------ objectifs « reste près du point »

	static final class Point {
		final BlockPos pos;
		int progress;
		boolean done;

		Point(BlockPos pos) {
			this.pos = pos;
		}
	}

	/**
	 * Fait avancer les points : un joueur à moins de 2 blocs le charge ({@code need} ticks). Renvoie le nombre de
	 * points terminés ; {@code onDone} est appelé au moment où un point se termine.
	 */
	int channel(List<Point> points, int need, String label, Consumer<Point> onDone) {
		int finished = 0;
		Point active = null;
		for (Point pt : points) {
			if (pt.done) {
				finished++;
				continue;
			}
			Vec3 c = Vec3.atBottomCenterOf(pt.pos);
			boolean near = false;
			for (ServerPlayer p : players()) if (horiz(p.position(), c) < 2.2 && Math.abs(p.getY() - c.y) < 3) near = true;
			if (near) {
				pt.progress++;
				active = pt;
				if (pt.progress % 5 == 0) level().sendParticles(ParticleTypes.ENCHANT, c.x, c.y + 1, c.z, 6, 0.4, 0.6, 0.4, 0.4);
				if (pt.progress >= need) {
					pt.done = true;
					finished++;
					onDone.accept(pt);
				}
			} else if (pt.progress > 0 && level().getGameTime() % 4 == 0) pt.progress--;
		}
		if (active != null && !active.done && level().getGameTime() % 5 == 0) {
			int pct = active.progress * 100 / need;
			for (ServerPlayer p : players()) p.sendOverlayMessage(Component.literal(label + " " + (finished + 1) + "/" + points.size() + " : " + pct + " %").withStyle(ChatFormatting.AQUA));
		}
		return finished;
	}
}
