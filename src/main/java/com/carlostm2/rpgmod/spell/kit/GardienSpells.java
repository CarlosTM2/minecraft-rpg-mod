package com.carlostm2.rpgmod.spell.kit;

import com.carlostm2.rpgmod.rpg.RpgClass;
import com.carlostm2.rpgmod.spell.Constructs;
import com.carlostm2.rpgmod.spell.Effects;
import com.carlostm2.rpgmod.spell.Fx;
import com.carlostm2.rpgmod.spell.Spell;
import com.carlostm2.rpgmod.spell.Spells;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class GardienSpells {
	private static final RpgClass C = RpgClass.GARDIEN;

	private GardienSpells() {
	}

	public static void register() {
		Spells.add(C, 1, "coup_assommant", "Coup assommant", 10, 5, 5, false,
				"Frappe avec l'arme tenue et étourdit la cible 1 seconde.", c -> {
					LivingEntity t = c.lookTarget(4);
					if (t == null) {
						List<LivingEntity> f = c.enemiesInFront(4, 0.5);
						if (f.isEmpty()) return Spell.Result.FAIL;
						t = f.get(0);
					}
					c.damage(t, 1f);
					c.stun(t, 20);
					c.sound(SoundEvents.ANVIL_LAND, 0.4f, 1.6f);
					return Spell.Result.CAST;
				});

		Spells.add(C, 10, "provocation", "Provocation", 15, 15, 0, false,
				"Force les ennemis proches à l'attaquer pendant 5 secondes.", c -> {
					List<LivingEntity> list = c.enemiesAround(c.feet(), 10);
					if (list.isEmpty()) return Spell.Result.FAIL;
					for (LivingEntity e : list) {
						if (e instanceof Mob m) m.setTarget(c.p);
						Effects.apply(e, Fx.TAUNTED, 100, 1, c.p);
						c.burst(ParticleTypes.ANGRY_VILLAGER, e.position().add(0, e.getBbHeight() + 0.3, 0), 2, 0.2, 0);
					}
					c.pulse(c.feet().add(0, 0.6, 0), com.carlostm2.rpgmod.item.FxItems.ONDE, 1f, 20f, 8, 10, true);
					c.sound(SoundEvents.RAVAGER_ROAR, 0.8f, 0.8f);
					return Spell.Result.CAST;
				});

		Spells.add(C, 20, "posture_defensive", "Posture défensive", 15, 20, 0, false,
				"Réduit de 50 % les dégâts reçus de face pendant 6 secondes.", (Spell.Simple) c -> {
					Effects.apply(c.p, Fx.FRONT_GUARD, 120);
					c.follow(c.p, com.carlostm2.rpgmod.item.FxItems.BOUCLIER_SPECTRAL, 1.6f, new Vec3(0, 1.1, 0), 120,
							() -> Effects.has(c.p, Fx.FRONT_GUARD), true, 0, 0.8);
					c.burst(ParticleTypes.ENCHANTED_HIT, c.feet().add(0, 1, 0), 15, 0.5, 0.05);
					c.sound(SoundEvents.ARMOR_EQUIP_IRON, 1f, 0.8f);
				});

		Spells.add(C, 30, "seisme", "Séisme", 20, 12, 6, false,
				"Frappe le sol et ralentit les ennemis autour.", (Spell.Simple) c -> {
					for (LivingEntity e : c.enemiesAround(c.feet(), 4)) {
						c.damage(e, 1f);
						c.slow(e, 60, 2);
					}
					for (double r = 1; r <= 4; r += 1) c.ring(ParticleTypes.CAMPFIRE_COSY_SMOKE, c.feet().add(0, 0.1, 0), r, (int) (r * 8));
					for (int k = 0; k < 8; k++) {
						double a = Math.PI * 2 * k / 8;
						Vec3 at = ChasseurSpells.groundAt(c, c.feet().add(Math.cos(a) * 2.6, 0.5, Math.sin(a) * 2.6));
						com.carlostm2.rpgmod.spell.Visual spike = c.model(at.add(0, 0.3, 0), com.carlostm2.rpgmod.item.FxItems.PICS_ROCHE, 0.3f, false);
						if (spike != null) {
							com.carlostm2.rpgmod.spell.Tasks.later(1, () -> {
								spike.scale(1.4f, 3);
								spike.moveTo(at.add(0, 0.7, 0));
							});
							com.carlostm2.rpgmod.spell.Tasks.later(16, spike::remove);
						}
					}
					c.sound(SoundEvents.GENERIC_EXPLODE, 0.5f, 0.6f);
				});

		Spells.add(C, 40, "interposition", "Interposition", 20, 20, 0, false,
				"Bondit vers un allié et encaisse les coups à sa place pendant 4 secondes.", c -> {
					ServerPlayer ally = null;
					double best = Double.MAX_VALUE;
					for (ServerPlayer sp : c.allies(c.feet(), 12)) {
						if (sp == c.p) continue;
						Vec3 to = sp.getEyePosition().subtract(c.eye());
						double score = to.length() * (1.5 - to.normalize().dot(c.look()));
						if (score < best) {
							best = score;
							ally = sp;
						}
					}
					if (ally == null) {
						c.message("Aucun allié à protéger à moins de 12 blocs.");
						return Spell.Result.FAIL;
					}
					Vec3 dir = ally.position().subtract(c.feet());
					Vec3 flat = new Vec3(dir.x, 0, dir.z);
					Vec3 dest = flat.lengthSqr() < 1 ? c.feet() : ally.position().subtract(flat.normalize().scale(1.2));
					c.line(ParticleTypes.CLOUD, c.feet().add(0, 0.5, 0), dest.add(0, 0.5, 0), 0.5);
					c.moveTo(c.safeDestination(c.feet(), flat.normalize(), c.feet().distanceTo(dest)));
					Effects.apply(ally, Fx.PROTECTED_BY, 80, 1, c.p);
					c.burst(ParticleTypes.ENCHANT, ally.position().add(0, 1, 0), 20, 0.4, 0.5);
					c.sound(SoundEvents.ARMOR_EQUIP_NETHERITE, 1f, 1f);
					return Spell.Result.CAST;
				});

		Spells.add(C, 50, "ancrage", "Ancrage", 15, 25, 0, false,
				"Insensible au recul et aux contrôles pendant 6 secondes.", (Spell.Simple) c -> {
					Effects.apply(c.p, Fx.ANCHOR, 120);
					c.ring(new DustParticleOptions(0x95A5A6, 1.5f), c.feet().add(0, 0.1, 0), 1.2, 20);
					c.pulse(c.feet().add(0, 0.1, 0), com.carlostm2.rpgmod.item.FxItems.ONDE, 0.5f, 3f, 4, 10, true);
					c.sound(SoundEvents.ANVIL_PLACE, 0.6f, 0.7f);
				});

		Spells.ultimate(C, "egide", "Égide", 60, 90, 0, false,
				"Dôme de 6 blocs pendant 8 secondes : alliés -60 % de dégâts et protégés des projectiles, ennemis repoussés au bord.",
				(Spell.Simple) c -> {
					Vec3 center = c.feet();
					double r = 6;
					DustParticleOptions blue = new DustParticleOptions(0x5DADE2, 1.6f);
					Constructs.add(new Constructs.Placed(c, "egide", center, 160, (cc, self) -> {
						for (ServerPlayer ally : cc.allies(center, r)) {
							Effects.apply(ally, Fx.DAMAGE_REDUCTION, 3, 0.6, cc.p);
						}
						for (LivingEntity e : cc.enemiesAround(center, r)) {
							Vec3 d = e.position().subtract(center);
							if (new Vec3(d.x, 0, d.z).length() < r - 0.5) cc.push(e, center, 0.5, 0.1);
						}
						// Les projectiles ennemis qui entrent dans le dôme sont détruits.
						AABB box = new AABB(center, center).inflate(r);
						for (Projectile pr : cc.level.getEntitiesOfClass(Projectile.class, box,
								pr -> !(pr.getOwner() instanceof Player) && pr.position().distanceTo(center) < r)) {
							cc.burst(ParticleTypes.ENCHANTED_HIT, pr.position(), 4, 0.1, 0.05);
							pr.discard();
						}
						if (self.age % 4 == 0) {
							for (int k = 0; k < 4; k++) {
								double y = r * k / 4.0;
								cc.ring(blue, center.add(0, y, 0), Math.sqrt(r * r - y * y), 28);
							}
						}
					}));
					// Le dôme apparaît en grandissant.
					com.carlostm2.rpgmod.spell.Visual dome = c.model(center, com.carlostm2.rpgmod.item.FxItems.DOME, 0.5f, false);
					if (dome != null) {
						dome.glow();
						// Le modèle est centré : on le remonte de la moitié de sa taille pour qu'il pose au sol.
						com.carlostm2.rpgmod.spell.Tasks.later(1, () -> {
							dome.scale(6f, 8);
							dome.offset(new Vec3(0, 3, 0), 8);
						});
						Constructs.lastAdded().attach(dome);
					}
					c.sound(SoundEvents.BEACON_POWER_SELECT, 1f, 1f);
				});
	}
}
