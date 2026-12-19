package com.carlostm2.rpgmod.title;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.item.Economy;
import com.carlostm2.rpgmod.item.ItemRarity;
import com.carlostm2.rpgmod.prof.Profession;
import com.carlostm2.rpgmod.prof.Professions;
import com.carlostm2.rpgmod.quest.Quests;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.rpg.Stat;
import com.carlostm2.rpgmod.rpg.StatEffects;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/** Les titres : conditions, déblocage, premier du monde, bonus de stats. */
public final class Titles {
	public static final AttachmentType<TitleData> DATA = AttachmentRegistry.create(RpgMod.id("titres"), b -> b
			.persistent(TitleData.CODEC)
			.initializer(() -> TitleData.EMPTY)
			.copyOnDeath()
			.syncWith(TitleData.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));
	/** Sur le monde principal : titre → nom du premier joueur à l'avoir obtenu. */
	public static final AttachmentType<Map<String, String>> FIRSTS = AttachmentRegistry.create(RpgMod.id("titres_premiers"), b -> b
			.persistent(com.mojang.serialization.Codec.unboundedMap(com.mojang.serialization.Codec.STRING, com.mojang.serialization.Codec.STRING))
			.initializer(HashMap::new));

	private static final Map<String, Title> ALL = new LinkedHashMap<>();

	private Titles() {
	}

	public static List<Title> all() {
		return List.copyOf(ALL.values());
	}

	public static Title get(String id) {
		return ALL.get(id);
	}

	public static TitleData data(Player p) {
		return ((AttachmentTarget) p).getAttachedOrCreate(DATA);
	}

	private static void set(Player p, TitleData d) {
		((AttachmentTarget) p).setAttached(DATA, d);
	}

	private static Map<Stat, Integer> b(Object... kv) {
		Map<Stat, Integer> m = new EnumMap<>(Stat.class);
		for (int i = 0; i + 1 < kv.length; i += 2) m.put((Stat) kv[i], (Integer) kv[i + 1]);
		return m;
	}

	private static void t(String id, String name, ItemRarity r, boolean hidden, String cond, Map<Stat, Integer> bonus, Predicate<ServerPlayer> test) {
		ALL.put(id, new Title(id, name, r, hidden, cond, bonus, test));
	}

	public static int counter(ServerPlayer p, String key) {
		return data(p).counter(key);
	}

	private static int c(ServerPlayer p, String key) {
		return data(p).counter(key);
	}

	private static int lvl(ServerPlayer p) {
		return RpgAttachments.get(p).level();
	}

	private static int maxProfession(ServerPlayer p) {
		int m = 0;
		for (Profession pr : Profession.values()) m = Math.max(m, Professions.level100(p, pr));
		return m;
	}

	private static int dungeonsDistinct(ServerPlayer p) {
		int n = 0;
		for (String k : data(p).counters().keySet()) if (k.startsWith("donjon_")) n++;
		return n;
	}

	public static void init() {
		ItemRarity C = ItemRarity.COMMUN, R = ItemRarity.RARE, E = ItemRarity.EPIQUE, L = ItemRarity.LEGENDAIRE, M = ItemRarity.MYTHIQUE;
		// Communs
		for (com.carlostm2.rpgmod.kingdom.Kingdom k : com.carlostm2.rpgmod.kingdom.Kingdom.values()) {
			String kid = k.id;
			t("batisseur_" + kid, "Bâtisseur de " + k.name, R, false, "Livrer 300 ressources à " + k.name, b(Stat.VITALITE, 2), p -> c(p, "contrib_" + kid) >= 300);
			t("architecte_" + kid, "Architecte de " + k.name, E, false, "Livrer 2 000 ressources à " + k.name, b(Stat.VITALITE, 3, Stat.SAGESSE, 3),
					p -> c(p, "contrib_" + kid) >= 2000);
		}
		t("novice", "Novice", C, false, "Atteindre le niveau 5", b(Stat.VITALITE, 1), p -> lvl(p) >= 5);
		t("chasseur_de_vermine", "Chasseur de vermine", C, false, "Vaincre 50 monstres", b(Stat.FORCE, 1), p -> c(p, "kills") >= 50);
		t("apprenti", "Apprenti artisan", C, false, "Fabriquer 10 objets", b(Stat.SAGESSE, 1), p -> c(p, "crafts") >= 10);
		t("cueilleur", "Cueilleur", C, false, "Récolter 50 matériaux", b(Stat.CHANCE, 1), p -> c(p, "recoltes") >= 50);
		t("pecheur_du_dimanche", "Pêcheur du dimanche", C, false, "Pêcher 50 prises", b(Stat.CHANCE, 1), p -> c(p, "poissons") >= 50);
		t("gourmet", "Gourmet", C, false, "Manger 25 repas de cuisinier", b(Stat.VITALITE, 1), p -> c(p, "repas") >= 25);
		t("cavalier", "Cavalier", C, false, "Appeler une monture 20 fois", b(Stat.AGILITE, 1), p -> c(p, "montures") >= 20);
		t("maitre_pecheur", "Maître pêcheur", R, false, "Pêcher 1 000 prises", b(Stat.CHANCE, 3, Stat.SAGESSE, 1), p -> c(p, "poissons") >= 1000);
		t("collectionneur", "Collectionneur", R, false, "Ajouter 50 cartes à sa collection", b(Stat.CHANCE, 2, Stat.SAGESSE, 1), p -> c(p, "cartes") >= 50);
		t("bestiaire_d_or", "Bestiaire d'or", E, false, "Monter 10 cartes au rang Or", b(Stat.FORCE, 2, Stat.INTELLIGENCE, 2, Stat.CHANCE, 2), p -> c(p, "cartes_or") >= 10);
		t("briseur_de_camps", "Briseur de camps", R, false, "Détruire 3 camps d'ogres", b(Stat.FORCE, 2, Stat.CHANCE, 2), p -> c(p, "camps") >= 3);
		t("voyageur_celeste", "Voyageur céleste", E, false, "Monter dans l'Archipel céleste", b(Stat.AGILITE, 3, Stat.SAGESSE, 2), p -> c(p, "archipel") >= 1);
		t("coeur_de_givre", "Cœur de givre", L, false, "Réussir le raid du Cœur gelé en Blizzard", b(Stat.VITALITE, 4, Stat.SAGESSE, 4), p -> c(p, "blizzard") >= 1);
		t("tueur_de_geants", "Tueur de géants", R, false, "Abattre 10 colosses", b(Stat.FORCE, 3, Stat.VITALITE, 2), p -> c(p, "colosses") >= 10);
		t("fouilleur", "Fouilleur", C, false, "Ouvrir 25 sacs de butin", b(Stat.CHANCE, 2), p -> c(p, "sacs") >= 25);
		t("maladroit", "Maladroit", C, true, "Mourir 10 fois", b(Stat.VITALITE, 1), p -> c(p, "morts") >= 10);
		// Rares
		t("aventurier", "Aventurier", R, false, "Atteindre le niveau 25", b(Stat.AGILITE, 2), p -> lvl(p) >= 25);
		t("massacreur", "Massacreur", R, false, "Vaincre 500 monstres", b(Stat.FORCE, 2), p -> c(p, "kills") >= 500);
		t("explorateur", "Explorateur de donjons", R, false, "Terminer 3 donjons", b(Stat.VITALITE, 2), p -> c(p, "donjons") >= 3);
		t("serviable", "Serviable", R, false, "Terminer 10 quêtes", b(Stat.SAGESSE, 2), p -> Quests.data(p).done().size() >= 10);
		t("riche", "Bourse pleine", R, true, "Avoir 1 or dans sa bourse", b(Stat.CHANCE, 2), p -> Economy.purse(p) >= 10000);
		t("noctambule", "Noctambule", R, true, "Vaincre 100 monstres la nuit", b(Stat.AGILITE, 2), p -> c(p, "kills_nuit") >= 100);
		// Épiques
		t("veteran", "Vétéran", E, false, "Atteindre le niveau 50", b(Stat.VITALITE, 3, Stat.FORCE, 1), p -> lvl(p) >= 50);
		t("tueur_de_boss", "Tueur de boss", E, false, "Vaincre 5 boss", b(Stat.FORCE, 3), p -> c(p, "boss") >= 5);
		t("maitre_artisan", "Maître artisan", E, false, "Atteindre le niveau 100 dans un métier", b(Stat.SAGESSE, 3), p -> maxProfession(p) >= 50);
		t("elementaliste", "Élémentaliste", E, false, "Choisir son élément", b(Stat.INTELLIGENCE, 3), p -> RpgAttachments.element(p).isPresent());
		t("survivant", "Survivant", E, true, "Survivre à un coup avec moins de 5 % de PV", b(Stat.VITALITE, 3), p -> c(p, "survie") >= 1);
		t("chasseur_de_champions", "Chasseur de champions", E, false, "Vaincre 10 champions", b(Stat.CHANCE, 3), p -> c(p, "champions") >= 10);
		t("chasseur_de_portails", "Chasseur de portails", R, false, "Fermer 5 portails", b(Stat.AGILITE, 2, Stat.CHANCE, 1), p -> c(p, "portails") >= 5);
		t("chasseur_de_primes", "Chasseur de primes", R, false, "Remplir 10 primes de royaume", b(Stat.FORCE, 1, Stat.AGILITE, 2), p -> c(p, "primes") >= 10);
		for (com.carlostm2.rpgmod.kingdom.Kingdom k : com.carlostm2.rpgmod.kingdom.Kingdom.values()) {
			t("champion_" + k.id, "Champion de " + k.name, L, false, "Être Exalté auprès de " + k.name, b(Stat.VITALITE, 3, Stat.CHANCE, 2),
					p -> c(p, "exalte_" + k.id) >= 1);
		}
		// Ascension (niveaux 150 et 200).
		t("double_voie", "Double voie", E, false, "Prendre une deuxième classe au niveau 150", b(Stat.FORCE, 2, Stat.INTELLIGENCE, 2),
				p -> RpgAttachments.secondClass(p).isPresent());
		t("eveille", "Éveillé", L, false, "Atteindre l'Éveil au niveau 200", b(Stat.VITALITE, 4, Stat.FORCE, 3, Stat.INTELLIGENCE, 3),
				p -> RpgAttachments.awakening(p).isPresent());
		for (com.carlostm2.rpgmod.rpg.RpgClass c : com.carlostm2.rpgmod.rpg.RpgClass.values()) {
			t("maitre_" + c.id, "Maître " + c.displayName, L, false, "Atteindre le niveau 200 sans deuxième classe (" + c.displayName + ")",
					b(Stat.VITALITE, 4, Stat.FORCE, 4, Stat.SAGESSE, 2), p -> RpgAttachments.mastery(p) && RpgAttachments.get(p).clazz().orElse(null) == c);
			// Légende : un seul joueur par classe sur le serveur, le premier au niveau 200.
			t("legende_" + c.id, "Légende des " + c.displayName + "s", M, true, "Être le premier du serveur au niveau 200 en " + c.displayName,
					b(Stat.VITALITE, 6, Stat.FORCE, 6, Stat.INTELLIGENCE, 6, Stat.CHANCE, 4),
					p -> lvl(p) >= 200 && RpgAttachments.get(p).clazz().orElse(null) == c && firstOwner(p.level().getServer(), "legende_" + c.id) == null);
		}
		t("fleau_du_crepuscule", "Fléau du Crépuscule", M, false, "Vaincre le Roi du Crépuscule et la Dame de la Nuit", b(Stat.FORCE, 6, Stat.AGILITE, 5, Stat.VITALITE, 5), p -> c(p, "raid_crepuscule") >= 1);
		t("elu_des_elements", "Élu des Éléments", L, false, "Réussir l'Épreuve des Éléments au Temple", b(Stat.VITALITE, 4, Stat.INTELLIGENCE, 4), p -> c(p, "epreuve_elements") >= 1);
		t("explorateur", "Explorateur", R, false, "Découvrir 5 grands lieux de la région", b(Stat.AGILITE, 2, Stat.CHANCE, 2), p -> c(p, "decouvertes") >= 5);
		t("cartographe_du_royaume", "Cartographe du royaume", E, false, "Découvrir tous les grands lieux de la région",
				b(Stat.AGILITE, 3, Stat.CHANCE, 3, Stat.SAGESSE, 3), p -> c(p, "decouvertes") >= 10);
		t("grand_voyageur", "Grand voyageur", ItemRarity.LEGENDAIRE, false, "Découvrir tous les lieux du monde, capitales et merveilles des royaumes comprises",
				b(Stat.AGILITE, 5, Stat.CHANCE, 5, Stat.SAGESSE, 5), p -> c(p, "decouvertes") >= com.carlostm2.rpgmod.event.Discoveries.NAMES.size());
		t("duelliste", "Duelliste", R, false, "Gagner un duel au Cercle des Duellistes", b(Stat.FORCE, 2, Stat.AGILITE, 2), p -> c(p, "duels_gagnes") >= 1);
		t("maitre_d_armes", "Maître d'armes", L, true, "Gagner 25 duels", b(Stat.FORCE, 5, Stat.AGILITE, 5, Stat.VITALITE, 4), p -> c(p, "duels_gagnes") >= 25);
		t("tueur_de_titan", "Tueur de titan", E, false, "Participer à la chute du Titan des Éléments", b(Stat.FORCE, 3, Stat.VITALITE, 3), p -> c(p, "titans") >= 1);
		t("fleau_des_titans", "Fléau des titans", R, true, "Abattre 10 fois le Titan des Éléments", b(Stat.FORCE, 4, Stat.INTELLIGENCE, 4), p -> c(p, "titans") >= 10);
		t("heros_de_la_semaine", "Héros de la semaine", E, false, "Terminer les trois défis d'une semaine", b(Stat.CHANCE, 3, Stat.SAGESSE, 3), p -> c(p, "hebdo") >= 1);
		t("gardien_des_failles", "Gardien des failles", R, false, "Refermer 5 failles dimensionnelles", b(Stat.INTELLIGENCE, 2, Stat.SAGESSE, 2), p -> c(p, "failles") >= 5);
		t("fleau_des_failles", "Fléau des failles", E, false, "Refermer 25 failles dimensionnelles", b(Stat.INTELLIGENCE, 4, Stat.SAGESSE, 4, Stat.VITALITE, 2), p -> c(p, "failles") >= 25);
		t("gladiateur", "Gladiateur", R, false, "Remporter 5 fois l'Arène des Champions", b(Stat.FORCE, 2, Stat.VITALITE, 2), p -> c(p, "arene") >= 5);
		t("champion_de_l_arene", "Champion de l'arène", E, false, "Remporter 25 fois l'Arène des Champions", b(Stat.FORCE, 4, Stat.VITALITE, 4, Stat.AGILITE, 2), p -> c(p, "arene") >= 25);
		t("maitre_des_sept", "Maître des Sept", M, false, "Réussir 10 fois l'Épreuve des Éléments", b(Stat.VITALITE, 6, Stat.FORCE, 5, Stat.INTELLIGENCE, 5), p -> c(p, "epreuve_elements") >= 10);
		t("gardien_du_temps", "Arrêteur du Temps", L, true, "Vaincre le Gardien du Temps", b(Stat.AGILITE, 4, Stat.SAGESSE, 4), p -> c(p, "element_temps") >= 1);
		t("gardien_de_l_espace", "Arpenteur des étoiles", L, true, "Vaincre le Gardien de l'Espace", b(Stat.INTELLIGENCE, 4, Stat.AGILITE, 4), p -> c(p, "element_espace") >= 1);
		t("fusion_vide", "Porteur du Vide", L, false, "Fusionner lumière et ombre", b(Stat.INTELLIGENCE, 5, Stat.FORCE, 3), p -> c(p, "fusion_vide") >= 1);
		t("fusion_eternite", "Éternel", L, true, "Fusionner lumière et Temps", b(Stat.VITALITE, 5, Stat.SAGESSE, 3), p -> c(p, "fusion_eternite") >= 1);
		t("fusion_abime", "Seigneur de l'Abîme", M, true, "Fusionner ombre et Espace (un seul par serveur)", b(Stat.FORCE, 6, Stat.INTELLIGENCE, 6), p -> c(p, "fusion_abime") >= 1);
		t("disciplines", "Discipliné", E, false, "Finir les quêtes quotidiennes 7 jours d'affilée", b(Stat.SAGESSE, 3, Stat.VITALITE, 2), p -> c(p, "serie_7") >= 1);
		t("enfant_lune_de_sang", "Enfant de la lune de sang", E, true, "Abattre 100 monstres pendant des lunes de sang", b(Stat.FORCE, 3, Stat.CHANCE, 2), p -> c(p, "lune_de_sang") >= 100);
		t("tueur_de_titans", "Tueur de titans", L, false, "Participer à la chute d'un boss mondial", b(Stat.FORCE, 4, Stat.VITALITE, 4), p -> c(p, "boss_mondiaux") >= 1);
		t("grimpeur", "Grimpeur", R, false, "Franchir le 10e étage de la Tour", b(Stat.AGILITE, 2, Stat.VITALITE, 1), p -> com.carlostm2.rpgmod.tower.Towers.best(p) >= 10);
		t("habitue_de_la_tour", "Habitué de la Tour", E, false, "Franchir le 25e étage de la Tour", b(Stat.AGILITE, 3, Stat.FORCE, 2), p -> com.carlostm2.rpgmod.tower.Towers.best(p) >= 25);
		t("regard_des_abysses", "Celui qui a vu les Abysses", L, false, "Franchir le 50e étage de la Tour", b(Stat.VITALITE, 5, Stat.FORCE, 3), p -> com.carlostm2.rpgmod.tower.Towers.best(p) >= 50);
		t("sommet_de_la_tour", "Celui qui a vu le sommet", M, false, "Franchir le 100e étage de la Tour", b(Stat.VITALITE, 8, Stat.FORCE, 5, Stat.AGILITE, 5), p -> com.carlostm2.rpgmod.tower.Towers.best(p) >= 100);
		t("fleau_des_abysses", "Fléau des Abysses", M, false, "Abattre le Dévoreur des Abysses", b(Stat.FORCE, 6, Stat.VITALITE, 6, Stat.CHANCE, 4), p -> c(p, "devoreur") >= 1);
		t("nettoyeur", "Nettoyeur", R, false, "Nettoyer 5 forts de brigands ou cryptes", b(Stat.FORCE, 2, Stat.VITALITE, 1), p -> c(p, "forts") + c(p, "cryptes") >= 5);
		t("briseur_de_raids", "Briseur de raids", E, false, "Réussir un raid", b(Stat.VITALITE, 2, Stat.FORCE, 2), p -> c(p, "raids") >= 1);
		// Légendaires
		t("seigneur_des_raids", "Seigneur des raids", L, false, "Réussir les 3 raids",
				b(Stat.FORCE, 4, Stat.VITALITE, 4), p -> c(p, "raid_assaut_des_fletris") >= 1 && c(p, "raid_coeur_gele") >= 1 && c(p, "raid_eclipse_du_neant") >= 1);
		t("heros", "Héros d'Aldoria", L, false, "Terminer l'histoire principale", b(Stat.FORCE, 3, Stat.INTELLIGENCE, 3, Stat.VITALITE, 3),
				p -> Quests.data(p).isDone("main_13"));
		t("conquerant", "Conquérant", L, false, "Terminer les 10 donjons", b(Stat.FORCE, 5), p -> dungeonsDistinct(p) >= 10);
		t("fleau_des_boss", "Fléau des boss", L, false, "Vaincre 25 boss", b(Stat.CHANCE, 5), p -> c(p, "boss") >= 25);
		t("millionnaire", "Millionnaire", L, true, "Avoir 100 or dans sa bourse", b(Stat.CHANCE, 5), p -> Economy.purse(p) >= 1_000_000);
		// Mythiques
		t("legende", "Légende vivante", M, false, "Atteindre le niveau 100",
				b(Stat.FORCE, 5, Stat.AGILITE, 5, Stat.INTELLIGENCE, 5, Stat.VITALITE, 5, Stat.SAGESSE, 5, Stat.CHANCE, 5), p -> lvl(p) >= 100);
		t("passe_seuil", "Passe-Seuil", L, false, "Vaincre l'Avatar élémentaire (quêtes « Les Seuils »)", b(Stat.SAGESSE, 4, Stat.VITALITE, 4),
				p -> com.carlostm2.rpgmod.quest.Quests.data(p).isDone("seuil_2"));
		t("lumiere_des_ombres", "Lumière des Ombres", M, false, "Vaincre le Roi des Ombres (quêtes « Les Seuils »)", b(Stat.SAGESSE, 6, Stat.FORCE, 4, Stat.INTELLIGENCE, 4),
				p -> com.carlostm2.rpgmod.quest.Quests.data(p).isDone("seuil_4"));
		t("revenu_des_profondeurs", "Revenu des profondeurs", M, false, "Vaincre l'Engloutisseur (dernier Seuil)",
				b(Stat.FORCE, 8, Stat.AGILITE, 8, Stat.INTELLIGENCE, 8, Stat.VITALITE, 8, Stat.SAGESSE, 8, Stat.CHANCE, 8),
				p -> com.carlostm2.rpgmod.quest.Quests.data(p).isDone("seuil_6"));
		t("fleau_des_seuils", "Fléau des Seuils", M, true, "Vaincre 30 fois les boss des mondes (Avatar, Roi des Ombres, Engloutisseur)",
				b(Stat.FORCE, 7, Stat.VITALITE, 7, Stat.CHANCE, 7), p -> c(p, "boss_seuils") >= 30);
		t("grand_maitre_artisan", "Grand maître artisan", L, false, "Atteindre le niveau 200 dans un métier d'artisanat", b(Stat.INTELLIGENCE, 5, Stat.SAGESSE, 5),
				p -> { for (var pr : com.carlostm2.rpgmod.prof.Profession.values()) if (pr.crafting && com.carlostm2.rpgmod.prof.Professions.level100(p, pr) >= 100) return true; return false; });
		t("grand_recolteur", "Grand récolteur", L, false, "Atteindre le niveau 200 dans un métier de récolte", b(Stat.VITALITE, 5, Stat.CHANCE, 5),
				p -> { for (var pr : com.carlostm2.rpgmod.prof.Profession.values()) if (!pr.crafting && com.carlostm2.rpgmod.prof.Professions.level100(p, pr) >= 100) return true; return false; });
		t("touche_a_tout", "Touche-à-tout", M, false, "Atteindre le niveau 100 dans les 10 métiers", b(Stat.FORCE, 4, Stat.AGILITE, 4, Stat.INTELLIGENCE, 4, Stat.VITALITE, 4, Stat.SAGESSE, 4, Stat.CHANCE, 4),
				p -> { for (var pr : com.carlostm2.rpgmod.prof.Profession.values()) if (com.carlostm2.rpgmod.prof.Professions.level100(p, pr) < 50) return false; return true; });
		t("orfevre_des_chefs_d_oeuvre", "Orfèvre des chefs-d'œuvre", E, true, "Fabriquer 25 chefs-d'œuvre", b(Stat.CHANCE, 6),
				p -> c(p, "chefs_d_oeuvre") >= 25);
		t("fournisseur_du_royaume", "Fournisseur du royaume", E, true, "Livrer 30 commandes de métier aux villageois", b(Stat.CHANCE, 5, Stat.SAGESSE, 5),
				p -> c(p, "commandes") >= 30);
		t("chercheur_de_tresors", "Chercheur de trésors", E, true, "Faire 25 trouvailles en récoltant", b(Stat.CHANCE, 8),
				p -> c(p, "trouvailles") >= 25);
		t("encyclopedie_vivante", "Encyclopédie vivante", E, false, "Fabriquer 60 recettes différentes", b(Stat.INTELLIGENCE, 6, Stat.SAGESSE, 4),
				p -> c(p, "recettes_decouvertes") >= 60);
		t("briseur_du_neant", "Briseur du Néant", M, true, "Vaincre 5 fois le Héraut du Néant", b(Stat.FORCE, 6, Stat.INTELLIGENCE, 6),
				p -> c(p, "heraut") >= 5);
		t("inarretable", "Inarrêtable", M, true, "Vaincre 5000 monstres", b(Stat.VITALITE, 8), p -> c(p, "kills") >= 5000);

		ServerTickEvents.END_SERVER_TICK.register(Titles::tick);
		// Le titre affiché apparaît devant le nom dans le chat.
		net.fabricmc.fabric.api.message.v1.ServerMessageDecoratorEvent.EVENT.register(
				net.fabricmc.fabric.api.message.v1.ServerMessageDecoratorEvent.STYLING_PHASE, (sender, message) -> {
					if (sender == null) return message;
					TitleData d = data(sender);
					Title t = d.shown().isEmpty() ? null : ALL.get(d.shown());
					if (t == null) return message;
					return Component.literal("[" + t.name() + (d.first(t.id()) ? " ★" : "") + "] ").withStyle(st -> st.withColor(t.rarity().color))
							.append(message);
				});
	}

	/** Bonus de stat de tous les titres obtenus. */
	public static int bonus(Player p, Stat s) {
		TitleData d = data(p);
		int total = 0;
		for (Map.Entry<String, Boolean> e : d.unlocked().entrySet()) {
			Title t = ALL.get(e.getKey());
			if (t != null) total += t.bonus(s, e.getValue());
		}
		return total;
	}

	public static void count(ServerPlayer p, String key, int amount) {
		set(p, data(p).add(key, amount));
		com.carlostm2.rpgmod.event.Daily.onCount(p, key, amount);
		com.carlostm2.rpgmod.event.Weekly.onCount(p, key, amount);
	}

	public static void show(ServerPlayer p, String id) {
		if (id.isEmpty() || data(p).has(id)) set(p, data(p).show(id));
	}

	/** Toutes les secondes : vérifie les conditions de chaque joueur. */
	private static void tick(MinecraftServer server) {
		// Toutes les 5 s : obtenir un titre quelques secondes plus tard ne change rien, et c'est 5 fois moins de calculs.
		if (server.getTickCount() % 100 != 0) return;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (!RpgAttachments.get(p).hasClass()) continue;
			for (Title t : ALL.values()) {
				if (data(p).has(t.id())) continue;
				try {
					if (t.test().test(p)) unlock(server, p, t);
				} catch (RuntimeException ignored) {
				}
			}
		}
	}

	private static void unlock(MinecraftServer server, ServerPlayer p, Title t) {
		ServerLevel ow = server.overworld();
		Map<String, String> firsts = new HashMap<>(((AttachmentTarget) ow).getAttachedOrCreate(FIRSTS));
		boolean first = !firsts.containsKey(t.id());
		if (first) {
			firsts.put(t.id(), p.getName().getString());
			((AttachmentTarget) ow).setAttached(FIRSTS, firsts);
		}
		set(p, data(p).unlock(t.id(), first));
		StatEffects.apply(p);
		int color = t.rarity().color;
		Component name = Component.literal("« " + t.name() + " »").withStyle(st -> st.withColor(color).withBold(true));
		Component msg = first
				? Component.literal("★ " + p.getName().getString() + " est le PREMIER à obtenir le titre ").withStyle(ChatFormatting.GOLD).append(name)
				.append(Component.literal(" (bonus renforcé : " + t.bonusText(true) + ")").withStyle(ChatFormatting.GRAY))
				: Component.literal(p.getName().getString() + " a obtenu le titre ").withStyle(ChatFormatting.GRAY).append(name)
				.append(Component.literal(" (" + t.bonusText(false) + ")").withStyle(ChatFormatting.DARK_GRAY));
		for (ServerPlayer o : server.getPlayerList().getPlayers()) com.carlostm2.rpgmod.net.Ui.say(o, msg);
		p.level().playSound(null, p.blockPosition(), first ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.PLAYER_LEVELUP,
				SoundSource.PLAYERS, 1f, 1f);
	}

	/** Qui a été le premier (côté serveur, pour l'affichage). */
	public static String firstOwner(MinecraftServer server, String id) {
		return ((AttachmentTarget) server.overworld()).getAttachedOrCreate(FIRSTS).get(id);
	}
}
