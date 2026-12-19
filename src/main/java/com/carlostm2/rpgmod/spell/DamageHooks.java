package com.carlostm2.rpgmod.spell;

import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.rpg.RpgData;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Modifie tous les dégâts reçus par une créature (appelé par le mixin de LivingEntity.hurtServer). */
public final class DamageHooks {
	private static final ThreadLocal<Integer> DEPTH = ThreadLocal.withInitial(() -> 0);

	private DamageHooks() {
	}

	public static boolean reentering() {
		return DEPTH.get() > 0;
	}

	private static LivingEntity attackerOf(LivingEntity victim, DamageSource src) {
		Entity attackerEntity = src.getEntity();
		return attackerEntity instanceof LivingEntity l && l != victim ? l : null;
	}

	/** Le coup est-il annulé (parade, esquive, invulnérabilité, protection) ? */
	public static boolean cancels(LivingEntity victim, ServerLevel level, DamageSource src, float amount) {
		LivingEntity attacker = attackerOf(victim, src);
		if (src.is(DamageTypeTags.IS_FALL) && Effects.has(victim, Fx.NO_FALL)) return true;
		if (Effects.has(victim, Fx.INVULNERABLE)) return true;
		if (victim.entityTags().contains("rpgmod_label")) return true; // étiquettes flottantes (panneaux, coffres)
		if (attacker != null && Effects.has(attacker, Fx.STUN)) return true;

		if (attacker != null) {
			if (Effects.has(victim, Fx.PARRY)) {
				Effects.Entry parry = Effects.get(victim, Fx.PARRY);
				level.sendParticles(ParticleTypes.ENCHANTED_HIT, victim.getX(), victim.getY() + 1.2, victim.getZ(), 10, 0.4, 0.4, 0.4, 0.1);
				if (victim instanceof ServerPlayer sp && parry.value() > 0) {
					float counter = (float) parry.value();
					Tasks.later(1, () -> {
						if (attacker.isAlive()) {
							attacker.damageCooldownTime = 0;
							attacker.hurtServer(level, sp.damageSources().playerAttack(sp), counter);
						}
					});
				}
				return true;
			}
			if (Effects.has(victim, Fx.DODGE_NEXT)) {
				Effects.remove(victim, Fx.DODGE_NEXT);
				level.sendParticles(ParticleTypes.CLOUD, victim.getX(), victim.getY() + 0.5, victim.getZ(), 8, 0.3, 0.2, 0.3, 0.02);
				return true;
			}
			if (Effects.has(victim, Fx.SPIRIT_GUARD)) {
				Effects.remove(victim, Fx.SPIRIT_GUARD);
				level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, victim.getX(), victim.getY() + 1, victim.getZ(), 20, 0.4, 0.5, 0.4, 0.2);
				return true;
			}
			Effects.Entry prot = Effects.get(victim, Fx.PROTECTED_BY);
			if (prot != null && prot.source() instanceof ServerPlayer guard && guard != victim && guard.isAlive()
					&& guard.distanceTo(victim) < 12 && DEPTH.get() < 2) {
				level.sendParticles(ParticleTypes.ENCHANT, victim.getX(), victim.getY() + 1, victim.getZ(), 10, 0.3, 0.5, 0.3, 0.5);
				DEPTH.set(DEPTH.get() + 1);
				try {
					guard.hurtServer(level, src, amount);
				} finally {
					DEPTH.set(DEPTH.get() - 1);
				}
				return true;
			}
		}
		return false;
	}

	/** Montant final des dégâts (bonus de l'attaquant, réductions de la victime). */
	private static final java.util.Map<java.util.UUID, Long> RELIC_HEAL = new java.util.HashMap<>();

	/** Ce que le coup en cours a d'élémentaire, pour le chiffre flottant. */
	private record HitInfo(com.carlostm2.rpgmod.rpg.Element element, float wheel) {
	}

	private static final ThreadLocal<HitInfo> HIT = new ThreadLocal<>();

	public static float scale(LivingEntity victim, ServerLevel level, DamageSource src, float amount) {
		HIT.remove();
		float out = scaleInner(victim, level, src, amount);
		LivingEntity attacker = attackerOf(victim, src);
		// Duels : dégâts entre joueurs réduits de moitié (pas de mort en un sort).
		if (attacker instanceof ServerPlayer ap && victim instanceof ServerPlayer && com.carlostm2.rpgmod.social.Duels.opponents(ap, victim))
			out *= com.carlostm2.rpgmod.social.Duels.PVP_DAMAGE;
		if (attacker instanceof ServerPlayer && out >= 0.5f && victim.isAlive() && !(victim instanceof ServerPlayer)) {
			HitInfo h = HIT.get();
			net.minecraft.network.chat.MutableComponent txt = net.minecraft.network.chat.Component.literal(
					out >= 100 ? String.valueOf(Math.round(out)) : String.format("%.1f", out));
			int color = h != null && h.element() != null ? h.element().color : 0xFFFFFF;
			txt = txt.withStyle(s -> s.withColor(color));
			if (h != null && h.wheel() > 1f) txt.append(net.minecraft.network.chat.Component.literal(" FAIBLE !").withStyle(s -> s.withColor(0xF4D03F).withBold(true)));
			else if (h != null && h.wheel() < 1f) txt.append(net.minecraft.network.chat.Component.literal(" résiste").withStyle(s -> s.withColor(0x95A5A6)));
			com.carlostm2.rpgmod.spell.FloatingText.damage(level, victim, txt);
		}
		HIT.remove();
		return out;
	}

	private static float scaleInner(LivingEntity victim, ServerLevel level, DamageSource src, float amount) {
		LivingEntity attacker = attackerOf(victim, src);
		float out = amount;
		// Endurance : monstres dont les PV dépassent le plafond de Minecraft (1024).
		for (String t : victim.entityTags()) {
			if (t.startsWith("rpgmod_endurance_")) {
				try {
					out /= Math.max(1f, Integer.parseInt(t.substring(17)) / 10f);
				} catch (NumberFormatException ignored) {
				}
			}
		}
		out /= com.carlostm2.rpgmod.world.MobLevels.endurance(victim);
		if (attacker instanceof com.carlostm2.rpgmod.mob.RpgMob rm && out > 0) rm.onHit(victim);
		if (attacker instanceof ServerPlayer sp && RpgAttachments.get(sp).hasClass()) {
			// Dégâts d'arme en fourchette (-15 % à +15 %), comme sur Wynncraft.
			if (src.getDirectEntity() == sp) out *= 0.85f + sp.getRandom().nextFloat() * 0.3f;
			// Élément sur les coups de mêlée (une fois sur quatre).
			com.carlostm2.rpgmod.rpg.Element weaponEl = com.carlostm2.rpgmod.rpg.ElementStats.weaponElement(sp.getMainHandItem());
			if (src.getDirectEntity() == sp && !Caster.SPELL_DAMAGE.get() && !Elements.busy() && out > 0) {
				final float dealt = out;
				Tasks.later(0, () -> Elements.onHit(new Caster(sp, null), victim, dealt, true, weaponEl));
			}
			// Dégâts élémentaires : bonus de l'équipement, puis résistance (ou faiblesse) de la victime.
			com.carlostm2.rpgmod.rpg.Element el = Caster.SPELL_DAMAGE.get() || weaponEl == null
					? RpgAttachments.element(sp).orElse(weaponEl) : weaponEl;
			if (el != null && out > 0) {
				// Sorts et arme sont déjà multipliés par la stat effective de l'élément principal (SpellMath, attaque).
				// Une arme d'un autre élément frappe avec la stat effective de SON élément.
				if (!Caster.SPELL_DAMAGE.get() && weaponEl != null && weaponEl != RpgAttachments.element(sp).orElse(null))
					out *= com.carlostm2.rpgmod.rpg.ElementStats.scale(sp, weaponEl) / com.carlostm2.rpgmod.rpg.ElementStats.weaponScale(sp);
				out *= com.carlostm2.rpgmod.rpg.Talents.elemental(sp);
				// Cycle des éléments : +25 % contre l'élément faible, -20 % contre l'élément fort.
				float wheel = com.carlostm2.rpgmod.rpg.Element.wheel(el, com.carlostm2.rpgmod.rpg.ElementStats.elementOf(victim));
				out *= wheel;
				HIT.set(new HitInfo(el, wheel));
				out *= com.carlostm2.rpgmod.rpg.Fusion.damageMult(sp);
				int res = victim instanceof net.minecraft.world.entity.player.Player vp2
						? com.carlostm2.rpgmod.rpg.ElementStats.resist(vp2, el)
						: com.carlostm2.rpgmod.rpg.ElementStats.resOf(victim, el);
				out *= 1f - Math.max(-100, Math.min(80, res)) / 100f;
			}
			// Bouclier élémentaire (Sanctuaire des Éléments) : seul l'élément fort contre la nature du boss le perce.
			if (victim.entityTags().contains(com.carlostm2.rpgmod.raid.RaidInstance.SHIELD_TAG)) {
				var ve = com.carlostm2.rpgmod.rpg.ElementStats.elementOf(victim);
				if (el == null || ve == null || el.strongAgainst() != ve) out *= 0.1f;
			}
			out *= com.carlostm2.rpgmod.card.Cards.damageMultiplier(sp, victim.getType());
			out = Passives.attackBonus(sp, victim, src, out);
			out *= com.carlostm2.rpgmod.rpg.Talents.outgoing(sp, victim);
			float talentLeech = com.carlostm2.rpgmod.rpg.Talents.leech(sp) * out;
			if (talentLeech > 0) Tasks.later(0, () -> sp.heal(talentLeech));
			out = com.carlostm2.rpgmod.rpg.AwakeningPassives.outgoing(sp, victim, level, Caster.SPELL_DAMAGE.get(), out);
			com.carlostm2.rpgmod.item.ArmorSet whole = com.carlostm2.rpgmod.item.Equipment.completeSet(sp);
			if (whole != null) out *= 1f + whole.completeDamage() / 100f;
			out *= 1f + com.carlostm2.rpgmod.item.Equipment.setEffect(sp, com.carlostm2.rpgmod.item.ArmorSet.Effect.DEGATS) / 100f;
			int leechPct = com.carlostm2.rpgmod.item.Equipment.setEffect(sp, com.carlostm2.rpgmod.item.ArmorSet.Effect.VOL_DE_VIE);
			if (leechPct > 0 && out > 0) {
				float heal = out * leechPct / 100f;
				Tasks.later(0, () -> sp.heal(heal));
			}
			if (src.getDirectEntity() == sp && com.carlostm2.rpgmod.item.Equipment.fullSet(sp, com.carlostm2.rpgmod.item.ArmorSet.DRAGON)) out *= 1.1f;
			if (com.carlostm2.rpgmod.item.Equipment.fullSet(sp, com.carlostm2.rpgmod.item.ArmorSet.ABYSSE) && out > 0) {
				float leech = out * 0.05f;
				Tasks.later(0, () -> sp.heal(leech));
			}
		}

		// Attaque élémentaire d'un monstre contre un joueur : réduite par sa résistance.
		if (attacker != null && !(attacker instanceof ServerPlayer) && victim instanceof ServerPlayer target && out > 0) {
			com.carlostm2.rpgmod.rpg.Element mobEl = com.carlostm2.rpgmod.rpg.ElementStats.attackOf(attacker);
			if (mobEl != null) {
				out *= 1f - Math.max(-100, Math.min(80, com.carlostm2.rpgmod.rpg.ElementStats.resist(target, mobEl))) / 100f;
				out *= com.carlostm2.rpgmod.rpg.Element.wheel(mobEl, RpgAttachments.element(target).orElse(null));
			}
			// Renvoi de dégâts (équipement) : une part revient à l'attaquant, en dégâts magiques (pas de boucle).
			int renvoi = Math.min(50, com.carlostm2.rpgmod.rpg.ElementStats.gear(target, com.carlostm2.rpgmod.item.ItemProfiles.RENVOI));
			if (renvoi > 0 && attacker.isAlive()) {
				final float back = out * renvoi / 100f;
				final LivingEntity a2 = attacker;
				Tasks.later(0, () -> { if (a2.isAlive()) a2.hurtServer(level, level.damageSources().magic(), back); });
			}
		}

		out *= 1f + (float) Effects.value(victim, Fx.VULNERABLE);

		if (attacker != null && Effects.has(victim, Fx.FRONT_GUARD)) {
			Vec3 toAttacker = attacker.position().subtract(victim.position());
			Vec3 flat = new Vec3(toAttacker.x, 0, toAttacker.z);
			Vec3 look = victim.getLookAngle();
			Vec3 flatLook = new Vec3(look.x, 0, look.z);
			if (flat.lengthSqr() > 1e-4 && flatLook.lengthSqr() > 1e-4 && flat.normalize().dot(flatLook.normalize()) > 0.2) {
				boolean shieldVsProjectile = src.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile
						&& victim instanceof ServerPlayer sp && com.carlostm2.rpgmod.item.Gear.holds(sp, com.carlostm2.rpgmod.item.WeaponKind.BOUCLIER);
				out *= shieldVsProjectile ? 0f : 0.5f;
			}
		}

		out *= 1f - (float) Math.min(0.9, Effects.value(victim, Fx.DAMAGE_REDUCTION));

		if (victim instanceof ServerPlayer vpTitle && out > 0) {
			float after = vpTitle.getHealth() - out;
			if (after > 0 && after < vpTitle.getMaxHealth() * 0.05f) com.carlostm2.rpgmod.title.Titles.count(vpTitle, "survie", 1);
		}
		if (victim instanceof ServerPlayer vp) {
			// Reliques : Boussole du Vide (pas de dégâts de chute), Cœur du Crépuscule (soin de secours).
			if (src.is(net.minecraft.world.damagesource.DamageTypes.FALL) && com.carlostm2.rpgmod.item.Relics.has(vp, com.carlostm2.rpgmod.item.Relics.Relic.BOUSSOLE_DU_VIDE)) return 0;
			if (src.is(net.minecraft.tags.DamageTypeTags.IS_FIRE) && com.carlostm2.rpgmod.item.Relics.has(vp, com.carlostm2.rpgmod.item.Relics.Relic.BRAISE_ETERNELLE)) return 0;
			if (com.carlostm2.rpgmod.item.Relics.has(vp, com.carlostm2.rpgmod.item.Relics.Relic.ECAILLE_DU_DRAGON)) out *= 0.85f;
			if (com.carlostm2.rpgmod.item.Relics.has(vp, com.carlostm2.rpgmod.item.Relics.Relic.COEUR_DU_COLOSSE)) out *= 0.90f;
			if (com.carlostm2.rpgmod.item.Relics.has(vp, com.carlostm2.rpgmod.item.Relics.Relic.COEUR_DE_L_ENGLOUTISSEUR)) out *= 0.88f;
			if (src.is(net.minecraft.world.damagesource.DamageTypes.FALL) && com.carlostm2.rpgmod.item.Relics.has(vp, com.carlostm2.rpgmod.item.Relics.Relic.PLUME_DES_CIEUX)) out *= 0.5f;
			if (out > 0 && vp.getHealth() - out < vp.getMaxHealth() * 0.3f && com.carlostm2.rpgmod.item.Relics.has(vp, com.carlostm2.rpgmod.item.Relics.Relic.COEUR_DU_CREPUSCULE)) {
				long now = level.getGameTime();
				Long last = RELIC_HEAL.get(vp.getUUID());
				if (last == null || now - last >= 2400) {
					RELIC_HEAL.put(vp.getUUID(), now);
					vp.heal(vp.getMaxHealth() * 0.3f);
					level.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, vp.getX(), vp.getY() + 1, vp.getZ(), 30, 0.5, 0.8, 0.5, 0.05);
					vp.sendOverlayMessage(net.minecraft.network.chat.Component.literal("☀ Le Cœur du Crépuscule bat pour toi").withStyle(net.minecraft.ChatFormatting.GOLD));
				}
			}
			out *= 1f - Passives.gardienReduction(vp);
			out *= com.carlostm2.rpgmod.rpg.Talents.incoming(vp);
			out = com.carlostm2.rpgmod.rpg.AwakeningPassives.incoming(vp, attacker, level, src, out);
			if (com.carlostm2.rpgmod.item.Equipment.fullSet(vp, com.carlostm2.rpgmod.item.ArmorSet.CHEVALIER)) out *= 0.9f;
			com.carlostm2.rpgmod.item.ArmorSet wholeV = com.carlostm2.rpgmod.item.Equipment.completeSet(vp);
			if (wholeV != null) out *= 1f - wholeV.completeDefense() / 100f;
			out *= 1f - Math.min(50, com.carlostm2.rpgmod.item.Equipment.setEffect(vp, com.carlostm2.rpgmod.item.ArmorSet.Effect.DEFENSE)) / 100f;
			if (Effects.has(vp, Fx.MANA_SHIELD) && out > 0) {
				RpgData d = RpgAttachments.get(vp);
				float absorbed = Math.min(out, d.mana());
				if (absorbed > 0) {
					RpgAttachments.set(vp, d.withMana(d.mana() - absorbed));
					out -= absorbed;
					level.sendParticles(ParticleTypes.ENCHANT, vp.getX(), vp.getY() + 1, vp.getZ(), 12, 0.4, 0.6, 0.4, 0.4);
				}
				if (RpgAttachments.get(vp).mana() <= 0) Effects.remove(vp, Fx.MANA_SHIELD);
			}
		}

		if (attacker != null && Effects.has(victim, Fx.REFLECT) && out > 0) {
			float reflected = out * 0.3f;
			LivingEntity v = victim;
			Tasks.later(1, () -> {
				if (attacker.isAlive()) attacker.hurtServer(level, v.damageSources().thorns(v), reflected);
			});
		}

		if (attacker instanceof ServerPlayer sp && Effects.has(sp, Fx.TEMPLE) && out > 0) {
			float heal = out * 0.3f;
			for (ServerPlayer ally : sp.level().players()) {
				if (ally.isAlive() && ally.distanceTo(sp) <= 8) ally.heal(heal);
			}
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, sp.getX(), sp.getY() + 1, sp.getZ(), 6, 1.5, 0.5, 1.5, 0);
		}

		return Math.max(0, out);
	}
}
