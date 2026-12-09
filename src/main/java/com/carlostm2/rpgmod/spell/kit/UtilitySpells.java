package com.carlostm2.rpgmod.spell.kit;

import com.carlostm2.rpgmod.rpg.RpgClass;
import com.carlostm2.rpgmod.spell.Caster;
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
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Sorts utilitaires : deux par classe (niveaux 25 et 45). Ils ne font pas (ou peu) de dégâts mais changent un combat :
 * soutien de groupe, purification, contrôle, déplacement. Ils ont leur propre rangée dans l'arbre de sorts.
 */
public final class UtilitySpells {
	public static final int LEVEL_SUPPORT = 25, LEVEL_CONTROL = 45;
	private static final Map<RpgClass, List<Spell>> BY_CLASS = new LinkedHashMap<>();

	private UtilitySpells() {
	}

	/** Les sorts utilitaires d'une classe, par niveau. */
	public static List<Spell> of(RpgClass c) {
		return BY_CLASS.getOrDefault(c, List.of());
	}

	public static boolean isUtility(Spell s) {
		return s != null && of(s.clazz()).contains(s);
	}

	private static void add(RpgClass c, int level, String id, String name, int mana, double cd, String desc, Spell.Simple a) {
		Spell s = Spells.add(c, level, id, name, mana, cd, 0, true, desc, a);
		BY_CLASS.computeIfAbsent(c, k -> new ArrayList<>()).add(s);
	}

	// ------------------------------------------------------------------ outils communs

	/** Retire les effets néfastes (poison, lenteur, faiblesse…) et les entraves des sorts. */
	public static void cleanse(LivingEntity e) {
		for (MobEffectInstance i : new ArrayList<>(e.getActiveEffects())) {
			if (i.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) e.removeEffect(i.getEffect());
		}
		Effects.remove(e, Fx.STUN);
		Effects.remove(e, Fx.CHAINED);
		Effects.remove(e, Fx.HEAL_REDUCTION);
		Effects.remove(e, Fx.VULNERABLE);
		e.setTicksFrozen(0);
		e.clearFire();
	}

	private static void buff(LivingEntity e, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> fx, int ticks, int amp) {
		e.addEffect(new MobEffectInstance(fx, ticks, amp, false, true, true));
	}

	/** Allié visé (le plus proche de la ligne de visée, 12 blocs), sinon le lanceur lui-même. */
	private static ServerPlayer allyInSight(Caster c) {
		ServerPlayer best = c.p;
		double bestDot = 0.97;
		for (ServerPlayer a : c.allies(c.eye(), 12)) {
			if (a == c.p) continue;
			Vec3 to = a.position().add(0, 1, 0).subtract(c.eye());
			double dot = to.normalize().dot(c.look());
			if (dot > bestDot && c.p.hasLineOfSight(a)) {
				bestDot = dot;
				best = a;
			}
		}
		return best;
	}

	/** Une zone qui agit chaque demi-seconde pendant {@code ticks}, avec un objet posé au sol. */
	private static void zone(Caster c, Vec3 ground, net.minecraft.world.level.ItemLike item, float scale, int ticks,
							 java.util.function.IntConsumer every10) {
		Visual v = c.groundModel(ground, item, scale);
		if (v != null) v.glow();
		Tasks.repeat(10, ticks / 10, i -> {
			if (!c.p.isAlive()) {
				if (v != null) v.remove();
				return false;
			}
			every10.accept(i);
			if (i >= ticks / 10 - 1 && v != null) v.remove();
			return true;
		});
	}

	// ------------------------------------------------------------------ sorts

	public static void register() {
		DustParticleOptions gold = new DustParticleOptions(0xF4D03F, 1.4f);
		DustParticleOptions teal = new DustParticleOptions(0x48C9B0, 1.3f);

		// ---------------- Guerrier : meneur d'hommes.
		add(RpgClass.GUERRIER, LEVEL_SUPPORT, "etendard_de_guerre", "Étendard de guerre", 20, 30,
				"Plante une lame-étendard 12 s : les alliés à 7 blocs gagnent +15 % de dégâts et de la vitesse.", c -> {
					Vec3 at = c.feet();
					zone(c, at, Items.GOLDEN_SWORD, 1.8f, 240, i -> {
						c.ring(gold, at.add(0, 0.2, 0), 7, 28);
						for (ServerPlayer a : c.allies(at, 7)) {
							Effects.apply(a, Fx.DAMAGE_BUFF, 20, 0.15, c.p);
							buff(a, MobEffects.SPEED, 25, 0);
						}
					});
					c.sound(SoundEvents.RAVAGER_ROAR, 0.6f, 1.4f);
				});
		add(RpgClass.GUERRIER, LEVEL_CONTROL, "cri_d_intimidation", "Cri d'intimidation", 15, 20,
				"Les ennemis à 6 blocs sont affaiblis (-dégâts), ralentis et reculent (6 s).", c -> {
					for (LivingEntity e : c.enemiesAround(c.feet(), 6)) {
						e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 1), c.p);
						c.slow(e, 120, 1);
						c.push(e, c.feet(), 0.8, 0.2);
					}
					c.ring(ParticleTypes.SONIC_BOOM, c.feet().add(0, 1, 0), 3, 8);
					c.sound(SoundEvents.RAVAGER_ROAR, 1f, 0.8f);
				});

		// ---------------- Gardien : protège le groupe.
		add(RpgClass.GARDIEN, LEVEL_SUPPORT, "rempart", "Rempart", 20, 30,
				"Les alliés à 8 blocs sont purifiés et subissent 25 % de dégâts en moins (6 s).", c -> {
					for (ServerPlayer a : c.allies(c.feet(), 8)) {
						cleanse(a);
						Effects.apply(a, Fx.DAMAGE_REDUCTION, 120, 0.25, c.p);
						c.burst(ParticleTypes.WAX_ON, a.position().add(0, 1, 0), 12, 0.4, 0.05);
					}
					c.pulse(c.feet().add(0, 0.2, 0), Items.SHIELD, 0.5f, 3f, 6, 12, true);
					c.sound(SoundEvents.ARMOR_EQUIP_NETHERITE, 1f, 0.8f);
				});
		add(RpgClass.GARDIEN, LEVEL_CONTROL, "chaine_de_rappel", "Chaîne de rappel", 15, 16,
				"Tire l'ennemi visé (16 blocs) jusqu'à toi et le provoque 4 s.", c -> {
					LivingEntity t = c.lookTarget(16);
					if (t == null) return;
					c.line(ParticleTypes.ELECTRIC_SPARK, c.center(t), c.eye(), 0.3);
					Vec3 d = c.feet().subtract(t.position());
					Caster.setVelocity(t, new Vec3(d.x * 0.25, 0.35, d.z * 0.25));
					Effects.apply(t, Fx.TAUNTED, 80, 1, c.p);
					if (t instanceof net.minecraft.world.entity.Mob m) m.setTarget(c.p);
					c.sound(SoundEvents.CHAIN_PLACE, 1f, 0.6f);
				});

		// ---------------- Voleur : sale tour et fuite.
		add(RpgClass.VOLEUR, LEVEL_SUPPORT, "poudre_aveuglante", "Poudre aveuglante", 15, 18,
				"Aveugle et affaiblit les ennemis devant toi (5 s). Tu esquives le prochain coup.", c -> {
					for (LivingEntity e : c.enemiesInFront(6, 0.5)) {
						e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100, 0), c.p);
						e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0), c.p);
						c.slow(e, 60, 1);
					}
					c.burst(ParticleTypes.WHITE_ASH, c.eye().add(c.look().scale(2.5)), 60, 1.4, 0.05);
					Effects.apply(c.p, Fx.DODGE_NEXT, 160);
					c.sound(SoundEvents.SNOWBALL_THROW, 1f, 0.5f);
				});
		add(RpgClass.VOLEUR, LEVEL_CONTROL, "filin_d_evasion", "Filin d'évasion", 10, 14,
				"Bond en arrière, te libère des entraves et te rend invisible 3 s.", c -> {
					cleanse(c.p);
					Vec3 back = c.flatLook().scale(-1.6);
					c.launch(new Vec3(back.x, 0.65, back.z));
					buff(c.p, MobEffects.INVISIBILITY, 60, 0);
					for (LivingEntity e : c.enemiesAround(c.feet(), 12)) {
						if (e instanceof net.minecraft.world.entity.Mob m && m.getTarget() == c.p) m.setTarget(null);
					}
					c.burst(ParticleTypes.LARGE_SMOKE, c.feet().add(0, 1, 0), 20, 0.4, 0.03);
					c.sound(SoundEvents.TRIPWIRE_ATTACH, 1f, 1.4f);
				});

		// ---------------- Moine : soin et mobilité.
		add(RpgClass.MOINE, LEVEL_SUPPORT, "paume_purificatrice", "Paume purificatrice", 15, 16,
				"Soigne l'allié visé (ou toi) de 20 % de ses PV, le purifie et le régénère.", c -> {
					ServerPlayer a = allyInSight(c);
					float heal = a.getMaxHealth() * 0.20f * (1f + 0.01f * com.carlostm2.rpgmod.rpg.Stats.total(c.p, com.carlostm2.rpgmod.rpg.Stat.SAGESSE));
					cleanse(a);
					c.heal(a, heal);
					buff(a, MobEffects.REGENERATION, 100, 0);
					if (a != c.p) c.line(ParticleTypes.HAPPY_VILLAGER, c.eye(), a.position().add(0, 1, 0), 0.4);
					c.burst(ParticleTypes.HEART, a.position().add(0, 1.4, 0), 6, 0.4, 0.05);
					c.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.5f);
				});
		add(RpgClass.MOINE, LEVEL_CONTROL, "marche_des_nuages", "Marche des nuages", 15, 25,
				"Toi et les alliés à 8 blocs : vitesse, grands sauts et pas de chute (8 s).", c -> {
					for (ServerPlayer a : c.allies(c.feet(), 8)) {
						buff(a, MobEffects.SPEED, 160, 1);
						buff(a, MobEffects.JUMP_BOOST, 160, 1);
						Effects.apply(a, Fx.NO_FALL, 200);
						c.burst(ParticleTypes.CLOUD, a.position(), 10, 0.4, 0.02);
					}
					c.sound(SoundEvents.PHANTOM_FLAP, 1f, 1.4f);
				});

		// ---------------- Chasseur : repérage et entrave.
		add(RpgClass.CHASSEUR, LEVEL_SUPPORT, "fusee_eclairante", "Fusée éclairante", 15, 20,
				"Éclaire une zone (30 blocs) : les ennemis à 10 blocs brillent 12 s et subissent +10 % de dégâts.", c -> {
					Vec3 at = c.aimPoint(30);
					c.line(ParticleTypes.FIREWORK, c.eye(), at, 0.8);
					c.burst(ParticleTypes.FIREWORK, at, 40, 1.5, 0.1);
					for (LivingEntity e : c.enemiesAround(at, 10)) {
						e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 240, 0), c.p);
						Effects.apply(e, Fx.VULNERABLE, 160, 0.10, c.p);
					}
					for (ServerPlayer a : c.allies(at, 12)) buff(a, MobEffects.NIGHT_VISION, 300, 0);
					c.sound(SoundEvents.FIREWORK_ROCKET_LAUNCH, 1f, 1f);
				});
		add(RpgClass.CHASSEUR, LEVEL_CONTROL, "bolas", "Bolas", 10, 12,
				"Entrave l'ennemi visé (25 blocs) : il ne peut plus bouger pendant 3 s.", c -> {
					LivingEntity t = c.lookTarget(25);
					if (t == null) return;
					c.line(new DustParticleOptions(0x8B5A2B, 1f), c.eye(), c.center(t), 0.5);
					if (!Effects.has(t, Fx.ANCHOR)) Effects.apply(t, Fx.CHAINED, 60, 1, c.p);
					c.burst(ParticleTypes.CRIT, c.center(t), 12, 0.3, 0.05);
					c.sound(SoundEvents.CROSSBOW_SHOOT, 1f, 1.3f);
				});

		// ---------------- Mage : maîtrise de l'espace et du temps.
		add(RpgClass.MAGE, LEVEL_SUPPORT, "bulle_temporelle", "Bulle temporelle", 25, 24,
				"Pose une bulle (20 blocs, rayon 5) 6 s : les ennemis y sont très ralentis, les alliés accélérés.", c -> {
					Vec3 at = c.aimPoint(20);
					zone(c, at, Items.CLOCK, 1.2f, 120, i -> {
						c.ring(new DustParticleOptions(0x85C1E9, 1.5f), at.add(0, 0.3, 0), 5, 30);
						for (LivingEntity e : c.enemiesAround(at, 5)) c.slow(e, 20, 3);
						for (ServerPlayer a : c.allies(at, 5)) {
							buff(a, MobEffects.SPEED, 20, 1);
							buff(a, MobEffects.HASTE, 20, 1);
						}
					});
					c.sound(SoundEvents.BEACON_POWER_SELECT, 1f, 0.6f);
				});
		add(RpgClass.MAGE, LEVEL_CONTROL, "translation", "Translation", 25, 30,
				"Téléporte toi et les alliés à 6 blocs de 15 blocs dans la direction visée.", c -> {
					Vec3 from = c.feet();
					Vec3 dest = c.safeDestination(from, c.look(), 15);
					Vec3 move = dest.subtract(from);
					for (ServerPlayer a : c.allies(from, 6)) {
						Vec3 to = a.position().add(move);
						c.burst(ParticleTypes.PORTAL, a.position().add(0, 1, 0), 25, 0.3, 0.4);
						a.teleportTo(to.x, to.y, to.z);
						a.resetFallDistance();
						c.burst(ParticleTypes.REVERSE_PORTAL, to.add(0, 1, 0), 25, 0.3, 0.1);
					}
					c.sound(SoundEvents.ENDERMAN_TELEPORT, 1f, 0.9f);
				});

		// ---------------- Lancier : formation de phalange.
		add(RpgClass.LANCIER, LEVEL_SUPPORT, "elan_de_phalange", "Élan de phalange", 20, 30,
				"Alliés à 7 blocs : vitesse et saut (8 s), et insensibles au recul et aux contrôles (4 s).", c -> {
					for (ServerPlayer a : c.allies(c.feet(), 7)) {
						buff(a, MobEffects.SPEED, 160, 1);
						buff(a, MobEffects.JUMP_BOOST, 160, 0);
						Effects.apply(a, Fx.ANCHOR, 80);
						c.burst(gold, a.position().add(0, 1, 0), 10, 0.4, 0.02);
					}
					c.sound(SoundEvents.ARMOR_EQUIP_IRON, 1f, 1.2f);
				});
		add(RpgClass.LANCIER, LEVEL_CONTROL, "saut_a_la_perche", "Saut à la perche", 10, 10,
				"Un grand saut en avant en prenant appui sur ta lance.", c -> {
					Vec3 f = c.flatLook().scale(1.5);
					c.launch(new Vec3(f.x, 1.05, f.z));
					c.burst(ParticleTypes.CLOUD, c.feet(), 12, 0.3, 0.02);
					c.sound(SoundEvents.TRIDENT_RIPTIDE_1, 0.8f, 1.3f);
				});

		// ---------------- Faucheur : malédictions.
		add(RpgClass.FAUCHEUR, LEVEL_SUPPORT, "lien_d_agonie", "Lien d'agonie", 15, 18,
				"L'ennemi visé : soins réduits 10 s, +15 % de dégâts subis et flétrissement (8 s).", c -> {
					LivingEntity t = c.lookTarget(20);
					if (t == null) return;
					Effects.apply(t, Fx.HEAL_REDUCTION, 200, 1, c.p);
					Effects.apply(t, Fx.VULNERABLE, 160, 0.15, c.p);
					t.addEffect(new MobEffectInstance(MobEffects.WITHER, 160, 0), c.p);
					c.line(ParticleTypes.SOUL, c.eye(), c.center(t), 0.4);
					c.sound(SoundEvents.WITHER_AMBIENT, 0.5f, 1.5f);
				});
		add(RpgClass.FAUCHEUR, LEVEL_CONTROL, "voile_des_ames", "Voile des âmes", 20, 30,
				"Les alliés à 8 blocs reçoivent un voile qui absorbe 8 PV (15 s). Accroupi : dépense tes âmes pour +4 PV chacune.", c -> {
					int souls = c.consumeSoulsIfCrouching();
					int amp = Math.min(4, 1 + souls);
					for (ServerPlayer a : c.allies(c.feet(), 8)) {
						a.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 300, amp, false, true, true));
						c.burst(ParticleTypes.SOUL_FIRE_FLAME, a.position().add(0, 1, 0), 14, 0.4, 0.03);
					}
					c.sound(SoundEvents.SOUL_ESCAPE, 1f, 0.8f);
				});

		// ---------------- Invocateur : rassemble et purifie.
		add(RpgClass.INVOCATEUR, LEVEL_SUPPORT, "cercle_de_rappel", "Cercle de rappel", 25, 60,
				"Rappelle près de toi les alliés à 40 blocs et leur donne un esprit qui absorbe le prochain coup.", c -> {
					Vec3 at = c.feet();
					for (ServerPlayer a : c.allies(at, 40)) {
						if (a != c.p) {
							c.burst(ParticleTypes.PORTAL, a.position().add(0, 1, 0), 30, 0.3, 0.4);
							a.teleportTo(at.x + (a.getRandom().nextDouble() - 0.5) * 2, at.y, at.z + (a.getRandom().nextDouble() - 0.5) * 2);
							a.resetFallDistance();
						}
						Effects.apply(a, Fx.SPIRIT_GUARD, 400);
					}
					c.ring(teal, at.add(0, 0.2, 0), 3, 30);
					c.sound(SoundEvents.EVOKER_PREPARE_WOLOLO, 1f, 1.2f);
				});
		add(RpgClass.INVOCATEUR, LEVEL_CONTROL, "totem_de_purification", "Totem de purification", 20, 25,
				"Un totem 8 s : chaque seconde, purifie et soigne un peu les alliés à 6 blocs.", c -> {
					Vec3 at = c.feet();
					zone(c, at, Items.TOTEM_OF_UNDYING, 1.4f, 160, i -> {
						if (i % 2 != 0) return;
						c.ring(teal, at.add(0, 0.3, 0), 6, 24);
						for (ServerPlayer a : c.allies(at, 6)) {
							cleanse(a);
							c.heal(a, a.getMaxHealth() * 0.03f);
						}
					});
					c.sound(SoundEvents.BEACON_ACTIVATE, 1f, 1.4f);
				});

		// ---------------- Mécanicien : gadgets.
		add(RpgClass.MECANICIEN, LEVEL_SUPPORT, "balise_de_reparation", "Balise de réparation", 20, 30,
				"Une balise 10 s : les alliés à 6 blocs regagnent 2 % de PV par seconde et subissent 10 % de dégâts en moins.", c -> {
					Vec3 at = c.feet();
					zone(c, at, Items.BEACON, 0.8f, 200, i -> {
						c.ring(new DustParticleOptions(0x5DADE2, 1.2f), at.add(0, 0.3, 0), 6, 24);
						for (ServerPlayer a : c.allies(at, 6)) {
							Effects.apply(a, Fx.DAMAGE_REDUCTION, 15, 0.10, c.p);
							if (i % 2 == 0) c.heal(a, a.getMaxHealth() * 0.02f);
						}
					});
					c.sound(SoundEvents.IRON_GOLEM_REPAIR, 1f, 1.2f);
				});
		add(RpgClass.MECANICIEN, LEVEL_CONTROL, "tremplin", "Tremplin", 15, 20,
				"Pose un tremplin 10 s : toi et tes alliés qui marchent dessus êtes projetés en l'air (sans dégâts de chute).", c -> {
					Vec3 at = c.feet();
					zone(c, at, Items.SLIME_BLOCK, 0.9f, 200, i -> {
						for (ServerPlayer a : c.allies(at, 1.4)) {
							if (!a.onGround()) continue;
							Caster.setVelocity(a, new Vec3(a.getDeltaMovement().x, 1.6, a.getDeltaMovement().z));
							a.resetFallDistance();
							Effects.apply(a, Fx.NO_FALL, 200);
							c.burst(ParticleTypes.ITEM_SLIME, at.add(0, 0.5, 0), 10, 0.4, 0.1);
							c.soundAt(at, SoundEvents.PISTON_EXTEND, 0.8f, 1.4f);
						}
					});
					c.sound(SoundEvents.PISTON_EXTEND, 1f, 0.9f);
				});
	}
}
