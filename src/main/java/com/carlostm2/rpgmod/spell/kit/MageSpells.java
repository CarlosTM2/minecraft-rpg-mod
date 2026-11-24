package com.carlostm2.rpgmod.spell.kit;

import com.carlostm2.rpgmod.rpg.RpgClass;
import com.carlostm2.rpgmod.spell.Caster;
import com.carlostm2.rpgmod.spell.Constructs;
import com.carlostm2.rpgmod.spell.Effects;
import com.carlostm2.rpgmod.spell.Fx;
import com.carlostm2.rpgmod.spell.Spell;
import com.carlostm2.rpgmod.spell.Spells;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public final class MageSpells {
	private static final RpgClass C = RpgClass.MAGE;
	private static final DustParticleOptions ARCANE = new DustParticleOptions(0x9B59B6, 1.2f);

	private MageSpells() {
	}

	static void nova(Caster c, Vec3 center, double r, float mult) {
		for (LivingEntity e : c.enemiesAround(center, r)) c.damage(e, mult);
		for (double k = 1; k <= r; k += 1) c.ring(ARCANE, center.add(0, 0.3, 0), k, (int) (k * 10));
		c.burst(ParticleTypes.END_ROD, center.add(0, 0.5, 0), 25, r / 3, 0.05);
		c.pulse(center, com.carlostm2.rpgmod.item.FxItems.BULLE, 0.5f, (float) r * 2, 5, 8, true);
		c.soundAt(center, SoundEvents.EVOKER_CAST_SPELL, 1f, 1.4f);
	}

	public static void register() {
		Spells.add(C, 1, "projectile_arcanique", "Projectile arcanique", 8, 1.5, 6, true,
				"Lance une orbe de magie.", (Spell.Simple) c -> {
					Constructs.Projectile p = new Constructs.Projectile(c, c.eye().subtract(0, 0.15, 0), c.look().scale(1.5), 30,
							ARCANE, (cc, self, e) -> {
						cc.damage(e, 1f);
						cc.burst(ParticleTypes.END_ROD, cc.center(e), 8, 0.2, 0.05);
						return true;
					});
					p.particleCount = 2;
					p.withModel(c, com.carlostm2.rpgmod.item.FxItems.ORBE_ARCANIQUE, 0.45f, false);
					if (p.model != null) p.model.glow();
					Constructs.add(p);
					c.sound(SoundEvents.ILLUSIONER_CAST_SPELL, 0.7f, 1.6f);
				});

		Spells.add(C, 10, "bouclier_de_mana", "Bouclier de mana", 10, 20, 0, true,
				"Absorbe les dégâts en consommant du mana à la place des PV (10 s).", (Spell.Simple) c -> {
					Effects.apply(c.p, Fx.MANA_SHIELD, 200);
					c.follow(c.p, com.carlostm2.rpgmod.item.FxItems.BULLE, 2.6f, new Vec3(0, 0.95, 0), 200,
							() -> Effects.has(c.p, Fx.MANA_SHIELD), true, 1.5f, 0);
					c.ring(new DustParticleOptions(0x2E86DE, 1.5f), c.feet().add(0, 1, 0), 1, 20);
					c.sound(SoundEvents.BEACON_ACTIVATE, 0.7f, 1.8f);
				});

		Spells.add(C, 20, "clignement", "Clignement", 15, 8, 0, true,
				"Se téléporte de 10 blocs dans la direction visée.", (Spell.Simple) c -> {
					Vec3 from = c.feet();
					Vec3 dest = c.safeDestination(from, c.look(), 10);
					c.burst(ParticleTypes.PORTAL, from.add(0, 1, 0), 30, 0.3, 0.5);
					c.moveTo(dest);
					c.burst(ParticleTypes.PORTAL, dest.add(0, 1, 0), 30, 0.3, 0.5);
					c.sound(SoundEvents.ENDERMAN_TELEPORT, 1f, 1.2f);
				});

		Spells.add(C, 30, "nova_arcanique", "Nova arcanique", 20, 10, 8, true,
				"Explosion de magie de 4 blocs sur lui ou sur un point visé (10 blocs). Coûte 10 % de plus par bloc de distance.",
				c -> {
					Vec3 aim = c.aimPoint(10);
					LivingEntity t = c.lookTarget(10);
					Vec3 center;
					if (t != null) center = c.center(t);
					else if (aim.distanceTo(c.eye()) < 9.9) center = aim;
					else center = c.feet().add(0, 0.5, 0);
					double dist = center.distanceTo(c.feet());
					float extra = dist < 1.5 ? 0 : (float) (c.spell.mana() * 0.10 * Math.floor(dist));
					if (!c.spendMana(extra)) {
						c.message("Pas assez de mana pour lancer si loin.");
						return Spell.Result.FAIL;
					}
					nova(c, center, 4, 1f);
					return Spell.Result.CAST;
				});

		Spells.add(C, 40, "chaines_arcaniques", "Chaînes arcaniques", 15, 12, 3, true,
				"Enchaîne la cible pendant 3 secondes : elle ne peut plus bouger ni sauter.", c -> {
					LivingEntity t = c.lookTarget(15);
					if (t == null) return Spell.Result.FAIL;
					c.damage(t, 1f);
					Effects.apply(t, Fx.CHAINED, 60, 1, c.p);
					c.follow(t, com.carlostm2.rpgmod.item.FxItems.CHAINES, Math.max(1.3f, t.getBbWidth() * 1.8f), new Vec3(0, t.getBbHeight() * 0.5, 0), 60,
							() -> Effects.has(t, Fx.CHAINED), true, 6f, 0);
					c.line(new DustParticleOptions(0x9B59B6, 1f), c.eye(), c.center(t), 0.3);
					c.line(ARCANE, c.eye().subtract(0, 0.3, 0), c.center(t), 0.3);
					c.ring(new DustParticleOptions(0x9B59B6, 1.6f), t.position().add(0, 0.2, 0), 0.8, 12);
					c.sound(SoundEvents.CHAIN_PLACE, 1f, 0.8f);
					return Spell.Result.CAST;
				});

		Spells.add(C, 50, "siphon_de_mana", "Siphon de mana", 5, 10, 5, true,
				"Draine le mana ou l'énergie de la cible et le lui rend.", c -> {
					LivingEntity t = c.lookTarget(15);
					if (t == null) return Spell.Result.FAIL;
					c.damage(t, 1f);
					c.restoreMana(com.carlostm2.rpgmod.rpg.Stats.maxMana(c.p) * 0.15f);
					c.line(new DustParticleOptions(0x2E86DE, 1f), c.center(t), c.eye().subtract(0, 0.3, 0), 0.3);
					c.sound(SoundEvents.EVOKER_PREPARE_WOLOLO, 0.6f, 1.6f);
					return Spell.Result.CAST;
				});

		Spells.ultimate(C, "tempete_arcanique", "Tempête arcanique", 70, 90, 6, true,
				"Pendant 8 secondes, des orbes de magie tombent en pluie sur une grande zone autour de lui.",
				(Spell.Simple) c -> {
					Constructs.add(new Constructs.Placed(c, "tempete", c.feet(), 160, (cc, self) -> {
						if (self.age % 4 != 0) return;
						Vec3 me = cc.feet();
						for (int k = 0; k < 2; k++) {
							double a = cc.level.getRandom().nextDouble() * Math.PI * 2;
							double r = 2 + cc.level.getRandom().nextDouble() * 10;
							Vec3 ground = me.add(Math.cos(a) * r, 0, Math.sin(a) * r);
							Constructs.Projectile orb = new Constructs.Projectile(cc, ground.add(0, 12, 0), new Vec3(0, -1.2, 0), 16,
									ARCANE, (c2, pr, e) -> {
								nova(c2, pr.pos, 2, 1f);
								return true;
							});
							orb.particleCount = 2;
							orb.withModel(cc, com.carlostm2.rpgmod.item.FxItems.ORBE_ARCANIQUE, 0.6f, false);
							if (orb.model != null) orb.model.glow();
							orb.onBlock((c2, pr, at) -> nova(c2, at, 2, 1f));
							Constructs.add(orb);
						}
					}));
					c.sound(SoundEvents.LIGHTNING_BOLT_THUNDER, 0.5f, 1.6f);
				});
	}
}
