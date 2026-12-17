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
		/** Motifs propres à chaque boss (chacun choisit les siens). */
		public enum Pattern {
			/** Onde de choc : anneau qui grandit, sauter pour l'éviter. */
			WAVE,
			/** Bond sur un fuyard, zone d'impact annoncée. */
			LEAP,
			/** Clignement derrière un fuyard (téléportation), zone annoncée. */
			BLINK,
			/** Se retourne contre celui qui le frappe le plus. */
			THREAT
		}

		protected java.util.Set<Pattern> patterns() {
			return java.util.EnumSet.noneOf(Pattern.class);
		}

		protected net.minecraft.core.particles.ParticleOptions waveFx() {
			return ParticleTypes.CRIT;
		}

		/** Annonce (cercle rouge) avant chaque pouvoir, dernière phase propre au boss, motifs choisis. */
		private int warnA = -1, warnB = -1, farTicks, leapIn = -1, waveTimer = 240, waveR = -1, retarget = 160;
		private boolean lastStand;
		private final java.util.Set<java.util.UUID> waveHit = new java.util.HashSet<>();
		private Vec3 leapAt;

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
					com.carlostm2.rpgmod.net.Ui.say(p, Component.literal(getDisplayName().getString() + " entre en rage !").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
				}
				sl().playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 2f, 0.5f);
				sl().sendParticles(ParticleTypes.ANGRY_VILLAGER, getX(), getY() + 2, getZ(), 20, 1, 1, 1, 0);
			}
			if (!patternsAllowed()) return;
			// Dernière phase (sous 25 %) : effet propre au boss, rythme plus rapide.
			if (!lastStand && getHealth() < getMaxHealth() * 0.25f) {
				lastStand = true;
				onLastStand();
				if (patterns().contains(Pattern.WAVE)) waveTimer = 0;
				for (ServerPlayer p : bar.getPlayers())
					com.carlostm2.rpgmod.net.Ui.say(p, Component.literal(getDisplayName().getString() + " jette ses dernières forces !").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
			}
			LivingEntity t = getTarget();
			if (t == null || !t.isAlive()) return;
			// Menace : toutes les 8 s, il se tourne vers le joueur proche qui lui a fait le plus de mal récemment.
			if (patterns().contains(Pattern.THREAT) && --retarget <= 0) {
				retarget = 160;
				if (getLastHurtByMob() instanceof Player lh && lh.isAlive() && lh.distanceToSqr(this) < 24 * 24 && random.nextFloat() < 0.6f) {
					setTarget(lh);
					t = lh;
				}
			}
			if (tickPatterns(t)) return;
			int speed = lastStand ? 3 : enraged ? 2 : 1;
			// Chaque pouvoir est annoncé 1 s avant (cercle rouge + son) : on peut le lire et l'éviter.
			if (warnA < 0 && (timerA -= speed) <= 0) {
				timerA = 100;
				warnA = 20;
				warn();
			}
			if (warnA >= 0 && --warnA < 0) abilityA(t);
			else if (warnA >= 0 && warnA % 5 == 0) com.carlostm2.rpgmod.mob.Tactics.ring(sl(), position(), 3, com.carlostm2.rpgmod.mob.Tactics.WARN);
			if (warnB < 0 && (timerB -= speed) <= 0) {
				timerB = 260;
				warnB = 25;
				warn();
			}
			if (warnB >= 0 && --warnB < 0) abilityB(t);
			else if (warnB >= 0 && warnB % 5 == 0) com.carlostm2.rpgmod.mob.Tactics.ring(sl(), position(), 5, com.carlostm2.rpgmod.mob.Tactics.WARN);
		}

		/** Faux quand le boss est neutralisé (ex. jumeau éclipsé) : aucun motif. */
		protected boolean patternsAllowed() {
			return true;
		}

		private void warn() {
			sl().playSound(null, getX(), getY(), getZ(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.HOSTILE, 1.5f, 0.6f);
		}

		/** Motifs communs à tous les boss. Vrai si un motif occupe ce tick. */
		private boolean tickPatterns(LivingEntity t) {
			// Onde de choc : un anneau grandit de 1 à 10 blocs ; ceux qui sont au sol dans l'anneau sont frappés (sauter pour l'éviter).
			if (waveR >= 0) {
				waveR++;
				double r = 1 + waveR * 0.33;
				com.carlostm2.rpgmod.mob.Tactics.ring(sl(), position(), r, waveFx());
				for (Player p : playersAround(r + 1))
					if (p.onGround() && Math.abs(Math.sqrt(p.distanceToSqr(this)) - r) < 0.9 && waveHit.add(p.getUUID())) hit(p, dmg(0.9f), 0.5, 0.5);
				if (r >= 10) waveR = -1;
			} else if (patterns().contains(Pattern.WAVE) && --waveTimer <= 0) {
				waveTimer = lastStand ? 160 : enraged ? 240 : 320;
				waveR = 0;
				waveHit.clear();
				sl().playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 1.5f, 0.8f);
			}
			// Bond anti-fuite : la cible reste loin (14+ blocs) 3 s → il bondit sur elle ; zone d'impact annoncée.
			if (leapIn >= 0) {
				com.carlostm2.rpgmod.mob.Tactics.ring(sl(), leapAt, 3, com.carlostm2.rpgmod.mob.Tactics.WARN);
				if (--leapIn < 0) {
					if (patterns().contains(Pattern.BLINK))
						sl().sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1, getZ(), 40, 0.5, 1, 0.5, 0.1);
					teleportTo(leapAt.x, leapAt.y, leapAt.z);
					sl().sendParticles(ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 5, 1.5, 0.1, 1.5, 0);
					sl().playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.2f, 0.7f);
					for (Player p : playersAround(3)) hit(p, dmg(1.2f), 0.8, 0.6);
				}
				return true;
			}
			if (distanceToSqr(t) > 14 * 14) farTicks++;
			else farTicks = 0;
			boolean blink = patterns().contains(Pattern.BLINK);
			if ((blink || patterns().contains(Pattern.LEAP)) && farTicks > (blink ? 40 : 60) && t.distanceToSqr(this) < 40 * 40) {
				farTicks = 0;
				leapIn = blink ? 15 : 20;
				// Clignement : derrière la cible ; bond : sur elle.
				leapAt = blink ? t.position().subtract(t.getLookAngle().multiply(2, 0, 2)) : t.position();
				sl().playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.5f, 1.2f);
				return true;
			}
			return false;
		}

		/** Dernière phase : chaque boss a la sienne (par défaut, il accélère seulement). */
		protected void onLastStand() {
		}

		/** Renforts (pour les boss qui en appellent). */
		protected void summonAdds(int n, net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.Mob> type) {
			for (int i = 0; i < n; i++) {
				var z = type.create(sl(), net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
				if (z == null) continue;
				z.setPos(getX() + random.nextInt(5) - 2, getY(), getZ() + random.nextInt(5) - 2);
				z.addTag("rpgmod_sbire");
				MobLevels.apply(z, Math.max(1, MobLevels.get(this) - 2));
				z.setHealth(z.getMaxHealth());
				z.setTarget(getTarget());
				sl().addFreshEntity(z);
				sl().sendParticles(ParticleTypes.LARGE_SMOKE, z.getX(), z.getY() + 0.5, z.getZ(), 10, 0.3, 0.4, 0.3, 0.02);
			}
		}

		/** Effet sur tous les joueurs proches. */
		protected void affectPlayers(double r, java.util.function.Consumer<Player> f) {
			for (Player p : playersAround(r)) f.accept(p);
		}

		protected static net.minecraft.world.effect.MobEffectInstance fx(net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> e, int ticks, int amp) {
			return new net.minecraft.world.effect.MobEffectInstance(e, ticks, amp);
		}


		/** PV effectifs au-delà du plafond de 1024 (tous les boss, PV de base réglés pour ≈ 100 coups d'un joueur de leur niveau). */
		public boolean usesEndurance() {
			return true;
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
			com.carlostm2.rpgmod.item.Relics.maybeDrop(getType(), r, drop);
			if (r.nextFloat() < 0.05f) drop.accept(new ItemStack(com.carlostm2.rpgmod.item.Pets.OEUF_MYSTERE));
			// Panoplie de classe : emblèmes (40 %) et 12 % de chances d'une pièce, pour la classe du joueur le plus proche (boss 120+).
			if (lvl >= 120) {
				Player nearE = level().getNearestPlayer(this, 48);
				if (nearE != null && r.nextFloat() < 0.4f)
					drop.accept(new ItemStack(Materials.item(Material.emblem(com.carlostm2.rpgmod.rpg.RpgAttachments.get(nearE).clazz()
							.orElse(com.carlostm2.rpgmod.rpg.RpgClass.GUERRIER))), 1 + r.nextInt(2)));
			}
			if (lvl >= 120 && r.nextFloat() < 0.12f) {
				Player near = level().getNearestPlayer(this, 48);
				if (near != null) {
					var cs = com.carlostm2.rpgmod.item.ItemProfiles.classSet(com.carlostm2.rpgmod.rpg.RpgAttachments.get(near).clazz().orElse(com.carlostm2.rpgmod.rpg.RpgClass.GUERRIER));
					if (cs != null) {
						var pcs = cs.armorPieces();
						drop.accept(Equipment.createArmor(cs, pcs.get(r.nextInt(pcs.size())), Math.max(cs.minLevel, lvl), r.nextFloat() < 0.1f ? ItemRarity.LEGENDAIRE : ItemRarity.EPIQUE, r));
					}
				}
			}
			if (r.nextFloat() < 0.5f) drop.accept(new ItemStack(Materials.item(Material.CRISTAL_ELEMENTAIRE)));
			drop.accept(new ItemStack(Economy.ARGENT, Math.min(99, 5 + lvl / 2)));
			if (lvl >= 50) drop.accept(new ItemStack(Economy.OR, 1 + lvl / 50));
		}

		protected abstract Material[] signatureMaterials();
	}

	// ------------------------------------------------------------------ Roi des goules (marais)

	public static class RoiDesGoules extends Boss {
		@Override
		protected java.util.Set<Pattern> patterns() {
			return java.util.EnumSet.of(Pattern.LEAP, Pattern.THREAT);
		}

		@Override
		protected void onLastStand() {
			summonAdds(3, net.minecraft.world.entity.EntityTypes.ZOMBIE);
		}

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
		@Override
		protected java.util.Set<Pattern> patterns() {
			return java.util.EnumSet.of(Pattern.WAVE);
		}

		@Override
		protected net.minecraft.core.particles.ParticleOptions waveFx() {
			return ParticleTypes.CLOUD;
		}

		@Override
		protected void onLastStand() {
			addEffect(fx(net.minecraft.world.effect.MobEffects.RESISTANCE, 20 * 30, 1));
			affectPlayers(10, p -> p.addEffect(fx(net.minecraft.world.effect.MobEffects.SLOWNESS, 100, 2)));
		}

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
		@Override
		protected java.util.Set<Pattern> patterns() {
			return java.util.EnumSet.of(Pattern.LEAP, Pattern.WAVE);
		}

		@Override
		protected net.minecraft.core.particles.ParticleOptions waveFx() {
			return ParticleTypes.SNOWFLAKE;
		}

		@Override
		protected void onLastStand() {
			affectPlayers(14, p -> {
				p.addEffect(fx(net.minecraft.world.effect.MobEffects.SLOWNESS, 200, 1));
				p.addEffect(fx(net.minecraft.world.effect.MobEffects.MINING_FATIGUE, 200, 1));
			});
		}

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
		@Override
		protected java.util.Set<Pattern> patterns() {
			return java.util.EnumSet.of(Pattern.WAVE);
		}

		@Override
		protected net.minecraft.core.particles.ParticleOptions waveFx() {
			return ParticleTypes.WHITE_ASH;
		}

		@Override
		protected void onLastStand() {
			affectPlayers(12, p -> p.addEffect(fx(net.minecraft.world.effect.MobEffects.BLINDNESS, 80, 0)));
		}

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
		@Override
		protected java.util.Set<Pattern> patterns() {
			return java.util.EnumSet.of(Pattern.BLINK, Pattern.THREAT);
		}

		@Override
		protected void onLastStand() {
			summonAdds(2, net.minecraft.world.entity.EntityTypes.ENDERMITE);
		}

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

	// ------------------------------------------------------------------ Boss cachés : Temps et Espace

	/** Gardien du Temps : ralentit le temps autour de lui, rembobine ses blessures une fois, aiguilles qui balaient l'arène. */
	public static class GardienDuTemps extends Boss {
		@Override
		protected java.util.Set<Pattern> patterns() {
			return java.util.EnumSet.of(Pattern.BLINK);
		}

		@Override
		protected void onLastStand() {
			addEffect(fx(net.minecraft.world.effect.MobEffects.SPEED, 20 * 30, 1));
			affectPlayers(16, p -> p.addEffect(fx(net.minecraft.world.effect.MobEffects.SLOWNESS, 160, 1)));
		}

		private boolean rewound;
		private final java.util.ArrayDeque<Float> history = new java.util.ArrayDeque<>();

		public GardienDuTemps(EntityType<? extends Zombie> type, Level level) {
			super(type, level, BossEvent.BossBarColor.YELLOW);
		}

		@Override
		public void tick() {
			super.tick();
			if (!(level() instanceof ServerLevel) || tickCount % 20 != 0) return;
			history.addLast(getHealth());
			if (history.size() > 8) history.removeFirst();
		}

		@Override
		public void onHit(LivingEntity target) {
			RpgMob.effect(target, MobEffects.SLOWNESS, 60, 2);
		}

		/** Arrêt du temps : les joueurs proches sont figés un instant (lenteur extrême, fatigue), puis un coup. */
		@Override
		protected void abilityA(LivingEntity target) {
			for (Player p : playersAround(10)) {
				RpgMob.effect(p, MobEffects.SLOWNESS, 50, 6);
				RpgMob.effect(p, MobEffects.MINING_FATIGUE, 80, 2);
			}
			ring(ParticleTypes.END_ROD, 10, 60);
			sl().playSound(null, getX(), getY(), getZ(), SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 2f, 0.6f);
			com.carlostm2.rpgmod.spell.Tasks.later(30, () -> {
				if (isAlive() && target.isAlive() && target instanceof Player p && distanceTo(p) < 12) hit(p, dmg(1.4f), 1.0, 0.3);
			});
		}

		/** Aiguilles : deux rayons de sable tournent autour de lui et blessent ceux qu'ils traversent. */
		@Override
		protected void abilityB(LivingEntity target) {
			int turns = enraged ? 3 : 2;
			com.carlostm2.rpgmod.spell.Tasks.repeat(2, 40, k -> {
				if (!isAlive()) return false;
				double base = k * Math.PI / 20 * turns;
				for (int hand = 0; hand < 2; hand++) {
					double a = base + hand * Math.PI;
					for (double r = 1; r <= 9; r += 0.8)
						sl().sendParticles(ParticleTypes.WAX_ON, getX() + Math.cos(a) * r, getY() + 0.4, getZ() + Math.sin(a) * r, 1, 0, 0, 0, 0);
					for (Player p : playersAround(9.5)) {
						double pa = Math.atan2(p.getZ() - getZ(), p.getX() - getX());
						double diff = Math.abs(Math.atan2(Math.sin(pa - a), Math.cos(pa - a)));
						if (diff < 0.18 && p.hurtTime == 0) hit(p, dmg(0.7f), 0.6, 0.2);
					}
				}
				return true;
			});
			sl().playSound(null, getX(), getY(), getZ(), SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 2f, 0.5f);
		}

		/** Rembobinage : une fois par combat, revient à ses PV d'il y a 8 secondes. */
		@Override
		protected void onEnrage() {
			super.onEnrage();
			if (rewound || history.isEmpty()) return;
			rewound = true;
			float past = history.peekFirst();
			setHealth(Math.max(getHealth(), Math.min(getMaxHealth(), past)));
			sl().sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 2, getZ(), 120, 1, 2, 1, 0.2);
			for (ServerPlayer p : sl().players())
				if (p.distanceToSqr(this) < 48 * 48) com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Le Gardien du Temps rembobine ses blessures !").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		}

		@Override
		protected Material[] signatureMaterials() {
			return new Material[]{Material.SABLE_DU_TEMPS, Material.CRISTAL_ELEMENTAIRE};
		}
	}

	/** Gardien de l'Espace : puits de gravité, téléportations, pluie d'étoiles. */
	public static class GardienDeLEspace extends Boss {
		@Override
		protected java.util.Set<Pattern> patterns() {
			return java.util.EnumSet.of(Pattern.BLINK, Pattern.WAVE);
		}

		@Override
		protected net.minecraft.core.particles.ParticleOptions waveFx() {
			return ParticleTypes.REVERSE_PORTAL;
		}

		@Override
		protected void onLastStand() {
			affectPlayers(18, p -> com.carlostm2.rpgmod.mob.Tactics.push(p, position().subtract(p.position()), 1.2, 0.3));
		}

		public GardienDeLEspace(EntityType<? extends Zombie> type, Level level) {
			super(type, level, BossEvent.BossBarColor.BLUE);
		}

		@Override
		public void onHit(LivingEntity target) {
			RpgMob.effect(target, MobEffects.LEVITATION, 20, 0);
		}

		/** Puits de gravité : attire les joueurs vers lui pendant 2 s, puis onde de choc. */
		@Override
		protected void abilityA(LivingEntity target) {
			com.carlostm2.rpgmod.spell.Tasks.repeat(2, 20, k -> {
				if (!isAlive()) return false;
				for (Player p : playersAround(14)) {
					Vec3 d = position().subtract(p.position());
					if (d.lengthSqr() < 4) continue;
					Vec3 pull = d.normalize().scale(0.35);
					p.setDeltaMovement(p.getDeltaMovement().add(pull.x, 0.02, pull.z));
					p.needsSync = true;
					if (p instanceof ServerPlayer sp) com.carlostm2.rpgmod.spell.Caster.setVelocity(sp, p.getDeltaMovement());
				}
				ring(ParticleTypes.PORTAL, 6 - k * 0.25, 30);
				return true;
			});
			com.carlostm2.rpgmod.spell.Tasks.later(42, () -> {
				if (!isAlive()) return;
				sl().sendParticles(ParticleTypes.SONIC_BOOM, getX(), getY() + 1, getZ(), 1, 0, 0, 0, 0);
				for (Player p : playersAround(5)) hit(p, dmg(1.5f), 1.6, 0.6);
			});
			sl().playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 2f, 0.5f);
		}

		/** Pluie d'étoiles : marques au sol qui explosent ; en rage, il échange de place avec sa cible avant. */
		@Override
		protected void abilityB(LivingEntity target) {
			if (enraged) {
				Vec3 me = position();
				teleportTo(target.getX(), target.getY(), target.getZ());
				target.teleportTo(me.x, me.y, me.z);
				sl().sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1.5, getZ(), 60, 0.6, 1, 0.6, 0.3);
			}
			RandomSource r = getRandom();
			int n = enraged ? 8 : 5;
			for (int i = 0; i < n; i++) {
				Vec3 at = (i == 0 ? target.position() : position()).add(r.nextDouble() * 12 - 6, 0, r.nextDouble() * 12 - 6);
				com.carlostm2.rpgmod.spell.Tasks.repeat(5, 6, k -> {
					sl().sendParticles(ParticleTypes.END_ROD, at.x, at.y + 8 - k, at.z, 3, 0.2, 0.2, 0.2, 0);
					for (int a = 0; a < 12; a++) {
						double ang = Math.PI * 2 * a / 12;
						sl().sendParticles(ParticleTypes.GLOW, at.x + Math.cos(ang) * 2, at.y + 0.2, at.z + Math.sin(ang) * 2, 1, 0, 0, 0, 0);
					}
					return true;
				});
				com.carlostm2.rpgmod.spell.Tasks.later(32, () -> {
					sl().sendParticles(ParticleTypes.FIREWORK, at.x, at.y + 0.5, at.z, 40, 0.8, 0.5, 0.8, 0.1);
					for (Player p : level().getEntitiesOfClass(Player.class, new net.minecraft.world.phys.AABB(at, at).inflate(2.2, 2, 2.2))) hit(p, dmg(1f), 0.8, 0.8);
				});
			}
			sl().playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 2f, 0.5f);
		}

		@Override
		protected Material[] signatureMaterials() {
			return new Material[]{Material.LARME_DIVINE, Material.POUSSIERE_D_ETOILE};
		}
	}

	// ------------------------------------------------------------------ Avatar des Éléments (Épreuve des Éléments, Temple)

	/**
	 * Avatar des Éléments : il change d'élément toutes les 12 s (6 s en rage), et son attaque principale suit
	 * l'élément du moment. Son attaque secondaire appelle deux serviteurs de cet élément.
	 */
	public static class AvatarDesElements extends Boss {
		@Override
		protected java.util.Set<Pattern> patterns() {
			return java.util.EnumSet.of(Pattern.WAVE, Pattern.LEAP, Pattern.THREAT);
		}

		@Override
		protected net.minecraft.core.particles.ParticleOptions waveFx() {
			return ParticleTypes.FLAME;
		}

		@Override
		protected void onLastStand() {
			addEffect(fx(net.minecraft.world.effect.MobEffects.STRENGTH, 20 * 30, 0));
			affectPlayers(8, p -> p.igniteForSeconds(5));
		}

		@Override
		public boolean usesEndurance() {
			return true;
		}

		private int phase, phaseTimer = 240;

		public AvatarDesElements(EntityType<? extends Zombie> type, Level level) {
			super(type, level, BossEvent.BossBarColor.PURPLE);
		}

		public com.carlostm2.rpgmod.rpg.Element element() {
			return com.carlostm2.rpgmod.rpg.Element.values()[phase];
		}

		@Override
		public void tick() {
			super.tick();
			if (!(level() instanceof ServerLevel)) return;
			var e = element();
			if (tickCount % 4 == 0) {
				double a = tickCount * 0.15;
				for (int i = 0; i < 3; i++) {
					double b = a + i * Math.PI * 2 / 3;
					sl().sendParticles(new DustParticleOptions(e.color, 1.6f), getX() + Math.cos(b) * 1.6, getY() + 2.6, getZ() + Math.sin(b) * 1.6, 1, 0, 0, 0, 0);
				}
			}
			if (--phaseTimer <= 0) {
				phaseTimer = enraged ? 120 : 240;
				phase = (phase + 1) % com.carlostm2.rpgmod.rpg.Element.values().length;
				var ne = element();
				setCustomName(Component.literal("Avatar des Éléments — " + ne.displayName).withColor(ne.color));
				ring(new DustParticleOptions(ne.color, 2.5f), 3, 40);
				sl().playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 3f, 0.6f);
			}
		}

		@Override
		public void onHit(LivingEntity target) {
			switch (element()) {
				case FEU -> target.igniteForSeconds(4f);
				case EAU -> RpgMob.effect(target, MobEffects.SLOWNESS, 60, 1);
				case VENT -> target.setDeltaMovement(target.getDeltaMovement().add(0, 0.6, 0));
				case TERRE -> RpgMob.effect(target, MobEffects.MINING_FATIGUE, 80, 1);
				case FOUDRE -> RpgMob.effect(target, MobEffects.WEAKNESS, 60, 0);
				case LUMIERE -> heal(getMaxHealth() * 0.005f);
				case OMBRE -> RpgMob.effect(target, MobEffects.DARKNESS, 80, 0);
			}
		}

		/** Frappe élémentaire : change selon l'élément du moment. */
		@Override
		protected void abilityA(LivingEntity target) {
			var e = element();
			switch (e) {
				case FEU -> { // anneau de flammes qui s'élargit
					com.carlostm2.rpgmod.spell.Tasks.repeat(3, 6, k -> {
						if (!isAlive()) return false;
						double r = 2 + k * 1.3;
						ring(ParticleTypes.FLAME, r, (int) (r * 10));
						for (Player p : playersAround(r + 0.8)) if (p.distanceTo(this) > r - 1.4 && p.hurtTime == 0) {
							hit(p, dmg(0.9f), 0.5, 0.3);
							p.igniteForSeconds(3f);
						}
						return true;
					});
					sl().playSound(null, getX(), getY(), getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 2f, 0.6f);
				}
				case EAU -> { // raz-de-marée : repousse tout le monde et ralentit
					ring(ParticleTypes.SPLASH, 6, 80);
					for (Player p : playersAround(8)) {
						hit(p, dmg(0.8f), 1.8, 0.4);
						RpgMob.effect(p, MobEffects.SLOWNESS, 80, 2);
					}
					sl().playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_SPLASH, SoundSource.HOSTILE, 2f, 0.5f);
				}
				case VENT -> { // tornade : projette en l'air, puis la chute fait mal
					for (Player p : playersAround(9)) {
						hit(p, dmg(0.5f), 0.2, 1.3);
						sl().sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 1, p.getZ(), 30, 0.5, 1.5, 0.5, 0.05);
					}
					sl().playSound(null, getX(), getY(), getZ(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.HOSTILE, 2f, 0.6f);
				}
				case TERRE -> { // pics sous la cible, avec un temps d'alerte
					Vec3 at = target.position();
					com.carlostm2.rpgmod.spell.Tasks.repeat(4, 5, k -> {
						ring2(at, ParticleTypes.CRIT, 1.8);
						return true;
					});
					com.carlostm2.rpgmod.spell.Tasks.later(22, () -> {
						if (!isAlive()) return;
						sl().sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.DRIPSTONE_BLOCK.defaultBlockState()),
								at.x, at.y + 0.5, at.z, 60, 0.8, 0.8, 0.8, 0.1);
						for (Player p : level().getEntitiesOfClass(Player.class, new net.minecraft.world.phys.AABB(at, at).inflate(2, 2, 2))) hit(p, dmg(1.6f), 0.2, 1.0);
					});
					sl().playSound(null, getX(), getY(), getZ(), SoundEvents.POINTED_DRIPSTONE_LAND, SoundSource.HOSTILE, 2f, 0.5f);
				}
				case FOUDRE -> { // trois éclairs sur les joueurs proches
					List<Player> ps = playersAround(16);
					for (int i = 0; i < Math.min(3, ps.size()); i++) {
						Player p = ps.get(i);
						var bolt = net.minecraft.world.entity.EntityTypes.LIGHTNING_BOLT.create(sl(), EntitySpawnReason.TRIGGERED);
						if (bolt != null) {
							bolt.setPos(p.getX(), p.getY(), p.getZ());
							bolt.setVisualOnly(true);
							sl().addFreshEntity(bolt);
						}
						p.hurtServer(sl(), damageSources().lightningBolt(), dmg(1.1f));
					}
				}
				case LUMIERE -> { // éclat aveuglant et soin
					heal(getMaxHealth() * 0.03f);
					sl().sendParticles(ParticleTypes.END_ROD, getX(), getY() + 2, getZ(), 80, 2, 2, 2, 0.2);
					for (Player p : playersAround(10)) {
						RpgMob.effect(p, MobEffects.BLINDNESS, 50, 0);
						hit(p, dmg(0.6f), 0.4, 0.2);
					}
					sl().playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 2f, 1.4f);
				}
				case OMBRE -> { // pas de l'ombre : réapparaît derrière la cible et frappe
					Vec3 back = target.position().subtract(target.getLookAngle().multiply(1, 0, 1).normalize().scale(2));
					sl().sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 1.5, getZ(), 40, 0.5, 1, 0.5, 0.05);
					teleportTo(back.x, target.getY(), back.z);
					if (target instanceof Player p) {
						hit(p, dmg(1.3f), 0.8, 0.3);
						RpgMob.effect(p, MobEffects.DARKNESS, 100, 0);
					}
					sl().playSound(null, getX(), getY(), getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 2f, 0.5f);
				}
			}
		}

		private void ring2(Vec3 at, net.minecraft.core.particles.ParticleOptions particle, double r) {
			for (int a = 0; a < 16; a++) {
				double ang = Math.PI * 2 * a / 16;
				sl().sendParticles(particle, at.x + Math.cos(ang) * r, at.y + 0.2, at.z + Math.sin(ang) * r, 1, 0, 0, 0, 0);
			}
		}

		/** Convergence : deux serviteurs de l'élément du moment. */
		@Override
		protected void abilityB(LivingEntity target) {
			var types = com.carlostm2.rpgmod.dungeon.ElementTrial.mobsOf(element());
			int n = enraged ? 3 : 2;
			for (int i = 0; i < n; i++) {
				Mob m = types[i % types.length].create(sl(), EntitySpawnReason.MOB_SUMMONED);
				if (m == null) continue;
				double a = getRandom().nextDouble() * Math.PI * 2;
				m.setPos(getX() + Math.cos(a) * 3, getY(), getZ() + Math.sin(a) * 3);
				m.addTag(com.carlostm2.rpgmod.dungeon.ElementTrial.TAG);
				summon(m);
				m.setTarget(target);
			}
			ring(new DustParticleOptions(element().color, 2f), 3, 30);
			sl().playSound(null, getX(), getY(), getZ(), SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.HOSTILE, 2f, 0.7f);
		}

		@Override
		protected Material[] signatureMaterials() {
			return new Material[]{Material.CRISTAL_ELEMENTAIRE, Material.POUSSIERE_D_ETOILE};
		}
	}

	// ------------------------------------------------------------------ Jumeaux du Crépuscule (raid de la Citadelle)

	/**
	 * Deux boss liés : quand l'un tombe alors que l'autre tient encore debout, il n'est qu'« éclipsé » (figé, intouchable)
	 * et son jumeau devient plus dangereux. Si le jumeau n'est pas abattu dans les 30 s, l'éclipsé se relève avec 40 % de
	 * ses PV. Il faut donc les descendre ensemble.
	 */
	public abstract static class Twin extends Boss {
		@Override
		public boolean usesEndurance() {
			return true;
		}

		public static final int WINDOW = 600;
		private boolean eclipsed, finishing;
		private int eclipseTimer;
		private Twin partner;

		/** Jumeaux vivants (registre direct : la recherche par zone ignore les tronçons sans joueur proche). */
		private static final java.util.Set<Twin> LIVE = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

		protected Twin(EntityType<? extends Zombie> type, Level level, BossEvent.BossBarColor color) {
			super(type, level, color);
			LIVE.add(this);
		}

		@Override
		public void remove(RemovalReason reason) {
			LIVE.remove(this);
			super.remove(reason);
		}

		@Override
		protected boolean patternsAllowed() {
			return !eclipsed;
		}

		public boolean eclipsed() {
			return eclipsed;
		}

		protected Twin partner() {
			if (partner != null && !partner.isRemoved()) return partner;
			partner = null;
			for (Twin t : LIVE)
				if (t != this && t.getClass() != getClass() && t.level() == level() && !t.isRemoved() && t.distanceToSqr(this) < 80 * 80) partner = t;
			return partner;
		}

		@Override
		public void setHealth(float h) {
			if (h <= 0 && !finishing && level() instanceof ServerLevel && !eclipsed) {
				Twin p = partner();
				if (p != null && p.isAlive() && !p.eclipsed) {
					super.setHealth(1f);
					eclipse(p);
					return;
				}
			}
			super.setHealth(h);
		}

		private void eclipse(Twin p) {
			eclipsed = true;
			eclipseTimer = WINDOW;
			setNoAi(true);
			setDeltaMovement(Vec3.ZERO);
			sl().playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 3f, 0.5f);
			for (Player pl : playersAround(60))
				com.carlostm2.rpgmod.net.Ui.say(pl, Component.literal("☾ " + getDisplayName().getString() + " est éclipsé ! Abattez " + p.getDisplayName().getString()
						+ " dans les 30 secondes, sinon il se relève.").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
		}

		@Override
		public boolean hurtServer(ServerLevel level, net.minecraft.world.damagesource.DamageSource src, float amount) {
			if (eclipsed && !finishing) {
				level.sendParticles(ParticleTypes.ENCHANT, getX(), getY() + 2, getZ(), 10, 0.6, 1, 0.6, 0.2);
				return false;
			}
			return super.hurtServer(level, src, amount);
		}

		@Override
		public void die(net.minecraft.world.damagesource.DamageSource src) {
			super.die(src);
			Twin p = partner();
			if (p != null && p.isAlive() && p.eclipsed && level() instanceof ServerLevel l) {
				p.finishing = true;
				p.setNoAi(false);
				// le coup de grâce revient au même joueur (quêtes, titres, butin)
				if (src.getEntity() instanceof Player killer) p.hurtServer(l, l.damageSources().playerAttack(killer), Float.MAX_VALUE);
				if (p.isAlive()) p.kill(l);
			}
		}

		@Override
		protected float dmg(float mult) {
			Twin p = partner();
			return super.dmg(mult) * (p != null && p.eclipsed ? 1.3f : 1f);
		}

		@Override
		public void tick() {
			if (eclipsed) {
				timerA = timerB = 999;
				if (level() instanceof ServerLevel l) {
					if (tickCount % 5 == 0) {
						l.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1.5, getZ(), 12, 0.6, 1.2, 0.6, 0.02);
						ring(new DustParticleOptions(0x6A4AA8, 1.5f), 2.2, 16);
					}
					if (--eclipseTimer <= 0) {
						eclipsed = false;
						setNoAi(false);
						super.setHealth(getMaxHealth() * 0.4f);
						timerA = 60;
						timerB = 160;
						l.playSound(null, getX(), getY(), getZ(), SoundEvents.TOTEM_USE, SoundSource.HOSTILE, 2f, 0.7f);
						for (Player pl : playersAround(60))
							com.carlostm2.rpgmod.net.Ui.say(pl, Component.literal(getDisplayName().getString() + " se relève !").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
					}
				}
			}
			super.tick();
		}
	}

	/** Le Roi du Crépuscule : lame solaire en ligne, saut et onde de choc ; ses coups enflamment. */
	public static class RoiDuCrepuscule extends Twin {
		@Override
		protected java.util.Set<Pattern> patterns() {
			return java.util.EnumSet.of(Pattern.LEAP, Pattern.THREAT);
		}

		@Override
		protected void onLastStand() {
			addEffect(fx(net.minecraft.world.effect.MobEffects.STRENGTH, 20 * 30, 1));
		}

		public RoiDuCrepuscule(EntityType<? extends Zombie> type, Level level) {
			super(type, level, BossEvent.BossBarColor.YELLOW);
		}

		@Override
		public void onHit(LivingEntity target) {
			target.igniteForSeconds(3f);
		}

		/** Lame solaire : une ligne de 14 blocs marquée au sol pendant une seconde, puis frappée. */
		@Override
		protected void abilityA(LivingEntity target) {
			Vec3 o = position();
			Vec3 dir = new Vec3(target.getX() - o.x, 0, target.getZ() - o.z);
			if (dir.lengthSqr() < 1e-3) return;
			Vec3 u = dir.normalize();
			com.carlostm2.rpgmod.spell.Tasks.repeat(4, 5, k -> {
				for (int i = 1; i <= 14; i++) sl().sendParticles(ParticleTypes.FLAME, o.x + u.x * i, o.y + 0.2, o.z + u.z * i, 1, 0.1, 0, 0.1, 0);
				return isAlive();
			});
			com.carlostm2.rpgmod.spell.Tasks.later(24, () -> {
				if (!isAlive()) return;
				for (int i = 1; i <= 14; i++) sl().sendParticles(ParticleTypes.END_ROD, o.x + u.x * i, o.y + 1, o.z + u.z * i, 4, 0.2, 0.5, 0.2, 0.02);
				for (Player p : playersAround(16)) {
					Vec3 d = p.position().subtract(o);
					double along = d.x * u.x + d.z * u.z, side = Math.abs(d.x * u.z - d.z * u.x);
					if (along > 0 && along < 15 && side < 1.8) {
						hit(p, dmg(1.6f), 0.6, 0.4);
						p.igniteForSeconds(4f);
					}
				}
				sl().playSound(null, getX(), getY(), getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 2f, 0.5f);
			});
		}

		/** Chute du soleil : bondit vers la cible et retombe en onde de choc. */
		@Override
		protected void abilityB(LivingEntity target) {
			Vec3 d = target.position().subtract(position());
			setDeltaMovement(d.x * 0.18, 1.15, d.z * 0.18);
			needsSync = true;
			com.carlostm2.rpgmod.spell.Tasks.later(26, () -> {
				if (!isAlive()) return;
				ring(ParticleTypes.FLAME, 3, 30);
				ring(ParticleTypes.LAVA, 5, 20);
				for (Player p : playersAround(6)) hit(p, dmg(1.3f), 1.4, 0.6);
				sl().playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2f, 0.7f);
			});
		}

		@Override
		protected Material[] signatureMaterials() {
			return new Material[]{Material.LARME_DIVINE, Material.CENDRE_D_ECLIPSE};
		}
	}

	/** La Dame de la Nuit : marques d'ombre sous les joueurs, reflets et téléportation ; ses coups aveuglent. */
	public static class DameDeLaNuit extends Twin {
		@Override
		protected java.util.Set<Pattern> patterns() {
			return java.util.EnumSet.of(Pattern.BLINK);
		}

		@Override
		protected void onLastStand() {
			addEffect(fx(net.minecraft.world.effect.MobEffects.INVISIBILITY, 60, 0));
			affectPlayers(14, p -> p.addEffect(fx(net.minecraft.world.effect.MobEffects.DARKNESS, 120, 0)));
		}

		public DameDeLaNuit(EntityType<? extends Zombie> type, Level level) {
			super(type, level, BossEvent.BossBarColor.BLUE);
		}

		@Override
		public void onHit(LivingEntity target) {
			RpgMob.effect(target, MobEffects.DARKNESS, 60, 0);
		}

		/** Marques de la nuit : un cercle sous chacun des trois joueurs les plus proches, qui éclate 1,5 s plus tard. */
		@Override
		protected void abilityA(LivingEntity target) {
			List<Player> ps = playersAround(18);
			for (int i = 0; i < Math.min(3, ps.size()); i++) {
				Vec3 at = ps.get(i).position();
				com.carlostm2.rpgmod.spell.Tasks.repeat(5, 6, k -> {
					for (int a = 0; a < 14; a++) {
						double ang = Math.PI * 2 * a / 14;
						sl().sendParticles(ParticleTypes.WITCH, at.x + Math.cos(ang) * 2, at.y + 0.2, at.z + Math.sin(ang) * 2, 1, 0, 0, 0, 0);
					}
					return isAlive();
				});
				com.carlostm2.rpgmod.spell.Tasks.later(30, () -> {
					if (!isAlive()) return;
					sl().sendParticles(ParticleTypes.SQUID_INK, at.x, at.y + 0.5, at.z, 30, 0.8, 0.5, 0.8, 0.05);
					for (Player p : level().getEntitiesOfClass(Player.class, new net.minecraft.world.phys.AABB(at, at).inflate(2, 2, 2))) {
						hit(p, dmg(1.2f), 0.3, 0.3);
						RpgMob.effect(p, MobEffects.WITHER, 60, 1);
					}
				});
			}
			sl().playSound(null, getX(), getY(), getZ(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.HOSTILE, 2f, 0.6f);
		}

		/** Reflets : disparaît, reparaît plus loin et laisse deux reflets derrière elle. */
		@Override
		protected void abilityB(LivingEntity target) {
			Vec3 from = position();
			int n = enraged ? 3 : 2;
			for (int i = 0; i < n; i++) {
				Mob m = Monsters.CULTISTE_DU_NEANT.create(sl(), EntitySpawnReason.MOB_SUMMONED);
				if (m == null) continue;
				m.setPos(from.x + getRandom().nextDouble() * 2 - 1, from.y, from.z + getRandom().nextDouble() * 2 - 1);
				m.setCustomName(Component.literal("Reflet de la Dame").withStyle(ChatFormatting.BLUE));
				summon(m);
				m.setTarget(target);
			}
			double a = getRandom().nextDouble() * Math.PI * 2;
			teleportTo(target.getX() + Math.cos(a) * 8, target.getY(), target.getZ() + Math.sin(a) * 8);
			sl().sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1.5, getZ(), 50, 0.6, 1, 0.6, 0.2);
			sl().playSound(null, getX(), getY(), getZ(), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.HOSTILE, 2f, 0.8f);
		}

		@Override
		protected Material[] signatureMaterials() {
			return new Material[]{Material.LARME_DIVINE, Material.POUSSIERE_D_ETOILE};
		}
	}

	// ------------------------------------------------------------------ Boss du Nether et de l'End

	/** Souverain des Braises (Nether, niveau 120) : pluie de cendres annoncée au sol, geysers de lave en couronne. */
	public static class SouverainDesBraises extends Boss {
		@Override
		protected java.util.Set<Pattern> patterns() {
			return java.util.EnumSet.of(Pattern.WAVE);
		}

		@Override
		protected net.minecraft.core.particles.ParticleOptions waveFx() {
			return ParticleTypes.FLAME;
		}

		@Override
		protected void onLastStand() {
			addEffect(fx(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, 20 * 60, 0));
			affectPlayers(10, p -> p.igniteForSeconds(6));
		}

		public SouverainDesBraises(EntityType<? extends Zombie> type, Level level) {
			super(type, level, BossEvent.BossBarColor.RED);
		}

		@Override
		public void onHit(LivingEntity target) {
			target.igniteForSeconds(4f);
		}

		/** Pluie de cendres : un cercle de flammes sous chaque joueur proche, puis l'impact 1,5 s plus tard. */
		@Override
		protected void abilityA(LivingEntity target) {
			for (Player p : playersAround(20)) {
				Vec3 at = p.position();
				com.carlostm2.rpgmod.spell.Tasks.repeat(5, 6, k -> {
					for (int a = 0; a < 12; a++) {
						double ang = Math.PI * 2 * a / 12;
						sl().sendParticles(ParticleTypes.FLAME, at.x + Math.cos(ang) * 2.2, at.y + 0.2, at.z + Math.sin(ang) * 2.2, 1, 0, 0, 0, 0);
					}
					return isAlive();
				});
				com.carlostm2.rpgmod.spell.Tasks.later(30, () -> {
					if (!isAlive()) return;
					sl().sendParticles(ParticleTypes.LAVA, at.x, at.y + 1, at.z, 25, 0.8, 0.6, 0.8, 0.1);
					sl().sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.5, at.z, 1, 0, 0, 0, 0);
					for (Player q : level().getEntitiesOfClass(Player.class, new net.minecraft.world.phys.AABB(at, at).inflate(2.4, 2, 2.4))) {
						hit(q, dmg(1.4f), 0.4, 0.5);
						q.igniteForSeconds(5f);
					}
				});
			}
			sl().playSound(null, getX(), getY(), getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 2f, 0.5f);
		}

		/** Geysers : une couronne de colonnes de lave qui s'élargit autour du Souverain. */
		@Override
		protected void abilityB(LivingEntity target) {
			com.carlostm2.rpgmod.spell.Tasks.repeat(4, 5, k -> {
				if (!isAlive()) return false;
				double r = 2.5 + k * 1.6;
				for (int a = 0; a < 10; a++) {
					double ang = Math.PI * 2 * a / 10 + k * 0.3;
					double x = getX() + Math.cos(ang) * r, z = getZ() + Math.sin(ang) * r;
					sl().sendParticles(ParticleTypes.FLAME, x, getY() + 0.5, z, 6, 0.15, 1.2, 0.15, 0.02);
				}
				for (Player p : playersAround(r + 1)) if (p.distanceTo(this) > r - 1.5 && p.hurtTime == 0) hit(p, dmg(1.0f), 0.8, 0.7);
				return true;
			});
			sl().playSound(null, getX(), getY(), getZ(), SoundEvents.LAVA_POP, SoundSource.HOSTILE, 3f, 0.6f);
		}

		@Override
		protected Material[] signatureMaterials() {
			return new Material[]{Material.COEUR_DE_MAGMA, Material.PYROLITHE_BRUTE, Material.SANGUINITE};
		}
	}

	/** Archonte du Vide (End, niveau 175) : rayon du néant annoncé, effondrement qui attire puis explose. */
	public static class ArchonteDuVide extends Boss {
		@Override
		protected java.util.Set<Pattern> patterns() {
			return java.util.EnumSet.of(Pattern.BLINK, Pattern.WAVE);
		}

		@Override
		protected net.minecraft.core.particles.ParticleOptions waveFx() {
			return ParticleTypes.SQUID_INK;
		}

		@Override
		protected void onLastStand() {
			affectPlayers(12, p -> p.addEffect(fx(net.minecraft.world.effect.MobEffects.WITHER, 120, 1)));
		}

		public ArchonteDuVide(EntityType<? extends Zombie> type, Level level) {
			super(type, level, BossEvent.BossBarColor.PURPLE);
		}

		@Override
		public void onHit(LivingEntity target) {
			RpgMob.effect(target, MobEffects.LEVITATION, 20, 0);
		}

		/** Rayon du néant : une ligne de 18 blocs marquée pendant une seconde, puis tirée. */
		@Override
		protected void abilityA(LivingEntity target) {
			Vec3 o = position().add(0, 1.5, 0);
			Vec3 dir = target.position().add(0, 1, 0).subtract(o);
			if (dir.lengthSqr() < 1e-3) return;
			Vec3 u = dir.normalize();
			com.carlostm2.rpgmod.spell.Tasks.repeat(4, 5, k -> {
				for (int i = 1; i <= 18; i++) sl().sendParticles(ParticleTypes.PORTAL, o.x + u.x * i, o.y + u.y * i, o.z + u.z * i, 2, 0.05, 0.05, 0.05, 0);
				return isAlive();
			});
			com.carlostm2.rpgmod.spell.Tasks.later(24, () -> {
				if (!isAlive()) return;
				for (int i = 1; i <= 18; i++) sl().sendParticles(ParticleTypes.WITCH, o.x + u.x * i, o.y + u.y * i, o.z + u.z * i, 4, 0.2, 0.2, 0.2, 0.01);
				for (Player p : playersAround(20)) {
					Vec3 d = p.position().add(0, 1, 0).subtract(o);
					double along = d.dot(u);
					if (along > 0 && along < 19 && d.subtract(u.scale(along)).length() < 1.8) hit(p, dmg(1.6f), 0.5, 0.3);
				}
				sl().playSound(null, getX(), getY(), getZ(), SoundEvents.ENDER_DRAGON_SHOOT, SoundSource.HOSTILE, 2f, 0.7f);
			});
		}

		/** Effondrement : attire les joueurs vers l'Archonte pendant 1,5 s, puis une explosion de vide. */
		@Override
		protected void abilityB(LivingEntity target) {
			com.carlostm2.rpgmod.spell.Tasks.repeat(3, 10, k -> {
				if (!isAlive()) return false;
				for (Player p : playersAround(14)) {
					Vec3 d = position().subtract(p.position()).normalize().scale(0.35);
					p.setDeltaMovement(d.x, 0.05, d.z);
					p.needsSync = true;
					if (p instanceof ServerPlayer sp) com.carlostm2.rpgmod.spell.Caster.setVelocity(sp, p.getDeltaMovement());
				}
				ring(ParticleTypes.REVERSE_PORTAL, 6 - k * 0.5, 24);
				return true;
			});
			com.carlostm2.rpgmod.spell.Tasks.later(32, () -> {
				if (!isAlive()) return;
				ring(ParticleTypes.WITCH, 4, 40);
				for (Player p : playersAround(5)) hit(p, dmg(1.5f), 1.6, 0.6);
				sl().playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2f, 0.5f);
			});
		}

		@Override
		protected Material[] signatureMaterials() {
			return new Material[]{Material.ECAILLE_D_OMBRE, Material.NEANTITE_BRUTE, Material.ETHERIUM};
		}
	}
}
