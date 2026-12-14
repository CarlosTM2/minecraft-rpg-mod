package com.carlostm2.rpgmod.item;

import com.carlostm2.rpgmod.rpg.RpgClass;

/**
 * Types d'armes par classe. {@code damage} et {@code speed} suivent les conventions vanilla
 * (dégâts ajoutés au poing, vitesse ajoutée à 4 attaques/s), {@code reach} est la portée en plus.
 */
public enum WeaponKind {
	EPEE("epee", "Épée", RpgClass.GUERRIER, 5, -2.4, 0, true),
	KATANA("katana", "Katana", RpgClass.GUERRIER, 4, -2.0, 0, true),
	HACHE("hache_de_guerre", "Hache de guerre", RpgClass.GUERRIER, 7, -3.0, 0, true),
	MASSE("masse", "Masse", RpgClass.GARDIEN, 6, -3.0, 0, true),
	BOUCLIER("bouclier", "Bouclier", RpgClass.GARDIEN, 0, 0, 0, false),
	DAGUES("dagues", "Dagues", RpgClass.VOLEUR, 3, -1.6, 0, true),
	GANTELETS("gantelets", "Gantelets", RpgClass.MOINE, 3, -1.4, 0, true),
	BATON_COMBAT("baton_de_combat", "Bâton de combat", RpgClass.MOINE, 4, -2.4, 1, true),
	ARC("arc", "Arc", RpgClass.CHASSEUR, 0, 0, 0, false),
	ARBALETE("arbalete", "Arbalète", RpgClass.CHASSEUR, 0, 0, 0, false),
	BATON_MAGE("baton_de_mage", "Bâton de mage", RpgClass.MAGE, 2, -2.4, 0, true),
	GRIMOIRE("grimoire", "Grimoire", RpgClass.MAGE, 1, -2.4, 0, true),
	LANCE("lance", "Lance", RpgClass.LANCIER, 5, -2.6, 1, true),
	HALLEBARDE("hallebarde", "Hallebarde", RpgClass.LANCIER, 8, -3.1, 0.5, true),
	FAUX("faux", "Faux", RpgClass.FAUCHEUR, 6, -2.8, 1, true),
	ORBE("orbe", "Orbe", RpgClass.INVOCATEUR, 2, -2.4, 0, true),
	TOTEM("totem_invocateur", "Totem", RpgClass.INVOCATEUR, 2, -2.4, 0, true),
	PISTOLET("pistolet", "Pistolet à engrenages", RpgClass.MECANICIEN, 1, -2.4, 0, true),
	CLE_MARTEAU("cle_marteau", "Clé-marteau", RpgClass.MECANICIEN, 6, -2.8, 0, true),
	CLAYMORE("claymore", "Claymore", RpgClass.GUERRIER, 9, -3.2, 0.5, true),
	RAPIERE("rapiere", "Rapière", RpgClass.VOLEUR, 4, -1.5, 0.5, true),
	SCEPTRE("sceptre", "Sceptre", RpgClass.MAGE, 2, -2.2, 0, true),
	MARTEAU("marteau", "Marteau de guerre", RpgClass.GARDIEN, 8, -3.2, 0, true),
	TRIDENT("trident", "Trident", RpgClass.LANCIER, 6, -2.7, 1, true),
	FLEAU("fleau", "Fléau d'armes", RpgClass.GARDIEN, 7, -3.0, 0.5, true),
	CIMETERRE("cimeterre", "Cimeterre", RpgClass.VOLEUR, 5, -1.8, 0, true),
	KUSARIGAMA("kusarigama", "Kusarigama", RpgClass.FAUCHEUR, 4, -2.2, 2, true);

	public final String id;
	public final String displayName;
	public final RpgClass clazz;
	public final double damage;
	public final double speed;
	public final double reach;
	/** Objet du mod (sinon objet vanilla : arc, arbalète, bouclier). */
	public final boolean modItem;

	WeaponKind(String id, String displayName, RpgClass clazz, double damage, double speed, double reach, boolean modItem) {
		this.id = id;
		this.displayName = displayName;
		this.clazz = clazz;
		this.damage = damage;
		this.speed = speed;
		this.reach = reach;
		this.modItem = modItem;
	}
}
