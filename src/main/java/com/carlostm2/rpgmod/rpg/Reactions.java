package com.carlostm2.rpgmod.rpg;

import com.carlostm2.rpgmod.spell.Effects;
import com.carlostm2.rpgmod.spell.FloatingText;
import com.carlostm2.rpgmod.spell.Fx;
import com.carlostm2.rpgmod.spell.Tasks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Réactions élémentaires : un coup d'un élément sur une cible déjà marquée par un AUTRE élément (dans les 5 s)
 * déclenche une réaction, puis efface la marque. Seul, on combine l'élément de son arme avec celui de ses sorts ;
 * en groupe, on combine les éléments de chacun.
 */
public final class Reactions {
	public static final int MARK_TICKS = 100;

	public enum Reaction {
		VAPEUR("Vapeur", 0xD6EAF8, 1.5f, "dégâts ×1,5 et aveugle les ennemis à 3 blocs", Element.FEU, Element.EAU),
		TORNADE_DE_FEU("Tornade de feu", 0xFF7043, 1.3f, "enflamme les ennemis à 4 blocs (40 % des dégâts)", Element.FEU, Element.VENT),
		MAGMA("Magma", 0xD35400, 1.3f, "ralentit fortement et brûle les ennemis à 3 blocs", Element.FEU, Element.TERRE),
		SURCHAUFFE("Surchauffe", 0xF5B041, 1.4f, "explosion : 50 % des dégâts aux ennemis à 3 blocs", Element.FEU, Element.FOUDRE),
		ELECTROCUTION("Électrocution", 0x5DADE2, 1.3f, "arc électrique : 60 % des dégâts à 4 ennemis, étourdit 1 s", Element.EAU, Element.FOUDRE),
		BLIZZARD("Blizzard", 0xAED6F1, 1.2f, "gèle les ennemis à 4 blocs (immobiles 2 s)", Element.EAU, Element.VENT),
		BOUE("Boue", 0x7E5109, 1.2f, "enlise la cible : immobile 3 s, +15 % de dégâts subis", Element.EAU, Element.TERRE),
		TEMPETE("Tempête", 0xA3E4D7, 1.3f, "foudre en chaîne : 40 % des dégâts à 3 ennemis, repousse", Element.VENT, Element.FOUDRE),
		TEMPETE_DE_SABLE("Tempête de sable", 0xD4AC0D, 1.2f, "aveugle et affaiblit les ennemis à 4 blocs", Element.VENT, Element.TERRE),
		SURCHARGE("Surcharge", 0xF4D03F, 1.4f, "étourdit la cible 1,5 s", Element.TERRE, Element.FOUDRE),
		ECLIPSE("Éclipse", 0x9B59B6, 2.0f, "dégâts doublés", Element.LUMIERE, Element.OMBRE),
		PURIFICATION("Purification", 0xFDFEFE, 1.2f, "soigne les alliés proches de 15 % des dégâts", Element.LUMIERE, null),
		CORRUPTION("Corruption", 0x6C3483, 1.2f, "+20 % de dégâts subis pendant 6 s", Element.OMBRE, null);

		public final String displayName;
		public final int color;
		public final float mult;
		public final String effect;
		final Element a, b;

		Reaction(String displayName, int color, float mult, String effect, Element a, Element b) {
			this.displayName = displayName;
			this.color = color;
			this.mult = mult;
			this.effect = effect;
			this.a = a;
			this.b = b;
		}

		/** Les deux éléments ({@code b} nul : Lumière ou Ombre avec n'importe quel autre). */
		public String recipe() {
			return a.displayName + " + " + (b == null ? "tout autre élément" : b.displayName);
		}
	}

	private record Mark(Element element, long tick, UUID by) {
	}

	private static final Map<UUID, Mark> MARKS = new HashMap<>();
	public static int triggered;

	private Reactions() {
	}

	/** La réaction de deux éléments différents. */
	public static Reaction of(Element x, Element y) {
		if (x == null || y == null || x == y) return null;
		for (Reaction r : Reaction.values()) {
			if (r.b != null && ((r.a == x && r.b == y) || (r.a == y && r.b == x))) return r;
		}
		if (x == Element.OMBRE || y == Element.OMBRE) return Reaction.CORRUPTION;
		if (x == Element.LUMIERE || y == Element.LUMIERE) return Reaction.PURIFICATION;
		return null;
	}

	/** Élément qui marque actuellement la cible (pour l'affichage), ou null. */
	public static Element markOf(LivingEntity t, long now) {
		Mark m = MARKS.get(t.getUUID());
		return m != null && now - m.tick <= MARK_TICKS ? m.element : null;
	}

	/**
	 * Mode des réactions : en « groupe » (par défaut), seule la marque posée par UN AUTRE joueur réagit — chaque joueur
	 * garde un seul élément et les réactions deviennent un jeu d'équipe. En « solo », le même joueur peut aussi
	 * combiner l'élément de son arme et celui de ses sorts. Réglable par /rpg reactions groupe|solo.
	 */
	public static final net.fabricmc.fabric.api.attachment.v1.AttachmentType<Boolean> SOLO = net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry.create(
			com.carlostm2.rpgmod.RpgMod.id("reactions_solo"), b -> b.persistent(com.mojang.serialization.Codec.BOOL).initializer(() -> false));

	public static boolean solo(ServerLevel l) {
		return ((net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) l.getServer().overworld()).getAttachedOrElse(SOLO, false);
	}

	public static void setSolo(ServerLevel l, boolean v) {
		((net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) l.getServer().overworld()).setAttached(SOLO, v);
	}

	private static final ThreadLocal<Boolean> BUSY = ThreadLocal.withInitial(() -> false);

	/**
	 * Appelé à chaque coup élémentaire d'un joueur. Pose la marque, ou déclenche la réaction si la cible porte la marque
	 * d'un autre élément. Renvoie la réaction (ou null) ; le multiplicateur s'applique au coup en cours.
	 */
	public static Reaction hit(ServerPlayer p, LivingEntity victim, Element el, float damage) {
		if (BUSY.get() || el == null || !victim.isAlive()) return null;
		ServerLevel level = (ServerLevel) p.level();
		long now = level.getGameTime();
		Mark m = MARKS.get(victim.getUUID());
		if (MARKS.size() > 2048) MARKS.entrySet().removeIf(e -> now - e.getValue().tick > MARK_TICKS);
		if (m == null || now - m.tick > MARK_TICKS || m.element == el || (!solo(level) && m.by.equals(p.getUUID()))) {
			MARKS.put(victim.getUUID(), new Mark(el, now, p.getUUID()));
			return null;
		}
		Reaction r = of(m.element, el);
		MARKS.remove(victim.getUUID());
		if (r == null) return null;
		triggered++;
		final float dmg = damage * r.mult;
		Tasks.later(0, () -> effect(p, level, victim, r, dmg));
		return r;
	}

	private static void effect(ServerPlayer p, ServerLevel level, LivingEntity t, Reaction r, float dmg) {
		BUSY.set(true);
		try {
			var c = t.position().add(0, t.getBbHeight() / 2, 0);
			ParticleOptions part = switch (r) {
				case VAPEUR -> ParticleTypes.CLOUD;
				case TORNADE_DE_FEU, MAGMA, SURCHAUFFE -> ParticleTypes.FLAME;
				case ELECTROCUTION, TEMPETE, SURCHARGE -> ParticleTypes.ELECTRIC_SPARK;
				case BLIZZARD -> ParticleTypes.SNOWFLAKE;
				case BOUE, TEMPETE_DE_SABLE -> ParticleTypes.MYCELIUM;
				case ECLIPSE, CORRUPTION -> ParticleTypes.SQUID_INK;
				case PURIFICATION -> ParticleTypes.END_ROD;
			};
			level.sendParticles(part, c.x, c.y, c.z, 40, 1.2, 0.8, 1.2, 0.08);
			level.playSound(null, t.blockPosition(), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.PLAYERS, 0.8f, 1.4f);
			FloatingText.show(level, c.add(0, 1.2, 0), Component.literal("✦ " + r.displayName + " !")
					.withStyle(s -> s.withColor(r.color).withBold(true)), 26);
			switch (r) {
				case VAPEUR -> {
					for (LivingEntity e : enemies(level, p, t, 3)) e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0), p);
				}
				case TORNADE_DE_FEU -> {
					for (LivingEntity e : enemies(level, p, t, 4)) {
						e.igniteForSeconds(4f);
						if (e != t) hurt(level, p, e, dmg * 0.4f);
					}
				}
				case MAGMA -> {
					for (LivingEntity e : enemies(level, p, t, 3)) {
						e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 2), p);
						e.igniteForSeconds(3f);
					}
				}
				case SURCHAUFFE -> {
					level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 1, 0, 0, 0, 0);
					for (LivingEntity e : enemies(level, p, t, 3)) if (e != t) hurt(level, p, e, dmg * 0.5f);
				}
				case ELECTROCUTION -> {
					int n = 0;
					for (LivingEntity e : enemies(level, p, t, 4)) {
						if (e != t && n++ < 4) hurt(level, p, e, dmg * 0.6f);
						Effects.apply(e, Fx.STUN, 20, 1, p);
					}
				}
				case BLIZZARD -> {
					for (LivingEntity e : enemies(level, p, t, 4)) {
						e.setTicksFrozen(200);
						if (!Effects.has(e, Fx.ANCHOR)) Effects.apply(e, Fx.CHAINED, 40, 1, p);
					}
				}
				case BOUE -> {
					if (!Effects.has(t, Fx.ANCHOR)) Effects.apply(t, Fx.CHAINED, 60, 1, p);
					Effects.apply(t, Fx.VULNERABLE, 60, 0.15, p);
				}
				case TEMPETE -> {
					int n = 0;
					for (LivingEntity e : enemies(level, p, t, 5)) {
						if (e == t || n++ >= 3) continue;
						hurt(level, p, e, dmg * 0.4f);
						var d = e.position().subtract(t.position()).normalize();
						com.carlostm2.rpgmod.spell.Caster.setVelocity(e, new net.minecraft.world.phys.Vec3(d.x * 0.6, 0.3, d.z * 0.6));
					}
				}
				case TEMPETE_DE_SABLE -> {
					for (LivingEntity e : enemies(level, p, t, 4)) {
						e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 0), p);
						e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0), p);
					}
				}
				case SURCHARGE -> Effects.apply(t, Fx.STUN, 30, 1, p);
				case ECLIPSE -> {
				}
				case PURIFICATION -> {
					for (ServerPlayer a : level.getEntitiesOfClass(ServerPlayer.class, new AABB(t.blockPosition()).inflate(8))) {
						a.heal(dmg * 0.15f);
					}
				}
				case CORRUPTION -> Effects.apply(t, Fx.VULNERABLE, 120, 0.2, p);
			}
			com.carlostm2.rpgmod.title.Titles.count(p, "reactions", 1);
		} finally {
			BUSY.set(false);
		}
	}

	private static java.util.List<LivingEntity> enemies(ServerLevel level, ServerPlayer p, LivingEntity center, double r) {
		return level.getEntitiesOfClass(LivingEntity.class, center.getBoundingBox().inflate(r),
				e -> e.isAlive() && e != p && !(e instanceof ServerPlayer) && (e instanceof Enemy || e == center));
	}

	private static void hurt(ServerLevel level, ServerPlayer p, LivingEntity e, float amount) {
		e.damageCooldownTime = 0;
		e.hurtServer(level, level.damageSources().indirectMagic(p, p), amount);
	}

	/** Pour les tests : efface toutes les marques. */
	public static void clear() {
		MARKS.clear();
	}

	public static Set<Element> all() {
		return EnumSet.allOf(Element.class);
	}
}
