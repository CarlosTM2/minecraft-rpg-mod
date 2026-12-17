package com.carlostm2.rpgmod.mob;

import com.carlostm2.rpgmod.item.Economy;
import com.carlostm2.rpgmod.item.Material;
import com.carlostm2.rpgmod.world.MobLevels;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.BossEvent;

import java.util.function.Consumer;

/** Monstres v3 : de toutes les tailles, du gobelin voleur au roi ogre. */
public final class MobsV3 {
	private MobsV3() {
	}

	/** Gobelin voleur : tout petit, très rapide, il vole quelques pièces à chaque coup. On les récupère en le tuant. */
	public static class GobelinVoleur extends Mobs.RpgZombie {
		private int stolen;

		public GobelinVoleur(EntityType<? extends Zombie> type, Level level) {
			super(type, level);
		}

		@Override
		public void onHit(LivingEntity target) {
			if (!(target instanceof ServerPlayer p)) return;
			int take = Math.min(Economy.purse(p), 5 + MobLevels.get(this) * 3);
			if (take <= 0) return;
			Economy.setPurse(p, Economy.purse(p) - take);
			stolen += take;
			p.sendOverlayMessage(Component.literal("Un gobelin t'a volé " + Economy.format(take) + " !").withStyle(ChatFormatting.GOLD));
			((ServerLevel) level()).sendParticles(ParticleTypes.WAX_ON, getX(), getY() + 0.8, getZ(), 6, 0.2, 0.2, 0.2, 0.1);
		}

		@Override
		public void loot(RandomSource r, Consumer<ItemStack> drop) {
			// Tout ce qu'il a volé, plus son propre petit magot.
			for (ItemStack s : Economy.coins(stolen + 10 + r.nextInt(30))) drop.accept(s);
			RpgMob.chance(r, drop, Items.GOLD_NUGGET, 0.5f);
		}
	}

	/** Ogre des collines : énorme et lent, ses coups projettent loin. */
	public static class OgreDesCollines extends Mobs.RpgZombie {
		public OgreDesCollines(EntityType<? extends Zombie> type, Level level) {
			super(type, level);
		}

		@Override
		public void onHit(LivingEntity target) {
			Vec3 push = target.position().subtract(position()).normalize().scale(1.6);
			target.setDeltaMovement(push.x, 0.6, push.z);
			if (target instanceof ServerPlayer sp) com.carlostm2.rpgmod.spell.Caster.setVelocity(sp, target.getDeltaMovement());
		}

		@Override
		public void loot(RandomSource r, Consumer<ItemStack> drop) {
			RpgMob.some(r, drop, Items.LEATHER, 1, 4);
			RpgMob.some(r, drop, Items.BONE, 1, 3);
		}
	}

	/** Scorpion géant : poison et ralentissement. */
	public static class ScorpionGeant extends Spider implements RpgMob {
		public ScorpionGeant(EntityType<? extends Spider> type, Level level) {
			super(type, level);
		}

		@Override
		public void onHit(LivingEntity target) {
			RpgMob.effect(target, MobEffects.POISON, 100, 1);
			RpgMob.effect(target, MobEffects.SLOWNESS, 60, 1);
		}

		@Override
		public void loot(RandomSource r, Consumer<ItemStack> drop) {
			RpgMob.some(r, drop, Items.STRING, 0, 2);
			RpgMob.chance(r, drop, Items.SPIDER_EYE, 0.5f);
		}
	}

	/** Liche : squelette mage des profondeurs ; ses flèches flétrissent et aveuglent. */
	public static class Liche extends Skeleton implements RpgMob {
		public Liche(EntityType<? extends Skeleton> type, Level level) {
			super(type, level);
		}

		@Override
		public void onHit(LivingEntity target) {
			RpgMob.effect(target, MobEffects.WITHER, 80, 1);
			RpgMob.effect(target, MobEffects.DARKNESS, 60, 0);
		}

		@Override
		public void loot(RandomSource r, Consumer<ItemStack> drop) {
			RpgMob.some(r, drop, Items.BONE, 1, 3);
			RpgMob.chance(r, drop, Items.LAPIS_LAZULI, 0.4f);
			RpgMob.chance(r, drop, Items.EXPERIENCE_BOTTLE, 0.1f);
		}
	}

	/** Pillard des dunes : arbalète et carreaux enflammés. */
	public static class PillardDesDunes extends net.minecraft.world.entity.monster.illager.Pillager implements RpgMob {
		public PillardDesDunes(EntityType<? extends net.minecraft.world.entity.monster.illager.Pillager> type, Level level) {
			super(type, level);
		}

		@Override
		public void onHit(LivingEntity target) {
			target.igniteForSeconds(4);
		}

		@Override
		public void loot(RandomSource r, Consumer<ItemStack> drop) {
			RpgMob.some(r, drop, Items.ARROW, 1, 4);
			RpgMob.chance(r, drop, Items.EMERALD, 0.15f);
		}
	}

	/** Roi ogre : boss des camps d'ogres. Frappe le sol, appelle ses gobelins, et lance des rochers. */
	public static class RoiOgre extends Bosses.Boss {
		@Override
		protected java.util.Set<Bosses.Boss.Pattern> patterns() {
			return java.util.EnumSet.of(Bosses.Boss.Pattern.LEAP, Bosses.Boss.Pattern.WAVE);
		}

		@Override
		protected net.minecraft.core.particles.ParticleOptions waveFx() {
			return net.minecraft.core.particles.ParticleTypes.CLOUD;
		}

		@Override
		protected void onLastStand() {
			summonAdds(2, net.minecraft.world.entity.EntityTypes.ZOMBIE);
		}

		public RoiOgre(EntityType<? extends Zombie> type, Level level) {
			super(type, level, BossEvent.BossBarColor.YELLOW);
		}

		@Override
		protected Material[] signatureMaterials() {
			return new Material[]{Material.VIANDE_DE_BETE, Material.OS_POLI};
		}

		@Override
		public void onHit(LivingEntity target) {
			RpgMob.effect(target, MobEffects.SLOWNESS, 40, 1);
		}

		/** Coup de massue au sol : onde de choc autour de lui. */
		@Override
		protected void abilityA(LivingEntity target) {
			sl().playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.2f, 0.6f);
			ring(ParticleTypes.EXPLOSION, 3, 8);
			ring(ParticleTypes.CLOUD, 6, 24);
			for (Player p : playersAround(7)) hit(p, dmg(1.1f), 1.8, 0.7);
		}

		/** Appelle des gobelins (deux, trois en rage) puis jette un rocher sur la cible. */
		@Override
		protected void abilityB(LivingEntity target) {
			for (int i = 0; i < (enraged ? 3 : 2); i++) {
				Mob g = Monsters.GOBELIN_VOLEUR.create(level(), net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
				if (g == null) continue;
				g.setPos(getX() + random.nextInt(5) - 2, getY(), getZ() + random.nextInt(5) - 2);
				summon(g);
			}
			Vec3 at = target.position();
			sl().sendParticles(ParticleTypes.DUST_PLUME, at.x, at.y + 0.2, at.z, 30, 1.2, 0.1, 1.2, 0.02);
			Mob self = this;
			com.carlostm2.rpgmod.spell.Tasks.later(25, () -> {
				if (!self.isAlive()) return;
				sl().sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.5, at.z, 3, 0.8, 0.3, 0.8, 0);
				sl().playSound(null, at.x, at.y, at.z, SoundEvents.STONE_BREAK, SoundSource.HOSTILE, 2f, 0.5f);
				for (Player p : level().getEntitiesOfClass(Player.class, new net.minecraft.world.phys.AABB(at, at).inflate(2.5)))
					hit(p, dmg(1.4f), 0.6, 0.4);
			});
		}
	}

	/** Seigneur des tempêtes : boss de l'Archipel céleste. Foudre sur les joueurs, rafales qui projettent en l'air. */
	public static class SeigneurDesTempetes extends Bosses.Boss {
		@Override
		protected java.util.Set<Bosses.Boss.Pattern> patterns() {
			return java.util.EnumSet.of(Bosses.Boss.Pattern.BLINK, Bosses.Boss.Pattern.WAVE);
		}

		@Override
		protected net.minecraft.core.particles.ParticleOptions waveFx() {
			return net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK;
		}

		@Override
		protected void onLastStand() {
			affectPlayers(16, p -> p.hurtServer(sl(), damageSources().lightningBolt(), Math.max(4f, p.getMaxHealth() * 0.1f)));
		}

		public SeigneurDesTempetes(EntityType<? extends Zombie> type, Level level) {
			super(type, level, BossEvent.BossBarColor.BLUE);
		}

		@Override
		protected Material[] signatureMaterials() {
			return new Material[]{Material.PLUME_CELESTE, Material.CRISTAL_ELEMENTAIRE};
		}

		@Override
		public void onHit(LivingEntity target) {
			RpgMob.effect(target, MobEffects.SLOWNESS, 40, 0);
		}

		/** Foudre : marque le sol sous chaque joueur proche, puis frappe une seconde plus tard. */
		@Override
		protected void abilityA(LivingEntity target) {
			for (Player p : playersAround(20)) {
				Vec3 at = p.position();
				sl().sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 0.1, at.z, 40, 1, 0.05, 1, 0.05);
				Mob self = this;
				com.carlostm2.rpgmod.spell.Tasks.later(20, () -> {
					if (!self.isAlive()) return;
					var bolt = net.minecraft.world.entity.EntityTypes.LIGHTNING_BOLT.create(sl(), net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
					if (bolt != null) {
						bolt.setPos(at.x, at.y, at.z);
						bolt.setVisualOnly(true);
						sl().addFreshEntity(bolt);
					}
					for (Player q : level().getEntitiesOfClass(Player.class, new net.minecraft.world.phys.AABB(at, at).inflate(1.8)))
						hit(q, dmg(enraged ? 1.5f : 1.2f), 0.3, 0.3);
				});
			}
		}

		/** Rafale : soulève tout le monde autour, et appelle des phantoms en rage. */
		@Override
		protected void abilityB(LivingEntity target) {
			ring(ParticleTypes.CLOUD, 4, 24);
			ring(ParticleTypes.GUST, 7, 12);
			sl().playSound(null, getX(), getY(), getZ(), SoundEvents.PHANTOM_SWOOP, SoundSource.HOSTILE, 2f, 0.6f);
			for (Player p : playersAround(9)) hit(p, dmg(0.6f), 1.2, 1.3);
			if (enraged) {
				for (int i = 0; i < 2; i++) {
					Mob ph = net.minecraft.world.entity.EntityTypes.PHANTOM.create(level(), net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
					if (ph == null) continue;
					ph.setPos(getX() + random.nextInt(7) - 3, getY() + 8, getZ() + random.nextInt(7) - 3);
					summon(ph);
				}
			}
		}
	}
}
