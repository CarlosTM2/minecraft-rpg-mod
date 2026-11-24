package com.carlostm2.rpgmod.spell;

import com.mojang.datafixers.util.Pair;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Invisibilité des sorts (Voleur, Faucheur) : totale. Les autres joueurs reçoivent un équipement vide
 * (armure et objets en main cachés) tant qu'elle dure, puis le vrai équipement à la fin.
 */
public final class Stealth {
	private static final Set<UUID> HIDDEN = new HashSet<>();
	private static final EquipmentSlot[] SLOTS = {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.HEAD,
			EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

	private Stealth() {
	}

	/** Rend le joueur totalement invisible pendant {@code ticks}. */
	public static void hide(ServerPlayer p, int ticks) {
		Effects.apply(p, Fx.HIDDEN, ticks);
		HIDDEN.add(p.getUUID());
		send(p, true);
	}

	private static void send(ServerPlayer p, boolean empty) {
		List<Pair<EquipmentSlot, ItemStack>> list = new ArrayList<>();
		for (EquipmentSlot s : SLOTS) list.add(Pair.of(s, empty ? ItemStack.EMPTY : p.getItemBySlot(s).copy()));
		ClientboundSetEquipmentPacket packet = new ClientboundSetEquipmentPacket(p.getId(), list);
		for (ServerPlayer o : p.level().players()) {
			if (o != p && o.distanceToSqr(p) < 160 * 160) o.connection.send(packet);
		}
	}

	/** Toutes les 5 ticks : garde l'équipement caché, et le remontre à la fin. */
	public static void tick(MinecraftServer server) {
		if (server.getTickCount() % 5 != 0 || HIDDEN.isEmpty()) return;
		HIDDEN.removeIf(id -> {
			ServerPlayer p = server.getPlayerList().getPlayer(id);
			if (p == null) return true;
			if (Effects.has(p, Fx.HIDDEN) && p.isAlive()) {
				send(p, true);
				return false;
			}
			send(p, false);
			return true;
		});
	}
}
