package com.carlostm2.rpgmod.net;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSource;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;

/**
 * Messages du mod hors du chat : notifications à l'écran, et fenêtres à boutons à la place des liens cliquables.
 * Les morceaux cliquables d'un message deviennent des boutons ; le reste devient le texte de la fenêtre.
 */
public final class Ui {
	private Ui() {
	}

	/** Joueur dans un donjon, un raid ou la Tour (synchronisé au joueur seul) : il est « en combat ». */
	public static final net.fabricmc.fabric.api.attachment.v1.AttachmentType<Boolean> IN_INSTANCE =
			net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry.create(com.carlostm2.rpgmod.RpgMod.id("en_instance"),
					b -> b.initializer(() -> false).syncWith(net.minecraft.network.codec.ByteBufCodecs.BOOL,
							net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate.targetOnly()));
	/** Fin du combat (temps de jeu) : 8 s après le dernier coup reçu d'un monstre ou d'un joueur. */
	public static final net.fabricmc.fabric.api.attachment.v1.AttachmentType<Long> COMBAT_UNTIL =
			net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry.create(com.carlostm2.rpgmod.RpgMod.id("combat_jusqua"),
					b -> b.initializer(() -> 0L).syncWith(net.minecraft.network.codec.ByteBufCodecs.VAR_LONG,
							net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate.targetOnly()));

	private record Pending(MutableComponent body, List<UiPayload.Option> options, int[] color) {
	}

	private static final java.util.Map<ServerPlayer, Pending> PENDING = new java.util.LinkedHashMap<>();

	/** Envoie les messages regroupés du tick. */
	private static void flush() {
		if (PENDING.isEmpty()) return;
		for (var e : PENDING.entrySet())
			if (!e.getKey().hasDisconnected())
				net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(e.getKey(), new UiPayload(e.getValue().body(), e.getValue().color()[0], e.getValue().options()));
		PENDING.clear();
	}

	public static void init() {
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(s -> flush());
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s -> PENDING.clear());
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (entity instanceof ServerPlayer p && taken > 0 && (source.getEntity() instanceof net.minecraft.world.entity.Mob
					|| source.getEntity() instanceof net.minecraft.world.entity.player.Player && source.getEntity() != p))
				((net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) p).setAttached(COMBAT_UNTIL, p.level().getGameTime() + 160);
		});
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(s -> {
			if (s.getTickCount() % 20 != 0) return;
			for (ServerPlayer p : s.getPlayerList().getPlayers()) {
				boolean in = com.carlostm2.rpgmod.dungeon.Dungeons.instanceOf(p) != null || com.carlostm2.rpgmod.raid.Raids.instanceOf(p) != null
						|| com.carlostm2.rpgmod.tower.Towers.instanceOf(p) != null;
				var t = (net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) p;
				if (in != t.getAttachedOrElse(IN_INSTANCE, false)) t.setAttached(IN_INSTANCE, in);
			}
		});
	}

	/** Remplace {@code x.sendSystemMessage(c)} : un joueur reçoit une notification (ou une fenêtre s'il y a des choix). */
	public static void say(Object to, Component c) {
		if (to instanceof ServerPlayer p) {
			// Les messages envoyés au même joueur pendant le même tick sont regroupés en un seul panneau / une seule fenêtre.
			Pending pd = PENDING.computeIfAbsent(p, k -> new Pending(Component.empty(), new ArrayList<>(), new int[]{firstColor(c)}));
			if (!pd.body().getSiblings().isEmpty()) pd.body().append("\n");
			split(c, Style.EMPTY, pd.options(), pd.body());
			return;
		}
		if (to instanceof CommandSource cs) cs.sendSystemMessage(c);
	}

	/** Fenêtre de dialogue explicite. */
	public static void dialog(ServerPlayer p, Component text, List<UiPayload.Option> options) {
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p, new UiPayload(text, 0xFFFFFF, options.isEmpty()
				? List.of(new UiPayload.Option("OK", "", "")) : options));
	}

	private static void split(Component c, Style parent, List<UiPayload.Option> opts, MutableComponent body) {
		Style st = c.getStyle().applyTo(parent);
		ClickEvent ce = st.getClickEvent();
		String own = c.getContents() instanceof net.minecraft.network.chat.contents.PlainTextContents pt ? pt.text() : "";
		if (ce != null && !own.isBlank()) {
			String cmd = ce instanceof ClickEvent.RunCommand rc ? rc.command() : ce instanceof ClickEvent.SuggestCommand sc ? sc.command() : "";
			String hover = st.getHoverEvent() instanceof HoverEvent.ShowText ht ? ht.value().getString() : "";
			opts.add(new UiPayload.Option(own.trim().replaceAll("^\\[|\\]$", ""), cmd, hover));
		} else if (!own.isEmpty()) body.append(Component.literal(own).setStyle(st.withClickEvent(null).withHoverEvent(null)));
		else if (ce == null && !(c.getContents() instanceof net.minecraft.network.chat.contents.PlainTextContents))
			body.append(c.plainCopy().setStyle(st));
		for (Component s : c.getSiblings()) split(s, st, opts, body);
	}

	private static int firstColor(Component c) {
		if (c.getStyle().getColor() != null) return c.getStyle().getColor().getValue();
		for (Component s : c.getSiblings()) {
			int v = firstColor(s);
			if (v != 0xFFFFFF) return v;
		}
		return 0xFFFFFF;
	}

	public static UiPayload.Option option(String label, String command, String hover) {
		return new UiPayload.Option(label, command, hover);
	}

}
