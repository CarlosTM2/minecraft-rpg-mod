package com.carlostm2.rpgmod.mixin;

import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.rpg.RpgClass;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Le Chasseur n'a pas besoin de flèches, comme sur Wynncraft : son arc et son arbalète tirent toujours.
 * Minecraft choisit d'abord les munitions du joueur (flèches à effet comprises) ; la flèche gratuite ne sert
 * que s'il n'en a aucune.
 */
@Mixin(Player.class)
public abstract class PlayerMixin {
	@Inject(method = "getProjectile", at = @At("RETURN"), cancellable = true)
	private void rpgmod$infiniteArrows(ItemStack weapon, CallbackInfoReturnable<ItemStack> cir) {
		if (!cir.getReturnValue().isEmpty()) return;
		Player self = (Player) (Object) this;
		if ((weapon.is(Items.BOW) || weapon.is(Items.CROSSBOW))
				&& RpgAttachments.get(self).clazz().orElse(null) == RpgClass.CHASSEUR) {
			cir.setReturnValue(new ItemStack(Items.ARROW));
		}
	}
}
