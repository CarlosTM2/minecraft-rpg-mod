package com.carlostm2.rpgmod.prof;

import java.util.ArrayList;
import java.util.List;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ToolMaterial;

/**
 * Outils de métier, à tous les niveaux : pioche (mineur), hache (bûcheron), faucille (fermier) et canne (pêcheur), en
 * six paliers. Tenus en main, ils augmentent les chances de récolte de matériaux du métier ; il faut le niveau du palier.
 */
public final class Tools {
	public enum Tier {
		FER("", " de fer", 1, 10, ToolMaterial.IRON), MITHRIL("_mithril", " en mithril", 20, 25, ToolMaterial.IRON),
		OBSIDIENNE("_obsidienne", " d'obsidienne", 40, 40, ToolMaterial.DIAMOND), DRACONIQUE("_draconique", " draconique", 70, 60, ToolMaterial.DIAMOND),
		CELESTE("_celeste", " céleste", 110, 85, ToolMaterial.NETHERITE), DIVIN("_divin", " divin", 160, 110, ToolMaterial.NETHERITE),
		// Palier ultime : seulement forgé (Forgeron 95), pas vendu.
		PRIMORDIAL("_primordial", " primordial", 190, 140, ToolMaterial.NETHERITE);

		public final String suffix, name;
		public final int level, bonus;
		final ToolMaterial material;

		Tier(String suffix, String name, int level, int bonus, ToolMaterial material) {
			this.suffix = suffix;
			this.name = name;
			this.level = level;
			this.bonus = bonus;
			this.material = material;
		}
	}

	public record Tool(Item item, Profession prof, Tier tier) {
	}

	public static final List<Tool> ALL = new ArrayList<>();

	private Tools() {
	}

	private static Item reg(String id, java.util.function.Function<Item.Properties, Item> f) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, RpgMod.id(id));
		return Registry.register(BuiltInRegistries.ITEM, key, f.apply(new Item.Properties().setId(key)));
	}

	public static void init() {
		for (Tier t : Tier.values()) {
			ALL.add(new Tool(reg("pioche_de_mineur" + t.suffix, p -> new Item(p.pickaxe(t.material, 1, -2.8f))), Profession.MINEUR, t));
			ALL.add(new Tool(reg("hache_de_bucheron" + t.suffix, p -> new Item(p.tool(t.material, net.minecraft.tags.BlockTags.MINEABLE_WITH_AXE, 5, -3.0f, 0))), Profession.BUCHERON, t));
			ALL.add(new Tool(reg("faucille" + t.suffix, p -> new Item(p.tool(t.material, net.minecraft.tags.BlockTags.MINEABLE_WITH_HOE, -2, -1.0f, 0))), Profession.FERMIER, t));
			ALL.add(new Tool(reg("canne_a_peche" + t.suffix, p -> new FishingRodItem(p.durability(64 + t.ordinal() * 200))), Profession.PECHEUR, t));
			// Herboriste : serpe tenue en main. Artisans : outil gardé dans l'inventaire pendant la fabrication.
			ALL.add(new Tool(reg("serpe_d_herboriste" + t.suffix, p -> new Item(p.tool(t.material, net.minecraft.tags.BlockTags.MINEABLE_WITH_HOE, -1, -1.5f, 0))), Profession.HERBORISTE, t));
			ALL.add(new Tool(reg("marteau_de_forgeron" + t.suffix, p -> new Item(p.stacksTo(1))), Profession.FORGERON, t));
			ALL.add(new Tool(reg("tenailles_d_armurier" + t.suffix, p -> new Item(p.stacksTo(1))), Profession.ARMURIER, t));
			ALL.add(new Tool(reg("loupe_de_joaillier" + t.suffix, p -> new Item(p.stacksTo(1))), Profession.JOAILLIER, t));
			ALL.add(new Tool(reg("alambic_d_alchimiste" + t.suffix, p -> new Item(p.stacksTo(1))), Profession.ALCHIMISTE, t));
			ALL.add(new Tool(reg("couteau_de_cuisinier" + t.suffix, p -> new Item(p.stacksTo(1))), Profession.CUISINIER, t));
		}
	}

	public static Tool of(ItemStack st) {
		for (Tool t : ALL) if (st.is(t.item)) return t;
		return null;
	}

	/** Bonus d'artisan : le meilleur outil du métier présent dans l'inventaire (au niveau du joueur). */
	public static double craftBonus(Player p, Profession prof) {
		int lv = RpgAttachments.get(p).level();
		double best = 0;
		var inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			Tool t = of(inv.getItem(i));
			if (t != null && t.prof == prof && lv >= t.tier.level) best = Math.max(best, t.tier.bonus / 100.0);
		}
		return best;
	}

	/** Bonus (en fraction) de l'outil de métier tenu en main, si le joueur a son niveau. */
	public static double bonus(Player p, Profession prof) {
		ItemStack st = p.getMainHandItem();
		for (Tool t : ALL)
			if (t.prof == prof && st.is(t.item)) return RpgAttachments.get(p).level() >= t.tier.level ? t.tier.bonus / 100.0 : 0;
		return 0;
	}
}
