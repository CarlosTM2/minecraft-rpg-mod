package com.carlostm2.rpgmod.mixin;

import com.carlostm2.rpgmod.client.SpellAnimations;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ajoute les animations de sorts à la pose du joueur. */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {
	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
	private void rpgmod$spellAnimation(AvatarRenderState state, CallbackInfo ci) {
		try {
			SpellAnimations.apply((PlayerModel) (Object) this, state.id);
		} catch (RuntimeException e) {
			// Une animation ratée ne doit jamais faire planter le rendu.
		}
	}
}
