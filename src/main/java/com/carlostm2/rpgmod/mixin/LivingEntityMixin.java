package com.carlostm2.rpgmod.mixin;

import com.carlostm2.rpgmod.spell.DamageHooks;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Enveloppe LivingEntity.hurtServer (appelé après le calcul de difficulté des joueurs) :
 * le coup peut être annulé (parade, esquive…) ou son montant modifié (bonus, réductions).
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
	@WrapMethod(method = "hurtServer")
	private boolean rpgmod$hurtServer(ServerLevel level, DamageSource source, float amount, Operation<Boolean> original) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (DamageHooks.cancels(self, level, source, amount)) return false;
		return original.call(level, source, DamageHooks.scale(self, level, source, amount));
	}
}
