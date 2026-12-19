package com.carlostm2.rpgmod.prof;

import com.carlostm2.rpgmod.item.Economy;
import com.carlostm2.rpgmod.item.ItemRarity;
import com.carlostm2.rpgmod.item.Material;
import com.carlostm2.rpgmod.item.Materials;
import com.carlostm2.rpgmod.item.RpgItemData;
import com.carlostm2.rpgmod.item.RpgItems;
import com.carlostm2.rpgmod.net.UiPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Commandes de métier : accroupi + clic droit sur un villageois qui a un métier. Chaque villageois propose une
 * commande par jour, adaptée au niveau du joueur dans le métier correspondant ; trois livraisons par jour au plus.
 */
public final class Orders {
	public static final int PER_DAY = 3;

	private static final Map<ResourceKey<VillagerProfession>, Profession> BY_VILLAGER = Map.ofEntries(
			Map.entry(VillagerProfession.FARMER, Profession.FERMIER), Map.entry(VillagerProfession.FISHERMAN, Profession.PECHEUR),
			Map.entry(VillagerProfession.BUTCHER, Profession.CUISINIER), Map.entry(VillagerProfession.CLERIC, Profession.ALCHIMISTE),
			Map.entry(VillagerProfession.WEAPONSMITH, Profession.FORGERON), Map.entry(VillagerProfession.ARMORER, Profession.ARMURIER),
			Map.entry(VillagerProfession.LEATHERWORKER, Profession.ARMURIER), Map.entry(VillagerProfession.LIBRARIAN, Profession.JOAILLIER),
			Map.entry(VillagerProfession.CARTOGRAPHER, Profession.JOAILLIER), Map.entry(VillagerProfession.MASON, Profession.MINEUR),
			Map.entry(VillagerProfession.TOOLSMITH, Profession.MINEUR), Map.entry(VillagerProfession.FLETCHER, Profession.BUCHERON),
			Map.entry(VillagerProfession.SHEPHERD, Profession.HERBORISTE));

	/** Matériaux commandés par métier de récolte, du plus simple au plus rare. */
	private static final Map<Profession, Material[]> WANTED = Map.of(
			Profession.MINEUR, new Material[]{Material.CRISTAL_DE_LUMICITE, Material.CHARBON_ARDENT, Material.CUIVRE_ROUGE, Material.MINERAI_DE_MITHRIL,
					Material.ORICHALQUE_BRUT, Material.ECLAT_D_OBSIDIENNE, Material.ADAMANTITE_BRUTE, Material.QUARTZ_CHANTANT, Material.INFERNITE_BRUTE,
					Material.ASTRALITE_BRUTE, Material.GLACITE_BRUTE, Material.PYROLITHE_BRUTE, Material.SANGUINITE, Material.TITANITE_BRUTE, Material.NEANTITE_BRUTE},
			Profession.BUCHERON, new Material[]{Material.BOIS_ANCIEN, Material.BOIS_DE_FRENE, Material.SEVE_DOREE, Material.RESINE_AMBREE,
					Material.BOIS_D_EBENE, Material.BOIS_DE_JADE, Material.BOIS_DE_SANG, Material.BOIS_SPECTRAL},
			Profession.FERMIER, new Material[]{Material.BLE_DORE, Material.POMME_DE_TERRE_VIOLETTE, Material.EPICE_SOLAIRE, Material.CAROTTE_DES_FEES,
					Material.RACINE_DE_SANG, Material.BLE_D_ARGENT, Material.MIEL_ROYAL, Material.CITROUILLE_LUNAIRE, Material.VERRUE_INFERNALE, Material.BLE_CELESTE},
			Profession.PECHEUR, new Material[]{Material.ECAILLE_IRISEE, Material.GOUJON_ARGENTE, Material.POISSON_LUNE, Material.PERLE_DES_PROFONDEURS,
					Material.TRUITE_ARC_EN_CIEL, Material.ANGUILLE_ABYSSALE, Material.ESPADON_DES_TEMPETES, Material.TENTACULE_DE_KRAKEN, Material.POISSON_SPECTRAL},
			Profession.HERBORISTE, new Material[]{Material.HERBE_MEDICINALE, Material.BAIE_SAUVAGE, Material.SAUGE_DES_COLLINES, Material.CHAMPIGNON_LUMINEUX,
					Material.VARECH_LUMINESCENT, Material.FLEUR_DE_LUNE, Material.MOUSSE_DES_CAVERNES, Material.ORCHIDEE_NOIRE, Material.LOTUS_DES_CIMES,
					Material.TRUFFE_DES_BRAISES, Material.FRUIT_DU_VIDE, Material.FLEUR_DE_SEUIL});

	/** Une commande : un objet précis (item non nul) ou un équipement de niveau minimal (item nul). */
	public record Order(Profession prof, Item item, String what, int count, int level, int coins, int xp) {
	}

	private static final Map<UUID, Set<String>> DONE = new ConcurrentHashMap<>();

	private Orders() {
	}

	static long day(ServerPlayer p) {
		return java.time.LocalDate.now(java.time.ZoneId.of("Europe/Paris")).toEpochDay();
	}

	private static int doneToday(ServerPlayer p) {
		String d = day(p) + ":";
		return (int) DONE.getOrDefault(p.getUUID(), Set.of()).stream().filter(s -> s.startsWith(d)).count();
	}

	public static Profession professionOf(Entity e) {
		if (!(e instanceof Villager v)) return null;
		for (var en : BY_VILLAGER.entrySet()) if (v.getVillagerData().profession().is(en.getKey())) return en.getValue();
		return null;
	}

	/** Commande du jour de ce villageois pour ce joueur (toujours la même dans la journée). */
	public static Order order(ServerPlayer p, Entity npc, Profession prof) {
		long seed = day(p) * 31L + npc.getUUID().getLeastSignificantBits() + p.getUUID().getMostSignificantBits();
		java.util.Random r = new java.util.Random(seed);
		int pl = Professions.level(p, prof);
		Material[] wanted = WANTED.get(prof);
		if (wanted != null) {
			List<Material> ok = new ArrayList<>();
			for (Material m : wanted) if (m.level / 2 <= pl + 5) ok.add(m);
			Material m = ok.get(Math.max(0, ok.size() - 1 - r.nextInt(Math.min(3, ok.size()))));
			int n = switch (m.rarity) {
				case COMMUN -> 8 + r.nextInt(9);
				case RARE -> 4 + r.nextInt(5);
				case EPIQUE -> 2 + r.nextInt(3);
				default -> 1 + r.nextInt(2);
			};
			int value = (int) ((20 + m.level * m.level / 4.0) * n * (1 + m.rarity.ordinal()) / 6) + 40;
			return new Order(prof, Materials.item(m), m.displayName, n, m.level, value, 40 + m.level * 3 + n * 4);
		}
		if (prof == Profession.CUISINIER || prof == Profession.ALCHIMISTE) {
			List<Recipe> rs = new ArrayList<>();
			for (Recipe rc : Recipes.of(prof)) if (rc.professionLevel() <= pl) rs.add(rc);
			rs.sort(java.util.Comparator.comparingInt(Recipe::itemLevel));
			if (!rs.isEmpty()) {
				Recipe rc = rs.get(Math.max(0, rs.size() - 1 - r.nextInt(Math.min(4, rs.size()))));
				Item it = rc.preview().apply(p).getItem();
				int n = 2 + r.nextInt(3);
				return new Order(prof, it, rc.name().replaceAll(" \\(x\\d+\\)", ""), n, rc.itemLevel(),
						(int) ((60 + rc.itemLevel() * rc.itemLevel() / 3.0) * n / 2), 60 + rc.itemLevel() * 4);
			}
		}
		// Forgeron, Armurier, Joaillier : un équipement rare ou mieux, proche de son niveau de métier.
		int L = Math.max(1, Math.min(200, pl * 2 - r.nextInt(10)));
		String kind = prof == Profession.FORGERON ? "arme" : prof == Profession.ARMURIER ? "pièce d'armure" : "bijou";
		return new Order(prof, null, kind + " rare ou mieux de niveau " + L + "+", 1, L, (int) (300 + L * L * 1.2), 120 + L * 5);
	}

	private static boolean matchesGear(ItemStack st, Order o) {
		RpgItemData d = st.get(RpgItems.DATA);
		if (d == null || d.level() < o.level() || d.rarityEnum() == null || d.rarityEnum().ordinal() < ItemRarity.RARE.ordinal()) return false;
		boolean jewel = com.carlostm2.rpgmod.item.Equipment.allJewels().contains(st.getItem());
		boolean armor = st.getItem() instanceof net.minecraft.world.item.Item && st.has(net.minecraft.core.component.DataComponents.EQUIPPABLE) && !jewel;
		return switch (o.prof()) {
			case JOAILLIER -> jewel;
			case ARMURIER -> armor;
			default -> !jewel && !armor;
		};
	}

	private static int have(ServerPlayer p, Order o) {
		int n = 0;
		var inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack st = inv.getItem(i);
			if (o.item() != null ? st.is(o.item()) : matchesGear(st, o)) n += st.getCount();
		}
		return n;
	}

	private static void take(ServerPlayer p, Order o) {
		int left = o.count();
		var inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
			ItemStack st = inv.getItem(i);
			if (o.item() != null ? st.is(o.item()) : matchesGear(st, o)) {
				int k = Math.min(left, st.getCount());
				st.shrink(k);
				left -= k;
			}
		}
	}

	public static void open(ServerPlayer p, Entity npc) {
		Profession prof = professionOf(npc);
		if (prof == null) return;
		String who = npc.getName().getString();
		var text = Component.literal(who + " — commande de " + prof.displayName.toLowerCase() + "\n").withStyle(ChatFormatting.GOLD);
		List<UiPayload.Option> opts = new ArrayList<>();
		String key = day(p) + ":" + npc.getUUID();
		if (DONE.getOrDefault(p.getUUID(), Set.of()).contains(key)) {
			text.append(Component.literal("« Merci encore pour ta livraison ! Reviens demain. »").withStyle(ChatFormatting.WHITE));
		} else if (doneToday(p) >= PER_DAY) {
			text.append(Component.literal("« Tu as déjà honoré " + PER_DAY + " commandes aujourd'hui. Repose-toi, et reviens demain. »").withStyle(ChatFormatting.WHITE));
		} else {
			Order o = order(p, npc, prof);
			int h = have(p, o);
			text.append(Component.literal("« J'aurais besoin de " + o.count() + " × " + o.what() + ". »\n").withStyle(ChatFormatting.WHITE));
			text.append(Component.literal("Récompense : " + o.coins() + " cuivre et " + o.xp() + " XP de " + prof.displayName + ".\n").withStyle(ChatFormatting.YELLOW));
			text.append(Component.literal("Tu en as : " + Math.min(h, o.count()) + " / " + o.count()).withStyle(h >= o.count() ? ChatFormatting.GREEN : ChatFormatting.GRAY));
			if (h >= o.count()) opts.add(new UiPayload.Option("✔ Livrer la commande", "/commande livrer " + npc.getUUID(), "Remet les objets et touche la récompense."));
		}
		opts.add(new UiPayload.Option("Au revoir", "", ""));
		com.carlostm2.rpgmod.net.Ui.dialog(p, text, opts);
	}

	public static void deliver(ServerPlayer p, String uuid) {
		Entity npc;
		try {
			npc = ((ServerLevel) p.level()).getEntity(UUID.fromString(uuid));
		} catch (IllegalArgumentException e) {
			return;
		}
		Profession prof = professionOf(npc);
		if (npc == null || prof == null || npc.distanceToSqr(p) > 100) return;
		String key = day(p) + ":" + npc.getUUID();
		if (DONE.getOrDefault(p.getUUID(), Set.of()).contains(key) || doneToday(p) >= PER_DAY) return;
		Order o = order(p, npc, prof);
		if (have(p, o) < o.count()) {
			p.sendOverlayMessage(Component.literal("Il te manque des objets pour cette commande.").withStyle(ChatFormatting.RED));
			return;
		}
		take(p, o);
		DONE.computeIfAbsent(p.getUUID(), u -> ConcurrentHashMap.newKeySet()).add(key);
		Economy.give(p, o.coins());
		Professions.addXp(p, prof, o.xp());
		com.carlostm2.rpgmod.title.Titles.count(p, "commandes", 1);
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✔ Commande livrée à " + npc.getName().getString() + " : +" + o.coins() + " cuivre, +" + o.xp()
				+ " XP de " + prof.displayName + ".").withStyle(ChatFormatting.GREEN));
		p.level().playSound(null, npc.blockPosition(), net.minecraft.sounds.SoundEvents.VILLAGER_YES, net.minecraft.sounds.SoundSource.NEUTRAL, 1f, 1f);
		((ServerLevel) p.level()).sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, npc.getX(), npc.getY() + 1.8, npc.getZ(), 12, 0.4, 0.3, 0.4, 0);
	}

	public static void init() {
		net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			if (world.isClientSide() || hand != InteractionHand.MAIN_HAND || !player.isShiftKeyDown() || !(player instanceof ServerPlayer sp)
					|| entity.entityTags().contains(com.carlostm2.rpgmod.quest.QuestNpcs.CRIER) || entity.getCustomName() != null
					|| professionOf(entity) == null) return InteractionResult.PASS;
			open(sp, entity);
			return InteractionResult.SUCCESS;
		});
		net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((d, reg, env) -> d.register(
				net.minecraft.commands.Commands.literal("commande").then(net.minecraft.commands.Commands.literal("livrer")
						.then(net.minecraft.commands.Commands.argument("id", com.mojang.brigadier.arguments.StringArgumentType.word())
								.executes(ctx -> {
									deliver(ctx.getSource().getPlayerOrException(), com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "id"));
									return 1;
								})))));
	}
}
