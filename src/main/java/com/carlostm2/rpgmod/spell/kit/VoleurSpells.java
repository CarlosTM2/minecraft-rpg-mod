package com.carlostm2.rpgmod.spell.kit;

import com.carlostm2.rpgmod.rpg.RpgClass;
import com.carlostm2.rpgmod.spell.Caster;
import com.carlostm2.rpgmod.spell.Constructs;
import com.carlostm2.rpgmod.spell.Effects;
import com.carlostm2.rpgmod.spell.Fx;
import com.carlostm2.rpgmod.spell.Spell;
import com.carlostm2.rpgmod.spell.Spells;
import com.carlostm2.rpgmod.spell.Tasks;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public final class VoleurSpells {
	private static final RpgClass C = RpgClass.VOLEUR;

	private VoleurSpells() {
	}

	public static void register() {
		Spells.add(C, 1, "coup_sournois", "Coup sournois", 10, 5, 6, false,
				"Double les dégâts quand il frappe dans le dos.", c -> {
					LivingEntity t = target(c, 4);
					if (t == null) return Spell.Result.FAIL;
					Vec3 toMe = c.feet().subtract(t.position());
					Vec3 tLook = t.getLookAngle();
					boolean behind = new Vec3(toMe.x, 0, toMe.z).normalize().dot(new Vec3(tLook.x, 0, tLook.z).normalize()) < -0.2;
					c.damage(t, behind ? 2f : 1f);
					c.burst(behind ? ParticleTypes.DAMAGE_INDICATOR : ParticleTypes.CRIT, c.center(t), behind ? 12 : 6, 0.3, 0.1);
					c.sound(SoundEvents.PLAYER_ATTACK_CRIT, 1f, behind ? 0.7f : 1.2f);
					return Spell.Result.CAST;
				});

		Spells.add(C, 10, "invisibilite", "Invisibilité", 15, 12, 0, false,
				"Invisible pendant 4 secondes, et la prochaine attaque est un coup critique.", (Spell.Simple) c -> {
					c.p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 80, 0, false, false));
					com.carlostm2.rpgmod.spell.Stealth.hide(c.p, 80);
					Effects.apply(c.p, Fx.NEXT_CRIT, 200);
					for (Mob m : c.level.getEntitiesOfClass(Mob.class, new AABB(c.feet(), c.feet()).inflate(24), m -> m.getTarget() == c.p)) {
						m.setTarget(null);
					}
					c.burst(ParticleTypes.LARGE_SMOKE, c.feet().add(0, 1, 0), 20, 0.4, 0.02);
					c.sound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 1f, 1.2f);
				});

		Spells.add(C, 20, "roulade", "Roulade", 10, 6, 0, false,
				"Esquive rapide, intouchable pendant une demi-seconde.", (Spell.Simple) c -> {
					Vec3 move = c.p.getDeltaMovement();
					Vec3 dir = new Vec3(move.x, 0, move.z).lengthSqr() > 0.002 ? new Vec3(move.x, 0, move.z).normalize() : c.flatLook();
					Vec3 dest = c.safeDestination(c.feet(), dir, 4);
					c.line(ParticleTypes.CLOUD, c.feet().add(0, 0.2, 0), dest.add(0, 0.2, 0), 0.4);
					c.moveTo(dest);
					Effects.apply(c.p, Fx.INVULNERABLE, 10);
					c.sound(SoundEvents.PLAYER_ATTACK_NODAMAGE, 1f, 1.5f);
				});

		Spells.add(C, 30, "lancer_de_dagues", "Lancer de dagues", 15, 8, 4, false,
				"Lance 3 dagues en éventail.", (Spell.Simple) c -> {
					for (int i = -1; i <= 1; i++) {
						Vec3 dir = rotateY(c.look(), Math.toRadians(15 * i));
						Constructs.add(new Constructs.Projectile(c, c.eye().subtract(0, 0.2, 0), dir.scale(1.4), 16,
								ParticleTypes.CRIT, (cc, self, e) -> {
							cc.damage(e, 1f);
							return true;
						}).withModel(c, com.carlostm2.rpgmod.item.RpgItems.item(com.carlostm2.rpgmod.item.WeaponKind.DAGUES), 0.7f, true));
					}
					c.sound(SoundEvents.TRIDENT_THROW, 0.7f, 1.6f);
				});

		Spells.add(C, 40, "lames_empoisonnees", "Lames empoisonnées", 15, 25, 0, false,
				"Ses coups empoisonnent pendant 10 secondes.", (Spell.Simple) c -> {
					Effects.apply(c.p, Fx.POISON_BLADES, 200);
					c.burst(ParticleTypes.ITEM_SLIME, c.feet().add(0, 1, 0), 15, 0.3, 0.05);
					c.sound(SoundEvents.BREWING_STAND_BREW, 1f, 1.2f);
				});

		Spells.add(C, 50, "pas_de_l_ombre", "Pas de l'ombre", 15, 10, 0, false,
				"Se téléporte derrière une cible, jusqu'à 6 blocs.", c -> {
					LivingEntity t = c.lookTarget(6);
					if (t == null) {
						c.message("Aucune cible à 6 blocs.");
						return Spell.Result.FAIL;
					}
					behind(c, t);
					Effects.apply(c.p, Fx.NEXT_CRIT, 100);
					return Spell.Result.CAST;
				});

		Spells.ultimate(C, "mille_entailles", "Mille entailles", 60, 90, 10, false,
				"Disparaît et réapparaît derrière chaque ennemi proche (8 max) en frappant chacun, puis revient à sa place.",
				c -> {
					List<LivingEntity> targets = new ArrayList<>(c.enemiesAround(c.feet(), 10));
					if (targets.isEmpty()) return Spell.Result.FAIL;
					if (targets.size() > 8) targets = targets.subList(0, 8);
					List<LivingEntity> list = targets;
					Vec3 home = c.feet();
					Effects.apply(c.p, Fx.INVULNERABLE, list.size() * 4 + 10);
					Tasks.repeat(4, list.size() + 1, i -> {
						if (i == list.size()) {
							c.moveTo(home);
							c.burst(ParticleTypes.LARGE_SMOKE, home.add(0, 1, 0), 15, 0.3, 0.02);
							return false;
						}
						LivingEntity e = list.get(i);
						if (!e.isAlive()) return true;
						behind(c, e);
						Effects.apply(c.p, Fx.NEXT_CRIT, 4);
						c.damage(e, 1f);
						c.burst(ParticleTypes.SWEEP_ATTACK, c.center(e), 2, 0.2, 0);
						return true;
					});
					return Spell.Result.CAST;
				});
	}

	static LivingEntity target(Caster c, double range) {
		LivingEntity t = c.lookTarget(range);
		if (t != null) return t;
		List<LivingEntity> f = c.enemiesInFront(range, 0.5);
		return f.isEmpty() ? null : f.get(0);
	}

	static void behind(Caster c, LivingEntity t) {
		Vec3 look = t.getLookAngle();
		Vec3 flat = new Vec3(look.x, 0, look.z);
		flat = flat.lengthSqr() < 1e-4 ? c.flatLook().reverse() : flat.normalize();
		Vec3 dest = t.position().subtract(flat.scale(1.3 + t.getBbWidth() / 2));
		c.burst(ParticleTypes.LARGE_SMOKE, c.feet().add(0, 1, 0), 10, 0.3, 0.02);
		c.moveTo(c.safeDestination(t.position(), flat.reverse(), 1.3 + t.getBbWidth() / 2));
		if (c.feet().distanceTo(dest) > 2) c.moveTo(dest);
		// Se tourne vers la cible.
		Vec3 d = t.position().subtract(c.feet());
		float yaw = (float) (Math.toDegrees(Math.atan2(d.z, d.x)) - 90);
		c.p.setYRot(yaw);
		c.p.setYHeadRot(yaw);
		c.burst(ParticleTypes.LARGE_SMOKE, c.feet().add(0, 1, 0), 10, 0.3, 0.02);
		c.sound(SoundEvents.ENDERMAN_TELEPORT, 0.6f, 1.6f);
	}

	static Vec3 rotateY(Vec3 v, double angle) {
		double cos = Math.cos(angle), sin = Math.sin(angle);
		return new Vec3(v.x * cos - v.z * sin, v.y, v.x * sin + v.z * cos);
	}
}
