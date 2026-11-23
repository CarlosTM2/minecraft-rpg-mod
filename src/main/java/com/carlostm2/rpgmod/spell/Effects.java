package com.carlostm2.rpgmod.spell;

import com.carlostm2.rpgmod.RpgMod;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.resources.Identifier;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/** États temporaires des entités. Tout est en mémoire : rien ne survit à un redémarrage. */
public final class Effects {
	public record Entry(long end, double value, Entity source) {
	}

	private static final class Holder {
		final LivingEntity entity;
		final EnumMap<Fx, Entry> map = new EnumMap<>(Fx.class);

		Holder(LivingEntity entity) {
			this.entity = entity;
		}
	}

	private static final Identifier ROOT_SPEED = RpgMod.id("root_speed");
	private static final Identifier ROOT_JUMP = RpgMod.id("root_jump");
	private static final Identifier ANCHOR_KB = RpgMod.id("anchor_knockback");

	private static final Map<UUID, Holder> ALL = new HashMap<>();
	private static long now;

	private Effects() {
	}

	public static long now() {
		return now;
	}

	public static void apply(LivingEntity e, Fx fx, int ticks, double value, Entity source) {
		if ((fx == Fx.STUN || fx == Fx.CHAINED) && has(e, Fx.ANCHOR)) return;
		Holder h = ALL.computeIfAbsent(e.getUUID(), u -> new Holder(e));
		Entry old = h.map.get(fx);
		long end = now + ticks;
		if (old != null && old.end > end && old.value >= value) return;
		h.map.put(fx, new Entry(end, value, source));
		onStart(e, fx);
	}

	public static void apply(LivingEntity e, Fx fx, int ticks) {
		apply(e, fx, ticks, 1, null);
	}

	public static boolean has(Entity e, Fx fx) {
		return get(e, fx) != null;
	}

	public static Entry get(Entity e, Fx fx) {
		Holder h = ALL.get(e.getUUID());
		if (h == null) return null;
		Entry en = h.map.get(fx);
		if (en == null || en.end < now) return null;
		return en;
	}

	public static double value(Entity e, Fx fx) {
		Entry en = get(e, fx);
		return en == null ? 0 : en.value;
	}

	public static void remove(LivingEntity e, Fx fx) {
		Holder h = ALL.get(e.getUUID());
		if (h != null && h.map.remove(fx) != null) onEnd(e, fx);
	}

	public static void clear(LivingEntity e) {
		Holder h = ALL.remove(e.getUUID());
		if (h != null) for (Fx fx : h.map.keySet()) onEnd(e, fx);
	}

	/** Contrôlé : étourdi, enchaîné, ralenti ou aveuglé (pour le passif du Voleur). */
	public static boolean isControlled(LivingEntity e) {
		return has(e, Fx.STUN) || has(e, Fx.CHAINED)
				|| e.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS)
				|| e.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS);
	}

	public static void tick() {
		now++;
		Iterator<Holder> it = ALL.values().iterator();
		while (it.hasNext()) {
			Holder h = it.next();
			LivingEntity e = h.entity;
			if (e.isRemoved() || !e.isAlive()) {
				for (Fx fx : h.map.keySet()) onEnd(e, fx);
				it.remove();
				continue;
			}
			Iterator<Map.Entry<Fx, Entry>> ei = h.map.entrySet().iterator();
			while (ei.hasNext()) {
				Map.Entry<Fx, Entry> en = ei.next();
				Fx fx = en.getKey();
				if (en.getValue().end < now) {
					ei.remove();
					onEnd(e, fx);
				}
			}
			if (h.map.isEmpty()) {
				it.remove();
				continue;
			}
			// Étourdi : immobile.
			if (h.map.containsKey(Fx.STUN)) {
				e.setDeltaMovement(0, Math.min(0, e.getDeltaMovement().y), 0);
				if (e instanceof net.minecraft.world.entity.Mob m) m.setTarget(null);
			}
			// Provoqué : garde le Gardien pour cible.
			Entry taunt = h.map.get(Fx.TAUNTED);
			if (taunt != null && taunt.source instanceof LivingEntity src && src.isAlive()
					&& e instanceof net.minecraft.world.entity.Mob m && !h.map.containsKey(Fx.STUN)) {
				m.setTarget(src);
			}
		}
	}

	private static void onStart(LivingEntity e, Fx fx) {
		switch (fx) {
			case STUN, CHAINED -> {
				mod(e, true, ROOT_SPEED, Attributes.MOVEMENT_SPEED, -1);
				mod(e, true, ROOT_JUMP, Attributes.JUMP_STRENGTH, -1);
			}
			case ANCHOR -> {
				mod(e, true, ANCHOR_KB, Attributes.KNOCKBACK_RESISTANCE, 1);
				remove(e, Fx.STUN);
				remove(e, Fx.CHAINED);
				e.removeEffect(net.minecraft.world.effect.MobEffects.SLOWNESS);
			}
			default -> {
			}
		}
	}

	private static void onEnd(LivingEntity e, Fx fx) {
		switch (fx) {
			case STUN, CHAINED -> {
				if (!hasRaw(e, Fx.STUN) && !hasRaw(e, Fx.CHAINED)) {
					mod(e, false, ROOT_SPEED, Attributes.MOVEMENT_SPEED, 0);
					mod(e, false, ROOT_JUMP, Attributes.JUMP_STRENGTH, 0);
				}
			}
			case ANCHOR -> mod(e, false, ANCHOR_KB, Attributes.KNOCKBACK_RESISTANCE, 0);
			default -> {
			}
		}
	}

	private static boolean hasRaw(LivingEntity e, Fx fx) {
		Holder h = ALL.get(e.getUUID());
		return h != null && h.map.containsKey(fx) && h.map.get(fx).end >= now;
	}

	private static void mod(LivingEntity e, boolean add, Identifier id, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr, double v) {
		AttributeInstance inst = e.getAttribute(attr);
		if (inst == null) return;
		if (add) inst.addOrUpdateTransientModifier(new AttributeModifier(id, v, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		else inst.removeModifier(id);
	}
}
