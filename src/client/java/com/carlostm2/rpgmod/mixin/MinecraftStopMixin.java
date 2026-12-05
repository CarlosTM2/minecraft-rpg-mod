package com.carlostm2.rpgmod.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Test du client : retarde l'arrêt demandé par l'outil de CI tant que les captures ne sont pas finies. */
@Mixin(Minecraft.class)
public abstract class MinecraftStopMixin {
	@Inject(method = "stop", at = @At("HEAD"), cancellable = true, require = 0)
	private void rpgmod$delayStop(CallbackInfo ci) {
		if (com.carlostm2.rpgmod.client.ClientSelfTest.holdStop()) ci.cancel();
	}
}
