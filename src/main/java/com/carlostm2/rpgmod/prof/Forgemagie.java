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

	public static void init() {
		net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.register((player, level, hand) -> {
			if (level.isClientSide() || hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
			ItemStack rune = sp.getMainHandItem();
			Material m = Materials.of(rune);
			if (m != Material.RUNE_DE_FORGEMAGIE && m != Material.RUNE_EXOTIQUE) return InteractionResult.PASS;
			ItemStack target = sp.getOffhandItem();
			String res = m == Material.RUNE_DE_FORGEMAGIE ? rune(target, sp.getRandom()) : exotic(target, sp.getRandom());
			if (res == null) {
				sp.sendOverlayMessage(Component.literal("Tiens l'équipement à forgemager en main gauche.").withStyle(ChatFormatting.GRAY));
				return InteractionResult.FAIL;
			}
			if (!sp.isCreative()) rune.shrink(1);
			boolean ok = !res.startsWith("Échec");
			sp.sendSystemMessage(Component.literal("✦ Forgemagie : " + res).withStyle(ok ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.RED));
			((ServerLevel) level).playSound(null, sp.blockPosition(), ok ? SoundEvents.SMITHING_TABLE_USE : SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.8f, ok ? 1.2f : 0.8f);
			((ServerLevel) level).sendParticles(ok ? ParticleTypes.ENCHANT : ParticleTypes.SMOKE, sp.getX(), sp.getY() + 1.2, sp.getZ(), 30, 0.4, 0.4, 0.4, 0.3);
			return InteractionResult.SUCCESS;
		});
	}

	private static String name(String key) {
		String l = ItemProfiles.label(key);
		if (l != null) return l;
		for (var s : com.carlostm2.rpgmod.rpg.Stat.values()) if (s.name().equals(key)) return s.displayName;
		for (var e : com.carlostm2.rpgmod.rpg.Element.values()) {
			if (key.equals(com.carlostm2.rpgmod.rpg.ElementStats.dmgKey(e))) return "% dégâts " + e.displayName;
			if (key.equals(com.carlostm2.rpgmod.rpg.ElementStats.resKey(e))) return "% résistance " + e.displayName;
		}
		return key;
	}

	/** Rune de forgemagie ; null si l'objet n'a pas de lignes naturelles. Visible pour l'autotest. */
	public static String rune(ItemStack st, RandomSource r) {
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
		if (roll < 0.2f) {
			int over = rg[1] + Math.max(1, rg[1] / 10);
			int nv = Math.max(cur, over);
			aff.put(low, nv);
			msg = "réussite critique ! " + name(low) + " " + cur + " → " + nv + " (au-delà du maximum)";
		} else if (roll < 0.7f) {
			int gain = 1 + r.nextInt(Math.max(1, (rg[1] - Math.min(cur, rg[1])) / 3 + 1));
			int nv = Math.max(cur, Math.min(rg[1] + Math.max(1, rg[1] / 10), cur + gain));
			aff.put(low, nv);
			msg = "réussite. " + name(low) + " " + cur + " → " + nv;
		} else {
			List<String> others = new ArrayList<>(aff.keySet());
			others.remove(low);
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

	/** Rune exotique ; null si l'objet n'a pas de lignes naturelles. */
	public static String exotic(ItemStack st, RandomSource r) {
		Map<String, int[]> nat = ItemProfiles.natural(st);
		RpgItemData d = st.get(RpgItems.DATA);
		if (nat.isEmpty() || d == null) return null;
		Map<String, Integer> aff = new HashMap<>(d.affixes());
		List<String> free = new ArrayList<>();
		for (String k : new String[]{ItemProfiles.CRITIQUE, ItemProfiles.RENVOI, ItemProfiles.PROSPECTION}) if (!aff.containsKey(k)) free.add(k);
		String msg;
		if (!free.isEmpty() && r.nextFloat() < 0.25f) {
			String k = free.get(r.nextInt(free.size()));
			int[] rg = ItemProfiles.range(k, 0.3, 1, d.level(), d.rarityEnum());
			aff.put(k, rg[1]);
			msg = "exotique réussie ! +" + rg[1] + " " + name(k);
		} else {
			aff.replaceAll((k, v) -> Math.max(1, (int) Math.round(v * 0.9)));
			msg = "Échec : toutes les lignes perdent 10 %.";
		}
		st.set(RpgItems.DATA, new RpgItemData(d.rarity(), d.level(), aff, d.set()));
		return msg;
	}
}
