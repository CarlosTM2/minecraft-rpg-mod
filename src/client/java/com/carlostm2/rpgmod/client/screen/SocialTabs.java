package com.carlostm2.rpgmod.client.screen;

import com.carlostm2.rpgmod.item.Economy;
import com.carlostm2.rpgmod.net.ActionPayload;
import com.carlostm2.rpgmod.net.AuctionListPayload;
import com.carlostm2.rpgmod.net.InfoPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Onglets Guilde et Ventes (hôtel des ventes) : données reçues du serveur à l'ouverture. */
public final class SocialTabs {
	static List<AuctionListPayload.Entry> auctions = new ArrayList<>();
	static List<String> guild = new ArrayList<>();
	private static int page;
	private static final int ROWS = 9;
	private static Runnable refresh = () -> {
	};
	private static boolean fromServer;

	private SocialTabs() {
	}

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(AuctionListPayload.TYPE, (payload, ctx) -> ctx.client().execute(() -> {
			auctions = new ArrayList<>(payload.entries());
			if (Minecraft.getInstance().gui.screen() instanceof RpgMenuScreen) {
				fromServer = true;
				refresh.run();
				fromServer = false;
			}
		}));
		ClientPlayNetworking.registerGlobalReceiver(InfoPayload.TYPE, (payload, ctx) -> ctx.client().execute(() -> {
			if (payload.kind().equals("guilde")) guild = new ArrayList<>(payload.lines());
		}));
	}

	// ------------------------------------------------------------------ Ventes

	static void initAuctions(int left, int top, int w, Consumer<Button> add, Runnable rebuild) {
		refresh = rebuild;
		if (!fromServer) ClientPlayNetworking.send(new ActionPayload("ah_open", ""));
		int from = page * ROWS;
		for (int i = from; i < Math.min(auctions.size(), from + ROWS); i++) {
			var e = auctions.get(i);
			int y = top + 50 + (i - from) * 20;
			add.accept(Button.builder(Component.literal(e.mine() ? "Retirer" : "Acheter"),
					b -> ClientPlayNetworking.send(new ActionPayload(e.mine() ? "ah_cancel" : "ah_buy", e.id()))).bounds(left + w - 70, y, 56, 16).build());
		}
		add.accept(Button.builder(Component.literal("<"), b -> {
			page = Math.max(0, page - 1);
			rebuild.run();
		}).bounds(left + w - 60, top + 30, 20, 14).build());
		add.accept(Button.builder(Component.literal(">"), b -> {
			page = Math.min(Math.max(0, (auctions.size() - 1) / ROWS), page + 1);
			rebuild.run();
		}).bounds(left + w - 36, top + 30, 20, 14).build());
	}

	static void drawAuctions(RpgMenuScreen s, GuiGraphicsExtractor g, Font font, int left, int top, int w, int h) {
		s.panelPublic(g, left + 8, top + 28, left + w - 8, top + h - 8, "Hôtel des ventes — " + auctions.size() + " annonce(s)");
		int from = page * ROWS;
		var mc = Minecraft.getInstance();
		if (auctions.isEmpty()) g.text(font, "Aucune annonce. Vends l'objet tenu : /rpg hdv vendre <prix>", left + 16, top + 54, 0xFF9A9384, false);
		for (int i = from; i < Math.min(auctions.size(), from + ROWS); i++) {
			var e = auctions.get(i);
			int y = top + 50 + (i - from) * 20;
			g.fill(left + 14, y - 1, left + w - 14, y + 17, e.mine() ? 0x33406040 : 0x22000000);
			g.item(e.item(), left + 16, y);
			String name = e.item().getHoverName().getString();
			if (font.width(name) > 150) name = font.plainSubstrByWidth(name, 146) + "…";
			g.text(font, name, left + 38, y + 1, 0xFFEDE6D6, false);
			g.text(font, "par " + e.seller(), left + 38, y + 9, 0xFF6B6455, false);
			boolean afford = mc.player != null && Economy.purse(mc.player) >= e.price();
			g.text(font, Economy.format(e.price()), left + w - 150, y + 5, e.mine() ? 0xFF9A9384 : afford ? 0xFFF4D03F : 0xFFE74C3C, false);
		}
		g.text(font, "Taxe de 5 % à la vente · 10 annonces max · 7 jours · Page " + (page + 1), left + 16, top + h - 20, 0xFF6B6455, false);
	}

	// ------------------------------------------------------------------ Guilde

	static void initGuild() {
		ClientPlayNetworking.send(new ActionPayload("guild_open", ""));
	}

	static void drawGuild(RpgMenuScreen s, GuiGraphicsExtractor g, Font font, int left, int top, int w, int h) {
		if (guild.isEmpty() || guild.get(0).isEmpty()) {
			s.panelPublic(g, left + 8, top + 28, left + w - 8, top + h - 8, "Guilde");
			String[] help = {"Tu n'as pas encore de guilde.", "",
					"/rpg guilde creer <nom>  — fonder une guilde (5 000 pièces)",
					"/rpg guilde inviter <joueur>  — inviter (chef)",
					"/rpg guilde rejoindre <nom>  — accepter une invitation",
					"/rpg guilde deposer <montant>  — banque commune",
					"/rpg g <message>  — canal de guilde", "",
					"Bonus : +5 à +10 % d'XP quand un membre est à moins de 64 blocs."};
			for (int i = 0; i < help.length; i++) g.text(font, help[i], left + 18, top + 50 + i * 13, i == 0 ? 0xFFEDE6D6 : 0xFF9A9384, false);
			return;
		}
		s.panelPublic(g, left + 8, top + 28, left + w - 8, top + h - 8, "⚑ " + guild.get(0));
		g.text(font, "Chef : " + guild.get(1), left + 18, top + 50, 0xFFF4D03F, false);
		g.text(font, "Banque : " + guild.get(2), left + 18, top + 62, 0xFFEDE6D6, false);
		g.text(font, "Bonus d'XP actuel : +" + guild.get(3) + " %", left + 18, top + 74, 0xFF7DCEA0, false);
		g.text(font, "Membres (" + (guild.size() - 4) + ")", left + 18, top + 92, 0xFFD4AC0D, false);
		for (int i = 4; i < guild.size(); i++) {
			String m = guild.get(i);
			boolean on = m.startsWith("1");
			int j = i - 4;
			g.text(font, (on ? "● " : "○ ") + m.substring(1), left + 18 + (j / 10) * 180, top + 106 + (j % 10) * 12, on ? 0xFF7DCEA0 : 0xFF6B6455, false);
		}
	}

	// ------------------------------------------------------------------ Banque

	static void initBank(int left, int top, int w, Consumer<Button> add) {
		add.accept(Button.builder(Component.literal("Ouvrir mon coffre (54 places)"), b -> ClientPlayNetworking.send(new ActionPayload("bank_open", "")))
				.bounds(left + 18, top + 120, 170, 20).build());
		add.accept(Button.builder(Component.literal("Coffre de guilde"), b -> ClientPlayNetworking.send(new ActionPayload("bank_guild", "")))
				.bounds(left + 196, top + 120, 120, 20).build());
		String[][] dep = {{"Déposer 1 argent", "100"}, {"Déposer 1 or", "10000"}, {"Tout déposer", "-1"}};
		String[][] wd = {{"Retirer 1 argent", "100"}, {"Retirer 1 or", "10000"}, {"Tout retirer", "-1"}};
		for (int i = 0; i < 3; i++) {
			String[] d = dep[i], r = wd[i];
			add.accept(Button.builder(Component.literal(d[0]), b -> ClientPlayNetworking.send(new ActionPayload("bank_dep", d[1])))
					.bounds(left + 18 + i * 118, top + 160, 112, 18).build());
			add.accept(Button.builder(Component.literal(r[0]), b -> ClientPlayNetworking.send(new ActionPayload("bank_wd", r[1])))
					.bounds(left + 18 + i * 118, top + 184, 112, 18).build());
		}
	}

	static void drawBank(RpgMenuScreen s, GuiGraphicsExtractor g, Font font, int left, int top, int w, int h) {
		s.panelPublic(g, left + 8, top + 28, left + w - 8, top + h - 8, "Banque");
		var p = Minecraft.getInstance().player;
		if (p == null) return;
		int bank = ((net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) p).getAttachedOrElse(com.carlostm2.rpgmod.item.Storage.BANK_COINS, 0);
		g.text(font, "Bourse : " + Economy.format(Economy.purse(p)), left + 18, top + 52, 0xFFEDE6D6, false);
		g.text(font, "En banque : " + Economy.format(bank), left + 18, top + 66, 0xFFF4D03F, false);
		g.text(font, "Guichet : à utiliser près d'un banquier (capitales, Sanctuaire de l'Éveil).", left + 18, top + 86, 0xFFE8A33D, false);
		g.text(font, "L'argent et le coffre de banque sont conservés à la mort.", left + 18, top + 98, 0xFF9A9384, false);
		g.text(font, "Objets", left + 18, top + 110, 0xFFD4AC0D, false);
		g.text(font, "Argent", left + 18, top + 148, 0xFFD4AC0D, false);
	}
}
