package com.carlostm2.rpgmod.client.screen;

import com.carlostm2.rpgmod.net.AllocateStatPayload;
import com.carlostm2.rpgmod.rpg.Progression;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.rpg.RpgData;
import com.carlostm2.rpgmod.rpg.Stat;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Fenêtre de stats (touche K) : répartition des points. */
public class StatsScreen extends Screen {
	private static final int ROW = 24;
	private int left;
	private int top;

	public StatsScreen() {
		super(Component.literal("Statistiques"));
	}

	@Override
	protected void init() {
		left = width / 2 - 140;
		top = 50;
		Stat[] stats = Stat.values();
		for (int i = 0; i < stats.length; i++) {
			final int idx = i;
			int y = top + i * ROW;
			addRenderableWidget(Button.builder(Component.literal("+1"), b -> send(idx, 1))
					.bounds(left + 190, y, 30, 20).build());
			addRenderableWidget(Button.builder(Component.literal("+5"), b -> send(idx, 5))
					.bounds(left + 224, y, 30, 20).build());
		}
		addRenderableWidget(Button.builder(Component.literal("Sorts…"), b -> minecraft.gui.setScreen(new SpellScreen(this)))
				.bounds(width / 2 - 50, height - 28, 100, 20).build());
	}

	private void send(int stat, int amount) {
		ClientPlayNetworking.send(new AllocateStatPayload(stat, amount));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		if (minecraft == null || minecraft.player == null) return;
		RpgData d = RpgAttachments.get(minecraft.player);

		String cls = d.clazz().map(c -> c.displayName).orElse("Sans classe");
		g.centeredText(font, Component.literal(cls + " — Niveau " + d.level()), width / 2, 16, 0xFFFFD700);
		String xp = d.level() >= Progression.MAX_LEVEL ? "Niveau max (V1)" : "XP " + d.xp() + " / " + Progression.xpToNext(d.level());
		g.centeredText(font, Component.literal(xp + "   |   Points à répartir : " + d.points()), width / 2, 30,
				d.points() > 0 ? 0xFF55FF55 : 0xFFAAAAAA);

		Stat[] stats = Stat.values();
		for (int i = 0; i < stats.length; i++) {
			Stat s = stats[i];
			int y = top + i * ROW;
			g.text(font, s.displayName, left, y + 2, 0xFFFFFFFF, true);
			int gear = com.carlostm2.rpgmod.item.Gear.bonus(minecraft.player, s);
			g.text(font, d.stat(s) + (gear > 0 ? " (+" + gear + ")" : ""), left + 140, y + 2, 0xFFFFD700, true);
			g.text(font, s.description, left, y + 12, 0xFF999999, false);
		}

		int y = top + stats.length * ROW + 10;
		g.text(font, String.format("Mana max : %.0f   Régén : %.1f/s", com.carlostm2.rpgmod.rpg.Stats.maxMana(minecraft.player), com.carlostm2.rpgmod.rpg.Stats.manaRegen(minecraft.player)), left, y, 0xFF5DADE2, true);
		g.text(font, String.format("PV max : %.0f", minecraft.player.getMaxHealth()), left, y + 12, 0xFFE74C3C, true);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
