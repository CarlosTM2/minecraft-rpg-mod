package com.carlostm2.rpgmod.spell;

import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.rpg.RpgData;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Contexte d'un lancer de sort et boîte à outils commune à tous les sorts. */
public final class Caster {
	/** Vrai pendant les dégâts infligés par une invocation (pas d'âme pour le Faucheur). */
	public static final ThreadLocal<Boolean> SUMMON_DAMAGE = ThreadLocal.withInitial(() -> false);
	/** Vrai pendant les dégâts d'un sort (pour les passifs qui ne touchent que les coups d'arme). */
	public static final ThreadLocal<Boolean> SPELL_DAMAGE = ThreadLocal.withInitial(() -> false);

	public final ServerPlayer p;
	public final ServerLevel level;
	public final Spell spell;

	public Caster(ServerPlayer p, Spell spell) {
		this.p = p;
		this.level = p.level();
		this.spell = spell;
	}

	public RpgData data() {
		return RpgAttachments.get(p);
	}

	// ---------- Position et visée ----------

	public Vec3 eye() {
		return p.getEyePosition();
	}

	public Vec3 look() {
		return p.getLookAngle();
	}

	/** Direction de visée à plat (sans hauteur). */
	public Vec3 flatLook() {
		Vec3 l = look();
		Vec3 f = new Vec3(l.x, 0, l.z);
		return f.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : f.normalize();
	}

	public Vec3 feet() {
		return p.position();
	}

	public Vec3 center(Entity e) {
		return e.position().add(0, e.getBbHeight() / 2, 0);
	}

	/** Point visé : premier bloc touché, ou au bout de la portée. */
	public Vec3 aimPoint(double range) {
		Vec3 from = eye();
		Vec3 to = from.add(look().scale(range));
		BlockHitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		return hit.getType() == HitResult.Type.MISS ? to : hit.getLocation();
	}

	/** Le point le plus loin qu'on peut atteindre en ligne droite, sans traverser de bloc. */
	public Vec3 safeDestination(Vec3 from, Vec3 dir, double dist) {
		Vec3 base = from.add(0, 0.5, 0);
		Vec3 to = base.add(dir.scale(dist));
		BlockHitResult hit = level.clip(new ClipContext(base, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
		Vec3 end = hit.getType() == HitResult.Type.MISS ? to : hit.getLocation().subtract(dir.scale(0.6));
		return end.subtract(0, 0.5, 0);
	}

	// ---------- Cibles ----------

	/** Ennemi touché par les zones : monstres, ou créatures qui ciblent un joueur. */
	public static boolean isEnemy(LivingEntity e, Player caster) {
		if (!isValidTarget(e, caster)) return false;
		if (e instanceof Enemy || com.carlostm2.rpgmod.social.Duels.opponents(caster, e)) return true;
		return e instanceof Mob m && m.getTarget() instanceof Player;
	}

	/** Cible acceptable pour un sort visé : tout sauf les joueurs, les animaux apprivoisés et les supports d'armure. */
	public static boolean isValidTarget(LivingEntity e, Player caster) {
		if (e == caster || !e.isAlive() || e.isRemoved()) return false;
		// En duel, l'adversaire est une cible comme une autre.
		if (e instanceof Player && caster != null && com.carlostm2.rpgmod.social.Duels.opponents(caster, e)) return true;
		if (e instanceof Player || e instanceof ArmorStand || e instanceof com.carlostm2.rpgmod.mob.TurretEntity) return false;
		return !(e instanceof OwnableEntity o && o.getOwner() != null);
	}

	public List<LivingEntity> enemiesAround(Vec3 c, double r) {
		AABB box = new AABB(c, c).inflate(r);
		List<LivingEntity> list = new ArrayList<>();
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> isEnemy(e, p))) {
			if (center(e).distanceToSqr(c) <= (r + e.getBbWidth() / 2) * (r + e.getBbWidth() / 2)) list.add(e);
		}
		return list;
	}

	/** Ennemis dans un cône devant le joueur ({@code minDot} = cosinus du demi-angle). */
	public List<LivingEntity> enemiesInFront(double range, double minDot) {
		Vec3 o = eye();
		Vec3 d = flatLook();
		List<LivingEntity> out = new ArrayList<>();
		for (LivingEntity e : enemiesAround(o, range + 1)) {
			Vec3 to = center(e).subtract(o);
			Vec3 flat = new Vec3(to.x, 0, to.z);
			if (flat.length() > range + e.getBbWidth() / 2) continue;
			if (flat.lengthSqr() < 0.25 || flat.normalize().dot(d) >= minDot) out.add(e);
		}
		return out;
	}

	/** Ennemis le long d'un segment (largeur = rayon autour de la ligne). */
	public List<LivingEntity> enemiesInLine(Vec3 from, Vec3 dir, double length, double width) {
		Vec3 to = from.add(dir.scale(length));
		AABB box = new AABB(from, to).inflate(width + 1);
		List<LivingEntity> out = new ArrayList<>();
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> isEnemy(e, p))) {
			if (distToSegment(center(e), from, to) <= width + e.getBbWidth() / 2) out.add(e);
		}
		out.sort(Comparator.comparingDouble(e -> e.distanceToSqr(from)));
		return out;
	}

	public static double distToSegment(Vec3 pt, Vec3 a, Vec3 b) {
		Vec3 ab = b.subtract(a);
		double len2 = ab.lengthSqr();
		if (len2 < 1e-6) return pt.distanceTo(a);
		double t = Mth.clamp(pt.subtract(a).dot(ab) / len2, 0, 1);
		return pt.distanceTo(a.add(ab.scale(t)));
	}

	/** Créature visée (rayon de 0,6 bloc autour de la ligne de visée), sans traverser les murs. */
	public LivingEntity lookTarget(double range) {
		Vec3 from = eye();
		Vec3 end = aimPoint(range);
		AABB box = new AABB(from, end).inflate(1.0);
		EntityHitResult hit = ProjectileUtil.getEntityHitResult(p, from, end, box,
				e -> e instanceof LivingEntity le && isValidTarget(le, p), from.distanceToSqr(end));
		if (hit != null && hit.getEntity() instanceof LivingEntity le) return le;
		// Tolérance : l'ennemi le plus proche de la ligne de visée.
		List<LivingEntity> near = enemiesInLine(from, look(), from.distanceTo(end), 1.2);
		return near.isEmpty() ? null : near.get(0);
	}

	/** Joueurs alliés dans un rayon (lui compris). En V1, tous les joueurs proches sont alliés. */
	public List<ServerPlayer> allies(Vec3 c, double r) {
		List<ServerPlayer> out = new ArrayList<>();
		for (ServerPlayer sp : level.players()) {
			if (sp.isAlive() && !sp.isSpectator() && sp.position().distanceToSqr(c) <= r * r) out.add(sp);
		}
		return out;
	}

	// ---------- Dégâts et contrôles ----------

	/** Dégâts du sort, montant avec le niveau et la stat principale. */
	public float power(float mult) {
		return SpellMath.damage(p, spell, mult);
	}

	public boolean damage(LivingEntity target, float mult) {
		return damageRaw(target, power(mult));
	}

	public boolean damageRaw(LivingEntity target, float amount) {
		if (amount <= 0 || !target.isAlive()) return false;
		DamageSource src = spell.magic() ? p.damageSources().indirectMagic(p, p) : p.damageSources().playerAttack(p);
		boolean wasSpell = SPELL_DAMAGE.get();
		SPELL_DAMAGE.set(true);
		boolean hit;
		try {
			target.damageCooldownTime = 0;
			hit = target.hurtServer(level, src, amount);
		} finally {
			SPELL_DAMAGE.set(wasSpell);
		}
		if (com.carlostm2.rpgmod.SelfTest.ACTIVE) {
			com.carlostm2.rpgmod.RpgMod.LOGGER.info("SELFTEST   coup {} -> {} : {} demandés, touché={}, PV restants {}",
					spell == null ? "?" : spell.id(), target.getName().getString(), String.format("%.1f", amount), hit, String.format("%.1f", target.getHealth()));
		}
		if (hit) {
			if (Effects.has(p, Fx.POISON_BLADES)) target.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 0), p);
			Passives.onSpellHit(this, target);
			Elements.onHit(this, target, amount, spell == null || Spells.get(spell.id()) == null);
		}
		return hit;
	}

	/** Dégâts d'une invocation (esprit, tourelle, totem) : ne donne pas d'âme. */
	public boolean summonDamage(LivingEntity target, float mult) {
		SUMMON_DAMAGE.set(true);
		try {
			float m = mult * (Effects.has(p, Fx.SPIRIT_LINK) ? 1.2f : 1f)
					* (com.carlostm2.rpgmod.item.Gear.holds(p, com.carlostm2.rpgmod.item.WeaponKind.ORBE) ? 1.2f : 1f)
					* com.carlostm2.rpgmod.rpg.Talents.summon(p);
			return damage(target, m);
		} finally {
			SUMMON_DAMAGE.set(false);
		}
	}

	public void stun(LivingEntity t, int ticks) {
		Effects.apply(t, Fx.STUN, ticks, 1, p);
		burst(net.minecraft.core.particles.ParticleTypes.CRIT, center(t).add(0, t.getBbHeight() / 2, 0), 8, 0.3, 0.05);
	}

	public void slow(LivingEntity t, int ticks, int amplifier) {
		if (Effects.has(t, Fx.ANCHOR)) return;
		t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, amplifier), p);
	}

	/**
	 * Change la vitesse d'une entité. Pour un joueur, c'est son client qui gère ses mouvements :
	 * il faut lui envoyer la nouvelle vitesse, sinon rien ne bouge.
	 */
	public static void setVelocity(Entity e, Vec3 v) {
		e.setDeltaMovement(v);
		e.needsSync = true;
		if (e instanceof ServerPlayer sp && sp.connection != null) {
			sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(sp));
		}
	}

	/** Repousse la cible depuis un point. */
	public void push(LivingEntity t, Vec3 from, double strength, double up) {
		if (Effects.has(t, Fx.ANCHOR)) return;
		Vec3 d = t.position().subtract(from);
		d = new Vec3(d.x, 0, d.z);
		if (d.lengthSqr() < 1e-4) d = flatLook();
		d = d.normalize().scale(strength);
		setVelocity(t, t.getDeltaMovement().add(d.x, up, d.z));
	}

	public void heal(LivingEntity t, float amount) {
		if (Effects.has(t, Fx.HEAL_REDUCTION)) amount *= 0.8f;
		if (p != null) amount *= com.carlostm2.rpgmod.rpg.Talents.heal(p);
		float before = t.getHealth();
		t.heal(amount);
		// Soins utiles (pas l'excédent) donnés à un allié : comptent pour la part du Titan.
		if (p != null && t != p && t instanceof net.minecraft.world.entity.player.Player)
			com.carlostm2.rpgmod.event.WorldBoss.onSupport(p, t.getHealth() - before);
	}

	// ---------- Mouvements du lanceur ----------

	/** Téléporte le lanceur, sans traverser de bloc. */
	public void moveTo(Vec3 dest) {
		if (!Double.isFinite(dest.x) || !Double.isFinite(dest.y) || !Double.isFinite(dest.z)) return;
		p.teleportTo(dest.x, dest.y, dest.z);
		p.resetFallDistance();
	}

	/** Donne un élan au lanceur (saut, recul). Pas de dégâts de chute jusqu'à l'atterrissage. */
	public void launch(Vec3 velocity) {
		setVelocity(p, velocity);
		p.resetFallDistance();
		Effects.apply(p, Fx.NO_FALL, 100);
	}

	// ---------- Mana ----------

	/** Dépense du mana en plus du coût du sort. */
	public boolean spendMana(float amount) {
		RpgData d = data();
		if (d.mana() < amount) return false;
		RpgAttachments.set(p, d.withMana(d.mana() - amount));
		return true;
	}

	public void restoreMana(float amount) {
		RpgData d = data();
		RpgAttachments.set(p, d.withMana(Math.min(com.carlostm2.rpgmod.rpg.Stats.maxMana(p), d.mana() + amount)));
	}

	// ---------- Ressource de classe (âmes, combos) ----------

	public int resource() {
		return SpellEngine.spells(p).resource();
	}

	public void setResource(int r) {
		SpellEngine.setSpells(p, SpellEngine.spells(p).withResource(r));
	}

	/** Âmes consommées si le Faucheur lance le sort accroupi (Maj). Renvoie le nombre consommé. */
	public int consumeSoulsIfCrouching() {
		if (!p.isShiftKeyDown()) return 0;
		int souls = resource();
		if (souls > 0) setResource(0);
		return souls;
	}

	// ---------- Effets visuels et sons ----------

	/** Objet 3D visible à cette position (centre du modèle). */
	public Visual model(Vec3 pos, net.minecraft.world.level.ItemLike item, float scale, boolean sprite) {
		return Visual.spawn(level, pos, item, scale, sprite);
	}

	/** Objet 3D posé au sol (le bas du modèle touche le sol). */
	public Visual groundModel(Vec3 ground, net.minecraft.world.level.ItemLike item, float scale) {
		Visual v = Visual.spawn(level, ground.add(0, 0.5 * scale, 0), item, scale, false);
		if (v != null) {
			v.anchor = new Vec3(0, 0.5 * scale, 0);
			v.follow = true;
		}
		return v;
	}

	/**
	 * Objet 3D qui suit une créature (au-dessus d'elle, autour d'elle…) tant que {@code alive} est vrai,
	 * au plus {@code ticks}. {@code spin} : degrés par tick autour de l'axe vertical. {@code face} : tourné
	 * dans la direction où elle regarde (bouclier devant soi).
	 */
	public Constructs.Placed follow(LivingEntity target, net.minecraft.world.level.ItemLike item, float scale, Vec3 offset,
									int ticks, java.util.function.BooleanSupplier alive, boolean glow, float spin, double faceDistance) {
		Visual v = model(target.position().add(offset), item, scale, false);
		if (v == null) return null;
		if (glow) v.glow();
		Constructs.Placed p = new Constructs.Placed(this, "fx_follow", target.position(), ticks, (cc, self) -> {
			if (!target.isAlive() || !alive.getAsBoolean()) {
				self.kill();
				return;
			}
			Vec3 pos = target.position().add(offset);
			if (faceDistance != 0) {
				Vec3 look = target.getLookAngle();
				Vec3 flat = new Vec3(look.x, 0, look.z);
				if (flat.lengthSqr() > 1e-4) {
					flat = flat.normalize();
					pos = pos.add(flat.scale(faceDistance));
					v.rotation(new org.joml.Quaternionf().rotationY((float) Math.atan2(flat.x, flat.z)), 1);
				}
			} else if (spin != 0) {
				v.rotate(new org.joml.Vector3f(0, 1, 0), self.age * spin, 1);
			}
			self.pos = pos;
			v.moveTo(pos);
		});
		p.attach(v);
		return Constructs.add(p);
	}

	/** Objet 3D qui grandit d'un coup puis disparaît (onde de choc, explosion). */
	public Visual pulse(Vec3 at, net.minecraft.world.level.ItemLike item, float from, float to, int grow, int life, boolean glow) {
		Visual v = model(at, item, from, false);
		if (v == null) return null;
		if (glow) v.glow();
		Tasks.later(1, () -> v.scale(to, grow));
		Tasks.later(life, v::remove);
		return v;
	}

	/** Objet 3D qui disparaît tout seul après {@code ticks}. */
	public Visual flash(Vec3 pos, net.minecraft.world.level.ItemLike item, float scale, boolean sprite, int ticks) {
		Visual v = model(pos, item, scale, sprite);
		if (v != null) Tasks.later(ticks, v::remove);
		return v;
	}

	/** Tag posé par /rpg effets reduits : les sorts des autres joueurs n'envoient qu'un quart de leurs particules. */
	public static final String REDUCED_TAG = "rpgmod.effets_reduits";

	public static boolean reduced(ServerPlayer sp) {
		return sp.entityTags().contains(REDUCED_TAG);
	}

	/** Envoie des particules joueur par joueur : le lanceur voit tout, les autres selon leur réglage. */
	private void emit(ParticleOptions type, double x, double y, double z, int count, double dx, double dy, double dz, double speed, int idx) {
		for (ServerPlayer sp : level.players()) {
			if (sp.distanceToSqr(x, y, z) > 64 * 64) continue;
			int c = count;
			if (sp != p && reduced(sp)) {
				if (count <= 1) {
					if (idx % 4 != 0) continue;
				} else c = Math.max(1, count / 4);
			}
			level.sendParticles(sp, type, false, false, x, y, z, c, dx, dy, dz, speed);
		}
	}

	public void burst(ParticleOptions type, Vec3 pos, int count, double spread, double speed) {
		emit(type, pos.x, pos.y, pos.z, count, spread, spread, spread, speed, 0);
	}

	public void ring(ParticleOptions type, Vec3 center, double r, int points) {
		if (!Double.isFinite(r) || points > 400) return;
		for (int i = 0; i < points; i++) {
			double a = Math.PI * 2 * i / points;
			emit(type, center.x + Math.cos(a) * r, center.y, center.z + Math.sin(a) * r, 1, 0, 0, 0, 0, i);
		}
	}

	public void line(ParticleOptions type, Vec3 from, Vec3 to, double step) {
		Vec3 d = to.subtract(from);
		double len = d.length();
		if (len < 1e-3 || !Double.isFinite(len) || len > 128 || step <= 0) return;
		Vec3 u = d.scale(1 / len);
		int i = 0;
		for (double t = 0; t <= len; t += step) {
			Vec3 pt = from.add(u.scale(t));
			emit(type, pt.x, pt.y, pt.z, 1, 0, 0, 0, 0, i++);
		}
	}

	public void sound(SoundEvent s, float volume, float pitch) {
		level.playSound(null, p.getX(), p.getY(), p.getZ(), s, SoundSource.PLAYERS, volume, pitch);
	}

	public void sound(Holder<SoundEvent> s, float volume, float pitch) {
		level.playSound(null, p.getX(), p.getY(), p.getZ(), s, SoundSource.PLAYERS, volume, pitch);
	}

	public void soundAt(Vec3 pos, SoundEvent s, float volume, float pitch) {
		level.playSound(null, pos.x, pos.y, pos.z, s, SoundSource.PLAYERS, volume, pitch);
	}

	public void soundAt(Vec3 pos, Holder<SoundEvent> s, float volume, float pitch) {
		level.playSound(null, pos.x, pos.y, pos.z, s, SoundSource.PLAYERS, volume, pitch);
	}

	public void message(String text) {
		p.sendOverlayMessage(net.minecraft.network.chat.Component.literal(text).withStyle(net.minecraft.ChatFormatting.GRAY));
	}
}
