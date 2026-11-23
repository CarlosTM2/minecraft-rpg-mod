package com.carlostm2.rpgmod.item;

import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.rpg.RpgClass;
import com.carlostm2.rpgmod.spell.Caster;
import com.carlostm2.rpgmod.spell.Constructs;
import com.carlostm2.rpgmod.spell.Spell;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Pistolet à engrenages du Mécanicien : clic droit pour tirer (dégâts modestes, à distance). */
public class PistolItem extends Item {
	private static final Spell SHOT = new Spell("mecanicien/tir", "Tir", RpgClass.MECANICIEN, 1, false, 0, 0, 3, false,
			"Tir du pistolet à engrenages.", c -> Spell.Result.CAST);

	public PistolItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer sp) {
			if (RpgAttachments.get(sp).clazz().orElse(null) != RpgClass.MECANICIEN) return InteractionResult.PASS;
			Caster c = new Caster(sp, SHOT);
			Constructs.Projectile p = new Constructs.Projectile(c, c.eye().subtract(0, 0.15, 0), c.look().scale(2.5), 24,
					ParticleTypes.SMOKE, (cc, self, e) -> {
				cc.damage(e, 1f);
				return true;
			});
			p.particleCount = 1;
			p.withModel(c, com.carlostm2.rpgmod.item.FxItems.BALLE, 0.6f, false);
			Constructs.add(p);
			c.sound(SoundEvents.DISPENSER_LAUNCH, 0.7f, 1.8f);
		}
		return InteractionResult.SUCCESS;
	}
}
