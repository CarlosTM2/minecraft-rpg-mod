package com.carlostm2.rpgmod.spell;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.rpg.RpgClass;
import com.carlostm2.rpgmod.rpg.RpgData;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Passifs de classe et bonus de dégâts. */
public final class Passives {
	private static final Identifier COMBO_SPEED = RpgMod.id("moine_combo_speed");
	private static final Map<UUID, Long> LAST_COMBO_HIT = new HashMap<>();
	private static final Map<UUID, UUID> PREY_TARGET = new HashMap<>();
	private static final Map<UUID, Integer> PREY_COUNT = new HashMap<>();
	private static final Map<UUID, Integer> GEAR = new HashMap<>();

	private Passives() {
	}

	private static RpgClass classOf(ServerPlayer p) {
		return RpgAttachments.get(p).clazz().orElse(null);
	}

	/** Bonus de dégâts d'un joueur sur une cible (appelé pour tous ses coups, armes et sorts). */
	public static float attackBonus(ServerPlayer p, LivingEntity victim, DamageSource src, float amount) {
		RpgData d = RpgAttachments.get(p);
		RpgClass c = d.clazz().orElse(null);
		boolean summon = Caster.SUMMON_DAMAGE.get();
		boolean spell = Caster.SPELL_DAMAGE.get();
		boolean melee = !spell && src.getDirectEntity() == p;

		float mult = 1f + (float) (Effects.value(p, Fx.DAMAGE_BUFF) + Effects.value(p, Fx.DAMAGE_BUFF_2)
				+ Effects.value(p, Fx.MILLE_TECHNIQUES)
				// Sans-Classe, talent Polyvalence : +5 % par classe maîtrisée (max +25 %).
				+ (com.carlostm2.rpgmod.rpg.Talents.keystone(p, com.carlostm2.rpgmod.rpg.RpgClass.SANS_CLASSE)
						? 0.05 * Math.min(5, com.carlostm2.rpgmod.rpg.SansClasse.masteredCount(p)) : 0));

		if (c == RpgClass.FAUCHEUR) mult += 0.02f * SpellEngine.spells(p).resource();

		if (c == RpgClass.CHASSEUR && !summon) {
			UUID last = PREY_TARGET.get(p.getUUID());
			int n = victim.getUUID().equals(last) ? PREY_COUNT.getOrDefault(p.getUUID(), 0) + 1 : 1;
			PREY_TARGET.put(p.getUUID(), victim.getUUID());
			PREY_COUNT.put(p.getUUID(), n);
			if (n % 4 == 0) {
				mult += 0.5f;
				p.level().sendParticles(ParticleTypes.ENCHANTED_HIT, victim.getX(), victim.getY() + victim.getBbHeight(), victim.getZ(), 10, 0.3, 0.3, 0.3, 0.1);
			}
		}

		if (c == RpgClass.LANCIER && melee) {
			double reach = p.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE);
			if (p.distanceTo(victim) >= reach - 1.5) mult += 0.10f;
		}

		if (c == RpgClass.MOINE && !summon) addCombo(p);

		// Reliques offensives
		if (com.carlostm2.rpgmod.item.Relics.has(p, com.carlostm2.rpgmod.item.Relics.Relic.COURONNE_FLETRIE))
			victim.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WITHER, 60, 0), p);
		if (com.carlostm2.rpgmod.item.Relics.has(p, com.carlostm2.rpgmod.item.Relics.Relic.BRAISE_ETERNELLE)) victim.igniteForSeconds(3f);
		if (com.carlostm2.rpgmod.item.Relics.has(p, com.carlostm2.rpgmod.item.Relics.Relic.CROC_DU_YETI))
			victim.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, 40, 1), p);
		if (com.carlostm2.rpgmod.item.Relics.has(p, com.carlostm2.rpgmod.item.Relics.Relic.AMULETTE_DES_DUNES))
			p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SPEED, 60, 0, false, false, true));
		if (com.carlostm2.rpgmod.item.Relics.has(p, com.carlostm2.rpgmod.item.Relics.Relic.DENT_DE_GOULE)) p.heal(1f);
		if (com.carlostm2.rpgmod.item.Relics.has(p, com.carlostm2.rpgmod.item.Relics.Relic.COEUR_DE_L_ENGLOUTISSEUR)) p.heal(2f);
		if (com.carlostm2.rpgmod.item.Relics.has(p, com.carlostm2.rpgmod.item.Relics.Relic.LARME_DU_ROI_DES_OMBRES))
			victim.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.BLINDNESS, 20, 0), p);
		if (victim instanceof com.carlostm2.rpgmod.mob.Bosses.Boss && com.carlostm2.rpgmod.item.Relics.has(p, com.carlostm2.rpgmod.item.Relics.Relic.OEIL_DE_L_ARCHONTE)) mult += 0.20f;

		if (melee && Effects.has(p, Fx.POISON_BLADES)) {
			victim.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 200, 0), p);
		}

		// Critiques : Chance, Œil du faucon, passif du Voleur, critique garanti.
		double crit = 0.002 * com.carlostm2.rpgmod.rpg.Stats.total(p, com.carlostm2.rpgmod.rpg.Stat.CHANCE)
				+ 0.003 * com.carlostm2.rpgmod.rpg.Stats.total(p, com.carlostm2.rpgmod.rpg.Stat.DEXTERITE) + Effects.value(p, Fx.CRIT_BUFF);
		if (c == RpgClass.VOLEUR && Effects.isControlled(victim)) crit += 0.15;
		if (com.carlostm2.rpgmod.item.Equipment.fullSet(p, com.carlostm2.rpgmod.item.ArmorSet.OMBRE)) crit += 0.10;
		crit += com.carlostm2.rpgmod.item.Equipment.setEffect(p, com.carlostm2.rpgmod.item.ArmorSet.Effect.CRIT) / 100.0;
		crit += Math.min(40, com.carlostm2.rpgmod.rpg.ElementStats.gear(p, com.carlostm2.rpgmod.item.ItemProfiles.CRITIQUE)) / 100.0;
		com.carlostm2.rpgmod.item.WeaponKind weapon = com.carlostm2.rpgmod.item.Gear.mainKind(p);
		if (weapon == com.carlostm2.rpgmod.item.WeaponKind.KATANA && melee) crit += 0.10;
		if (weapon == com.carlostm2.rpgmod.item.WeaponKind.RAPIERE && melee) crit += 0.12;
		if (weapon == com.carlostm2.rpgmod.item.WeaponKind.CIMETERRE && melee) crit += 0.08;
		// Trident : critique plus fréquent contre une cible mouillée (eau ou pluie).
		if (weapon == com.carlostm2.rpgmod.item.WeaponKind.TRIDENT && melee && victim.isInWaterOrRain()) crit += 0.15;
		// Fléau : chaque coup ralentit la cible 2 s.
		if (weapon == com.carlostm2.rpgmod.item.WeaponKind.FLEAU && melee)
			victim.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, 40, 0));
		// Hache : chaque coup réduit un peu l'armure (la cible prend 10 % de plus pendant 3 s).
		if (weapon == com.carlostm2.rpgmod.item.WeaponKind.HACHE && melee) Effects.apply(victim, Fx.VULNERABLE, 60, 0.10, p);
		// Hallebarde : frappe en zone (50 % des dégâts autour de la cible).
		if (weapon == com.carlostm2.rpgmod.item.WeaponKind.HALLEBARDE && melee) {
			float splash = amount * 0.5f;
			Tasks.later(1, () -> {
				for (LivingEntity e : new Caster(p, null).enemiesAround(victim.position().add(0, 0.5, 0), 1.8)) {
					if (e != victim) {
						e.damageCooldownTime = 0;
						Caster.SPELL_DAMAGE.set(true); // pas de nouvelle éclaboussure
						try {
							e.hurtServer(p.level(), p.damageSources().playerAttack(p), splash);
						} finally {
							Caster.SPELL_DAMAGE.set(false);
						}
					}
				}
			});
		}
		boolean isCrit = Effects.has(p, Fx.NEXT_CRIT) || p.getRandom().nextDouble() < crit;
		if (Effects.has(p, Fx.NEXT_CRIT)) Effects.remove(p, Fx.NEXT_CRIT);
		if (isCrit) {
			mult *= 1.5f + 0.005f * com.carlostm2.rpgmod.rpg.Stats.total(p, com.carlostm2.rpgmod.rpg.Stat.DEXTERITE);
			if (com.carlostm2.rpgmod.item.Relics.has(p, com.carlostm2.rpgmod.item.Relics.Relic.LARME_DU_NEANT)) mult *= 1.25f;
			p.level().sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY() + victim.getBbHeight() * 0.7, victim.getZ(), 12, 0.3, 0.3, 0.3, 0.2);
		}
		return amount * mult;
	}

	/** Réduction des dégâts du passif du Gardien : jusqu'à 30 % sous 20 % de PV. */
	public static float gardienReduction(ServerPlayer p) {
		if (classOf(p) != RpgClass.GARDIEN) return 0;
		float missing = 1f - p.getHealth() / p.getMaxHealth();
		return 0.3f * Math.max(0, Math.min(1, missing / 0.8f));
	}

	/** Passif du Mage : chaque sort qui touche rend 2 % du mana. */
	public static void onSpellHit(Caster c, LivingEntity target) {
		if (c.spell.clazz() == RpgClass.MAGE && c.spell.magic()) c.restoreMana(com.carlostm2.rpgmod.rpg.Stats.maxMana(c.p) * 0.02f);
	}

	private static void addCombo(ServerPlayer p) {
		SpellData sd = SpellEngine.spells(p);
		int combo = Math.min(10, sd.resource() + 1);
		if (combo != sd.resource()) SpellEngine.setSpells(p, sd.withResource(combo));
		LAST_COMBO_HIT.put(p.getUUID(), Effects.now());
		setComboSpeed(p, combo);
	}

	private static void setComboSpeed(ServerPlayer p, int combo) {
		AttributeInstance inst = p.getAttribute(Attributes.ATTACK_SPEED);
		if (inst == null) return;
		if (combo <= 0) inst.removeModifier(COMBO_SPEED);
		else inst.addOrUpdateTransientModifier(new AttributeModifier(COMBO_SPEED, 0.02 * combo, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
	}

	public static void onKill(ServerPlayer killer, LivingEntity victim) {
		RpgClass c = classOf(killer);
		if (c == RpgClass.FAUCHEUR && !Caster.SUMMON_DAMAGE.get()) {
			SpellData sd = SpellEngine.spells(killer);
			if (sd.resource() < 10) SpellEngine.setSpells(killer, sd.withResource(sd.resource() + 1));
			killer.level().sendParticles(ParticleTypes.SOUL, victim.getX(), victim.getY() + 1, victim.getZ(), 6, 0.2, 0.4, 0.2, 0.02);
		}
		if (c == RpgClass.INVOCATEUR) {
			for (Constructs.Construct s : Constructs.owned(killer.getUUID(), "spirit")) s.life += 40;
		}
		Effects.Entry mark = Effects.get(victim, Fx.MARKED);
		if (mark != null && mark.source() == killer) SpellEngine.resetLongestCooldown(killer);
	}

	/** Appelé à chaque tick serveur. */
	public static void tick(MinecraftServer server) {
		long now = Effects.now();
		boolean second = now % 20 == 0;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			RpgClass c = classOf(p);
			// L'arme en main a changé : on recalcule les stats.
			if (now % 10 == 0) {
				int key = gearKey(p);
				Integer old = GEAR.put(p.getUUID(), key);
				if (old == null || old != key) com.carlostm2.rpgmod.rpg.StatEffects.apply(p);
			}
			if (c == RpgClass.MOINE) {
				Long last = LAST_COMBO_HIT.get(p.getUUID());
				if (last != null && now - last > (com.carlostm2.rpgmod.item.Gear.holds(p, com.carlostm2.rpgmod.item.WeaponKind.GANTELETS) ? 100 : 60)) {
					LAST_COMBO_HIT.remove(p.getUUID());
					SpellEngine.setSpells(p, SpellEngine.spells(p).withResource(0));
					setComboSpeed(p, 0);
				}
			}
			if (now % 60 == 0 && p.isAlive() && p.getHealth() < p.getMaxHealth()
					&& com.carlostm2.rpgmod.item.Equipment.fullSet(p, com.carlostm2.rpgmod.item.ArmorSet.PELERIN)) {
				p.heal(1f);
			}
			if (second && c == RpgClass.GUERRIER && p.isAlive() && p.getHealth() < p.getMaxHealth()) {
				int n = Math.min(5, new Caster(p, null).enemiesAround(p.position(), 6).size());
				if (n > 0) p.heal(0.25f * n);
			}
			if (p.onGround() && Effects.has(p, Fx.NO_FALL) && Effects.get(p, Fx.NO_FALL).end() - now < 95) {
				Effects.remove(p, Fx.NO_FALL);
			}
		}
	}

	/** Empreinte de tout l'équipement porté : si elle change, on recalcule les stats. */
	private static int gearKey(ServerPlayer p) {
		int h = 1;
		for (net.minecraft.world.item.ItemStack st : new net.minecraft.world.item.ItemStack[]{p.getMainHandItem(), p.getOffhandItem(),
				p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD), p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST),
				p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.LEGS), p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.FEET)}) {
			h = 31 * h + java.util.Objects.hash(st.getItem(), st.get(com.carlostm2.rpgmod.item.RpgItems.DATA));
		}
		for (net.minecraft.world.item.ItemStack st : com.carlostm2.rpgmod.item.Equipment.jewels(p).slots()) {
			h = 31 * h + java.util.Objects.hash(st.getItem(), st.get(com.carlostm2.rpgmod.item.RpgItems.DATA));
		}
		return h;
	}

	public static void forget(ServerPlayer p) {
		LAST_COMBO_HIT.remove(p.getUUID());
		PREY_TARGET.remove(p.getUUID());
		PREY_COUNT.remove(p.getUUID());
		GEAR.remove(p.getUUID());
		BasicAttacks.forget(p);
	}
}
