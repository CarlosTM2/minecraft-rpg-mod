package com.carlostm2.rpgmod.rpg;

import com.carlostm2.rpgmod.item.Equipment;
import com.carlostm2.rpgmod.item.ItemRarity;
import com.carlostm2.rpgmod.item.RpgItemData;
import com.carlostm2.rpgmod.item.RpgItems;
import com.carlostm2.rpgmod.mob.Monsters;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * Dégâts et résistances élémentaires, façon Wynncraft : les équipements portent des bonus « DEG_FEU » (+% de
 * dégâts de feu) et « RES_EAU » (+% de résistance à l'eau). Les monstres ont un élément d'attaque et des
 * faiblesses/résistances par espèce.
 */
public final class ElementStats {
	private static final Map<EntityType<?>, Element> MOB_ATTACK = new HashMap<>();
	private static final Map<EntityType<?>, Map<Element, Integer>> MOB_RES = new HashMap<>();

	private ElementStats() {
	}

	public static String dmgKey(Element e) {
		return "DEG_" + e.name();
	}

	public static String resKey(Element e) {
		return "RES_" + e.name();
	}

	private static void mob(EntityType<?> t, Element attack, Object... res) {
		if (attack != null) MOB_ATTACK.put(t, attack);
		Map<Element, Integer> m = new EnumMap<>(Element.class);
		for (int i = 0; i + 1 < res.length; i += 2) m.put((Element) res[i], (Integer) res[i + 1]);
		MOB_RES.put(t, m);
	}

	public static void init() {
		mob(Monsters.GOULE_DES_MARAIS, Element.OMBRE, Element.LUMIERE, -40, Element.OMBRE, 40);
		mob(Monsters.BRIGAND_DES_STEPPES, null, Element.TERRE, 15);
		mob(Monsters.ARAIGNEE_TISSEUSE, Element.OMBRE, Element.LUMIERE, -25, Element.OMBRE, 25);
		mob(Monsters.CHAMPIGNON_EXPLOSIF, Element.FEU, Element.FEU, 30, Element.VENT, -25);
		mob(Monsters.RODEUR_DE_JUNGLE, Element.VENT, Element.VENT, 25, Element.FOUDRE, -25);
		mob(Monsters.ARCHER_SYLVESTRE, Element.VENT, Element.VENT, 30, Element.FEU, -25);
		mob(Monsters.ANCIEN_FORET_SOMBRE, Element.TERRE, Element.TERRE, 40, Element.FEU, -40);
		mob(Monsters.MOMIE_DES_SABLES, Element.TERRE, Element.TERRE, 30, Element.EAU, -30, Element.FEU, -15);
		mob(Monsters.SPECTRE_DE_GIVRE, Element.EAU, Element.EAU, 50, Element.FEU, -40, Element.LUMIERE, -20);
		mob(Monsters.YETI, Element.EAU, Element.EAU, 40, Element.FEU, -30);
		mob(Monsters.ROI_DES_GOULES, Element.OMBRE, Element.LUMIERE, -40, Element.OMBRE, 50);
		mob(Monsters.COLOSSE_DE_LA_FORET, Element.TERRE, Element.TERRE, 50, Element.FEU, -40);
		mob(Monsters.YETI_ALPHA, Element.EAU, Element.EAU, 50, Element.FEU, -35);
		mob(Monsters.GARDIEN_DES_SABLES, Element.TERRE, Element.TERRE, 40, Element.EAU, -35);
		mob(Monsters.HERAUT_DU_NEANT, Element.OMBRE, Element.OMBRE, 60, Element.LUMIERE, -45, Element.FOUDRE, -15);
		mob(Monsters.CHEVALIER_DECHU, null, Element.LUMIERE, -20, Element.TERRE, 20);
		mob(Monsters.SORCIERE_DES_MARAIS, Element.OMBRE, Element.EAU, 20, Element.FEU, -20);
		mob(Monsters.VASE_TOXIQUE, Element.EAU, Element.EAU, 30, Element.FOUDRE, -35);
		mob(Monsters.ARAIGNEE_DES_CAVERNES, Element.OMBRE, Element.OMBRE, 25, Element.LUMIERE, -30);
		mob(Monsters.ESPRIT_DE_BRAISE, Element.FEU, Element.FEU, 60, Element.EAU, -50);
		mob(Monsters.BETE_DES_BADLANDS, Element.TERRE, Element.TERRE, 35, Element.VENT, -25);
		mob(Monsters.CULTISTE_DU_NEANT, Element.OMBRE, Element.OMBRE, 50, Element.LUMIERE, -40);
		mob(EntityTypes.ZOMBIE, null, Element.LUMIERE, -25);
		mob(EntityTypes.SKELETON, null, Element.LUMIERE, -25, Element.VENT, 10);
		mob(EntityTypes.CREEPER, Element.FEU, Element.FOUDRE, -30);
		mob(EntityTypes.SPIDER, null, Element.LUMIERE, -15);
		mob(EntityTypes.BLAZE, Element.FEU, Element.FEU, 60, Element.EAU, -50);
		mob(EntityTypes.ENDERMAN, Element.OMBRE, Element.OMBRE, 30, Element.EAU, -40);
	}

	public static Element mobAttack(EntityType<?> t) {
		return MOB_ATTACK.get(t);
	}

	/** Résistance d'une espèce (négatif = faiblesse). */
	public static int mobRes(EntityType<?> t, Element e) {
		Map<Element, Integer> m = MOB_RES.get(t);
		return m == null ? 0 : m.getOrDefault(e, 0);
	}

	public static Map<Element, Integer> mobResAll(EntityType<?> t) {
		return MOB_RES.getOrDefault(t, Map.of());
	}

	/** Total d'une ligne d'équipement (critique, renvoi, prospection…) sur les pièces portées. */
	public static int gear(Player p, String key) {
		return sum(p, key);
	}

	private static int sum(Player p, String key) {
		int lvl = RpgAttachments.get(p).level();
		int total = 0;
		for (EquipmentSlot s : Equipment.ARMOR_SLOTS) total += of(p.getItemBySlot(s), key, lvl);
		for (ItemStack j : Equipment.jewels(p).slots()) total += of(j, key, lvl);
		total += of(p.getMainHandItem(), key, lvl);
		return total;
	}

	private static int of(ItemStack st, String key, int playerLevel) {
		if (st.isEmpty()) return 0;
		RpgItemData d = st.get(RpgItems.DATA);
		if (d == null || d.level() > playerLevel) return 0;
		return d.affixes().getOrDefault(key, 0);
	}

	public static int damage(Player p, Element e) {
		return sum(p, dmgKey(e)) + setBonus(p, e, true);
	}

	/** Panoplies élémentaires portées (4 pièces) : bonus dans leur élément, malus contre l'élément qui le bat. */
	public static int setBonus(Player p, Element e, boolean dmg) {
		int v = 0;
		for (var s : com.carlostm2.rpgmod.item.ArmorSet.values()) {
			Element se = s.element();
			if (se == null || !com.carlostm2.rpgmod.item.Equipment.fullSet(p, s)) continue;
			if (dmg && se == e) v += com.carlostm2.rpgmod.item.ArmorSet.ELEM_DMG;
			if (!dmg && se == e) v += com.carlostm2.rpgmod.item.ArmorSet.ELEM_RES;
			if (!dmg && se.counter() == e) v += com.carlostm2.rpgmod.item.ArmorSet.ELEM_MALUS;
		}
		return v;
	}

	/**
	 * Élément de prédilection de chaque classe. On reste libre de choisir un autre élément au niveau 50 ; choisir
	 * celui de sa classe donne l'« harmonie de classe » : +10 % de dégâts dans cet élément.
	 */
	public static Element classElement(RpgClass c) {
		if (c == null) return null;
		return switch (c) {
			case GUERRIER -> Element.TERRE;
			case GARDIEN -> Element.LUMIERE;
			case VOLEUR -> Element.OMBRE;
			case MOINE -> Element.VENT;
			case CHASSEUR -> Element.EAU;
			case MAGE -> Element.FEU;
			case LANCIER -> Element.FOUDRE;
			case FAUCHEUR -> Element.OMBRE;
			case INVOCATEUR -> Element.LUMIERE;
			case MECANICIEN -> Element.FOUDRE;
		};
	}

	public static final float CLASS_HARMONY = 1.10f;

	/** Multiplicateur d'harmonie de classe pour un coup de l'élément {@code el}. */
	public static float harmony(Player p, Element el) {
		Element own = RpgAttachments.element(p).orElse(null);
		return own != null && own == el && own == classElement(RpgAttachments.get(p).clazz().orElse(null)) ? CLASS_HARMONY : 1f;
	}

	/** Les deux éléments actifs d'un joueur : celui de ses sorts et celui de son arme (null si aucun ou identique). */
	public static Element[] active(Player p) {
		Element spells = RpgAttachments.element(p).orElse(null);
		Element weapon = weaponElement(p.getMainHandItem());
		return new Element[]{spells, weapon == spells ? null : weapon};
	}

	/** % de dégâts venant de la stat liée à l'élément (Terre = Force, Feu = Intelligence…), plafonné à +75 %. */
	public static int affinity(Player p, Element e) {
		if (e == null) return 0;
		return Math.min(75, Math.round(Element.PER_STAT * Stats.total(p, e.affinity)));
	}

	/** Élément « de nature » d'une créature : son attaque, sinon sa plus forte résistance (au moins 15 %). */
	public static Element mobElement(EntityType<?> t) {
		Element a = MOB_ATTACK.get(t);
		if (a != null) return a;
		Element best = null;
		int max = 14;
		for (var en : MOB_RES.getOrDefault(t, Map.of()).entrySet()) {
			if (en.getValue() > max) {
				max = en.getValue();
				best = en.getKey();
			}
		}
		return best;
	}

	/** Élément d'une cible : celui choisi par un joueur, ou la nature d'un monstre. */
	public static Element elementOf(net.minecraft.world.entity.LivingEntity e) {
		if (e instanceof Player pl) return RpgAttachments.element(pl).orElse(null);
		// L'Avatar change d'élément à chaque phase : il faut changer d'angle d'attaque avec lui.
		if (e instanceof com.carlostm2.rpgmod.mob.Bosses.AvatarDesElements av) return av.element();
		var aura = RpgAttachments.aura(e);
		if (aura.isPresent()) return aura.get();
		return mobElement(e.getType());
	}

	/** Aura d'un donjon élémentaire : +40 % contre son élément, -30 % contre l'élément qui le bat. */
	public static final int AURA_RES = 40, AURA_WEAK = -30;

	/** Élément des attaques d'une créature : son aura, sinon celui de son espèce. */
	public static Element attackOf(net.minecraft.world.entity.LivingEntity e) {
		return RpgAttachments.aura(e).orElseGet(() -> mobAttack(e.getType()));
	}

	/** Résistance d'une créature à un élément : son aura remplace la table de l'espèce. */
	public static int resOf(net.minecraft.world.entity.LivingEntity e, Element el) {
		var aura = RpgAttachments.aura(e);
		if (aura.isEmpty()) return mobRes(e.getType(), el);
		if (aura.get() == el) return AURA_RES;
		if (aura.get().counter() == el) return AURA_WEAK;
		return 0;
	}

	public static Map<Element, Integer> resAllOf(net.minecraft.world.entity.LivingEntity e) {
		var aura = RpgAttachments.aura(e);
		if (aura.isEmpty()) return mobResAll(e.getType());
		Map<Element, Integer> m = new java.util.EnumMap<>(Element.class);
		m.put(aura.get(), AURA_RES);
		m.put(aura.get().counter(), AURA_WEAK);
		return m;
	}

	/** Résistance totale : équipement (bonus et malus) + élément choisi (+15 % à soi, -10 % contre son contre). */
	public static int resist(Player p, Element e) {
		return sum(p, resKey(e)) + innate(p, e) + setBonus(p, e, false);
	}

	/** Part de la résistance qui vient de l'élément choisi. */
	public static int innate(Player p, Element e) {
		Element own = RpgAttachments.element(p).orElse(null);
		if (own == null || e == null) return 0;
		if (own == e) return Element.OWN_RES;
		if (own.counter() == e) return Element.COUNTER_RES;
		return 0;
	}

	/** Élément d'une arme : son plus gros bonus de dégâts élémentaires. */
	public static Element weaponElement(ItemStack st) {
		RpgItemData d = st.get(RpgItems.DATA);
		if (d == null) return null;
		Element best = null;
		int v = 0;
		for (Element e : Element.values()) {
			int x = d.affixes().getOrDefault(dmgKey(e), 0);
			if (x > v) {
				v = x;
				best = e;
			}
		}
		return best;
	}

	/** Ajoute des bonus élémentaires tirés au hasard. {@code dmgChance}, {@code resChance} : probabilités. */
	public static void roll(Map<String, Integer> affixes, int level, ItemRarity rarity, RandomSource r, float dmgChance, float resChance) {
		if (r == null) return;
		Element[] els = Element.values();
		float boost = rarity.ordinal() * 0.08f;
		if (r.nextFloat() < dmgChance + boost) {
			Element el = els[r.nextInt(els.length)];
			int v = Math.max(2, Math.round((5 + level / 5f) * rarity.power * (0.7f + r.nextFloat() * 0.6f)));
			// Façon Wynncraft : un objet très marqué par un élément devient vulnérable à l'élément qui le bat,
			// en échange d'un bonus plus fort.
			if (r.nextFloat() < MALUS_CHANCE) {
				v = Math.round(v * 1.3f);
				affixes.merge(resKey(el.counter()), -Math.max(2, Math.round(v * 0.6f)), Integer::sum);
			}
			affixes.merge(dmgKey(el), v, Integer::sum);
		}
		if (r.nextFloat() < resChance + boost) {
			Element el = els[r.nextInt(els.length)];
			int v = Math.max(2, Math.round((4 + level / 6f) * rarity.power * (0.7f + r.nextFloat() * 0.6f)));
			if (r.nextFloat() < MALUS_CHANCE) {
				v = Math.round(v * 1.3f);
				affixes.merge(resKey(el.counter()), -Math.max(2, Math.round(v * 0.7f)), Integer::sum);
			}
			affixes.merge(resKey(el), v, Integer::sum);
		}
		affixes.values().removeIf(x -> x == 0);
	}

	/** Chance qu'une ligne élémentaire vienne avec un malus (et un bonus plus fort). */
	public static final float MALUS_CHANCE = 0.4f;
}
