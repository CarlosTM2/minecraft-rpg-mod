package com.carlostm2.rpgmod.spell;

import com.carlostm2.rpgmod.mixin.DisplayAccessor;
import com.carlostm2.rpgmod.mixin.TextDisplayAccessor;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Chiffres de dégâts flottants (texte qui monte au-dessus de la cible puis disparaît). Côté serveur seulement : ce sont des
 * entités d'affichage de texte vanilla, visibles par tous les joueurs proches.
 */
public final class FloatingText {
	/** Pas plus d'un chiffre toutes les 2 ticks par cible (dégâts sur la durée, rafales). */
	private static final Map<UUID, long[]> SLOTS = new HashMap<>();
	public static int shown;

	private FloatingText() {
	}

	public static void damage(ServerLevel level, LivingEntity victim, Component text) {
		long now = level.getGameTime();
		// Au plus 3 chiffres par cible toutes les 2 ticks, empilés (coup d'arme + sort dans le même instant).
		long[] st = SLOTS.computeIfAbsent(victim.getUUID(), k -> new long[]{-10, 0});
		if (now - st[0] >= 2) {
			st[0] = now;
			st[1] = 0;
		}
		if (st[1] >= 3) return;
		int stack = (int) st[1]++;
		if (SLOTS.size() > 512) SLOTS.clear();
		var r = victim.getRandom();
		Vec3 at = new Vec3(victim.getX() + (r.nextDouble() - 0.5) * 0.8, victim.getY() + victim.getBbHeight() + 0.2 + stack * 0.3,
				victim.getZ() + (r.nextDouble() - 0.5) * 0.8);
		show(level, at, text, 18);
	}

	/** Un texte qui monte doucement pendant {@code ticks}. */
	public static void show(ServerLevel level, Vec3 at, Component text, int ticks) {
		Display.TextDisplay d = EntityTypes.TEXT_DISPLAY.create(level, EntitySpawnReason.TRIGGERED);
		if (d == null) return;
		d.setPos(at.x, at.y, at.z);
		d.addTag(Visual.TAG);
		TextDisplayAccessor t = (TextDisplayAccessor) d;
		t.rpgmod$setText(text);
		t.rpgmod$setBackgroundColor(0);
		t.rpgmod$setFlags((byte) 1); // ombre
		DisplayAccessor acc = (DisplayAccessor) d;
		acc.rpgmod$setBillboardConstraints(Display.BillboardConstraints.CENTER);
		acc.rpgmod$setPosRotInterpolationDuration(3);
		acc.rpgmod$setViewRange(0.6f);
		// Un peu plus grand que le texte de base, pour rester lisible en combat.
		acc.rpgmod$setTransformation(new com.mojang.math.Transformation(new org.joml.Vector3f(), new org.joml.Quaternionf(),
				new org.joml.Vector3f(1.4f, 1.4f, 1.4f), new org.joml.Quaternionf()));
		Visual.track(d, true);
		level.addFreshEntity(d);
		shown++;
		Tasks.repeat(2, ticks / 2, i -> {
			if (d.isRemoved()) return false;
			if (i >= ticks / 2 - 1) {
				Visual.track(d, false);
				d.discard();
				return false;
			}
			d.teleportTo(d.getX(), d.getY() + 0.09, d.getZ());
			return true;
		});
	}
}
