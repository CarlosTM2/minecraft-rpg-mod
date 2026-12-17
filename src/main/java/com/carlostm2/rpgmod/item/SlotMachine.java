package com.carlostm2.rpgmod.item;

import com.carlostm2.rpgmod.net.SlotRollPayload;
import com.carlostm2.rpgmod.spell.Tasks;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Ouverture « machine à sous » : les rouleaux tournent chez le joueur puis s'arrêtent un par un sur les objets
 * gagnés. Les objets ne sont donnés qu'à la fin de l'animation (ou au sol si le joueur est parti entre-temps).
 */
public final class SlotMachine {
	/** Durées en ticks, communes avec l'affichage client. */
	public static final int FIRST_STOP = 30, STEP = 8, MAX_REELS = 8;

	private SlotMachine() {
	}

	public static int color(ItemStack s) {
		RpgItemData d = s.get(RpgItems.DATA);
		if (d != null) return d.rarityEnum().color;
		Material m = Materials.of(s);
		if (m != null) return m.rarity.color;
		if (s.getItem() instanceof LootBags.BagItem b) return b.tier.rarity.color;
		var card = com.carlostm2.rpgmod.card.Cards.byId(s.getOrDefault(com.carlostm2.rpgmod.card.Cards.CARD, ""));
		if (card != null) return card.rarity().color;
		if (s.getItem() instanceof com.carlostm2.rpgmod.mount.MountWhistleItem w) return w.kind.rarity.color;
		return 0xD0D0D0;
	}

	private static int rank(ItemStack s) {
		RpgItemData d = s.get(RpgItems.DATA);
		if (d != null) return d.rarityEnum().ordinal();
		Material m = Materials.of(s);
		if (m != null) return m.rarity.ordinal();
		if (s.getItem() instanceof LootBags.BagItem b) return b.tier.rarity.ordinal();
		var card = com.carlostm2.rpgmod.card.Cards.byId(s.getOrDefault(com.carlostm2.rpgmod.card.Cards.CARD, ""));
		if (card != null) return card.rarity().ordinal();
		if (s.getItem() instanceof com.carlostm2.rpgmod.mount.MountWhistleItem w) return w.kind.rarity.ordinal();
		return 0;
	}

	public static void play(ServerPlayer p, String title, List<ItemStack> loot) {
		List<ItemStack> items = new ArrayList<>();
		for (ItemStack s : loot) if (!s.isEmpty()) items.add(s);
		if (items.isEmpty()) return;
		// Les plus belles prises en dernier : le suspense monte jusqu'au dernier rouleau.
		items.sort((a, b) -> Integer.compare(rank(a), rank(b)));
		List<ItemStack> shown = items.size() > MAX_REELS ? items.subList(items.size() - MAX_REELS, items.size()) : items;
		List<Integer> colors = new ArrayList<>();
		for (ItemStack s : shown) colors.add(color(s));
		boolean client = ServerPlayNetworking.canSend(p, SlotRollPayload.TYPE);
		if (client) ServerPlayNetworking.send(p, new SlotRollPayload(title, copy(shown), colors));
		ServerLevel level = (ServerLevel) p.level();
		int n = shown.size();
		int best = 0;
		for (ItemStack s : items) best = Math.max(best, rank(s));
		if (client) {
			for (int i = 0; i < n; i++) {
				float pitch = 0.8f + 0.12f * i;
				Tasks.later(FIRST_STOP + STEP * i, () -> level.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, pitch));
			}
		}
		int end = client ? FIRST_STOP + STEP * (n - 1) + 6 : 0;
		int top = best;
		Vec3 pos = p.position();
		Tasks.later(end, () -> deliver(p, level, pos, title, items, top));
	}

	private static List<ItemStack> copy(List<ItemStack> l) {
		List<ItemStack> out = new ArrayList<>();
		for (ItemStack s : l) out.add(s.copy());
		return out;
	}

	private static void deliver(ServerPlayer p, ServerLevel level, Vec3 pos, String title, List<ItemStack> items, int best) {
		boolean here = !p.hasDisconnected() && p.isAlive();
		MutableComponent msg = Component.literal(title + " : ").withStyle(ChatFormatting.GOLD);
		for (int i = 0; i < items.size(); i++) {
			ItemStack s = items.get(i);
			if (i > 0) msg.append(Component.literal(", ").withStyle(ChatFormatting.GRAY));
			msg.append(s.getCount() > 1 ? Component.literal(s.getCount() + "× ").append(s.getHoverName()) : s.getHoverName());
			ItemStack give = s.copy();
			if (!here || !p.getInventory().add(give)) {
				ServerLevel dl = here ? (ServerLevel) p.level() : level;
				Vec3 at = here ? p.position() : pos;
				ItemEntity e = new ItemEntity(dl, at.x, at.y + 0.5, at.z, give);
				e.setDefaultPickUpDelay();
				dl.addFreshEntity(e);
			}
		}
		if (!here) return;
		com.carlostm2.rpgmod.net.Ui.say(p, msg);
		if (best >= ItemRarity.EPIQUE.ordinal()) level.playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.8f, 1.1f);
		else level.playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6f, 1.3f);
	}
}
