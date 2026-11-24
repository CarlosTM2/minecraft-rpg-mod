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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class InvocateurSpells {
	private static final RpgClass C = RpgClass.INVOCATEUR;
	private static final java.util.Set<java.util.UUID> ENTRAVE_SHOWN = new java.util.HashSet<>();
	private static final DustParticleOptions SPIRIT = new DustParticleOptions(0x1ABC9C, 1.3f);
	private static final DustParticleOptions TOTEM = new DustParticleOptions(0x8B5A2B, 1.6f);

	private InvocateurSpells() {
	}

	/** Le totem ancestral de l'Invocateur est-il actif, avec lui dans sa zone ? */
	static boolean ancestralBoost(Caster c) {
		for (Constructs.Construct t : Constructs.owned(c.p.getUUID(), "totem_ancestral")) {
			if (t.pos.distanceTo(c.feet()) <= 8) return true;
		}
		return false;
	}

	static LivingEntity spiritTarget(Caster c, Vec3 from) {
		LivingEntity best = null;
		if (c.p.getLastHurtMob() != null && c.p.getLastHurtMob().isAlive() && Caster.isValidTarget(c.p.getLastHurtMob(), c.p)
				&& c.p.getLastHurtMob().distanceTo(c.p) < 14) {
			return c.p.getLastHurtMob();
		}
		double bd = 12 * 12;
		for (LivingEntity e : c.enemiesAround(from, 12)) {
			double d = e.distanceToSqr(from);
			if (d < bd) {
				bd = d;
				best = e;
			}
		}
		return best;
	}

	/** Le totem d'Invocateur rend ses totems 50 % plus durables. */
	static int totemLife(Caster c, int ticks) {
		return com.carlostm2.rpgmod.item.Gear.holds(c.p, com.carlostm2.rpgmod.item.WeaponKind.TOTEM) ? ticks * 3 / 2 : ticks;
	}

	static void totem(Caster c, Constructs.Placed self, double height) {
		if (self.age % 20 == 0) c.burst(TOTEM, self.pos.add(0, height, 0), 3, 0.2, 0);
	}

	/** Pose le modèle 3D du dernier totem créé. */
	static void groundVisual(Caster c, net.minecraft.world.level.ItemLike item, float scale) {
		Constructs.Construct t = Constructs.lastAdded();
		if (t != null) t.attach(c.groundModel(t.pos, item, scale));
	}

	public static void register() {
		Spells.add(C, 1, "esprit_follet", "Esprit follet", 15, 5, 3, true,
				"Invoque un petit esprit qui tire sur sa cible (3 max, 30 s).", (Spell.Simple) c -> {
					Constructs.limit(c, "spirit", 3);
					int index = Constructs.owned(c.p.getUUID(), "spirit").size();
					Constructs.add(new Constructs.Placed(c, "spirit", c.eye(), 600, (cc, self) -> {
						double a = (self.age * 0.08) + index * (Math.PI * 2 / 3);
						self.pos = cc.feet().add(Math.cos(a) * 1.3, 2.1 + Math.sin(self.age * 0.15) * 0.15, Math.sin(a) * 1.3);
						cc.burst(SPIRIT, self.pos, 2, 0.05, 0);
						int rate = ancestralBoost(cc) ? 10 : 20;
						if (++self.timer >= rate) {
							LivingEntity t = spiritTarget(cc, self.pos);
							if (t == null) return;
							self.timer = 0;
							Vec3 dir = cc.center(t).subtract(self.pos).normalize();
							Constructs.Projectile p = new Constructs.Projectile(cc, self.pos, dir.scale(1.2), 16, SPIRIT, (c2, pr, e) -> {
								c2.summonDamage(e, 1f);
								return true;
							});
							p.homing = t;
							p.withModel(cc, com.carlostm2.rpgmod.item.FxItems.ESPRIT, 0.25f, false);
							if (p.model != null) p.model.glow();
							Constructs.add(p);
						}
					}).onExpire((cc, self) -> cc.burst(ParticleTypes.POOF, self.pos, 5, 0.1, 0.02)));
					com.carlostm2.rpgmod.spell.Visual orb = Constructs.lastAdded().attach(c.model(c.eye(), com.carlostm2.rpgmod.item.FxItems.ESPRIT, 0.6f, false));
					if (orb != null) {
						orb.glow();
						orb.follow = true;
					}
					c.sound(SoundEvents.ALLAY_AMBIENT_WITH_ITEM, 1f, 1.2f);
				});

		Spells.add(C, 10, "totem_de_soin", "Totem de soin", 20, 20, 1.5f, true,
				"Pose un totem qui soigne les alliés à 3 blocs pendant 8 secondes.", (Spell.Simple) c -> {
					Vec3 at = ChasseurSpells.groundInFront(c, 2);
					Constructs.add(new Constructs.Placed(c, "totem", at, totemLife(c, 160), (cc, self) -> {
						totem(cc, self, 1.6);
						if (self.age % 20 == 0) {
							for (ServerPlayer ally : cc.allies(self.pos, 3)) {
								cc.heal(ally, cc.power(1f));
								cc.burst(ParticleTypes.HEART, ally.position().add(0, 2, 0), 1, 0.2, 0);
							}
							cc.ring(ParticleTypes.HAPPY_VILLAGER, self.pos.add(0, 0.2, 0), 3, 20);
						}
					}));
					groundVisual(c, com.carlostm2.rpgmod.item.FxItems.TOTEM_SOIN, 1.3f);
					c.soundAt(at, SoundEvents.WOOD_PLACE, 1f, 0.8f);
				});

		Spells.add(C, 20, "lien_spirituel", "Lien spirituel", 10, 20, 0, true,
				"Ses esprits font 20 % de dégâts en plus pendant 8 secondes.", (Spell.Simple) c -> {
					Effects.apply(c.p, Fx.SPIRIT_LINK, 160);
					for (Constructs.Construct s : Constructs.owned(c.p.getUUID(), "spirit")) {
						c.line(SPIRIT, c.eye().subtract(0, 0.3, 0), s.pos, 0.3);
					}
					c.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.5f);
				});

		Spells.add(C, 30, "esprit_gardien", "Esprit gardien", 15, 20, 0, true,
				"Un esprit absorbe le prochain coup reçu par lui ou par l'allié visé.", (Spell.Simple) c -> {
					ServerPlayer target = c.p;
					for (ServerPlayer sp : c.allies(c.feet(), 12)) {
						if (sp == c.p) continue;
						Vec3 to = sp.getEyePosition().subtract(c.eye()).normalize();
						if (to.dot(c.look()) > 0.95) target = sp;
					}
					Effects.apply(target, Fx.SPIRIT_GUARD, 600, 1, c.p);
					ServerPlayer guarded = target;
					c.follow(guarded, com.carlostm2.rpgmod.item.FxItems.ESPRIT, 0.45f, new Vec3(0, 1.6, 0), 600,
							() -> Effects.has(guarded, Fx.SPIRIT_GUARD), true, 9f, 0);
					c.burst(ParticleTypes.TOTEM_OF_UNDYING, target.position().add(0, 1, 0), 20, 0.4, 0.2);
					c.sound(SoundEvents.ALLAY_ITEM_GIVEN, 1f, 1f);
				});

		Spells.add(C, 40, "echange", "Échange", 10, 8, 0, true,
				"Échange sa place avec l'un de ses esprits.", c -> {
					List<Constructs.Construct> spirits = Constructs.owned(c.p.getUUID(), "spirit");
					spirits.addAll(Constructs.owned(c.p.getUUID(), "totem"));
					spirits.addAll(Constructs.owned(c.p.getUUID(), "totem_entrave"));
					Constructs.Construct best = null;
					double bestDot = -2;
					for (Constructs.Construct s : spirits) {
						if (s.pos.distanceTo(c.feet()) < 3) continue;
						double dot = s.pos.subtract(c.eye()).normalize().dot(c.look());
						if (dot > bestDot) {
							bestDot = dot;
							best = s;
						}
					}
					if (best == null) {
						c.message("Aucun esprit ou totem assez loin pour l'échange.");
						return Spell.Result.FAIL;
					}
					Vec3 me = c.feet();
					Vec3 dest = best.pos;
					c.burst(ParticleTypes.PORTAL, me.add(0, 1, 0), 20, 0.3, 0.3);
					c.moveTo(new Vec3(dest.x, Math.floor(dest.y - (best.kind.equals("spirit") ? 2 : 0)), dest.z));
					if (!best.kind.equals("spirit")) best.pos = me;
					c.burst(ParticleTypes.PORTAL, c.feet().add(0, 1, 0), 20, 0.3, 0.3);
					c.sound(SoundEvents.ENDERMAN_TELEPORT, 0.8f, 1.4f);
					return Spell.Result.CAST;
				});

		Spells.add(C, 50, "totem_d_entrave", "Totem d'entrave", 15, 18, 0, true,
				"Pose un totem qui ralentit les ennemis autour pendant 5 secondes.", (Spell.Simple) c -> {
					Vec3 at = ChasseurSpells.groundInFront(c, 4);
					Constructs.add(new Constructs.Placed(c, "totem_entrave", at, totemLife(c, 100), (cc, self) -> {
						totem(cc, self, 1.4);
						if (self.age % 10 == 0) {
							for (LivingEntity e : cc.enemiesAround(self.pos.add(0, 0.5, 0), 5)) {
								cc.slow(e, 20, 2);
								// Chaînes d'entrave visibles sur chaque ennemi pris, reliées au totem.
								if (!ENTRAVE_SHOWN.contains(e.getUUID())) {
									ENTRAVE_SHOWN.add(e.getUUID());
									java.util.UUID id = e.getUUID();
									cc.follow(e, com.carlostm2.rpgmod.item.FxItems.CHAINES_GLACE, Math.max(1.2f, e.getBbWidth() * 1.7f),
											new Vec3(0, 0.3, 0), 100, () -> self.age < self.life && e.distanceToSqr(self.pos) < 36, true, 4f, 0);
									Tasks.later(100, () -> ENTRAVE_SHOWN.remove(id));
								}
								cc.line(ParticleTypes.SNOWFLAKE, self.pos.add(0, 1.2, 0), cc.center(e), 0.5);
							}
							cc.ring(ParticleTypes.SNOWFLAKE, self.pos.add(0, 0.2, 0), 5, 30);
						}
					}));
					groundVisual(c, com.carlostm2.rpgmod.item.FxItems.TOTEM_ENTRAVE, 1.3f);
					c.soundAt(at, SoundEvents.WOOD_PLACE, 1f, 0.6f);
				});

		Spells.ultimate(C, "totem_ancestral", "Totem ancestral", 70, 90, 2, true,
				"Un totem géant pendant 12 secondes : alliés soignés, ennemis ralentis, et ses esprits attaquent 2 fois plus vite.",
				(Spell.Simple) c -> {
					Vec3 at = c.feet();
					Constructs.add(new Constructs.Placed(c, "totem_ancestral", at, totemLife(c, 240), (cc, self) -> {
						totem(cc, self, 4);
						if (self.age % 20 == 0) {
							for (ServerPlayer ally : cc.allies(self.pos, 8)) cc.heal(ally, cc.power(1f));
							for (LivingEntity e : cc.enemiesAround(self.pos.add(0, 0.5, 0), 8)) {
								cc.slow(e, 25, 1);
								if (e instanceof Mob m && m.getTarget() == null) m.setTarget(cc.p);
							}
							cc.ring(new DustParticleOptions(0x1ABC9C, 1.6f), self.pos.add(0, 0.2, 0), 8, 50);
						}
					}));
					groundVisual(c, com.carlostm2.rpgmod.item.FxItems.TOTEM_ANCESTRAL, 3.2f);
					c.soundAt(at, SoundEvents.BEACON_ACTIVATE, 1f, 0.6f);
				});
	}
}
