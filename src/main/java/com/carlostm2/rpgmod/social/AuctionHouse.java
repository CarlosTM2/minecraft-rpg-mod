package com.carlostm2.rpgmod.social;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.item.Economy;
import com.carlostm2.rpgmod.net.AuctionListPayload;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Hôtel des ventes entre joueurs : on met en vente l'objet tenu (/rpg hdv vendre &lt;prix&gt;), les autres l'achètent depuis
 * l'onglet Ventes du menu. Le vendeur touche le prix moins 5 % de taxe, même hors ligne (versé à sa connexion).
 * 10 annonces au plus par joueur ; une annonce reste 7 jours, puis l'objet revient au vendeur.
 */
public final class AuctionHouse {
	public static final int MAX_PER_PLAYER = 10, TAX_PERCENT = 5;
	public static final long DURATION_MS = 7L * 24 * 3600 * 1000;

	public record Listing(String id, UUID seller, String sellerName, ItemStack item, int price, long time) {
		public static final Codec<Listing> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("id").forGetter(Listing::id),
				UUIDUtil.CODEC.fieldOf("vendeur").forGetter(Listing::seller),
				Codec.STRING.fieldOf("nom").forGetter(Listing::sellerName),
				ItemStack.OPTIONAL_CODEC.fieldOf("objet").forGetter(Listing::item),
				Codec.INT.fieldOf("prix").forGetter(Listing::price),
				Codec.LONG.fieldOf("date").forGetter(Listing::time)
		).apply(i, Listing::new));
	}

	public static final AttachmentType<List<Listing>> LISTINGS = AttachmentRegistry.create(RpgMod.id("hdv"),
			b -> b.persistent(Listing.CODEC.listOf()).initializer(ArrayList::new));
	/** Gains en attente (vendeurs hors ligne, objets expirés) : uuid -> pièces. */
	public static final AttachmentType<Map<String, Integer>> PENDING = AttachmentRegistry.create(RpgMod.id("hdv_gains"),
			b -> b.persistent(Codec.unboundedMap(Codec.STRING, Codec.INT)).initializer(HashMap::new));
	/** Objets expirés à rendre : uuid -> objets. */
	public static final AttachmentType<Map<String, List<ItemStack>>> RETURNS = AttachmentRegistry.create(RpgMod.id("hdv_retours"),
			b -> b.persistent(Codec.unboundedMap(Codec.STRING, ItemStack.OPTIONAL_CODEC.listOf())).initializer(HashMap::new));

	private AuctionHouse() {
	}

	public static void init() {
		ServerPlayConnectionEvents.JOIN.register((h, s, srv) -> srv.execute(() -> settle(h.getPlayer())));
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(srv -> {
			if (srv.getTickCount() % 1200 == 0) expire(srv);
		});
	}

	private static AttachmentTarget at(MinecraftServer s) {
		return (AttachmentTarget) s.overworld();
	}

	public static List<Listing> listings(MinecraftServer s) {
		return new ArrayList<>(at(s).getAttachedOrCreate(LISTINGS));
	}

	private static void save(MinecraftServer s, List<Listing> l) {
		at(s).setAttached(LISTINGS, new ArrayList<>(l));
	}

	/** Met en vente l'objet tenu. Renvoie un message d'erreur, ou null. */
	public static String sell(ServerPlayer p, int price) {
		if (price < 1) return "Le prix doit être positif.";
		ItemStack held = p.getMainHandItem();
		if (held.isEmpty()) return "Tiens en main l'objet à vendre.";
		List<Listing> all = listings(p.level().getServer());
		long mine = all.stream().filter(x -> x.seller().equals(p.getUUID())).count();
		if (mine >= MAX_PER_PLAYER) return "Tu as déjà " + MAX_PER_PLAYER + " annonces.";
		ItemStack item = held.copy();
		held.setCount(0);
		String id = Long.toString(System.nanoTime(), 36) + Integer.toString(p.getRandom().nextInt(1296), 36);
		all.add(new Listing(id, p.getUUID(), p.getName().getString(), item, price, System.currentTimeMillis()));
		save(p.level().getServer(), all);
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✦ Mis en vente : " + item.getCount() + " × " + item.getHoverName().getString() + " pour " + Economy.format(price)
				+ " (taxe " + TAX_PERCENT + " % à la vente).").withStyle(ChatFormatting.GOLD));
		return null;
	}

	public static String buy(ServerPlayer p, String id) {
		MinecraftServer srv = p.level().getServer();
		List<Listing> all = listings(srv);
		Listing l = all.stream().filter(x -> x.id().equals(id)).findFirst().orElse(null);
		if (l == null) return "Cette annonce n'existe plus.";
		if (l.seller().equals(p.getUUID())) return "C'est ta propre annonce (retire-la plutôt).";
		if (Economy.purse(p) < l.price()) return "Pas assez de pièces (" + Economy.format(l.price()) + ").";
		Economy.setPurse(p, Economy.purse(p) - l.price());
		all.remove(l);
		save(srv, all);
		ItemStack it = l.item().copy();
		if (!p.getInventory().add(it) && !it.isEmpty()) p.spawnAtLocation(p.level(), it);
		int gain = (int) (l.price() - (long) l.price() * TAX_PERCENT / 100);
		ServerPlayer seller = srv.getPlayerList().getPlayer(l.seller());
		if (seller != null) {
			Economy.give(seller, gain);
			com.carlostm2.rpgmod.net.Ui.say(seller, Component.literal("✦ Hôtel des ventes : " + l.item().getHoverName().getString() + " vendu à " + p.getName().getString()
					+ " (+" + Economy.format(gain) + ").").withStyle(ChatFormatting.GOLD));
		} else {
			Map<String, Integer> pend = new HashMap<>(at(srv).getAttachedOrCreate(PENDING));
			pend.merge(l.seller().toString(), gain, Integer::sum);
			at(srv).setAttached(PENDING, pend);
		}
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✦ Acheté : " + l.item().getHoverName().getString() + " pour " + Economy.format(l.price()) + ".").withStyle(ChatFormatting.GREEN));
		com.carlostm2.rpgmod.title.Titles.count(p, "achats_hdv", 1);
		return null;
	}

	public static String cancel(ServerPlayer p, String id) {
		MinecraftServer srv = p.level().getServer();
		List<Listing> all = listings(srv);
		Listing l = all.stream().filter(x -> x.id().equals(id) && x.seller().equals(p.getUUID())).findFirst().orElse(null);
		if (l == null) return "Annonce introuvable.";
		all.remove(l);
		save(srv, all);
		ItemStack it = l.item().copy();
		if (!p.getInventory().add(it) && !it.isEmpty()) p.spawnAtLocation(p.level(), it);
		return null;
	}

	/** Verse les gains et rend les objets expirés à la connexion. */
	public static void settle(ServerPlayer p) {
		MinecraftServer srv = p.level().getServer();
		Map<String, Integer> pend = new HashMap<>(at(srv).getAttachedOrCreate(PENDING));
		Integer g = pend.remove(p.getUUID().toString());
		if (g != null && g > 0) {
			Economy.give(p, g);
			at(srv).setAttached(PENDING, pend);
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✦ Hôtel des ventes : tes ventes t'ont rapporté " + Economy.format(g) + " pendant ton absence.").withStyle(ChatFormatting.GOLD));
		}
		Map<String, List<ItemStack>> ret = new HashMap<>(at(srv).getAttachedOrCreate(RETURNS));
		List<ItemStack> back = ret.remove(p.getUUID().toString());
		if (back != null && !back.isEmpty()) {
			for (ItemStack st : back) {
				ItemStack c = st.copy();
				if (!p.getInventory().add(c) && !c.isEmpty()) p.spawnAtLocation(p.level(), c);
			}
			at(srv).setAttached(RETURNS, ret);
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Hôtel des ventes : " + back.size() + " annonce(s) expirée(s), objets rendus.").withStyle(ChatFormatting.GRAY));
		}
	}

	private static void expire(MinecraftServer srv) {
		List<Listing> all = listings(srv);
		long now = System.currentTimeMillis();
		List<Listing> old = all.stream().filter(x -> now - x.time() > DURATION_MS).toList();
		if (old.isEmpty()) return;
		all.removeAll(old);
		save(srv, all);
		Map<String, List<ItemStack>> ret = new HashMap<>(at(srv).getAttachedOrCreate(RETURNS));
		for (Listing l : old) ret.computeIfAbsent(l.seller().toString(), k -> new ArrayList<>()).add(l.item());
		at(srv).setAttached(RETURNS, ret);
		for (Listing l : old) {
			ServerPlayer s = srv.getPlayerList().getPlayer(l.seller());
			if (s != null) settle(s);
		}
	}

	/** Envoie la liste au client (onglet Ventes). */
	public static void send(ServerPlayer p) {
		List<AuctionListPayload.Entry> out = new ArrayList<>();
		// Ses propres annonces d'abord (jamais coupées, pour pouvoir les retirer), puis celles des autres jusqu'à 120.
		int others = 0;
		for (Listing l : listings(p.level().getServer()))
			if (l.seller().equals(p.getUUID())) out.add(new AuctionListPayload.Entry(l.id(), l.item(), l.price(), l.sellerName(), true));
		for (Listing l : listings(p.level().getServer())) {
			if (l.seller().equals(p.getUUID())) continue;
			if (others++ >= 120) break;
			out.add(new AuctionListPayload.Entry(l.id(), l.item(), l.price(), l.sellerName(), false));
		}
		ServerPlayNetworking.send(p, new AuctionListPayload(out));
	}
}
