package com.carlostm2.rpgmod.spell.kit;

import com.carlostm2.rpgmod.rpg.RpgClass;
import com.carlostm2.rpgmod.spell.Constructs;
import com.carlostm2.rpgmod.spell.Effects;
import com.carlostm2.rpgmod.spell.Fx;
import com.carlostm2.rpgmod.spell.Spell;
import com.carlostm2.rpgmod.spell.Spells;
import com.carlostm2.rpgmod.spell.Tasks;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public final class FaucheurSpells {
	private static final RpgClass C = RpgClass.FAUCHEUR;
	private static final DustParticleOptions SOUL = new DustParticleOptions(0x8E44AD, 1.4f);

	private FaucheurSpells() {
	}

	public static void register() {
		Spells.add(C, 1, "fauche", "Fauche", 10, 4, 6, false,
				"Grand coup en arc de cercle à 4 blocs.", (Spell.Simple) c -> {
					for (LivingEntity e : c.enemiesInFront(4, 0.0)) c.damage(e, 1f);
					Vec3 o = c.feet().add(0, 1, 0);
					Vec3 f = c.flatLook();
					for (int k = -6; k <= 6; k++) {
						Vec3 d = VoleurSpells.rotateY(f, Math.toRadians(15 * k));
						c.burst(SOUL, o.add(d.scale(3.5)), 1, 0, 0);
					}
					c.burst(ParticleTypes.SWEEP_ATTACK, o.add(f.scale(2)), 3, 0.8, 0);
					GuerrierSpells.spinBlade(c, com.carlostm2.rpgmod.item.RpgItems.item(com.carlostm2.rpgmod.item.WeaponKind.FAUX), 2.2, 2f, 5);
					c.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.6f);
				});

		Spells.add(C, 10, "offrande_d_ames", "Offrande d'âmes", 10, 10, 0, false,
				"Consomme ses âmes pour se soigner de 2 % de ses PV par âme.", c -> {
					int souls = c.resource();
					if (souls <= 0) {
						c.message("Aucune âme à offrir.");
						return Spell.Result.FAIL;
					}
					c.setResource(0);
					c.heal(c.p, c.p.getMaxHealth() * 0.02f * souls);
					c.burst(ParticleTypes.SOUL, c.feet().add(0, 1, 0), souls * 4, 0.5, 0.05);
					c.sound(SoundEvents.SOUL_ESCAPE, 1f, 1f);
					return Spell.Result.CAST;
				});

		Spells.add(C, 20, "pas_spectral", "Pas spectral", 10, 8, 0, false,
				"Dash de 6 blocs à travers les ennemis, intouchable pendant le dash.", (Spell.Simple) c -> {
					Effects.apply(c.p, Fx.INVULNERABLE, 8);
					Vec3 dest = c.safeDestination(c.feet(), c.flatLook(), 6);
					c.line(ParticleTypes.SOUL, c.feet().add(0, 1, 0), dest.add(0, 1, 0), 0.4);
					c.moveTo(dest);
					c.sound(SoundEvents.PHANTOM_FLAP, 1f, 0.6f);
				});

		Spells.add(C, 30, "malediction", "Malédiction", 15, 12, 2, false,
				"La cible subit des dégâts sur la durée et reçoit 20 % de soins en moins pendant 8 secondes.", c -> {
					LivingEntity t = c.lookTarget(15);
					if (t == null) return Spell.Result.FAIL;
					Effects.apply(t, Fx.HEAL_REDUCTION, 160, 1, c.p);
					c.follow(t, net.minecraft.world.item.Items.WITHER_SKELETON_SKULL, 0.7f, new Vec3(0, t.getBbHeight() + 0.6, 0), 160,
							() -> Effects.has(t, Fx.HEAL_REDUCTION), false, 4f, 0);
					Tasks.repeat(20, 8, i -> {
						if (!t.isAlive()) return false;
						c.damage(t, 1f);
						c.burst(SOUL, c.center(t), 6, 0.3, 0.02);
						return true;
					});
					c.line(SOUL, c.eye().subtract(0, 0.3, 0), c.center(t), 0.4);
					c.sound(SoundEvents.WITHER_AMBIENT, 0.4f, 1.6f);
					return Spell.Result.CAST;
				});

		Spells.add(C, 40, "drain_de_vie", "Drain de vie", 15, 12, 2, false,
				"Vole les PV de la cible pendant 3 secondes.", c -> {
					LivingEntity t = c.lookTarget(12);
					if (t == null) return Spell.Result.FAIL;
					Tasks.repeat(10, 6, i -> {
						if (!t.isAlive() || !c.p.isAlive() || t.distanceTo(c.p) > 16) return false;
						float before = t.getHealth();
						c.damage(t, 1f);
						float stolen = Math.max(0, before - t.getHealth());
						c.heal(c.p, stolen);
						c.line(new DustParticleOptions(0xC0392B, 1f), c.center(t), c.eye().subtract(0, 0.4, 0), 0.4);
						return true;
					});
					c.sound(SoundEvents.WARDEN_HEARTBEAT, 1f, 1.2f);
					return Spell.Result.CAST;
				});

		Spells.add(C, 50, "faux_tournoyante", "Faux tournoyante", 15, 10, 7, false,
				"Lance sa faux, qui revient comme un boomerang. Accroupi avec 10 âmes : 2 allers-retours.", (Spell.Simple) c -> {
					boolean full = c.p.isShiftKeyDown() && c.resource() >= 10;
					if (full) c.setResource(0);
					Constructs.Projectile p = new Constructs.Projectile(c, c.eye().subtract(0, 0.3, 0), c.look().scale(1.2), 10,
							SOUL, (cc, self, e) -> {
						cc.damage(e, 1f);
						return false;
					});
					p.returning = true;
					p.radius = 1.2;
					p.particleCount = 4;
					p.trips = full ? 2 : 1;
					p.particleCount = 2;
					p.withModel(c, com.carlostm2.rpgmod.item.RpgItems.item(com.carlostm2.rpgmod.item.WeaponKind.FAUX), 1.8f, true);
					p.spin = true;
					Constructs.add(p);
					c.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.5f);
				});

		Spells.ultimate(C, "faux_du_trepas", "Faux du trépas", 60, 90, 14, false,
				"Une faux spectrale géante fauche tout autour de lui en 3 cercles. Accroupi : consomme ses âmes, +5 % de dégâts par âme.",
				(Spell.Simple) c -> {
					int souls = c.consumeSoulsIfCrouching();
					float mult = 1f + 0.05f * souls;
					Vec3 center = c.feet();
					// Faux spectrale géante au-dessus de lui.
					com.carlostm2.rpgmod.spell.Visual giant = c.model(center.add(0, 2.5, 0), com.carlostm2.rpgmod.item.RpgItems.item(com.carlostm2.rpgmod.item.WeaponKind.FAUX), 5f, true);
					if (giant != null) {
						giant.glow();
						Tasks.repeat(1, 32, i -> {
							giant.rotate(new org.joml.Vector3f(0, 1, 0), i * 35f, 1);
							if (i == 31) giant.remove();
							return true;
						});
					}
					Tasks.repeat(10, 3, i -> {
						double r = 4 + i * 2;
						for (LivingEntity e : c.enemiesAround(center.add(0, 1, 0), r)) c.damage(e, mult);
						c.ring(SOUL, center.add(0, 1, 0), r, (int) (r * 8));
						c.ring(ParticleTypes.SOUL, center.add(0, 1.2, 0), r, (int) (r * 3));
						c.soundAt(center, SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.4f + 0.1f * i);
						return true;
					});
				});
	}
}
