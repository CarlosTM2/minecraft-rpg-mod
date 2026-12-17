package com.carlostm2.rpgmod.dungeon;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Clé de donjon : clic droit pour y entrer avec les joueurs proches (10 blocs). */
public class DungeonKeyItem extends Item {
	public final String dungeon;

	public DungeonKeyItem(Properties properties, String dungeon) {
		super(properties);
		this.dungeon = dungeon;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer p && Dungeons.startWithKey(p, dungeon, player.getItemInHand(hand)) && !p.isCreative())
		{
			player.getItemInHand(hand).shrink(1);
			com.carlostm2.rpgmod.quest.Quests.keyUsed(p, dungeon);
		}
		return InteractionResult.SUCCESS;
	}
}
