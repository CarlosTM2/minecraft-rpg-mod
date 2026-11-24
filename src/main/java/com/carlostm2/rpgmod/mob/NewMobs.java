package com.carlostm2.rpgmod.mob;

import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.entity.monster.illager.Evoker;
import net.minecraft.world.entity.monster.illager.Vindicator;
import net.minecraft.world.entity.monster.spider.CaveSpider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;

/** Monstres ajoutés en v2 : ils reprennent des modèles vanilla variés (illageois, sorcière, ravageur…). */
public final class NewMobs {
	private NewMobs() {
	}

	/** Chevalier déchu : ancien soldat d'Aldoria, hache à la main, ses coups affaiblissent. */
	public static class ChevalierDechu extends Vindicator implements RpgMob {
		public ChevalierDechu(EntityType<? extends Vindicator> type, Level level) {
			super(type, level);
		}

		@Override
		public void onHit(LivingEntity target) {
			RpgMob.effect(target, MobEffects.WEAKNESS, 80, 0);
		}

		@Override
		public void loot(RandomSource r, Consumer<ItemStack> drop) {
			RpgMob.some(r, drop, Items.IRON_NUGGET, 1, 4);
			RpgMob.chance(r, drop, Items.IRON_INGOT, 0.2f);
		}
	}

	/** Cultiste du Néant : invoque des esprits et des crocs, comme un évocateur. */
	public static class CultisteDuNeant extends Evoker implements RpgMob {
		public CultisteDuNeant(EntityType<? extends Evoker> type, Level level) {
			super(type, level);
		}

		@Override
		public void onHit(LivingEntity target) {
			RpgMob.effect(target, MobEffects.DARKNESS, 60, 0);
		}

		@Override
		public void loot(RandomSource r, Consumer<ItemStack> drop) {
			RpgMob.some(r, drop, Items.AMETHYST_SHARD, 0, 2);
			RpgMob.chance(r, drop, Items.ENDER_PEARL, 0.15f);
		}
	}

	/** Sorcière des marais : potions, et elle empoisonne au contact. */
	public static class SorciereDesMarais extends Witch implements RpgMob {
		public SorciereDesMarais(EntityType<? extends Witch> type, Level level) {
			super(type, level);
		}

		@Override
		public void onHit(LivingEntity target) {
			RpgMob.effect(target, MobEffects.POISON, 80, 0);
		}

		@Override
		public void loot(RandomSource r, Consumer<ItemStack> drop) {
			RpgMob.some(r, drop, Items.REDSTONE, 0, 2);
			RpgMob.some(r, drop, Items.GLOWSTONE_DUST, 0, 2);
			RpgMob.chance(r, drop, Items.GLASS_BOTTLE, 0.4f);
		}
	}

	/** Bête des badlands : charge et projette. */
	public static class BeteDesBadlands extends Ravager implements RpgMob {
		public BeteDesBadlands(EntityType<? extends Ravager> type, Level level) {
			super(type, level);
		}

		@Override
		public void onHit(LivingEntity target) {
			Vec3 push = target.position().subtract(position()).normalize().scale(1.2);
			target.setDeltaMovement(push.x, 0.45, push.z);
			if (target instanceof net.minecraft.server.level.ServerPlayer sp) com.carlostm2.rpgmod.spell.Caster.setVelocity(sp, target.getDeltaMovement());
		}

		@Override
		public void loot(RandomSource r, Consumer<ItemStack> drop) {
			RpgMob.some(r, drop, Items.LEATHER, 2, 5);
			RpgMob.chance(r, drop, Items.SADDLE, 0.05f);
		}
	}

	/** Vase toxique : se divise en petites vases, empoisonne. */
	public static class VaseToxique extends Slime implements RpgMob {
		public VaseToxique(EntityType<? extends Slime> type, Level level) {
			super(type, level);
		}

		@Override
		public void onHit(LivingEntity target) {
			RpgMob.effect(target, MobEffects.POISON, 60, 0);
		}

		@Override
		public void loot(RandomSource r, Consumer<ItemStack> drop) {
			RpgMob.some(r, drop, Items.SLIME_BALL, 0, 2);
			RpgMob.chance(r, drop, Items.FERMENTED_SPIDER_EYE, 0.1f);
		}
	}

	/** Esprit de braise : boules de feu, enflamme au contact. */
	public static class EspritDeBraise extends Blaze implements RpgMob {
		public EspritDeBraise(EntityType<? extends Blaze> type, Level level) {
			super(type, level);
		}

		@Override
		public void onHit(LivingEntity target) {
			target.igniteForSeconds(3);
		}

		@Override
		public void loot(RandomSource r, Consumer<ItemStack> drop) {
			RpgMob.chance(r, drop, Items.BLAZE_POWDER, 0.5f);
			RpgMob.chance(r, drop, Items.BLAZE_ROD, 0.15f);
		}
	}

	/** Araignée des cavernes : petite, rapide, venimeuse. */
	public static class AraigneeDesCavernes extends CaveSpider implements RpgMob {
		public AraigneeDesCavernes(EntityType<? extends CaveSpider> type, Level level) {
			super(type, level);
		}

		@Override
		public void onHit(LivingEntity target) {
			RpgMob.effect(target, MobEffects.POISON, 100, 0);
		}

		@Override
		public void loot(RandomSource r, Consumer<ItemStack> drop) {
			RpgMob.some(r, drop, Items.STRING, 0, 2);
			RpgMob.chance(r, drop, Items.SPIDER_EYE, 0.3f);
		}
	}
}
