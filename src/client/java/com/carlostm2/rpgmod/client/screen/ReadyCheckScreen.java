package com.carlostm2.rpgmod.client.screen;

import com.carlostm2.rpgmod.net.ActionPayload;
import com.carlostm2.rpgmod.net.ReadyCheckPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Écran de préparation de groupe : le donjon, le compte à rebours, une ligne par membre (prêt / en attente / passe,
 * distance, niveau) et de gros boutons. Membres : « Prêt » / « Je passe ». Chef : « Lancer » / « Annuler ».
 */
public class ReadyCheckScreen extends Screen {
	private static ReadyCheckPayload state;
	private static final int W = 260, ROW = 22;

	public ReadyCheckScreen() {
		super(Component.literal("Préparation du groupe"));
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(ReadyCheckPayload.TYPE, (payload, ctx) -> ctx.client().execute(() -> {
			Minecraft mc = Minecraft.getInstance();
			if (payload.closed()) {
				state = null;
				if (mc.gui.screen() instanceof ReadyCheckScreen) mc.gui.setScreen(null);
				if (!payload.note().isEmpty() && mc.player != null) mc.player.sendOverlayMessage(Component.literal(payload.note()));
				return;
			}
			boolean wasOpen = mc.gui.screen() instanceof ReadyCheckScreen;
			boolean changed = state == null || state.leader() != payload.leader() || state.rows().size() != payload.rows().size();
			state = payload;
			if (!wasOpen && mc.gui.screen() == null) mc.gui.setScreen(new ReadyCheckScreen());
			else if (wasOpen && changed) ((ReadyCheckScreen) mc.gui.screen()).rebuildWidgets();
		}));
	}

	private int left() {
		return (width - W) / 2;
	}

	private int top() {
		return Math.max(10, height / 2 - 70 - (state == null ? 0 : state.rows().size() * ROW / 2));
	}

	private void send(String kind) {
		ClientPlayNetworking.send(new ActionPayload(kind, ""));
	}

	@Override
	protected void init() {
		if (state == null) return;
		int y = top() + 44 + state.rows().size() * ROW + 10;
		int x = left();
		if (state.leader()) {
			addRenderableWidget(Button.builder(Component.literal("✔ Lancer maintenant"), b -> send("lancer")).bounds(x + 10, y, 115, 22).build());
			addRenderableWidget(Button.builder(Component.literal("✖ Annuler"), b -> send("annuler_depart")).bounds(x + W - 125, y, 115, 22).build());
		} else {
			addRenderableWidget(Button.builder(Component.literal("✔ Je suis prêt"), b -> send("pret")).bounds(x + 10, y, 115, 22).build());
			addRenderableWidget(Button.builder(Component.literal("✖ Je passe"), b -> send("passe")).bounds(x + W - 125, y, 115, 22).build());
		}
		addRenderableWidget(Button.builder(Component.literal("Masquer"), b -> onClose()).bounds(x + W / 2 - 40, y + 28, 80, 18).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		if (state == null) return;
		int x = left(), y = top();
		int h = 44 + state.rows().size() * ROW + 62;
		g.fill(x, y, x + W, y + h, 0xE0101018);
		g.fill(x, y, x + W, y + 2, 0xFFFFD700);
		g.centeredText(font, Component.literal("⚔ " + state.dungeon()), x + W / 2, y + 8, 0xFFFFD700);
		g.centeredText(font, Component.literal("Niveau " + state.level() + " · départ dans " + state.seconds() + " s"), x + W / 2, y + 20, 0xFFBBBBBB);
		// Barre du compte à rebours.
		int bar = (int) ((W - 20) * Math.min(1, state.seconds() / 30.0));
		g.fill(x + 10, y + 32, x + W - 10, y + 35, 0xFF303040);
		g.fill(x + 10, y + 32, x + 10 + bar, y + 35, state.seconds() <= 5 ? 0xFFE05050 : 0xFF50C878);
		int ry = y + 44;
		for (ReadyCheckPayload.Row r : state.rows()) {
			int color = switch (r.state()) {
				case 1 -> 0xFF50C878;
				case 2, 3 -> 0xFFE05050;
				default -> 0xFFE0C050;
			};
			String icon = switch (r.state()) {
				case 1 -> "✔ Prêt";
				case 2 -> "✖ Passe";
				case 3 -> "✖ Hors ligne";
				default -> "… Attente";
			};
			g.fill(x + 8, ry, x + W - 8, ry + ROW - 3, 0x60FFFFFF & 0x30FFFFFF);
			g.fill(x + 8, ry, x + 11, ry + ROW - 3, color);
			g.text(font, r.name(), x + 16, ry + 2, 0xFFFFFFFF, false);
			g.text(font, r.info(), x + 16, ry + 11, r.levelOk() ? 0xFF999999 : 0xFFE05050, false);
			g.text(font, icon, x + W - 14 - font.width(icon), ry + 6, color, false);
			ry += ROW;
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
