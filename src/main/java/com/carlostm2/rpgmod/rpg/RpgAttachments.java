package com.carlostm2.rpgmod.rpg;

import com.carlostm2.rpgmod.RpgMod;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.world.entity.player.Player;

public final class RpgAttachments {
	/** Sauvegardé avec le joueur, conservé à la mort, synchronisé avec son propre client. */
	public static final AttachmentType<RpgData> DATA = AttachmentRegistry.create(RpgMod.id("data"), b -> b
			.persistent(RpgData.CODEC)
			.initializer(() -> RpgData.DEFAULT)
			.copyOnDeath()
			.syncWith(RpgData.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

	private RpgAttachments() {
	}

	public static void init() {
		// Charge la classe pour enregistrer l'attachement au démarrage.
	}

	public static RpgData get(Player player) {
		return ((AttachmentTarget) player).getAttachedOrCreate(DATA);
	}

	public static void set(Player player, RpgData data) {
		((AttachmentTarget) player).setAttached(DATA, data);
	}
}
