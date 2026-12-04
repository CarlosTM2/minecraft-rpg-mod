package com.carlostm2.rpgmod.card;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Carte de monstre : clic droit pour l'ajouter à sa collection (accroupi : toute la pile). Elle s'échange entre amis. */
public class CardItem extends Item {
	public CardItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack st = player.getItemInHand(hand);
		if (player instanceof ServerPlayer p) {
			Cards.Card c = Cards.byId(st.getOrDefault(Cards.CARD, ""));
			if (c == null) return InteractionResult.FAIL;
			int n = p.isShiftKeyDown() ? st.getCount() : 1;
			Cards.add(p, c, n);
			level.playSound(null, p.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 1.2f);
			if (!p.isCreative()) st.shrink(n);
		}
		return InteractionResult.SUCCESS;
	}

	/** Paquet de cartes : ouverture en machine à sous. */
	public static class PackItem extends Item {
		public final boolean shiny;

		public PackItem(Properties properties, boolean shiny) {
			super(properties);
			this.shiny = shiny;
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			ItemStack st = player.getItemInHand(hand);
			if (player instanceof ServerPlayer p) {
				com.carlostm2.rpgmod.item.SlotMachine.play(p, shiny ? "Paquet de cartes brillant" : "Paquet de cartes", Cards.openPack(shiny, p.getRandom()));
				level.playSound(null, p.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 0.8f);
				com.carlostm2.rpgmod.title.Titles.count(p, "paquets", 1);
				if (!p.isCreative()) st.shrink(1);
			}
			return InteractionResult.SUCCESS;
		}
	}
}
