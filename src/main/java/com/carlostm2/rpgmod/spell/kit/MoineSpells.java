package com.carlostm2.rpgmod.spell.kit;

import com.carlostm2.rpgmod.rpg.RpgClass;
import com.carlostm2.rpgmod.spell.Effects;
import com.carlostm2.rpgmod.spell.Fx;
import com.carlostm2.rpgmod.spell.Spell;
import com.carlostm2.rpgmod.spell.Spells;
import com.carlostm2.rpgmod.spell.Tasks;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public final class MoineSpells {
	private static final RpgClass C = RpgClass.MOINE;

	private MoineSpells() {
	}

	public static void register() {
		Spells.add(C, 1, "frappe_de_paume", "Frappe de paume", 10, 4, 5, false,
				"Coup qui repousse la cible de 3 blocs.", c -> {
					LivingEntity t = VoleurSpells.target(c, 4);
					if (t == null) return Spell.Result.FAIL;
					c.damage(t, 1f);
					c.push(t, c.feet(), 1.1, 0.25);
					c.burst(ParticleTypes.CLOUD, c.center(t), 10, 0.2, 0.15);
					c.sound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1f, 1.2f);
					return Spell.Result.CAST;
				});

		Spells.add(C, 10, "concentration", "Concentration", 15, 20, 0, false,
				"+15 % de dégâts pendant 8 secondes.", (Spell.Simple) c -> {
					Effects.apply(c.p, Fx.DAMAGE_BUFF_2, 160, 0.15, c.p);
					c.ring(new DustParticleOptions(0xE67E22, 1.2f), c.feet().add(0, 1, 0), 0.8, 16);
					c.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 0.8f);
				});

		Spells.add(C, 20, "meditation", "Méditation", 10, 25, 0, false,
				"Immobile, il régénère vite PV et mana pendant 4 secondes.", (Spell.Simple) c -> {
					Vec3 start = c.feet();
					Effects.apply(c.p, Fx.MEDITATING, 80);
					Tasks.repeat(10, 8, i -> {
						if (!c.p.isAlive() || c.feet().distanceTo(start) > 0.5) {
							Effects.remove(c.p, Fx.MEDITATING);
							c.message("Méditation interrompue.");
							return false;
						}
						c.heal(c.p, c.p.getMaxHealth() * 0.05f);
						c.restoreMana(com.carlostm2.rpgmod.rpg.Stats.maxMana(c.p) * 0.05f);
						c.ring(ParticleTypes.ENCHANT, c.feet().add(0, 0.2, 0), 1.2, 12);
						return true;
					});
					c.sound(SoundEvents.BEACON_AMBIENT, 1f, 1.4f);
				});

		Spells.add(C, 30, "balayage", "Balayage", 15, 8, 5, false,
				"Coup circulaire qui fait trébucher et ralentit les ennemis autour.", (Spell.Simple) c -> {
					for (LivingEntity e : c.enemiesAround(c.feet().add(0, 0.5, 0), 3)) {
						c.damage(e, 1f);
						c.slow(e, 40, 2);
					}
					c.ring(ParticleTypes.SWEEP_ATTACK, c.feet().add(0, 0.3, 0), 2, 10);
					c.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 1.3f);
				});

		Spells.add(C, 40, "pas_leger", "Pas léger", 10, 8, 0, false,
				"Petit dash, et il esquive le prochain coup.", (Spell.Simple) c -> {
					Vec3 dest = c.safeDestination(c.feet(), c.flatLook(), 4);
					c.line(ParticleTypes.CLOUD, c.feet().add(0, 0.2, 0), dest.add(0, 0.2, 0), 0.4);
					c.moveTo(dest);
					Effects.apply(c.p, Fx.DODGE_NEXT, 100);
					c.sound(SoundEvents.PHANTOM_FLAP, 1f, 1.5f);
				});

		Spells.add(C, 50, "aura_de_serenite", "Aura de sérénité", 25, 30, 0, false,
				"Les alliés proches régénèrent des PV pendant 8 secondes.", (Spell.Simple) c -> {
					for (ServerPlayer ally : c.allies(c.feet(), 6)) {
						ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 160, 0), c.p);
						c.burst(ParticleTypes.HEART, ally.position().add(0, 2, 0), 3, 0.3, 0);
					}
					c.ring(ParticleTypes.HAPPY_VILLAGER, c.feet().add(0, 0.2, 0), 6, 40);
					c.pulse(c.feet().add(0, 0.3, 0), com.carlostm2.rpgmod.item.FxItems.ONDE, 1f, 13f, 8, 12, true);
					c.sound(SoundEvents.AMETHYST_BLOCK_RESONATE, 1f, 1.2f);
				});

		Spells.ultimate(C, "esprit_du_temple", "Esprit du temple", 60, 90, 0, false,
				"Pendant 10 secondes, chacun de ses coups soigne les alliés proches de 30 % des dégâts infligés.",
				(Spell.Simple) c -> {
					Effects.apply(c.p, Fx.TEMPLE, 200);
					c.follow(c.p, com.carlostm2.rpgmod.item.FxItems.AUREOLE, 0.9f, new Vec3(0, 2.25, 0), 200,
							() -> Effects.has(c.p, Fx.TEMPLE), true, 3f, 0);
					Tasks.repeat(10, 20, i -> {
						c.ring(new DustParticleOptions(0xF5B041, 1.4f), c.feet().add(0, 0.1, 0), 1.5, 18);
						return c.p.isAlive();
					});
					c.sound(SoundEvents.BELL_BLOCK, 1f, 0.8f);
				});
	}
}
