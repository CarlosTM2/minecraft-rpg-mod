package com.carlostm2.rpgmod.spell.kit;

import com.carlostm2.rpgmod.rpg.RpgClass;
import com.carlostm2.rpgmod.spell.Caster;
import com.carlostm2.rpgmod.spell.Constructs;
import com.carlostm2.rpgmod.spell.Spell;
import com.carlostm2.rpgmod.spell.Spells;
import com.carlostm2.rpgmod.spell.Tasks;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class LancierSpells {
	private static final RpgClass C = RpgClass.LANCIER;
	private static final DustParticleOptions STEEL = new DustParticleOptions(0xD5DBDB, 1f);
	private static final DustParticleOptions SPECTRAL = new DustParticleOptions(0xF1C40F, 1.4f);

	private LancierSpells() {
	}

	/** Dash qui touche les ennemis sur son passage. */
	static void dashThrough(Caster c, Vec3 dir, double dist, float mult, int stun) {
		Vec3 start = c.feet();
		Vec3 dest = c.safeDestination(start, dir, dist);
		Set<UUID> hit = new HashSet<>();
		for (LivingEntity e : c.enemiesInLine(start.add(0, 1, 0), dir, start.distanceTo(dest) + 0.5, 1.2)) {
			if (!hit.add(e.getUUID())) continue;
			if (mult > 0) c.damage(e, mult);
			if (stun > 0) c.stun(e, stun);
		}
		c.line(ParticleTypes.CLOUD, start.add(0, 0.5, 0), dest.add(0, 0.5, 0), 0.4);
		c.moveTo(dest);
	}

	public static void register() {
		Spells.add(C, 1, "estoc", "Estoc", 10, 4, 6, false,
				"Coup droit très long (4 blocs) qui traverse les ennemis en ligne.", c -> {
					Vec3 from = c.eye().subtract(0, 0.4, 0);
					var list = c.enemiesInLine(from, c.look(), 5, 0.8);
					c.line(STEEL, from, from.add(c.look().scale(5)), 0.25);
					c.sound(SoundEvents.TRIDENT_THROW, 0.8f, 1.4f);
					if (list.isEmpty()) return Spell.Result.CAST;
					for (LivingEntity e : list) c.damage(e, 1f);
					return Spell.Result.CAST;
				});

		Spells.add(C, 10, "plongeon", "Plongeon", 15, 10, 8, false,
				"Saute haut et retombe lance en avant sur la cible.", (Spell.Simple) c -> {
					LivingEntity t = c.lookTarget(12);
					Vec3 to = t != null ? t.position() : c.aimPoint(10);
					Vec3 d = to.subtract(c.feet());
					Vec3 flat = new Vec3(d.x, 0, d.z);
					double dist = Math.min(12, flat.length());
					flat = flat.lengthSqr() < 1e-4 ? c.flatLook() : flat.normalize();
					c.launch(new Vec3(flat.x * (0.15 + dist * 0.09), 1.0, flat.z * (0.15 + dist * 0.09)));
					boolean[] airborne = {false};
					Tasks.repeat(1, 80, i -> {
						if (!c.p.onGround()) airborne[0] = true;
						if (airborne[0] && i > 3 && c.p.onGround() || i == 79) {
							Vec3 land = c.feet();
							for (LivingEntity e : c.enemiesAround(land.add(0, 0.5, 0), 2.5)) c.damage(e, 1f);
							c.burst(ParticleTypes.EXPLOSION, land.add(0, 0.3, 0), 2, 0.5, 0);
							c.soundAt(land, SoundEvents.TRIDENT_HIT_GROUND, 1f, 0.8f);
							return false;
						}
						// Plonge vers le sol une fois au sommet.
						if (i > 6 && c.p.getDeltaMovement().y < 0.1 && c.p.getDeltaMovement().y > -0.8) {
							Vec3 v = c.p.getDeltaMovement();
							Caster.setVelocity(c.p, new Vec3(v.x, -1.2, v.z));
						}
						return c.p.isAlive();
					});
					c.sound(SoundEvents.TRIDENT_RIPTIDE_1, 1f, 1f);
				});

		Spells.add(C, 20, "ligne_de_piques", "Ligne de piques", 15, 10, 6, false,
				"Le sol tremble en ligne droite devant lui sur 6 blocs et blesse tous les ennemis sur le trajet.",
				(Spell.Simple) c -> {
					Vec3 dir = c.flatLook();
					Vec3 base = c.feet();
					Set<UUID> hit = new HashSet<>();
					Tasks.repeat(2, 6, i -> {
						Vec3 at = base.add(dir.scale(i + 1));
						c.burst(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.add(0, 0.1, 0), 3, 0.3, 0.02);
						c.line(STEEL, at, at.add(0, 1.2, 0), 0.3);
						com.carlostm2.rpgmod.spell.Visual pike = c.flash(at.add(0, 0.6, 0), com.carlostm2.rpgmod.item.RpgItems.item(com.carlostm2.rpgmod.item.WeaponKind.LANCE), 1.2f, true, 8);
						if (pike != null) pike.pointTo(new Vec3(0, 1, 0), 0);
						for (LivingEntity e : c.enemiesAround(at.add(0, 0.5, 0), 1.2)) {
							if (hit.add(e.getUUID())) {
								c.damage(e, 1f);
								e.setDeltaMovement(e.getDeltaMovement().add(0, 0.4, 0));
								e.needsSync = true;
							}
						}
						return true;
					});
					c.sound(SoundEvents.GENERIC_EXPLODE, 0.4f, 1.6f);
				});

		Spells.add(C, 30, "javelot", "Javelot", 10, 6, 7, false,
				"Lance un javelot qui revient dans sa main.", (Spell.Simple) c -> {
					Constructs.Projectile p = new Constructs.Projectile(c, c.eye().subtract(0, 0.2, 0), c.look().scale(1.8), 20,
							STEEL, (cc, self, e) -> {
						cc.damage(e, 1f);
						return true;
					});
					p.returning = true;
					p.particleCount = 1;
					p.withModel(c, com.carlostm2.rpgmod.item.RpgItems.item(com.carlostm2.rpgmod.item.WeaponKind.LANCE), 1.3f, true);
					Constructs.add(p);
					c.sound(SoundEvents.TRIDENT_THROW, 1f, 1f);
				});

		Spells.add(C, 40, "ruee_vers_la_lance", "Ruée vers la lance", 20, 14, 6, false,
				"Lance son arme jusqu'à 8 blocs, puis fonce la récupérer en étourdissant 1 seconde les ennemis sur son passage.",
				(Spell.Simple) c -> {
					Vec3 dir = c.look();
					Vec3 from = c.eye();
					Vec3 end = c.aimPoint(8);
					c.line(STEEL, from.subtract(0, 0.2, 0), end, 0.3);
					com.carlostm2.rpgmod.spell.Visual thrown = c.flash(end, com.carlostm2.rpgmod.item.RpgItems.item(com.carlostm2.rpgmod.item.WeaponKind.LANCE), 1.3f, true, 8);
					if (thrown != null) thrown.pointTo(dir, 0);
					c.sound(SoundEvents.TRIDENT_THROW, 1f, 0.9f);
					Tasks.later(6, () -> {
						Vec3 flat = new Vec3(dir.x, 0, dir.z);
						flat = flat.lengthSqr() < 1e-4 ? c.flatLook() : flat.normalize();
						double dist = new Vec3(end.x - c.feet().x, 0, end.z - c.feet().z).length();
						dashThrough(c, flat, Math.max(1, dist - 0.5), 1f, 20);
						c.sound(SoundEvents.TRIDENT_RETURN, 1f, 1f);
					});
				});

		Spells.add(C, 50, "percee", "Percée", 15, 10, 8, false,
				"Fonce sur 8 blocs en traversant les ennemis.", (Spell.Simple) c -> {
					dashThrough(c, c.flatLook(), 8, 1f, 0);
					c.sound(SoundEvents.TRIDENT_RIPTIDE_2, 1f, 1.2f);
				});

		Spells.ultimate(C, "foret_de_lances", "Forêt de lances", 60, 90, 12, false,
				"Des lances spectrales jaillissent du sol tout autour de lui, en 3 vagues de plus en plus larges.",
				(Spell.Simple) c -> {
					Vec3 center = c.feet();
					Tasks.repeat(10, 3, i -> {
						double r = 3 + i * 2.5;
						for (LivingEntity e : c.enemiesAround(center.add(0, 0.5, 0), r)) {
							c.damage(e, 1f);
							e.setDeltaMovement(e.getDeltaMovement().add(0, 0.6, 0));
							e.needsSync = true;
						}
						int spears = Math.min(16, (int) (r * 2));
						for (int k = 0; k < spears; k++) {
							double a = Math.PI * 2 * k / spears;
							com.carlostm2.rpgmod.spell.Visual sp = c.flash(center.add(Math.cos(a) * r, 1.0, Math.sin(a) * r),
									com.carlostm2.rpgmod.item.RpgItems.item(com.carlostm2.rpgmod.item.WeaponKind.LANCE), 2f, true, 12);
							if (sp != null) sp.glow().pointTo(new Vec3(0, 1, 0), 0);
						}
						int n = (int) (r * 5);
						for (int k = 0; k < n; k++) {
							double a = Math.PI * 2 * k / n;
							Vec3 at = center.add(Math.cos(a) * r, 0, Math.sin(a) * r);
							c.line(SPECTRAL, at, at.add(0, 2, 0), 0.4);
						}
						c.soundAt(center, SoundEvents.TRIDENT_HIT_GROUND, 1f, 0.6f + i * 0.2f);
						return true;
					});
				});
	}
}
