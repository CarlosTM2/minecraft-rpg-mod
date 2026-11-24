package com.carlostm2.rpgmod.client;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.mob.Monsters;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.renderer.entity.CreeperRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.SkeletonRenderer;
import net.minecraft.client.renderer.entity.SpiderRenderer;
import net.minecraft.client.renderer.entity.ZombieRenderer;
import net.minecraft.client.renderer.entity.state.CreeperRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.SkeletonRenderState;
import net.minecraft.client.renderer.entity.state.ZombieRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;

/** Rendu des monstres du mod : modèles vanilla, textures du mod, tailles ajustées. */
@SuppressWarnings({"unchecked", "rawtypes"})
public final class MonsterRenderers {
	private MonsterRenderers() {
	}

	private static Identifier tex(String name) {
		return RpgMod.id("textures/entity/monstres/" + name + ".png");
	}

	private static void zombie(EntityType<?> type, String texture, float scale) {
		Identifier t = tex(texture);
		EntityRendererRegistry.register((EntityType) type, (EntityRendererProvider) ctx -> new ZombieRenderer(ctx) {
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
		Identifier t = tex(texture);
		EntityRendererRegistry.register((EntityType) type, (EntityRendererProvider) ctx -> new SkeletonRenderer(ctx) {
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
		skeleton(Monsters.BRIGAND_DES_STEPPES, "brigand_des_steppes");
		skeleton(Monsters.ARCHER_SYLVESTRE, "archer_sylvestre");
		skeleton(Monsters.SPECTRE_DE_GIVRE, "spectre_de_givre");
		Identifier spider = tex("araignee_tisseuse");
		// Corps invisible des tourelles : le modèle visible est fait d'objets 3D côté serveur.
		EntityRendererRegistry.register((EntityType) Monsters.TOURELLE, (EntityRendererProvider) net.minecraft.client.renderer.entity.NoopRenderer::new);
		EntityRendererRegistry.register((EntityType) Monsters.ARAIGNEE_TISSEUSE, (EntityRendererProvider) ctx -> new SpiderRenderer(ctx) {
			@Override
			public Identifier getTextureLocation(LivingEntityRenderState state) {
				return spider;
			}
		});
		Identifier creeper = tex("champignon_explosif");
		EntityRendererRegistry.register((EntityType) Monsters.CHAMPIGNON_EXPLOSIF, (EntityRendererProvider) ctx -> new CreeperRenderer(ctx) {
			@Override
			public Identifier getTextureLocation(CreeperRenderState state) {
				return creeper;
			}
		});
	}
}
