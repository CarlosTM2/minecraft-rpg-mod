package com.carlostm2.rpgmod.client;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import com.carlostm2.rpgmod.RpgMod;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/**
 * Armures en vrai 3D (maquettes de l'Armurerie) : chaque pièce est un modèle humanoïde fait de blocs, qui suit les
 * mouvements du porteur. Données dans assets/rpgmod/armures3d/&lt;panoplie&gt;.json.
 */
public final class Armor3D {
	private static final Map<String, String> PIECE_PREFIX = Map.of("casque", "casque_", "plastron", "plastron_", "jambieres", "jambieres_", "bottes", "bottes_");

	/** Une variante de pièce : son modèle et ses textures. */
	private record Variant(HumanoidModel<HumanoidRenderState> model, Identifier tex, Identifier glow) {
	}

	private Armor3D() {
	}

	public static void init() {
		// objet -> (classe ou "" -> variante) ; maillages construits une seule fois, partagés par tous les porteurs
		Map<net.minecraft.world.item.Item, Map<String, Variant>> byItem = new HashMap<>();
		com.google.gson.JsonArray index;
		try (InputStream in = Armor3D.class.getResourceAsStream("/assets/rpgmod/armures3d/index.json")) {
			if (in == null) return;
			index = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonArray();
		} catch (Exception e) {
			RpgMod.LOGGER.error("Index des armures 3D illisible", e);
			return;
		}
		for (JsonElement ke : index) {
			String key = ke.getAsString();
			JsonObject j = load(key);
			if (j == null) continue;
			int tw = j.getAsJsonArray("tex").get(0).getAsInt(), th = j.getAsJsonArray("tex").get(1).getAsInt();
			Identifier tex = RpgMod.id("textures/armures3d/" + key + ".png");
			Identifier glow = j.get("glow").getAsBoolean() ? RpgMod.id("textures/armures3d/" + key + "_lueur.png") : null;
			String set = j.get("ensemble").getAsString();
			String cls = j.get("classe").isJsonNull() ? "" : j.get("classe").getAsString();
			JsonObject pieces = j.getAsJsonObject("pieces");
			for (String piece : pieces.keySet()) {
				var item = BuiltInRegistries.ITEM.getOptional(RpgMod.id(PIECE_PREFIX.get(piece) + set));
				if (item.isEmpty()) continue;
				var model = new HumanoidModel<HumanoidRenderState>(build(pieces.getAsJsonArray(piece), tw, th).bakeRoot());
				byItem.computeIfAbsent(item.get(), k -> new java.util.LinkedHashMap<>()).put(cls, new Variant(model, tex, glow));
			}
		}
		for (var e : byItem.entrySet()) {
			Map<String, Variant> variants = e.getValue();
			ArmorRenderer.register((ArmorRenderer) (pose, collector, stack, state, slot, light, ctx) -> {
				Variant v = pick(variants, state);
				ArmorRenderer.submitTransformCopyingModel(ctx, state, v.model(), state, false, collector.order(0), pose, RenderTypes.armorCutoutNoCull(v.tex()),
						light, OverlayTexture.NO_OVERLAY, 0);
				if (v.glow() != null) ArmorRenderer.submitTransformCopyingModel(ctx, state, v.model(), state, false, collector.order(1), pose,
						RenderTypes.eyes(v.glow()), light, OverlayTexture.NO_OVERLAY, 0);
			}, e.getKey());
		}
		RpgMod.LOGGER.info("Armures 3D : {} pièces avec modèle", byItem.size());
	}

	/** Variante selon la classe du porteur (synchronisée pour tous) ; sinon le modèle commun, sinon le premier. */
	private static Variant pick(Map<String, Variant> variants, HumanoidRenderState state) {
		if (variants.size() > 1 && state instanceof net.minecraft.client.renderer.entity.state.AvatarRenderState a) {
			var level = net.minecraft.client.Minecraft.getInstance().level;
			var ent = level == null ? null : level.getEntity(a.id);
			if (ent != null) {
				String cls = ((net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) ent).getAttachedOrElse(com.carlostm2.rpgmod.rpg.RpgAttachments.PUBLIC_CLASS, "");
				Variant v = variants.get(cls);
				if (v != null) return v;
			}
		}
		Variant common = variants.get("");
		return common != null ? common : variants.values().iterator().next();
	}

	private static JsonObject load(String set) {
		try (InputStream in = Armor3D.class.getResourceAsStream("/assets/rpgmod/armures3d/" + set + ".json")) {
			return in == null ? null : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (Exception e) {
			RpgMod.LOGGER.error("Armure 3D invalide : {}", set, e);
			return null;
		}
	}

	private static float f(com.google.gson.JsonArray a, int i) {
		return a.get(i).getAsFloat();
	}

	/** Maillage humanoïde vide (pivots standard) avec les blocs de la pièce accrochés aux bonnes parties du corps. */
	private static LayerDefinition build(com.google.gson.JsonArray cubes, int tw, int th) {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		Map<String, PartDefinition> parts = new HashMap<>();
		PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
		head.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
		parts.put("head", head);
		parts.put("body", root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.ZERO));
		parts.put("right_arm", root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5, 2, 0)));
		parts.put("left_arm", root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5, 2, 0)));
		parts.put("right_leg", root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9f, 12, 0)));
		parts.put("left_leg", root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9f, 12, 0)));
		int n = 0;
		for (JsonElement e : cubes) {
			JsonObject c = e.getAsJsonObject();
			var o = c.getAsJsonArray("o");
			var m = c.getAsJsonArray("m");
			var r = c.getAsJsonArray("r");
			var uv = c.getAsJsonArray("uv");
			float w = f(m, 0), h = f(m, 1), d = f(m, 2);
			parts.get(c.get("p").getAsString()).addOrReplaceChild("b" + n++,
					CubeListBuilder.create().texOffs(uv.get(0).getAsInt(), uv.get(1).getAsInt()).addBox(-w / 2, -h / 2, -d / 2, w, h, d, new CubeDeformation(0.02f)),
					PartPose.offsetAndRotation(f(o, 0), f(o, 1), f(o, 2), f(r, 0), f(r, 1), f(r, 2)));
		}
		return LayerDefinition.create(mesh, tw, th);
	}
}
