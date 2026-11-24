package com.carlostm2.rpgmod.spell.kit;

import com.carlostm2.rpgmod.rpg.RpgClass;
import com.carlostm2.rpgmod.spell.Caster;
import com.carlostm2.rpgmod.spell.Constructs;
import com.carlostm2.rpgmod.spell.Effects;
import com.carlostm2.rpgmod.spell.Fx;
import com.carlostm2.rpgmod.spell.Spell;
import com.carlostm2.rpgmod.spell.Spells;
import com.carlostm2.rpgmod.spell.Tasks;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public final class ChasseurSpells {
	private static final RpgClass C = RpgClass.CHASSEUR;

	private ChasseurSpells() {
	}

	/** Tire une flèche en particules. Elle poursuit une cible marquée par la Marque du prédateur. */
	static Constructs.Projectile arrow(Caster c, Vec3 dir, double speed, double range, Constructs.Projectile.Hit hit) {
		double r = range * (Effects.has(c.p, Fx.EAGLE_EYE) ? 1.3 : 1);
		Constructs.Projectile p = new Constructs.Projectile(c, c.eye().subtract(0, 0.1, 0), dir.normalize().scale(speed), r,
				ParticleTypes.CRIT, hit);
		p.particleCount = 1;
		p.homing = markedTarget(c, dir);
		p.withModel(c, net.minecraft.world.item.Items.ARROW, 0.8f, true);
		return Constructs.add(p);
	}

	private static LivingEntity markedTarget(Caster c, Vec3 dir) {
		LivingEntity best = null;
		double bestDot = 0.5;
		for (LivingEntity e : c.enemiesAround(c.feet(), 40)) {
			Effects.Entry m = Effects.get(e, Fx.MARKED);
			if (m == null || m.source() != c.p) continue;
			double dot = c.center(e).subtract(c.eye()).normalize().dot(dir.normalize());
			if (dot > bestDot) {
				bestDot = dot;
				best = e;
			}
		}
		return best;
	}

	public static void register() {
		Spells.add(C, 1, "tir_charge", "Tir chargé", 10, 3, 5, false,
				"Appuie pour tendre l'arc, appuie encore pour tirer : plus il tend longtemps (2 s max), plus le tir fait mal.",
				c -> {
					Effects.Entry charging = Effects.get(c.p, Fx.CHARGING);
					if (charging == null) {
						long start = Effects.now();
						Effects.apply(c.p, Fx.CHARGING, 60, start, c.p);
						c.slow(c.p, 60, 1);
						c.sound(SoundEvents.CROSSBOW_LOADING_START, 1f, 1f);
						Tasks.repeat(5, 12, i -> {
							Effects.Entry ch = Effects.get(c.p, Fx.CHARGING);
							if (ch == null || ch.value() != start) return false;
							c.burst(ParticleTypes.ENCHANT, c.eye().add(c.look()), 2 + i, 0.2, 0.2);
							if (i == 11) {
								release(c, start);
								com.carlostm2.rpgmod.spell.SpellEngine.charge(c.p, c.spell);
							}
							return true;
						});
						return Spell.Result.PENDING;
					}
					release(c, (long) charging.value());
					return Spell.Result.CAST;
				});

		Spells.add(C, 10, "tir_de_recul", "Tir de recul", 10, 8, 5, false,
				"Tire et bondit 4 blocs en arrière.", (Spell.Simple) c -> {
					arrow(c, c.look(), 2.5, 30, (cc, self, e) -> {
						cc.damage(e, 1f);
						return true;
					});
					Vec3 back = c.flatLook().reverse();
					c.launch(new Vec3(back.x * 0.9, 0.45, back.z * 0.9));
					c.sound(SoundEvents.ARROW_SHOOT, 1f, 1.1f);
				});

		Spells.add(C, 20, "pluie_de_fleches", "Pluie de flèches", 20, 12, 3, false,
				"Une pluie de flèches tombe sur une zone de 5 blocs pendant 3 secondes, là où il vise.", (Spell.Simple) c -> {
					LivingEntity aimed = c.lookTarget(24);
					Vec3 center = groundAt(c, aimed != null ? aimed.position().add(0, 0.5, 0) : c.aimPoint(24));
					c.ring(new DustParticleOptions(0x27AE60, 1.2f), center.add(0, 0.2, 0), 5, 40);
					c.sound(SoundEvents.ARROW_SHOOT, 1f, 0.6f);
					Tasks.repeat(3, 20, i -> {
						for (int k = 0; k < 3; k++) {
							double a = c.level.getRandom().nextDouble() * Math.PI * 2;
							double r = Math.sqrt(c.level.getRandom().nextDouble()) * 5;
							Vec3 ground = center.add(Math.cos(a) * r, 0, Math.sin(a) * r);
							Constructs.Projectile arrow = new Constructs.Projectile(c, ground.add(0, 14, 0), new Vec3(0, -1.6, 0), 18,
									ParticleTypes.CRIT, (cc, self, e) -> {
								cc.damage(e, 1f);
								return true;
							});
							arrow.particleCount = 1;
							arrow.withModel(c, net.minecraft.world.item.Items.ARROW, 0.8f, true);
							Constructs.add(arrow);
						}
						if (i % 5 == 0) c.ring(new DustParticleOptions(0x27AE60, 1.2f), center.add(0, 0.2, 0), 5, 40);
						return c.p.isAlive();
					});
				});

		Spells.add(C, 70, "fleche_percante", "Flèche perçante", 15, 8, 7, false,
				"Traverse jusqu'à 3 ennemis.", (Spell.Simple) c -> {
					int[] count = {0};
					Constructs.Projectile p = arrow(c, c.look(), 3, 40, (cc, self, e) -> {
						cc.damage(e, 1f);
						return ++count[0] >= 3;
					});
					p.particle = ParticleTypes.ELECTRIC_SPARK;
					c.sound(SoundEvents.ARROW_SHOOT, 1f, 0.7f);
				});

		Spells.add(C, 30, "piege_a_machoires", "Piège à mâchoires", 15, 12, 4, false,
				"Pose un piège qui immobilise la cible 3 secondes (3 pièges max, 60 s).", (Spell.Simple) c -> {
					Vec3 at = groundInFront(c, 3);
					Constructs.limit(c, "trap", 3);
					Constructs.Placed trap = new Constructs.Placed(c, "trap", at, 1200, (cc, self) -> {
						if (self.age % 10 == 0) cc.ring(new DustParticleOptions(0x7F8C8D, 1f), self.pos.add(0, 0.1, 0), 0.5, 8);
						for (LivingEntity e : cc.enemiesAround(self.pos.add(0, 0.5, 0), 1.2)) {
							cc.damage(e, 1f);
							cc.stun(e, 60);
							cc.soundAt(self.pos, SoundEvents.CHAIN_PLACE, 1f, 0.6f);
							cc.burst(ParticleTypes.CRIT, self.pos.add(0, 0.5, 0), 15, 0.3, 0.1);
							self.kill();
							return;
						}
					});
					trap.attach(c.groundModel(at, com.carlostm2.rpgmod.item.FxItems.PIEGE, 0.9f));
					Constructs.add(trap);
					c.soundAt(at, SoundEvents.CHAIN_PLACE, 1f, 1.2f);
				});

		Spells.add(C, 40, "volee", "Volée", 20, 10, 4, false,
				"Tire 4 flèches en rafale.", (Spell.Simple) c -> Tasks.repeat(4, 4, i -> {
					if (!c.p.isAlive()) return false;
					arrow(c, c.look(), 2.8, 30, (cc, self, e) -> {
						cc.damage(e, 1f);
						return true;
					});
					c.sound(SoundEvents.ARROW_SHOOT, 0.8f, 1.2f + i * 0.1f);
					return true;
				}));

		Spells.add(C, 50, "oeil_du_faucon", "Œil du faucon", 20, 30, 0, false,
				"+30 % de portée et de chances de critique pendant 8 secondes.", (Spell.Simple) c -> {
					Effects.apply(c.p, Fx.EAGLE_EYE, 160);
					Effects.apply(c.p, Fx.CRIT_BUFF, 160, 0.3, c.p);
					c.p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 160, 0, false, false));
					c.burst(ParticleTypes.END_ROD, c.eye(), 10, 0.3, 0.02);
					c.sound(SoundEvents.SPYGLASS_USE, 1f, 1f);
				});

		Spells.ultimate(C, "marque_du_predateur", "Marque du prédateur", 60, 90, 0, false,
				"Marque jusqu'à 5 ennemis pendant 8 secondes : ses tirs les poursuivent, et chaque cible marquée tuée recharge un de ses sorts.",
				c -> {
					List<LivingEntity> list = new ArrayList<>();
					for (LivingEntity e : c.enemiesAround(c.feet(), 30)) {
						Vec3 to = c.center(e).subtract(c.eye()).normalize();
						if (to.dot(c.look()) > 0.5) list.add(e);
					}
					if (list.isEmpty()) return Spell.Result.FAIL;
					list.sort((a, b) -> Double.compare(a.distanceToSqr(c.p), b.distanceToSqr(c.p)));
					for (LivingEntity e : list.subList(0, Math.min(5, list.size()))) {
						Effects.apply(e, Fx.MARKED, 160, 1, c.p);
						c.follow(e, com.carlostm2.rpgmod.item.FxItems.MARQUE, 0.9f, new Vec3(0, e.getBbHeight() + 0.7, 0), 160,
								() -> Effects.has(e, Fx.MARKED), true, 6f, 0);
						e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 160, 0), c.p);
					}
					c.sound(SoundEvents.EVOKER_PREPARE_ATTACK, 1f, 1.4f);
					return Spell.Result.CAST;
				});
	}

	private static void release(Caster c, long start) {
		Effects.remove(c.p, Fx.CHARGING);
		c.p.removeEffect(MobEffects.SLOWNESS);
		double held = Math.min(40, Effects.now() - start);
		float mult = 1f + (float) (held / 40.0) * 2f;
		arrow(c, c.look(), 3, 45, (cc, self, e) -> {
			cc.damage(e, mult);
			return true;
		}).particle = held >= 40 ? ParticleTypes.FLAME : ParticleTypes.CRIT;
		c.sound(SoundEvents.CROSSBOW_SHOOT, 1f, 1.3f - (float) (held / 80.0));
	}

	/** Le sol sous un point (jusqu'à 10 blocs plus bas). */
	static Vec3 groundAt(Caster c, Vec3 at) {
		Vec3 top = at.add(0, 1, 0);
		var hit = c.level.clip(new net.minecraft.world.level.ClipContext(top, top.subtract(0, 11, 0),
				net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE,
				net.minecraft.world.phys.shapes.CollisionContext.empty()));
		return hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? at : hit.getLocation();
	}

	/** Point au sol devant le joueur (jusqu'à {@code dist} blocs). */
	static Vec3 groundInFront(Caster c, double dist) {
		Vec3 aim = c.aimPoint(dist + 1);
		Vec3 base = aim.distanceTo(c.eye()) < dist ? aim : c.feet().add(c.flatLook().scale(dist));
		Vec3 top = base.add(0, 1.5, 0);
		var hit = c.level.clip(new net.minecraft.world.level.ClipContext(top, top.subtract(0, 6, 0),
				net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE,
				net.minecraft.world.phys.shapes.CollisionContext.empty()));
		return hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? c.feet() : hit.getLocation();
	}
}
