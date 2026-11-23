package com.carlostm2.rpgmod.spell;

import com.carlostm2.rpgmod.rpg.RpgClass;

import java.util.ArrayList;
import java.util.List;

/** Sorts des niveaux 60 à 90, prévus pour la V2 : affichés dans l'arbre de sorts mais pas encore jouables. */
public final class FutureSpells {
	public record Entry(RpgClass clazz, int level, String name, String effect) {
	}

	private static final List<Entry> ALL = new ArrayList<>();

	static {
		add(RpgClass.GUERRIER, 60, "Brise-armure", "Réduit la défense de la cible de 30 % pendant 8 secondes");
		add(RpgClass.GUERRIER, 70, "Entaille", "Fait saigner la cible pendant 6 secondes");
		add(RpgClass.GUERRIER, 80, "Second souffle", "Rend 25 % des PV, long temps de recharge");
		add(RpgClass.GUERRIER, 90, "Lame d'onde", "Onde tranchante qui frappe jusqu'à 8 blocs");
		add(RpgClass.GARDIEN, 60, "Renvoi", "Renvoie 30 % des dégâts encaissés pendant 5 secondes");
		add(RpgClass.GARDIEN, 70, "Fortification", "Bouclier d'absorption égal à 20 % de ses PV max");
		add(RpgClass.GARDIEN, 80, "Bastion", "Zone de 4 blocs où les alliés prennent 25 % de dégâts en moins pendant 8 secondes");
		add(RpgClass.GARDIEN, 90, "Poussée", "Repousse les ennemis en cône devant lui");
		add(RpgClass.VOLEUR, 60, "Bombe fumigène", "Nuage qui aveugle les ennemis dans la zone pendant 5 secondes");
		add(RpgClass.VOLEUR, 70, "Marque mortelle", "La cible marquée prend 25 % de dégâts en plus de sa part pendant 8 secondes");
		add(RpgClass.VOLEUR, 80, "Vol à la tire", "Vole un bonus à un ennemi");
		add(RpgClass.VOLEUR, 90, "Danse des lames", "Enchaîne 5 coups très rapides sur une cible");
		add(RpgClass.MOINE, 60, "Chant de vigueur", "+15 % de vitesse pour les alliés proches pendant 10 secondes");
		add(RpgClass.MOINE, 70, "Points vitaux", "Frappe qui empêche la cible de lancer des sorts pendant 2 secondes");
		add(RpgClass.MOINE, 80, "Contre", "La prochaine attaque reçue est esquivée et renvoyée");
		add(RpgClass.MOINE, 90, "Coup du ki", "Projette une onde d'énergie jusqu'à 8 blocs");
		add(RpgClass.CHASSEUR, 60, "Flèche marquante", "La cible est visible à travers les murs et prend 15 % de dégâts en plus pendant 10 secondes");
		add(RpgClass.CHASSEUR, 80, "Flèche à fragmentation", "Explose en éclats à l'impact, sans casser de blocs");
		add(RpgClass.CHASSEUR, 90, "Tir de précision", "Un tir énorme qui ignore l'armure, avec un critique garanti");
		add(RpgClass.MAGE, 60, "Sceau de pesanteur", "Un sceau au sol qui ralentit les ennemis de 50 % pendant 5 secondes");
		add(RpgClass.MAGE, 70, "Mur arcanique", "Une barrière de 5 blocs de large qui bloque ennemis et projectiles pendant 5 secondes");
		add(RpgClass.MAGE, 80, "Surcharge", "Ses 3 prochains sorts font 40 % de dégâts en plus, mais coûtent 2 fois plus de mana et 3 % de ses PV max chacun");
		add(RpgClass.MAGE, 90, "Météore", "Un météore s'écrase sur une zone après un court délai");
		add(RpgClass.LANCIER, 60, "Harpon", "Accroche une cible et la tire vers lui");
		add(RpgClass.LANCIER, 70, "Fauchage", "Frappe les jambes et ralentit la cible de 60 % pendant 4 secondes");
		add(RpgClass.LANCIER, 80, "Pluie de javelots", "5 javelots s'abattent sur une zone");
		add(RpgClass.LANCIER, 90, "Transpercer", "Un coup énorme sur 10 blocs en ligne, qui traverse tout");
		add(RpgClass.FAUCHEUR, 60, "Terreur", "Les ennemis proches fuient de peur pendant 2 secondes");
		add(RpgClass.FAUCHEUR, 70, "Couperet", "Double les dégâts sur une cible sous 30 % de PV, et peut consommer ses âmes pour +5 % de dégâts par âme");
		add(RpgClass.FAUCHEUR, 80, "Linceul", "Spectral pendant 2 secondes : les attaques physiques le traversent");
		add(RpgClass.FAUCHEUR, 90, "Moisson", "Grand coup circulaire à 6 blocs, qui peut consommer ses âmes pour +10 % de dégâts par âme");
		add(RpgClass.INVOCATEUR, 60, "Essaim", "5 mini-esprits foncent sur la cible et explosent");
		add(RpgClass.INVOCATEUR, 70, "Sacrifice", "Fait exploser l'un de ses esprits, avec des dégâts de zone");
		add(RpgClass.INVOCATEUR, 80, "Esprit colosse", "Un gros esprit qui encaisse et provoque les ennemis pendant 15 secondes, compte pour 1 esprit");
		add(RpgClass.INVOCATEUR, 90, "Tornade d'esprits", "Une tornade d'énergie spirituelle tourne autour de lui pendant 6 secondes et frappe tout ce qui approche. C'est un sort d'attaque, pas une invocation");
		add(RpgClass.MECANICIEN, 60, "Turbo", "Ses tourelles tirent 50 % plus vite pendant 8 secondes");
		add(RpgClass.MECANICIEN, 70, "Filet", "Lance un filet qui immobilise la cible 2 secondes");
		add(RpgClass.MECANICIEN, 80, "Drone", "Un petit drone qui le suit et tire pendant 20 secondes, compte comme une tourelle");
		add(RpgClass.MECANICIEN, 90, "Obus", "Un tir de canon lourd qui explose en zone");
	}

	private FutureSpells() {
	}

	private static void add(RpgClass c, int level, String name, String effect) {
		ALL.add(new Entry(c, level, name, effect));
	}

	public static List<Entry> of(RpgClass c) {
		List<Entry> out = new ArrayList<>();
		for (Entry e : ALL) if (e.clazz() == c) out.add(e);
		return out;
	}
}
