package com.carlostm2.rpgmod.mob;

import com.carlostm2.rpgmod.RpgMod;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Champions (inspirés de Diablo / Wynncraft) : environ 1 monstre sur 25 naît avec un pouvoir. Plus solide,
 * nommé, entouré de particules, il donne plus d'XP (ses PV comptent) et lâche un butin supplémentaire.
 */
public final class Champions {
	public static final String TAG = "rpgmod_champion";

	public enum Affix {
		BLINDE("blindé", ChatFormatting.GRAY), VELOCE("véloce", ChatFormatting.AQUA), VAMPIRIQUE("vampirique", ChatFormatting.DARK_RED),
		EXPLOSIF("explosif", ChatFormatting.GOLD), INVOCATEUR("invocateur", ChatFormatting.DARK_PURPLE), GLACIAL("glacial", ChatFormatting.BLUE),
		FOUDROYANT("foudroyant", ChatFormatting.YELLOW);

		public final String label;
		public final ChatFormatting color;

		Affix(String label, ChatFormatting color) {
			this.label = label;
			this.color = color;
		}
	}

	private static final Set<Mob> LIVE = Collections.newSetFromMap(new WeakHashMap<>());
	public static final double NAME_RANGE = 15;
	private static final float CHANCE = 0.015f; // plus rares (avant 4 %)

	private Champions() {
	}

	public static void init() {
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(srv -> {
			LIVE.clear();
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 20 != 0) return;
			List<Mob> list = new ArrayList<>(LIVE);
			for (Mob m : list) {
				if (m.isRemoved() || !m.isAlive()) {
					LIVE.remove(m);
					continue;
				}
				tick(m);
			}
		});
		// Nom du champion visible seulement quand un joueur est à 15 blocs ou moins.
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 10 != 5) return;
			for (Mob m : new ArrayList<>(LIVE)) {
				if (m.isRemoved()) continue;
				boolean near = m.level().getNearestPlayer(m, NAME_RANGE) != null;
				if (m.isCustomNameVisible() != near) m.setCustomNameVisible(near);
			}
		});
		// Pouvoirs au contact.
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (!(source.getEntity() instanceof Mob m) || taken <= 0) return;
			Affix a = affix(m);
			if (a == null) return;
			switch (a) {
				case VAMPIRIQUE -> m.heal(taken * 0.5f);
				case GLACIAL -> {
					entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 2));
					entity.setTicksFrozen(Math.min(300, entity.getTicksFrozen() + 60));
				}
				default -> {
				}
			}
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (!(entity instanceof Mob m) || affix(m) != Affix.EXPLOSIF) return;
			ServerLevel l = (ServerLevel) m.level();
			l.sendParticles(ParticleTypes.EXPLOSION_EMITTER, m.getX(), m.getY() + 1, m.getZ(), 1, 0, 0, 0, 0);
			l.playSound(null, m.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.5f, 0.9f);
			for (Player p : l.getEntitiesOfClass(Player.class, m.getBoundingBox().inflate(4))) {
				p.hurtServer(l, l.damageSources().explosion(m, m), Math.max(4f, p.getMaxHealth() * 0.25f));
			}
		});
	}

	public static Affix affix(LivingEntity e) {
		for (String t : e.entityTags()) {
			if (t.startsWith(TAG + "_")) {
				try {
					return Affix.valueOf(t.substring(TAG.length() + 1));
				} catch (IllegalArgumentException ex) {
					return null;
				}
			}
		}
		return null;
	}

	public static boolean is(LivingEntity e) {
		return e.entityTags().contains(TAG);
	}

	/** Appelé quand un monstre apparaît pour la première fois dans le monde. */
	public static void maybePromote(Mob m, int level) {
		if (!(m instanceof net.minecraft.world.entity.monster.Enemy) || m instanceof Bosses.Boss || m instanceof TurretEntity || level < 5) return;
		if (m.entityTags().contains(com.carlostm2.rpgmod.kingdom.Kingdoms.NPC_TAG)) return;
		if (m.level().getRandom().nextFloat() >= CHANCE * com.carlostm2.rpgmod.event.WorldEvents.championFactor()) return;
		promote(m, Affix.values()[m.level().getRandom().nextInt(Affix.values().length)]);
	}

	public static void promote(Mob m, Affix a) {
		m.addTag(TAG);
		m.addTag(TAG + "_" + a.name());
		bonuses(m, a);
		m.setHealth(m.getMaxHealth());
		m.setPersistenceRequired();
		m.setCustomName(Component.literal("Champion " + a.label + " — ").withStyle(a.color, ChatFormatting.BOLD)
				.append(m.getType().getDescription().copy().withStyle(ChatFormatting.WHITE)));
		m.setCustomNameVisible(m.level().getNearestPlayer(m, NAME_RANGE) != null);
		LIVE.add(m);
	}

	/** Bonus d'attributs du champion (modificateurs permanents, sauvegardés avec le monstre, identifiants fixes). */
	static void bonuses(Mob m, Affix a) {
		add(m, Attributes.MAX_HEALTH, 1.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		add(m, Attributes.ATTACK_DAMAGE, 0.3, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		add(m, Attributes.SCALE, 0.25, AttributeModifier.Operation.ADD_VALUE);
		switch (a) {
			case BLINDE -> {
				add(m, Attributes.ARMOR, 12, AttributeModifier.Operation.ADD_VALUE);
				add(m, Attributes.KNOCKBACK_RESISTANCE, 0.8, AttributeModifier.Operation.ADD_VALUE);
			}
			case VELOCE -> add(m, Attributes.MOVEMENT_SPEED, 0.45, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
			default -> {
			}
		}
	}

	/**
	 * Un champion rechargé depuis la sauvegarde reprend ses pouvoirs. Ses bonus sont sauvegardés ; pour les
	 * champions d'anciennes versions (bonus perdus), on les remet sans toucher à ses PV actuels.
	 */
	public static void onLoad(Mob m) {
		if (!is(m)) return;
		LIVE.add(m);
		AttributeInstance hp = m.getAttribute(Attributes.MAX_HEALTH);
		Affix a = affix(m);
		if (a != null && hp != null && hp.getModifier(RpgMod.id("champion_" + Attributes.MAX_HEALTH.getRegisteredName().replace(":", "_"))) == null) {
			float health = m.getHealth();
			bonuses(m, a);
			m.setHealth(Math.min(health, m.getMaxHealth()));
		}
	}

	private static void add(Mob m, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> a, double v, AttributeModifier.Operation op) {
		AttributeInstance inst = m.getAttribute(a);
		if (inst != null) inst.addOrReplacePermanentModifier(new AttributeModifier(RpgMod.id("champion_" + a.getRegisteredName().replace(":", "_")), v, op));
	}

	private static void tick(Mob m) {
		ServerLevel l = (ServerLevel) m.level();
		Affix a = affix(m);
		if (a == null) return;
		RandomSource r = l.getRandom();
		l.sendParticles(a == Affix.GLACIAL ? ParticleTypes.SNOWFLAKE : a == Affix.EXPLOSIF ? ParticleTypes.FLAME
						: a == Affix.VAMPIRIQUE ? ParticleTypes.DAMAGE_INDICATOR : a == Affix.INVOCATEUR ? ParticleTypes.WITCH : ParticleTypes.ENCHANTED_HIT,
				m.getX(), m.getY() + m.getBbHeight() * 0.6, m.getZ(), 4, 0.4, 0.5, 0.4, 0.01);
		LivingEntity target = m.getTarget();
		if (target == null || m.distanceToSqr(target) > 400) return;
		long t = l.getGameTime();
		if (a == Affix.INVOCATEUR && t % 200 < 20 && countMinions(m) < 4) {
			for (int i = 0; i < 2; i++) {
				Mob s = (Mob) m.getType().create(l, EntitySpawnReason.MOB_SUMMONED);
				if (s == null) continue;
				s.setPos(m.getX() + r.nextInt(5) - 2, m.getY(), m.getZ() + r.nextInt(5) - 2);
				s.addTag("rpgmod_sbire");
				int lvl = com.carlostm2.rpgmod.world.MobLevels.get(m);
				((net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) s).setAttached(com.carlostm2.rpgmod.world.MobLevels.LEVEL, Math.max(1, lvl - 3));
				com.carlostm2.rpgmod.world.MobLevels.apply(s, Math.max(1, lvl - 3));
				s.setHealth(s.getMaxHealth());
				s.setTarget(target);
				l.addFreshEntity(s);
				l.sendParticles(ParticleTypes.LARGE_SMOKE, s.getX(), s.getY() + 0.5, s.getZ(), 8, 0.3, 0.4, 0.3, 0.02);
			}
		}
		if (a == Affix.FOUDROYANT && t % 160 < 20 && target instanceof ServerPlayer p) {
			var bolt = net.minecraft.world.entity.EntityTypes.LIGHTNING_BOLT.create(l, EntitySpawnReason.TRIGGERED);
			if (bolt != null) {
				bolt.setPos(p.getX(), p.getY(), p.getZ());
				bolt.setVisualOnly(true);
				l.addFreshEntity(bolt);
			}
			p.hurtServer(l, l.damageSources().lightningBolt(), Math.max(3f, p.getMaxHealth() * 0.12f));
		}
	}

	private static int countMinions(Mob m) {
		return m.level().getEntitiesOfClass(Mob.class, m.getBoundingBox().inflate(12), e -> e.entityTags().contains("rpgmod_sbire")).size();
	}
}
