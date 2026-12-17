package com.carlostm2.rpgmod.mob;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Intelligence des élites : champions et colosses (mini-boss). Les champions esquivent, contournent, bondissent sur
 * les fuyards, ciblent le joueur le plus fragile, appellent à l'aide et se replient blessés. Les colosses ajoutent des
 * attaques annoncées (cercle rouge avant la frappe au sol, ligne avant la charge) : on peut les lire et les éviter.
 */
public final class Tactics {
	/** Cercle d'alerte (rouge) avant une attaque : sauter ou sortir de la zone. */
	public static final DustParticleOptions WARN = new DustParticleOptions(0xFF3030, 1.6f);

	private static final class State {
		int far, cdDodge, cdLeap, cdSlam, cdCharge, cdFocus;
		boolean retreated, called;
		int slamIn = -1, chargeIn = -1;
		Vec3 chargeDir;
	}

	private static final Map<Mob, State> STATES = new WeakHashMap<>();

	private Tactics() {
	}

	public static void init() {
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(s -> {
			if (s.getTickCount() % 5 != 0) return;
			java.util.Set<Mob> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
			for (ServerPlayer p : s.getPlayerList().getPlayers()) {
				if (p.isSpectator()) continue;
				for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(24),
						m -> m.isAlive() && !(m instanceof Bosses.Boss) && elite(m)))
					if (seen.add(m)) tick((ServerLevel) p.level(), m);
			}
		});
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s -> STATES.clear());
	}

	public static boolean elite(LivingEntity m) {
		return Champions.is(m) || Sizes.of(m) == Sizes.Size.COLOSSE;
	}

	private static void tick(ServerLevel l, Mob m) {
		State st = STATES.computeIfAbsent(m, k -> new State());
		RandomSource r = l.getRandom();
		st.cdDodge -= 5;
		st.cdLeap -= 5;
		st.cdSlam -= 5;
		st.cdCharge -= 5;
		st.cdFocus -= 5;
		LivingEntity t = m.getTarget();
		if (t == null || !t.isAlive()) return;
		double d = Math.sqrt(m.distanceToSqr(t));
		boolean colosse = Sizes.of(m) == Sizes.Size.COLOSSE;

		// Appel à l'aide : la meute voisine prend la même cible.
		if (!st.called) {
			st.called = true;
			for (Mob o : l.getEntitiesOfClass(Mob.class, m.getBoundingBox().inflate(12), o -> o != m && o instanceof Enemy && o.getTarget() == null))
				o.setTarget(t);
		}
		// Cible le joueur le plus fragile à portée (toutes les 5 s, une fois sur deux).
		if (st.cdFocus <= 0) {
			st.cdFocus = 100;
			if (r.nextBoolean()) {
				Player weak = null;
				for (Player p : l.getEntitiesOfClass(Player.class, m.getBoundingBox().inflate(14), p -> p.isAlive() && !p.isCreative() && !p.isSpectator()))
					if (weak == null || p.getHealth() / p.getMaxHealth() < weak.getHealth() / weak.getMaxHealth()) weak = p;
				if (weak != null && weak != t) {
					m.setTarget(weak);
					t = weak;
					d = Math.sqrt(m.distanceToSqr(t));
				}
			}
		}
		// Repli une fois blessé : bond en arrière, régénération, renforts alertés.
		if (!st.retreated && m.getHealth() < m.getMaxHealth() * 0.3f) {
			st.retreated = true;
			push(m, m.position().subtract(t.position()), 0.9, 0.45);
			m.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 100, 1));
			for (Mob o : l.getEntitiesOfClass(Mob.class, m.getBoundingBox().inflate(16), o -> o != m && o instanceof Enemy)) o.setTarget(t);
			l.sendParticles(ParticleTypes.ANGRY_VILLAGER, m.getX(), m.getY() + m.getBbHeight(), m.getZ(), 6, 0.4, 0.3, 0.4, 0);
			return;
		}
		// Esquive : la cible bande un arc ou une arbalète → pas de côté.
		if (st.cdDodge <= 0 && d > 4 && t.isUsingItem()
				&& (t.getUseItem().getItem() instanceof net.minecraft.world.item.BowItem || t.getUseItem().getItem() instanceof net.minecraft.world.item.CrossbowItem)) {
			st.cdDodge = 40;
			sidestep(m, t, 0.55, r);
		}
		// Contournement au corps à corps : il ne reste pas planté face à toi.
		if (d < 3.5 && st.cdDodge <= 0 && r.nextFloat() < 0.25f) {
			st.cdDodge = 30;
			sidestep(m, t, 0.35, r);
		}
		// Archer : garde ses distances.
		if (m instanceof net.minecraft.world.entity.monster.skeleton.AbstractSkeleton && d < 5) push(m, m.position().subtract(t.position()), 0.4, 0.1);
		// Bond sur un fuyard (cible entre 7 et 18 blocs depuis 2 s, en vue).
		if (d > 7 && d < 18) st.far += 5;
		else st.far = 0;
		if (st.far >= 40 && st.cdLeap <= 0 && m.hasLineOfSight(t) && !(m instanceof net.minecraft.world.entity.monster.skeleton.AbstractSkeleton)) {
			st.cdLeap = 120;
			st.far = 0;
			push(m, t.position().subtract(m.position()), Math.min(1.6, d * 0.11), 0.5);
			l.playSound(null, m.getX(), m.getY(), m.getZ(), SoundEvents.RAVAGER_STEP, SoundSource.HOSTILE, 1f, 1.2f);
		}
		if (!colosse) return;

		// ---- Colosse (mini-boss) : attaques annoncées ----
		if (st.slamIn > 0) {
			st.slamIn -= 5;
			ring(l, m.position(), 4, WARN);
			if (st.slamIn <= 0) {
				st.slamIn = -1;
				l.sendParticles(ParticleTypes.EXPLOSION, m.getX(), m.getY() + 0.2, m.getZ(), 6, 2, 0.1, 2, 0);
				l.playSound(null, m.getX(), m.getY(), m.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.2f, 0.6f);
				for (Player p : l.getEntitiesOfClass(Player.class, m.getBoundingBox().inflate(4, 1.5, 4), p -> p.onGround() && !p.isCreative())) {
					p.hurtServer(l, m.damageSources().mobAttack(m), (float) m.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) * 1.5f);
					push(p, p.position().subtract(m.position()), 0.6, 0.7);
				}
			}
			return;
		}
		if (st.chargeIn > 0) {
			st.chargeIn -= 5;
			for (int i = 1; i <= 10; i++) {
				Vec3 at = m.position().add(st.chargeDir.scale(i));
				l.sendParticles(WARN, at.x, at.y + 0.2, at.z, 1, 0.1, 0, 0.1, 0);
			}
			if (st.chargeIn <= 0) {
				st.chargeIn = -1;
				m.setDeltaMovement(st.chargeDir.x * 1.8, 0.15, st.chargeDir.z * 1.8);
				m.hurtMarked = true;
				l.playSound(null, m.getX(), m.getY(), m.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.2f, 1f);
				for (Player p : l.getEntitiesOfClass(Player.class, m.getBoundingBox().expandTowards(st.chargeDir.scale(8)).inflate(1), p -> !p.isCreative()))
					if (!p.isShiftKeyDown() || r.nextBoolean()) {
						p.hurtServer(l, m.damageSources().mobAttack(m), (float) m.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) * 1.3f);
						push(p, st.chargeDir, 1.0, 0.5);
					}
			}
			return;
		}
		if (d < 5 && st.cdSlam <= 0) {
			st.cdSlam = 160;
			st.slamIn = 20;
			l.playSound(null, m.getX(), m.getY(), m.getZ(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 0.8f, 1.4f);
		} else if (d > 6 && d < 16 && st.cdCharge <= 0) {
			st.cdCharge = 200;
			st.chargeIn = 15;
			Vec3 dir = t.position().subtract(m.position());
			st.chargeDir = new Vec3(dir.x, 0, dir.z).normalize();
		}
	}

	private static void sidestep(Mob m, LivingEntity t, double power, RandomSource r) {
		Vec3 to = t.position().subtract(m.position());
		Vec3 side = new Vec3(-to.z, 0, to.x);
		if (r.nextBoolean()) side = side.scale(-1);
		push(m, side, power, 0.2);
	}

	public static void push(LivingEntity e, Vec3 dir, double power, double up) {
		Vec3 flat = new Vec3(dir.x, 0, dir.z);
		if (flat.lengthSqr() < 1e-4) return;
		flat = flat.normalize().scale(power);
		e.setDeltaMovement(flat.x, up, flat.z);
		e.hurtMarked = true;
		if (e instanceof ServerPlayer sp) com.carlostm2.rpgmod.spell.Caster.setVelocity(sp, e.getDeltaMovement());
	}

	public static void ring(ServerLevel l, Vec3 c, double r, net.minecraft.core.particles.ParticleOptions fx) {
		int n = (int) (r * 8);
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n;
			l.sendParticles(fx, c.x + Math.cos(a) * r, c.y + 0.15, c.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
		}
	}

}
