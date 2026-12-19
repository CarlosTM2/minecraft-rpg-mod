package com.carlostm2.rpgmod.item;

import java.util.List;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Trophées uniques des boss des nouveaux mondes : à la mort de l'Avatar élémentaire, du Roi des Ombres ou de
 * l'Engloutisseur, chaque joueur à moins de 40 blocs a 35 % de chances de recevoir l'un des 4 trophées de ce boss.
 */
public final class BossTrophies {
	public static final double CHANCE = 0.35;

	private BossTrophies() {
	}

	public static List<String> of(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dim) {
		String p = dim == com.carlostm2.rpgmod.world.PlanElementaire.DIM ? "plan" : dim == com.carlostm2.rpgmod.world.RoyaumeOmbres.DIM ? "ombres"
				: dim == com.carlostm2.rpgmod.world.AbyssesProfondes.DIM ? "abysses" : null;
		if (p == null) return List.of();
		return FreeGear.uniques().stream().map(FreeGear.Unique::id).filter(id -> id.startsWith("trophee_" + p + "_")).toList();
	}

	public static void init() {
		ServerLivingEntityEvents.AFTER_DEATH.register((e, src) -> {
			if (!(e.level() instanceof ServerLevel l) || !e.entityTags().contains("rpgmod_avatar")) return;
			List<String> pool = of(l.dimension());
			if (pool.isEmpty()) return;
			for (ServerPlayer p : l.getEntitiesOfClass(ServerPlayer.class, e.getBoundingBox().inflate(40))) {
				if (l.getRandom().nextDouble() >= CHANCE) continue;
				ItemStack st = FreeGear.unique(FreeGear.byId(pool.get(l.getRandom().nextInt(pool.size()))));
				Component name = st.getHoverName();
				if (!p.getInventory().add(st)) p.spawnAtLocation(l, st);
				com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✦ Trophée de boss : ").withStyle(ChatFormatting.GOLD).append(name));
			}
		});
	}
}
