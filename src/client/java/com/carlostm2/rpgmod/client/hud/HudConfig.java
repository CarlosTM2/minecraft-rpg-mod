package com.carlostm2.rpgmod.client.hud;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

/** Position du médaillon de classe (coin + décalage), sauvée dans config/rpgmod-hud.json. */
public final class HudConfig {
	public enum Corner { HAUT_GAUCHE, HAUT_DROITE, BAS_GAUCHE, BAS_DROITE }

	public static Corner corner = Corner.HAUT_GAUCHE;
	public static int dx = 2, dy = 2;
	public static boolean hidden = false;

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("rpgmod-hud.json");
	}

	private HudConfig() {
	}

	public static void load() {
		try {
			Path f = file();
			if (!Files.exists(f)) return;
			JsonObject o = JsonParser.parseString(Files.readString(f)).getAsJsonObject();
			corner = Corner.valueOf(o.get("corner").getAsString());
			dx = o.get("dx").getAsInt();
			dy = o.get("dy").getAsInt();
			hidden = o.has("hidden") && o.get("hidden").getAsBoolean();
		} catch (Exception ignored) {
		}
	}

	public static void save() {
		try {
			JsonObject o = new JsonObject();
			o.addProperty("corner", corner.name());
			o.addProperty("dx", dx);
			o.addProperty("dy", dy);
			o.addProperty("hidden", hidden);
			Files.createDirectories(file().getParent());
			Files.writeString(file(), o.toString());
		} catch (Exception ignored) {
		}
	}

	/** Position en haut à gauche du médaillon de taille w x h dans un écran sw x sh. */
	public static int[] place(int sw, int sh, int w, int h) {
		int x = switch (corner) {
			case HAUT_GAUCHE, BAS_GAUCHE -> dx;
			default -> sw - w - dx;
		};
		int y = switch (corner) {
			case HAUT_GAUCHE, HAUT_DROITE -> dy;
			default -> sh - h - dy;
		};
		return new int[]{Math.max(0, Math.min(sw - w, x)), Math.max(0, Math.min(sh - h, y))};
	}
}
