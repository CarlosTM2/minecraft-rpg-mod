package com.carlostm2.rpgmod.spell.kit;

import com.carlostm2.rpgmod.rpg.RpgClass;
import com.carlostm2.rpgmod.spell.Caster;
import com.carlostm2.rpgmod.spell.Constructs;
import com.carlostm2.rpgmod.spell.Effects;
import com.carlostm2.rpgmod.spell.Fx;
import com.carlostm2.rpgmod.spell.Spell;
import com.carlostm2.rpgmod.spell.SpellEngine;
import com.carlostm2.rpgmod.spell.Spells;
import com.carlostm2.rpgmod.spell.Tasks;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class MecanicienSpells {
	private static final RpgClass C = RpgClass.MECANICIEN;
	private static final DustParticleOptions BRASS = new DustParticleOptions(0xB7950B, 1.2f);
	private static final DustParticleOptions STEEL = new DustParticleOptions(0x7F8C8D, 1.4f);
	static final String TURRET_SPELL = "mecanicien/tourelle";

	private MecanicienSpells() {
	}

	/** Une tourelle qui tire sur l'ennemi le plus proche (10 blocs). */
	static Constructs.Placed turret(Caster c, String kind, Vec3 at, int life, int rate, boolean recycle) {
		// Corps de la tourelle : des PV que les monstres peuvent faire tomber.
		com.carlostm2.rpgmod.mob.TurretEntity body = com.carlostm2.rpgmod.mob.Monsters.TOURELLE.create(c.level, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
		if (body != null) {
			double hp = 30 + 4 * c.data().level();
			var attr = body.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
			if (attr != null) attr.setBaseValue(hp);
			body.setHealth((float) hp);
			body.setPos(at.x, at.y, at.z);
			body.setCustomName(net.minecraft.network.chat.Component.literal("Tourelle de " + c.p.getName().getString()));
			c.level.addFreshEntity(body);
		}
		Constructs.Placed t = new Constructs.Placed(c, kind, at, life, (cc, self) -> {
			if (body != null) {
				if (!body.isAlive()) {
					cc.burst(ParticleTypes.EXPLOSION, self.pos.add(0, 0.8, 0), 2, 0.3, 0);
					cc.soundAt(self.pos, SoundEvents.GENERIC_EXPLODE, 0.6f, 1.6f);
					self.kill();
					return;
				}
				// Les monstres proches ciblent la tourelle : elle attire tous ceux qui n'ont pas de cible plus proche.
				if (self.age % 10 == 0) {
					for (net.minecraft.world.entity.Mob m : cc.level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
							new net.minecraft.world.phys.AABB(self.pos, self.pos).inflate(12), m -> m instanceof net.minecraft.world.entity.monster.Enemy)) {
						LivingEntity cur = m.getTarget();
						if (cur == body) continue;
						boolean closer = cur == null || !cur.isAlive() || m.distanceToSqr(body) < m.distanceToSqr(cur);
						if (closer && !(cur instanceof com.carlostm2.rpgmod.mob.TurretEntity)) {
							m.setTarget(body);
							cc.burst(ParticleTypes.ANGRY_VILLAGER, m.position().add(0, m.getBbHeight() + 0.3, 0), 1, 0.1, 0);
						}
					}
				}
			}
			if (++self.timer < (Effects.has(cc.p, Fx.TURBO) ? rate * 2 / 3 : rate)) return;
			LivingEntity target = null;
			double best = 100;
			Vec3 gun = self.pos.add(0, 1, 0);
			for (LivingEntity e : cc.enemiesAround(gun, 10)) {
				double d = e.distanceToSqr(gun);
				if (d < best) {
					best = d;
					target = e;
				}
			}
			if (target == null) return;
			self.timer = 0;
			// La tête de la tourelle se tourne vers sa cible.
			if (self.visuals.size() > 1) {
				Vec3 to = target.position().subtract(self.pos);
				float yaw = (float) Math.atan2(to.x, to.z);
				self.visuals.get(1).rotation(new org.joml.Quaternionf().rotationY(yaw), 3);
			}
			Constructs.Projectile shot = new Constructs.Projectile(cc, gun, cc.center(target).subtract(gun).normalize().scale(2), 12,
					ParticleTypes.SMOKE, (c2, pr, e) -> {
				c2.summonDamage(e, 1f);
				return true;
			});
			shot.homing = target;
			shot.particleCount = 1;
			shot.withModel(cc, com.carlostm2.rpgmod.item.FxItems.BALLE, 0.6f, false);
			Constructs.add(shot);
			cc.soundAt(gun, SoundEvents.DISPENSER_LAUNCH, 0.4f, 1.6f);
		});
		if (body != null) t.onRemove.add(() -> {
			if (!body.isRemoved()) body.discard();
		});
		t.onExpire((cc, self) -> {
			if (recycle) {
				// Passif Recyclage : quand une tourelle disparaît, la recharge de Tourelle baisse de 30 %.
				SpellEngine.reduceCooldown(cc.p, TURRET_SPELL, 0.3);
				cc.burst(ParticleTypes.SMOKE, self.pos.add(0, 0.5, 0), 8, 0.2, 0.02);
			}
		});
		// Modèle : un pied et une tête qui pivote.
		t.attach(c.groundModel(at, com.carlostm2.rpgmod.item.FxItems.TOURELLE_BASE, 1f));
		com.carlostm2.rpgmod.spell.Visual head = c.model(at.add(0, 0.95, 0), com.carlostm2.rpgmod.item.FxItems.TOURELLE_TETE, 0.9f, false);
		if (head != null) {
			head.follow = true;
			head.anchor = new Vec3(0, 0.95, 0);
		}
		t.attach(head);
		return t;
	}

	public static void register() {
		Spells.add(C, 1, "tourelle", "Tourelle", 15, 8, 3, false,
				"Pose une petite tourelle qui tire sur les ennemis proches (2 max, 30 s).", (Spell.Simple) c -> {
					Vec3 at = ChasseurSpells.groundInFront(c, 2.5);
					Constructs.limit(c, "turret", 2);
					Constructs.add(turret(c, "turret", at, 600, 15, true));
					c.soundAt(at, SoundEvents.ANVIL_PLACE, 0.5f, 1.6f);
				});

		Spells.add(C, 10, "cle_a_molette", "Clé à molette", 5, 3, 7, false,
				"Frappe un ennemi, ou répare une de ses tourelles (+10 s).", c -> {
					List<Constructs.Construct> turrets = Constructs.owned(c.p.getUUID(), "turret");
					for (Constructs.Construct t : turrets) {
						Vec3 to = t.pos.add(0, 0.7, 0).subtract(c.eye());
						if (to.length() < 5 && to.normalize().dot(c.look()) > 0.85) {
							t.life = Math.min(t.life + 200, t.age + 600);
							c.burst(ParticleTypes.HAPPY_VILLAGER, t.pos.add(0, 0.8, 0), 10, 0.3, 0);
							c.soundAt(t.pos, SoundEvents.ANVIL_USE, 0.5f, 1.5f);
							return Spell.Result.CAST;
						}
					}
					LivingEntity e = VoleurSpells.target(c, 4);
					if (e == null) return Spell.Result.FAIL;
					c.damage(e, 1f);
					c.sound(SoundEvents.ANVIL_LAND, 0.4f, 1.8f);
					return Spell.Result.CAST;
				});

		Spells.add(C, 20, "grenade", "Grenade", 15, 8, 8, false,
				"Lance une grenade qui explose en zone, sans casser le décor.", (Spell.Simple) c -> {
					Constructs.Projectile g = new Constructs.Projectile(c, c.eye(), c.look().scale(1.0).add(0, 0.25, 0), 30,
							ParticleTypes.SMOKE, (cc, self, e) -> {
						explode(cc, self.pos, 3, 1f);
						return true;
					});
					g.gravity = 0.05;
					g.onBlock((cc, self, at) -> explode(cc, at, 3, 1f));
					g.particleCount = 1;
					g.withModel(c, com.carlostm2.rpgmod.item.FxItems.GRENADE, 0.5f, false);
					g.spin = true;
					Constructs.add(g);
					c.sound(SoundEvents.SNOWBALL_THROW, 1f, 0.6f);
				});

		Spells.add(C, 30, "mine", "Mine", 15, 10, 10, false,
				"Pose une mine qui explose au passage d'un ennemi (3 max, 30 s).", (Spell.Simple) c -> {
					Vec3 at = c.feet();
					Constructs.limit(c, "mine", 3);
					Constructs.add(new Constructs.Placed(c, "mine", at, 600, (cc, self) -> {
						if (self.age < 20) return; // amorçage
						if (self.age % 10 == 0) cc.burst(new DustParticleOptions(0xE74C3C, 0.8f), self.pos.add(0, 0.1, 0), 1, 0, 0);
						if (!cc.enemiesAround(self.pos.add(0, 0.4, 0), 1.2).isEmpty()) {
							explode(cc, self.pos.add(0, 0.3, 0), 2.5, 1f);
							self.kill();
						}
					}));
					Constructs.lastAdded().attach(c.groundModel(at, com.carlostm2.rpgmod.item.FxItems.MINE, 0.8f));
					c.soundAt(at, SoundEvents.TRIPWIRE_ATTACH, 1f, 1f);
				});

		Spells.add(C, 40, "grappin", "Grappin", 10, 8, 0, false,
				"Se tracte jusqu'à un bloc visé, jusqu'à 15 blocs.", c -> {
					Vec3 from = c.eye();
					double range = com.carlostm2.rpgmod.item.Gear.holds(c.p, com.carlostm2.rpgmod.item.WeaponKind.PISTOLET) ? 20 : 15;
					Vec3 hit = c.aimPoint(range);
					if (hit.distanceTo(from) > range - 0.1) {
						c.message("Aucun bloc à portée.");
						return Spell.Result.FAIL;
					}
					c.line(STEEL, from.subtract(0, 0.3, 0), hit, 0.4);
					c.sound(SoundEvents.CROSSBOW_SHOOT, 1f, 0.8f);
					Effects.apply(c.p, Fx.NO_FALL, 100);
					Tasks.repeat(1, 30, i -> {
						Vec3 d = hit.subtract(c.feet().add(0, 1, 0));
						if (d.length() < 1.5 || !c.p.isAlive()) {
							Caster.setVelocity(c.p, c.p.getDeltaMovement().scale(0.3));
							return false;
						}
						Caster.setVelocity(c.p, d.normalize().scale(1.2));
						c.p.resetFallDistance();
						if (i % 3 == 0) c.line(STEEL, c.eye().subtract(0, 0.3, 0), hit, 0.6);
						return true;
					});
					return Spell.Result.CAST;
				});

		Spells.add(C, 50, "bouclier_deployable", "Bouclier déployable", 20, 20, 0, false,
				"Une barrière mécanique de 4 blocs de large et 3 de haut pendant 6 secondes : arrête les ennemis et leurs projectiles.",
				(Spell.Simple) c -> {
					Vec3 dir = c.flatLook();
					Vec3 center = c.feet().add(dir.scale(2));
					Vec3 side = new Vec3(-dir.z, 0, dir.x);
					Constructs.add(new Constructs.Placed(c, "wall", center, 120, (cc, self) -> {
						Vec3 a = center.subtract(side.scale(2));
						Vec3 b = center.add(side.scale(2));
						if (self.age % 4 == 0) {
							for (double y = 0.2; y <= 3.0; y += 0.55) cc.line(STEEL, a.add(0, y, 0), b.add(0, y, 0), 0.35);
						}
						AABB box = new AABB(a.add(0, 0, 0), b.add(0, 3.2, 0)).inflate(0.8, 0, 0.8);
						for (LivingEntity e : cc.level.getEntitiesOfClass(LivingEntity.class, box, e -> Caster.isEnemy(e, cc.p))) {
							Vec3 rel = e.position().subtract(center);
							if (Math.abs(rel.dot(dir)) < 1.0 && Math.abs(rel.dot(side)) < 2.2) {
								double sign = rel.dot(dir) >= 0 ? 1 : -1;
								e.setDeltaMovement(dir.scale(0.4 * sign).add(0, 0.05, 0));
								e.needsSync = true;
							}
						}
						for (Projectile pr : cc.level.getEntitiesOfClass(Projectile.class, box.inflate(0.5),
								pr -> !(pr.getOwner() instanceof Player))) {
							cc.burst(ParticleTypes.CRIT, pr.position(), 4, 0.1, 0.05);
							pr.discard();
						}
					}));
					Constructs.Construct wall = Constructs.lastAdded();
					for (int k = -2; k < 2; k++) {
						for (int h = 0; h < 3; h++) {
							Vec3 at = center.add(side.scale(k + 0.5)).add(0, h + 0.5, 0);
							com.carlostm2.rpgmod.spell.Visual bar = c.model(at, net.minecraft.world.item.Items.IRON_BARS, 1f, false);
							if (bar != null) bar.rotation(new org.joml.Quaternionf().rotationY((float) Math.atan2(dir.x, dir.z)), 0);
							wall.attach(bar);
						}
					}
					c.sound(SoundEvents.PISTON_EXTEND, 1f, 0.8f);
				});

		Spells.ultimate(C, "forteresse_mecanique", "Forteresse mécanique", 60, 90, 3, false,
				"Déploie 4 tourelles en plus autour de lui pendant 10 secondes, au-delà de la limite de 2.",
				(Spell.Simple) c -> {
					for (int k = 0; k < 4; k++) {
						double a = Math.PI / 4 + k * Math.PI / 2;
						Vec3 at = c.feet().add(Math.cos(a) * 2.5, 0, Math.sin(a) * 2.5);
						Constructs.add(turret(c, "turret_fortress", at, 200, 10, false));
					}
					c.sound(SoundEvents.IRON_GOLEM_REPAIR, 1f, 0.8f);
				});
	}

	static void explode(Caster c, Vec3 at, double r, float mult) {
		for (LivingEntity e : c.enemiesAround(at, r)) {
			c.damage(e, mult);
			c.push(e, at, 0.5, 0.3);
		}
		c.burst(ParticleTypes.EXPLOSION, at, 3, r / 3, 0);
		c.burst(ParticleTypes.LARGE_SMOKE, at, 10, r / 3, 0.02);
		c.soundAt(at, SoundEvents.GENERIC_EXPLODE, 0.8f, 1.2f);
	}
}
