package com.carlostm2.rpgmod.mob;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;

/** Les monstres du mod. Ils reprennent le comportement d'un monstre vanilla, avec leur apparence et leurs pouvoirs. */
public final class Mobs {
	private Mobs() {
	}

	/** Zombie du mod : ne se noie pas en zombie aquatique. */
	public abstract static class RpgZombie extends Zombie implements RpgMob {
		protected RpgZombie(EntityType<? extends Zombie> type, Level level) {
			super(type, level);
		}

		@Override
		protected boolean convertsInWater() {
			return false;
		}
	}

	// ---------------------------------------------------------------- palier 2

	public static class GouleDesMarais extends RpgZombie {
		public GouleDesMarais(EntityType<? extends Zombie> type, Level level) {
			super(type, level);
		}

		@Override
		public void onHit(LivingEntity target) {
			RpgMob.effect(target, MobEffects.POISON, 80, 0);
		}

		@Override
		public void loot(RandomSource r, Consumer<ItemStack> drop) {
			RpgMob.some(r, drop, Items.ROTTEN_FLESH, 0, 2);
			RpgMob.chance(r, drop, Items.SLIME_BALL, 0.3f);
		}
	}

	public static class BrigandDesSteppes extends Skeleton implements RpgMob {
		public BrigandDesSteppes(EntityType<? extends Skeleton> type, Level level) {
			super(type, level);
		}

		@Override
		public void loot(RandomSource r, Consumer<ItemStack> drop) {
			RpgMob.some(r, drop, Items.BONE, 0, 2);
			RpgMob.some(r, drop, Items.ARROW, 0, 3);
			RpgMob.chance(r, drop, Items.LEATHER, 0.3f);
		}
	}

	public static class AraigneeTisseuse extends Spider implements RpgMob {
		public AraigneeTisseuse(EntityType<? extends Spider> type, Level level) {
			super(type, level);
		}

		@Override
		public void onHit(LivingEntity target) {
			RpgMob.effect(target, MobEffects.SLOWNESS, 60, 1);
		}

		@Override
		public void loot(RandomSource r, Consumer<ItemStack> drop) {
			RpgMob.some(r, drop, Items.STRING, 1, 3);
			RpgMob.chance(r, drop, Items.SPIDER_EYE, 0.4f);
			RpgMob.chance(r, drop, Items.COBWEB, 0.1f);
		}
	}

	public static class ChampignonExplosif extends Creeper implements RpgMob {
		public ChampignonExplosif(EntityType<? extends Creeper> type, Level level) {
			super(type, level);
		}

		@Override
		public void loot(RandomSource r, Consumer<ItemStack> drop) {
			RpgMob.some(r, drop, Items.GUNPOWDER, 1, 2);
			RpgMob.chance(r, drop, Items.RED_MUSHROOM, 0.5f);
		}
	}

	// ---------------------------------------------------------------- palier 3

	/** Rapide, et bondit sur sa cible. */
	public static class RodeurDeJungle extends RpgZombie {
		private int leapCooldown = 60;

		public RodeurDeJungle(EntityType<? extends Zombie> type, Level level) {
			super(type, level);
		}

		@Override
		public void tick() {
			super.tick();
			if (level().isClientSide() || --leapCooldown > 0) return;
			LivingEntity t = getTarget();
			if (t == null || !onGround()) return;
			double d = distanceTo(t);
			if (d < 4 || d > 10) return;
			Vec3 to = t.position().subtract(position()).normalize();
			setDeltaMovement(to.x * 1.1, 0.5, to.z * 1.1);
			needsSync = true;
			leapCooldown = 80;
			level().playSound(null, getX(), getY(), getZ(), SoundEvents.GOAT_LONG_JUMP, SoundSource.HOSTILE, 1f, 1.2f);
		}

		@Override
		public void loot(RandomSource r, Consumer<ItemStack> drop) {
			RpgMob.some(r, drop, Items.ROTTEN_FLESH, 0, 2);
			RpgMob.chance(r, drop, Items.LEATHER, 0.5f);
			RpgMob.chance(r, drop, Items.COCOA_BEANS, 0.3f);
		}
	}

	/** Ses flèches empoisonnent. */
	public static class ArcherSylvestre extends Skeleton implements RpgMob {
		public ArcherSylvestre(EntityType<? extends Skeleton> type, Level level) {
			super(type, level);
		}

		@Override
		public void onHit(LivingEntity target) {
			RpgMob.effect(target, MobEffects.POISON, 60, 0);
		}

		@Override
		public void loot(RandomSource r, Consumer<ItemStack> drop) {
			RpgMob.some(r, drop, Items.BONE, 0, 2);
			RpgMob.some(r, drop, Items.ARROW, 1, 4);
		}
	}

	/** Mini-boss : géant de la forêt sombre, frappe le sol autour de lui. */
	public static class AncienForetSombre extends RpgZombie {
		private int slam = 100;

		public AncienForetSombre(EntityType<? extends Zombie> type, Level level) {
			super(type, level);
		}

		@Override
		protected boolean isSunSensitive() {
			return false;
		}

		@Override
		public boolean isBaby() {
			return false;
		}

		@Override
		public void tick() {
			super.tick();
			if (!(level() instanceof ServerLevel sl) || --slam > 0) return;
			LivingEntity t = getTarget();
			if (t == null || distanceTo(t) > 6) return;
			slam = 120;
			float dmg = (float) getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) * 0.8f;
			for (Player p : sl.getEntitiesOfClass(Player.class, getBoundingBox().inflate(4.5))) {
				p.hurtServer(sl, damageSources().mobAttack(this), dmg);
				Vec3 push = p.position().subtract(position()).normalize().scale(1.2);
				p.setDeltaMovement(push.x, 0.6, push.z);
				p.needsSync = true;
				if (p instanceof net.minecraft.server.level.ServerPlayer sp) com.carlostm2.rpgmod.spell.Caster.setVelocity(sp, p.getDeltaMovement());
			}
			sl.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.2, getZ(), 6, 2, 0.1, 2, 0);
			sl.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.5f, 0.6f);
		}

		@Override
		public void loot(RandomSource r, Consumer<ItemStack> drop) {
			RpgMob.some(r, drop, com.carlostm2.rpgmod.item.Economy.ARGENT, 1, 3);
			RpgMob.some(r, drop, Items.OAK_SAPLING, 1, 2);
			RpgMob.chance(r, drop, Items.GOLDEN_APPLE, 0.5f);
		}
	}

	// ---------------------------------------------------------------- palier 4

	/** Insensible au soleil, donne faim. */
	public static class MomieDesSables extends RpgZombie {
		public MomieDesSables(EntityType<? extends Zombie> type, Level level) {
			super(type, level);
		}

		@Override
		protected boolean isSunSensitive() {
			return false;
		}

		@Override
		public void onHit(LivingEntity target) {
			RpgMob.effect(target, MobEffects.HUNGER, 140, 1);
		}

		@Override
		public void loot(RandomSource r, Consumer<ItemStack> drop) {
			RpgMob.some(r, drop, Items.ROTTEN_FLESH, 0, 2);
			RpgMob.some(r, drop, Items.PAPER, 0, 2);
			RpgMob.chance(r, drop, Items.GOLD_NUGGET, 0.4f);
		}
	}

	/** Ses flèches glacent. */
	public static class SpectreDeGivre extends Skeleton implements RpgMob {
		public SpectreDeGivre(EntityType<? extends Skeleton> type, Level level) {
			super(type, level);
		}

		@Override
		public void onHit(LivingEntity target) {
			RpgMob.effect(target, MobEffects.SLOWNESS, 80, 2);
			target.setTicksFrozen(Math.min(300, target.getTicksFrozen() + 80));
		}

		@Override
		public void loot(RandomSource r, Consumer<ItemStack> drop) {
			RpgMob.some(r, drop, Items.BONE, 0, 2);
			RpgMob.some(r, drop, Items.ARROW, 0, 3);
			RpgMob.chance(r, drop, Items.ICE, 0.3f);
		}
	}

	// ---------------------------------------------------------------- palier 5

	/** Géant des montagnes : ses coups envoient voler. */
	public static class Yeti extends RpgZombie {
		public Yeti(EntityType<? extends Zombie> type, Level level) {
			super(type, level);
		}

		@Override
		protected boolean isSunSensitive() {
			return false;
		}

		@Override
		public boolean isBaby() {
			return false;
		}

		@Override
		public void onHit(LivingEntity target) {
			Vec3 push = target.position().subtract(position()).normalize().scale(1.4);
			target.setDeltaMovement(push.x, 0.5, push.z);
			if (target instanceof net.minecraft.server.level.ServerPlayer sp) com.carlostm2.rpgmod.spell.Caster.setVelocity(sp, target.getDeltaMovement());
		}

		@Override
		public void loot(RandomSource r, Consumer<ItemStack> drop) {
			RpgMob.some(r, drop, Items.LEATHER, 1, 3);
			RpgMob.some(r, drop, Items.SNOWBALL, 1, 4);
			RpgMob.chance(r, drop, Items.STRING, 0.5f);
		}
	}
}
