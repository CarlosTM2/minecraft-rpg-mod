package com.carlostm2.rpgmod.spell.kit;

import com.carlostm2.rpgmod.rpg.RpgClass;
import com.carlostm2.rpgmod.spell.Caster;
import com.carlostm2.rpgmod.spell.Effects;
import com.carlostm2.rpgmod.spell.Fx;
import com.carlostm2.rpgmod.spell.Spell;
import com.carlostm2.rpgmod.spell.Spells;
import com.carlostm2.rpgmod.spell.Tasks;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class GuerrierSpells {
	private static final RpgClass C = RpgClass.GUERRIER;

	private GuerrierSpells() {
	}

	public static void register() {
		Spells.add(C, 1, "frappe_puissante", "Frappe puissante", 10, 4, 6, false,
				"Coup chargé qui fait le double des dégâts.", c -> {
					List<LivingEntity> t = c.enemiesInFront(4, 0.5);
					LivingEntity target = c.lookTarget(4);
					if (target == null && t.isEmpty()) return Spell.Result.FAIL;
					if (target == null) target = t.get(0);
					c.damage(target, 2f);
					c.burst(ParticleTypes.CRIT, c.center(target), 20, 0.4, 0.3);
					c.sound(SoundEvents.PLAYER_ATTACK_STRONG, 1f, 0.8f);
					return Spell.Result.CAST;
				});

		Spells.add(C, 10, "charge", "Charge", 15, 10, 5, false,
				"Fonce sur 6 blocs et étourdit la cible 1 seconde.", (Spell.Simple) c -> {
					Vec3 dir = c.flatLook();
					Vec3 start = c.feet();
					Vec3 dest = c.safeDestination(start, dir, 6);
					Set<UUID> hit = new HashSet<>();
					for (LivingEntity e : c.enemiesInLine(start.add(0, 1, 0), dir, start.distanceTo(dest) + 1, 1.2)) {
						if (hit.add(e.getUUID())) {
							c.damage(e, 1f);
							c.stun(e, 20);
							c.push(e, start, 0.6, 0.2);
						}
					}
					c.line(ParticleTypes.CLOUD, start.add(0, 0.3, 0), dest.add(0, 0.3, 0), 0.4);
					c.moveTo(dest);
					c.sound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1f, 0.8f);
				});

		Spells.add(C, 20, "cri_de_guerre", "Cri de guerre", 20, 30, 0, false,
				"+20 % de dégâts pour lui et ses alliés proches pendant 10 secondes.", (Spell.Simple) c -> {
					for (ServerPlayer ally : c.allies(c.feet(), 8)) {
						Effects.apply(ally, Fx.DAMAGE_BUFF, 200, 0.2, c.p);
						c.burst(ParticleTypes.ANGRY_VILLAGER, ally.position().add(0, 2, 0), 3, 0.3, 0);
					}
					c.ring(new DustParticleOptions(0xC0392B, 1.5f), c.feet().add(0, 0.2, 0), 8, 48);
					c.sound(SoundEvents.RAVAGER_ROAR, 0.8f, 1.3f);
				});

		Spells.add(C, 30, "tourbillon", "Tourbillon", 15, 8, 7, false,
				"Coup tournoyant qui frappe tout autour de lui (3 blocs).", (Spell.Simple) c -> {
					for (LivingEntity e : c.enemiesAround(c.feet().add(0, 1, 0), 3)) {
						c.damage(e, 1f);
						c.push(e, c.feet(), 0.4, 0.1);
					}
					for (int i = 0; i < 3; i++) c.ring(ParticleTypes.SWEEP_ATTACK, c.feet().add(0, 1, 0), 2.2, 10);
					c.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.9f);
				});

		Spells.add(C, 40, "parade", "Parade", 10, 12, 6, false,
				"Bloque tous les coups pendant 1,5 seconde, puis contre-attaque.", (Spell.Simple) c -> {
					Effects.apply(c.p, Fx.PARRY, 30, c.power(1f), c.p);
					c.burst(ParticleTypes.ENCHANTED_HIT, c.feet().add(0, 1, 0), 15, 0.4, 0.1);
					c.sound(SoundEvents.SHIELD_BLOCK, 1f, 1f);
				});

		Spells.add(C, 50, "bond", "Bond", 15, 10, 8, false,
				"Saute vers une cible, onde de choc à l'atterrissage.", (Spell.Simple) c -> {
					LivingEntity t = c.lookTarget(14);
					Vec3 to = t != null ? t.position() : c.aimPoint(12);
					leapTo(c, to, () -> {
						Vec3 land = c.feet();
						for (LivingEntity e : c.enemiesAround(land.add(0, 0.5, 0), 3)) {
							c.damage(e, 1f);
							c.push(e, land, 0.8, 0.4);
						}
						c.ring(ParticleTypes.EXPLOSION, land.add(0, 0.2, 0), 2, 8);
						c.soundAt(land, SoundEvents.GENERIC_EXPLODE, 0.6f, 1.4f);
					});
				});

		Spells.ultimate(C, "lame_du_jugement", "Lame du jugement", 60, 90, 30, false,
				"Son arme grandit jusqu'à 10 blocs puis s'abat en ligne devant lui. Les ennemis sous 20 % de PV meurent sur le coup.",
				(Spell.Simple) c -> {
					Vec3 dir = c.flatLook();
					Vec3 base = c.feet().add(0, 0.2, 0);
					DustParticleOptions gold = new DustParticleOptions(0xF1C40F, 2f);
					// La lame grandit au-dessus de lui pendant 1 seconde.
					Tasks.repeat(2, 10, i -> {
						Vec3 hilt = c.feet().add(0, 2, 0);
						c.line(gold, hilt, hilt.add(0, 1 + i, 0), 0.3);
						return true;
					});
					c.sound(SoundEvents.BEACON_ACTIVATE, 1f, 1.5f);
					Tasks.later(20, () -> {
						for (LivingEntity e : c.enemiesInLine(base.add(0, 1, 0), dir, 10, 1.6)) {
							c.damage(e, 1f);
							if (e.isAlive() && e.getHealth() < e.getMaxHealth() * 0.2f) {
								c.damageRaw(e, e.getHealth() * 10f + 100f);
							}
						}
						c.line(gold, base.add(0, 0.5, 0), base.add(dir.scale(10)).add(0, 0.5, 0), 0.25);
						for (int i = 1; i <= 10; i += 2) c.burst(ParticleTypes.EXPLOSION, base.add(dir.scale(i)), 1, 0, 0);
						c.soundAt(base.add(dir.scale(5)), SoundEvents.GENERIC_EXPLODE, 1f, 0.8f);
					});
				});
	}

	/** Saut en cloche vers un point ; {@code onLand} est appelé à l'atterrissage (3 s max). */
	static void leapTo(Caster c, Vec3 to, Runnable onLand) {
		Vec3 from = c.feet();
		Vec3 d = to.subtract(from);
		double dist = Math.min(14, Math.sqrt(d.x * d.x + d.z * d.z));
		Vec3 flat = new Vec3(d.x, 0, d.z);
		flat = flat.lengthSqr() < 1e-4 ? c.flatLook() : flat.normalize();
		double horizontal = 0.2 + dist * 0.11;
		double up = 0.55 + Math.max(0, d.y) * 0.08;
		c.launch(new Vec3(flat.x * horizontal, up, flat.z * horizontal));
		c.burst(ParticleTypes.CLOUD, from, 10, 0.3, 0.05);
		boolean[] airborne = {false};
		Tasks.repeat(1, 60, i -> {
			if (!c.p.onGround()) airborne[0] = true;
			if (airborne[0] && i > 3 && (c.p.onGround() || c.p.isInWater())) {
				onLand.run();
				return false;
			}
			if (i == 59) onLand.run();
			return c.p.isAlive();
		});
	}
}
