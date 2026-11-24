package com.carlostm2.rpgmod.client.screen;

import com.carlostm2.rpgmod.client.hud.HudConfig;
import com.carlostm2.rpgmod.client.hud.RpgHud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Écran pour placer le médaillon de classe : coin, flèches pour l'ajuster, masquer. */
public class HudEditScreen extends Screen {
	private final Screen parent;

	public HudEditScreen(Screen parent) {
		super(Component.literal("Position du HUD"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		int cx = width / 2, cy = height / 2;
		HudConfig.Corner[] cs = HudConfig.Corner.values();
		String[] names = {"Haut gauche", "Haut droite", "Bas gauche", "Bas droite"};
		for (int i = 0; i < cs.length; i++) {
			HudConfig.Corner c = cs[i];
			addRenderableWidget(Button.builder(Component.literal(names[i]), b -> {
				HudConfig.corner = c;
				HudConfig.dx = 2;
				HudConfig.dy = 2;
				HudConfig.save();
			}).bounds(cx - 100 + (i % 2) * 102, cy - 50 + (i / 2) * 22, 98, 20).build());
		}
		int y = cy + 0;
		addRenderableWidget(Button.builder(Component.literal("←"), b -> move(-4, 0)).bounds(cx - 70, y + 12, 20, 20).build());
		addRenderableWidget(Button.builder(Component.literal("→"), b -> move(4, 0)).bounds(cx + 50, y + 12, 20, 20).build());
		addRenderableWidget(Button.builder(Component.literal("↑"), b -> move(0, -4)).bounds(cx - 10, y, 20, 20).build());
		addRenderableWidget(Button.builder(Component.literal("↓"), b -> move(0, 4)).bounds(cx - 10, y + 24, 20, 20).build());
		addRenderableWidget(Button.builder(Component.literal(HudConfig.hidden ? "Afficher" : "Masquer"), b -> {
			HudConfig.hidden = !HudConfig.hidden;
			HudConfig.save();
			rebuildWidgets();
		}).bounds(cx - 100, y + 52, 98, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Terminé"), b -> onClose()).bounds(cx + 2, y + 52, 98, 20).build());
	}

	private void move(int x, int y) {
		boolean right = HudConfig.corner == HudConfig.Corner.HAUT_DROITE || HudConfig.corner == HudConfig.Corner.BAS_DROITE;
		boolean bottom = HudConfig.corner == HudConfig.Corner.BAS_GAUCHE || HudConfig.corner == HudConfig.Corner.BAS_DROITE;
		HudConfig.dx = Math.max(0, HudConfig.dx + (right ? -x : x));
		HudConfig.dy = Math.max(0, HudConfig.dy + (bottom ? -y : y));
		HudConfig.save();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		g.centeredText(font, "Place le médaillon de classe où tu veux", width / 2, height / 2 - 70, 0xFFD4AC0D);
		RpgHud.drawBadge(g, true);
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}
}
