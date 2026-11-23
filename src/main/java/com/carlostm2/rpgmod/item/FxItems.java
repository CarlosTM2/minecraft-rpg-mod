package com.carlostm2.rpgmod.item;

import com.carlostm2.rpgmod.RpgMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

/** Objets invisibles en jeu (pas dans l'inventaire) qui servent de modèles 3D aux sorts. */
public final class FxItems {
	public static Item ORBE_ARCANIQUE, ESPRIT, TOURELLE_BASE, TOURELLE_TETE, TOTEM_SOIN, TOTEM_ENTRAVE,
			TOTEM_ANCESTRAL, PIEGE, MINE, GRENADE, BALLE, LAME_GEANTE;

	private FxItems() {
	}

	private static Item reg(String name) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, RpgMod.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key)));
	}

	public static void init() {
		ORBE_ARCANIQUE = reg("fx_orbe_arcanique");
		ESPRIT = reg("fx_esprit");
		TOURELLE_BASE = reg("fx_tourelle_base");
		TOURELLE_TETE = reg("fx_tourelle_tete");
		TOTEM_SOIN = reg("fx_totem_soin");
		TOTEM_ENTRAVE = reg("fx_totem_entrave");
		TOTEM_ANCESTRAL = reg("fx_totem_ancestral");
		PIEGE = reg("fx_piege");
		MINE = reg("fx_mine");
		GRENADE = reg("fx_grenade");
		BALLE = reg("fx_balle");
		LAME_GEANTE = reg("fx_lame_geante");
	}
}
