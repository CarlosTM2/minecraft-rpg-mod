package com.carlostm2.rpgmod.quest;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.dungeon.Dungeons;
import com.carlostm2.rpgmod.item.Economy;
import com.carlostm2.rpgmod.item.Equipment;
import com.carlostm2.rpgmod.item.ItemRarity;
import com.carlostm2.rpgmod.item.Material;
import com.carlostm2.rpgmod.item.Materials;
import com.carlostm2.rpgmod.item.Shop;
import com.carlostm2.rpgmod.mob.Bosses;
import com.carlostm2.rpgmod.mob.Monsters;
import com.carlostm2.rpgmod.prof.Crafting;
import com.carlostm2.rpgmod.prof.Recipes;
import com.carlostm2.rpgmod.rpg.Progression;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.world.MobLevels;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * L'histoire d'Aldoria et les quêtes. Le Cœur d'Aldoria, cristal qui tenait le monde en équilibre, a éclaté
 * en sept éclats élémentaires quand le Néant a tenté de s'en emparer. La Flétrissure qui en suinte rend les
 * monstres plus forts à mesure qu'on s'éloigne des villages. Les Éveillés (les joueurs) canalisent les
 * éléments et partent reprendre les éclats aux gardiens corrompus.
 */
public final class Quests {
	public static final AttachmentType<QuestData> DATA = AttachmentRegistry.create(RpgMod.id("quetes"), b -> b
			.persistent(QuestData.CODEC)
			.initializer(() -> QuestData.EMPTY)
			.copyOnDeath()
			.syncWith(QuestData.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

	private static final Map<String, Quest> ALL = new LinkedHashMap<>();

	private Quests() {
	}

	public static List<Quest> all() {
		return List.copyOf(ALL.values());
	}

	public static Quest get(String id) {
		return ALL.get(id);
	}

	public static QuestData data(Player p) {
		return ((AttachmentTarget) p).getAttachedOrCreate(DATA);
	}

	private static void set(Player p, QuestData d) {
		((AttachmentTarget) p).setAttached(DATA, d);
	}

	// ------------------------------------------------------------------ filtres de victimes

		/** Donjons dont une clé de quête a été donnée et pas encore utilisée. */
	public static final net.fabricmc.fabric.api.attachment.v1.AttachmentType<java.util.List<String>> QUEST_KEYS =
			net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry.create(com.carlostm2.rpgmod.RpgMod.id("cles_de_quete"),
					b -> b.persistent(com.mojang.serialization.Codec.STRING.listOf()).initializer(java.util.ArrayList::new).copyOnDeath());

	public static java.util.List<String> questKeys(Player p) {
		return ((net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) p).getAttachedOrElse(QUEST_KEYS, java.util.List.of());
	}

	/** Une clé de ce donjon vient d'être utilisée : la quête pourra en redonner une. */
	public static void keyUsed(Player p, String dungeon) {
		java.util.List<String> k = new java.util.ArrayList<>(questKeys(p));
		if (k.remove(dungeon)) ((net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) p).setAttached(QUEST_KEYS, k);
	}

	@SafeVarargs
	private static Predicate<LivingEntity> types(EntityType<?>... types) {
		Set<EntityType<?>> s = Set.of(types);
		return e -> s.contains(e.getType());
	}

	private static Predicate<LivingEntity> anyMonster(int minLevel) {
		return e -> e instanceof Enemy && MobLevels.get(e) >= minLevel;
	}

	private static final Predicate<LivingEntity> BOSS = e -> e instanceof Bosses.Boss || e.entityTags().contains(Dungeons.ELITE_TAG);

	private static Supplier<Item> mat(Material m) {
		return () -> Materials.item(m);
	}

	private static void q(String id, String title, boolean main, int chapter, int level, String prereq, String giver,
						  String intro, String done, List<Quest.Objective> obj, int xp, int copper, Supplier<ItemStack> reward, String rewardText) {
		ALL.put(id, new Quest(id, title, main, chapter, level, prereq, giver, intro, done, obj, xp, copper, reward, rewardText));
	}

	public static void init() {
		// ============================================================ Histoire principale
		q("main_1", "L'Éveil", true, 1, 1, null, "Maëlis, l'Ancienne du village",
				"« Tu as senti l'appel, n'est-ce pas ? Les éléments répondent à ta main. Il y a des siècles, le Cœur d'Aldoria "
						+ "tenait ce monde en équilibre. Le Néant a voulu s'en emparer et le Cœur a éclaté en sept éclats. Depuis, la "
						+ "Flétrissure suinte de la terre et les bêtes deviennent folles. Montre-moi ce que vaut un Éveillé : "
						+ "repousse les monstres qui rôdent autour du village. »",
				"« Bien. Tu as la force… Il te faudra aussi de la patience. Reviens me voir quand tu seras prêt. »",
				List.of(Quest.Objective.kill("Tuer des monstres", 5, anyMonster(0))),
				90, 50, () -> new ItemStack(Recipes.POTIONS.get(0), 3), "3 Potions de soin mineures");
		q("main_2", "La Flétrissure", true, 1, 5, "main_1", "Maëlis, l'Ancienne du village",
				"« Les morts ne restent plus dans leurs tombes, et les araignées tissent des toiles noires. C'est la Flétrissure. "
						+ "Rapporte-moi de leur soie : je veux comprendre ce qui les ronge. »",
				"« Cette soie est imprégnée d'ombre… Les marais. C'est de là que vient la corruption. Prends cette clé : elle "
						+ "ouvre la Crypte des marais, où dort un roi qui n'aurait jamais dû se relever. »",
				List.of(Quest.Objective.kill("Tuer des zombies ou des goules", 8, types(EntityTypes.ZOMBIE, Monsters.GOULE_DES_MARAIS)),
						Quest.Objective.collect("Rapporter de la Soie tisseuse", 3, mat(Material.SOIE_TISSEUSE))),
				400, 120, () -> Dungeons.keyStack("crypte_des_marais"), "Clé : Crypte des marais");
		q("main_3", "Le Roi sous les marais", true, 1, 15, "main_2", "Maëlis, l'Ancienne du village",
				"« Le Roi des goules garde le premier éclat, l'Éclat d'Ombre. Sa couronne s'en nourrit. Descends dans la "
						+ "crypte, traverse ses salles, et brise son règne. Emmène des amis si tu le peux. »",
				"« Tu l'as fait ! L'Éclat d'Ombre pulse dans ta main… Mais il est fendu : quelqu'un en a déjà arraché un "
						+ "morceau. Des marchands parlent de brigands qui vendent d'étranges pierres dans les steppes. »",
				List.of(Quest.Objective.dungeon("Terminer la Crypte des marais", "crypte_des_marais")),
				1500, 600, () -> new ItemStack(Materials.item(Material.CRISTAL_ELEMENTAIRE)), "Cristal élémentaire");
		q("main_4", "Pierres volées", true, 2, 22, "main_3", "Un marchand des steppes",
				"« Les brigands ? Ils ont pillé une caravane et emporté des pierres qui brillaient comme ton éclat. "
						+ "Depuis, ils sont plus forts, plus nombreux. Prends-leur leurs insignes, qu'on sache qui commande. »",
				"« Ces insignes portent la marque d'un chef : Varek le Borgne. Son repaire est caché dans les collines. "
						+ "Voici de quoi y entrer. »",
				List.of(Quest.Objective.kill("Tuer des brigands des steppes", 10, types(Monsters.BRIGAND_DES_STEPPES)),
						Quest.Objective.collect("Rapporter des Insignes de brigand", 3, mat(Material.INSIGNE_DE_BRIGAND))),
				2500, 1000, () -> Dungeons.keyStack("repaire_des_brigands"), "Clé : Repaire des brigands");
		q("main_5", "Varek le Borgne", true, 2, 28, "main_4", "Un marchand des steppes",
				"« Varek garde le fragment d'éclat dans son repaire. Il dit qu'une voix lui parle la nuit, une voix qui "
						+ "vient d'en dessous. Reprends-lui ce qu'il a volé. »",
				"« Le fragment… Il vibre quand tu l'approches de ton Éclat d'Ombre. Ils se cherchent. Les vieux contes disent "
						+ "que l'Éclat de Terre dort dans la forêt sombre, au pied d'un arbre plus vieux que les montagnes. »",
				List.of(Quest.Objective.dungeon("Terminer le Repaire des brigands", "repaire_des_brigands")),
				5000, 2000, () -> new ItemStack(Recipes.POTIONS.get(2), 2), "2 Élixirs de force");
		q("main_6", "La Forêt qui pleure", true, 3, 40, "main_5", "Sylve, la gardienne des bois",
				"« La forêt pleure de la sève noire. Les rôdeurs sont devenus enragés et les Anciens, nos protecteurs, se "
						+ "retournent contre nous. Calme les rôdeurs et rapporte-moi l'écorce d'un Ancien : je lirai la Flétrissure dedans. »",
				"« L'écorce dit la vérité : l'Éclat de Terre est tombé dans les racines du plus vieil Ancien. Il est devenu un "
						+ "colosse. Voici la clé des Racines. »",
				List.of(Quest.Objective.kill("Tuer des rôdeurs de jungle", 8, types(Monsters.RODEUR_DE_JUNGLE)),
						Quest.Objective.collect("Rapporter de l'Écorce ancienne", 2, mat(Material.ECORCE_ANCIENNE))),
				9000, 3000, () -> Dungeons.keyStack("racines_de_l_ancien"), "Clé : Racines de l'Ancien");
		q("main_7", "Les Racines de l'Ancien", true, 3, 45, "main_6", "Sylve, la gardienne des bois",
				"« Le Colosse de la forêt ne te reconnaîtra pas. Pour lui tu n'es qu'un parasite. Descends dans les racines, "
						+ "et libère l'Éclat de Terre. »",
				"« La forêt respire à nouveau… Merci. Quand tu auras atteint ta pleine puissance, choisis ton élément : les "
						+ "éclats que tu portes t'y aideront. Le prochain se trouve sous les sables, dans un tombeau sans nom. »",
				List.of(Quest.Objective.dungeon("Terminer les Racines de l'Ancien", "racines_de_l_ancien")),
				20000, 6000, () -> Equipment.createSetJewel(com.carlostm2.rpgmod.item.ArmorSet.SAGE, 0, 50, ItemRarity.EPIQUE, null),
				"Collier du Sage (épique)");
		q("main_8", "Les Sables oubliés", true, 4, 60, "main_7", "Nour, l'archiviste du désert",
				"« Les momies se lèvent par centaines. Elles portent des amulettes gravées du même symbole que tes éclats. "
						+ "Rapporte-m'en, je déchiffrerai le chemin du tombeau. »",
				"« Le symbole est une carte ! Le tombeau est là, sous la grande dune. Son gardien a juré de protéger l'Éclat de "
						+ "Feu jusqu'à la fin des temps… et la Flétrissure l'a rendu fou. »",
				List.of(Quest.Objective.kill("Tuer des momies des sables", 12, types(Monsters.MOMIE_DES_SABLES)),
						Quest.Objective.collect("Rapporter des Amulettes des sables", 2, mat(Material.AMULETTE_DES_SABLES))),
				40000, 12000, () -> Dungeons.keyStack("tombeau_des_sables"), "Clé : Tombeau des sables");
		q("main_9", "Le Tombeau sans nom", true, 4, 65, "main_8", "Nour, l'archiviste du désert",
				"« Le Gardien des sables ne dort jamais. Il commande au vent et aux morts. Reprends l'Éclat de Feu. »",
				"« Trois éclats… Tu deviens une légende, Éveillé. Les montagnes du nord grondent : le Yéti alpha s'est "
						+ "installé dans un glacier qui hurle la nuit. Ce n'est pas un hasard. »",
				List.of(Quest.Objective.dungeon("Terminer le Tombeau des sables", "tombeau_des_sables")),
				70000, 20000, () -> new ItemStack(Materials.item(Material.CRISTAL_ELEMENTAIRE), 2), "2 Cristaux élémentaires");
		q("main_10", "Le Toit du monde", true, 5, 80, "main_9", "Bjorn, le dernier guide",
				"« Le froid marche, maintenant. Des spectres de givre et des yétis descendent des cimes. Fais-les reculer et "
						+ "rapporte leur essence : il faut savoir ce qui les pousse. »",
				"« L'essence est glacée… et elle chuchote. L'Éclat d'Eau est dans le Glacier hurlant. Voici la clé. »",
				List.of(Quest.Objective.kill("Tuer des yétis ou des spectres de givre", 10, types(Monsters.YETI, Monsters.SPECTRE_DE_GIVRE)),
						Quest.Objective.collect("Rapporter de l'Essence de givre", 3, mat(Material.ESSENCE_DE_GIVRE))),
				110000, 30000, () -> Dungeons.keyStack("glacier_hurlant"), "Clé : Glacier hurlant");
		q("main_11", "Le Glacier hurlant", true, 5, 85, "main_10", "Bjorn, le dernier guide",
				"« Le Yéti alpha garde l'Éclat d'Eau comme une proie. Sois rapide : le blizzard tue plus sûrement que ses griffes. »",
				"« Quatre éclats ! Ils brillent ensemble et montrent une seule direction : le Seuil du Néant. "
						+ "Là où tout a commencé. »",
				List.of(Quest.Objective.dungeon("Terminer le Glacier hurlant", "glacier_hurlant")),
				150000, 40000, () -> new ItemStack(Materials.item(Material.ETOILE_DU_NEANT)), "Étoile du néant");
		q("main_12", "Le Seuil du Néant", true, 6, 95, "main_11", "Maëlis, l'Ancienne du village",
				"« Je t'attendais. Le Héraut du Néant a rassemblé les derniers éclats dans sa citadelle. Pour ouvrir sa porte, "
						+ "il te faut des fragments abyssaux et prouver ta valeur face aux plus terribles créatures. »",
				"« Voici la clé de la Citadelle. Je l'ai gardée toute ma vie… J'étais là, Éveillé, le jour où le Cœur a éclaté. "
						+ "Finis ce que nous n'avons pas su finir. »",
				List.of(Quest.Objective.kill("Tuer des monstres de niveau 90 ou plus", 20, anyMonster(90)),
						Quest.Objective.collect("Rapporter des Fragments abyssaux", 5, mat(Material.FRAGMENT_ABYSSAL))),
				200000, 60000, () -> Dungeons.keyStack("citadelle_du_neant"), "Clé : Citadelle du Néant");
		q("main_13", "La Citadelle du Néant", true, 6, 98, "main_12", "Maëlis, l'Ancienne du village",
				"« Le Héraut parle avec la voix du Néant lui-même. Ne l'écoute pas. Brise-le et reprends les éclats. "
						+ "Le Cœur d'Aldoria doit battre à nouveau. »",
				"« Le Cœur bat… Je le sens jusque dans mes os. La Flétrissure recule, Éveillé. Le monde ne sera jamais "
						+ "tout à fait guéri, mais grâce à toi il a un avenir. Le Néant reviendra un jour. Ce jour-là, nous serons prêts. »",
				List.of(Quest.Objective.dungeon("Terminer la Citadelle du Néant", "citadelle_du_neant")),
				400000, 150000, () -> Equipment.createSetJewel(com.carlostm2.rpgmod.item.ArmorSet.ROYAL, 0, 100, ItemRarity.MYTHIQUE, null),
				"Collier royal (mythique)");

		// ============================================================ Fil conducteur 98 → 150 (après la Citadelle)
		q("main_13a", "Les Échos du Cœur", true, 6, 104, "main_13", "Maëlis, l'Ancienne du village",
				"« Le Cœur bat, mais chaque battement réveille quelque chose au loin. Des créatures nées du Néant errent encore. "
						+ "Chasse-les et rapporte leurs yeux : ils regardent tous dans la même direction. »",
				"« Ils regardent l'ouest… vers le Panthéon des Classes. Les anciens Éveillés y ont laissé leurs panoplies. "
						+ "Va voir le Gardien : il te dira si tu es prêt. »",
				List.of(Quest.Objective.kill("Tuer des monstres de niveau 100 ou plus", 30, anyMonster(100)),
						Quest.Objective.collect("Rapporter des Yeux du Néant", 4, mat(Material.OEIL_DU_NEANT))),
				700000, 200000, () -> new ItemStack(Materials.item(Material.CRISTAL_DU_VIDE), 3), "3 Cristaux du vide");
		q("main_13b", "L'héritage du Panthéon", true, 6, 120, "main_13a", "Le Gardien du Panthéon",
				"« Les panoplies du Panthéon ne se donnent pas : elles se méritent. Prouve ta force contre les créatures "
						+ "de ton rang et rapporte de quoi forger ta voie. Puis reviens : les éléments t'appelleront bientôt. »",
				"« Tu as la carrure d'un Éveillé. Les sept éléments grondent sous nos pieds : un écho de leur Avatar "
						+ "erre près des failles. Affronte-le avant de te présenter au Temple. »",
				List.of(Quest.Objective.kill("Tuer des monstres de niveau 115 ou plus", 35, anyMonster(115)),
						Quest.Objective.collect("Rapporter des Cristaux du vide", 5, mat(Material.CRISTAL_DU_VIDE))),
				1200000, 300000, () -> new ItemStack(Materials.item(Material.PERLE_DES_PROFONDEURS), 5), "5 Perles des profondeurs");
		q("main_13c", "Résonance des éléments", true, 6, 135, "main_13b", "Maëlis, l'Ancienne du village",
				"« Les éléments t'éprouvent avant le Temple. Rapporte la cendre vive du feu et les perles des profondeurs : "
						+ "ensemble, elles résonnent comme un diapason. Quand elles chantent, tu seras prêt pour l'Épreuve. »",
				"« Elles chantent ! Le Temple t'attend. Repose-toi, entraîne-toi : à ton niveau 150, l'Épreuve s'ouvrira. »",
				List.of(Quest.Objective.kill("Tuer des monstres de niveau 130 ou plus", 40, anyMonster(130)),
						Quest.Objective.collect("Rapporter de la Cendre vive", 6, mat(Material.CENDRE_VIVE)),
						Quest.Objective.collect("Rapporter des Perles des profondeurs", 4, mat(Material.PERLE_DES_PROFONDEURS))),
				1800000, 450000, () -> new ItemStack(Materials.item(Material.COEUR_DE_BRAISE), 3), "3 Cœurs de braise");

		// ============================================================ Ascension (après le niveau 150)
		q("main_14", "L'appel des Éléments", true, 7, 150, "main_13c", "Maëlis, l'Ancienne du village",
				"« Le Cœur bat, mais il bat trop fort. Les sept éléments s'agitent. Au nord-ouest de la ville se dresse leur Temple : "
						+ "touche l'autel sous le cristal et affronte l'Épreuve. Si l'Avatar te reconnaît, ton Éveil sera proche. »",
				"« Tu portes encore l'odeur de l'orage et de la cendre. L'Avatar t'a reconnu. Prends ces cristaux : ils t'ouvriront "
						+ "les fusions, si tu en as le courage. »",
				List.of(Quest.Objective.kill("Vaincre l'Avatar des Éléments au Temple", 1,
						e -> e.getType() == Monsters.AVATAR_DES_ELEMENTS && e.entityTags().contains(com.carlostm2.rpgmod.dungeon.ElementTrial.TEMPLE_TAG))),
				900000, 250000, () -> new ItemStack(Materials.item(Material.CRISTAL_ELEMENTAIRE), 6), "6 Cristaux élémentaires");
		// ============================================================ Préparatifs du Crépuscule (150 → 185)
		q("main_14a", "Contrat : les Sentinelles du soir", true, 7, 160, "main_14", "Maëlis, l'Ancienne du village",
				"« Le Crépuscule a deux souverains. Le premier frappe en meute : ses sentinelles rôdent déjà. Apprends à te battre "
						+ "contre le nombre. Abats-les et rapporte les crânes de leurs liches. »",
				"« Bien. Tu sais tenir face à la foule. Le second souverain, lui, frappe seul… et fort. »",
				List.of(Quest.Objective.kill("Tuer des monstres de niveau 155 ou plus", 50, anyMonster(155)),
						Quest.Objective.collect("Rapporter des Crânes de liche", 4, mat(Material.CRANE_DE_LICHE))),
				2500000, 700000, () -> new ItemStack(Materials.item(Material.CRISTAL_DU_VIDE), 6), "6 Cristaux du vide");
		q("main_14b", "Contrat : le Duel du Crépuscule", true, 7, 172, "main_14a", "Maëlis, l'Ancienne du village",
				"« Le second souverain ne laisse pas de seconde chance. Affronte les plus forts d'abord : les champions. "
						+ "Puis va chercher les braises qui ne s'éteignent jamais. Quand tu seras prêt, le Crépuscule se lèvera. »",
				"« Tu es prêt. Je le vois dans tes yeux, comme je l'ai vu dans ceux des Éveillés d'autrefois. Va, et reviens. »",
				List.of(Quest.Objective.kill("Vaincre des champions", 5, e -> com.carlostm2.rpgmod.mob.Champions.is(e)),
						Quest.Objective.collect("Rapporter des Cœurs de braise", 5, mat(Material.COEUR_DE_BRAISE))),
				3200000, 900000, () -> new ItemStack(Materials.item(Material.OEIL_DU_NEANT), 6), "6 Yeux du Néant");

		q("main_15", "Le Crépuscule", true, 7, 185, "main_14b", "Maëlis, l'Ancienne du village",
				"« Au sud, sur l'éperon, la Citadelle du Crépuscule s'est réveillée. Le Roi et la Dame y règnent ensemble : "
						+ "le jour et la nuit, qui jamais ne tombent l'un sans l'autre. Touche le Sceau de leur grande salle. »",
				"« Le soleil s'est levé sur l'éperon pour la première fois depuis des siècles. Tu n'es plus seulement Éveillé : "
						+ "tu es une légende, et les légendes ont leur armure. »",
				List.of(Quest.Objective.kill("Vaincre le Roi du Crépuscule", 1, types(Monsters.ROI_DU_CREPUSCULE)),
						Quest.Objective.kill("Vaincre la Dame de la Nuit", 1, types(Monsters.DAME_DE_LA_NUIT))),
				2500000, 600000, () -> Equipment.createArmor(com.carlostm2.rpgmod.item.ArmorSet.SERAPHIN, 1, 195, ItemRarity.MYTHIQUE,
						net.minecraft.util.RandomSource.create()), "Plastron du Séraphin (mythique)");

		// ============================================================ Les Seuils (100 → 200) : du Plan élémentaire aux Abysses profondes
		q("seuil_1", "Le premier Seuil", true, 8, 104, "main_13a", "Ysolde, Gardienne des Seuils",
				"« Il existe des mondes sous le nôtre, et au-dessus. Le premier est le Plan élémentaire : des îles où le feu, la glace, "
						+ "la terre et le ciel vivent séparés. Procure-toi un Orbe élémentaire chez le marchand, franchis le Seuil et "
						+ "prouve que tu y survis. Rapporte-moi de la glacite : elle ne pousse que là-bas, ou très profond sous la neige. »",
				"« Tu as froid aux mains et de la suie sur les joues : tu y es vraiment allé. Le Plan a un gardien. Il viendra à toi. »",
				List.of(Quest.Objective.kill("Tuer des monstres du Plan élémentaire", 40, e -> e.entityTags().contains(com.carlostm2.rpgmod.world.PlanElementaire.MOB_TAG)
								|| e.level().dimension() == com.carlostm2.rpgmod.world.PlanElementaire.DIM && e instanceof Enemy),
						Quest.Objective.collect("Rapporter de la Glacite brute", 8, mat(Material.GLACITE_BRUTE))),
				1200000, 300000, () -> com.carlostm2.rpgmod.mount.Mounts.whistle(com.carlostm2.rpgmod.mount.Mounts.Kind.GHAST_CELESTE),
				"Sifflet : Ghast céleste (monture volante)");
		q("seuil_2", "L'Avatar élémentaire", true, 8, 125, "seuil_1", "Ysolde, Gardienne des Seuils",
				"« L'Avatar élémentaire prend la forme du monde où il apparaît. Il frappe par ondes : quand le sol s'anime sous ses pieds, "
						+ "éloigne-toi. Abats-le, et je t'ouvrirai la porte suivante. »",
				"« Le Plan est apaisé. Voici la Clé du crépuscule : elle ouvre un monde où le soleil ne s'est jamais levé. »",
				List.of(Quest.Objective.kill("Vaincre l'Avatar élémentaire", 1,
						e -> e.entityTags().contains("rpgmod_avatar") && e.level().dimension() == com.carlostm2.rpgmod.world.PlanElementaire.DIM)),
				1600000, 400000, () -> new ItemStack(com.carlostm2.rpgmod.world.RoyaumeOmbres.CLE), "Clé du crépuscule");
		q("seuil_3", "La nuit sans fin", true, 8, 152, "seuil_2", "Ysolde, Gardienne des Seuils",
				"« Le Royaume des Ombres est une terre ordinaire à qui l'on a volé le ciel. Ses bêtes chassent dans le noir. "
						+ "Survis à la forêt d'ébène, au marais des âmes et aux plaines de cendres. Rapporte de la spectrite. »",
				"« Tes yeux se sont habitués au noir. C'est bon signe… et mauvais signe. Le Roi des Ombres t'a remarqué. »",
				List.of(Quest.Objective.kill("Tuer des monstres du Royaume des Ombres", 40,
								e -> e.level().dimension() == com.carlostm2.rpgmod.world.RoyaumeOmbres.DIM && e instanceof Enemy),
						Quest.Objective.collect("Rapporter de la Spectrite", 6, mat(Material.SPECTRITE))),
				2800000, 700000, () -> new ItemStack(Materials.item(Material.CRISTAL_DU_VIDE), 4), "4 Cristaux du vide");
		q("seuil_4", "Le Roi des Ombres", true, 8, 170, "seuil_3", "Ysolde, Gardienne des Seuils",
				"« Le Roi des Ombres éteint la lumière autour de lui et flétrit ceux qui restent. Quand l'encre coule au sol, "
						+ "sors du cercle. Abats-le. »",
				"« Le Royaume respire. Il reste un dernier Seuil, sous les Abysses. Prends ce Sceau : il brise le fond du monde. »",
				List.of(Quest.Objective.kill("Vaincre le Roi des Ombres", 1,
						e -> e.entityTags().contains("rpgmod_avatar") && e.level().dimension() == com.carlostm2.rpgmod.world.RoyaumeOmbres.DIM)),
				3400000, 900000, () -> new ItemStack(com.carlostm2.rpgmod.world.AbyssesProfondes.CLE), "Sceau des profondeurs");
		q("seuil_5", "Sous le monde", true, 8, 187, "seuil_4", "Ysolde, Gardienne des Seuils",
				"« Les Abysses profondes n'ont pas de fond. Sculk, cristal, fournaise : tout y a faim. Descends, survis, "
						+ "et rapporte l'ascendium, le métal qui pousse vers le haut. »",
				"« Tu remontes encore. Peu en sont capables. Mais quelque chose, en bas, s'est réveillé à ton passage. »",
				List.of(Quest.Objective.kill("Tuer des monstres des Abysses profondes", 40,
								e -> e.level().dimension() == com.carlostm2.rpgmod.world.AbyssesProfondes.DIM && e instanceof Enemy),
						Quest.Objective.collect("Rapporter de l'Ascendium", 4, mat(Material.ASCENDIUM))),
				4500000, 1200000, () -> new ItemStack(Materials.item(Material.ETHERIUM), 4), "4 Éthérium");
		q("seuil_6", "L'Engloutisseur", true, 8, 195, "seuil_5", "Ysolde, Gardienne des Seuils",
				"« L'Engloutisseur dévore la lumière, la vie, et ceux qui s'approchent : son onde t'attire à lui. "
						+ "Ne te laisse pas avaler. C'est le dernier Seuil. »",
				"« Il n'y a plus de Seuil à garder. Tu as marché plus loin que quiconque. Porte ceci : c'est l'armure de ceux qui "
						+ "sont remontés. »",
				List.of(Quest.Objective.kill("Vaincre l'Engloutisseur", 1,
						e -> e.entityTags().contains("rpgmod_avatar") && e.level().dimension() == com.carlostm2.rpgmod.world.AbyssesProfondes.DIM)),
				6000000, 1500000, () -> Equipment.createArmor(com.carlostm2.rpgmod.item.ArmorSet.ASCENDANT, 1, 200, ItemRarity.MYTHIQUE,
						net.minecraft.util.RandomSource.create()), "Pièce Ascendant de niveau 200 (mythique)");

		// ============================================================ Quêtes secondaires
		q("side_bois", "Du bois pour l'hiver", false, 0, 1, null, "Un bûcheron",
				"« L'hiver sera rude et mes bras ne suivent plus. Ramène-moi du bois ancien, celui qui brûle longtemps. »",
				"« Merci ! Prends ça, et passe à la forge si tu veux le travailler. »",
				List.of(Quest.Objective.collect("Rapporter du Bois ancien", 3, mat(Material.BOIS_ANCIEN))),
				120, 80, null, null);
		q("side_herbes", "Herbes de soin", false, 0, 3, null, "Une herboriste",
				"« Les blessés s'entassent depuis que la Flétrissure s'étend. Il me faut des herbes médicinales. »",
				"« Parfait. Voici quelques potions, en remerciement. »",
				List.of(Quest.Objective.collect("Rapporter de l'Herbe médicinale", 5, mat(Material.HERBE_MEDICINALE))),
				200, 60, () -> new ItemStack(Recipes.POTIONS.get(0), 2), "2 Potions de soin mineures");
		q("side_araignees", "Toiles dans la grange", false, 0, 8, null, "Un fermier",
				"« Des araignées ont envahi ma grange ! Débarrasse-m'en, je t'en prie. »",
				"« Ouf ! Mes bêtes vont pouvoir rentrer. Tiens, pour ta peine. »",
				List.of(Quest.Objective.kill("Tuer des araignées", 8, types(EntityTypes.SPIDER, Monsters.ARAIGNEE_TISSEUSE))),
				600, 300, null, null);
		q("side_mine", "La Mine abandonnée", false, 0, 12, null, "Un vieux mineur",
				"« Ma mine a été envahie de bêtes et de champignons qui explosent. Quelque chose de gros vit tout au fond. "
						+ "Voici la clé. Si tu la nettoies, tout ce que tu trouveras est à toi. »",
				"« Tu en es revenu ! Je vais pouvoir rouvrir les galeries. »",
				List.of(Quest.Objective.dungeon("Terminer la Mine abandonnée", "mine_abandonnee")),
				1200, 500, null, null);
		// Contrat de royaume (niveau 34) : combattants et artisans y participent chacun à leur façon.
		q("contrat_lisiere", "Secours à la lisière", false, 0, 34, null, "Une messagère de Sylvaëlle",
				"« Les avant-postes elfes de la lisière tombent un à un. Il nous faut des herbes, des potions de soin — peu importe qui les "
						+ "prépare, un alchimiste ami fera l'affaire — et des bras pour tenir la forêt le temps de la livraison. »",
				"« Les blessés de la lisière vous doivent la vie. Sylvaëlle s'en souviendra. »",
				List.of(Quest.Objective.collect("Rapporter de l'Herbe médicinale", 8, mat(Material.HERBE_MEDICINALE)),
						Quest.Objective.collect("Rapporter des Potions de soin mineures", 3, () -> Recipes.POTIONS.get(0)),
						Quest.Objective.kill("Défendre la lisière : monstres tués en forêt", 15,
								e -> e instanceof net.minecraft.world.entity.monster.Enemy && e.level().getBiome(e.blockPosition()).is(net.minecraft.tags.BiomeTags.IS_FOREST))),
				4200, 2500, () -> new ItemStack(Recipes.POTIONS.get(0), 4), "Réputation auprès de Sylvaëlle (+200) et 4 potions");
		q("side_mithril", "Le Filon de mithril", false, 0, 18, null, "Un forgeron",
				"« On dit que les minerais de fer cachent parfois du mithril. Rapporte-m'en, je t'apprendrai ce qu'il vaut. »",
				"« Magnifique ! Avec ça on forge des lames qui ne s'émoussent jamais. »",
				List.of(Quest.Objective.collect("Rapporter du Minerai de mithril", 3, mat(Material.MINERAI_DE_MITHRIL))),
				1500, 800, null, null);
		q("side_spores", "Spores explosives", false, 0, 20, null, "Une alchimiste",
				"« Les champignons explosifs prolifèrent. J'ai besoin qu'on les réduise… et de leurs spores pour mes élixirs. »",
				"« Excellent. Voici un élixir de ma fabrication. »",
				List.of(Quest.Objective.kill("Tuer des champignons explosifs ou des creepers", 6, types(EntityTypes.CREEPER, Monsters.CHAMPIGNON_EXPLOSIF)),
						Quest.Objective.collect("Rapporter des Spores explosives", 3, mat(Material.SPORE_EXPLOSIVE))),
				2000, 800, () -> new ItemStack(Recipes.POTIONS.get(2)), "Élixir de force");
		q("side_chasseur", "Chasseur de boss", false, 0, 30, null, "La guilde des aventuriers",
				"« La guilde paie bien ceux qui abattent les plus grandes menaces. Tue un boss, n'importe lequel, et reviens. »",
				"« Impressionnant. La guilde se souviendra de ton nom. »",
				List.of(Quest.Objective.kill("Vaincre un boss", 1, BOSS)),
				6000, 3000, null, null);
		q("side_jungle", "Les Ruines de la jungle", false, 0, 45, null, "Un explorateur",
				"« J'ai trouvé l'entrée de ruines au cœur de la jungle, mais les rôdeurs y sont légion. Ouvre-moi la voie. »",
				"« Les ruines sont libres ! Je vais enfin pouvoir les étudier. »",
				List.of(Quest.Objective.dungeon("Terminer les Ruines de la jungle", "ruines_de_la_jungle")),
				15000, 5000, null, null);
		q("side_cristal", "La Caverne de cristal", false, 0, 60, null, "Une joaillière",
				"« Une caverne entière de cristal ! Mais le froid y garde des spectres. Fais-la ouvrir pour moi. »",
				"« Ces cristaux sont parfaits. Voici ta part. »",
				List.of(Quest.Objective.dungeon("Terminer la Caverne de cristal", "caverne_de_cristal")),
				40000, 15000, () -> new ItemStack(Materials.item(Material.GEMME_BRUTE), 3), "3 Gemmes brutes");
		q("side_spectres", "Le Froid qui marche", false, 0, 62, null, "Une sentinelle du nord",
				"« Les spectres de givre gèlent nos sentinelles sur place. Repousse-les. »",
				"« Le col est de nouveau sûr. Merci, Éveillé. »",
				List.of(Quest.Objective.kill("Tuer des spectres de givre", 10, types(Monsters.SPECTRE_DE_GIVRE))),
				45000, 15000, null, null);
		q("side_gemmes", "Gemmes brutes", false, 0, 70, null, "Une joaillière",
				"« Pour mes plus beaux bijoux, il me faut des gemmes brutes, tirées des minerais les plus précieux. »",
				"« Elles sont superbes. Tiens, un bijou de ma collection. »",
				List.of(Quest.Objective.collect("Rapporter des Gemmes brutes", 3, mat(Material.GEMME_BRUTE))),
				60000, 20000, () -> Equipment.createSetJewel(com.carlostm2.rpgmod.item.ArmorSet.SAGE, 1, 70, ItemRarity.LEGENDAIRE, null),
				"Anneau du Sage (légendaire)");
		q("side_temple", "Le Temple englouti", false, 0, 75, null, "Un prêtre noyé",
				"« Mon temple a sombré, et ce qui l'habite n'a plus rien de sacré. Rends-lui la paix. »",
				"« Le temple peut dormir à nouveau. Que les éléments te gardent. »",
				List.of(Quest.Objective.dungeon("Terminer le Temple englouti", "temple_englouti")),
				90000, 30000, null, null);
		q("side_pantheon", "Le Gardien du Panthéon", false, 0, 120, null, "Le Gardien du Panthéon",
				"« À l'ouest des remparts se dresse le Panthéon des Classes. Chaque voie y a sa panoplie, mais elle ne se forge "
						+ "qu'avec des emblèmes, arrachés aux grands boss. Prouve ta valeur et je te remettrai les premiers. »",
				"« Ton emblème brille déjà de la couleur de ta voie. Porte-le à l'Armurier ; et si le sort te donne ceux des autres, "
						+ "rapporte-les-moi : trois d'entre eux valent un des tiens. »",
				List.of(Quest.Objective.kill("Vaincre des boss de niveau 120 ou plus", 2, e -> BOSS.test(e) && MobLevels.get(e) >= 120)),
				400000, 120000, null, "3 Emblèmes de ta classe");
	}

	// ------------------------------------------------------------------ état d'une quête

	public static boolean unlocked(Player p, Quest q) {
		QuestData d = data(p);
		return !d.isDone(q.id()) && !d.isActive(q.id()) && (q.prereq() == null || d.isDone(q.prereq()));
	}

	public static int progress(Player p, Quest q, int i) {
		Quest.Objective o = q.objectives().get(i);
		if (o.type() == Quest.Type.COLLECT) return Math.min(o.count(), Crafting.count(p, o.item().get()));
		return Math.min(o.count(), data(p).progress(q.id(), i));
	}

	public static boolean complete(Player p, Quest q) {
		for (int i = 0; i < q.objectives().size(); i++) if (progress(p, q, i) < q.objectives().get(i).count()) return false;
		return true;
	}

	// ------------------------------------------------------------------ actions

	private static void say(ServerPlayer p, String msg, ChatFormatting... style) {
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal(msg).withStyle(style));
	}

	/** Quête d'introduction. */
	public static final String FIRST = "main_1";

	/** Propose L'Éveil (bouton cliquable) à un joueur qui vient de choisir sa classe ou qui ne l'a pas encore commencée. */
	public static void suggestFirst(ServerPlayer p) {
		QuestData d = data(p);
		if (d.isActive(FIRST) || d.isDone(FIRST)) return;
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✦ Première quête : L'Éveil. ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
				.append(Component.literal("Maëlis, l'Ancienne du village, te demande de repousser 5 monstres. ").withStyle(ChatFormatting.YELLOW))
				.append(Component.literal("[Commencer et suivre]").withStyle(st -> st.withColor(ChatFormatting.GREEN).withBold(true)
						.withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand("/rpg eveil"))
						.withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(Component.literal("Accepter la quête et l'afficher à l'écran"))))));
	}

	/** Accepte et suit L'Éveil, puis explique comment la terminer. */
	public static void startFirst(ServerPlayer p) {
		QuestData d = data(p);
		if (!RpgAttachments.get(p).hasClass()) {
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Choisis d'abord ta classe : appuie sur ").append(Component.keybind("key.rpgmod.stats")).append("."));
			return;
		}
		if (d.isDone(FIRST)) return;
		if (!d.isActive(FIRST)) action(p, "accept", FIRST);
		else set(p, d.track(FIRST));
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Objectif : tue 5 monstres (ils sortent la nuit, ou dans les zones sombres). Le suivi s'affiche à droite de l'écran. "
				+ "Quand c'est fait, rends la quête dans le menu (").withStyle(ChatFormatting.GRAY)
				.append(Component.keybind("key.rpgmod.stats")).append(Component.literal(", onglet Quêtes) — même loin d'un village pour celle-ci.").withStyle(ChatFormatting.GRAY)));
	}

	public static void action(ServerPlayer p, String action, String id) {
		Quest q = get(id);
		if (q == null) return;
		QuestData d = data(p);
		switch (action) {
			case "track" -> set(p, d.track(id));
			case "abandon" -> {
				if (d.isActive(id)) {
					set(p, d.abandon(id));
					say(p, "Quête abandonnée : " + q.title(), ChatFormatting.GRAY);
				}
			}
			case "accept" -> {
				if (!unlocked(p, q)) return;
				// L'Éveil, quête d'introduction, s'accepte de partout (on ne naît pas toujours près d'un village).
				if (!Shop.nearMerchant(p) && !FIRST.equals(id)) {
					p.sendOverlayMessage(Component.literal("Parle à un villageois pour accepter une quête.").withStyle(ChatFormatting.RED));
					return;
				}
				if (RpgAttachments.get(p).level() < q.level()) {
					p.sendOverlayMessage(Component.literal("Niveau " + q.level() + " requis.").withStyle(ChatFormatting.RED));
					return;
				}
				set(p, d.accept(id).track(id));
				say(p, (q.main() ? "✦ Quête principale : " : "Nouvelle quête : ") + q.title(), ChatFormatting.GOLD, ChatFormatting.BOLD);
				say(p, q.giver() + " : " + q.intro(), ChatFormatting.YELLOW);
				// Les quêtes de donjon donnent leur clé tout de suite.
				for (Quest.Objective o : q.objectives()) {
					// Une seule clé de quête à la fois : rangée dans un coffre ou après un abandon, elle n'est pas redonnée.
					// Elle redevient disponible une fois utilisée (échec réel : on peut retenter).
					if (o.type() == Quest.Type.DUNGEON && Crafting.count(p, Dungeons.keyStack(o.dungeon()).getItem()) == 0
							&& !questKeys(p).contains(o.dungeon())) {
						give(p, Dungeons.keyStack(o.dungeon()));
						java.util.List<String> k = new java.util.ArrayList<>(questKeys(p));
						k.add(o.dungeon());
						((net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) p).setAttached(QUEST_KEYS, k);
					}
				}
				p.level().playSound(null, p.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 1f);
			}
			case "turnin" -> {
				if (!d.isActive(id) || !complete(p, q)) return;
				if (!Shop.nearMerchant(p) && !FIRST.equals(id)) {
					p.sendOverlayMessage(Component.literal("Retourne voir un villageois pour rendre la quête.").withStyle(ChatFormatting.RED));
					return;
				}
				for (Quest.Objective o : q.objectives()) if (o.type() == Quest.Type.COLLECT) take(p, o.item().get(), o.count());
				set(p, data(p).finish(id));
				say(p, "✔ Quête terminée : " + q.title(), ChatFormatting.GREEN, ChatFormatting.BOLD);
				say(p, q.giver() + " : " + q.done(), ChatFormatting.YELLOW);
				Progression.addXp(p, q.xp());
				if (q.copper() > 0) Economy.give(p, q.copper());
				if (q.reward() != null) give(p, q.reward().get());
				if ("side_pantheon".equals(id)) give(p, new ItemStack(Materials.item(Material.emblem(
						RpgAttachments.get(p).clazz().orElse(com.carlostm2.rpgmod.rpg.RpgClass.GUERRIER))), 3));
				if ("contrat_lisiere".equals(id)) com.carlostm2.rpgmod.kingdom.Kingdoms.addRep(p, com.carlostm2.rpgmod.kingdom.Kingdom.SYLVAELLE, 200);
				p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1f, 1.2f);
			}
			default -> {
			}
		}
	}

	private static void give(ServerPlayer p, ItemStack st) {
		if (st == null || st.isEmpty()) return;
		if (!p.getInventory().add(st) && !st.isEmpty()) p.spawnAtLocation(p.level(), st);
	}

	private static void take(Player p, Item item, int count) {
		Inventory inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize() && count > 0; i++) {
			ItemStack st = inv.getItem(i);
			if (!st.is(item)) continue;
			int n = Math.min(count, st.getCount());
			st.shrink(n);
			count -= n;
		}
	}

	// ------------------------------------------------------------------ progression

	/** Un monstre meurt : le tueur et les joueurs proches (24 blocs) avancent leurs quêtes. */
	public static void onKill(ServerPlayer killer, LivingEntity victim) {
		List<ServerPlayer> party = new ArrayList<>();
		for (ServerPlayer o : killer.level().players()) if (o == killer || o.distanceToSqr(killer) < 24 * 24) party.add(o);
		for (ServerPlayer p : party) {
			QuestData d = data(p);
			for (String id : d.active()) {
				Quest q = get(id);
				if (q == null) continue;
				for (int i = 0; i < q.objectives().size(); i++) {
					Quest.Objective o = q.objectives().get(i);
					if (o.type() != Quest.Type.KILL || !o.victim().test(victim)) continue;
					int cur = d.progress(id, i);
					if (cur >= o.count()) continue;
					d = d.withProgress(id, i, cur + 1);
					p.sendOverlayMessage(Component.literal(q.title() + " — " + o.label() + " : " + (cur + 1) + "/" + o.count())
							.withStyle(ChatFormatting.YELLOW));
				}
			}
			set(p, d);
		}
	}

	public static void onDungeon(ServerPlayer p, String dungeonId) {
		QuestData d = data(p);
		for (String id : d.active()) {
			Quest q = get(id);
			if (q == null) continue;
			for (int i = 0; i < q.objectives().size(); i++) {
				Quest.Objective o = q.objectives().get(i);
				if (o.type() == Quest.Type.DUNGEON && dungeonId.equals(o.dungeon())) {
					d = d.withProgress(id, i, 1);
					say(p, "Objectif rempli : " + o.label() + " (rends la quête à un villageois)", ChatFormatting.GREEN);
				}
			}
		}
		set(p, d);
	}
}
