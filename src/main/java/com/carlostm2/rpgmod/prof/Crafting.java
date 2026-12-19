package com.carlostm2.rpgmod.prof;

import com.carlostm2.rpgmod.item.ItemRarity;
import com.carlostm2.rpgmod.item.RpgItemData;
import com.carlostm2.rpgmod.item.RpgItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Fabrication côté serveur : vérifie le niveau de métier, l'atelier, les ingrédients, puis crée l'objet. */
public final class Crafting {
	private Crafting() {
	}

	public static int count(Player p, Item item) {
		Inventory inv = p.getInventory();
		int n = 0;
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack st = inv.getItem(i);
			if (st.is(item)) n += st.getCount();
		}
		return n;
	}

	public static boolean nearStation(Player p, Profession prof) {
		if (prof.station == null) return true;
		Level level = p.level();
		BlockPos c = p.blockPosition();
		for (BlockPos pos : BlockPos.betweenClosed(c.offset(-4, -2, -4), c.offset(4, 3, 4))) {
			BlockState s = level.getBlockState(pos);
			if (prof.station == Blocks.ANVIL ? s.is(BlockTags.ANVIL) : s.is(prof.station)) return true;
		}
		return false;
	}

	public static boolean hasAll(Player p, Recipe r) {
		for (Recipe.Ingredient in : r.ingredients()) if (count(p, in.item()) < in.count()) return false;
		return true;
	}

	public static void craft(ServerPlayer p, String id) {
		Recipe r = Recipes.get(id);
		if (r == null) return;
		if (Professions.level(p, r.profession()) < r.professionLevel()) {
			fail(p, r.profession().displayName + " niveau " + r.professionLevel() + " requis.");
			return;
		}
		if ("lanterne_de_mineur".equals(r.id()) && com.carlostm2.rpgmod.title.Titles.data(p).counter("plan_lanterne") == 0) {
			fail(p, "Plan verrouillé. Provenance : coffre du boss de la Mine abandonnée (donjon). Termine-la pour l'apprendre.");
			return;
		}
		int cap = com.carlostm2.rpgmod.kingdom.CityProgress.unlockedFor(p.level().getServer(), com.carlostm2.rpgmod.kingdom.Growth.Plot.ATELIER);
		if (r.itemLevel() > cap) {
			fail(p, "Les ateliers des villes n'ont débloqué que les fabrications jusqu'au niveau " + cap + " : améliore l'atelier d'une ville.");
			return;
		}
		if (!nearStation(p, r.profession())) {
			fail(p, "Il faut être près de l'atelier : " + r.profession().hint + ".");
			return;
		}
		if (!hasAll(p, r)) {
			// Liste précise : quoi, combien (pour pouvoir le récolter soi-même ou l'acheter à un autre artisan).
			StringBuilder sb = new StringBuilder("Il manque : ");
			boolean first = true;
			for (Recipe.Ingredient in : r.ingredients()) {
				int have = count(p, in.item());
				if (have >= in.count()) continue;
				sb.append(first ? "" : ", ").append(in.count() - have).append(" × ")
						.append(net.minecraft.network.chat.Component.translatable(in.item().getDescriptionId()).getString());
				first = false;
			}
			fail(p, sb.append(".").toString());
			return;
		}
		Inventory inv = p.getInventory();
		for (Recipe.Ingredient in : r.ingredients()) {
			int left = in.count();
			for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
				ItemStack st = inv.getItem(i);
				if (!st.is(in.item())) continue;
				int take = Math.min(left, st.getCount());
				st.shrink(take);
				left -= take;
			}
		}
		ItemStack out = r.result().make(p, p.getRandom());
		// Chef-d'œuvre (maîtrise / 2) : toutes les lignes de l'objet +15 %.
		boolean masterwork = false;
		RpgItemData md = out.get(RpgItems.DATA);
		if (md != null && !md.affixes().isEmpty() && p.getRandom().nextDouble() < Professions.mastery(p, r.profession()) / 2 + Tools.craftBonus(p, r.profession()) * 0.08) {
			java.util.Map<String, Integer> boosted = new java.util.HashMap<>();
			md.affixes().forEach((k, v) -> boosted.put(k, v > 0 ? (int) Math.ceil(v * 1.15) : v));
			out.set(RpgItems.DATA, new RpgItemData(md.rarity(), md.level(), boosted, md.set()));
			out.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, out.getHoverName().copy().append(Component.literal(" ✦").withStyle(ChatFormatting.GOLD)));
			masterwork = true;
			com.carlostm2.rpgmod.title.Titles.count(p, "chefs_d_oeuvre", 1);
		}
		Component name = out.getHoverName();
		if (!inv.add(out) && !out.isEmpty()) p.spawnAtLocation(p.level(), out);
		// Première fabrication d'une recette : XP ×3 (découverte).
		boolean first = com.carlostm2.rpgmod.title.Titles.counter(p, "recette_" + r.id()) == 0;
		com.carlostm2.rpgmod.title.Titles.count(p, "recette_" + r.id(), 1);
		if (first) {
			com.carlostm2.rpgmod.title.Titles.count(p, "recettes_decouvertes", 1);
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✎ Nouvelle recette maîtrisée : " + r.name() + " (XP ×3).").withStyle(ChatFormatting.AQUA));
		}
		Professions.addXp(p, r.profession(), (int) Math.round((25 + r.itemLevel() * 3) * (first ? 3 : 1) * (1 + Tools.craftBonus(p, r.profession()) / 2)));
		com.carlostm2.rpgmod.title.Titles.count(p, "crafts", 1);
		RpgItemData data = out.get(RpgItems.DATA);
		ItemRarity rarity = data == null ? null : data.rarityEnum();
		if (masterwork) com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✦ Chef-d'œuvre ! Toutes les lignes +15 %.").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Fabriqué : ").withStyle(ChatFormatting.GRAY).append(name)
				.append(rarity == null ? Component.empty() : Component.literal(" (" + rarity.displayName + ")").withStyle(s -> s.withColor(rarity.color))));
		p.level().playSound(null, p.blockPosition(), r.profession() == Profession.ALCHIMISTE
				? SoundEvents.BREWING_STAND_BREW : SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.8f, 1.1f);
		p.level().sendParticles(net.minecraft.core.particles.ParticleTypes.ENCHANT, p.getX(), p.getY() + 1.2, p.getZ(), 30, 0.6, 0.6, 0.6, 0.5);
	}

	private static void fail(ServerPlayer p, String msg) {
		p.sendOverlayMessage(Component.literal(msg).withStyle(ChatFormatting.RED));
	}
}
