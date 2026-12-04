package com.carlostm2.rpgmod.client.screen;

import com.carlostm2.rpgmod.net.ChooseClassPayload;
import com.carlostm2.rpgmod.rpg.RpgClass;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Choix de la classe de base (définitif). */
public class ClassSelectScreen extends Screen {
	private RpgClass hovered;
	private RpgClass selected;
	private Button confirm;

	public ClassSelectScreen() {
		super(Component.literal("Choisis ta classe"));
	}

	@Override
	protected void init() {
		RpgClass[] classes = RpgClass.values();
		int bw = 100, bh = 20, gap = 6, cols = 2;
		int startX = width / 2 - (cols * bw + gap) / 2;
		int startY = 40;
		for (int i = 0; i < classes.length; i++) {
			RpgClass c = classes[i];
			int col = i % cols, row = i / cols;
			addRenderableWidget(Button.builder(Component.literal(c.displayName), b -> {
						selected = c;
						confirm.active = true;
					})
					.bounds(startX + col * (bw + gap), startY + row * (bh + 4), bw, bh)
					.build());
		}
		confirm = addRenderableWidget(Button.builder(Component.literal("Confirmer"), b -> {
					if (selected != null) {
						ClientPlayNetworking.send(new ChooseClassPayload(selected.id));
						onClose();
					}
				})
				.bounds(width / 2 - 50, startY + 5 * (bh + 4) + 40, 100, 20)
				.build());
		confirm.active = false;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		g.centeredText(font, title, width / 2, 20, 0xFFFFD700);
		RpgClass shown = selected;
		if (shown != null) {
			int y = 40 + 5 * 24 + 8;
			g.centeredText(font, Component.literal(shown.displayName), width / 2, y, shown.color | 0xFF000000);
			g.centeredText(font, Component.literal("Style : " + shown.description), width / 2, y + 12, 0xFFDDDDDD);
			com.carlostm2.rpgmod.spell.Spell first = null;
			for (com.carlostm2.rpgmod.spell.Spell s : com.carlostm2.rpgmod.spell.Spells.of(shown)) {
				if (!s.ultimate() && (first == null || s.level() < first.level())) first = s;
			}
			if (first != null) {
				g.centeredText(font, Component.literal("Premier sort : " + first.name() + " — " + first.description()), width / 2, y + 26, 0xFF7DCEA0);
				g.centeredText(font, Component.literal("Il sera sur la touche ").append(com.carlostm2.rpgmod.client.RpgModClient.SPELL_KEYS[0].getTranslatedKeyMessage())
						.append(Component.literal(" (barre de sorts en bas de l'écran).")), width / 2, y + 38, 0xFFB0A890);
			}
		} else {
			g.centeredText(font, Component.literal("Ce choix est définitif. Une 2e classe s'ajoutera au niveau 150."),
					width / 2, 40 + 5 * 24 + 14, 0xFFAAAAAA);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
