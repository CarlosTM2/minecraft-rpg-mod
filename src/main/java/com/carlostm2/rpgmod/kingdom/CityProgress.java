package com.carlostm2.rpgmod.kingdom;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.item.Material;
import com.carlostm2.rpgmod.item.Materials;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Villes évolutives. Chaque capitale couvre une tranche de niveaux selon son éloignement (la plus proche du spawn 1→40,
 * la suivante 40→80…). Le niveau de la ville monte avec ses parcelles bâties et leurs améliorations ; chaque nouvelle
 * parcelle se débloque par une commande de matériaux de métiers et de blocs livrée par les joueurs (/rpg ville). Les
 * livraisons comptent comme contribution (titres Bâtisseur et Architecte de la ville).
 */
public final class CityProgress {
	/** Livraisons en cours par ville : "royaume|objet" -> quantité. */
	public static final AttachmentType<Map<String, Integer>> DELIVERED = AttachmentRegistry.create(RpgMod.id("ville_livraisons"),
			b -> b.persistent(Codec.unboundedMap(Codec.STRING, Codec.INT)).initializer(HashMap::new));
	/** Contribution totale : "royaume|uuid" -> points. */
	public static final AttachmentType<Map<String, Integer>> CONTRIB = AttachmentRegistry.create(RpgMod.id("ville_contributions"),
			b -> b.persistent(Codec.unboundedMap(Codec.STRING, Codec.INT)).initializer(HashMap::new));

	public record Need(Item item, int count) {
	}

	private CityProgress() {
	}

	private static AttachmentTarget at(ServerLevel l) {
		return (AttachmentTarget) l.getServer().overworld();
	}

	/** Rang de la ville (0 = la plus proche du spawn). */
	public static int rank(Kingdom k) {
		Kingdom[] s = Kingdom.values().clone();
		Arrays.sort(s, Comparator.comparingInt(x -> x.distance));
		return Arrays.asList(s).indexOf(k);
	}

	public static int minLevel(Kingdom k) {
		return Math.max(1, 40 * rank(k));
	}

	public static int maxLevel(Kingdom k) {
		return Math.min(200, 40 * (rank(k) + 1));
	}

	/** Avancement 0..1 : parcelles bâties + niveaux d'amélioration. */
	public static double progress(ServerLevel l, Kingdom k) {
		int stage = Math.min(Growth.ORDER.length, Growth.stage(l, k));
		int up = 0;
		for (Growth.Plot p : Growth.Plot.values()) up += Upgrades.level(l, k, p) - 1;
		int total = Growth.ORDER.length + (Upgrades.MAX - 1) * Growth.Plot.values().length;
		return Math.min(1.0, (stage + up) / (double) total);
	}

	public static int level(ServerLevel l, Kingdom k) {
		return minLevel(k) + (int) Math.round((maxLevel(k) - minLevel(k)) * progress(l, k));
	}

	/**
	 * Niveau maximal des objets et fabrications débloqués par cette ville : au moins 9 niveaux au-dessus du début de
	 * sa tranche (une ville neuve donne déjà accès au niveau 10), puis son niveau.
	 */
	public static int cap(ServerLevel l, Kingdom k) {
		return Math.max(minLevel(k) + 9, level(l, k));
	}

	/**
	 * Plafond donné par un bâtiment : niveau 1 → début de tranche + 9, niveau 2 → milieu de tranche, niveau 3 → fin de
	 * tranche ; jamais au-delà du niveau de la ville. (Atelier : fabrications ; étal : objets vendus.)
	 */
	public static int capFor(ServerLevel l, Kingdom k, Growth.Plot building) {
		int bl = Upgrades.level(l, k, building);
		int min = minLevel(k), max = maxLevel(k);
		int byBuilding = bl <= 0 ? min + 4 : bl == 1 ? min + 9 : bl == 2 ? min + (max - min) / 2 : max;
		return Math.max(min + 4, Math.min(cap(l, k), byBuilding));
	}

	/** Plafond du serveur pour un bâtiment : le meilleur parmi les villes bâties. */
	public static int unlockedFor(net.minecraft.server.MinecraftServer s, Growth.Plot building) {
		ServerLevel ow = s.overworld();
		int best = 10;
		for (Kingdom k : Kingdom.values()) if (Kingdoms.capital(ow, k) != null) best = Math.max(best, capFor(ow, k, building));
		return best;
	}

	/** Niveau d'objets débloqué sur le serveur : le plus haut atteint par une ville bâtie. */
	public static int unlocked(net.minecraft.server.MinecraftServer s) {
		ServerLevel ow = s.overworld();
		int best = 10;
		for (Kingdom k : Kingdom.values()) if (Kingdoms.capital(ow, k) != null) best = Math.max(best, cap(ow, k));
		return best;
	}

	public static String status(ServerLevel l, Kingdom k) {
		double p = progress(l, k);
		return p >= 1 ? "Cité" : p >= 0.75 ? "Grande ville" : p >= 0.5 ? "Ville" : p >= 0.25 ? "Bourg" : "Village";
	}

	/** Commande pour la prochaine parcelle : blocs du style de la ville + matériaux de métiers du niveau de la ville. */
	public static List<Need> order(ServerLevel l, Kingdom k) {
		int stage = Growth.stage(l, k);
		if (stage >= Growth.ORDER.length) return List.of();
		return order(l, k, stage);
	}

	/** Commande pour l'étape {@code stage} (sert aussi aux améliorations, avec une étape décalée). */
	static List<Need> order(ServerLevel l, Kingdom k, int stage) {
		int lvl = level(l, k);
		List<Need> out = new ArrayList<>();
		var st = k.style;
		Item[] blocks = {st.base().asItem(), st.planks().asItem(), st.log().asItem(), st.floor().asItem()};
		out.add(new Need(blocks[stage % blocks.length], 64 + 16 * (stage % 3)));
		out.add(new Need(blocks[(stage + 1) % blocks.length], 32));
		List<Material> mats = new ArrayList<>();
		for (Material m : Material.values())
			if (m.level <= Math.max(5, lvl) && (m.source.startsWith("Pêche") || m.source.startsWith("Récolte") || m.source.startsWith("Bûcheron")
					|| m.source.startsWith("Mina") || m.source.startsWith("Animaux"))) mats.add(m);
		mats.sort(Comparator.comparingInt(m -> -m.level));
		if (!mats.isEmpty()) {
			Material a = mats.get(stage % Math.min(3, mats.size()));
			out.add(new Need(Materials.item(a), 8 + 4 * rank(k)));
			if (mats.size() > 1) out.add(new Need(Materials.item(mats.get((stage + 1) % mats.size())), 4 + 2 * rank(k)));
		}
		return out;
	}

	private static String key(Kingdom k, Item it) {
		return k.id + "|" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(it);
	}

	public static int delivered(ServerLevel l, Kingdom k, Item it) {
		return at(l).getAttachedOrCreate(DELIVERED).getOrDefault(key(k, it), 0);
	}

	public static boolean complete(ServerLevel l, Kingdom k) {
		List<Need> o = order(l, k);
		if (o.isEmpty()) return false;
		for (Need n : o) if (delivered(l, k, n.item()) < n.count()) return false;
		return true;
	}

	/** Remet à zéro les livraisons de la ville (la parcelle commandée vient d'être bâtie). */
	public static void reset(ServerLevel l, Kingdom k) {
		Map<String, Integer> m = new HashMap<>(at(l).getAttachedOrCreate(DELIVERED));
		m.keySet().removeIf(s -> s.startsWith(k.id + "|"));
		at(l).setAttached(DELIVERED, m);
	}

	public static int contribution(ServerLevel l, Kingdom k, UUID id) {
		return at(l).getAttachedOrCreate(CONTRIB).getOrDefault(k.id + "|" + id, 0);
	}

	/** La ville la plus proche du joueur (à 160 blocs au plus de sa capitale). */
	public static Kingdom near(ServerPlayer p) {
		ServerLevel ow = p.level().getServer().overworld();
		if (p.level() != ow) return null;
		for (Kingdom k : Kingdom.values()) {
			BlockPos c = Kingdoms.capital(ow, k);
			if (c != null && Math.abs(c.getX() - p.getX()) < 160 && Math.abs(c.getZ() - p.getZ()) < 160) return k;
		}
		return null;
	}

	/** Livre depuis l'inventaire tout ce qui manque à la commande. Renvoie un message d'erreur ou null. */
	public static String deliver(ServerPlayer p) {
		Kingdom k = near(p);
		if (k == null) return "Il faut être dans une capitale ou à ses abords.";
		ServerLevel l = (ServerLevel) p.level();
		List<Need> o = order(l, k);
		if (o.isEmpty()) return k.name + " est déjà une Cité : toutes ses parcelles sont bâties.";
		Map<String, Integer> m = new HashMap<>(at(l).getAttachedOrCreate(DELIVERED));
		int given = 0;
		for (Need n : o) {
			int missing = n.count() - m.getOrDefault(key(k, n.item()), 0);
			var inv = p.getInventory();
			for (int i = 0; i < inv.getContainerSize() && missing > 0; i++) {
				ItemStack st = inv.getItem(i);
				if (!st.is(n.item())) continue;
				int t = Math.min(missing, st.getCount());
				st.shrink(t);
				missing -= t;
				given += t;
				m.merge(key(k, n.item()), t, Integer::sum);
			}
		}
		if (given == 0) return "Tu n'as rien de ce que la ville demande.";
		at(l).setAttached(DELIVERED, m);
		Map<String, Integer> c = new HashMap<>(at(l).getAttachedOrCreate(CONTRIB));
		c.merge(k.id + "|" + p.getUUID(), given, Integer::sum);
		at(l).setAttached(CONTRIB, c);
		com.carlostm2.rpgmod.title.Titles.count(p, "contrib_" + k.id, given);
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✦ Tu livres " + given + " ressource(s) à " + k.name + ".").withStyle(ChatFormatting.GOLD));
		return null;
	}

	/**
	 * Nouveau rempart extérieur (rayon 100) quand la ville devient une « Ville » : il entoure les parcelles bâties
	 * dehors. Il suit le relief (posé sur le vrai sol) et ne remplace que du vide, de l'herbe ou du feuillage : rien de
	 * bâti n'est détruit. Quatre portes. Sylvaëlle n'a pas de rempart (les elfes vivent ouverts sur la forêt).
	 */
	public static void outerWall(ServerLevel l, Kingdom k, BlockPos c) {
		// Villes sans rempart extérieur : Sylvaëlle (forêt ouverte) et Umbra (cité cachée dans l'ombre).
		if (k == Kingdom.SYLVAELLE || k == Kingdom.UMBRA) return;
		var built = new HashMap<>(((AttachmentTarget) l).getAttachedOrCreate(Kingdoms.BUILT));
		if (built.getOrDefault("rempart_ext_" + k.id, false) || progress(l, k) < 0.5) return;
		built.put("rempart_ext_" + k.id, true);
		((AttachmentTarget) l).setAttached(Kingdoms.BUILT, built);
		int r = 100;
		var wall = k.style.base().defaultBlockState();
		var post = k.style.log().defaultBlockState();
		var light = k.style.light().defaultBlockState();
		java.util.Set<Long> done = new java.util.HashSet<>();
		for (int i = 0; i < 2 * Math.PI * r * 2; i++) {
			double a = i / (2.0 * r);
			int x = c.getX() + (int) Math.round(Math.cos(a) * r), z = c.getZ() + (int) Math.round(Math.sin(a) * r);
			if (!done.add(BlockPos.asLong(x, 0, z)) || !l.hasChunk(x >> 4, z >> 4)) continue;
			double deg = Math.toDegrees(a) % 90;
			if (deg < 2.0 || deg > 88.0) continue; // portes
			int g = com.carlostm2.rpgmod.world.Terrain.ground(l, x, z);
			boolean isPost = done.size() % 9 == 0;
			for (int y = g + 1; y <= g + 4; y++) {
				BlockPos p = new BlockPos(x, y, z);
				if (com.carlostm2.rpgmod.world.Terrain.fillable(l.getBlockState(p))) l.setBlock(p, isPost ? post : wall, 2);
			}
			if (isPost) {
				BlockPos top = new BlockPos(x, g + 5, z);
				if (l.getBlockState(top).isAir()) l.setBlock(top, light, 2);
			}
		}
		for (ServerPlayer p : l.players())
			if (p.blockPosition().distSqr(c) < 300 * 300)
				com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✦ " + k.name + " devient une Ville : un nouveau rempart entoure ses faubourgs !").withStyle(ChatFormatting.GOLD));
	}

	/** Fiche de la ville dans le chat. */
	public static void show(ServerPlayer p) {
		Kingdom k = near(p);
		if (k == null) {
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Approche-toi d'une capitale pour voir son avancement.").withStyle(ChatFormatting.GRAY));
			return;
		}
		ServerLevel l = (ServerLevel) p.level();
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✦ " + k.name + " — " + status(l, k) + " (niveau " + level(l, k) + ", tranche " + minLevel(k) + "→" + maxLevel(k)
				+ ", " + Math.round(progress(l, k) * 100) + " %)").withStyle(ChatFormatting.GOLD));
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("  Fabrications (atelier niv. " + Upgrades.level(l, k, Growth.Plot.ATELIER) + ") jusqu'au niveau "
				+ capFor(l, k, Growth.Plot.ATELIER) + " · objets vendus (étal niv. " + Upgrades.level(l, k, Growth.Plot.ETAL) + ") jusqu'au niveau "
				+ capFor(l, k, Growth.Plot.ETAL) + ".").withStyle(ChatFormatting.AQUA));
		List<Need> o = order(l, k);
		if (o.isEmpty()) com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("  Toutes les parcelles sont bâties : améliore-les auprès de leurs artisans.").withStyle(ChatFormatting.GRAY));
		else {
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("  Prochaine parcelle : " + Growth.ORDER[Growth.stage(l, k)].label + ". Il faut :").withStyle(ChatFormatting.GRAY));
			for (Need n : o) {
				int d = Math.min(n.count(), delivered(l, k, n.item()));
				com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("   " + (d >= n.count() ? "✔ " : "□ ") + new ItemStack(n.item()).getHoverName().getString() + " " + d + "/" + n.count())
						.withStyle(d >= n.count() ? ChatFormatting.GREEN : ChatFormatting.WHITE));
			}
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("  [Livrer depuis mon inventaire]").withStyle(s -> s.withColor(ChatFormatting.AQUA)
					.withClickEvent(new ClickEvent.RunCommand("/rpg ville livrer"))));
		}
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("  Ta contribution : " + contribution(l, k, p.getUUID()) + " (Bâtisseur à 300, Architecte à 2 000)").withStyle(ChatFormatting.DARK_GRAY));
	}
}
