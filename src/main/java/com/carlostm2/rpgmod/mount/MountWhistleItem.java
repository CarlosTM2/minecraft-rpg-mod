package com.carlostm2.rpgmod.mount;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Sifflet de monture : clic droit pour appeler la monture, à nouveau pour la renvoyer. */
public class MountWhistleItem extends Item {
	public final Mounts.Kind kind;

	public MountWhistleItem(Properties properties, Mounts.Kind kind) {
		super(properties);
		this.kind = kind;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer p) {
			p.getCooldowns().addCooldown(player.getItemInHand(hand), 20);
			Mounts.use(p, kind);
		}
		return InteractionResult.SUCCESS;
	}
}
