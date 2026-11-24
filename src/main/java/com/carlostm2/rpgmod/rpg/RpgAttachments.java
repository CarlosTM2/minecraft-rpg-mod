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

	/** Élément choisi au niveau 50 ("" = aucun). */
	public static final AttachmentType<String> ELEMENT = AttachmentRegistry.create(RpgMod.id("element"), b -> b
			.persistent(com.mojang.serialization.Codec.STRING)
			.initializer(() -> "")
			.copyOnDeath()
			.syncWith(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8, AttachmentSyncPredicate.targetOnly()));

	public static java.util.Optional<Element> element(Player player) {
		return Element.byId(((AttachmentTarget) player).getAttachedOrElse(ELEMENT, ""));
	}

	public static void setElement(Player player, Element e) {
		((AttachmentTarget) player).setAttached(ELEMENT, e == null ? "" : e.id);
	}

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
