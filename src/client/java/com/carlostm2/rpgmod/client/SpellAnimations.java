package com.carlostm2.rpgmod.client;

import com.carlostm2.rpgmod.net.CastAnimPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;

import java.util.HashMap;
import java.util.Map;

/** Animations des bras quand un joueur lance un sort (jouées par chaque client). */
public final class SpellAnimations {
	private record Anim(int type, long start, long duration) {
	}

	private static final Map<Integer, Anim> ACTIVE = new HashMap<>();

	private SpellAnimations() {
	}

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(CastAnimPayload.TYPE, (payload, ctx) -> {
			long dur = payload.anim() == CastAnimPayload.RAISE ? 1100 : payload.anim() == CastAnimPayload.SPIN ? 450 : 550;
			ACTIVE.put(payload.entityId(), new Anim(payload.anim(), System.currentTimeMillis(), dur));
		});
	}

	/** Appelé après le calcul normal de la pose du joueur. */
	public static void apply(PlayerModel model, int entityId) {
		Anim a = ACTIVE.get(entityId);
		if (a == null) return;
		float t = (System.currentTimeMillis() - a.start) / (float) a.duration;
		if (t >= 1f) {
			ACTIVE.remove(entityId);
			return;
		}
		// Monte vite puis redescend doucement.
		float k = t < 0.3f ? t / 0.3f : 1f - (t - 0.3f) / 0.7f;
		ModelPart r = model.rightArm, l = model.leftArm;
		switch (a.type) {
			case CastAnimPayload.SWING -> {
				// Grand coup du haut vers le bas.
				float swing = t < 0.35f ? -2.6f * (t / 0.35f) : -2.6f + 3.2f * Math.min(1f, (t - 0.35f) / 0.3f);
				r.xRot = lerp(r.xRot, swing, Math.min(1f, k * 2));
				r.zRot = lerp(r.zRot, -0.3f, k);
				model.body.yRot = lerp(model.body.yRot, -0.35f * (float) Math.sin(t * Math.PI), 1f);
			}
			case CastAnimPayload.THRUST -> {
				r.xRot = lerp(r.xRot, -1.57f, k);
				r.yRot = lerp(r.yRot, -0.1f, k);
				l.xRot = lerp(l.xRot, -1.3f, k);
				l.yRot = lerp(l.yRot, 0.5f, k);
			}
			case CastAnimPayload.CAST -> {
				r.xRot = lerp(r.xRot, -1.7f, k);
				l.xRot = lerp(l.xRot, -1.7f, k);
				r.zRot = lerp(r.zRot, 0.25f, k);
				l.zRot = lerp(l.zRot, -0.25f, k);
			}
			case CastAnimPayload.BOW -> {
				r.xRot = lerp(r.xRot, -1.57f, k);
				r.yRot = lerp(r.yRot, -0.1f + model.head.yRot, k);
				l.xRot = lerp(l.xRot, -1.57f, k);
				l.yRot = lerp(l.yRot, 0.5f + model.head.yRot, k);
			}
			case CastAnimPayload.RAISE -> {
				// Arme levée vers le ciel, puis abattue.
				float raise = t < 0.6f ? -3.0f * Math.min(1f, t / 0.2f) : -3.0f + 4.2f * Math.min(1f, (t - 0.6f) / 0.15f);
				r.xRot = raise;
				l.xRot = lerp(l.xRot, -2.6f, t < 0.6f ? Math.min(1f, t / 0.2f) : 1f - (t - 0.6f) / 0.4f);
			}
			case CastAnimPayload.SPIN -> {
				model.body.yRot = (float) (t * Math.PI * 2);
				r.xRot = lerp(r.xRot, -1.5f, k);
				r.zRot = lerp(r.zRot, -1.2f, k);
				l.zRot = lerp(l.zRot, 1.2f, k);
			}
			default -> {
			}
		}
	}

	private static float lerp(float a, float b, float k) {
		return a + (b - a) * Math.max(0f, Math.min(1f, k));
	}
}
