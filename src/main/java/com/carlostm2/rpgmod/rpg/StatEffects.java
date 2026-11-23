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

		set(player, Attributes.MAX_HEALTH, HEALTH, classHealth + 0.5 * d.vitalite(), AttributeModifier.Operation.ADD_VALUE);
		set(player, Attributes.ATTACK_DAMAGE, DAMAGE, classDamage + 0.01 * d.force(), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		set(player, Attributes.ATTACK_SPEED, ATTACK_SPEED, 0.005 * d.agilite(), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		set(player, Attributes.MOVEMENT_SPEED, SPEED, 0.003 * d.agilite(), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		set(player, Attributes.LUCK, LUCK, 0.05 * d.chance(), AttributeModifier.Operation.ADD_VALUE);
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
