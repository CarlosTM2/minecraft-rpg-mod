package com.carlostm2.rpgmod.mixin;

import com.mojang.math.Transformation;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Accès aux réglages privés des entités d'affichage (utilisées pour matérialiser les sorts). */
@Mixin(Display.class)
public interface DisplayAccessor {
	@Invoker("setTransformation")
	void rpgmod$setTransformation(Transformation t);

	@Invoker("setTransformationInterpolationDuration")
	void rpgmod$setTransformationInterpolationDuration(int ticks);

	@Invoker("setTransformationInterpolationDelay")
	void rpgmod$setTransformationInterpolationDelay(int ticks);

	@Invoker("setPosRotInterpolationDuration")
	void rpgmod$setPosRotInterpolationDuration(int ticks);

	@Invoker("setBillboardConstraints")
	void rpgmod$setBillboardConstraints(Display.BillboardConstraints c);

	@Invoker("setBrightnessOverride")
	void rpgmod$setBrightnessOverride(Brightness b);

	@Invoker("setViewRange")
	void rpgmod$setViewRange(float range);
}
