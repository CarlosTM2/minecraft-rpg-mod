package com.carlostm2.rpgmod.mob;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Corps invisible d'une tourelle du Mécanicien : il a des PV, les monstres l'attaquent et peuvent la casser.
 * Le modèle visible reste celui de la tourelle (objets 3D). Les joueurs ne peuvent pas la blesser.
 */
public class TurretEntity extends Mob {
	public TurretEntity(EntityType<? extends Mob> type, Level level) {
		super(type, level);
		setNoAi(true);
		setNoGravity(true);
		setSilent(true);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.getEntity() instanceof Player || source.getEntity() instanceof TurretEntity) return false;
		boolean hit = super.hurtServer(level, source, amount);
		if (hit) level.sendParticles(ParticleTypes.CRIT, getX(), getY() + 0.8, getZ(), 8, 0.3, 0.3, 0.3, 0.1);
		return hit;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}
}
