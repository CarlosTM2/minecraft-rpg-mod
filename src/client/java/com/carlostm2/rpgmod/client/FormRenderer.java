package com.carlostm2.rpgmod.client;

import com.carlostm2.rpgmod.RpgMod;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Monstres entièrement custom : le modèle (parties, cubes, pivots), les animations, les variantes de couleur et les
 * parties lumineuses sont décrits dans assets/rpgmod/formes/&lt;id&gt;.json (généré par tools/formes.py, qui peint aussi
 * la texture adaptée au patron UV du modèle). Le serveur garde l'IA du monstre de base ; seul le rendu change.
 */
public final class FormRenderer {
	private FormRenderer() {
	}

	/** Une animation appliquée à une partie. */
	record Anim(String type, int axis, float amp, float speed, float phase, float share) {
	}

	/** La forme lue depuis le JSON. */
	public record Form(String id, int texW, int texH, int variants, boolean glow, float shadow, LayerDefinition layer, Map<String, List<Anim>> anims,
			Map<String, java.util.Set<Integer>> only, float[] variantScale, float scale) {
	}

	private static final Map<String, Form> CACHE = new HashMap<>();

	/** La forme d'un monstre, ou null s'il n'en a pas (il garde alors un modèle vanilla). */
	public static Form load(String id) {
		if (CACHE.containsKey(id)) return CACHE.get(id);
		Form f = null;
		try (InputStream in = FormRenderer.class.getResourceAsStream("/assets/rpgmod/formes/" + id + ".json")) {
			if (in != null) f = parse(id, JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject());
		} catch (Exception e) {
			RpgMod.LOGGER.error("Forme invalide : {}", id, e);
		}
		CACHE.put(id, f);
		return f;
	}

	private static float[] vec(JsonElement e, int n) {
		float[] r = new float[n];
		if (e == null) return r;
		JsonArray a = e.getAsJsonArray();
		for (int i = 0; i < n && i < a.size(); i++) r[i] = a.get(i).getAsFloat();
		return r;
	}

	private static float num(JsonObject o, String k, float def) {
		return o.has(k) ? o.get(k).getAsFloat() : def;
	}

	private static Form parse(String id, JsonObject j) {
		float[] tex = vec(j.get("tex"), 2);
		MeshDefinition mesh = new MeshDefinition();
		Map<String, PartDefinition> parts = new HashMap<>();
		parts.put("root", mesh.getRoot());
		Map<String, List<Anim>> anims = new HashMap<>();
		Map<String, java.util.Set<Integer>> only = new HashMap<>();
		for (JsonElement pe : j.getAsJsonArray("parts")) {
			JsonObject p = pe.getAsJsonObject();
			String name = p.get("name").getAsString();
			PartDefinition parent = parts.get(p.has("parent") ? p.get("parent").getAsString() : "root");
			CubeListBuilder cubes = CubeListBuilder.create();
			if (p.has("cubes")) for (JsonElement ce : p.getAsJsonArray("cubes")) {
				JsonObject c = ce.getAsJsonObject();
				float[] o = vec(c.get("o"), 3), s = vec(c.get("s"), 3), uv = vec(c.get("uv"), 2);
				cubes.texOffs((int) uv[0], (int) uv[1]).mirror(c.has("m") && c.get("m").getAsBoolean())
						.addBox(o[0], o[1], o[2], s[0], s[1], s[2], new CubeDeformation(num(c, "g", 0)));
			}
			float[] pv = vec(p.get("pivot"), 3), rot = vec(p.get("rot"), 3);
			PartPose pose = PartPose.offsetAndRotation(pv[0], pv[1], pv[2], rot[0], rot[1], rot[2]);
			if (p.has("scale")) pose = pose.withScale(p.get("scale").getAsFloat());
			parts.put(name, parent.addOrReplaceChild(name, cubes, pose));
			if (p.has("only")) {
				java.util.Set<Integer> set = new java.util.HashSet<>();
				for (JsonElement v : p.getAsJsonArray("only")) set.add(v.getAsInt());
				only.put(name, set);
			}
			if (p.has("anim")) {
				List<Anim> l = new ArrayList<>();
				for (JsonElement ae : p.getAsJsonArray("anim")) {
					JsonObject a = ae.getAsJsonObject();
					String ax = a.has("axis") ? a.get("axis").getAsString() : "x";
					l.add(new Anim(a.get("t").getAsString(), ax.equals("x") ? 0 : ax.equals("y") ? 1 : 2, num(a, "amp", 0.5f),
							num(a, "speed", 1f), num(a, "phase", 0), num(a, "share", 1f)));
				}
				anims.put(name, l);
			}
		}
		LayerDefinition layer = LayerDefinition.create(mesh, (int) tex[0], (int) tex[1]);
		int variants = Math.max(1, j.has("variants") ? j.get("variants").getAsInt() : 1);
		float[] vs = new float[variants];
		java.util.Arrays.fill(vs, 1f);
		if (j.has("variantScale")) {
			float[] r = vec(j.get("variantScale"), variants);
			for (int i = 0; i < variants; i++) if (r[i] > 0) vs[i] = r[i];
		}
		return new Form(id, (int) tex[0], (int) tex[1], variants, j.has("glow") && j.get("glow").getAsBoolean(), num(j, "shadow", 0.5f), layer, anims, only, vs, num(j, "scale", 1f));
	}

	/** État de rendu : graine de variante et animation d'attaque en plus. */
	public static class State extends LivingEntityRenderState {
		public int variant;
		public float attack;
		public boolean aggressive;
	}

	/** Le modèle : parties nommées et animations génériques (marche, attente, regard, attaque, balancement). */
	public static class Model extends EntityModel<State> {
		private final Map<ModelPart, List<Anim>> anims = new HashMap<>();
		private final Map<ModelPart, java.util.Set<Integer>> only = new HashMap<>();

		Model(ModelPart root, Form f) {
			super(root);
			var lookup = root.createPartLookup();
			for (var e : f.only().entrySet()) {
				ModelPart part = lookup.apply(e.getKey());
				if (part != null) only.put(part, e.getValue());
			}
			for (var e : f.anims().entrySet()) {
				ModelPart part = lookup.apply(e.getKey());
				if (part != null) anims.put(part, e.getValue());
			}
		}

		@Override
		public void setupAnim(State s) {
			super.setupAnim(s);
			for (var e : only.entrySet()) e.getKey().visible = e.getValue().contains(s.variant);
			float walk = s.walkAnimationPos, ws = Math.min(1f, s.walkAnimationSpeed), age = s.ageInTicks;
			for (var e : anims.entrySet()) {
				ModelPart p = e.getKey();
				for (Anim a : e.getValue()) {
					float v = switch (a.type()) {
						case "walk" -> Mth.cos(walk * 0.6662f * a.speed() + a.phase()) * a.amp() * ws;
						case "idle" -> Mth.sin(age * 0.1f * a.speed() + a.phase()) * a.amp();
						case "attack" -> Mth.sin(s.attack * Mth.PI) * a.amp();
						case "rage" -> s.aggressive ? Mth.sin(age * 0.6f * a.speed() + a.phase()) * a.amp() : 0;
						case "spin" -> age * 0.05f * a.speed();
						default -> 0f;
					};
					switch (a.type()) {
						case "look" -> {
							p.yRot += s.yRot * Mth.DEG_TO_RAD * a.share();
							p.xRot += s.xRot * Mth.DEG_TO_RAD * a.share();
						}
						case "bob" -> p.y += Mth.sin(age * 0.1f * a.speed() + a.phase()) * a.amp();
						case "walkbob" -> p.y += Math.abs(Mth.cos(walk * 0.6662f * a.speed())) * a.amp() * ws;
						case "breathe" -> {
							float k = 1 + Mth.sin(age * 0.08f * a.speed() + a.phase()) * a.amp();
							p.xScale *= k;
							p.yScale *= k;
							p.zScale *= k;
						}
						default -> {
							if (a.axis() == 0) p.xRot += v;
							else if (a.axis() == 1) p.yRot += v;
							else p.zRot += v;
						}
					}
				}
			}
		}
	}

	/** Le rendu d'un monstre à forme custom. */
	@SuppressWarnings({"unchecked", "rawtypes"})
	public static class Renderer extends MobRenderer<Mob, State, Model> {
		private final Identifier[] textures;
		private final float[] variantScale;
		private final float formScale;

		public Renderer(EntityRendererProvider.Context ctx, Form f) {
			super(ctx, new Model(f.layer().bakeRoot(), f), f.shadow());
			textures = new Identifier[f.variants()];
			variantScale = f.variantScale();
			formScale = f.scale();
			for (int i = 0; i < textures.length; i++)
				textures[i] = RpgMod.id("textures/entity/formes/" + f.id() + (i == 0 ? "" : "_" + i) + ".png");
			if (f.glow()) {
				RenderType glow = RenderTypes.eyes(RpgMod.id("textures/entity/formes/" + f.id() + "_lueur.png"));
				addLayer(new EyesLayer(this) {
					@Override
					public RenderType renderType() {
						return glow;
					}
				});
			}
		}

		@Override
		public State createRenderState() {
			return new State();
		}

		@Override
		public void extractRenderState(Mob e, State s, float pt) {
			super.extractRenderState(e, s, pt);
			s.variant = Math.floorMod(e.getUUID().hashCode(), textures.length);
			s.attack = e.getSwingAnimation(pt);
			s.aggressive = e.isAggressive();
		}

		@Override
		public Identifier getTextureLocation(State s) {
			return textures[s.variant];
		}

		@Override
		protected void scale(State s, PoseStack pose) {
			super.scale(s, pose);
			float k = variantScale[s.variant] * formScale;
			if (k != 1f) pose.scale(k, k, k);
		}
	}
}
