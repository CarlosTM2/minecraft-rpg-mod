package com.carlostm2.rpgmod.mixin;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Accès aux réglages privés des textes flottants (chiffres de dégâts). */
@Mixin(Display.TextDisplay.class)
public interface TextDisplayAccessor {
	@Invoker("setText")
	void rpgmod$setText(Component text);

	@Invoker("setBackgroundColor")
	void rpgmod$setBackgroundColor(int argb);

	@Invoker("setFlags")
	void rpgmod$setFlags(byte flags);
}
