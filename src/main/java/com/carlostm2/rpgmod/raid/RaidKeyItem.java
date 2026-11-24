package com.carlostm2.rpgmod.raid;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Sceau de raid : clic droit pour ouvrir le raid avec les joueurs proches (10 blocs). */
public class RaidKeyItem extends Item {
	public final String raid;

	public RaidKeyItem(Properties properties, String raid) {
		super(properties);
		this.raid = raid;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer p && Raids.start(p, raid) && !p.isCreative()) player.getItemInHand(hand).shrink(1);
		return InteractionResult.SUCCESS;
	}
}
