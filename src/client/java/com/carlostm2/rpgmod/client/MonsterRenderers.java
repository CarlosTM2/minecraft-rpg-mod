package com.carlostm2.rpgmod.client;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.mob.Monsters;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.renderer.entity.BlazeRenderer;
import net.minecraft.client.renderer.entity.CaveSpiderRenderer;
import net.minecraft.client.renderer.entity.CreeperRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EvokerRenderer;
import net.minecraft.client.renderer.entity.RavagerRenderer;
import net.minecraft.client.renderer.entity.SkeletonRenderer;
import net.minecraft.client.renderer.entity.SlimeRenderer;
import net.minecraft.client.renderer.entity.SpiderRenderer;
import net.minecraft.client.renderer.entity.VindicatorRenderer;
import net.minecraft.client.renderer.entity.WitchRenderer;
import net.minecraft.client.renderer.entity.ZombieRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.CreeperRenderState;
import net.minecraft.client.renderer.entity.state.EvokerRenderState;
import net.minecraft.client.renderer.entity.state.IllagerRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.RavagerRenderState;
import net.minecraft.client.renderer.entity.state.SkeletonRenderState;
import net.minecraft.client.renderer.entity.state.SlimeRenderState;
import net.minecraft.client.renderer.entity.state.WitchRenderState;
import net.minecraft.client.renderer.entity.state.ZombieRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;

import java.util.Set;

/**
 * Rendu des monstres du mod : modèles vanilla variés, textures du mod, tailles ajustées, et une couche
 * d'yeux lumineux (visible dans le noir) pour la plupart.
 */
@SuppressWarnings({"unchecked", "rawtypes"})
public final class MonsterRenderers {
	/** Monstres qui ont une texture « _yeux » (yeux qui brillent). */
	private static final Set<String> EYES = Set.of("ancien_foret_sombre", "araignee_des_cavernes", "araignee_tisseuse", "archer_sylvestre",
			"brigand_des_steppes", "chevalier_dechu", "colosse_de_la_foret", "cultiste_du_neant", "gardien_des_sables", "goule_des_marais",
			"heraut_du_neant", "momie_des_sables", "rodeur_de_jungle", "roi_des_goules", "sorciere_des_marais", "spectre_de_givre",
			"yeti_alpha", "yeti", "gobelin_voleur", "ogre_des_collines", "roi_ogre", "liche", "scorpion_geant", "pillard_des_dunes", "seigneur_des_tempetes");

	private MonsterRenderers() {
	}

	private static Identifier tex(String name) {
		return RpgMod.id("textures/entity/monstres/" + name + ".png");
	}

	/** Couche d'yeux lumineux, ou null si le monstre n'en a pas. */
	static RenderLayer eyes(Object parent, String name) {
		if (!EYES.contains(name) && com.carlostm2.rpgmod.mob.Bestiary.DEFS.stream().noneMatch(d -> d.id().equals(name))) return null;
		RenderType type = RenderTypes.eyes(tex(name + "_yeux"));
		return new EyesLayer((net.minecraft.client.renderer.entity.RenderLayerParent) parent) {
			@Override
			public RenderType renderType() {
				return type;
			}
		};
	}

	/** Si le monstre a une forme custom (assets/rpgmod/formes), l'enregistre avec et renvoie true. */
	static boolean form(EntityType<?> type, String id) {
		FormRenderer.Form f = FormRenderer.load(id);
		if (f == null) return false;
		EntityRendererRegistry.register((EntityType) type, (EntityRendererProvider) ctx -> new FormRenderer.Renderer(ctx, f));
		return true;
	}

	private static void zombie(EntityType<?> type, String texture, float scale) {
		if (form(type, texture)) return;
		Identifier t = tex(texture);
		EntityRendererRegistry.register((EntityType) type, (EntityRendererProvider) ctx -> new ZombieRenderer(ctx) {
			{
				RenderLayer l = eyes(this, texture);
				if (l != null) addLayer(l);
			}

			@Override
			public Identifier getTextureLocation(ZombieRenderState state) {
				return t;
			}

			@Override
			protected void scale(ZombieRenderState state, PoseStack pose) {
				super.scale(state, pose);
				if (scale != 1f) pose.scale(scale, scale, scale);
			}
		});
	}

	private static void skeleton(EntityType<?> type, String texture) {
		if (form(type, texture)) return;
		Identifier t = tex(texture);
		EntityRendererRegistry.register((EntityType) type, (EntityRendererProvider) ctx -> new SkeletonRenderer(ctx) {
			{
				RenderLayer l = eyes(this, texture);
				if (l != null) addLayer(l);
			}

			@Override
			public Identifier getTextureLocation(SkeletonRenderState state) {
				return t;
			}
		});
	}

	public static void init() {
		zombie(Monsters.GOULE_DES_MARAIS, "goule_des_marais", 1f);
		zombie(Monsters.RODEUR_DE_JUNGLE, "rodeur_de_jungle", 0.95f);
		zombie(Monsters.ANCIEN_FORET_SOMBRE, "ancien_foret_sombre", 1.8f);
		zombie(Monsters.MOMIE_DES_SABLES, "momie_des_sables", 1f);
		zombie(Monsters.YETI, "yeti", 1.4f);
		zombie(Monsters.ROI_DES_GOULES, "roi_des_goules", 2.15f);
		zombie(Monsters.COLOSSE_DE_LA_FORET, "colosse_de_la_foret", 3f);
		zombie(Monsters.YETI_ALPHA, "yeti_alpha", 2.5f);
		zombie(Monsters.GARDIEN_DES_SABLES, "gardien_des_sables", 2.25f);
		zombie(Monsters.HERAUT_DU_NEANT, "heraut_du_neant", 2.65f);
		zombie(Monsters.GARDIEN_DU_TEMPS, "gardien_du_temps", 2.5f);
		zombie(Monsters.GARDIEN_DE_L_ESPACE, "gardien_de_l_espace", 2.6f);
		zombie(Monsters.AVATAR_DES_ELEMENTS, "avatar_des_elements", 2.6f);
		zombie(Monsters.ROI_DU_CREPUSCULE, "roi_du_crepuscule", 2.6f);
		zombie(Monsters.DAME_DE_LA_NUIT, "dame_de_la_nuit", 2.2f);
		zombie(Monsters.SOUVERAIN_DES_BRAISES, "souverain_des_braises", 2.6f);
		zombie(Monsters.ARCHONTE_DU_VIDE, "archonte_du_vide", 2.4f);
		zombie(Monsters.GOBELIN_VOLEUR, "gobelin_voleur", 0.6f);
		zombie(Monsters.OGRE_DES_COLLINES, "ogre_des_collines", 1.85f);
		zombie(Monsters.ROI_OGRE, "roi_ogre", 2.8f);
		zombie(Monsters.SEIGNEUR_DES_TEMPETES, "seigneur_des_tempetes", 2.5f);
		skeleton(Monsters.LICHE, "liche");
		skeleton(Monsters.BRIGAND_DES_STEPPES, "brigand_des_steppes");
		skeleton(Monsters.ARCHER_SYLVESTRE, "archer_sylvestre");
		skeleton(Monsters.SPECTRE_DE_GIVRE, "spectre_de_givre");
		// Corps invisible des tourelles : le modèle visible est fait d'objets 3D côté serveur.
		EntityRendererRegistry.register((EntityType) Monsters.TOURELLE, (EntityRendererProvider) net.minecraft.client.renderer.entity.NoopRenderer::new);

		Identifier spider = tex("araignee_tisseuse");
		EntityRendererRegistry.register((EntityType) Monsters.ARAIGNEE_TISSEUSE, (EntityRendererProvider) ctx -> new SpiderRenderer(ctx) {
			{
				addLayer(eyes(this, "araignee_tisseuse"));
			}

			@Override
			public Identifier getTextureLocation(LivingEntityRenderState state) {
				return spider;
			}
		});
		Identifier cave = tex("araignee_des_cavernes");
		EntityRendererRegistry.register((EntityType) Monsters.ARAIGNEE_DES_CAVERNES, (EntityRendererProvider) ctx -> new CaveSpiderRenderer(ctx) {
			{
				addLayer(eyes(this, "araignee_des_cavernes"));
			}

			@Override
			public Identifier getTextureLocation(LivingEntityRenderState state) {
				return cave;
			}
		});
		Identifier creeper = tex("champignon_explosif");
		EntityRendererRegistry.register((EntityType) Monsters.CHAMPIGNON_EXPLOSIF, (EntityRendererProvider) ctx -> new CreeperRenderer(ctx) {
			@Override
			public Identifier getTextureLocation(CreeperRenderState state) {
				return creeper;
			}
		});
		Identifier knight = tex("chevalier_dechu");
		EntityRendererRegistry.register((EntityType) Monsters.CHEVALIER_DECHU, (EntityRendererProvider) ctx -> new VindicatorRenderer(ctx) {
			{
				addLayer(eyes(this, "chevalier_dechu"));
			}

			@Override
			public Identifier getTextureLocation(IllagerRenderState state) {
				return knight;
			}
		});
		Identifier cultist = tex("cultiste_du_neant");
		EntityRendererRegistry.register((EntityType) Monsters.CULTISTE_DU_NEANT, (EntityRendererProvider) ctx -> new EvokerRenderer(ctx) {
			{
				addLayer(eyes(this, "cultiste_du_neant"));
			}

			@Override
			public Identifier getTextureLocation(EvokerRenderState state) {
				return cultist;
			}
		});
		Identifier witch = tex("sorciere_des_marais");
		EntityRendererRegistry.register((EntityType) Monsters.SORCIERE_DES_MARAIS, (EntityRendererProvider) ctx -> new WitchRenderer(ctx) {
			{
				addLayer(eyes(this, "sorciere_des_marais"));
			}

			@Override
			public Identifier getTextureLocation(WitchRenderState state) {
				return witch;
			}
		});
		Identifier beast = tex("bete_des_badlands");
		EntityRendererRegistry.register((EntityType) Monsters.BETE_DES_BADLANDS, (EntityRendererProvider) ctx -> new RavagerRenderer(ctx) {
			@Override
			public Identifier getTextureLocation(RavagerRenderState state) {
				return beast;
			}
		});
		Identifier slime = tex("vase_toxique");
		EntityRendererRegistry.register((EntityType) Monsters.VASE_TOXIQUE, (EntityRendererProvider) ctx -> new SlimeRenderer(ctx) {
			@Override
			public Identifier getTextureLocation(SlimeRenderState state) {
				return slime;
			}
		});
		Identifier scorpion = tex("scorpion_geant");
		if (!form(Monsters.SCORPION_GEANT, "scorpion_geant")) EntityRendererRegistry.register((EntityType) Monsters.SCORPION_GEANT, (EntityRendererProvider) ctx -> new SpiderRenderer(ctx) {
			{
				addLayer(eyes(this, "scorpion_geant"));
			}

			@Override
			public Identifier getTextureLocation(LivingEntityRenderState state) {
				return scorpion;
			}
		});
		Identifier pillager = tex("pillard_des_dunes");
		EntityRendererRegistry.register((EntityType) Monsters.PILLARD_DES_DUNES, (EntityRendererProvider) ctx -> new net.minecraft.client.renderer.entity.PillagerRenderer(ctx) {
			{
				addLayer(eyes(this, "pillard_des_dunes"));
			}

			@Override
			public Identifier getTextureLocation(IllagerRenderState state) {
				return pillager;
			}
		});
		Identifier ember = tex("esprit_de_braise");
		EntityRendererRegistry.register((EntityType) Monsters.ESPRIT_DE_BRAISE, (EntityRendererProvider) ctx -> new BlazeRenderer(ctx) {
			@Override
			public Identifier getTextureLocation(LivingEntityRenderState state) {
				return ember;
			}
		});
		bestiary();
	}

	/** Le bestiaire : un rendu par modèle de base, avec la texture et les yeux de chaque monstre. */
	private static void bestiary() {
		for (var e : com.carlostm2.rpgmod.mob.Bestiary.all().entrySet()) {
			String n = e.getKey().id();
			EntityType<?> type = e.getValue();
			Identifier t = tex(n);
			if (form(type, n)) continue;
			switch (e.getKey().kind()) {
				case ZOMBIE -> zombie(type, n, 1f);
				case SKELETON -> skeleton(type, n);
				case SPIDER -> EntityRendererRegistry.register((EntityType) type, (EntityRendererProvider) ctx -> new SpiderRenderer(ctx) {
					{
						addLayer(eyes(this, n));
					}

					@Override
					public Identifier getTextureLocation(LivingEntityRenderState state) {
						return t;
					}
				});
				case PILLAGER -> EntityRendererRegistry.register((EntityType) type, (EntityRendererProvider) ctx -> new net.minecraft.client.renderer.entity.PillagerRenderer(ctx) {
					{
						addLayer(eyes(this, n));
					}

					@Override
					public Identifier getTextureLocation(IllagerRenderState state) {
						return t;
					}
				});
				case VINDICATOR -> EntityRendererRegistry.register((EntityType) type, (EntityRendererProvider) ctx -> new VindicatorRenderer(ctx) {
					{
						addLayer(eyes(this, n));
					}

					@Override
					public Identifier getTextureLocation(IllagerRenderState state) {
						return t;
					}
				});
				case EVOKER -> EntityRendererRegistry.register((EntityType) type, (EntityRendererProvider) ctx -> new EvokerRenderer(ctx) {
					{
						addLayer(eyes(this, n));
					}

					@Override
					public Identifier getTextureLocation(EvokerRenderState state) {
						return t;
					}
				});
				case WITCH -> EntityRendererRegistry.register((EntityType) type, (EntityRendererProvider) ctx -> new WitchRenderer(ctx) {
					@Override
					public Identifier getTextureLocation(WitchRenderState state) {
						return t;
					}
				});
				case BLAZE -> EntityRendererRegistry.register((EntityType) type, (EntityRendererProvider) ctx -> new BlazeRenderer(ctx) {
					@Override
					public Identifier getTextureLocation(LivingEntityRenderState state) {
						return t;
					}
				});
				case CREEPER -> EntityRendererRegistry.register((EntityType) type, (EntityRendererProvider) ctx -> new CreeperRenderer(ctx) {
					@Override
					public Identifier getTextureLocation(CreeperRenderState state) {
						return t;
					}
				});
			}
		}
	}

}
