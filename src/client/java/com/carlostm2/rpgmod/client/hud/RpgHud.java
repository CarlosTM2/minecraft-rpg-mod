package com.carlostm2.rpgmod.client.hud;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.rpg.Progression;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.rpg.RpgData;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * HUD façon Wynncraft : barre de vie à gauche et de mana à droite au-dessus de la barre d'objets
 * (à la place des cœurs et de la faim), niveau au centre, barre d'XP RPG par-dessus celle de vanilla,
 * et un petit médaillon de classe en haut à gauche.
 */
public final class RpgHud {
	static final Identifier FRAME = RpgMod.id("hud/bar_frame");
	static final Identifier HEALTH = RpgMod.id("hud/fill_health");
	static final Identifier MANA = RpgMod.id("hud/fill_mana");
	static final Identifier XP = RpgMod.id("hud/fill_xp");
	static final Identifier XP_BG = Identifier.withDefaultNamespace("hud/experience_bar_background");
	static final Identifier XP_PROGRESS = Identifier.withDefaultNamespace("hud/experience_bar_progress");
	static final Identifier FOOD = RpgMod.id("hud/fill_food");
	static final Identifier SHIELD = RpgMod.id("hud/fill_shield");
	static final Identifier PANEL = RpgMod.id("menu/panel");
	static final Identifier HEART = Identifier.withDefaultNamespace("hud/heart/full");
	static final Identifier FOOD_ICON = Identifier.withDefaultNamespace("hud/food_full");
	static final Identifier MANA_ICON = RpgMod.id("spell/orb");
	static final Identifier ARMOR_ICON = Identifier.withDefaultNamespace("hud/armor_full");
	static final Identifier ARMOR_FILL = RpgMod.id("hud/fill_armor");
	public static final int BAR_W = 80, BAR_H = 11;

	private RpgHud() {
	}

	static boolean survival(Minecraft mc) {
		return mc.player != null && !mc.player.isCreative() && !mc.player.isSpectator();
	}

	/** Médaillon de classe (position réglable : menu K > Personnage > « Déplacer le HUD »). */
	public static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
		if (HudConfig.hidden) return;
		drawBadge(g, false);
	}

	public static void drawBadge(GuiGraphicsExtractor g, boolean editing) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		RpgData d = RpgAttachments.get(mc.player);
		Font font = mc.font;
		String cls = d.clazz().map(c -> c.displayName).orElse("Sans classe");
		int color = d.clazz().map(c -> c.color).orElse(0xFFFFFF) | 0xFF000000;
		String lvl = "Niv. " + d.level();
		String pts = d.points() > 0 ? "+" + d.points() + " points (K)" : null;
		com.carlostm2.rpgmod.title.TitleData td = com.carlostm2.rpgmod.title.Titles.data(mc.player);
		com.carlostm2.rpgmod.title.Title shown = td.shown().isEmpty() ? null : com.carlostm2.rpgmod.title.Titles.get(td.shown());
		if (shown != null) lvl = lvl + "  « " + shown.name() + " »" + (td.first(shown.id()) ? " ★" : "");
		int titleColor = shown == null ? 0xFFEDE6D6 : (shown.rarity().color | 0xFF000000);
		int w = Math.max(Math.max(font.width(cls), font.width(lvl)), pts == null ? 0 : font.width(pts)) + 14;
		int h = pts == null ? 28 : 38;
		int[] pos = HudConfig.place(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight(), w, h);
		int x = pos[0], y = pos[1];
		g.blitSprite(RenderPipelines.GUI_TEXTURED, PANEL, x, y, w, h);
		if (editing) g.outline(x - 1, y - 1, w + 2, h + 2, 0xFF7DCEA0);
		g.text(font, cls, x + 7, y + 5, color, true);
		g.text(font, lvl, x + 7, y + 15, titleColor, true);
		if (pts != null) g.text(font, pts, x + 7, y + 25, 0xFFFFD700, true);
	}

	/** Vie, mana, faim, niveau et XP au-dessus de la barre d'objets. */
	public static void extractBars(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		RpgData d = RpgAttachments.get(mc.player);
		Font font = mc.font;
		int sw = mc.getWindow().getGuiScaledWidth();
		int sh = mc.getWindow().getGuiScaledHeight();
		int cx = sw / 2;

		// Barre d'XP RPG par-dessus celle de vanilla (182 x 5).
		boolean maxed = d.level() >= Progression.MAX_LEVEL;
		float xpRatio = maxed ? 1f : (float) d.xp() / Math.max(1, Progression.xpToNext(d.level()));
		int xx = cx - 91, xy = sh - 29;
		// Sprites de la barre vanilla : un pack de textures qui les change s'applique aussi à l'XP RPG.
		g.blitSprite(RenderPipelines.GUI_TEXTURED, XP_BG, xx, xy, 182, 5);
		int fw = Math.round(182 * Math.max(0f, Math.min(1f, xpRatio)));
		// Comme la barre vanilla : on découpe le sprite de progression (pas de ciseaux, qui décalaient l'affichage).
		if (fw > 0) g.blitSprite(RenderPipelines.GUI_TEXTURED, XP_PROGRESS, 182, 5, 0, 0, xx, xy, fw, 5);

		if (!survival(mc)) return;
		int y = sh - 42;

		// Vie (+ absorption en jaune).
		float hp = mc.player.getHealth(), maxHp = mc.player.getMaxHealth(), abs = mc.player.getAbsorptionAmount();
		int lx = cx - 91;
		bar(g, lx, y, hp / maxHp, HEALTH);
		if (abs > 0) fillSprite(g, SHIELD, lx + 2, y + 2, BAR_W - 4, 2, Math.min(1f, abs / maxHp));
		g.blitSprite(RenderPipelines.GUI_TEXTURED, HEART, lx + 3, y + 1, 9, 9);
		g.centeredText(font, Math.round(hp + abs) + " / " + Math.round(maxHp), lx + BAR_W / 2 + 5, y + 2, 0xFFFFFFFF);

		// Armure : fine barre sous la vie + valeur à gauche.
		int armor = mc.player.getArmorValue();
		g.fill(lx + 2, y + BAR_H, lx + BAR_W - 2, y + BAR_H + 2, 0xFF101010);
		fillSprite(g, ARMOR_FILL, lx + 2, y + BAR_H, BAR_W - 4, 2, Math.min(1f, armor / 30f));
		if (armor > 0) {
			String av = String.valueOf(armor);
			g.blitSprite(RenderPipelines.GUI_TEXTURED, ARMOR_ICON, lx - 11, y + 1, 9, 9);
			g.text(font, av, lx - 13 - font.width(av), y + 2, 0xFFD0D3D4, true);
		}

		// Mana.
		float max = com.carlostm2.rpgmod.rpg.Stats.maxMana(mc.player);
		int rx = cx + 91 - BAR_W;
		bar(g, rx, y, max > 0 ? d.mana() / max : 0, MANA);
		g.blitSprite(RenderPipelines.GUI_TEXTURED, MANA_ICON, rx + BAR_W - 12, y + 1, 9, 9);
		g.centeredText(font, Math.round(d.mana()) + " / " + Math.round(max), rx + BAR_W / 2 - 5, y + 2, 0xFFFFFFFF);

		// Faim : fine barre sous la mana, icône seulement quand elle baisse.
		int food = mc.player.getFoodData().getFoodLevel();
		g.fill(rx + 2, y + BAR_H, rx + BAR_W - 2, y + BAR_H + 2, 0xFF101010);
		fillSprite(g, FOOD, rx + 2, y + BAR_H, BAR_W - 4, 2, food / 20f);
		if (food < 20) {
			g.blitSprite(RenderPipelines.GUI_TEXTURED, FOOD_ICON, rx + BAR_W + 2, y + 1, 9, 9);
			g.text(font, String.valueOf(food), rx + BAR_W + 12, y + 2, food <= 6 ? 0xFFFF5555 : 0xFFF0B27A, true);
		}

		// Niveau au centre.
		String lvl = String.valueOf(d.level());
		g.centeredText(font, lvl, cx, y + 2, 0xFF80FF20);
	}

	private static void bar(GuiGraphicsExtractor g, int x, int y, float ratio, Identifier fill) {
		g.blitSprite(RenderPipelines.GUI_TEXTURED, FRAME, x, y, BAR_W, BAR_H);
		fillSprite(g, fill, x + 2, y + 2, BAR_W - 4, BAR_H - 4, ratio);
	}

	static void fillSprite(GuiGraphicsExtractor g, Identifier fill, int x, int y, int w, int h, float ratio) {
		ratio = Math.max(0f, Math.min(1f, ratio));
		int fw = Math.round(w * ratio);
		if (fw > 0) g.blitSprite(RenderPipelines.GUI_TEXTURED, fill, x, y, fw, h);
	}
}
