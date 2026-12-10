package com.carlostm2.rpgmod.item;

import com.carlostm2.rpgmod.RpgMod;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.Registry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Rangement : sacs à dos (27 ou 54 places), coffre de banque personnel (54 places) et argent en banque, coffre de guilde.
 * La banque et le coffre de guilde s'ouvrent près d'un banquier (clic droit, ou /rpg banque à 10 blocs).
 */
public final class Storage {
	public static final String BANKER_TAG = "rpgmod_banquier";
	public static final int BANK_SLOTS = 54, BANKER_RANGE = 10;
	public static Item SAC_DE_VOYAGEUR, SAC_D_AVENTURIER;

	/** Coffre de banque du joueur. */
	public static final AttachmentType<List<ItemStack>> BANK = AttachmentRegistry.create(RpgMod.id("banque"),
			b -> b.persistent(ItemStack.OPTIONAL_CODEC.listOf()).initializer(ArrayList::new).copyOnDeath());
	/** Argent en banque (cuivre). */
	public static final AttachmentType<Integer> BANK_COINS = AttachmentRegistry.create(RpgMod.id("banque_pieces"),
			b -> b.persistent(Codec.INT).initializer(() -> 0).copyOnDeath());
	/** Coffres de guilde (monde) : nom de guilde en minuscules -> objets. */
	public static final AttachmentType<Map<String, List<ItemStack>>> GUILD_CHESTS = AttachmentRegistry.create(RpgMod.id("coffres_de_guilde"),
			b -> b.persistent(Codec.unboundedMap(Codec.STRING, ItemStack.OPTIONAL_CODEC.listOf())).initializer(HashMap::new));
	/** Un seul membre à la fois dans le coffre de guilde (pas de duplication). */
	private static final Map<String, UUID> GUILD_OPEN = new HashMap<>();

	private Storage() {
	}

	private static Item reg(String id, java.util.function.Function<Item.Properties, Item> f, Item.Properties p) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, RpgMod.id(id));
		return Registry.register(BuiltInRegistries.ITEM, key, f.apply(p.setId(key)));
	}

	public static void init() {
		SAC_DE_VOYAGEUR = reg("sac_de_voyageur", p -> new Backpack(p, 3), new Item.Properties().stacksTo(1));
		SAC_D_AVENTURIER = reg("sac_d_aventurier", p -> new Backpack(p, 6), new Item.Properties().stacksTo(1));
		UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			if (world.isClientSide() || hand != InteractionHand.MAIN_HAND || !entity.entityTags().contains(BANKER_TAG)
					|| !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
			if (sp.isShiftKeyDown()) openGuildChest(sp);
			else openBank(sp);
			return InteractionResult.SUCCESS;
		});
	}

	// ------------------------------------------------------------------ conteneur qui sauvegarde à la fermeture

	/** Coffre virtuel : à la fermeture, son contenu est rendu à {@code onClose}. */
	static final class Box extends SimpleContainer {
		private final Consumer<List<ItemStack>> onClose;

		Box(int size, List<ItemStack> content, Consumer<List<ItemStack>> onClose) {
			super(size);
			this.onClose = onClose;
			for (int i = 0; i < Math.min(size, content.size()); i++) setItem(i, content.get(i).copy());
		}

		@Override
		public void stopOpen(net.minecraft.world.entity.ContainerUser user) {
			super.stopOpen(user);
			List<ItemStack> out = new ArrayList<>();
			for (int i = 0; i < getContainerSize(); i++) out.add(getItem(i).copy());
			onClose.accept(out);
		}
	}

	private static void open(ServerPlayer p, Box box, int rows, Component title) {
		p.openMenu(new SimpleMenuProvider((id, inv, pl) -> rows == 6 ? ChestMenu.sixRows(id, inv, box) : ChestMenu.threeRows(id, inv, box), title));
		p.level().playSound(null, p.blockPosition(), SoundEvents.BARREL_OPEN, SoundSource.PLAYERS, 0.8f, 1.1f);
	}

	public static boolean nearBanker(ServerPlayer p) {
		return !p.level().getEntitiesOfClass(Entity.class, p.getBoundingBox().inflate(BANKER_RANGE), e -> e.entityTags().contains(BANKER_TAG)).isEmpty();
	}

	// ------------------------------------------------------------------ banque

	public static int coins(Player p) {
		return ((AttachmentTarget) p).getAttachedOrElse(BANK_COINS, 0);
	}

	public static void openBank(ServerPlayer p) {
		List<ItemStack> content = ((AttachmentTarget) p).getAttachedOrCreate(BANK);
		Box box = new Box(BANK_SLOTS, content, items -> ((AttachmentTarget) p).setAttached(BANK, items));
		open(p, box, 6, Component.literal("Coffre de banque — " + Economy.format(coins(p)) + " en dépôt"));
	}

	public static String deposit(ServerPlayer p, int amount) {
		if (amount <= 0 || Economy.purse(p) < amount) return "Montant invalide (bourse : " + Economy.format(Economy.purse(p)) + ").";
		Economy.setPurse(p, Economy.purse(p) - amount);
		((AttachmentTarget) p).setAttached(BANK_COINS, coins(p) + amount);
		p.sendSystemMessage(Component.literal("✦ Banque : +" + Economy.format(amount) + " (solde " + Economy.format(coins(p)) + ").").withStyle(ChatFormatting.GOLD));
		return null;
	}

	public static String withdraw(ServerPlayer p, int amount) {
		if (amount <= 0 || coins(p) < amount) return "Montant invalide (solde : " + Economy.format(coins(p)) + ").";
		((AttachmentTarget) p).setAttached(BANK_COINS, coins(p) - amount);
		Economy.give(p, amount);
		return null;
	}

	// ------------------------------------------------------------------ coffre de guilde

	public static String openGuildChest(ServerPlayer p) {
		var g = com.carlostm2.rpgmod.social.Guilds.of(p);
		if (g == null) {
			p.sendOverlayMessage(Component.literal("Tu n'as pas de guilde.").withStyle(ChatFormatting.RED));
			return "Tu n'as pas de guilde.";
		}
		String key = g.name().toLowerCase();
		UUID who = GUILD_OPEN.get(key);
		if (who != null && !who.equals(p.getUUID()) && p.level().getServer().getPlayerList().getPlayer(who) != null) {
			p.sendOverlayMessage(Component.literal("Un autre membre utilise déjà le coffre de guilde.").withStyle(ChatFormatting.RED));
			return "Coffre occupé.";
		}
		AttachmentTarget w = (AttachmentTarget) p.level().getServer().overworld();
		List<ItemStack> content = w.getAttachedOrCreate(GUILD_CHESTS).getOrDefault(key, List.of());
		GUILD_OPEN.put(key, p.getUUID());
		Box box = new Box(BANK_SLOTS, content, items -> {
			Map<String, List<ItemStack>> m = new HashMap<>(w.getAttachedOrCreate(GUILD_CHESTS));
			m.put(key, items);
			w.setAttached(GUILD_CHESTS, m);
			GUILD_OPEN.remove(key);
		});
		open(p, box, 6, Component.literal("Coffre de guilde — " + g.name()));
		return null;
	}

	// ------------------------------------------------------------------ sacs à dos

	/**
	 * Sac à dos : clic droit pour l'ouvrir. Son contenu vit dans le sac (composant « conteneur »). Pendant qu'il est
	 * ouvert, le sac est vidé et retrouvé à la fermeture par son identifiant : le jeter ou le ranger ailleurs ne duplique
	 * rien. On ne peut pas mettre un sac dans un sac (il ressort dans l'inventaire).
	 */
	public static class Backpack extends Item {
		final int rows;

		public Backpack(Properties p, int rows) {
			super(p);
			this.rows = rows;
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			if (!(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel)) return InteractionResult.SUCCESS;
			ItemStack bag = player.getItemInHand(hand);
			String id = idOf(bag);
			NonNullList<ItemStack> items = NonNullList.withSize(rows * 9, ItemStack.EMPTY);
			bag.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(items);
			bag.set(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
			Box box = new Box(rows * 9, items, content -> close(sp, id, content));
			open(sp, box, rows, bag.getHoverName());
			return InteractionResult.SUCCESS;
		}
	}

	public static String idOfForTest(ItemStack bag) {
		return idOf(bag);
	}

	public static void closeForTest(ServerPlayer p, String id, List<ItemStack> content) {
		close(p, id, content);
	}

	static String idOf(ItemStack bag) {
		CompoundTag t = bag.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
		String id = t.getStringOr("sac_id", "");
		if (id.isEmpty()) {
			id = UUID.randomUUID().toString();
			t.putString("sac_id", id);
			bag.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
		}
		return id;
	}

	static void close(ServerPlayer p, String id, List<ItemStack> content) {
		List<ItemStack> keep = new ArrayList<>();
		List<ItemStack> eject = new ArrayList<>();
		for (ItemStack st : content) {
			if (st.getItem() instanceof Backpack) eject.add(st);
			else keep.add(st);
		}
		ItemStack bag = null;
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			ItemStack st = p.getInventory().getItem(i);
			if (st.getItem() instanceof Backpack && id.equals(st.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getStringOr("sac_id", ""))) bag = st;
		}
		if (bag != null) bag.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(keep));
		else eject.addAll(keep); // le sac n'est plus sur le joueur : on rend le contenu à ses pieds
		for (ItemStack st : eject) {
			if (st.isEmpty()) continue;
			if (!p.getInventory().add(st) && !st.isEmpty()) p.spawnAtLocation((ServerLevel) p.level(), st);
		}
	}
}
