package com.carlostm2.rpgmod.rpg;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

/**
 * Le passif de combat de chaque Éveil (et de la Maîtrise). Un Éveil ne se résume pas à des stats : il change la façon de
 * jouer (achever, encaisser, soigner, marquer…). Branché dans {@code DamageHooks.scale}.
 */
public final class AwakeningPassives {
	private AwakeningPassives() {
	}

	public enum Passive {
		COUP_DE_GRACE("Coup de grâce", "+35 % de dégâts sur les cibles sous 30 % de PV."),
		FUREUR("Fureur", "+1 % de dégâts par tranche de 2 % de PV perdus (jusqu'à +40 %)."),
		REMPART("Rempart", "Subit 15 % de dégâts en moins."),
		RIPOSTE("Riposte", "Renvoie 20 % des dégâts reçus au corps à corps."),
		IAI("Iai", "+30 % de dégâts sur une cible à PV pleins (le premier coup compte)."),
		ESQUIVE("Esquive", "12 % de chances d'esquiver complètement un coup."),
		CRITIQUE("Coup critique", "12 % de chances d'infliger ×1,6 dégâts."),
		VOL_DE_VIE("Soif", "Récupère 6 % des dégâts infligés en PV."),
		SOIN_DE_GROUPE("Aura de soin", "10 % des dégâts infligés soignent les alliés à 8 blocs."),
		ENTRAVE("Entrave", "Les coups ralentissent la cible 2 s."),
		MARQUE("Marque", "Les coups marquent la cible : +15 % de dégâts reçus de tous pendant 4 s."),
		ARCANES("Arcanes", "+18 % de dégâts des sorts."),
		BRULURE("Brûlure", "Les coups enflamment la cible 3 s et font +8 % de dégâts."),
		PORTEE("Portée", "+2 % de dégâts par bloc au-delà de 6 blocs (jusqu'à +35 %)."),
		MAITRISE("Maîtrise", "+8 % de dégâts infligés et 8 % de dégâts subis en moins.");

		public final String displayName, text;

		Passive(String n, String t) {
			displayName = n;
			text = t;
		}
	}

	public static Passive of(Awakening a) {
		return switch (a) {
			case CHEVALIER, PALADIN, INVOCATEUR_TELLURIQUE, GARDIEN_DE_L_ABIME -> Passive.REMPART;
			case SAMOURAI -> Passive.IAI;
			case BERSERKER, MARTYR -> Passive.FUREUR;
			case BRISEUR, HALLEBARDIER -> Passive.RIPOSTE;
			case ASSASSIN, BOURREAU, ARTILLEUR -> Passive.COUP_DE_GRACE;
			case NINJA, OMBRELAME, CHRONOMANCIEN -> Passive.ESQUIVE;
			case PIRATE, PUGILISTE, ARCHER, MITRAILLEUR, BRETTEUR_DIMENSIONNEL -> Passive.CRITIQUE;
			case PRETRE, GARDIEN_SYLVESTRE -> Passive.SOIN_DE_GROUPE;
			case BARDE, TEMPLIER, ENCHANTEUR -> Passive.ENTRAVE;
			case PISTEUR -> Passive.MARQUE;
			case ARCHIMAGE, ELEMENTALISTE, MAITRE_DES_TEMPETES, MAGE_DU_VIDE, INVOCATEUR_DU_VIDE, MAGE_LAME -> Passive.ARCANES;
			case CAVALIER_DRACONIQUE, DEMONISTE, ARTIFICIER, ELU_D_APOLLON -> Passive.BRULURE;
			case TIREUR_D_ELITE, JAVELINIER, ELU_DE_POSEIDON -> Passive.PORTEE;
			case MOISSONNEUR_D_AMES, VAMPIRE, APOTRE_D_HADES -> Passive.VOL_DE_VIE;
			case FORGEUR_D_AUTOMATES -> Passive.RIPOSTE;
		};
	}

	/** Passif actif du joueur (Éveil, Maîtrise ou rien). */
	public static Passive of(ServerPlayer p) {
		var a = RpgAttachments.awakening(p).orElse(null);
		if (a != null) return of(a);
		return RpgAttachments.mastery(p) ? Passive.MAITRISE : null;
	}

	/** Dégâts infligés par le joueur. */
	public static float outgoing(ServerPlayer sp, LivingEntity victim, ServerLevel level, boolean spell, float out) {
		Passive ps = of(sp);
		if (ps == null || out <= 0) return out;
		switch (ps) {
			case COUP_DE_GRACE -> {
				if (victim.getHealth() < victim.getMaxHealth() * 0.3f) out *= 1.35f;
			}
			case FUREUR -> out *= 1f + Math.min(0.4f, (1f - sp.getHealth() / sp.getMaxHealth()) / 2f);
			case IAI -> {
				if (victim.getHealth() >= victim.getMaxHealth() - 0.01f) out *= 1.3f;
			}
			case CRITIQUE -> {
				if (sp.getRandom().nextFloat() < 0.12f) {
					out *= 1.6f;
					level.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY() + victim.getBbHeight() * 0.6, victim.getZ(), 12, 0.3, 0.3, 0.3, 0.2);
				}
			}
			case VOL_DE_VIE -> {
				float heal = out * 0.06f;
				com.carlostm2.rpgmod.spell.Tasks.later(0, () -> sp.heal(heal));
			}
			case SOIN_DE_GROUPE -> {
				float heal = out * 0.10f;
				com.carlostm2.rpgmod.spell.Tasks.later(0, () -> {
					for (ServerPlayer ally : level.players()) if (ally.isAlive() && ally.distanceTo(sp) <= 8) ally.heal(heal);
				});
			}
			case ENTRAVE -> victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1), sp);
			case MARQUE -> com.carlostm2.rpgmod.spell.Effects.apply(victim, com.carlostm2.rpgmod.spell.Fx.VULNERABLE, 80, 0.15, sp);
			case ARCANES -> {
				if (spell) out *= 1.18f;
			}
			case BRULURE -> {
				victim.igniteForSeconds(3f);
				out *= 1.08f;
			}
			case PORTEE -> out *= 1f + Math.min(0.35f, Math.max(0f, (float) (sp.distanceTo(victim) - 6) * 0.02f));
			case MAITRISE -> out *= 1.08f;
			default -> {
			}
		}
		return out;
	}

	/** Dégâts reçus par le joueur. */
	public static float incoming(ServerPlayer vp, LivingEntity attacker, ServerLevel level, DamageSource src, float out) {
		Passive ps = of(vp);
		if (ps == null || out <= 0) return out;
		switch (ps) {
			case REMPART -> out *= 0.85f;
			case MAITRISE -> out *= 0.92f;
			case ESQUIVE -> {
				if (attacker != null && vp.getRandom().nextFloat() < 0.12f) {
					level.sendParticles(ParticleTypes.CLOUD, vp.getX(), vp.getY() + 1, vp.getZ(), 8, 0.3, 0.4, 0.3, 0.02);
					return 0f;
				}
			}
			case RIPOSTE -> {
				if (attacker != null && attacker.isAlive() && src.getDirectEntity() == attacker) {
					float back = out * 0.2f;
					com.carlostm2.rpgmod.spell.Tasks.later(1, () -> {
						if (attacker.isAlive()) attacker.hurtServer(level, vp.damageSources().thorns(vp), back);
					});
				}
			}
			default -> {
			}
		}
		return out;
	}
}
