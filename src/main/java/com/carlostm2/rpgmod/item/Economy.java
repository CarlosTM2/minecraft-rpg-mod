package com.carlostm2.rpgmod.item;

import com.carlostm2.rpgmod.RpgMod;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Monnaie : une bourse en cuivre (100 cuivre = 1 argent, 100 argent = 1 or). Les monstres lâchent des
 * pièces qui vont directement dans la bourse quand on les ramasse ; l'équipement se revend (/rpg vendre).
 */
public final class Economy {
	public static final AttachmentType<Integer> PURSE = AttachmentRegistry.create(RpgMod.id("bourse"), b -> b
			.persistent(com.mojang.serialization.Codec.INT)
			.initializer(() -> 0)
			.copyOnDeath()
			.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));

	public static Item CUIVRE, ARGENT, OR, PIERRE_ELEMENT, SCEAU_RENAISSANCE;

	private Economy() {
	}

	public static void init() {
		CUIVRE = coin("piece_cuivre");
		ARGENT = coin("piece_argent");
		OR = coin("piece_or");
		PIERRE_ELEMENT = special("pierre_de_reharmonisation", ResetItem.Kind.ELEMENT, ItemRarity.EPIQUE);
		SCEAU_RENAISSANCE = special("sceau_de_renaissance", ResetItem.Kind.CLASSE, ItemRarity.LEGENDAIRE);
	}

	private static Item special(String id, ResetItem.Kind kind, ItemRarity rarity) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, RpgMod.id(id));
		return Registry.register(BuiltInRegistries.ITEM, key, new ResetItem(new Item.Properties().setId(key).stacksTo(16)
				.component(net.minecraft.core.component.DataComponents.TOOLTIP_STYLE, rarity.tooltipStyle()), kind));
	}

	private static Item coin(String id) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, RpgMod.id(id));
		return Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key).stacksTo(99)));
	}

	public static int purse(Player p) {
		return ((AttachmentTarget) p).getAttachedOrElse(PURSE, 0);
	}

	public static void setPurse(Player p, int copper) {
		((AttachmentTarget) p).setAttached(PURSE, Math.max(0, copper));
	}

	/** "3 or 12 argent 5 cuivre". */
	public static String format(int copper) {
		int or = copper / 10000, ag = copper / 100 % 100, cu = copper % 100;
		StringBuilder s = new StringBuilder();
		if (or > 0) s.append(or).append(" or ");
		if (ag > 0) s.append(ag).append(" argent ");
		if (cu > 0 || s.isEmpty()) s.append(cu).append(" cuivre");
		return s.toString().trim();
	}

	/** Prix de revente d'un objet RPG, en cuivre (0 si ce n'est pas un objet RPG). */
	public static int value(ItemStack stack) {
		RpgItemData d = stack.get(RpgItems.DATA);
		if (d == null) return 0;
		ItemRarity r = d.rarityEnum();
		return Math.max(1, Math.round((10 + d.level() * d.level() / 4f) * (1 + r.ordinal() * 1.5f)));
	}

	/** Pièces lâchées par un monstre (40 % de chances). */
	public static void dropOnKill(ServerPlayer killer, LivingEntity victim, int mobLevel) {
		if (killer.getRandom().nextFloat() >= 0.40f) return;
		int copper = Math.round((2 + mobLevel * mobLevel / 8f) * (0.6f + killer.getRandom().nextFloat() * 0.8f));
		for (ItemStack st : coins(copper)) {
			ItemEntity e = new ItemEntity(victim.level(), victim.getX(), victim.getY() + 0.5, victim.getZ(), st);
			e.setDefaultPickUpDelay();
			victim.level().addFreshEntity(e);
		}
	}

	public static java.util.List<ItemStack> coins(int copper) {
		java.util.List<ItemStack> out = new java.util.ArrayList<>();
		int or = copper / 10000, ag = copper / 100 % 100, cu = copper % 100;
		if (or > 0) out.add(new ItemStack(OR, Math.min(99, or)));
		if (ag > 0) out.add(new ItemStack(ARGENT, ag));
		if (cu > 0) out.add(new ItemStack(CUIVRE, cu));
		return out;
	}

	public static void give(ServerPlayer p, int copper) {
		setPurse(p, (int) Math.max(0, Math.min(Integer.MAX_VALUE, (long) purse(p) + copper)));
		p.sendOverlayMessage(Component.literal("+" + format(copper)).withStyle(ChatFormatting.GOLD));
	}

	/** Les pièces ramassées partent dans la bourse (vérifié 4 fois par seconde). */
	private static final java.util.Map<java.util.UUID, Integer> SEEN = new java.util.HashMap<>();

	public static void tick(MinecraftServer server) {
		if (server.getTickCount() % 5 != 0) return;
		// On ne parcourt que les inventaires qui ont changé (plus une vérification complète toutes les 10 s).
		boolean full = server.getTickCount() % 200 == 0;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			Inventory inv = p.getInventory();
			int changed = inv.getTimesChanged();
			Integer seen = SEEN.put(p.getUUID(), changed);
			if (!full && seen != null && seen == changed) continue;
			int gained = 0;
			for (int i = 0; i < inv.getContainerSize(); i++) {
				ItemStack st = inv.getItem(i);
				int unit = st.is(CUIVRE) ? 1 : st.is(ARGENT) ? 100 : st.is(OR) ? 10000 : 0;
				if (unit == 0) continue;
				gained += unit * st.getCount();
				inv.setItem(i, ItemStack.EMPTY);
			}
			if (gained > 0) give(p, gained);
		}
	}
}
