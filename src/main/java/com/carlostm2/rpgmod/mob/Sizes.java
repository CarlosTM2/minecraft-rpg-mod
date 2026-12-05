package com.carlostm2.rpgmod.mob;

import com.carlostm2.rpgmod.RpgMod;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Tailles de monstres : la plupart sont « normaux », mais on croise parfois des avortons rapides et fragiles, des
 * grands plus coriaces, et très rarement un colosse — énorme, lent, dangereux, et généreux en butin.
 */
public final class Sizes {
	public enum Size {
		MINUSCULE("minuscule", "Avorton", 0.55, -0.4, -0.2, 0.25, 0.6, ChatFormatting.GRAY),
		GRAND("grand", "Grand", 1.35, 0.8, 0.3, -0.1, 1.6, ChatFormatting.YELLOW),
		COLOSSE("colosse", "Colosse", 1.9, 3.0, 0.8, -0.2, 3.5, ChatFormatting.GOLD);

		public final String id, label;
		public final double scale, health, damage, speed;
		/** Multiplicateur de butin et d'XP. */
		public final double reward;
		public final ChatFormatting color;

		Size(String id, String label, double scale, double health, double damage, double speed, double reward, ChatFormatting color) {
			this.id = id;
			this.label = label;
			this.scale = scale;
			this.health = health;
			this.damage = damage;
			this.speed = speed;
			this.reward = reward;
			this.color = color;
		}
	}

	public static final String TAG = "rpgmod_taille_";
	private static final Identifier HP = RpgMod.id("taille_pv"), DMG = RpgMod.id("taille_degats"), SPD = RpgMod.id("taille_vitesse"),
			SCALE = RpgMod.id("taille_echelle"), STEP = RpgMod.id("taille_pas"), KB = RpgMod.id("taille_recul"), PUNCH = RpgMod.id("taille_frappe"),
			JITTER = RpgMod.id("taille_variation");
	/** Taille totale maximale (le modèle reste lisible et passe encore sous un plafond de grotte haut). */
	private static final double MAX_SCALE = 3.0;

	private Sizes() {
	}

	public static Size of(LivingEntity e) {
		for (Size s : Size.values()) if (e.entityTags().contains(TAG + s.id)) return s;
		return null;
	}

	public static double reward(LivingEntity e) {
		Size s = of(e);
		return s == null ? 1 : s.reward;
	}

	/** Tirage à l'apparition d'un monstre ordinaire. */
	public static void roll(Mob m, int level, RandomSource r) {
		if (m instanceof Bosses.Boss || m instanceof net.minecraft.world.entity.monster.cubemob.Slime || m.hasCustomName()) return;
		if (m.entityTags().stream().anyMatch(t -> t.startsWith(TAG))) return;
		// Pas deux monstres pareils : ±7 % de taille, sans effet sur les stats.
		var sc = m.getAttribute(Attributes.SCALE);
		if (sc != null && sc.getModifier(JITTER) == null)
			sc.addOrReplacePermanentModifier(new AttributeModifier(JITTER, (r.nextDouble() - 0.5) * 0.14, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		double f = r.nextDouble();
		Size s = f < 0.004 + level / 20000.0 && level >= 14 ? Size.COLOSSE : f < 0.06 ? Size.GRAND : f < 0.14 ? Size.MINUSCULE : null;
		// Un colosse n'apparaît que s'il a la place (sinon il serait coincé dans la roche) : il devient « grand ».
		if (s == Size.COLOSSE && !roomFor(m, Size.COLOSSE.scale)) s = Size.GRAND;
		if (s == Size.GRAND && !roomFor(m, Size.GRAND.scale)) s = null;
		if (s == null) return;
		m.addTag(TAG + s.id);
		apply(m, s);
		m.setHealth(m.getMaxHealth());
		if (s == Size.COLOSSE) {
			m.setCustomName(Component.literal("Colosse — ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD).append(m.getType().getDescription()));
			m.setCustomNameVisible(true);
		}
	}

	/** Impose une taille (donjons : chaque salle a ses avortons, ses grands et parfois un colosse). */
	public static void force(Mob m, Size s) {
		if (m instanceof Bosses.Boss || m.entityTags().stream().anyMatch(t -> t.startsWith(TAG))) return;
		m.addTag(TAG + s.id);
		apply(m, s);
		m.setHealth(m.getMaxHealth());
		if (s == Size.COLOSSE && !m.hasCustomName()) {
			m.setCustomName(Component.literal("Colosse — ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD).append(m.getType().getDescription()));
			m.setCustomNameVisible(true);
		}
	}

	/** Réapplique les modificateurs (au rechargement du monde). */
	public static void reload(Mob m) {
		Size s = of(m);
		if (s != null) apply(m, s);
	}

	/** Vrai si la boîte du monstre agrandie de {@code k} tient dans l'air libre là où il apparaît. */
	private static boolean roomFor(Mob m, double k) {
		var bb = m.getBoundingBox();
		double w = bb.getXsize() * k, h = bb.getYsize() * k;
		var big = new net.minecraft.world.phys.AABB(m.getX() - w / 2, m.getY(), m.getZ() - w / 2, m.getX() + w / 2, m.getY() + h, m.getZ() + w / 2);
		return m.level().noCollision(big);
	}

	private static void apply(Mob m, Size s) {
		// L'échelle de base (bestiaire, variation) compte : un troll déjà énorme ne dépasse pas MAX_SCALE en colosse.
		var sc = m.getAttribute(Attributes.SCALE);
		double scale = s.scale;
		if (sc != null) {
			sc.removeModifier(SCALE);
			double base = Math.max(0.1, sc.getValue());
			if (base * scale > MAX_SCALE) scale = Math.max(1.0, MAX_SCALE / base);
		}
		mod(sc, SCALE, scale - 1);
		// Les grands enjambent les marches et ne reculent presque plus sous les coups ; les colosses projettent.
		if (s != Size.MINUSCULE) {
			setAdd(m.getAttribute(Attributes.STEP_HEIGHT), STEP, s == Size.COLOSSE ? 0.9 : 0.4);
			setAdd(m.getAttribute(Attributes.KNOCKBACK_RESISTANCE), KB, s == Size.COLOSSE ? 0.8 : 0.3);
			if (s == Size.COLOSSE) setAdd(m.getAttribute(Attributes.ATTACK_KNOCKBACK), PUNCH, 1.0);
		}
		mod(m.getAttribute(Attributes.MAX_HEALTH), HP, s.health);
		mod(m.getAttribute(Attributes.ATTACK_DAMAGE), DMG, s.damage);
		mod(m.getAttribute(Attributes.MOVEMENT_SPEED), SPD, s.speed);
	}

	private static void setAdd(AttributeInstance inst, Identifier id, double v) {
		if (inst == null) return;
		inst.addOrReplacePermanentModifier(new AttributeModifier(id, v, AttributeModifier.Operation.ADD_VALUE));
	}

	private static void mod(AttributeInstance inst, Identifier id, double v) {
		if (inst == null) return;
		inst.addOrReplacePermanentModifier(new AttributeModifier(id, v, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
	}
}
