package com.carlostm2.rpgmod.spell.kit;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.carlostm2.rpgmod.rpg.Awakening;
import com.carlostm2.rpgmod.rpg.RpgClass;
import com.carlostm2.rpgmod.spell.Caster;
import com.carlostm2.rpgmod.spell.Effects;
import com.carlostm2.rpgmod.spell.Fx;
import com.carlostm2.rpgmod.spell.Spell;
import com.carlostm2.rpgmod.spell.Spells;
import com.carlostm2.rpgmod.spell.Tasks;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Deux sorts par Éveil caché (niveau 200), réservés à son porteur. Myriade peut aussi les choisir.
 * Ils n'apparaissent pas dans l'arbre de la classe de base.
 */
public final class HiddenSpells {
	/** id du sort → Éveil caché qui le débloque. */
	public static final Map<String, Awakening> OWNER = new HashMap<>();
	public static final int LEVEL = 200;

	private HiddenSpells() {
	}

	/** Sorts jamais listés dans un arbre (ex. ultime de Myriade). */
	public static final java.util.Set<String> EXCLUDED = new java.util.HashSet<>();

	public static boolean is(String id) {
		return OWNER.containsKey(id) || EXCLUDED.contains(id);
	}

	/** Le joueur a-t-il l'Éveil caché qui donne ce sort ? */
	public static boolean owns(Player p, Spell s) {
		Awakening a = OWNER.get(s.id());
		return a != null && com.carlostm2.rpgmod.rpg.RpgAttachments.awakening(p).orElse(null) == a;
	}

	public static List<Spell> of(RpgClass c) {
		return OWNER.keySet().stream().map(Spells::get).filter(s -> s != null && s.clazz() == c)
				.sorted(java.util.Comparator.comparing(Spell::id)).toList();
	}

	private static void add(Awakening a, String id, String name, int mana, double cd, float dmg, boolean magic, String desc, Spell.Action act) {
		Spell s = Spells.add(a.clazz, LEVEL, id, name, mana, cd, dmg, magic, desc, act);
		OWNER.put(s.id(), a);
	}

	private static LivingEntity target(Caster c, double r) {
		LivingEntity t = c.lookTarget(r);
		if (t != null) return t;
		var f = c.enemiesInFront(r, 0.5);
		return f.isEmpty() ? null : f.get(0);
	}

	/** Frappe en zone autour d'un point, avec un effet. */
	private static int area(Caster c, Vec3 at, double r, float mult, ParticleOptions fx, SoundEvent snd, java.util.function.Consumer<LivingEntity> extra) {
		int n = 0;
		for (LivingEntity e : c.enemiesAround(at, r)) {
			c.damage(e, mult);
			if (extra != null) extra.accept(e);
			n++;
		}
		c.ring(fx, at, r, 28);
		c.burst(fx, at, 30, r * 0.5, 0.05);
		c.soundAt(at, snd, 1f, 0.8f);
		return n;
	}

	/** Coups répétés sur une cible (dégâts sur la durée). */
	private static void hits(Caster c, LivingEntity t, float each, int count, ParticleOptions fx) {
		Tasks.repeat(20, count, i -> {
			if (!t.isAlive()) return false;
			c.damageRaw(t, each);
			c.burst(fx, c.center(t), 8, 0.3, 0.02);
			return true;
		});
	}

	private static Spell.Result single(Caster c, double r, float mult, ParticleOptions fx, SoundEvent snd, java.util.function.Consumer<LivingEntity> extra) {
		LivingEntity t = target(c, r);
		if (t == null) return Spell.Result.FAIL;
		c.damage(t, mult);
		if (extra != null) extra.accept(t);
		c.line(fx, c.eye(), c.center(t), 0.4);
		c.burst(fx, c.center(t), 25, 0.4, 0.05);
		c.soundAt(t.position(), snd, 1f, 1f);
		return Spell.Result.CAST;
	}

	public static void register() {
		// Bretteur dimensionnel
		add(Awakening.BRETTEUR_DIMENSIONNEL, "fente_dimensionnelle", "Fente dimensionnelle", 35, 14, 24, false,
				"Tranche l'espace devant toi : tous les ennemis sur 10 blocs sont frappés et ralentis.", c -> {
					var line = c.enemiesInLine(c.eye(), c.look(), 10, 1.6);
					if (line.isEmpty()) return Spell.Result.FAIL;
					for (LivingEntity e : line) {
						c.damage(e, 1f);
						c.slow(e, 60, 1);
					}
					c.line(ParticleTypes.REVERSE_PORTAL, c.eye(), c.eye().add(c.look().scale(10)), 0.3);
					c.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.5f);
					return Spell.Result.CAST;
				});
		add(Awakening.BRETTEUR_DIMENSIONNEL, "pas_du_neant", "Pas du néant", 25, 12, 16, false,
				"Traverse l'espace jusqu'à la cible et la frappe dans le dos.", c -> {
					LivingEntity t = target(c, 16);
					if (t == null) return Spell.Result.FAIL;
					Vec3 behind = t.position().subtract(t.getLookAngle().multiply(1.5, 0, 1.5));
					c.burst(ParticleTypes.PORTAL, c.center(c.p), 30, 0.4, 0.2);
					c.moveTo(behind);
					c.damage(t, 1.2f);
					c.soundAt(t.position(), SoundEvents.ENDERMAN_TELEPORT, 1f, 0.7f);
					return Spell.Result.CAST;
				});
		// Gardien de l'Abîme
		add(Awakening.GARDIEN_DE_L_ABIME, "bouclier_abyssal", "Bouclier abyssal", 30, 24, 0, true,
				"Le bouclier absorbe 40 % des dégâts pendant 8 s et renvoie 20 % aux attaquants.", (Spell.Simple) c -> {
					Effects.apply(c.p, Fx.DAMAGE_REDUCTION, 160, 0.4, c.p);
					Effects.apply(c.p, Fx.REFLECT, 160, 0.2, c.p);
					c.ring(ParticleTypes.SQUID_INK, c.feet().add(0, 1, 0), 1.5, 30);
					c.sound(SoundEvents.CONDUIT_ACTIVATE, 1f, 0.6f);
				});
		add(Awakening.GARDIEN_DE_L_ABIME, "gouffre", "Gouffre", 40, 18, 14, true,
				"Ouvre l'Abîme sous tes pieds : attire et immobilise les ennemis proches.", c ->
						area(c, c.feet(), 6, 1f, ParticleTypes.SQUID_INK, SoundEvents.WARDEN_SONIC_BOOM, e -> {
							c.push(e, c.feet(), -0.8, 0);
							c.stun(e, 30);
						}) > 0 ? Spell.Result.CAST : Spell.Result.FAIL);
		// Ombrelame
		add(Awakening.OMBRELAME, "lames_d_ombre", "Lames d'ombre", 25, 10, 9, false,
				"Trois lames d'ombre transpercent la cible, puis elle saigne 4 s.", c ->
						single(c, 12, 1.5f, ParticleTypes.SMOKE, SoundEvents.TRIDENT_THROW.value(), t -> hits(c, t, c.power(0.3f), 4, ParticleTypes.SMOKE)));
		add(Awakening.OMBRELAME, "voile_noir", "Voile noir", 30, 22, 0, false,
				"Tu disparais dans l'ombre : 4 s invisible, ton prochain coup est critique.", (Spell.Simple) c -> {
					c.p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.INVISIBILITY, 80, 0, false, false));
					Effects.apply(c.p, Fx.NEXT_CRIT, 200, 1, c.p);
					c.burst(ParticleTypes.LARGE_SMOKE, c.center(c.p), 40, 0.5, 0.05);
					c.sound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 1f, 0.7f);
				});
		// Chronomancien
		add(Awakening.CHRONOMANCIEN, "retour_en_arriere", "Retour en arrière", 30, 30, 0, true,
				"Te ramène là où tu étais il y a 3 s, avec les PV que tu avais.", (Spell.Simple) c -> {
					Vec3 pos = c.p.position();
					float hp = c.p.getHealth();
					c.message("Le temps retient ta trace...");
					Tasks.later(60, () -> {
						if (!c.p.isAlive()) return;
						c.p.teleportTo(pos.x, pos.y, pos.z);
						if (c.p.getHealth() < hp) c.p.setHealth(hp);
						c.burst(ParticleTypes.REVERSE_PORTAL, c.center(c.p), 40, 0.5, 0.1);
						c.sound(SoundEvents.ENDERMAN_TELEPORT, 1f, 1.6f);
					});
				});
		add(Awakening.CHRONOMANCIEN, "bulle_temporelle", "Bulle temporelle", 35, 18, 10, true,
				"Fige le temps autour de la cible : ennemis étourdis 2 s.", c -> {
					LivingEntity t = target(c, 14);
					if (t == null) return Spell.Result.FAIL;
					return area(c, t.position(), 4, 1f, ParticleTypes.END_ROD, SoundEvents.BEACON_DEACTIVATE, e -> c.stun(e, 40)) > 0
							? Spell.Result.CAST : Spell.Result.FAIL;
				});
		// Martyr
		add(Awakening.MARTYR, "pacte_de_sang", "Pacte de sang", 0, 16, 0, true,
				"Sacrifie 20 % de tes PV : +35 % de dégâts pendant 10 s.", (Spell.Simple) c -> {
					c.p.setHealth(Math.max(1, c.p.getHealth() - c.p.getMaxHealth() * 0.2f));
					Effects.apply(c.p, Fx.DAMAGE_BUFF, 200, 0.35, c.p);
					c.burst(new net.minecraft.core.particles.DustParticleOptions(0x8B0000, 1.2f), c.center(c.p), 40, 0.5, 0.05);
					c.sound(SoundEvents.PLAYER_HURT, 1f, 0.6f);
				});
		add(Awakening.MARTYR, "sacrifice", "Sacrifice", 30, 25, 0, true,
				"Prend 30 % de tes PV pour soigner du double les alliés à 10 blocs.", (Spell.Simple) c -> {
					float cost = c.p.getMaxHealth() * 0.3f;
					c.p.setHealth(Math.max(1, c.p.getHealth() - cost));
					for (var a : c.allies(c.feet(), 10)) if (a != c.p) c.heal(a, cost * 2);
					c.ring(ParticleTypes.HEART, c.feet().add(0, 0.5, 0), 4, 24);
					c.sound(SoundEvents.TOTEM_USE, 0.6f, 1.2f);
				});
		// Élu d'Apollon
		add(Awakening.ELU_D_APOLLON, "fleche_solaire", "Flèche solaire", 30, 10, 22, false,
				"Flèche de soleil qui brûle la cible ; dégâts ×1,5 en plein jour.", c -> {
					boolean day = !c.level.isDarkOutside();
					return single(c, 32, day ? 1.5f : 1f, ParticleTypes.FLAME, SoundEvents.ARROW_SHOOT, t -> t.igniteForSeconds(4));
				});
		add(Awakening.ELU_D_APOLLON, "char_du_soleil", "Char du soleil", 45, 24, 16, false,
				"Une pluie de lumière s'abat autour de la cible pendant 3 s.", c -> {
					LivingEntity t = target(c, 24);
					if (t == null) return Spell.Result.FAIL;
					Vec3 at = t.position();
					Tasks.repeat(20, 3, i -> {
						area(c, at, 4.5, 0.6f, ParticleTypes.END_ROD, SoundEvents.BLAZE_SHOOT, e -> e.igniteForSeconds(2));
						return true;
					});
					return Spell.Result.CAST;
				});
		// Mage-lame
		add(Awakening.MAGE_LAME, "lame_runique", "Lame runique", 25, 8, 18, true,
				"Ton épée se charge de magie : frappe la cible et les ennemis autour.", c -> {
					LivingEntity t = target(c, 5);
					if (t == null) return Spell.Result.FAIL;
					return area(c, t.position(), 3, 1f, ParticleTypes.ENCHANT, SoundEvents.ENCHANTMENT_TABLE_USE, null) > 0 ? Spell.Result.CAST : Spell.Result.FAIL;
				});
		add(Awakening.MAGE_LAME, "garde_arcanique", "Garde arcanique", 30, 20, 0, true,
				"Bouclier de mana : 30 % de dégâts en moins et +20 % de dégâts pendant 8 s.", (Spell.Simple) c -> {
					Effects.apply(c.p, Fx.DAMAGE_REDUCTION, 160, 0.3, c.p);
					Effects.apply(c.p, Fx.DAMAGE_BUFF_2, 160, 0.2, c.p);
					c.ring(ParticleTypes.ENCHANT, c.feet().add(0, 1, 0), 1.4, 30);
					c.sound(SoundEvents.ILLUSIONER_CAST_SPELL, 1f, 1f);
				});
		// Mage du Vide
		add(Awakening.MAGE_DU_VIDE, "singularite", "Singularité", 45, 20, 20, true,
				"Un point de Vide aspire les ennemis puis explose.", c -> {
					LivingEntity t = target(c, 20);
					if (t == null) return Spell.Result.FAIL;
					Vec3 at = t.position();
					for (LivingEntity e : c.enemiesAround(at, 7)) c.push(e, at, -1.0, 0.1);
					Tasks.later(30, () -> area(c, at, 4, 1.4f, ParticleTypes.REVERSE_PORTAL, SoundEvents.GENERIC_EXPLODE.value(), null));
					return Spell.Result.CAST;
				});
		add(Awakening.MAGE_DU_VIDE, "rayon_du_neant", "Rayon du néant", 35, 12, 14, true,
				"Rayon qui traverse tout sur 18 blocs et affaiblit les cibles (+20 % de dégâts subis).", c -> {
					var line = c.enemiesInLine(c.eye(), c.look(), 18, 1.2);
					for (LivingEntity e : line) {
						c.damage(e, 1f);
						Effects.apply(e, Fx.VULNERABLE, 120, 0.2, c.p);
					}
					c.line(ParticleTypes.WITCH, c.eye(), c.eye().add(c.look().scale(18)), 0.3);
					c.sound(SoundEvents.BEACON_ACTIVATE, 1f, 0.5f);
					return line.isEmpty() ? Spell.Result.FAIL : Spell.Result.CAST;
				});
		// Élu de Poséidon
		add(Awakening.ELU_DE_POSEIDON, "raz_de_maree", "Raz-de-marée", 40, 18, 16, true,
				"Une vague repousse et ralentit tous les ennemis devant toi.", c -> {
					var front = c.enemiesInFront(9, 0.3);
					for (LivingEntity e : front) {
						c.damage(e, 1f);
						c.push(e, c.feet(), 1.4, 0.3);
						c.slow(e, 80, 2);
					}
					c.burst(ParticleTypes.SPLASH, c.feet().add(c.look().scale(3)), 80, 2, 0.3);
					c.sound(SoundEvents.GENERIC_SPLASH, 1f, 0.6f);
					return front.isEmpty() ? Spell.Result.FAIL : Spell.Result.CAST;
				});
		add(Awakening.ELU_DE_POSEIDON, "trident_des_abysses", "Trident des abysses", 30, 10, 22, false,
				"Lance un trident d'eau : gros dégâts, ×1,5 si la cible est mouillée.", c -> {
					LivingEntity t = target(c, 24);
					if (t == null) return Spell.Result.FAIL;
					return single(c, 24, t.isInWaterOrRain() ? 1.5f : 1f, ParticleTypes.BUBBLE, SoundEvents.TRIDENT_THROW.value(), null);
				});
		// Apôtre d'Hadès
		add(Awakening.APOTRE_D_HADES, "jugement_des_morts", "Jugement des morts", 40, 20, 18, true,
				"Exécute : dégâts ×2 sur les ennemis sous 30 % de PV autour de toi.", c ->
						area(c, c.feet(), 6, 1f, ParticleTypes.SOUL_FIRE_FLAME, SoundEvents.WITHER_SHOOT, e -> {
							if (e.getHealth() < e.getMaxHealth() * 0.3f) c.damage(e, 1f);
						}) > 0 ? Spell.Result.CAST : Spell.Result.FAIL);
		add(Awakening.APOTRE_D_HADES, "chaines_du_styx", "Chaînes du Styx", 30, 16, 10, true,
				"Enchaîne la cible 3 s ; tu récupères 30 % des dégâts infligés.", c -> {
					LivingEntity t = target(c, 14);
					if (t == null) return Spell.Result.FAIL;
					float before = t.getHealth();
					c.damage(t, 1f);
					c.stun(t, 60);
					c.heal(c.p, Math.max(0, before - t.getHealth()) * 0.3f);
					c.line(ParticleTypes.SOUL, c.center(c.p), c.center(t), 0.3);
					c.soundAt(t.position(), SoundEvents.CHAIN_PLACE, 1f, 0.5f);
					return Spell.Result.CAST;
				});
		// Invocateur du Vide
		add(Awakening.INVOCATEUR_DU_VIDE, "faille_a_tentacules", "Faille à tentacules", 40, 18, 8, true,
				"Une faille fouette les ennemis proches de la cible pendant 4 s.", c -> {
					LivingEntity t = target(c, 18);
					if (t == null) return Spell.Result.FAIL;
					Vec3 at = t.position();
					Tasks.repeat(20, 4, i -> {
						for (LivingEntity e : c.enemiesAround(at, 3.5)) c.summonDamage(e, 0.6f);
						c.burst(ParticleTypes.SQUID_INK, at.add(0, 1, 0), 20, 1.2, 0.05);
						return true;
					});
					c.soundAt(at, SoundEvents.WARDEN_EMERGE, 0.7f, 1.2f);
					return Spell.Result.CAST;
				});
		add(Awakening.INVOCATEUR_DU_VIDE, "oeil_flottant", "Œil flottant", 30, 14, 6, true,
				"Un œil du Vide tire un rayon sur l'ennemi le plus proche toutes les secondes, 6 s.", (Spell.Simple) c ->
						Tasks.repeat(20, 6, i -> {
							var near = c.enemiesAround(c.center(c.p), 14);
							if (near.isEmpty()) return true;
							LivingEntity e = near.get(0);
							c.summonDamage(e, 0.5f);
							c.line(ParticleTypes.WITCH, c.eye().add(0, 1, 0), c.center(e), 0.4);
							return true;
						}));
		// Forgeur d'automates
		add(Awakening.FORGEUR_D_AUTOMATES, "salve_mecanique", "Salve mécanique", 30, 10, 7, false,
				"Cinq tirs rapides sur l'ennemi visé.", c -> {
					LivingEntity t = target(c, 20);
					if (t == null) return Spell.Result.FAIL;
					Tasks.repeat(4, 5, i -> {
						if (!t.isAlive()) return false;
						c.damage(t, 0.45f);
						c.line(ParticleTypes.CRIT, c.eye(), c.center(t), 0.5);
						c.sound(SoundEvents.CROSSBOW_SHOOT, 0.6f, 1.6f);
						return true;
					});
					return Spell.Result.CAST;
				});
		add(Awakening.FORGEUR_D_AUTOMATES, "surcharge_du_mecha", "Surcharge du mécha", 35, 26, 0, false,
				"Ton armure mécanique s'emballe : +25 % de dégâts et 25 % de dégâts en moins, 8 s.", (Spell.Simple) c -> {
					Effects.apply(c.p, Fx.DAMAGE_BUFF_2, 160, 0.25, c.p);
					Effects.apply(c.p, Fx.DAMAGE_REDUCTION, 160, 0.25, c.p);
					c.burst(ParticleTypes.ELECTRIC_SPARK, c.center(c.p), 40, 0.6, 0.2);
					c.sound(SoundEvents.PISTON_EXTEND, 1f, 0.6f);
				});
	}
}
