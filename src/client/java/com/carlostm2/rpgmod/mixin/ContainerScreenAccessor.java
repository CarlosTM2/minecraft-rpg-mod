package com.carlostm2.rpgmod.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Position du panneau d'inventaire (elle bouge quand le livre de recettes s'ouvre). */
@Mixin(AbstractContainerScreen.class)
public interface ContainerScreenAccessor {
	@Accessor("leftPos")
	int rpgmod$left();

	@Accessor("topPos")
	int rpgmod$top();
}
