package com.carlostm2.rpgmod.spell;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Objets posés ou lancés par les sorts : projectiles, tourelles, totems, pièges, esprits.
 * Ce ne sont pas des entités : ils vivent en mémoire, s'affichent en particules et
 * expirent toujours, même si le chunk n'est plus chargé. Ils ne cassent jamais de blocs.
 */
public final class Constructs {
	private static final List<Construct> ALL = new ArrayList<>();
	private static final List<Construct> ADDED = new ArrayList<>();
	private static MinecraftServer server;

	private Constructs() {
	}

	// ---------- Base ----------

	public abstract static class Construct {
		public final UUID owner;
		/** Le lanceur au moment de la création (le joueur change d'objet à la réapparition). */
		final ServerPlayer ownerRef;
		public final ServerLevel level;
		public final Spell spell;
		public final String kind;
		public Vec3 pos;
		public int age;
		public int life;
		public boolean dead;

		protected Construct(Caster c, String kind, Vec3 pos, int life) {
			this.owner = c.p.getUUID();
			this.ownerRef = c.p;
			this.level = c.level;
			this.spell = c.spell;
			this.kind = kind;
			this.pos = pos;
			this.life = life;
		}

		public abstract void tick(Caster c);

		public void onExpire(Caster c) {
		}

		public void kill() {
			dead = true;
		}

		/** Objets 3D qui matérialisent cet objet de sort ; retirés avec lui. */
		public final List<Visual> visuals = new ArrayList<>();

		public Visual attach(Visual v) {
			if (v != null) visuals.add(v);
			return v;
		}

		/** Actions lancées quand l'objet disparaît, quelle qu'en soit la raison. */
		public final List<Runnable> onRemove = new ArrayList<>();

		void cleanup() {
			for (Visual v : visuals) v.remove();
			visuals.clear();
			for (Runnable r : onRemove) r.run();
			onRemove.clear();
		}
	}

	/** Objet posé, dont le comportement est donné par une fonction appelée à chaque tick. */
	public static final class Placed extends Construct {
		public interface Behavior {
			void tick(Caster c, Placed self);
		}

		private final Behavior behavior;
		private Behavior expire;
		/** Compteur libre pour le comportement (ex. temps avant le prochain tir). */
		public int timer;
		public double value;

		public Placed(Caster c, String kind, Vec3 pos, int life, Behavior behavior) {
			super(c, kind, pos, life);
			this.behavior = behavior;
		}

		public Placed onExpire(Behavior b) {
			this.expire = b;
			return this;
		}

		@Override
		public void tick(Caster c) {
			behavior.tick(c, this);
			for (Visual v : visuals) if (v.follow) v.moveTo(pos.add(v.anchor));
		}

		@Override
		public void onExpire(Caster c) {
			if (expire != null) expire.tick(c, this);
		}
	}

	/** Projectile en particules. */
	public static final class Projectile extends Construct {
		public interface Hit {
			/** Renvoie true si le projectile doit s'arrêter. */
			boolean onHit(Caster c, Projectile self, LivingEntity target);
		}

		public interface BlockHit {
			void onBlock(Caster c, Projectile self, Vec3 at);
		}

		public Vec3 vel;
		public double radius = 0.5;
		public double gravity;
		public double maxDistance;
		public boolean returning;
		public int trips = 1;
		public ParticleOptions particle;
		public int particleCount = 2;
		public LivingEntity homing;
		public final Set<UUID> hit = new HashSet<>();
		private final Hit onHit;
		private BlockHit onBlock;
		private double travelled;
		private boolean goingBack;
		private int tripsDone;
		/** Modèle 3D du projectile (optionnel). */
		public Visual model;
		/** Le modèle tourne sur lui-même (faux, grenade) au lieu de pointer vers l'avant. */
		public boolean spin;
		private float spinAngle;

		public Projectile(Caster c, Vec3 from, Vec3 vel, double maxDistance, ParticleOptions particle, Hit onHit) {
			super(c, "projectile", from, 200);
			this.vel = vel;
			this.maxDistance = maxDistance;
			this.particle = particle;
			this.onHit = onHit;
		}

		public Projectile onBlock(BlockHit b) {
			this.onBlock = b;
			return this;
		}

		/** Donne un modèle 3D au projectile. {@code sprite} : objet plat dessiné en diagonale (épée, flèche…). */
		public Projectile withModel(Caster c, net.minecraft.world.level.ItemLike item, float scale, boolean sprite) {
			model = attach(Visual.spawn(c.level, pos, item, scale, sprite));
			if (model != null) model.pointTo(vel, 0);
			particleCount = Math.min(particleCount, 1);
			return this;
		}

		public Projectile withModel(Visual v) {
			model = attach(v);
			return this;
		}

		@Override
		public void tick(Caster c) {
			if (goingBack) {
				Vec3 target = c.eye().subtract(0, 0.4, 0);
				Vec3 d = target.subtract(pos);
				if (d.length() < 1.2) {
					tripsDone++;
					if (tripsDone >= trips) {
						kill();
						return;
					}
					goingBack = false;
					travelled = 0;
					hit.clear();
					vel = c.look().scale(vel.length());
					return;
				}
				vel = d.normalize().scale(vel.length());
			} else if (homing != null && homing.isAlive()) {
				Vec3 d = c.center(homing).subtract(pos);
				if (d.lengthSqr() > 1e-4) {
					Vec3 nv = vel.normalize().scale(0.6).add(d.normalize().scale(0.4));
					if (nv.lengthSqr() > 1e-6) vel = nv.normalize().scale(vel.length());
				}
			}
			vel = vel.subtract(0, gravity, 0);
			if (!finite(vel) || !finite(pos)) {
				kill();
				return;
			}

			double speed = vel.length();
			int steps = Math.max(1, (int) Math.ceil(speed / 0.5));
			Vec3 step = vel.scale(1.0 / steps);
			for (int s = 0; s < steps && !dead; s++) {
				Vec3 next = pos.add(step);
				if (!goingBack) {
					BlockHitResult bh = level.clip(new ClipContext(pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
					if (bh.getType() != HitResult.Type.MISS) {
						if (onBlock != null) onBlock.onBlock(c, this, bh.getLocation());
						if (returning) {
							goingBack = true;
							hit.clear();
						} else kill();
						break;
					}
				}
				AABB box = new AABB(pos, next).inflate(radius + 1);
				for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> Caster.isValidTarget(e, c.p))) {
					if (hit.contains(e.getUUID())) continue;
					if (Caster.distToSegment(c.center(e), pos, next) > radius + e.getBbWidth() / 2 + 0.3) continue;
					// Les sorts de zone ne touchent pas les animaux, sauf s'ils sont la cible visée.
					if (!Caster.isEnemy(e, c.p) && e != homing) continue;
					hit.add(e.getUUID());
					if (onHit.onHit(c, this, e)) {
						if (returning && !goingBack) {
							goingBack = true;
						} else {
							kill();
						}
						break;
					}
				}
				pos = next;
				travelled += step.length();
				level.sendParticles(particle, pos.x, pos.y, pos.z, particleCount, 0.05, 0.05, 0.05, 0);
			}
			if (model != null && !dead) {
				model.moveTo(pos);
				if (spin) {
					spinAngle += 40;
					Vec3 axis = vel.cross(new Vec3(0, 1, 0));
					if (axis.lengthSqr() < 1e-4) axis = new Vec3(1, 0, 0);
					axis = axis.normalize();
					model.rotate(new org.joml.Vector3f((float) axis.x, (float) axis.y, (float) axis.z), spinAngle, 1);
				} else {
					model.pointTo(vel, 1);
				}
			}
			if (!goingBack && travelled >= maxDistance) {
				if (returning) {
					goingBack = true;
					hit.clear();
				} else {
					if (onBlock != null) onBlock.onBlock(c, this, pos);
					kill();
				}
			}
		}
	}

	static boolean finite(Vec3 v) {
		return Double.isFinite(v.x) && Double.isFinite(v.y) && Double.isFinite(v.z);
	}

	// ---------- Gestion ----------

	public static <T extends Construct> T add(T c) {
		ADDED.add(c);
		return c;
	}

	/** Le dernier objet ajouté (pour lui donner un modèle juste après sa création). */
	public static Construct lastAdded() {
		return ADDED.isEmpty() ? null : ADDED.get(ADDED.size() - 1);
	}

	public static List<Construct> owned(UUID owner, String kind) {
		List<Construct> out = new ArrayList<>();
		for (Construct c : ALL) if (!c.dead && c.owner.equals(owner) && c.kind.equals(kind)) out.add(c);
		for (Construct c : ADDED) if (!c.dead && c.owner.equals(owner) && c.kind.equals(kind)) out.add(c);
		return out;
	}

	/** Fait de la place pour un nouvel objet : garde au plus {@code max - 1} objets de ce type, retire les plus anciens. */
	public static void limit(Caster c, String kind, int max) {
		List<Construct> list = owned(c.p.getUUID(), kind);
		list.sort((a, b) -> Integer.compare(b.age, a.age));
		int remaining = list.size();
		for (Construct old : list) {
			if (remaining < max) break;
			old.dead = true;
			old.onExpire(c);
			remaining--;
		}
	}

	public static void tick(MinecraftServer s) {
		server = s;
		ALL.addAll(ADDED);
		ADDED.clear();
		ALL.removeIf(con -> {
			boolean remove = tickOne(s, con);
			if (remove) con.cleanup();
			return remove;
		});
	}

	private static boolean tickOne(MinecraftServer s, Construct con) {
		{
			if (con.dead) return true;
			ServerPlayer owner = s.getPlayerList().getPlayer(con.owner);
			if (owner == null && !con.ownerRef.isRemoved()) owner = con.ownerRef;
			if (owner == null || owner.level() != con.level || !owner.isAlive()) {
				return true;
			}
			Caster c = new Caster(owner, con.spell);
			con.age++;
			if (con.age > con.life) {
				con.onExpire(c);
				return true;
			}
			if (!finite(con.pos)) return true;
			try {
				con.tick(c);
			} catch (RuntimeException ex) {
				com.carlostm2.rpgmod.SelfTest.error("objet de sort " + con.kind + " (" + (con.spell == null ? "?" : con.spell.id()) + ")", ex);
				return true;
			}
			if (con.dead) return true;
			return false;
		}
	}

	public static void clear() {
		for (Construct c : ALL) c.cleanup();
		for (Construct c : ADDED) c.cleanup();
		ALL.clear();
		ADDED.clear();
	}
}
