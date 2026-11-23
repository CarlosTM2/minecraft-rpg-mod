package com.carlostm2.rpgmod.client.screen;

import com.carlostm2.rpgmod.client.RpgModClient;
import com.carlostm2.rpgmod.net.SetSlotPayload;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.rpg.RpgClass;
import com.carlostm2.rpgmod.rpg.RpgData;
import com.carlostm2.rpgmod.spell.Spell;
import com.carlostm2.rpgmod.spell.SpellData;
import com.carlostm2.rpgmod.spell.SpellEngine;
import com.carlostm2.rpgmod.spell.Spells;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Choix des 5 sorts équipés : clique un sort, puis un emplacement. */
public class SpellScreen extends Screen {
	private final Screen parent;
	private Spell selected;
	/** Sort dont on affiche la description (l'ultime ne se place pas). */
	private Spell info;
	private final List<Button> spellButtons = new ArrayList<>();
	private final List<Spell> spellList = new ArrayList<>();

	public SpellScreen(Screen parent) {
		super(Component.literal("Sorts"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		spellButtons.clear();
		spellList.clear();
		if (minecraft == null || minecraft.player == null) return;
		RpgData d = RpgAttachments.get(minecraft.player);
		RpgClass c = d.clazz().orElse(null);
		if (c == null) return;

		int left = width / 2 - 150;
		int y = 40;
		for (Spell s : Spells.of(c)) {
			boolean unlocked = SpellEngine.unlocked(d, s);
			Button b = addRenderableWidget(Button.builder(
							Component.literal((unlocked ? "" : "§8") + s.name() + (unlocked ? "" : " (niv. " + s.level() + ")")),
							btn -> {
								selected = s;
								info = s;
							})
					.bounds(left, y, 140, 18).build());
			b.active = unlocked;
			spellButtons.add(b);
			spellList.add(s);
			y += 20;
		}
		// L'ultime : on ne peut pas le déplacer, mais on peut lire sa description.
		Spell ult = Spells.ultimateOf(c);
		if (ult != null) {
			boolean unlocked = SpellEngine.unlocked(d, ult);
			Button b = addRenderableWidget(Button.builder(
							Component.literal("★ " + ult.name() + (unlocked ? "" : " (niv. " + ult.level() + ")")),
							btn -> info = ult)
					.bounds(left, y + 6, 140, 18).build());
			spellButtons.add(b);
			spellList.add(ult);
		}

		int sx = width / 2 + 20;
		for (int i = 0; i < SpellData.ULT_SLOT; i++) {
			final int slot = i;
			addRenderableWidget(Button.builder(Component.literal("Emplacement " + RpgModClient.spellKeyLabel(i)), btn -> {
				if (selected != null) {
					ClientPlayNetworking.send(new SetSlotPayload(slot, selected.id()));
					selected = null;
				}
			}).bounds(sx, 40 + i * 24, 100, 20).build());
			addRenderableWidget(Button.builder(Component.literal("✕"), btn -> ClientPlayNetworking.send(new SetSlotPayload(slot, "")))
					.bounds(sx + 104, 40 + i * 24, 20, 20).build());
		}

		addRenderableWidget(Button.builder(Component.literal("Retour"), btn -> onClose())
				.bounds(width / 2 - 40, height - 28, 80, 20).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		if (minecraft == null || minecraft.player == null) return;
		SpellData sd = SpellEngine.spells(minecraft.player);
		g.centeredText(font, Component.literal("Sorts équipés — clique un sort, puis un emplacement"), width / 2, 16, 0xFFFFD700);

		int sx = width / 2 + 150;
		for (int i = 0; i < SpellData.SLOTS; i++) {
			Spell s = Spells.get(sd.slot(i));
			String name = s == null ? "—" : s.name();
			if (i == SpellData.ULT_SLOT) {
				g.text(font, "Ultime (" + RpgModClient.spellKeyLabel(i) + ") : " + name, width / 2 + 20, 40 + 5 * 24 + 6, 0xFFF4D03F, true);
			} else {
				g.text(font, name, sx, 46 + i * 24, 0xFFFFFFFF, true);
			}
		}

		Spell info = this.info;
		for (int i = 0; i < spellButtons.size(); i++) {
			if (spellButtons.get(i).isHovered()) info = spellList.get(i);
		}
		if (info != null) {
			int y = height - 82;
			g.centeredText(font, Component.literal(info.name() + " — " + info.mana() + " mana, recharge "
					+ String.format("%.1f", info.cooldown() / 20.0) + " s"), width / 2, y, 0xFFFFFFFF);
			int line = 0;
			for (String part : wrap(info.description(), Math.min(width - 20, 360))) {
				g.centeredText(font, Component.literal(part), width / 2, y + 12 + 10 * line++, 0xFFBBBBBB);
			}
		}
	}

	/** Coupe un texte en lignes qui tiennent dans la largeur donnée. */
	private java.util.List<String> wrap(String text, int maxWidth) {
		java.util.List<String> lines = new ArrayList<>();
		StringBuilder cur = new StringBuilder();
		for (String word : text.split(" ")) {
			String next = cur.isEmpty() ? word : cur + " " + word;
			if (font.width(next) > maxWidth && !cur.isEmpty()) {
				lines.add(cur.toString());
				cur = new StringBuilder(word);
			} else {
				cur = new StringBuilder(next);
			}
		}
		if (!cur.isEmpty()) lines.add(cur.toString());
		return lines;
	}

	@Override
	public void onClose() {
		if (minecraft != null) minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
