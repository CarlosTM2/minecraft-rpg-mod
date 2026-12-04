package com.carlostm2.rpgmod.mixin;

import com.carlostm2.rpgmod.item.Materials;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Métier de Pêcheur : une prise réussie (Minecraft renvoie 1) donne de l'XP et parfois des ingrédients. */
@Mixin(FishingHook.class)
public abstract class FishingHookMixin {
	@Inject(method = "retrieve", at = @At("RETURN"))
	private void rpgmod$fish(ItemStack rod, CallbackInfoReturnable<Integer> cir) {
		if (cir.getReturnValue() != 1) return;
		FishingHook self = (FishingHook) (Object) this;
		if (self.getPlayerOwner() instanceof ServerPlayer p) Materials.onFish(p, self.getX(), self.getY() + 0.3, self.getZ());
	}
}
