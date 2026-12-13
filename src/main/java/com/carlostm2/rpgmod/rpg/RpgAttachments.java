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

	/** Classe visible par tous les clients (choix du visuel d'armure selon la classe du porteur). */
	public static final AttachmentType<String> PUBLIC_CLASS = AttachmentRegistry.create(RpgMod.id("classe_publique"), b -> b
			.initializer(() -> "")
			.syncWith(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8, AttachmentSyncPredicate.all()));

	/** Élément choisi au niveau 50 ("" = aucun). */
	public static final AttachmentType<String> ELEMENT = AttachmentRegistry.create(RpgMod.id("element"), b -> b
			.persistent(com.mojang.serialization.Codec.STRING)
			.initializer(() -> "")
			.copyOnDeath()
			.syncWith(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8, AttachmentSyncPredicate.targetOnly()));

	/** Deuxième élément, choisi à partir du niveau 150 ("" = aucun). */
	public static final AttachmentType<String> ELEMENT2 = AttachmentRegistry.create(RpgMod.id("element2"), b -> b
			.persistent(com.mojang.serialization.Codec.STRING)
			.initializer(() -> "")
			.copyOnDeath()
			.syncWith(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8, AttachmentSyncPredicate.targetOnly()));

	/** Deuxième classe, choisie au niveau 150 ("" = aucune). */
	public static final AttachmentType<String> SECOND_CLASS = AttachmentRegistry.create(RpgMod.id("classe2"), b -> b
			.persistent(com.mojang.serialization.Codec.STRING)
			.initializer(() -> "")
			.copyOnDeath()
			.syncWith(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8, AttachmentSyncPredicate.targetOnly()));

	/** Éveil obtenu au niveau 200 (id d'Awakening, "maitrise", ou "" = aucun). */
	public static final AttachmentType<String> AWAKENING = AttachmentRegistry.create(RpgMod.id("eveil"), b -> b
			.persistent(com.mojang.serialization.Codec.STRING)
			.initializer(() -> "")
			.copyOnDeath()
			.syncWith(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8, AttachmentSyncPredicate.targetOnly()));

	/** Aura élémentaire d'une créature (donjons élémentaires) : synchronisée avec tous les clients pour l'affichage. */
	public static final AttachmentType<String> MOB_ELEMENT = AttachmentRegistry.create(RpgMod.id("aura"), b -> b
			.persistent(com.mojang.serialization.Codec.STRING)
			.initializer(() -> "")
			.syncWith(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8, AttachmentSyncPredicate.all()));

	public static java.util.Optional<Element> aura(net.minecraft.world.entity.Entity e) {
		String s = ((AttachmentTarget) e).getAttachedOrElse(MOB_ELEMENT, "");
		return s.isEmpty() ? java.util.Optional.empty() : Element.byId(s);
	}

	public static void setAura(net.minecraft.world.entity.Entity e, Element el) {
		((AttachmentTarget) e).setAttached(MOB_ELEMENT, el == null ? "" : el.id);
	}

	public static java.util.Optional<RpgClass> secondClass(Player player) {
		return RpgClass.byId(((AttachmentTarget) player).getAttachedOrElse(SECOND_CLASS, ""));
	}

	public static void setSecondClass(Player player, RpgClass c) {
		((AttachmentTarget) player).setAttached(SECOND_CLASS, c == null ? "" : c.id);
	}

	public static String awakeningId(Player player) {
		return ((AttachmentTarget) player).getAttachedOrElse(AWAKENING, "");
	}

	public static java.util.Optional<Awakening> awakening(Player player) {
		return Awakening.byId(awakeningId(player));
	}

	public static boolean mastery(Player player) {
		return "maitrise".equals(awakeningId(player));
	}

	public static void setAwakening(Player player, String id) {
		((AttachmentTarget) player).setAttached(AWAKENING, id == null ? "" : id);
	}

	public static java.util.Optional<Element> element(Player player) {
		return Element.byId(((AttachmentTarget) player).getAttachedOrElse(ELEMENT, ""));
	}

	public static void setElement(Player player, Element e) {
		((AttachmentTarget) player).setAttached(ELEMENT, e == null ? "" : e.id);
		if (e == null) setElement2(player, null);
	}

	public static java.util.Optional<Element> element2(Player player) {
		return Element.byId(((AttachmentTarget) player).getAttachedOrElse(ELEMENT2, ""));
	}

	public static void setElement2(Player player, Element e) {
		((AttachmentTarget) player).setAttached(ELEMENT2, e == null ? "" : e.id);
	}

	/** L'élément est l'un des deux du joueur (principal ou deuxième). */
	public static boolean hasElement(Player player, Element e) {
		return e != null && (element(player).orElse(null) == e || element2(player).orElse(null) == e);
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
