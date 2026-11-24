package com.carlostm2.rpgmod.client.screen;

import com.carlostm2.rpgmod.item.Economy;
import com.carlostm2.rpgmod.item.Shop;
import com.carlostm2.rpgmod.net.ShopPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Onglet Marchand : acheter auprès d'un villageois ou d'un marchand ambulant, revendre l'objet en main. */
final class ShopTab {
	private static final int ROW = 22, COL_W = 188;
	private final List<Button> buy = new ArrayList<>();

	private int[] pos(int left, int top, int i) {
		int perCol = 8;
		return new int[]{left + 10 + (i / perCol) * (COL_W + 6), top + 46 + (i % perCol) * ROW};
	}

	void init(int left, int top, Player p, Consumer<Button> add) {
		buy.clear();
		List<Shop.Offer> offers = Shop.offers();
		int purse = Economy.purse(p);
		boolean near = Shop.nearMerchant(p);
		for (int i = 0; i < offers.size() && i < 16; i++) {
			Shop.Offer o = offers.get(i);
			int[] xy = pos(left, top, i);
			Button b = Button.builder(Component.literal("Acheter"), btn -> ClientPlayNetworking.send(new ShopPayload(o.id())))
					.bounds(xy[0] + COL_W - 48, xy[1] + 1, 46, 18).build();
			b.active = near && purse >= o.price().applyAsInt(p);
			add.accept(b);
			buy.add(b);
		}
		Button sell = Button.builder(Component.literal("Vendre l'objet en main"), btn -> ClientPlayNetworking.send(new ShopPayload("vendre")))
				.bounds(left + 250, top + 224, 140, 18).build();
		sell.active = near && Economy.value(p.getMainHandItem()) > 0;
		add.accept(sell);
	}

	/** Met à jour les boutons (bourse et proximité changent pendant que le menu est ouvert). */
	void refresh(Player p) {
		List<Shop.Offer> offers = Shop.offers();
		boolean near = Shop.nearMerchant(p);
		int purse = Economy.purse(p);
		for (int i = 0; i < buy.size(); i++) buy.get(i).active = near && purse >= offers.get(i).price().applyAsInt(p);
	}

	void drawBackground(RpgMenuScreen s, GuiGraphicsExtractor g, Font font, int left, int top, int w, int h, Player p, int mx, int my) {
		boolean near = Shop.nearMerchant(p);
		s.panelPublic(g, left + 8, top + 28, left + w - 8, top + h - 8, "Marchand");
		List<Shop.Offer> offers = Shop.offers();
		for (int i = 0; i < offers.size() && i < 16; i++) {
			Shop.Offer o = offers.get(i);
			int[] xy = pos(left, top, i);
			int x = xy[0], y = xy[1];
			g.fill(x, y, x + COL_W, y + ROW - 1, i % 2 == 0 ? 0x33000000 : 0x18000000);
			ItemStack icon = o.icon().apply(p);
			g.item(icon, x + 2, y + 2);
			String name = o.name();
			while (font.width(name) > 84 && name.length() > 3) name = name.substring(0, name.length() - 2);
			if (!name.equals(o.name())) name += "…";
			g.text(font, name, x + 21, y + 2, 0xFFEDE6D6, false);
			int price = o.price().applyAsInt(p);
			g.text(font, Economy.format(price), x + 21, y + 11, Economy.purse(p) >= price ? 0xFFF0C040 : 0xFFE6735C, false);
			if (mx >= x && mx < x + COL_W - 50 && my >= y && my < y + ROW) {
				List<Component> tip = new ArrayList<>();
				tip.add(Component.literal(o.name()).withStyle(ChatFormatting.GOLD));
				if (!o.desc().isEmpty()) tip.add(Component.literal(o.desc()).withStyle(ChatFormatting.GRAY));
				tip.add(Component.literal("Prix : " + Economy.format(price)).withStyle(ChatFormatting.YELLOW));
				g.setComponentTooltipForNextFrame(font, tip, mx, my);
			}
		}
		g.text(font, near ? "Marchand à proximité ✔" : "Approche-toi d'un villageois ou d'un marchand ambulant",
				left + 14, top + 229, near ? 0xFF7DCEA0 : 0xFFE6735C, false);
		int v = Economy.value(p.getMainHandItem());
		if (v > 0) g.text(font, "Prix de rachat : " + Economy.format(v), left + 250, top + 212, 0xFFF0C040, false);
	}
}
