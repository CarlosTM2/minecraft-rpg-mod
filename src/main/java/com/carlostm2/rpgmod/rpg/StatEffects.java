package com.carlostm2.rpgmod.rpg;

import com.carlostm2.rpgmod.RpgMod;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Traduit les stats et la classe en modificateurs d'attributs vanilla. */
public final class StatEffects {
	private static final Identifier HEALTH = RpgMod.id("stat_health");
	private static final Identifier DAMAGE = RpgMod.id("stat_damage");
	private static final Identifier ATTACK_SPEED = RpgMod.id("stat_attack_speed");
	private static final Identifier SPEED = RpgMod.id("stat_speed");
	private static final Identifier LUCK = RpgMod.id("stat_luck");
	private static final Identifier REACH = RpgMod.id("lancier_reach");

	private StatEffects() {
	}

	public static void apply(ServerPlayer player) {
		RpgData d = RpgAttachments.get(player);
		double classHealth = d.clazz().map(c -> c.bonusHealth).orElse(0.0);
		double classDamage = d.clazz().map(c -> c.bonusDamage).orElse(0.0);
		double extraSpeed = 0;
		// Deuxième classe (niveau 150) : la moitié de ses bonus.
		RpgClass second = RpgAttachments.secondClass(player).orElse(null);
		if (second != null) {
			classHealth += second.bonusHealth / 2;
			classDamage += second.bonusDamage / 2;
		}
		// Éveil ou Maîtrise (niveau 200).
		Awakening aw = RpgAttachments.awakening(player).orElse(null);
		if (aw != null) {
			classHealth += aw.bonusHealth;
			classDamage += aw.bonusDamage;
			extraSpeed += aw.speed;
		} else if (RpgAttachments.mastery(player)) {
			classHealth += Awakening.MASTERY_HEALTH;
			classDamage += Awakening.MASTERY_DAMAGE;
			extraSpeed += Awakening.MASTERY_SPEED;
		}

		set(player, Attributes.MAX_HEALTH, HEALTH, classHealth + 0.5 * Stats.total(player, Stat.VITALITE), AttributeModifier.Operation.ADD_VALUE);
		// Une seule stat de dégâts : celle de l'élément choisi (Force avant le niveau 50), pour l'arme comme pour les sorts.
		set(player, Attributes.ATTACK_DAMAGE, DAMAGE, classDamage + 0.01 * Stats.total(player, RpgAttachments.element(player).map(e -> e.affinity).orElse(Stat.FORCE)), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		set(player, Attributes.ATTACK_SPEED, ATTACK_SPEED, 0.005 * Stats.total(player, Stat.AGILITE), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		double setSpeed = com.carlostm2.rpgmod.item.Equipment.fullSet(player, com.carlostm2.rpgmod.item.ArmorSet.VAGABOND) ? 0.10 : 0;
		setSpeed += com.carlostm2.rpgmod.item.Equipment.setEffect(player, com.carlostm2.rpgmod.item.ArmorSet.Effect.VITESSE) / 100.0;
		set(player, Attributes.MOVEMENT_SPEED, SPEED, 0.003 * Stats.total(player, Stat.AGILITE) + setSpeed + extraSpeed, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		set(player, Attributes.LUCK, LUCK, 0.05 * Stats.total(player, Stat.CHANCE), AttributeModifier.Operation.ADD_VALUE);
		// Passif Allonge du Lancier : +1 bloc de portée.
		set(player, Attributes.ENTITY_INTERACTION_RANGE, REACH, d.clazz().orElse(null) == RpgClass.LANCIER ? 1 : 0, AttributeModifier.Operation.ADD_VALUE);

		if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
	}

	private static void set(ServerPlayer player, Holder<Attribute> attribute, Identifier id, double value, AttributeModifier.Operation op) {
		AttributeInstance inst = player.getAttribute(attribute);
		if (inst == null) return;
		if (value == 0) {
			inst.removeModifier(id);
		} else {
			inst.addOrUpdateTransientModifier(new AttributeModifier(id, value, op));
		}
	}
}
