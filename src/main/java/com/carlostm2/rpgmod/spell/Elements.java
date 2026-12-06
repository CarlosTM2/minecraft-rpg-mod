package com.carlostm2.rpgmod.spell;

import com.carlostm2.rpgmod.rpg.Element;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Effets des éléments. Chaque coup d'un sort déclenche l'effet de l'élément du lanceur ; les attaques
 * de base le déclenchent une fois sur quatre. Les sorts sans dégâts ont leur propre petit effet.
 * Les valeurs collent à celles affichées dans l'arbre de sorts.
 */
public final class Elements {
	private static final ThreadLocal<Boolean> BUSY = ThreadLocal.withInitial(() -> false);
	private static final Map<UUID, Integer> WATER_HITS = new HashMap<>();

	private Elements() {
	}

	public static boolean busy() {
		return BUSY.get();
	}

	public static ParticleOptions particle(Element e) {
		return switch (e) {
			case FEU -> ParticleTypes.FLAME;
			case EAU -> ParticleTypes.SPLASH;
			case VENT -> ParticleTypes.CLOUD;
			case TERRE -> new DustParticleOptions(0xA0522D, 1.6f);
			case FOUDRE -> ParticleTypes.ELECTRIC_SPARK;
			case LUMIERE -> ParticleTypes.END_ROD;
			case OMBRE -> ParticleTypes.SQUID_INK;
		};
	}

	/** Un sort (ou une attaque de base si {@code basic}) vient de toucher. */
	public static void onHit(Caster c, LivingEntity t, float amount, boolean basic) {
		onHit(c, t, amount, basic, null);
	}

	/** {@code weapon} : élément de l'arme, utilisé pour les coups de mêlée si le joueur n'a pas encore choisi d'élément. */
	public static void onHit(Caster c, LivingEntity t, float amount, boolean basic, Element weapon) {
		if (BUSY.get() || c.p == null) return;
		ServerPlayer p = c.p;
		Element e = RpgAttachments.element(p).orElse(weapon);
		if (e == null) return;
		if (basic && p.getRandom().nextFloat() >= 0.25f) return;
		boolean ult = c.spell != null && c.spell.ultimate();
		ServerLevel level = (ServerLevel) p.level();
		BUSY.set(true);
		try {
			c.burst(particle(e), c.center(t), 10, 0.3, 0.05);
			switch (e) {
				case FEU -> {
					t.igniteForSeconds(3f);
					float dot = amount * 0.25f;
					Tasks.repeat(20, 3, i -> {
						if (!t.isAlive()) return false;
						raw(c, t, dot);
						c.burst(ParticleTypes.FLAME, c.center(t), 4, 0.25, 0.02);
						return true;
					});
				}
				case EAU -> {
					c.slow(t, 40, 1);
					int n = WATER_HITS.merge(t.getUUID(), 1, Integer::sum);
					if (n >= 3) {
						WATER_HITS.remove(t.getUUID());
						c.stun(t, 30);
						t.setTicksFrozen(160);
						c.burst(ParticleTypes.SNOWFLAKE, c.center(t), 25, 0.4, 0.05);
						c.soundAt(t.position(), SoundEvents.GLASS_BREAK, 0.6f, 1.6f);
					}
				}
				case VENT -> {
					c.push(t, p.position(), ult ? 1.4 : 0.7, 0.3);
					p.addEffect(new MobEffectInstance(MobEffects.SPEED, 60, 0, false, false, true));
				}
				case TERRE -> {
					c.stun(t, ult ? 30 : 10);
					Effects.apply(p, Fx.DAMAGE_REDUCTION, 60, 0.1, p);
				}
				case FOUDRE -> {
					List<LivingEntity> near = new java.util.ArrayList<>(c.enemiesAround(t.position(), 6));
					near.remove(t);
					near.sort((a, b) -> Double.compare(a.distanceToSqr(t), b.distanceToSqr(t)));
					for (int i = 0; i < Math.min(2, near.size()); i++) {
						LivingEntity n = near.get(i);
						raw(c, n, amount * 0.5f);
						c.line(ParticleTypes.ELECTRIC_SPARK, c.center(t), c.center(n), 0.3);
					}
					if (!near.isEmpty()) c.soundAt(t.position(), SoundEvents.TRIDENT_THUNDER, 0.3f, 1.8f);
				}
				case LUMIERE -> {
					for (ServerPlayer ally : c.allies(p.position(), 8)) c.heal(ally, amount * 0.3f);
					t.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 20, 0), p);
				}
				case OMBRE -> {
					c.heal(p, amount * 0.15f);
					t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0), p);
					c.line(new DustParticleOptions(0x6C3483, 1f), c.center(t), p.position().add(0, 1, 0), 0.4);
				}
			}
			if (ult) c.pulse(t.position().add(0, 0.3, 0), com.carlostm2.rpgmod.item.FxItems.ONDE, 0.5f, 4f, 4, 8, true);
			// Fusion : l'ultime prend aussi la couleur de la fusion et un effet en plus (et un coup de sort sur quatre).
			var fu = com.carlostm2.rpgmod.rpg.Fusion.fusion(p).orElse(null);
			if (fu != null && (ult || (!basic && p.getRandom().nextFloat() < 0.25f))) {
				c.burst(new DustParticleOptions(fu.color | 0x202020, 1.8f), c.center(t), ult ? 40 : 12, 0.5, 0.05);
				switch (fu) {
					case VIDE -> {
						// Le Vide aspire : les ennemis proches sont tirés vers la cible.
						for (LivingEntity n : c.enemiesAround(t.position(), ult ? 7 : 4)) if (n != t) c.push(n, t.position(), -0.6, 0.1);
					}
					case ETERNITE -> c.slow(t, ult ? 80 : 30, ult ? 4 : 2);
					case ABIME -> {
						t.addEffect(new MobEffectInstance(MobEffects.WITHER, ult ? 100 : 40, 1), p);
						t.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 40, 0), p);
					}
				}
			}
		} finally {
			BUSY.set(false);
		}
	}

	/** Un sort sans dégâts vient d'être lancé. */
	public static void onUtilityCast(Caster c) {
		if (c.p == null) return;
		ServerPlayer p = c.p;
		Element e = RpgAttachments.element(p).orElse(null);
		if (e == null) return;
		BUSY.set(true);
		try {
			c.ring(particle(e), c.feet().add(0, 0.3, 0), 1.5, 16);
			switch (e) {
				case FEU -> c.enemiesAround(c.feet(), 3).forEach(t -> t.igniteForSeconds(2f));
				case EAU -> {
					p.removeEffect(MobEffects.SLOWNESS);
					p.setTicksFrozen(0);
				}
				case VENT -> p.addEffect(new MobEffectInstance(MobEffects.SPEED, 60, 1, false, false, true));
				case TERRE -> Effects.apply(p, Fx.DAMAGE_REDUCTION, 60, 0.2, p);
				case FOUDRE -> {
					List<LivingEntity> near = c.enemiesAround(c.feet(), 8);
					if (!near.isEmpty()) {
						LivingEntity t = near.get(0);
						raw(c, t, c.power(0.5f) + 2f);
						c.line(ParticleTypes.ELECTRIC_SPARK, c.eye(), c.center(t), 0.3);
					}
				}
				case LUMIERE -> {
					for (ServerPlayer ally : c.allies(p.position(), 6)) c.heal(ally, 2f + p.getMaxHealth() * 0.05f);
				}
				case OMBRE -> c.enemiesAround(c.feet(), 5).forEach(t -> t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0), p));
			}
		} finally {
			BUSY.set(false);
		}
	}

	/** Dégâts élémentaires directs (ne relancent pas d'effet). */
	private static void raw(Caster c, LivingEntity t, float amount) {
		if (amount <= 0 || !t.isAlive()) return;
		t.damageCooldownTime = 0;
		t.hurtServer((ServerLevel) c.p.level(), c.p.damageSources().indirectMagic(c.p, c.p), amount);
	}

	public static void forget(UUID id) {
		WATER_HITS.remove(id);
	}
}
