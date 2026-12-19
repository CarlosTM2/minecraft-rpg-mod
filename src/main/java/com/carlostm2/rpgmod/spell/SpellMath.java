package com.carlostm2.rpgmod.spell;

import com.carlostm2.rpgmod.rpg.RpgClass;

import com.carlostm2.rpgmod.item.Gear;
import com.carlostm2.rpgmod.item.WeaponKind;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.rpg.RpgData;
import com.carlostm2.rpgmod.rpg.Stat;
import com.carlostm2.rpgmod.rpg.Stats;
import net.minecraft.world.entity.player.Player;

/** Calcul des dégâts des sorts, identique côté serveur et dans le menu. */
public final class SpellMath {
	private SpellMath() {
	}

	/** Bonus du niveau : +3 % par niveau. */
	public static float levelScale(Player p) {
		return 1f + 0.03f * (RpgAttachments.get(p).level() - 1);
	}

	/**
	 * Stat qui renforce les sorts, comme sur Dofus et Wynncraft : celle de ton élément principal (Terre = Force,
	 * Feu = Intelligence, Eau = Chance, Vent et Foudre = Agilité, Lumière = Sagesse, Ombre = Vitalité). Sans élément
	 * (avant le niveau 50) : Force pour les sorts physiques, Intelligence pour la magie.
	 */
	public static Stat spellStat(Player p, Spell s) {
		var el = com.carlostm2.rpgmod.rpg.RpgAttachments.element(p);
		if (el.isPresent()) return el.get().affinity;
		return s == null || s.magic() ? Stat.INTELLIGENCE : Stat.FORCE;
	}

	/** +1 % de dégâts des sorts par point de la stat de l'élément. */
	public static float statScale(Player p, Spell s) {
		var el = com.carlostm2.rpgmod.rpg.RpgAttachments.element(p);
		if (el.isPresent()) return com.carlostm2.rpgmod.rpg.ElementStats.scale(p, el.get());
		return 1f + 0.01f * Stats.total(p, spellStat(p, s));
	}

	/**
	 * Équilibrage des classes : multiplicateur des sorts pour ramener les kits dans la même fourchette de dégâts
	 * par seconde (voir tools/equilibrage_classes.py). Les classes de dégâts purs sont un peu freinées, le tank et
	 * les soutiens gardent moins de dégâts mais ont plus d'utilitaires.
	 */
	public static float classScale(RpgClass c) {
		if (c == null) return 1f;
		return switch (c) {
			case GUERRIER -> 1.0f;
			case GARDIEN -> 1.15f;
			case VOLEUR -> 1.25f;
			case MOINE -> 1.2f;
			case CHASSEUR -> 1.15f;
			case MAGE -> 0.9f;
			case LANCIER -> 0.9f;
			case FAUCHEUR -> 1.1f;
			case INVOCATEUR -> 1.0f;
			case MECANICIEN -> 0.95f;
			case SANS_CLASSE -> 1.0f;
		};
	}

	/** Bonus de l'arme tenue sur certains sorts. */
	public static float weaponBonus(Player p, Spell s) {
		if (s == null) return 1f;
		WeaponKind k = Gear.classWeapon(p);
		if (k == null) return 1f;
		return switch (k) {
			case BATON_MAGE -> s.magic() ? 1.15f : 1f;
			case SCEPTRE -> s.magic() ? 1.12f : 1f;
			case MARTEAU -> s.id().equals("gardien/coup_assommant") || s.id().equals("gardien/seisme") ? 1.3f : 1f;
			case CLAYMORE -> s.magic() ? 1f : 1.1f;
			case MASSE -> s.id().equals("gardien/coup_assommant") || s.id().equals("gardien/seisme") ? 1.25f : 1f;
			case CLE_MARTEAU -> s.id().equals("mecanicien/cle_a_molette") ? 1.5f : 1f;
			default -> 1f;
		};
	}

	/** Dégâts d'un coup du sort pour ce joueur (avant les bonus temporaires, critiques et l'armure de la cible). */
	public static float damage(Player p, Spell s, float mult) {
		if (s == null) return 0;
		float over = Effects.has(p, Fx.OVERCHARGE) ? 1.4f : 1f;
		if (com.carlostm2.rpgmod.item.Equipment.fullSet(p, com.carlostm2.rpgmod.item.ArmorSet.TEMPETE)) over *= 1.1f;
		over *= 1f + com.carlostm2.rpgmod.item.Equipment.setEffect(p, com.carlostm2.rpgmod.item.ArmorSet.Effect.SORTS) / 100f;
		over *= 1f + Math.min(60, com.carlostm2.rpgmod.item.ItemProfiles.spellBonus(p, com.carlostm2.rpgmod.item.ItemProfiles.SORT_DMG, s.id())) / 100f;
		if (com.carlostm2.rpgmod.item.Relics.has(p, com.carlostm2.rpgmod.item.Relics.Relic.PRISME_DES_SEPT)) over *= 1.15f;
		if (com.carlostm2.rpgmod.item.Relics.has(p, com.carlostm2.rpgmod.item.Relics.Relic.ESSENCE_PRIMORDIALE)) over *= 1.12f;
		return s.baseDamage() * mult * levelScale(p) * statScale(p, s) * weaponBonus(p, s) * classScale(s.clazz()) * com.carlostm2.rpgmod.rpg.Talents.spellDamage(p, s) * over;
	}

	public static boolean dealsDamage(Spell s) {
		return s != null && s.baseDamage() > 0;
	}

	public static RpgData data(Player p) {
		return RpgAttachments.get(p);
	}
}
