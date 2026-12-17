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
	public static Item SAC_DE_TOILE, SAC_DE_VOYAGEUR, SAC_D_AVENTURIER;
	public static Item MODULE_AGRANDISSEMENT, MODULE_COLLECTE, MODULE_LIEN_D_AME, MODULE_TRI;

	/** Coffre de banque du joueur. */
	public static final AttachmentType<List<ItemStack>> BANK = AttachmentRegistry.create(RpgMod.id("banque"),
			b -> b.persistent(ItemStack.OPTIONAL_CODEC.listOf()).initializer(ArrayList::new).copyOnDeath());
	/** Argent en banque (cuivre). */
	public static final AttachmentType<Integer> BANK_COINS = AttachmentRegistry.create(RpgMod.id("banque_pieces"),
			b -> b.persistent(Codec.INT).initializer(() -> 0).copyOnDeath()
					.syncWith(net.minecraft.network.codec.ByteBufCodecs.VAR_INT, net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate.targetOnly()));
	/** Sacs liés à l'âme, mis de côté à la mort et rendus à la réapparition. */
	public static final AttachmentType<List<ItemStack>> SOULBOUND = AttachmentRegistry.create(RpgMod.id("sacs_lies"),
			b -> b.persistent(ItemStack.OPTIONAL_CODEC.listOf()).initializer(ArrayList::new).copyOnDeath());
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
		SAC_DE_TOILE = reg("sac_de_toile", p -> new Backpack(p, 2, 1), new Item.Properties().stacksTo(1));
		SAC_DE_VOYAGEUR = reg("sac_de_voyageur", p -> new Backpack(p, 3, 2), new Item.Properties().stacksTo(1));
		SAC_D_AVENTURIER = reg("sac_d_aventurier", p -> new Backpack(p, 5, 3), new Item.Properties().stacksTo(1));
		MODULE_AGRANDISSEMENT = reg("module_agrandissement", Item::new, new Item.Properties().stacksTo(16));
		MODULE_COLLECTE = reg("module_collecte", Item::new, new Item.Properties().stacksTo(16));
		MODULE_LIEN_D_AME = reg("module_lien_d_ame", Item::new, new Item.Properties().stacksTo(16));
		MODULE_TRI = reg("module_tri", Item::new, new Item.Properties().stacksTo(16));
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(srv -> {
			if (srv.getTickCount() % 200 == 0) {
				ServerLevel ow = srv.overworld();
				for (com.carlostm2.rpgmod.kingdom.Kingdom k : com.carlostm2.rpgmod.kingdom.Kingdom.values()) {
					var c = com.carlostm2.rpgmod.kingdom.Kingdoms.capital(ow, k);
					if (c != null && ow.getNearestPlayer(c.getX(), c.getY(), c.getZ(), 64, false) != null)
						com.carlostm2.rpgmod.kingdom.Capital.ensureBanker(ow, k, c);
				}
			}
			if (srv.getTickCount() % 40 != 0) return;
			for (ServerPlayer p : srv.getPlayerList().getPlayers()) {
				if (!p.isAlive()) continue;
				returnSoulbound(p);
				collect(p);
			}
		});
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			if (entity instanceof ServerPlayer p) keepSoulbound(p);
			return true;
		});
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
		// Un menu de exactement autant de rangées que le contenant (2 à 6).
		var type = switch (rows) {
			case 1 -> net.minecraft.world.inventory.MenuType.GENERIC_9x1;
			case 2 -> net.minecraft.world.inventory.MenuType.GENERIC_9x2;
			case 3 -> net.minecraft.world.inventory.MenuType.GENERIC_9x3;
			case 4 -> net.minecraft.world.inventory.MenuType.GENERIC_9x4;
			case 5 -> net.minecraft.world.inventory.MenuType.GENERIC_9x5;
			default -> net.minecraft.world.inventory.MenuType.GENERIC_9x6;
		};
		var opened = p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new ChestMenu(type, id, inv, box, rows), title));
		if (opened.isEmpty()) {
			box.stopOpen(p); // l'ouverture a échoué : on rend le contenu tout de suite
			return;
		}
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
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✦ Banque : +" + Economy.format(amount) + " (solde " + Economy.format(coins(p)) + ").").withStyle(ChatFormatting.GOLD));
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

	/** Les modules d'amélioration de sac. */
	public enum Module {
		AGRANDISSEMENT("agrandissement", "Agrandissement", "+1 rangée (9 places), jusqu'à 6 rangées."),
		COLLECTE("collecte", "Collecte", "Range seul dans le sac les objets de ton inventaire déjà présents dans le sac (hors barre rapide)."),
		LIEN_D_AME("lien_d_ame", "Lien d'âme", "Le sac reste avec toi quand tu meurs."),
		TRI("tri", "Tri", "Trie le contenu du sac à chaque fermeture.");

		public final String id, name, desc;

		Module(String id, String name, String desc) {
			this.id = id;
			this.name = name;
			this.desc = desc;
		}

		public Item item() {
			return switch (this) {
				case AGRANDISSEMENT -> MODULE_AGRANDISSEMENT;
				case COLLECTE -> MODULE_COLLECTE;
				case LIEN_D_AME -> MODULE_LIEN_D_AME;
				case TRI -> MODULE_TRI;
			};
		}

		public static Module of(Item it) {
			for (Module m : values()) if (m.item() == it) return m;
			return null;
		}

		public static Module byId(String id) {
			for (Module m : values()) if (m.id.equals(id)) return m;
			return null;
		}
	}

	private static CompoundTag tag(ItemStack bag) {
		return bag.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
	}

	public static List<Module> modules(ItemStack bag) {
		List<Module> out = new ArrayList<>();
		for (String m : tag(bag).getStringOr("modules", "").split(",")) {
			Module mod = Module.byId(m);
			if (mod != null) out.add(mod);
		}
		return out;
	}

	/** Module installé et activé (option). */
	public static boolean active(ItemStack bag, Module m) {
		if (!modules(bag).contains(m)) return false;
		return !List.of(tag(bag).getStringOr("off", "").split(",")).contains(m.id);
	}

	public static int rows(ItemStack bag) {
		if (!(bag.getItem() instanceof Backpack b)) return 0;
		int extra = (int) modules(bag).stream().filter(m -> m == Module.AGRANDISSEMENT).count();
		return Math.min(6, b.rows + extra);
	}

	/** Installe un module (accroupi + clic droit, module en main gauche). Message d'erreur ou null. */
	public static String install(ItemStack bag, Module m) {
		if (!(bag.getItem() instanceof Backpack b)) return "Ce n'est pas un sac.";
		List<Module> mods = modules(bag);
		if (mods.size() >= b.slots) return "Ce sac n'a plus d'emplacement de module (" + b.slots + " au plus).";
		if (m != Module.AGRANDISSEMENT && mods.contains(m)) return "Ce module est déjà installé.";
		if (m == Module.AGRANDISSEMENT && rows(bag) >= 6) return "Ce sac a déjà 6 rangées.";
		CompoundTag t = tag(bag);
		String cur = t.getStringOr("modules", "");
		t.putString("modules", cur.isEmpty() ? m.id : cur + "," + m.id);
		bag.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
		return null;
	}

	/** Active ou désactive un module installé (/rpg sac option). */
	public static String toggle(ItemStack bag, Module m) {
		if (!modules(bag).contains(m)) return "Ce module n'est pas installé.";
		if (m == Module.AGRANDISSEMENT) return "L'agrandissement est permanent.";
		CompoundTag t = tag(bag);
		List<String> off = new ArrayList<>(List.of(t.getStringOr("off", "").split(",")));
		off.removeIf(String::isEmpty);
		if (off.contains(m.id)) off.remove(m.id);
		else off.add(m.id);
		t.putString("off", String.join(",", off));
		bag.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
		return null;
	}

	/** Panneau d'options dans le chat (liens cliquables). */
	public static void showOptions(ServerPlayer p, ItemStack bag) {
		Backpack b = (Backpack) bag.getItem();
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✦ " + bag.getHoverName().getString() + " — " + rows(bag) * 9 + " places, modules "
				+ modules(bag).size() + "/" + b.slots).withStyle(ChatFormatting.GOLD));
		if (modules(bag).isEmpty())
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("  Aucun module. Accroupi + clic droit avec un module en main gauche pour l'installer.").withStyle(ChatFormatting.GRAY));
		for (Module m : Module.values()) {
			if (!modules(bag).contains(m)) continue;
			boolean on = active(bag, m);
			var line = Component.literal("  • " + m.name + " : " + m.desc + " ").withStyle(ChatFormatting.GRAY);
			if (m != Module.AGRANDISSEMENT) {
				line.append(Component.literal(on ? "[Désactiver]" : "[Activer]").withStyle(st -> st.withColor(on ? ChatFormatting.RED : ChatFormatting.GREEN)
						.withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand("/rpg sac option " + m.id))));
			}
			com.carlostm2.rpgmod.net.Ui.say(p, line);
		}
	}

	/**
	 * Sac à dos : clic droit pour l'ouvrir. Accroupi : options, ou installation du module tenu en main gauche.
	 * Son contenu vit dans le sac (composant « conteneur »). Pendant qu'il est ouvert, le sac est vidé et retrouvé à
	 * la fermeture par son identifiant : le jeter ou le ranger ailleurs ne duplique rien. On ne peut pas mettre un sac
	 * dans un sac (il ressort dans l'inventaire).
	 */
	public static class Backpack extends Item {
		final int rows, slots;

		public Backpack(Properties p, int rows, int slots) {
			super(p);
			this.rows = rows;
			this.slots = slots;
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			if (!(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel) || hand != InteractionHand.MAIN_HAND) return InteractionResult.SUCCESS;
			ItemStack bag = player.getItemInHand(hand);
			if (player.isShiftKeyDown()) {
				Module m = Module.of(player.getOffhandItem().getItem());
				if (m != null) {
					String err = install(bag, m);
					if (err != null) sp.sendOverlayMessage(Component.literal(err).withStyle(ChatFormatting.RED));
					else {
						player.getOffhandItem().shrink(1);
						com.carlostm2.rpgmod.net.Ui.say(sp, Component.literal("✦ Module « " + m.name + " » installé.").withStyle(ChatFormatting.GOLD));
						level.playSound(null, player.blockPosition(), SoundEvents.SMITHING_TABLE_USE, SoundSource.PLAYERS, 0.8f, 1.3f);
					}
				} else showOptions(sp, bag);
				return InteractionResult.SUCCESS;
			}
			int r = rows(bag);
			String id = idOf(bag);
			NonNullList<ItemStack> items = NonNullList.withSize(r * 9, ItemStack.EMPTY);
			bag.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(items);
			bag.set(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
			boolean sort = active(bag, Module.TRI);
			OPEN.add(id);
			Box box = new Box(r * 9, items, content -> {
				OPEN.remove(id);
				close(sp, id, sort ? sorted(content) : content);
			});
			open(sp, box, r, bag.getHoverName());
			return InteractionResult.SUCCESS;
		}
	}

	/** Sacs ouverts en ce moment (la collecte ne les touche pas). */
	private static final java.util.Set<String> OPEN = new java.util.HashSet<>();

	static List<ItemStack> sorted(List<ItemStack> in) {
		List<ItemStack> merged = new ArrayList<>();
		for (ItemStack st : in) {
			if (st.isEmpty()) continue;
			ItemStack rest = st.copy();
			for (ItemStack m : merged) {
				if (rest.isEmpty()) break;
				if (ItemStack.isSameItemSameComponents(m, rest) && m.getCount() < m.getMaxStackSize()) {
					int t = Math.min(rest.getCount(), m.getMaxStackSize() - m.getCount());
					m.grow(t);
					rest.shrink(t);
				}
			}
			if (!rest.isEmpty()) merged.add(rest);
		}
		merged.sort(java.util.Comparator.comparing((ItemStack st) -> BuiltInRegistries.ITEM.getKey(st.getItem()).toString()).thenComparing(st -> -st.getCount()));
		List<ItemStack> out = new ArrayList<>(merged);
		while (out.size() < in.size()) out.add(ItemStack.EMPTY);
		return out;
	}

	/** Collecte : déplace de l'inventaire principal (hors barre rapide) vers le sac les objets qu'il contient déjà. */
	public static int collect(ServerPlayer p) {
		int moved = 0;
		var inv = p.getInventory();
		for (int b = 0; b < 36; b++) {
			ItemStack bag = inv.getItem(b);
			if (!(bag.getItem() instanceof Backpack) || !active(bag, Module.COLLECTE)) continue;
			if (OPEN.contains(tag(bag).getStringOr("sac_id", "?"))) continue;
			NonNullList<ItemStack> items = NonNullList.withSize(rows(bag) * 9, ItemStack.EMPTY);
			bag.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(items);
			boolean changed = false;
			for (int i = 9; i < 36; i++) {
				ItemStack st = inv.getItem(i);
				if (st.isEmpty() || st.getItem() instanceof Backpack) continue;
				boolean known = false;
				for (ItemStack in : items) if (!in.isEmpty() && ItemStack.isSameItemSameComponents(in, st)) known = true;
				if (!known) continue;
				for (int k = 0; k < items.size() && !st.isEmpty(); k++) {
					ItemStack in = items.get(k);
					if (in.isEmpty()) {
						items.set(k, st.copy());
						moved += st.getCount();
						st.setCount(0);
					} else if (ItemStack.isSameItemSameComponents(in, st) && in.getCount() < in.getMaxStackSize()) {
						int t = Math.min(st.getCount(), in.getMaxStackSize() - in.getCount());
						in.grow(t);
						st.shrink(t);
						moved += t;
					}
				}
				changed = true;
			}
			if (changed) bag.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
		}
		return moved;
	}

	/** Lien d'âme : à la mort, les sacs liés quittent l'inventaire (ils ne tombent pas au sol). */
	static void keepSoulbound(ServerPlayer p) {
		List<ItemStack> kept = new ArrayList<>(((AttachmentTarget) p).getAttachedOrCreate(SOULBOUND));
		var inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack st = inv.getItem(i);
			if (st.getItem() instanceof Backpack && active(st, Module.LIEN_D_AME)) {
				kept.add(st.copy());
				inv.setItem(i, ItemStack.EMPTY);
			}
		}
		((AttachmentTarget) p).setAttached(SOULBOUND, kept);
	}

	/** Rend les sacs liés une fois le joueur vivant (réapparition, ou mort annulée). */
	static void returnSoulbound(ServerPlayer p) {
		List<ItemStack> kept = ((AttachmentTarget) p).getAttachedOrCreate(SOULBOUND);
		if (kept.isEmpty()) return;
		((AttachmentTarget) p).setAttached(SOULBOUND, new ArrayList<>());
		for (ItemStack st : kept) {
			ItemStack c = st.copy();
			if (!p.getInventory().add(c) && !c.isEmpty()) p.spawnAtLocation((ServerLevel) p.level(), c);
		}
	}

	public static void keepSoulboundForTest(ServerPlayer p) {
		keepSoulbound(p);
	}

	public static void returnSoulboundForTest(ServerPlayer p) {
		returnSoulbound(p);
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
