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
	/** Mode « deuxième classe » (niveau 150) : la classe principale est exclue, un bouton permet de rester pur. */
	private final boolean second;

	public ClassSelectScreen() {
		this(false);
	}

	public ClassSelectScreen(boolean second) {
		super(Component.literal(second ? "Choisis ta deuxième classe (niveau 150)" : "Choisis ta classe"));
		this.second = second;
	}

	private RpgClass main() {
		var p = net.minecraft.client.Minecraft.getInstance().player;
		return p == null ? null : com.carlostm2.rpgmod.rpg.RpgAttachments.get(p).clazz().orElse(null);
	}

	@Override
	protected void init() {
		RpgClass main = second ? main() : null;
		RpgClass[] classes = java.util.Arrays.stream(RpgClass.values()).filter(c -> c != main).toArray(RpgClass[]::new);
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
						if (second) net.minecraft.client.Minecraft.getInstance().player.connection.sendCommand("rpg classe2 " + selected.id);
						else ClientPlayNetworking.send(new ChooseClassPayload(selected.id));
						onClose();
					}
				})
				.bounds(width / 2 - 50, startY + 5 * (bh + 4) + 40, 100, 20)
				.build());
		confirm.active = false;
		if (second && main != null) addRenderableWidget(Button.builder(Component.literal("Rester " + main.displayName + " (Maîtrise)"), b -> {
					net.minecraft.client.Minecraft.getInstance().player.connection.sendCommand("rpg classe2 aucune");
					onClose();
				})
				.bounds(width / 2 - 80, startY + 5 * (bh + 4) + 64, 160, 20)
				.build());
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
			if (second) {
				StringBuilder names = new StringBuilder();
				for (com.carlostm2.rpgmod.spell.Spell s : com.carlostm2.rpgmod.spell.Spells.of(shown))
					if (!s.ultimate() && s.level() <= com.carlostm2.rpgmod.rpg.Ascension.SECOND_SPELL_LEVEL) names.append(names.length() == 0 ? "" : ", ").append(s.name());
				g.centeredText(font, Component.literal("Moitié de ses bonus · sorts : " + names), width / 2, y + 26, 0xFF7DCEA0);
				g.centeredText(font, Component.literal("Niveau 200 : Éveil selon ton élément. Choix définitif."), width / 2, y + 38, 0xFFB0A890);
				return;
			}
			com.carlostm2.rpgmod.spell.Spell first = null;
			for (com.carlostm2.rpgmod.spell.Spell s : com.carlostm2.rpgmod.spell.Spells.of(shown)) {
				if (!s.ultimate() && (first == null || s.level() < first.level())) first = s;
			}
			if (first != null) {
				g.centeredText(font, Component.literal("Premier sort : " + first.name() + " — " + first.description()), width / 2, y + 26, 0xFF7DCEA0);
				g.centeredText(font, Component.literal("Il sera sur la touche ").append(com.carlostm2.rpgmod.client.RpgModClient.SPELL_KEYS[0].getTranslatedKeyMessage())
						.append(Component.literal(" (barre de sorts en bas de l'écran).")), width / 2, y + 38, 0xFFB0A890);
			}
			var pref = com.carlostm2.rpgmod.rpg.ElementStats.classElement(shown);
			if (pref != null) g.centeredText(font, Component.literal("★ Élément de prédilection : " + pref.displayName
					+ " (+10 % si tu le choisis au niveau 50, mais tous les éléments restent possibles)").withStyle(st -> st.withColor(pref.color)), width / 2, y + 50, 0xFFFFFFFF);
		} else {
			g.centeredText(font, Component.literal(second ? "Elle complète ta classe. Ou reste pur pour la Maîtrise au niveau 200."
							: "Ce choix est définitif. Une 2e classe s'ajoutera au niveau 150."),
					width / 2, 40 + 5 * 24 + 14, 0xFFAAAAAA);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
