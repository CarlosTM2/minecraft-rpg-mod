package com.carlostm2.rpgmod.kingdom;

import com.carlostm2.rpgmod.item.Economy;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Amélioration des bâtiments de croissance, façon MineColonies : chaque habitant d'une parcelle (puits, étal, atelier,
 * champ, enclos, scierie, mine) accepte des ressources pour passer son bâtiment au niveau 2 puis 3. En échange, il
 * produit chaque jour (de jeu) une part pour chaque joueur, d'autant plus grande que le bâtiment est haut.
 * Clic droit : récolte du jour (ou amélioration si on a les ressources) ; accroupi + clic droit : le détail.
 */
public final class Upgrades {
	public static final String PLOT_TAG = "rpgmod_parcelle_", KINGDOM_TAG = "rpgmod_royaume_";
	public static final int MAX = 3, DAY = 24000;
	private static final Map<String, Long> COLLECTED = new HashMap<>();

	public record Cost(Item item, int count) {
	}

	private Upgrades() {
	}

	/** Coût complet (blocs + matériaux de métiers) pour passer au niveau {@code to}. */
	public static List<Cost> fullCost(ServerLevel l, Kingdom k, Growth.Plot p, int to) {
		return withMaterials(l, k, cost(p, to), to);
	}

	/** Ajoute aux blocs une part de matériaux de métiers du niveau de la ville. */
	static List<Cost> withMaterials(ServerLevel l, Kingdom k, List<Cost> base, int to) {
		List<Cost> out = new java.util.ArrayList<>(base);
		for (CityProgress.Need n : CityProgress.order(l, k, to + 7))
			if (!(n.item() instanceof net.minecraft.world.item.BlockItem)) {
				out.add(new Cost(n.item(), Math.max(4, n.count() / 2 * (to - 1))));
				break;
			}
		return out;
	}

	/** Coût pour passer au niveau {@code to} (2 ou 3). */
	public static List<Cost> cost(Growth.Plot p, int to) {
		boolean three = to >= 3;
		return switch (p) {
			case PUITS -> three ? List.of(new Cost(Items.STONE_BRICKS, 64), new Cost(Items.IRON_INGOT, 8)) : List.of(new Cost(Items.COBBLESTONE, 64));
			case ETAL -> three ? List.of(new Cost(Items.OAK_PLANKS, 64), new Cost(Items.EMERALD, 8)) : List.of(new Cost(Items.OAK_PLANKS, 64));
			case ATELIER -> three ? List.of(new Cost(Items.IRON_INGOT, 32), new Cost(Items.GOLD_INGOT, 8)) : List.of(new Cost(Items.IRON_INGOT, 16));
			case CHAMP -> three ? List.of(new Cost(Items.HAY_BLOCK, 16), new Cost(Items.BONE_MEAL, 32)) : List.of(new Cost(Items.HAY_BLOCK, 8));
			case ENCLOS -> three ? List.of(new Cost(Items.LEAD, 4), new Cost(Items.HAY_BLOCK, 16)) : List.of(new Cost(Items.OAK_FENCE, 32));
			case SCIERIE -> three ? List.of(new Cost(Items.OAK_LOG, 64), new Cost(Items.IRON_AXE, 1)) : List.of(new Cost(Items.OAK_LOG, 64));
			case MINE -> three ? List.of(new Cost(Items.RAIL, 32), new Cost(Items.IRON_PICKAXE, 1)) : List.of(new Cost(Items.TORCH, 64));
			case TAVERNE -> three ? List.of(new Cost(Items.BARREL, 16), new Cost(Items.HONEY_BOTTLE, 16)) : List.of(new Cost(Items.BARREL, 8));
			case BIBLIOTHEQUE -> three ? List.of(new Cost(Items.BOOKSHELF, 32), new Cost(Items.LAPIS_LAZULI, 32)) : List.of(new Cost(Items.BOOK, 32));
		};
	}

	/** Ce que produit un bâtiment de niveau {@code lvl} par jour et par joueur ; l'étal rapporte des pièces. */
	public static List<ItemStack> produce(Growth.Plot p, int lvl) {
		return switch (p) {
			case PUITS -> List.of(new ItemStack(Items.EXPERIENCE_BOTTLE, 4 * lvl));
			case ETAL -> List.of();
			case ATELIER -> List.of(new ItemStack(Items.IRON_INGOT, 4 * lvl));
			case CHAMP -> List.of(new ItemStack(Items.BREAD, 16 * lvl));
			case ENCLOS -> List.of(new ItemStack(Items.COOKED_BEEF, 8 * lvl), new ItemStack(Items.LEATHER, 2 * lvl));
			case SCIERIE -> List.of(new ItemStack(Items.OAK_PLANKS, 32 * lvl));
			case MINE -> lvl >= 3 ? List.of(new ItemStack(Items.COAL, 8 * lvl), new ItemStack(Items.IRON_INGOT, 2 * lvl), new ItemStack(Items.DIAMOND, 2))
					: List.of(new ItemStack(Items.COAL, 8 * lvl), new ItemStack(Items.IRON_INGOT, 2 * lvl));
			case TAVERNE -> List.of(new ItemStack(Items.COOKED_MUTTON, 8 * lvl), new ItemStack(Items.HONEY_BOTTLE, 2 * lvl));
			case BIBLIOTHEQUE -> lvl >= 3 ? List.of(new ItemStack(Items.LAPIS_LAZULI, 8 * lvl), new ItemStack(Items.EXPERIENCE_BOTTLE, 4 * lvl),
					new ItemStack(Items.BOOK, 4)) : List.of(new ItemStack(Items.LAPIS_LAZULI, 8 * lvl), new ItemStack(Items.EXPERIENCE_BOTTLE, 4 * lvl));
		};
	}

	public static void init() {
		UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			if (world.isClientSide() || hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
			adopt((ServerLevel) world, entity);
			Growth.Plot plot = plotOf(entity);
			Kingdom k = kingdomOf(entity);
			if (plot == null || k == null) return InteractionResult.PASS;
			interact(sp, (ServerLevel) world, entity, k, plot);
			return InteractionResult.SUCCESS;
		});
	}

	/** Métier écrit dans le nom des habitants (« Nom, métier ») -> parcelle : pour reconnaître les anciens habitants. */
	private static final Map<String, Growth.Plot> JOBS = Map.of("porteur d'eau", Growth.Plot.PUITS, "marchand", Growth.Plot.ETAL,
			"artisan", Growth.Plot.ATELIER, "fermier", Growth.Plot.CHAMP, "éleveur", Growth.Plot.ENCLOS, "bûcheron", Growth.Plot.SCIERIE,
			"mineur", Growth.Plot.MINE);

	/**
	 * Habitant d'avant les améliorations (sans étiquette) : on retrouve sa parcelle par son métier et son royaume par la
	 * capitale la plus proche (250 blocs), puis on l'étiquette. Renvoie vrai si c'est fait.
	 */
	public static boolean adopt(ServerLevel l, Entity e) {
		if (plotOf(e) != null || !e.entityTags().contains("rpgmod_habitant")) return plotOf(e) != null;
		String n = e.getName().getString();
		int i = n.lastIndexOf(", ");
		if (i < 0) return false;
		String job = n.substring(i + 2).replaceAll(" ★+$", "");
		Growth.Plot p = JOBS.get(job);
		if (p == null) return false;
		Kingdom best = null;
		double bd = 250 * 250;
		for (Kingdom k : Kingdom.values()) {
			BlockPos c = Kingdoms.capital(l, k);
			if (c == null) continue;
			double d = c.distSqr(e.blockPosition());
			if (d < bd) {
				bd = d;
				best = k;
			}
		}
		if (best == null) return false;
		e.addTag(PLOT_TAG + p.name().toLowerCase());
		e.addTag(KINGDOM_TAG + best.id);
		return true;
	}

	public static Growth.Plot plotOf(Entity e) {
		for (String t : e.entityTags()) {
			if (!t.startsWith(PLOT_TAG)) continue;
			for (Growth.Plot p : Growth.Plot.values()) if (t.equals(PLOT_TAG + p.name().toLowerCase())) return p;
		}
		return null;
	}

	public static Kingdom kingdomOf(Entity e) {
		for (String t : e.entityTags()) {
			if (!t.startsWith(KINGDOM_TAG)) continue;
			for (Kingdom k : Kingdom.values()) if (t.equals(KINGDOM_TAG + k.id)) return k;
		}
		return null;
	}

	private static String key(Kingdom k, Growth.Plot p) {
		return k.id + "_niv_" + p.name().toLowerCase();
	}

	public static int level(ServerLevel l, Kingdom k, Growth.Plot p) {
		return Math.max(1, Growth.at(l).getAttachedOrCreate(Growth.STAGE).getOrDefault(key(k, p), 1));
	}

	static void setLevel(ServerLevel l, Kingdom k, Growth.Plot p, int lvl) {
		Map<String, Integer> m = new HashMap<>(Growth.at(l).getAttachedOrCreate(Growth.STAGE));
		m.put(key(k, p), lvl);
		Growth.at(l).setAttached(Growth.STAGE, m);
	}

	private static String costText(List<Cost> c) {
		StringBuilder b = new StringBuilder();
		for (Cost x : c) {
			if (!b.isEmpty()) b.append(", ");
			b.append(x.count()).append(" × ").append(x.item().getName(new ItemStack(x.item())).getString());
		}
		return b.toString();
	}

	private static int count(ServerPlayer p, Item item) {
		int n = 0;
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			ItemStack st = p.getInventory().getItem(i);
			if (st.is(item)) n += st.getCount();
		}
		return n;
	}

	private static void take(ServerPlayer p, Item item, int n) {
		for (int i = 0; i < p.getInventory().getContainerSize() && n > 0; i++) {
			ItemStack st = p.getInventory().getItem(i);
			if (!st.is(item)) continue;
			int t = Math.min(n, st.getCount());
			st.shrink(t);
			n -= t;
		}
	}

	/** Clic droit sur un habitant : détail, amélioration, ou récolte du jour. */
	public static void interact(ServerPlayer sp, ServerLevel l, Entity worker, Kingdom k, Growth.Plot plot) {
		int lvl = level(l, k, plot);
		List<Cost> next = lvl < MAX ? withMaterials(l, k, cost(plot, lvl + 1), lvl + 1) : List.of();
		boolean canPay = !next.isEmpty();
		for (Cost c : next) if (count(sp, c.item()) < c.count()) canPay = false;
		if (sp.isShiftKeyDown()) {
			com.carlostm2.rpgmod.net.Ui.say(sp, Component.literal("✦ " + worker.getName().getString() + " — bâtiment niveau " + lvl + "/" + MAX).withStyle(ChatFormatting.GOLD));
			com.carlostm2.rpgmod.net.Ui.say(sp, Component.literal("  Production du jour : " + productionText(plot, lvl)).withStyle(ChatFormatting.GRAY));
			if (lvl < MAX) com.carlostm2.rpgmod.net.Ui.say(sp, Component.literal("  Niveau " + (lvl + 1) + " : " + costText(next) + " → " + productionText(plot, lvl + 1)).withStyle(ChatFormatting.AQUA));
			return;
		}
		if (canPay) {
			for (Cost c : next) take(sp, c.item(), c.count());
			setLevel(l, k, plot, lvl + 1);
			decorate(l, worker.blockPosition(), lvl + 1);
			worker.setCustomName(Component.literal(baseName(worker) + " " + "★".repeat(lvl + 1)).withStyle(ChatFormatting.YELLOW));
			l.sendParticles(ParticleTypes.HAPPY_VILLAGER, worker.getX(), worker.getY() + 1.5, worker.getZ(), 30, 1, 1, 1, 0.1);
			l.playSound(null, worker.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.NEUTRAL, 1f, 1.2f);
			com.carlostm2.rpgmod.net.Ui.say(sp, Component.literal("✦ " + k.name + " : " + plot.label + " passe au niveau " + (lvl + 1) + " ! Production : " + productionText(plot, lvl + 1))
					.withStyle(ChatFormatting.GOLD));
			com.carlostm2.rpgmod.title.Titles.count(sp, "ameliorations", 1);
			return;
		}
		String ck = sp.getUUID() + "|" + k.id + "|" + plot;
		long now = l.getGameTime();
		Long last = COLLECTED.get(ck);
		if (last != null && now - last < DAY) {
			long left = (DAY - (now - last)) / 1200 + 1;
			sp.sendOverlayMessage(Component.literal("Reviens dans " + left + " min pour la récolte du jour. (Accroupi : améliorer)").withStyle(ChatFormatting.GRAY));
			return;
		}
		COLLECTED.put(ck, now);
		if (plot == Growth.Plot.ETAL) Economy.give(sp, 200 * lvl * lvl);
		for (ItemStack st : produce(plot, lvl)) {
			ItemStack c = st.copy();
			if (!sp.getInventory().add(c) && !c.isEmpty()) sp.spawnAtLocation(l, c);
		}
		com.carlostm2.rpgmod.net.Ui.say(sp, Component.literal("✦ " + worker.getName().getString() + " te remet la production du jour : " + productionText(plot, lvl)).withStyle(ChatFormatting.GREEN));
	}

	private static String baseName(Entity worker) {
		String n = worker.getName().getString();
		int i = n.indexOf(" ★");
		return i > 0 ? n.substring(0, i) : n;
	}

	public static String productionText(Growth.Plot p, int lvl) {
		if (p == Growth.Plot.ETAL) return Economy.format(200 * lvl * lvl);
		StringBuilder b = new StringBuilder();
		for (ItemStack st : produce(p, lvl)) {
			if (!b.isEmpty()) b.append(", ");
			b.append(st.getCount()).append(" × ").append(st.getHoverName().getString());
		}
		return b.toString();
	}

	/** Décor d'amélioration autour de l'habitant : lanternes (niveau 2), puis bannière de cloche et fleurs (niveau 3). */
	static void decorate(ServerLevel l, BlockPos at, int lvl) {
		int[][] corners = {{2, 2}, {-2, 2}, {2, -2}, {-2, -2}};
		for (int[] c : corners) {
			BlockPos p = at.offset(c[0], 0, c[1]);
			if (!l.getBlockState(p).isAir()) continue;
			l.setBlock(p, Blocks.OAK_FENCE.defaultBlockState(), 3);
			l.setBlock(p.above(), Blocks.LANTERN.defaultBlockState(), 3);
		}
		if (lvl >= 3) {
			int[][] sides = {{3, 0}, {-3, 0}, {0, 3}, {0, -3}};
			for (int[] c : sides) {
				BlockPos p = at.offset(c[0], 0, c[1]);
				if (!l.getBlockState(p).isAir()) continue;
				l.setBlock(p, Blocks.POTTED_RED_TULIP.defaultBlockState(), 3);
			}
			BlockPos g = at.offset(0, -1, 2);
			if (l.getBlockState(g.above()).isAir()) l.setBlock(g, Blocks.GOLD_BLOCK.defaultBlockState(), 3);
		}
	}

	/** Pour les tests. */
	public static void resetCollected() {
		COLLECTED.clear();
	}

	public static UUID dummy() {
		return UUID.nameUUIDFromBytes(new byte[]{1});
	}
}
