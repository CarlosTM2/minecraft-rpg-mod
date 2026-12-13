package com.carlostm2.rpgmod.item;

import com.carlostm2.rpgmod.rpg.RpgAttachments;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Un équipement d'un niveau supérieur à celui du joueur ne peut pas être porté ni utilisé pour frapper. */
public final class LevelGate {
	private static final EquipmentSlot[] WORN = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.OFFHAND};

	private LevelGate() {
	}

	/** Niveau requis par l'objet, 0 s'il n'en a pas. */
	public static int required(ItemStack st) {
		if (st.isEmpty()) return 0;
		RpgItemData d = st.get(RpgItems.DATA);
		return d == null ? 0 : d.level();
	}

	public static boolean tooHigh(Player p, ItemStack st) {
		return required(st) > RpgAttachments.get(p).level();
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(srv -> {
			if (srv.getTickCount() % 10 != 0) return;
			for (ServerPlayer p : srv.getPlayerList().getPlayers()) {
				check(p);
				// Classe publique (visuel des armures pour les autres joueurs).
				String cls = RpgAttachments.get(p).clazz().map(c -> c.id).orElse("");
				if (!cls.equals(((net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) p).getAttachedOrElse(RpgAttachments.PUBLIC_CLASS, "")))
					((net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) p).setAttached(RpgAttachments.PUBLIC_CLASS, cls);
			}
		});
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (player.isCreative() || !tooHigh(player, player.getMainHandItem())) return InteractionResult.PASS;
			if (player instanceof ServerPlayer sp) warn(sp, player.getMainHandItem());
			return InteractionResult.FAIL;
		});
	}

	/** Retire les pièces trop hautes et les remet dans l'inventaire. Rend le nombre de pièces retirées. */
	public static int check(ServerPlayer p) {
		if (p.isCreative() || p.isSpectator() || !p.isAlive()) return 0;
		int n = 0;
		for (EquipmentSlot slot : WORN) {
			ItemStack st = p.getItemBySlot(slot);
			if (!tooHigh(p, st)) continue;
			ItemStack c = st.copy();
			p.setItemSlot(slot, ItemStack.EMPTY);
			if (!p.getInventory().add(c)) p.spawnAtLocation((ServerLevel) p.level(), c);
			warn(p, c);
			n++;
		}
		return n;
	}

	private static void warn(ServerPlayer p, ItemStack st) {
		p.sendOverlayMessage(Component.literal("Niveau " + required(st) + " requis pour " + st.getHoverName().getString() + ".").withStyle(ChatFormatting.RED));
	}
}
