package com.carlostm2.rpgmod.spell;

import com.carlostm2.rpgmod.item.FxItems;
import com.carlostm2.rpgmod.item.Gear;
import com.carlostm2.rpgmod.item.WeaponKind;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.rpg.RpgClass;
import com.carlostm2.rpgmod.rpg.Stat;
import com.carlostm2.rpgmod.rpg.Stats;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Attaques de base à distance, comme sur Wynncraft : le bâton et le grimoire du Mage tirent au clic gauche. */
public final class BasicAttacks {
	private static final Spell BOLT = new Spell("mage/attaque", "Attaque", RpgClass.MAGE, 1, false, 0, 0, 1, true,
			"Attaque de base du bâton.", c -> Spell.Result.CAST);
	private static final DustParticleOptions ARCANE = new DustParticleOptions(0x9B59B6, 0.9f);
	private static final Map<UUID, Long> NEXT = new HashMap<>();

	private BasicAttacks() {
	}

	public static boolean isRangedWeapon(WeaponKind k) {
		return k == WeaponKind.BATON_MAGE || k == WeaponKind.GRIMOIRE;
	}

	public static void attack(ServerPlayer p) {
		if (!p.isAlive() || RpgAttachments.get(p).clazz().orElse(null) != RpgClass.MAGE) return;
		WeaponKind k = Gear.mainKind(p);
		if (!isRangedWeapon(k)) return;
		long now = p.level().getGameTime();
		if (NEXT.getOrDefault(p.getUUID(), 0L) > now) return;
		double speed = Math.max(0.5, p.getAttributeValue(Attributes.ATTACK_SPEED));
		NEXT.put(p.getUUID(), now + Math.max(6, Math.round(20 / speed)));

		// Dégâts = dégâts de l'arme, renforcés par l'Intelligence.
		float dmg = (float) p.getAttributeValue(Attributes.ATTACK_DAMAGE) * (1f + 0.01f * Stats.total(p, SpellMath.spellStat(p, null)));
		Caster c = new Caster(p, BOLT);
		Constructs.Projectile bolt = new Constructs.Projectile(c, c.eye().subtract(0, 0.2, 0), c.look().scale(2.2), 24, ARCANE,
				(cc, self, e) -> {
					cc.damageRaw(e, dmg);
					return true;
				});
		bolt.particleCount = 1;
		bolt.withModel(c, FxItems.ORBE_ARCANIQUE, 0.3f, false);
		if (bolt.model != null) bolt.model.glow();
		Constructs.add(bolt);
		c.sound(SoundEvents.ILLUSIONER_CAST_SPELL, 0.4f, 2f);
	}

	public static void forget(ServerPlayer p) {
		NEXT.remove(p.getUUID());
	}
}
