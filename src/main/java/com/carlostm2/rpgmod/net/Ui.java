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

	/** Remplace {@code x.sendSystemMessage(c)} : un joueur reçoit une notification (ou une fenêtre s'il y a des choix). */
	public static void say(Object to, Component c) {
		if (to instanceof ServerPlayer p) {
			List<UiPayload.Option> opts = new ArrayList<>();
			MutableComponent body = Component.empty();
			split(c, Style.EMPTY, opts, body);
			int color = firstColor(c);
			net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p, new UiPayload(opts.isEmpty() ? c : body, color, opts));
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
