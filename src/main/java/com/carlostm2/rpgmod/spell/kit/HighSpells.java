package com.carlostm2.rpgmod.spell.kit;

import com.carlostm2.rpgmod.item.FxItems;
import com.carlostm2.rpgmod.rpg.RpgClass;
import com.carlostm2.rpgmod.spell.Caster;
import com.carlostm2.rpgmod.spell.Constructs;
import com.carlostm2.rpgmod.spell.Effects;
import com.carlostm2.rpgmod.spell.Fx;
import com.carlostm2.rpgmod.spell.Spell;
import com.carlostm2.rpgmod.spell.Spells;
import com.carlostm2.rpgmod.spell.Tasks;
import com.carlostm2.rpgmod.spell.Visual;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Sorts des niveaux 60 à 90 des 10 classes. */
public final class HighSpells {
	private static final DustParticleOptions BLOOD = new DustParticleOptions(0x922B21, 1.3f);
	private static final DustParticleOptions GOLD = new DustParticleOptions(0xF1C40F, 1.5f);
	private static final DustParticleOptions ARCANE = new DustParticleOptions(0x9B59B6, 1.4f);
	private static final DustParticleOptions SPIRIT = new DustParticleOptions(0x1ABC9C, 1.3f);
	private static final DustParticleOptions SOUL = new DustParticleOptions(0x8E44AD, 1.4f);
	private static final DustParticleOptions KI = new DustParticleOptions(0xF0B27A, 1.6f);

	private HighSpells() {
	}

	public static void register() {
		guerrier();
		gardien();
		voleur();
		moine();
		chasseur();
		mage();
		lancier();
		faucheur();
		invocateur();
		mecanicien();
	}

	// ------------------------------------------------------------------ outils

	private static LivingEntity frontTarget(Caster c, double range) {
		LivingEntity t = c.lookTarget(range);
		if (t != null) return t;
		List<LivingEntity> f = c.enemiesInFront(range, 0.5);
		return f.isEmpty() ? null : f.get(0);
	}

	/** Saignement / brûlure : {@code count} coups de {@code amount}, un par seconde. */
	private static void dot(Caster c, LivingEntity t, float amount, int count, DustParticleOptions fx) {
		Tasks.repeat(20, count, i -> {
			if (!t.isAlive()) return false;
			c.damageRaw(t, amount);
			c.burst(fx, c.center(t), 6, 0.25, 0.02);
			return true;
		});
	}

	/** Un objet 3D qui tombe du ciel jusqu'au sol en {@code ticks}, puis {@code onLand}. */
	private static void fallFromSky(Caster c, Vec3 ground, net.minecraft.world.level.ItemLike item, float scale, double height, int ticks, Runnable onLand) {
		Visual v = c.model(ground.add(0, height, 0), item, scale, false);
		if (v != null) {
			v.glow();
			v.pointTo(new Vec3(0, -1, 0), 0);
			Tasks.later(1, () -> v.moveTo(ground.add(0, 0.6, 0)));
		}
		Tasks.repeat(2, ticks / 2, i -> {
			double h = height * (1 - (double) i / (ticks / 2));
			c.burst(ParticleTypes.FLAME, ground.add(0, h, 0), 2, 0.2, 0.02);
			return true;
		});
		Tasks.later(ticks, () -> {
			if (v != null) Tasks.later(6, v::remove);
			onLand.run();
		});
	}

	// ------------------------------------------------------------------ Guerrier

	private static void guerrier() {
		RpgClass C = RpgClass.GUERRIER;
		Spells.add(C, 60, "brise_armure", "Brise-armure", 20, 14, 7, false,
				"Frappe lourde : la cible subit 30 % de dégâts en plus pendant 8 secondes.", c -> {
					LivingEntity t = frontTarget(c, 4);
					if (t == null) return Spell.Result.FAIL;
					c.damage(t, 1f);
					Effects.apply(t, Fx.VULNERABLE, 160, 0.3, c.p);
					c.follow(t, FxItems.BOUCLIER_SPECTRAL, 0.8f, new Vec3(0, t.getBbHeight() + 0.5, 0), 20, () -> true, true, 20f, 0);
					c.burst(ParticleTypes.ENCHANTED_HIT, c.center(t), 25, 0.4, 0.2);
					c.soundAt(t.position(), SoundEvents.ANVIL_LAND, 0.6f, 1.4f);
					return Spell.Result.CAST;
				});
		Spells.add(C, 70, "entaille", "Entaille", 15, 10, 5, false,
				"Entaille profonde qui fait saigner la cible pendant 6 secondes.", c -> {
					LivingEntity t = frontTarget(c, 4);
					if (t == null) return Spell.Result.FAIL;
					c.damage(t, 1f);
					dot(c, t, c.power(0.25f), 6, BLOOD);
					GuerrierSpells.spinBlade(c, com.carlostm2.rpgmod.item.RpgItems.item(com.carlostm2.rpgmod.item.WeaponKind.EPEE), 1.2, 1.2f, 5);
					c.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.6f);
					return Spell.Result.CAST;
				});
		Spells.add(C, 80, "second_souffle", "Second souffle", 25, 90, 0, false,
				"Reprend son souffle : rend 25 % de ses PV max.", (Spell.Simple) c -> {
					c.heal(c.p, c.p.getMaxHealth() * 0.25f);
					c.pulse(c.feet().add(0, 0.2, 0), FxItems.ONDE, 0.5f, 5f, 8, 12, true);
					c.follow(c.p, FxItems.AUREOLE, 0.7f, new Vec3(0, 2.2, 0), 40, () -> true, true, 6f, 0);
					c.burst(ParticleTypes.HEART, c.feet().add(0, 1.5, 0), 8, 0.5, 0.1);
					c.sound(SoundEvents.BEACON_POWER_SELECT, 1f, 1.4f);
				});
		Spells.add(C, 90, "lame_d_onde", "Lame d'onde", 30, 16, 12, false,
				"Une onde tranchante file droit devant et frappe tout sur 8 blocs.", (Spell.Simple) c -> {
					Vec3 dir = c.flatLook();
					Constructs.Projectile p = new Constructs.Projectile(c, c.feet().add(0, 1, 0), dir.scale(0.9), 8, ParticleTypes.SWEEP_ATTACK,
							(cc, self, e) -> {
								cc.damage(e, 1f);
								cc.push(e, self.pos.subtract(dir), 0.5, 0.2);
								return false;
							});
					p.radius = 1.3;
					p.withModel(c, FxItems.LAME_GEANTE, 2.2f, false);
					if (p.model != null) {
						p.model.glow();
						p.model.pointTo(dir.add(0, 0.0001, 0).cross(new Vec3(0, 1, 0)), 0);
					}
					Constructs.add(p);
					c.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.5f);
				});
	}

	// ------------------------------------------------------------------ Gardien

	private static void gardien() {
		RpgClass C = RpgClass.GARDIEN;
		Spells.add(C, 60, "renvoi", "Renvoi", 15, 18, 0, false,
				"Renvoie 30 % des dégâts encaissés pendant 5 secondes.", (Spell.Simple) c -> {
					Effects.apply(c.p, Fx.REFLECT, 100, 0.3, c.p);
					c.follow(c.p, FxItems.BULLE, 2.4f, new Vec3(0, 0.95, 0), 100, () -> Effects.has(c.p, Fx.REFLECT), true, -2f, 0);
					c.sound(SoundEvents.SHIELD_BLOCK, 1f, 0.6f);
				});
		Spells.add(C, 70, "fortification", "Fortification", 20, 25, 0, false,
				"Bouclier d'absorption égal à 20 % de ses PV max.", (Spell.Simple) c -> {
					c.p.setAbsorptionAmount(Math.max(c.p.getAbsorptionAmount(), c.p.getMaxHealth() * 0.2f));
					for (int k = 0; k < 4; k++) {
						double a = Math.PI / 2 * k;
						Visual v = c.model(c.feet().add(Math.cos(a) * 1.2, 1, Math.sin(a) * 1.2), FxItems.BOUCLIER_SPECTRAL, 1f, false);
						if (v != null) {
							v.glow().pointTo(new Vec3(Math.cos(a), 0, Math.sin(a)), 0);
							v.scale(0.1f, 20);
							Tasks.later(20, v::remove);
						}
					}
					c.sound(SoundEvents.ARMOR_EQUIP_NETHERITE, 1f, 0.8f);
				});
		Spells.add(C, 80, "bastion", "Bastion", 30, 30, 0, false,
				"Zone de 4 blocs : les alliés y prennent 25 % de dégâts en moins pendant 8 secondes.", (Spell.Simple) c -> {
					Vec3 center = c.feet();
					Constructs.add(new Constructs.Placed(c, "bastion", center, 160, (cc, self) -> {
						for (ServerPlayer ally : cc.allies(center, 4)) Effects.apply(ally, Fx.DAMAGE_REDUCTION, 10, 0.25, cc.p);
						if (self.age % 10 == 0) cc.ring(GOLD, center.add(0, 0.2, 0), 4, 32);
					}));
					Visual dome = c.model(center, FxItems.DOME, 0.5f, false);
					if (dome != null) {
						dome.glow();
						Tasks.later(1, () -> {
							dome.scale(4.2f, 8);
							dome.offset(new Vec3(0, 2.1, 0), 8);
						});
						Constructs.lastAdded().attach(dome);
					}
					for (int k = 0; k < 4; k++) {
						double a = Math.PI / 2 * k + Math.PI / 4;
						Visual s = c.groundModel(center.add(Math.cos(a) * 3.6, 0, Math.sin(a) * 3.6), FxItems.BOUCLIER_SPECTRAL, 1.2f);
						if (s != null) {
							s.glow().pointTo(new Vec3(Math.cos(a), 0, Math.sin(a)), 0);
							Constructs.lastAdded().attach(s);
						}
					}
					c.sound(SoundEvents.BEACON_ACTIVATE, 1f, 0.8f);
				});
		Spells.add(C, 90, "poussee", "Poussée", 20, 12, 8, false,
				"Repousse violemment les ennemis en cône devant lui.", (Spell.Simple) c -> {
					for (LivingEntity e : c.enemiesInFront(6, 0.4)) {
						c.damage(e, 1f);
						c.push(e, c.feet(), 1.6, 0.5);
						c.stun(e, 15);
					}
					Vec3 dir = c.flatLook();
					for (int i = 1; i <= 3; i++) {
						int k = i;
						Tasks.later(i * 2, () -> c.pulse(c.feet().add(dir.scale(k * 1.6)).add(0, 1, 0), FxItems.ONDE, 0.5f, 2f + k, 3, 6, true));
					}
					c.sound(SoundEvents.RAVAGER_ROAR, 0.7f, 1.4f);
				});
	}

	// ------------------------------------------------------------------ Voleur

	private static void voleur() {
		RpgClass C = RpgClass.VOLEUR;
		Spells.add(C, 60, "bombe_fumigene", "Bombe fumigène", 20, 18, 0, false,
				"Nuage de fumée : aveugle et ralentit les ennemis dans la zone pendant 5 secondes.", (Spell.Simple) c -> {
					Vec3 at = ChasseurSpells.groundInFront(c, 4);
					Constructs.add(new Constructs.Placed(c, "fumee", at, 100, (cc, self) -> {
						for (LivingEntity e : cc.enemiesAround(at, 4)) {
							e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0), cc.p);
							cc.slow(e, 20, 1);
						}
						cc.burst(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.add(0, 0.5, 0), 3, 2, 0.01);
					}));
					Visual v = c.model(at.add(0, 1, 0), FxItems.FUMEE, 0.5f, false);
					if (v != null) {
						Tasks.later(1, () -> v.scale(6f, 6));
						Constructs.lastAdded().attach(v);
					}
					c.soundAt(at, SoundEvents.GENERIC_EXPLODE, 0.4f, 1.8f);
				});
		Spells.add(C, 70, "marque_mortelle", "Marque mortelle", 15, 16, 0, false,
				"La cible marquée prend 25 % de dégâts en plus pendant 8 secondes.", c -> {
					LivingEntity t = VoleurSpells.target(c, 16);
					if (t == null) return Spell.Result.FAIL;
					Effects.apply(t, Fx.VULNERABLE, 160, 0.25, c.p);
					c.follow(t, FxItems.MARQUE, 1f, new Vec3(0, t.getBbHeight() + 0.7, 0), 160, () -> Effects.has(t, Fx.VULNERABLE), true, -8f, 0);
					c.sound(SoundEvents.EVOKER_PREPARE_ATTACK, 1f, 1.4f);
					return Spell.Result.CAST;
				});
		Spells.add(C, 80, "vol_a_la_tire", "Vol à la tire", 15, 14, 4, false,
				"Frappe et vole un bonus : +15 % de dégâts pendant 8 secondes, et quelques pièces.", c -> {
					LivingEntity t = VoleurSpells.target(c, 5);
					if (t == null) return Spell.Result.FAIL;
					VoleurSpells.behind(c, t);
					c.damage(t, 1f);
					Effects.apply(c.p, Fx.DAMAGE_BUFF_2, 160, 0.15, c.p);
					com.carlostm2.rpgmod.item.Economy.give(c.p, 5 + c.p.getRandom().nextInt(10 + c.data().level() * 3));
					c.flash(c.center(t).add(0, 0.6, 0), com.carlostm2.rpgmod.item.Economy.OR, 0.6f, true, 12);
					c.sound(SoundEvents.ALLAY_ITEM_GIVEN, 1f, 1.2f);
					return Spell.Result.CAST;
				});
		Spells.add(C, 90, "danse_des_lames", "Danse des lames", 30, 18, 4, false,
				"Enchaîne 5 coups très rapides sur une cible.", c -> {
					LivingEntity t = VoleurSpells.target(c, 6);
					if (t == null) return Spell.Result.FAIL;
					Tasks.repeat(3, 5, i -> {
						if (!t.isAlive()) return false;
						Vec3 side = VoleurSpells.rotateY(new Vec3(1.3, 0, 0), i * Math.PI * 2 / 5);
						c.moveTo(c.safeDestination(t.position(), side, 1.3));
						c.damage(t, 1f);
						c.burst(ParticleTypes.SWEEP_ATTACK, c.center(t), 2, 0.3, 0);
						c.sound(SoundEvents.PLAYER_ATTACK_CRIT, 0.8f, 1.2f + i * 0.1f);
						return true;
					});
					GuerrierSpells.spinBlade(c, com.carlostm2.rpgmod.item.RpgItems.item(com.carlostm2.rpgmod.item.WeaponKind.DAGUES), 1.5, 1f, 15);
					return Spell.Result.CAST;
				});
	}

	// ------------------------------------------------------------------ Moine

	private static void moine() {
		RpgClass C = RpgClass.MOINE;
		Spells.add(C, 60, "chant_de_vigueur", "Chant de vigueur", 20, 25, 0, true,
				"+20 % de vitesse pour lui et ses alliés proches pendant 10 secondes.", (Spell.Simple) c -> {
					for (ServerPlayer ally : c.allies(c.feet(), 8)) {
						ally.addEffect(new MobEffectInstance(MobEffects.SPEED, 200, 0, false, true, true));
						c.follow(ally, FxItems.AUREOLE, 0.6f, new Vec3(0, 2.2, 0), 60, () -> true, true, 5f, 0);
					}
					c.pulse(c.feet().add(0, 0.3, 0), FxItems.ONDE, 1f, 16f, 10, 14, true);
					c.sound(SoundEvents.BELL_BLOCK, 1f, 1.2f);
				});
		Spells.add(C, 70, "points_vitaux", "Points vitaux", 15, 14, 6, false,
				"Frappe un point vital : la cible est paralysée 2 secondes.", c -> {
					LivingEntity t = frontTarget(c, 4);
					if (t == null) return Spell.Result.FAIL;
					c.damage(t, 1f);
					c.stun(t, 40);
					c.burst(KI, c.center(t), 20, 0.3, 0.1);
					c.flash(c.center(t), FxItems.MARQUE, 0.6f, false, 20);
					c.sound(SoundEvents.PLAYER_ATTACK_STRONG, 1f, 1.5f);
					return Spell.Result.CAST;
				});
		Spells.add(C, 80, "contre", "Contre", 15, 15, 0, false,
				"Pendant 5 secondes, la prochaine attaque reçue est esquivée et une partie renvoyée.", (Spell.Simple) c -> {
					Effects.apply(c.p, Fx.DODGE_NEXT, 100);
					Effects.apply(c.p, Fx.REFLECT, 100, 0.5, c.p);
					c.follow(c.p, FxItems.AUREOLE, 1.3f, new Vec3(0, 1, 0), 100, () -> Effects.has(c.p, Fx.DODGE_NEXT), true, 10f, 0);
					c.sound(SoundEvents.AMETHYST_BLOCK_RESONATE, 1f, 1.3f);
				});
		Spells.add(C, 90, "coup_du_ki", "Coup du ki", 25, 12, 11, true,
				"Projette une onde d'énergie qui traverse tout sur 8 blocs.", (Spell.Simple) c -> {
					Vec3 dir = c.look();
					Constructs.Projectile p = new Constructs.Projectile(c, c.eye().subtract(0, 0.3, 0), dir.scale(1.1), 8, KI, (cc, self, e) -> {
						cc.damage(e, 1f);
						cc.push(e, self.pos.subtract(dir), 0.8, 0.3);
						return false;
					});
					p.radius = 1.2;
					p.withModel(c, FxItems.ONDE, 1.6f, false);
					if (p.model != null) p.model.glow().pointTo(dir, 0);
					Constructs.add(p);
					c.sound(SoundEvents.WARDEN_HEARTBEAT, 1f, 1.8f);
				});
	}

	// ------------------------------------------------------------------ Chasseur (70 = Flèche perçante, déjà là)

	private static void chasseur() {
		RpgClass C = RpgClass.CHASSEUR;
		Spells.add(C, 60, "fleche_marquante", "Flèche marquante", 15, 12, 5, false,
				"La cible brille à travers les murs et prend 15 % de dégâts en plus pendant 10 secondes.", (Spell.Simple) c -> {
					ChasseurSpells.arrow(c, c.look(), 2.6, 40, (cc, self, e) -> {
						cc.damage(e, 1f);
						e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0), cc.p);
						Effects.apply(e, Fx.VULNERABLE, 200, 0.15, cc.p);
						cc.follow(e, FxItems.MARQUE, 0.8f, new Vec3(0, e.getBbHeight() + 0.6, 0), 200, () -> Effects.has(e, Fx.VULNERABLE), true, 5f, 0);
						return true;
					});
					c.sound(SoundEvents.ARROW_SHOOT, 1f, 1.3f);
				});
		Spells.add(C, 80, "fleche_a_fragmentation", "Flèche à fragmentation", 25, 14, 9, false,
				"Explose en éclats à l'impact (zone de 3 blocs), sans casser de blocs.", (Spell.Simple) c -> {
					Constructs.Projectile p = ChasseurSpells.arrow(c, c.look(), 2.4, 32, (cc, self, e) -> {
						fragment(cc, self.pos);
						return true;
					});
					p.onBlock((cc, self, at) -> fragment(cc, at));
					c.sound(SoundEvents.CROSSBOW_SHOOT, 1f, 0.8f);
				});
		Spells.add(C, 90, "tir_de_precision", "Tir de précision", 30, 20, 26, false,
				"Un tir énorme qui transperce l'armure, avec un coup critique garanti.", (Spell.Simple) c -> {
					Constructs.Projectile p = ChasseurSpells.arrow(c, c.look(), 4, 60, (cc, self, e) -> {
						cc.damageRaw(e, cc.power(1.5f));
						cc.burst(ParticleTypes.CRIT, cc.center(e), 30, 0.4, 0.4);
						cc.pulse(cc.center(e), FxItems.ONDE, 0.3f, 3f, 3, 6, true);
						return false;
					});
					if (p.model != null) p.model.scale(2f, 0);
					c.line(GOLD, c.eye(), c.aimPoint(30), 0.5);
					c.sound(SoundEvents.TRIDENT_THROW, 1f, 0.6f);
				});
	}

	private static void fragment(Caster c, Vec3 at) {
		MecanicienSpells.explode(c, at, 3, 1f);
		for (int i = 0; i < 6; i++) {
			double a = Math.PI * 2 * i / 6;
			c.line(ParticleTypes.CRIT, at, at.add(Math.cos(a) * 3, 0.5, Math.sin(a) * 3), 0.4);
		}
	}

	// ------------------------------------------------------------------ Mage

	private static void mage() {
		RpgClass C = RpgClass.MAGE;
		Spells.add(C, 60, "sceau_de_pesanteur", "Sceau de pesanteur", 20, 16, 2, true,
				"Un sceau au sol ralentit fortement les ennemis pendant 5 secondes.", (Spell.Simple) c -> {
					Vec3 at = ChasseurSpells.groundInFront(c, 10);
					Constructs.add(new Constructs.Placed(c, "sceau", at, 100, (cc, self) -> {
						for (LivingEntity e : cc.enemiesAround(at.add(0, 0.5, 0), 4)) {
							cc.slow(e, 10, 2);
							if (self.age % 20 == 0) cc.damage(e, 1f);
						}
						if (self.age % 5 == 0) cc.ring(ARCANE, at.add(0, 0.15, 0), 4, 24);
					}));
					Visual v = c.model(at.add(0, 0.1, 0), FxItems.SCEAU, 1f, false);
					if (v != null) {
						v.glow();
						Tasks.later(1, () -> v.scale(8f, 6));
						Constructs.Construct seal = Constructs.lastAdded();
						seal.attach(v);
						Tasks.repeat(5, 20, i -> {
							v.rotate(new org.joml.Vector3f(0, 1, 0), i * 18f, 5);
							return true;
						});
					}
					c.sound(SoundEvents.EVOKER_CAST_SPELL, 1f, 0.7f);
				});
		Spells.add(C, 70, "mur_arcanique", "Mur arcanique", 25, 20, 0, true,
				"Une barrière de 5 blocs de large bloque ennemis et projectiles pendant 5 secondes.", (Spell.Simple) c -> {
					Vec3 dir = c.flatLook();
					Vec3 side = new Vec3(-dir.z, 0, dir.x);
					Vec3 center = ChasseurSpells.groundInFront(c, 4);
					Constructs.add(new Constructs.Placed(c, "mur_arcanique", center, 100, (cc, self) -> {
						AABB box = new AABB(center.add(side.scale(2.6)).add(dir.scale(0.6)), center.subtract(side.scale(2.6)).subtract(dir.scale(0.6)).add(0, 3.2, 0));
						for (LivingEntity e : cc.enemiesAround(center.add(0, 1, 0), 4)) {
							if (e.getBoundingBox().intersects(box.inflate(0.6))) cc.push(e, cc.feet(), 0.8, 0.1);
						}
						for (net.minecraft.world.entity.projectile.Projectile pr : cc.level.getEntitiesOfClass(
								net.minecraft.world.entity.projectile.Projectile.class, box.inflate(0.5))) {
							if (pr.getOwner() != cc.p) {
								cc.burst(ParticleTypes.ENCHANT, pr.position(), 6, 0.1, 0.1);
								pr.discard();
							}
						}
					}));
					// 5 panneaux de 1 x 3 blocs, face au lanceur.
					org.joml.Quaternionf facing = new org.joml.Quaternionf().rotationY((float) Math.atan2(dir.x, dir.z));
					for (int i = -2; i <= 2; i++) {
						Visual v = c.model(center.add(side.scale(i)).add(0, 1.5, 0), FxItems.MUR_HAUT, 1f, false);
						if (v != null) {
							v.glow().rotation(facing, 0);
							v.scale(0.1f, 0);
							Tasks.later(1 + Math.abs(i), () -> v.scale(1f, 4));
							Constructs.lastAdded().attach(v);
						}
					}
					c.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 0.6f);
				});
		Spells.add(C, 80, "surcharge", "Surcharge", 10, 45, 0, true,
				"Ses 3 prochains sorts font 40 % de dégâts en plus, mais coûtent 2 fois plus de mana et 3 % de ses PV max chacun.", (Spell.Simple) c -> {
					Effects.apply(c.p, Fx.OVERCHARGE, 600, 3, c.p);
					c.follow(c.p, FxItems.ORBE_ARCANIQUE, 0.5f, new Vec3(0, 2.3, 0), 600, () -> Effects.has(c.p, Fx.OVERCHARGE), true, 12f, 0);
					c.burst(ParticleTypes.ELECTRIC_SPARK, c.feet().add(0, 1, 0), 30, 0.5, 0.2);
					c.sound(SoundEvents.BEACON_POWER_SELECT, 1f, 0.6f);
				});
		Spells.add(C, 90, "meteore", "Météore", 40, 25, 22, true,
				"Un météore s'écrase sur la zone visée après un court délai (4 blocs).", (Spell.Simple) c -> {
					Vec3 at = ChasseurSpells.groundInFront(c, 22);
					Visual mark = c.groundModel(at.add(0, 0.05, 0), FxItems.SCEAU, 6f);
					if (mark != null) mark.glow();
					fallFromSky(c, at, FxItems.METEORE, 3.5f, 18, 24, () -> {
						if (mark != null) mark.remove();
						for (LivingEntity e : c.enemiesAround(at.add(0, 0.5, 0), 4)) {
							c.damage(e, 1f);
							c.push(e, at, 0.9, 0.5);
							e.igniteForSeconds(4f);
						}
						c.burst(ParticleTypes.EXPLOSION, at.add(0, 0.5, 0), 6, 1.5, 0);
						c.burst(ParticleTypes.FLAME, at.add(0, 0.5, 0), 60, 2, 0.15);
						c.pulse(at.add(0, 0.3, 0), FxItems.ONDE, 1f, 9f, 5, 10, true);
						c.soundAt(at, SoundEvents.GENERIC_EXPLODE, 1.5f, 0.6f);
					});
					c.sound(SoundEvents.EVOKER_PREPARE_ATTACK, 1f, 0.6f);
				});
	}

	// ------------------------------------------------------------------ Lancier

	private static void lancier() {
		RpgClass C = RpgClass.LANCIER;
		Spells.add(C, 60, "harpon", "Harpon", 15, 12, 4, false,
				"Accroche une cible jusqu'à 14 blocs et la tire vers lui.", c -> {
					LivingEntity t = c.lookTarget(14);
					if (t == null) return Spell.Result.FAIL;
					c.damage(t, 1f);
					Vec3 toMe = c.feet().subtract(t.position());
					c.push(t, t.position().subtract(toMe.normalize()), Math.min(2.2, 0.4 + toMe.length() * 0.14), 0.35);
					c.line(ParticleTypes.CRIT, c.eye(), c.center(t), 0.3);
					Visual v = c.model(c.center(t), FxItems.JAVELOT, 1f, false);
					if (v != null) {
						v.glow().pointTo(toMe.reverse(), 0);
						Tasks.later(1, () -> v.moveTo(c.eye()));
						Tasks.later(8, v::remove);
					}
					c.sound(SoundEvents.CHAIN_PLACE, 1f, 0.7f);
					return Spell.Result.CAST;
				});
		Spells.add(C, 70, "fauchage", "Fauchage", 15, 10, 6, false,
				"Frappe les jambes des ennemis devant lui et les ralentit de 60 % pendant 4 secondes.", (Spell.Simple) c -> {
					for (LivingEntity e : c.enemiesInFront(5, 0.3)) {
						c.damage(e, 1f);
						c.slow(e, 80, 2);
					}
					c.ring(ParticleTypes.SWEEP_ATTACK, c.feet().add(0, 0.4, 0), 3, 8);
					GuerrierSpells.spinBlade(c, com.carlostm2.rpgmod.item.RpgItems.item(com.carlostm2.rpgmod.item.WeaponKind.LANCE), 2.6, 1.6f, 6);
					c.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.7f);
				});
		Spells.add(C, 80, "pluie_de_javelots", "Pluie de javelots", 30, 18, 8, false,
				"5 javelots dorés s'abattent sur la zone visée.", (Spell.Simple) c -> {
					Vec3 center = ChasseurSpells.groundInFront(c, 14);
					for (int i = 0; i < 5; i++) {
						double a = Math.PI * 2 * i / 5;
						Vec3 at = ChasseurSpells.groundAt(c, center.add(Math.cos(a) * 2, 0, Math.sin(a) * 2));
						if (i == 4) at = center;
						Vec3 ground = at;
						Tasks.later(i * 4, () -> fallFromSky(c, ground, FxItems.JAVELOT, 1.8f, 12, 8, () -> {
							for (LivingEntity e : c.enemiesAround(ground.add(0, 0.5, 0), 2.2)) c.damage(e, 1f);
							c.burst(ParticleTypes.CRIT, ground.add(0, 0.3, 0), 15, 0.5, 0.2);
							c.soundAt(ground, SoundEvents.TRIDENT_HIT_GROUND, 1f, 0.9f);
						}));
					}
					c.sound(SoundEvents.TRIDENT_THROW, 1f, 0.8f);
				});
		Spells.add(C, 90, "transpercer", "Transpercer", 35, 20, 24, false,
				"Un coup énorme sur 10 blocs en ligne, qui traverse tout.", (Spell.Simple) c -> {
					Vec3 dir = c.look();
					Vec3 from = c.eye().subtract(0, 0.3, 0);
					Set<UUID> hit = new HashSet<>();
					for (LivingEntity e : c.enemiesInLine(from, dir, 10, 1.3)) {
						if (hit.add(e.getUUID())) c.damage(e, 1f);
					}
					Visual v = c.model(from.add(dir.scale(1)), FxItems.JAVELOT, 1f, false);
					if (v != null) {
						v.glow().pointTo(dir, 0);
						Tasks.later(1, () -> {
							v.scale(5f, 3);
							v.moveTo(from.add(dir.scale(5)));
						});
						Tasks.later(14, v::remove);
					}
					c.line(GOLD, from, from.add(dir.scale(10)), 0.25);
					c.sound(SoundEvents.TRIDENT_THROW, 1f, 0.5f);
				});
	}

	// ------------------------------------------------------------------ Faucheur

	private static void faucheur() {
		RpgClass C = RpgClass.FAUCHEUR;
		Spells.add(C, 60, "terreur", "Terreur", 20, 20, 0, true,
				"Les ennemis proches fuient de peur pendant 2 secondes.", (Spell.Simple) c -> {
					for (LivingEntity e : c.enemiesAround(c.feet(), 7)) {
						c.push(e, c.feet(), 1.4, 0.3);
						e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 1), c.p);
						if (e instanceof net.minecraft.world.entity.Mob m) {
							Vec3 away = e.position().add(e.position().subtract(c.feet()).normalize().scale(8));
							m.setTarget(null);
							m.getNavigation().moveTo(away.x, away.y, away.z, 1.4);
						}
						c.follow(e, Items.SKELETON_SKULL, 0.5f, new Vec3(0, e.getBbHeight() + 0.5, 0), 40, () -> true, false, 10f, 0);
					}
					c.pulse(c.feet().add(0, 1, 0), FxItems.ONDE, 1f, 14f, 6, 10, true);
					c.sound(SoundEvents.WITHER_AMBIENT, 1f, 1.2f);
				});
		Spells.add(C, 70, "couperet", "Couperet", 20, 12, 9, false,
				"Double les dégâts sur une cible sous 30 % de PV. Accroupi : consomme ses âmes, +5 % de dégâts par âme.", c -> {
					LivingEntity t = frontTarget(c, 4);
					if (t == null) return Spell.Result.FAIL;
					int souls = c.consumeSoulsIfCrouching();
					float mult = (t.getHealth() < t.getMaxHealth() * 0.3f ? 2f : 1f) * (1f + 0.05f * souls);
					c.damage(t, mult);
					Visual v = c.model(c.center(t).add(0, 2.5, 0), com.carlostm2.rpgmod.item.RpgItems.item(com.carlostm2.rpgmod.item.WeaponKind.FAUX), 2f, true);
					if (v != null) {
						v.glow().pointTo(new Vec3(0, -1, 0.3), 0);
						Tasks.later(1, () -> v.moveTo(c.center(t)));
						Tasks.later(8, v::remove);
					}
					c.burst(SOUL, c.center(t), 20 + souls * 4, 0.4, 0.1);
					c.sound(SoundEvents.PLAYER_ATTACK_STRONG, 1f, 0.5f);
					return Spell.Result.CAST;
				});
		Spells.add(C, 80, "linceul", "Linceul", 20, 22, 0, true,
				"Devient spectral 2 secondes : les attaques le traversent.", (Spell.Simple) c -> {
					Effects.apply(c.p, Fx.INVULNERABLE, 40);
					c.p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 40, 0, false, false, true));
					com.carlostm2.rpgmod.spell.Stealth.hide(c.p, 40);
					Tasks.repeat(2, 20, i -> {
						c.burst(ParticleTypes.SOUL, c.feet().add(0, 1, 0), 3, 0.3, 0.02);
						return true;
					});
					c.sound(SoundEvents.SOUL_ESCAPE, 1f, 0.7f);
				});
		Spells.add(C, 90, "moisson", "Moisson", 30, 16, 12, false,
				"Grand coup circulaire à 6 blocs. Accroupi : consomme ses âmes, +10 % de dégâts par âme.", (Spell.Simple) c -> {
					int souls = c.consumeSoulsIfCrouching();
					for (LivingEntity e : c.enemiesAround(c.feet().add(0, 1, 0), 6)) {
						c.damage(e, 1f + 0.1f * souls);
						c.push(e, c.feet(), 0.6, 0.2);
					}
					GuerrierSpells.spinBlade(c, com.carlostm2.rpgmod.item.RpgItems.item(com.carlostm2.rpgmod.item.WeaponKind.FAUX), 4.5, 3.5f, 10);
					c.ring(SOUL, c.feet().add(0, 1, 0), 5.5, 60);
					c.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.4f);
				});
	}

	// ------------------------------------------------------------------ Invocateur

	private static void invocateur() {
		RpgClass C = RpgClass.INVOCATEUR;
		Spells.add(C, 60, "essaim", "Essaim", 25, 14, 4, true,
				"5 mini-esprits foncent sur la cible et explosent.", c -> {
					LivingEntity t = frontTarget(c, 18);
					if (t == null) return Spell.Result.FAIL;
					for (int i = 0; i < 5; i++) {
						int k = i;
						Tasks.later(i * 3, () -> {
							Vec3 from = c.eye().add(VoleurSpells.rotateY(new Vec3(1, 0.3, 0), k * Math.PI * 2 / 5));
							Constructs.Projectile p = new Constructs.Projectile(c, from, c.center(t).subtract(from).normalize().scale(0.9), 24, SPIRIT,
									(cc, self, e) -> {
										cc.damage(e, 1f);
										cc.burst(ParticleTypes.SOUL, self.pos, 8, 0.2, 0.05);
										return true;
									});
							p.homing = t;
							p.withModel(c, FxItems.ESPRIT, 0.3f, false);
							if (p.model != null) p.model.glow();
							Constructs.add(p);
						});
					}
					c.sound(SoundEvents.ALLAY_AMBIENT_WITH_ITEM, 1f, 1.6f);
					return Spell.Result.CAST;
				});
		Spells.add(C, 70, "sacrifice", "Sacrifice", 15, 10, 14, true,
				"Fait exploser l'un de ses esprits : dégâts de zone (3 blocs).", c -> {
					List<Constructs.Construct> spirits = Constructs.owned(c.p.getUUID(), "spirit");
					if (spirits.isEmpty()) {
						c.message("Aucun esprit à sacrifier.");
						return Spell.Result.FAIL;
					}
					Constructs.Construct s = spirits.get(0);
					Vec3 at = s.pos;
					s.kill();
					for (LivingEntity e : c.enemiesAround(at, 3)) c.damage(e, 1f);
					c.pulse(at, FxItems.BULLE, 0.3f, 4f, 4, 7, true);
					c.burst(ParticleTypes.SOUL, at, 30, 0.8, 0.1);
					c.soundAt(at, SoundEvents.GENERIC_EXPLODE, 0.8f, 1.5f);
					return Spell.Result.CAST;
				});
		Spells.add(C, 80, "esprit_colosse", "Esprit colosse", 35, 40, 3, true,
				"Un gros esprit le protège 15 secondes : -30 % de dégâts reçus et il frappe autour de lui. Compte pour 1 esprit.", (Spell.Simple) c -> {
					Constructs.limit(c, "spirit", 2);
					Constructs.add(new Constructs.Placed(c, "spirit", c.feet(), 300, (cc, self) -> {
						self.pos = cc.feet().add(cc.flatLook().scale(-1.2)).add(0, 1.6 + Math.sin(self.age * 0.1) * 0.15, 0);
						Effects.apply(cc.p, Fx.DAMAGE_REDUCTION, 10, 0.3, cc.p);
						if (self.age % 20 == 0) {
							for (LivingEntity e : cc.enemiesAround(cc.feet(), 3.5)) cc.summonDamage(e, 1f);
							cc.ring(SPIRIT, cc.feet().add(0, 0.3, 0), 3.5, 24);
						}
					}));
					Visual v = c.model(c.eye(), FxItems.ESPRIT, 1.6f, false);
					if (v != null) {
						v.glow();
						v.follow = true;
						Constructs.lastAdded().attach(v);
					}
					c.sound(SoundEvents.EVOKER_PREPARE_WOLOLO, 1f, 0.7f);
				});
		Spells.add(C, 90, "tornade_d_esprits", "Tornade d'esprits", 35, 20, 4, true,
				"Une tornade d'esprits tourne autour de lui 6 secondes et frappe tout ce qui approche.", (Spell.Simple) c -> {
					List<Visual> orbs = new ArrayList<>();
					for (int i = 0; i < 6; i++) {
						Visual v = c.model(c.feet(), FxItems.ESPRIT, 0.45f, false);
						if (v != null) orbs.add(v.glow());
					}
					Constructs.add(new Constructs.Placed(c, "tornade", c.feet(), 120, (cc, self) -> {
						for (int i = 0; i < orbs.size(); i++) {
							double a = self.age * 0.35 + i * Math.PI * 2 / orbs.size();
							double r = 2.2 + 0.4 * Math.sin(self.age * 0.2 + i);
							orbs.get(i).moveTo(cc.feet().add(Math.cos(a) * r, 0.4 + (i % 3) * 0.7, Math.sin(a) * r));
						}
						if (self.age % 5 == 0) {
							for (LivingEntity e : cc.enemiesAround(cc.feet().add(0, 1, 0), 3.2)) cc.damage(e, 1f);
						}
						cc.burst(SPIRIT, cc.feet().add(0, 1, 0), 3, 1.5, 0.05);
					}).onExpire((cc, self) -> orbs.forEach(Visual::remove)));
					c.sound(SoundEvents.PHANTOM_FLAP, 1f, 0.6f);
				});
	}

	// ------------------------------------------------------------------ Mécanicien

	private static void mecanicien() {
		RpgClass C = RpgClass.MECANICIEN;
		Spells.add(C, 60, "turbo", "Turbo", 20, 25, 0, false,
				"Ses tourelles et son drone tirent 50 % plus vite pendant 8 secondes.", (Spell.Simple) c -> {
					Effects.apply(c.p, Fx.TURBO, 160);
					for (Constructs.Construct t : Constructs.owned(c.p.getUUID(), "turret")) {
						c.burst(ParticleTypes.ELECTRIC_SPARK, t.pos.add(0, 1, 0), 15, 0.3, 0.1);
						c.pulse(t.pos.add(0, 0.5, 0), FxItems.ONDE, 0.3f, 2.5f, 4, 6, true);
					}
					c.sound(SoundEvents.PISTON_EXTEND, 1f, 1.5f);
				});
		Spells.add(C, 70, "filet", "Filet", 15, 14, 2, false,
				"Lance un filet qui immobilise la cible 2 secondes.", (Spell.Simple) c -> {
					Constructs.Projectile p = new Constructs.Projectile(c, c.eye().subtract(0, 0.2, 0), c.look().scale(1.4), 20, ParticleTypes.CRIT,
							(cc, self, e) -> {
								cc.damage(e, 1f);
								Effects.apply(e, Fx.CHAINED, 40, 1, cc.p);
								cc.follow(e, FxItems.FILET, Math.max(1.2f, e.getBbWidth() * 1.6f), new Vec3(0, e.getBbHeight() * 0.5, 0), 40,
										() -> Effects.has(e, Fx.CHAINED), false, 0, 0);
								return true;
							});
					p.withModel(c, FxItems.FILET, 0.6f, false);
					p.spin = true;
					Constructs.add(p);
					c.sound(SoundEvents.SNOWBALL_THROW, 1f, 0.6f);
				});
		Spells.add(C, 80, "drone", "Drone", 30, 30, 2, false,
				"Un petit drone le suit et tire pendant 20 secondes. Compte comme une tourelle.", (Spell.Simple) c -> {
					Constructs.limit(c, "turret", 2);
					Constructs.add(new Constructs.Placed(c, "turret", c.eye(), 400, (cc, self) -> {
						self.pos = cc.feet().add(cc.flatLook().scale(-0.6)).add(new Vec3(-cc.flatLook().z, 0, cc.flatLook().x).scale(0.9)).add(0, 2.4, 0);
						int rate = Effects.has(cc.p, Fx.TURBO) ? 10 : 15;
						if (++self.timer < rate) return;
						LivingEntity target = null;
						double best = 144;
						for (LivingEntity e : cc.enemiesAround(self.pos, 12)) {
							double d = e.distanceToSqr(self.pos);
							if (d < best) {
								best = d;
								target = e;
							}
						}
						if (target == null) return;
						self.timer = 0;
						Constructs.Projectile shot = new Constructs.Projectile(cc, self.pos, cc.center(target).subtract(self.pos).normalize().scale(2), 14,
								ParticleTypes.SMOKE, (c2, pr, e) -> {
							c2.summonDamage(e, 1f);
							return true;
						});
						shot.homing = target;
						shot.withModel(cc, FxItems.BALLE, 0.5f, false);
						Constructs.add(shot);
						cc.soundAt(self.pos, SoundEvents.DISPENSER_LAUNCH, 0.3f, 1.9f);
					}).onExpire((cc, self) -> cc.burst(ParticleTypes.SMOKE, self.pos, 10, 0.2, 0.02)));
					Visual v = c.model(c.eye(), FxItems.DRONE, 0.7f, false);
					if (v != null) {
						v.follow = true;
						Constructs.lastAdded().attach(v);
					}
					c.sound(SoundEvents.IRON_GOLEM_REPAIR, 1f, 1.6f);
				});
		Spells.add(C, 90, "obus", "Obus", 35, 18, 20, false,
				"Un tir de canon lourd qui explose en zone (4 blocs).", (Spell.Simple) c -> {
					Constructs.Projectile p = new Constructs.Projectile(c, c.eye().subtract(0, 0.2, 0), c.look().scale(1.6), 40, ParticleTypes.LARGE_SMOKE,
							(cc, self, e) -> {
								shell(cc, self.pos);
								return true;
							});
					p.gravity = 0.03;
					p.onBlock((cc, self, at) -> shell(cc, at));
					p.withModel(c, FxItems.GRENADE, 1.1f, false);
					p.spin = true;
					Constructs.add(p);
					c.burst(ParticleTypes.EXPLOSION, c.eye().add(c.look().scale(1.5)), 1, 0, 0);
					c.sound(SoundEvents.GENERIC_EXPLODE, 0.6f, 1.6f);
				});
	}

	private static void shell(Caster c, Vec3 at) {
		MecanicienSpells.explode(c, at, 4, 1f);
		c.pulse(at, FxItems.ONDE, 1f, 9f, 4, 8, true);
		c.burst(ParticleTypes.FLAME, at, 30, 1.5, 0.1);
	}
}
