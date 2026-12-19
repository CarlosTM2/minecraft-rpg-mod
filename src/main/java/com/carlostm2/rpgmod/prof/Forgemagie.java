package com.carlostm2.rpgmod.prof;

import com.carlostm2.rpgmod.item.ItemProfiles;
import com.carlostm2.rpgmod.item.Material;
import com.carlostm2.rpgmod.item.Materials;
import com.carlostm2.rpgmod.item.RpgItemData;
import com.carlostm2.rpgmod.item.RpgItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Forgemagie (à la Dofus) : une rune en main droite, l'équipement en main gauche, clic droit.
 * <ul>
 * <li><b>Rune de forgemagie</b> : remonte la ligne naturelle la plus faible (par rapport à sa fourchette). Réussite
 * critique 20 % (au maximum, jusqu'à +10 % au-delà : « overmax »), réussite 50 % (+1 à un tiers de l'écart), échec 30 %
 * (une autre ligne perd quelques points : c'est le « puits »).</li>
 * <li><b>Rune exotique</b> : 25 % d'ajouter une ligne qui n'existe pas sur l'objet (critique, renvoi ou prospection) ;
 * sinon toutes les lignes perdent 10 %.</li>
 * </ul>
 */
public final class Forgemagie {
	private Forgemagie() {
	}

	/** Ouvre l'écran de l'établi (côté client ; renseigné par l'initialisation client). */
	public static Runnable OPEN_BENCH = null;

	/** Chances {réussite critique, réussite, échec} : l'établi les améliore. */
	public static float[] odds(boolean bench) {
		return bench ? new float[]{0.25f, 0.55f, 0.20f} : new float[]{0.20f, 0.50f, 0.30f};
	}

	/** Palier d'une rune de jets : 0 simple, 1 Pa, 2 Ra, 3 transcendance ; -1 si ce n'en est pas une. */
	public static int tier(Material m) {
		return m == Material.RUNE_DE_FORGEMAGIE ? 0 : m == Material.RUNE_PA ? 1 : m == Material.RUNE_RA ? 2 : m == Material.RUNE_DE_TRANSCENDANCE ? 3 : -1;
	}

	/** Chances selon le palier : Pa et Ra déplacent l'échec vers la réussite critique ; la transcendance est toujours critique. */
	public static float[] odds(boolean bench, int tier) {
		float[] o = odds(bench);
		if (tier >= 3) return new float[]{1f, 0f, 0f};
		float shift = tier == 2 ? Math.min(o[2] - 0.05f, 0.18f) : tier == 1 ? 0.08f : 0f;
		return new float[]{o[0] + shift, o[1], o[2] - shift};
	}

	/** Chance d'une rune exotique. */
	public static float exoticOdds(boolean bench) {
		return bench ? 0.32f : 0.25f;
	}

	/** Ligne naturelle que la rune de forgemagie visera (la plus faible par rapport à sa fourchette). */
	public static String target(ItemStack st) {
		Map<String, int[]> nat = ItemProfiles.natural(st);
		RpgItemData d = st.get(RpgItems.DATA);
		if (nat.isEmpty() || d == null) return null;
		String low = null;
		double worst = 9;
		for (var e : nat.entrySet()) {
			int v = d.affixes().getOrDefault(e.getKey(), 0), span = Math.max(1, e.getValue()[1] - e.getValue()[0]);
			double q = (v - e.getValue()[0]) / (double) span;
			if (q < worst) {
				worst = q;
				low = e.getKey();
			}
		}
		return low;
	}

	public static boolean nearBench(ServerPlayer sp) {
		for (var q : net.minecraft.core.BlockPos.betweenClosed(sp.blockPosition().offset(-5, -3, -5), sp.blockPosition().offset(5, 3, 5)))
			if (sp.level().getBlockState(q).is(com.carlostm2.rpgmod.world.RpgBlocks.ETABLI_DE_FORGEMAGIE)) return true;
		return false;
	}

	/** Forge depuis l'écran de l'établi : rune en main droite, objet en main gauche. */
	public static void fromBench(ServerPlayer sp) {
		apply(sp, nearBench(sp));
	}

	private static void apply(ServerPlayer sp, boolean bench) {
		ItemStack rune = sp.getMainHandItem();
		Material m = Materials.of(rune);
		if (!isRune(m)) {
			sp.sendOverlayMessage(Component.literal("Tiens une rune en main droite.").withStyle(ChatFormatting.GRAY));
			return;
		}
		ItemStack target = sp.getOffhandItem();
		if (m == Material.RUNE_DE_PURIFICATION && worstMalus(target) == null) {
			sp.sendOverlayMessage(Component.literal("Cet objet n'a aucun malus à purifier.").withStyle(ChatFormatting.GRAY));
			return;
		}
		String res = tier(m) >= 0 ? rune(target, sp.getRandom(), bench, tier(m))
				: m == Material.RUNE_DE_PURIFICATION ? purify(target, sp.getRandom(), bench) : exotic(target, sp.getRandom(), bench);
		if (res == null) {
			sp.sendOverlayMessage(Component.literal("Tiens l'équipement à forgemager en main gauche.").withStyle(ChatFormatting.GRAY));
			return;
		}
		if (!sp.isCreative()) rune.shrink(1);
		boolean ok = !res.startsWith("Échec");
		com.carlostm2.rpgmod.net.Ui.say(sp, Component.literal("✦ Forgemagie : " + res).withStyle(ok ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.RED));
		ServerLevel level = (ServerLevel) sp.level();
		level.playSound(null, sp.blockPosition(), ok ? SoundEvents.SMITHING_TABLE_USE : SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.8f, ok ? 1.2f : 0.8f);
		level.sendParticles(ok ? ParticleTypes.ENCHANT : ParticleTypes.SMOKE, sp.getX(), sp.getY() + 1.2, sp.getZ(), 30, 0.4, 0.4, 0.4, 0.3);
	}

	public static void init() {
		net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.register((player, level, hand) -> {
			if (level.isClientSide() || hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
			ItemStack rune = sp.getMainHandItem();
			Material m = Materials.of(rune);
			if (!isRune(m)) return InteractionResult.PASS;
			if (sp.getOffhandItem().get(RpgItems.DATA) == null || (m != Material.RUNE_DE_PURIFICATION && ItemProfiles.natural(sp.getOffhandItem()).isEmpty())) {
				sp.sendOverlayMessage(Component.literal("Tiens l'équipement à forgemager en main gauche.").withStyle(ChatFormatting.GRAY));
				return InteractionResult.FAIL;
			}
			apply(sp, nearBench(sp));
			return InteractionResult.SUCCESS;
		});
	}

	private static String name(String key) {
		String l = ItemProfiles.label(key);
		if (l != null) return l;
		for (var s : com.carlostm2.rpgmod.rpg.Stat.values()) if (s.name().equals(key)) return s.displayName;
		for (var e : com.carlostm2.rpgmod.rpg.Element.values()) {
			if (key.equals(com.carlostm2.rpgmod.rpg.ElementStats.dmgKey(e))) return "% dégâts " + e.displayName;
			if (key.equals(com.carlostm2.rpgmod.rpg.ElementStats.ptsKey(e))) return " points " + e.displayName;
			if (key.equals(com.carlostm2.rpgmod.rpg.ElementStats.resKey(e))) return "% résistance " + e.displayName;
		}
		return key;
	}

	/** Rune de forgemagie ; null si l'objet n'a pas de lignes naturelles. Visible pour l'autotest. */
	public static String rune(ItemStack st, RandomSource r) {
		return rune(st, r, false);
	}

	public static String rune(ItemStack st, RandomSource r, boolean bench) {
		return rune(st, r, bench, 0);
	}

	public static String rune(ItemStack st, RandomSource r, boolean bench, int tier) {
		Map<String, int[]> nat = ItemProfiles.natural(st);
		RpgItemData d = st.get(RpgItems.DATA);
		if (nat.isEmpty() || d == null) return null;
		Map<String, Integer> aff = new HashMap<>(d.affixes());
		String low = null;
		double worst = 9;
		for (var e : nat.entrySet()) {
			int v = aff.getOrDefault(e.getKey(), 0), span = Math.max(1, e.getValue()[1] - e.getValue()[0]);
			double q = (v - e.getValue()[0]) / (double) span;
			if (q < worst) {
				worst = q;
				low = e.getKey();
			}
		}
		int[] rg = nat.get(low);
		int cur = aff.getOrDefault(low, 0);
		float roll = r.nextFloat();
		String msg;
		float[] od = odds(bench, tier);
		if (roll < od[0]) {
			int over = rg[1] + Math.max(1, rg[1] / 10);
			int nv = Math.max(cur, over);
			aff.put(low, nv);
			msg = "réussite critique ! " + name(low) + " " + cur + " → " + nv + " (au-delà du maximum)";
		} else if (roll < od[0] + od[1]) {
			int gain = 1 + r.nextInt(Math.max(1, (rg[1] - Math.min(cur, rg[1])) / 3 + 1));
			int nv = Math.max(cur, Math.min(rg[1] + Math.max(1, rg[1] / 10), cur + gain));
			aff.put(low, nv);
			msg = "réussite. " + name(low) + " " + cur + " → " + nv;
		} else {
			List<String> others = new ArrayList<>(aff.keySet());
			others.remove(low);
			others.removeIf(k -> aff.get(k) <= 0); // un malus ne sert pas de puits (il disparaîtrait)
			if (others.isEmpty()) return "Échec : la rune se brise sans effet.";
			String k = others.get(r.nextInt(others.size()));
			int v = aff.get(k), loss = Math.max(1, v / 8);
			aff.put(k, Math.max(0, v - loss));
			if (aff.get(k) == 0) aff.remove(k);
			msg = "Échec : " + name(k) + " perd " + loss + " (le puits).";
		}
		st.set(RpgItems.DATA, new RpgItemData(d.rarity(), d.level(), aff, d.set()));
		return msg;
	}

	public static boolean isRune(Material m) {
		return tier(m) >= 0 || m == Material.RUNE_EXOTIQUE || m == Material.RUNE_DE_PURIFICATION;
	}

	/** Chances de la rune de purification {malus effacé, malus réduit de moitié, échec}. */
	public static float[] purifyOdds(boolean bench) {
		return bench ? new float[]{0.35f, 0.45f, 0.20f} : new float[]{0.30f, 0.40f, 0.30f};
	}

	/** Le pire malus (ligne négative) de l'objet, ou null. */
	public static String worstMalus(ItemStack st) {
		RpgItemData d = st.get(RpgItems.DATA);
		if (d == null) return null;
		String worst = null;
		int min = 0;
		for (var e : d.affixes().entrySet()) {
			if (e.getValue() < min) {
				min = e.getValue();
				worst = e.getKey();
			}
		}
		return worst;
	}

	/**
	 * Rune de purification : vise le pire malus. Réussite critique : il disparaît ; réussite : il est divisé par deux ;
	 * échec : la rune se brise et la meilleure ligne élémentaire perd un huitième (le puits). Null s'il n'y a pas de malus.
	 */
	public static String purify(ItemStack st, RandomSource r, boolean bench) {
		RpgItemData d = st.get(RpgItems.DATA);
		String key = worstMalus(st);
		if (d == null || key == null) return null;
		Map<String, Integer> aff = new HashMap<>(d.affixes());
		int cur = aff.get(key);
		float[] od = purifyOdds(bench);
		float roll = r.nextFloat();
		String msg;
		if (roll < od[0]) {
			aff.remove(key);
			msg = "purification parfaite ! Le malus " + name(key) + " (" + cur + ") disparaît.";
		} else if (roll < od[0] + od[1]) {
			int nv = cur / 2;
			if (nv == 0) aff.remove(key);
			else aff.put(key, nv);
			msg = "réussite. " + name(key) + " " + cur + " → " + nv;
		} else {
			String best = null;
			int max = 0;
			for (var e : aff.entrySet()) {
				boolean elem = e.getKey().startsWith("DEG_") || e.getKey().startsWith("RES_");
				if (elem && e.getValue() > max) {
					max = e.getValue();
					best = e.getKey();
				}
			}
			if (best == null) return "Échec : la rune se brise sans effet.";
			int loss = Math.max(1, max / 8);
			aff.put(best, max - loss);
			msg = "Échec : " + name(best) + " perd " + loss + " (le puits).";
		}
		st.set(RpgItems.DATA, new RpgItemData(d.rarity(), d.level(), aff, d.set()));
		return msg;
	}

	/** Rune exotique ; null si l'objet n'a pas de lignes naturelles. */
	public static String exotic(ItemStack st, RandomSource r) {
		return exotic(st, r, false);
	}

	public static String exotic(ItemStack st, RandomSource r, boolean bench) {
		Map<String, int[]> nat = ItemProfiles.natural(st);
		RpgItemData d = st.get(RpgItems.DATA);
		if (nat.isEmpty() || d == null) return null;
		Map<String, Integer> aff = new HashMap<>(d.affixes());
		List<String> free = new ArrayList<>();
		for (String k : new String[]{ItemProfiles.CRITIQUE, ItemProfiles.RENVOI, ItemProfiles.PROSPECTION}) if (!aff.containsKey(k)) free.add(k);
		String msg;
		if (!free.isEmpty() && r.nextFloat() < exoticOdds(bench)) {
			String k = free.get(r.nextInt(free.size()));
			int[] rg = ItemProfiles.range(k, 0.3, 1, d.level(), d.rarityEnum());
			aff.put(k, rg[1]);
			msg = "exotique réussie ! +" + rg[1] + " " + name(k);
		} else {
			aff.replaceAll((k, v) -> v < 0 ? v : Math.max(1, (int) Math.round(v * 0.9)));
			msg = "Échec : toutes les lignes perdent 10 %.";
		}
		st.set(RpgItems.DATA, new RpgItemData(d.rarity(), d.level(), aff, d.set()));
		return msg;
	}
}
