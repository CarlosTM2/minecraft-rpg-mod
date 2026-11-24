package com.carlostm2.rpgmod.mob;

import com.carlostm2.rpgmod.item.Economy;
import com.carlostm2.rpgmod.item.Equipment;
import com.carlostm2.rpgmod.item.ItemRarity;
import com.carlostm2.rpgmod.item.Loot;
import com.carlostm2.rpgmod.item.Material;
import com.carlostm2.rpgmod.item.Materials;
import com.carlostm2.rpgmod.item.RpgItems;
import com.carlostm2.rpgmod.item.WeaponKind;
import com.carlostm2.rpgmod.world.MobLevels;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.function.Consumer;

/**
 * Boss : barre de boss, deux phases (enragé sous 50 % de PV), pouvoirs à intervalle, gros butin.
 * On les invoque avec un Sceau de convocation (ou ils apparaissent rarement dans leur zone).
 */
public final class Bosses {
	private Bosses() {
	}

	public abstract static class Boss extends Mobs.RpgZombie {
		private final ServerBossEvent bar;
		protected int timerA = 80, timerB = 200;
		protected boolean enraged;

		protected Boss(EntityType<? extends Zombie> type, Level level, BossEvent.BossBarColor color) {
			super(type, level);
			bar = new ServerBossEvent(java.util.UUID.randomUUID(), getDisplayName(), color, BossEvent.BossBarOverlay.NOTCHED_10);
			setPersistenceRequired();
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
		public boolean removeWhenFarAway(double distance) {
			return false;
		}

		protected ServerLevel sl() {
			return (ServerLevel) level();
		}

		protected List<Player> playersAround(double r) {
			return level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(r), p -> p.isAlive() && !p.isCreative() && !p.isSpectator());
		}

		protected float dmg(float mult) {
			return (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * mult;
		}

		protected void hit(Player p, float amount, double push, double up) {
			p.hurtServer(sl(), damageSources().mobAttack(this), amount);
			Vec3 dir = p.position().subtract(position());
			Vec3 flat = new Vec3(dir.x, 0, dir.z);
			if (flat.lengthSqr() > 1e-4) flat = flat.normalize().scale(push);
			p.setDeltaMovement(flat.x, up, flat.z);
			p.needsSync = true;
			if (p instanceof ServerPlayer sp) com.carlostm2.rpgmod.spell.Caster.setVelocity(sp, p.getDeltaMovement());
		}

		protected void ring(net.minecraft.core.particles.ParticleOptions particle, double r, int n) {
			for (int i = 0; i < n; i++) {
				double a = Math.PI * 2 * i / n;
				sl().sendParticles(particle, getX() + Math.cos(a) * r, getY() + 0.2, getZ() + Math.sin(a) * r, 1, 0, 0.05, 0, 0);
			}
		}

		@Override
		public void tick() {
			super.tick();
			if (!(level() instanceof ServerLevel)) return;
			bar.setName(getDisplayName().copy().append(Component.literal("  Niv. " + MobLevels.get(this)).withStyle(ChatFormatting.GRAY)));
			bar.setProgress(getHealth() / getMaxHealth());
			// Les joueurs proches voient la barre de boss.
			for (ServerPlayer p : sl().players()) {
				boolean near = p.distanceToSqr(this) < 48 * 48;
				if (near && !bar.getPlayers().contains(p)) bar.addPlayer(p);
				else if (!near && bar.getPlayers().contains(p)) bar.removePlayer(p);
			}
			if (!enraged && getHealth() < getMaxHealth() * 0.5f) {
				enraged = true;
				onEnrage();
				for (ServerPlayer p : bar.getPlayers()) {
					p.sendSystemMessage(Component.literal(getDisplayName().getString() + " entre en rage !").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
				}
				sl().playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 2f, 0.5f);
				sl().sendParticles(ParticleTypes.ANGRY_VILLAGER, getX(), getY() + 2, getZ(), 20, 1, 1, 1, 0);
			}
			LivingEntity t = getTarget();
			if (t == null || !t.isAlive()) return;
			int speed = enraged ? 2 : 1;
			if ((timerA -= speed) <= 0) {
				timerA = 100;
				abilityA(t);
			}
			if ((timerB -= speed) <= 0) {
				timerB = 260;
				abilityB(t);
			}
		}

		protected void onEnrage() {
			var s = getAttribute(Attributes.MOVEMENT_SPEED);
			if (s != null) s.setBaseValue(s.getBaseValue() * 1.25);
		}

		/** Renfort appelé par le boss : même niveau que lui (et pas celui de la zone). */
		protected void summon(Mob m) {
			int lvl = Math.max(1, MobLevels.get(this));
			((net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) m).setAttached(MobLevels.LEVEL, lvl);
			MobLevels.apply(m, lvl);
			m.setHealth(m.getMaxHealth());
			if (entityTags().contains(com.carlostm2.rpgmod.dungeon.Dungeons.MOB_TAG)) m.addTag(com.carlostm2.rpgmod.dungeon.Dungeons.MOB_TAG);
			level().addFreshEntity(m);
		}

		protected abstract void abilityA(LivingEntity target);

		protected abstract void abilityB(LivingEntity target);

		@Override
		public void remove(RemovalReason reason) {
			bar.removeAllPlayers();
			super.remove(reason);
		}

		/** Butin : équipement épique ou mieux, matériaux rares, beaucoup de pièces. */
		@Override
		public void loot(RandomSource r, Consumer<ItemStack> drop) {
			int lvl = Math.max(1, MobLevels.get(this));
			for (int i = 0; i < 2; i++) {
				ItemRarity rarity = r.nextFloat() < 0.01f ? ItemRarity.MYTHIQUE : r.nextFloat() < 0.08f ? ItemRarity.LEGENDAIRE : ItemRarity.EPIQUE;
				float k = r.nextFloat();
				if (k < 0.35f) drop.accept(Equipment.createSetJewel(Loot.randomSet(lvl, r, s -> s.jewelCount() > 0), r.nextInt(4), lvl, rarity, r));
				else if (k < 0.7f) {
					var set = Loot.randomSet(lvl, r, s -> !s.armorPieces().isEmpty());
					var pcs = set.armorPieces();
					drop.accept(Equipment.createArmor(set, pcs.get(r.nextInt(pcs.size())), lvl, rarity, r));
				} else {
					WeaponKind[] kinds = WeaponKind.values();
					WeaponKind kind;
					do kind = kinds[r.nextInt(kinds.length)]; while (!kind.modItem);
					drop.accept(RpgItems.create(kind, lvl, rarity, r));
				}
			}
			for (Material m : signatureMaterials()) drop.accept(new ItemStack(Materials.item(m), 2 + r.nextInt(3)));
			if (r.nextFloat() < 0.5f) drop.accept(new ItemStack(Materials.item(Material.CRISTAL_ELEMENTAIRE)));
			drop.accept(new ItemStack(Economy.ARGENT, Math.min(99, 5 + lvl / 2)));
			if (lvl >= 50) drop.accept(new ItemStack(Economy.OR, 1 + lvl / 50));
		}

		protected abstract Material[] signatureMaterials();
	}

	// ------------------------------------------------------------------ Roi des goules (marais)

	public static class RoiDesGoules extends Boss {
		public RoiDesGoules(EntityType<? extends Zombie> type, Level level) {
			super(type, level, BossEvent.BossBarColor.GREEN);
		}

		@Override
		public void onHit(LivingEntity target) {
			RpgMob.effect(target, MobEffects.POISON, 100, 1);
		}

		/** Nuage de poison autour de lui. */
		@Override
		protected void abilityA(LivingEntity target) {
			for (Player p : playersAround(6)) {
				hit(p, dmg(0.6f), 0.4, 0.2);
				RpgMob.effect(p, MobEffects.POISON, 120, 1);
			}
			for (int r = 2; r <= 6; r += 2) ring(new DustParticleOptions(0x6B8E23, 2f), r, r * 8);
			sl().playSound(null, getX(), getY(), getZ(), SoundEvents.WITHER_AMBIENT, SoundSource.HOSTILE, 1f, 1.4f);
		}

		/** Appelle des goules à l'aide (3, 5 en rage). */
		@Override
		protected void abilityB(LivingEntity target) {
			int n = enraged ? 5 : 3;
			for (int i = 0; i < n; i++) {
				Mob g = Monsters.GOULE_DES_MARAIS.create(level(), EntitySpawnReason.MOB_SUMMONED);
				if (g == null) continue;
				double a = Math.PI * 2 * i / n;
				g.setPos(getX() + Math.cos(a) * 3, getY(), getZ() + Math.sin(a) * 3);
				g.setTarget(target);
				summon(g);
				sl().sendParticles(ParticleTypes.LARGE_SMOKE, g.getX(), g.getY() + 0.5, g.getZ(), 8, 0.3, 0.5, 0.3, 0.02);
			}
			sl().playSound(null, getX(), getY(), getZ(), SoundEvents.EVOKER_PREPARE_WOLOLO, SoundSource.HOSTILE, 1.5f, 0.6f);
		}

		@Override
		protected Material[] signatureMaterials() {
			return new Material[]{Material.COEUR_DE_GOULE, Material.CHAIR_PUTRIDE};
		}
	}

	// ------------------------------------------------------------------ Colosse de la forêt (forêt sombre)

	public static class ColosseDeLaForet extends Boss {
		public ColosseDeLaForet(EntityType<? extends Zombie> type, Level level) {
			super(type, level, BossEvent.BossBarColor.YELLOW);
		}

		/** Frappe le sol : onde de choc qui projette en l'air. */
		@Override
		protected void abilityA(LivingEntity target) {
			for (Player p : playersAround(7)) hit(p, dmg(1f), 1.4, 0.8);
			sl().sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.2, getZ(), 8, 3, 0.1, 3, 0);
			ring(new DustParticleOptions(0x6E4B2A, 2.5f), 4, 40);
			ring(new DustParticleOptions(0x6E4B2A, 2.5f), 7, 60);
			sl().playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 1.5f, 0.5f);
		}

		/** Racines : une ligne de pics vers la cible, qui immobilise. */
		@Override
		protected void abilityB(LivingEntity target) {
			Vec3 from = position();
			Vec3 dir = target.position().subtract(from);
			Vec3 flat = new Vec3(dir.x, 0, dir.z).normalize();
			for (int i = 1; i <= 12; i++) {
				Vec3 at = from.add(flat.scale(i));
				sl().sendParticles(new DustParticleOptions(0x4A7A2A, 2f), at.x, at.y + 0.3, at.z, 6, 0.3, 0.3, 0.3, 0);
				sl().sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.3, at.z, 1, 0, 0, 0, 0);
				for (Player p : level().getEntitiesOfClass(Player.class, new net.minecraft.world.phys.AABB(at, at).inflate(1.2, 2, 1.2))) {
					hit(p, dmg(0.7f), 0.2, 0.5);
					RpgMob.effect(p, MobEffects.SLOWNESS, enraged ? 80 : 50, 4);
				}
			}
			sl().playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 1f, 0.5f);
		}

		@Override
		protected Material[] signatureMaterials() {
			return new Material[]{Material.COEUR_DE_L_ANCIEN, Material.ECORCE_ANCIENNE};
		}
	}

	// ------------------------------------------------------------------ Yéti alpha (montagnes)

	public static class YetiAlpha extends Boss {
		public YetiAlpha(EntityType<? extends Zombie> type, Level level) {
			super(type, level, BossEvent.BossBarColor.BLUE);
		}

		@Override
		public void onHit(LivingEntity target) {
			RpgMob.effect(target, MobEffects.SLOWNESS, 60, 2);
			target.setTicksFrozen(Math.min(300, target.getTicksFrozen() + 80));
		}

		/** Bond sur la cible et nova de givre à l'atterrissage. */
		@Override
		protected void abilityA(LivingEntity target) {
			Vec3 d = target.position().subtract(position());
			setDeltaMovement(d.x * 0.18, 0.9, d.z * 0.18);
			needsSync = true;
			Mob self = this;
			com.carlostm2.rpgmod.spell.Tasks.later(18, () -> {
				if (!self.isAlive()) return;
				for (Player p : playersAround(5)) {
					hit(p, dmg(1f), 1, 0.5);
					RpgMob.effect(p, MobEffects.SLOWNESS, 80, 3);
				}
				sl().sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY() + 0.5, getZ(), 80, 3, 0.5, 3, 0.05);
				sl().playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.5f, 0.6f);
			});
		}

		/** Blizzard : 5 secondes de dégâts de froid autour de lui. */
		@Override
		protected void abilityB(LivingEntity target) {
			Mob self = this;
			com.carlostm2.rpgmod.spell.Tasks.repeat(10, 10, i -> {
				if (!self.isAlive()) return false;
				for (Player p : playersAround(9)) {
					p.hurtServer(sl(), damageSources().freeze(), dmg(0.2f));
					p.setTicksFrozen(Math.min(300, p.getTicksFrozen() + 30));
				}
				sl().sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY() + 3, getZ(), 60, 8, 2, 8, 0.1);
				return true;
			});
			sl().playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.5f, 1.2f);
		}

		@Override
		protected Material[] signatureMaterials() {
			return new Material[]{Material.CORNE_DE_YETI, Material.FOURRURE_DE_YETI};
		}
	}

	// ------------------------------------------------------------------ Gardien des sables (tombeau)

	public static class GardienDesSables extends Boss {
		public GardienDesSables(EntityType<? extends Zombie> type, Level level) {
			super(type, level, BossEvent.BossBarColor.YELLOW);
		}

		@Override
		public void onHit(LivingEntity target) {
			RpgMob.effect(target, MobEffects.HUNGER, 120, 1);
		}

		/** Tempête de sable : aveugle et blesse autour de lui. */
		@Override
		protected void abilityA(LivingEntity target) {
			for (Player p : playersAround(8)) {
				hit(p, dmg(0.5f), 0.6, 0.3);
				RpgMob.effect(p, MobEffects.BLINDNESS, enraged ? 80 : 50, 0);
			}
			sl().sendParticles(new net.minecraft.core.particles.DustParticleOptions(0xE1C16E, 2.5f), getX(), getY() + 1.5, getZ(), 200, 6, 1.5, 6, 0);
			sl().playSound(null, getX(), getY(), getZ(), SoundEvents.PHANTOM_FLAP, SoundSource.HOSTILE, 2f, 0.4f);
		}

		/** Réveille des momies autour de lui. */
		@Override
		protected void abilityB(LivingEntity target) {
			int n = enraged ? 4 : 2;
			for (int i = 0; i < n; i++) {
				Mob m = Monsters.MOMIE_DES_SABLES.create(level(), EntitySpawnReason.MOB_SUMMONED);
				if (m == null) continue;
				double a = Math.PI * 2 * i / n;
				m.setPos(getX() + Math.cos(a) * 4, getY(), getZ() + Math.sin(a) * 4);
				m.setTarget(target);
				m.addTag(com.carlostm2.rpgmod.dungeon.Dungeons.MOB_TAG);
				summon(m);
				sl().sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, m.getX(), m.getY() + 0.3, m.getZ(), 10, 0.4, 0.2, 0.4, 0.02);
			}
		}

		@Override
		protected Material[] signatureMaterials() {
			return new Material[]{Material.AMULETTE_DES_SABLES, Material.BANDELETTES};
		}
	}

	// ------------------------------------------------------------------ Héraut du Néant (boss final)

	public static class HerautDuNeant extends Boss {
		public HerautDuNeant(EntityType<? extends Zombie> type, Level level) {
			super(type, level, BossEvent.BossBarColor.PURPLE);
		}

		@Override
		public void onHit(LivingEntity target) {
			RpgMob.effect(target, MobEffects.WITHER, 60, 1);
		}

		/** Pas du vide : réapparaît derrière sa cible et frappe. */
		@Override
		protected void abilityA(LivingEntity target) {
			sl().sendParticles(ParticleTypes.PORTAL, getX(), getY() + 1.5, getZ(), 60, 0.6, 1, 0.6, 0.5);
			Vec3 back = target.getLookAngle().multiply(1, 0, 1).normalize().scale(-2.5);
			teleportTo(target.getX() + back.x, target.getY(), target.getZ() + back.z);
			if (target instanceof Player p) hit(p, dmg(1.2f), 1.2, 0.4);
			sl().sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1.5, getZ(), 60, 0.6, 1, 0.6, 0.3);
			sl().playSound(null, getX(), getY(), getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.5f, 0.5f);
		}

		/** Orbes du Néant : des zones marquées au sol explosent après un instant. */
		@Override
		protected void abilityB(LivingEntity target) {
			int n = enraged ? 7 : 4;
			RandomSource r = getRandom();
			for (int i = 0; i < n; i++) {
				Vec3 at = (i == 0 ? target.position() : position()).add(r.nextDouble() * 10 - 5, 0, r.nextDouble() * 10 - 5);
				com.carlostm2.rpgmod.spell.Tasks.repeat(5, 6, k -> {
					for (int a = 0; a < 16; a++) {
						double ang = Math.PI * 2 * a / 16;
						sl().sendParticles(ParticleTypes.WITCH, at.x + Math.cos(ang) * 2, at.y + 0.2, at.z + Math.sin(ang) * 2, 1, 0, 0, 0, 0);
					}
					return true;
				});
				com.carlostm2.rpgmod.spell.Tasks.later(32, () -> {
					sl().sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.5, at.z, 2, 0.5, 0.2, 0.5, 0);
					sl().sendParticles(ParticleTypes.SQUID_INK, at.x, at.y + 0.5, at.z, 40, 1, 0.5, 1, 0.02);
					for (Player p : level().getEntitiesOfClass(Player.class, new net.minecraft.world.phys.AABB(at, at).inflate(2.2, 2, 2.2))) hit(p, dmg(1f), 0.8, 0.6);
				});
			}
			sl().playSound(null, getX(), getY(), getZ(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.HOSTILE, 2f, 0.4f);
		}

		@Override
		protected void onEnrage() {
			super.onEnrage();
			for (int i = 0; i < 3; i++) {
				Mob m = Monsters.SPECTRE_DE_GIVRE.create(level(), EntitySpawnReason.MOB_SUMMONED);
				if (m == null) continue;
				m.setPos(getX() + i - 1, getY(), getZ() + 2);
				m.setTarget(getTarget());
				m.addTag(com.carlostm2.rpgmod.dungeon.Dungeons.MOB_TAG);
				summon(m);
			}
		}

		@Override
		protected Material[] signatureMaterials() {
			return new Material[]{Material.ETOILE_DU_NEANT, Material.FRAGMENT_ABYSSAL};
		}
	}
}
