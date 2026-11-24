package com.carlostm2.rpgmod.client;

import com.carlostm2.rpgmod.net.CastAnimPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;

import java.util.HashMap;
import java.util.Map;

/**
 * Animations du personnage quand il lance un sort (jouées par chaque client).
 * Les bras restent bien tendus pendant le sort, puis reviennent en douceur.
 */
public final class SpellAnimations {
	private record Anim(int type, long start, long duration) {
	}

	private static final Map<Integer, Anim> ACTIVE = new HashMap<>();
	private static final float PI = (float) Math.PI;

	private SpellAnimations() {
	}

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(CastAnimPayload.TYPE, (payload, ctx) ->
				ACTIVE.put(payload.entityId(), new Anim(payload.anim(), System.currentTimeMillis(), duration(payload.anim()))));
	}

	private static long duration(int type) {
		return switch (type) {
			case CastAnimPayload.RAISE, CastAnimPayload.SPIN_SPREAD, CastAnimPayload.SPREAD, CastAnimPayload.UP -> 1300;
			case CastAnimPayload.SPIN -> 500;
			case CastAnimPayload.GUARD -> 900;
			case CastAnimPayload.DASH -> 450;
			default -> 600;
		};
	}

	/** 0 → 1 rapidement, tenu, puis retour à 0 à la fin. */
	private static float hold(float t) {
		if (t < 0.15f) return smooth(t / 0.15f);
		if (t > 0.8f) return smooth(1f - (t - 0.8f) / 0.2f);
		return 1f;
	}

	private static float smooth(float x) {
		x = Math.max(0, Math.min(1, x));
		return x * x * (3 - 2 * x);
	}

	private static void set(ModelPart p, float x, float y, float z, float k) {
		p.xRot = p.xRot + (x - p.xRot) * k;
		p.yRot = p.yRot + (y - p.yRot) * k;
		p.zRot = p.zRot + (z - p.zRot) * k;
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
		float k = hold(t);
		ModelPart r = model.rightArm, l = model.leftArm, body = model.body;
		float look = model.head.yRot;
		switch (a.type) {
			case CastAnimPayload.SWING -> {
				// Bras tendu levé, puis grand coup vers l'avant.
				float x = t < 0.35f ? -PI * 0.95f : -PI * 0.95f + PI * 0.85f * smooth((t - 0.35f) / 0.25f);
				set(r, x, look, 0, k);
				body.yRot = body.yRot + (-0.3f * (float) Math.sin(t * PI)) * k;
			}
			case CastAnimPayload.THRUST -> {
				// Coup d'estoc : bras droit tendu droit devant.
				set(r, -PI / 2, look - 0.05f, 0, k);
				set(l, -PI / 2 + 0.15f, look + 0.45f, 0, k);
			}
			case CastAnimPayload.CAST -> {
				// Les deux bras tendus vers la cible.
				set(r, -PI / 2 + model.head.xRot, look - 0.15f, 0, k);
				set(l, -PI / 2 + model.head.xRot, look + 0.15f, 0, k);
			}
			case CastAnimPayload.BOW -> {
				set(r, -PI / 2 + model.head.xRot, look - 0.1f, 0, k);
				set(l, -PI / 2 + model.head.xRot, look + 0.5f, 0, k);
			}
			case CastAnimPayload.RAISE -> {
				// Arme levée tout droit vers le ciel, puis abattue.
				float x = t < 0.6f ? -PI : -PI + PI * 0.75f * smooth((t - 0.6f) / 0.12f);
				set(r, x, 0, 0, k);
				set(l, x, 0, 0, k);
			}
			case CastAnimPayload.SPREAD -> {
				// Bras tendus à l'horizontale, sur les côtés.
				set(r, 0, 0, PI / 2, k);
				set(l, 0, 0, -PI / 2, k);
			}
			case CastAnimPayload.UP -> {
				set(r, -PI, 0, 0.2f, k);
				set(l, -PI, 0, -0.2f, k);
			}
			case CastAnimPayload.SPIN_SPREAD -> {
				body.yRot = t * PI * 4;
				set(r, 0, 0, PI / 2, k);
				set(l, 0, 0, -PI / 2, k);
			}
			case CastAnimPayload.SPIN -> {
				body.yRot = t * PI * 2;
				set(r, 0, 0, PI / 2 - 0.2f, k);
				set(l, 0, 0, -PI / 2 + 0.2f, k);
			}
			case CastAnimPayload.GUARD -> {
				// Bras croisés devant soi.
				set(r, -PI / 2, -0.6f, 0, k);
				set(l, -PI / 2, 0.6f, 0, k);
			}
			case CastAnimPayload.DASH -> {
				set(r, 0.9f, 0, 0.15f, k);
				set(l, 0.9f, 0, -0.15f, k);
				body.xRot = body.xRot + 0.35f * k;
			}
			default -> {
			}
		}
	}
}
