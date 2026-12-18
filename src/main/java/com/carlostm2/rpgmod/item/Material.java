package com.carlostm2.rpgmod.item;

/**
 * Matériaux d'artisanat : butin des monstres et récoltes. Chacun a une rareté et un niveau (le palier
 * de recettes où il sert). {@code source} est affiché dans l'infobulle.
 */
public enum Material {
	// Monstres.
	CHAIR_PUTRIDE("chair_putride", "Chair putride", ItemRarity.COMMUN, 1, "Goules des marais"),
	COEUR_DE_GOULE("coeur_de_goule", "Cœur de goule", ItemRarity.RARE, 13, "Goules des marais"),
	SOIE_TISSEUSE("soie_tisseuse", "Soie tisseuse", ItemRarity.COMMUN, 1, "Araignées tisseuses, araignées"),
	GLANDE_VENIMEUSE("glande_venimeuse", "Glande venimeuse", ItemRarity.RARE, 31, "Araignées tisseuses"),
	INSIGNE_DE_BRIGAND("insigne_de_brigand", "Insigne de brigand", ItemRarity.COMMUN, 12, "Brigands des steppes"),
	LAME_EBRECHEE("lame_ebrechee", "Lame ébréchée", ItemRarity.RARE, 14, "Brigands des steppes"),
	SPORE_EXPLOSIVE("spore_explosive", "Spore explosive", ItemRarity.COMMUN, 17, "Champignons explosifs, creepers"),
	PLUME_SYLVESTRE("plume_sylvestre", "Plume sylvestre", ItemRarity.COMMUN, 33, "Archers sylvestres, squelettes"),
	CROC_DE_RODEUR("croc_de_rodeur", "Croc de rôdeur", ItemRarity.COMMUN, 42, "Rôdeurs de jungle"),
	PELAGE_TACHETE("pelage_tachete", "Pelage tacheté", ItemRarity.RARE, 44, "Rôdeurs de jungle"),
	ECORCE_ANCIENNE("ecorce_ancienne", "Écorce ancienne", ItemRarity.RARE, 48, "Anciens de la forêt sombre"),
	COEUR_DE_L_ANCIEN("coeur_de_l_ancien", "Cœur de l'Ancien", ItemRarity.EPIQUE, 63, "Anciens de la forêt sombre"),
	BANDELETTES("bandelettes", "Bandelettes", ItemRarity.COMMUN, 61, "Momies des sables, zombies"),
	AMULETTE_DES_SABLES("amulette_des_sables", "Amulette des sables", ItemRarity.RARE, 59, "Momies des sables"),
	ESSENCE_DE_GIVRE("essence_de_givre", "Essence de givre", ItemRarity.RARE, 57, "Spectres de givre"),
	FOURRURE_DE_YETI("fourrure_de_yeti", "Fourrure de yéti", ItemRarity.COMMUN, 76, "Yétis"),
	CORNE_DE_YETI("corne_de_yeti", "Corne de yéti", ItemRarity.EPIQUE, 91, "Yétis"),
	// Tous les monstres, selon leur niveau.
	ECUSSON_DECHU("ecusson_dechu", "Écusson déchu", ItemRarity.COMMUN, 18, "Chevaliers déchus"),
	ACIER_MAUDIT("acier_maudit", "Acier maudit", ItemRarity.RARE, 28, "Chevaliers déchus"),
	FIOLE_TROUBLE("fiole_trouble", "Fiole trouble", ItemRarity.COMMUN, 23, "Sorcières des marais"),
	MANDRAGORE("mandragore", "Mandragore", ItemRarity.RARE, 33, "Sorcières des marais"),
	GELEE_TOXIQUE("gelee_toxique", "Gelée toxique", ItemRarity.COMMUN, 21, "Vases toxiques"),
	CROC_VENIMEUX("croc_venimeux", "Croc venimeux", ItemRarity.COMMUN, 57, "Araignées des cavernes"),
	CENDRE_VIVE("cendre_vive", "Cendre vive", ItemRarity.COMMUN, 58, "Esprits de braise"),
	COEUR_DE_BRAISE("coeur_de_braise", "Cœur de braise", ItemRarity.EPIQUE, 69, "Esprits de braise"),
	CUIR_DES_BADLANDS("cuir_des_badlands", "Cuir des badlands", ItemRarity.COMMUN, 58, "Bêtes des badlands"),
	CORNE_DE_BETE("corne_de_bete", "Corne de bête", ItemRarity.RARE, 72, "Bêtes des badlands"),
	PARCHEMIN_INTERDIT("parchemin_interdit", "Parchemin interdit", ItemRarity.RARE, 81, "Cultistes du Néant"),
	OEIL_DU_NEANT("oeil_du_neant", "Œil du Néant", ItemRarity.EPIQUE, 87, "Cultistes du Néant"),
	// Pêche, ferme, cuisine et récoltes avancées (métiers v2).
	ECAILLE_IRISEE("ecaille_iridescente", "Écaille irisée", ItemRarity.COMMUN, 1, "Pêche"),
	POISSON_LUNE("poisson_lune", "Poisson-lune", ItemRarity.RARE, 17, "Pêche (la nuit)"),
	PERLE_DES_PROFONDEURS("perle_des_profondeurs", "Perle des profondeurs", ItemRarity.RARE, 34, "Pêche"),
	ANGUILLE_ABYSSALE("anguille_abyssale", "Anguille abyssale", ItemRarity.EPIQUE, 72, "Pêche (niveau 48+)"),
	BLE_DORE("ble_dore", "Blé doré", ItemRarity.COMMUN, 1, "Récoltes mûres"),
	EPICE_SOLAIRE("epice_solaire", "Épice solaire", ItemRarity.RARE, 28, "Récoltes mûres (niveau 16+)"),
	RACINE_DE_SANG("racine_de_sang", "Racine de sang", ItemRarity.RARE, 46, "Récoltes : betteraves et verrues du Nether"),
	MIEL_ROYAL("miel_royal", "Miel royal", ItemRarity.EPIQUE, 63, "Récoltes mûres (niveau 41+)"),
	VIANDE_DE_BETE("viande_de_bete", "Viande de bête", ItemRarity.COMMUN, 13, "Animaux, bêtes, yétis, rôdeurs"),
	RESINE_AMBREE("resine_ambree", "Résine ambrée", ItemRarity.RARE, 42, "Bûcheronnage (niveau 18+)"),
	PEPITE_D_ASTRITE("pepite_d_astrite", "Pépite d'astrite", ItemRarity.EPIQUE, 76, "Minage : minerais profonds (niveau 38+)"),
	LOTUS_DES_CIMES("lotus_des_cimes", "Lotus des cimes", ItemRarity.EPIQUE, 69, "Herboristerie : fleurs en altitude (niveau 42+)"),
	// Ingrédients de monstres (trois paliers par famille) et minerais des nouveaux gisements.
	CHAIR_RANCE("chair_rance", "Chair rance", ItemRarity.COMMUN, 1, "Zombies, noyés, zombies du désert"),
	CERVELLE_PUTREFIEE("cervelle_putrefiee", "Cervelle putréfiée", ItemRarity.RARE, 28, "Zombies de niveau 28+"),
	COEUR_DE_REVENANT("coeur_de_revenant", "Cœur de revenant", ItemRarity.EPIQUE, 57, "Zombies de niveau 57+"),
	OS_POLI("os_poli", "Os poli", ItemRarity.COMMUN, 1, "Squelettes, vagabonds, embourbés"),
	MOELLE_SPECTRALE("moelle_spectrale", "Moelle spectrale", ItemRarity.RARE, 33, "Squelettes de niveau 33+"),
	CRANE_DE_LICHE("crane_de_liche", "Crâne de liche", ItemRarity.EPIQUE, 61, "Squelettes de niveau 61+"),
	PATTE_D_ARAIGNEE("patte_d_araignee", "Patte d'araignée", ItemRarity.COMMUN, 1, "Araignées"),
	OEIL_A_FACETTES("oeil_a_facettes", "Œil à facettes", ItemRarity.RARE, 32, "Araignées de niveau 32+"),
	SOIE_DE_REINE("soie_de_reine", "Soie de reine", ItemRarity.EPIQUE, 58, "Araignées de niveau 58+"),
	POUDRE_INSTABLE("poudre_instable", "Poudre instable", ItemRarity.COMMUN, 1, "Creepers"),
	NOYAU_D_ETINCELLES("noyau_d_etincelles", "Noyau d'étincelles", ItemRarity.RARE, 33, "Creepers de niveau 33+"),
	COEUR_DETONANT("coeur_detonant", "Cœur détonant", ItemRarity.EPIQUE, 59, "Creepers de niveau 59+"),
	PERLE_FISSUREE("perle_fissuree", "Perle fissurée", ItemRarity.COMMUN, 13, "Endermen"),
	CRISTAL_DU_VIDE("cristal_du_vide", "Cristal du vide", ItemRarity.RARE, 33, "Endermen de niveau 33+"),
	ESSENCE_D_ENDER("essence_d_ender", "Essence d'ender", ItemRarity.EPIQUE, 62, "Endermen de niveau 62+"),
	HERBE_MAUDITE("herbe_maudite", "Herbe maudite", ItemRarity.COMMUN, 7, "Sorcières"),
	FIOLE_DE_MALEFICE("fiole_de_malefice", "Fiole de maléfice", ItemRarity.RARE, 28, "Sorcières de niveau 28+"),
	GRIMOIRE_DECHIRE("grimoire_dechire", "Grimoire déchiré", ItemRarity.EPIQUE, 61, "Sorcières de niveau 61+"),
	GELEE_ELASTIQUE("gelee_elastique", "Gelée élastique", ItemRarity.COMMUN, 1, "Slimes, cubes de magma"),
	NOYAU_DE_GELEE("noyau_de_gelee", "Noyau de gelée", ItemRarity.RARE, 31, "Slimes de niveau 31+"),
	MAGMA_CONDENSE("magma_condense", "Magma condensé", ItemRarity.EPIQUE, 63, "Cubes de magma de niveau 63+"),
	INSIGNE_D_ILLAGEOIS("insigne_d_illageois", "Insigne d'illageois", ItemRarity.COMMUN, 9, "Pillards, vindicateurs, évocateurs"),
	HACHE_RUNIQUE("hache_runique", "Hache runique", ItemRarity.RARE, 32, "Illageois de niveau 32+"),
	TOTEM_BRISE("totem_brise", "Totem brisé", ItemRarity.EPIQUE, 67, "Illageois de niveau 67+"),
	MEMBRANE_DECHIREE("membrane_dechiree", "Membrane déchirée", ItemRarity.COMMUN, 11, "Phantoms"),
	ECAILLE_NOCTURNE("ecaille_nocturne", "Écaille nocturne", ItemRarity.RARE, 42, "Phantoms de niveau 42+"),
	AILE_DU_CAUCHEMAR("aile_du_cauchemar", "Aile du cauchemar", ItemRarity.EPIQUE, 73, "Phantoms de niveau 73+"),
	ECAILLE_PRISMARINE("ecaille_prismarine", "Écaille de prismarine", ItemRarity.RARE, 21, "Gardiens"),
	OEIL_DU_GARDIEN("oeil_du_gardien", "Œil du gardien", ItemRarity.EPIQUE, 53, "Gardiens de niveau 53+"),
	CENDRE_DE_BLAZE("cendre_de_blaze", "Cendre de blaze", ItemRarity.RARE, 22, "Blazes"),
	COEUR_DE_BLAZE("coeur_de_blaze", "Cœur de blaze", ItemRarity.EPIQUE, 57, "Blazes de niveau 57+"),
	OS_CARBONISE("os_carbonise", "Os carbonisé", ItemRarity.COMMUN, 21, "Squelettes wither, piglins"),
	PEPITE_DE_BASTION("pepite_de_bastion", "Pépite de bastion", ItemRarity.RARE, 42, "Piglins et brutes de niveau 42+"),
	DEFENSE_DE_HOGLIN("defense_de_hoglin", "Défense de hoglin", ItemRarity.EPIQUE, 72, "Hoglins et brutes de niveau 72+"),
	RUNE_ANTIQUE("rune_antique", "Rune antique", ItemRarity.LEGENDAIRE, 83, "Tous les monstres de niveau 83+ (très rare)"),
	LARME_DE_L_ABYSSE("larme_de_l_abysse", "Larme de l'abysse", ItemRarity.LEGENDAIRE, 88, "Monstres des Abysses (très rare)"),
	CRISTAL_DE_LUMICITE("cristal_de_lumicite", "Cristal de lumicite", ItemRarity.COMMUN, 3, "Minage : lumicite (Overworld, en hauteur)"),
	ORICHALQUE_BRUT("orichalque_brut", "Orichalque brut", ItemRarity.RARE, 28, "Minage : orichalque (Mineur 13+)"),
	ADAMANTITE_BRUTE("adamantite_brute", "Adamantite brute", ItemRarity.RARE, 44, "Minage : adamantite, sous la couche 0 (Mineur 28+)"),
	INFERNITE_BRUTE("infernite_brute", "Infernite brute", ItemRarity.EPIQUE, 68, "Minage : infernite, dans le Nether (Mineur 47+)"),
	ASTRALITE_BRUTE("astralite_brute", "Astralite brute", ItemRarity.EPIQUE, 82, "Minage : astralite, dans l'End (Mineur 61+)"),
	PYROLITHE_BRUTE("pyrolithe_brute", "Pyrolithe brute", ItemRarity.EPIQUE, 105, "Minage : pyrolithe, dans le basalte et la pierre noire du Nether (Mineur 70+)"),
	SANGUINITE("sanguinite", "Sanguinite", ItemRarity.LEGENDAIRE, 120, "Minage : sanguinite, dans le sable et la terre des âmes du Nether (Mineur 82+)"),
	NEANTITE_BRUTE("neantite_brute", "Néantite brute", ItemRarity.LEGENDAIRE, 155, "Minage : néantite, dans la pierre de l'End (Mineur 92+)"),
	ETHERIUM("etherium", "Éthérium", ItemRarity.MYTHIQUE, 175, "Minage : éthérium, rare, dans la pierre de l'End (Mineur 100)"),
	GLACITE_BRUTE("glacite_brute", "Glacite brute", ItemRarity.EPIQUE, 98, "Minage : glacite, dans l'ardoise des biomes enneigés (Mineur 95+)"),
	TITANITE_BRUTE("titanite_brute", "Titanite brute", ItemRarity.LEGENDAIRE, 140, "Minage : titanite, tout au fond de l'ardoise (Mineur 100)"),
	SPECTRITE("spectrite", "Spectrite", ItemRarity.LEGENDAIRE, 165, "Minage : spectrite, dans la pierre de l'End (Mineur 100)"),
	FULGURITE("fulgurite", "Fulgurite", ItemRarity.LEGENDAIRE, 186, "Minage : fulgurite, au sommet des montagnes (Mineur 100)"),
	ASCENDIUM("ascendium", "Ascendium", ItemRarity.MYTHIQUE, 197, "Minage : ascendium, très rare, dans la pierre de l'End (Mineur 100)"),
	FRAGMENT_D_AME("fragment_d_ame", "Fragment d'âme", ItemRarity.RARE, 1, "Tous les monstres"),
	ECLAT_RUNIQUE("eclat_runique", "Éclat runique", ItemRarity.RARE, 63, "Monstres de niveau 63+"),
	PLUME_CELESTE("plume_celeste", "Plume céleste", ItemRarity.EPIQUE, 78, "Monstres de niveau 78+"),
	FRAGMENT_ABYSSAL("fragment_abyssal", "Fragment abyssal", ItemRarity.EPIQUE, 89, "Monstres de niveau 89+"),
	CRISTAL_ELEMENTAIRE("cristal_elementaire", "Cristal élémentaire", ItemRarity.LEGENDAIRE, 51, "Monstres de niveau 51+ (très rare)"),
	ETOILE_DU_NEANT("etoile_du_neant", "Étoile du néant", ItemRarity.MYTHIQUE, 82, "Monstres de niveau 82+ (extrêmement rare)"),
	// Ascension (niveaux 100 à 200) : un matériau par palier d'arme.
	ECLAT_PRIMORDIAL("eclat_primordial", "Éclat primordial", ItemRarity.EPIQUE, 112, "Monstres de niveau 112+"),
	POUSSIERE_D_ETOILE("poussiere_d_etoile", "Poussière d'étoile", ItemRarity.EPIQUE, 131, "Monstres de niveau 131+ (l'End en regorge)"),
	SABLE_DU_TEMPS("sable_du_temps", "Sable du temps", ItemRarity.LEGENDAIRE, 153, "Monstres de niveau 153+, Gardien du Temps"),
	CENDRE_D_ECLIPSE("cendre_d_eclipse", "Cendre d'éclipse", ItemRarity.LEGENDAIRE, 174, "Monstres de niveau 174+"),
	LARME_DIVINE("larme_divine", "Larme divine", ItemRarity.MYTHIQUE, 193, "Monstres de niveau 193+ (rare), Gardien de l'Espace"),
	// Forgemagie (à la Dofus) : modifier les jets d'un équipement.
	RUNE_DE_FORGEMAGIE("rune_de_forgemagie", "Rune de forgemagie", ItemRarity.RARE, 30, "Monstres de niveau 30+ (peu commun). Clic droit, l'équipement en main gauche"),
	RUNE_EXOTIQUE("rune_exotique", "Rune exotique", ItemRarity.LEGENDAIRE, 100, "Monstres de niveau 100+ (très rare). Clic droit, l'équipement en main gauche"),
	RUNE_DE_PURIFICATION("rune_de_purification", "Rune de purification", ItemRarity.EPIQUE, 60, "Monstres de niveau 60+ (rare) ou Joaillier. Efface un malus élémentaire : clic droit, l'équipement en main gauche"),
	// Récoltes.
	MINERAI_DE_MITHRIL("minerai_de_mithril", "Minerai de mithril", ItemRarity.RARE, 18, "Minage : minerais de fer"),
	ECLAT_D_OBSIDIENNE("eclat_d_obsidienne", "Éclat d'obsidienne", ItemRarity.RARE, 44, "Minage : minerais des profondeurs, obsidienne"),
	GEMME_BRUTE("gemme_brute", "Gemme brute", ItemRarity.EPIQUE, 72, "Minage : diamant, émeraude, lapis, redstone"),
	CRISTAL_DRACONIQUE("cristal_draconique", "Cristal draconique", ItemRarity.LEGENDAIRE, 87, "Minage : tous les minerais (très rare)"),
	BOIS_ANCIEN("bois_ancien", "Bois ancien", ItemRarity.COMMUN, 1, "Bûcheronnage : bûches"),
	SEVE_DOREE("seve_doree", "Sève dorée", ItemRarity.RARE, 32, "Bûcheronnage : bûches (rare)"),
	HERBE_MEDICINALE("herbe_medicinale", "Herbe médicinale", ItemRarity.COMMUN, 1, "Herboristerie : herbes, fougères, fleurs"),
	FLEUR_DE_LUNE("fleur_de_lune", "Fleur de lune", ItemRarity.RARE, 32, "Herboristerie : fleurs (rare)"),
	CHAMPIGNON_LUMINEUX("champignon_lumineux", "Champignon lumineux", ItemRarity.RARE, 17, "Herboristerie : champignons"),
	BAIE_SAUVAGE("baie_sauvage", "Baie sauvage", ItemRarity.COMMUN, 5, "Herboristerie : buissons de baies"),
	VARECH_LUMINESCENT("varech_luminescent", "Varech luminescent", ItemRarity.RARE, 20, "Herboristerie : varech et herbes marines (Herboriste 15+)"),
	TRUFFE_DES_BRAISES("truffe_des_braises", "Truffe des braises", ItemRarity.EPIQUE, 100, "Herboristerie : champignons et racines du Nether (Herboriste 55+)"),
	FRUIT_DU_VIDE("fruit_du_vide", "Fruit du vide", ItemRarity.LEGENDAIRE, 150, "Herboristerie : plantes de chorus de l'End (Herboriste 75+)"),
	PETALE_D_ETHER("petale_d_ether", "Pétale d'éther", ItemRarity.MYTHIQUE, 175, "Herboristerie : fleurs de chorus de l'End, rare (Herboriste 90+)"),
	COEUR_DE_MAGMA("coeur_de_magma", "Cœur de magma", ItemRarity.EPIQUE, 100, "Monstres du Nether de niveau 100+"),
	ECAILLE_D_OMBRE("ecaille_d_ombre", "Écaille d'ombre", ItemRarity.LEGENDAIRE, 150, "Monstres de l'End de niveau 150+"),
	// Emblèmes de classe : servent à forger les panoplies de classe.
	EMBLEME_GUERRIER("embleme_guerrier", "Emblème du Guerrier", ItemRarity.LEGENDAIRE, 130, "Boss de niveau 120+ (classe du joueur). Panoplie de classe chez l'Armurier"),
	EMBLEME_GARDIEN("embleme_gardien", "Emblème du Gardien", ItemRarity.LEGENDAIRE, 130, "Boss de niveau 120+ (classe du joueur). Panoplie de classe chez l'Armurier"),
	EMBLEME_VOLEUR("embleme_voleur", "Emblème du Voleur", ItemRarity.LEGENDAIRE, 130, "Boss de niveau 120+ (classe du joueur). Panoplie de classe chez l'Armurier"),
	EMBLEME_MOINE("embleme_moine", "Emblème du Moine", ItemRarity.LEGENDAIRE, 130, "Boss de niveau 120+ (classe du joueur). Panoplie de classe chez l'Armurier"),
	EMBLEME_CHASSEUR("embleme_chasseur", "Emblème du Chasseur", ItemRarity.LEGENDAIRE, 130, "Boss de niveau 120+ (classe du joueur). Panoplie de classe chez l'Armurier"),
	EMBLEME_MAGE("embleme_mage", "Emblème du Mage", ItemRarity.LEGENDAIRE, 130, "Boss de niveau 120+ (classe du joueur). Panoplie de classe chez l'Armurier"),
	EMBLEME_LANCIER("embleme_lancier", "Emblème du Lancier", ItemRarity.LEGENDAIRE, 130, "Boss de niveau 120+ (classe du joueur). Panoplie de classe chez l'Armurier"),
	EMBLEME_FAUCHEUR("embleme_faucheur", "Emblème du Faucheur", ItemRarity.LEGENDAIRE, 130, "Boss de niveau 120+ (classe du joueur). Panoplie de classe chez l'Armurier"),
	EMBLEME_INVOCATEUR("embleme_invocateur", "Emblème du Invocateur", ItemRarity.LEGENDAIRE, 130, "Boss de niveau 120+ (classe du joueur). Panoplie de classe chez l'Armurier"),
	EMBLEME_MECANICIEN("embleme_mecanicien", "Emblème du Mécanicien", ItemRarity.LEGENDAIRE, 130, "Boss de niveau 120+ (classe du joueur). Panoplie de classe chez l'Armurier");

	public final String id;
	public final String displayName;
	public final ItemRarity rarity;
	public final int level;
	public final String source;

	/** Emblème d'une classe (même ordre que {@link com.carlostm2.rpgmod.rpg.RpgClass}). */
	public static Material emblem(com.carlostm2.rpgmod.rpg.RpgClass c) {
		// Sans-Classe n'a pas d'emblème propre : celui du Guerrier sert de base.
		return valueOf("EMBLEME_" + (c == com.carlostm2.rpgmod.rpg.RpgClass.SANS_CLASSE ? "GUERRIER" : c.name()));
	}

	Material(String id, String displayName, ItemRarity rarity, int level, String source) {
		this.id = id;
		this.displayName = displayName;
		this.rarity = rarity;
		this.level = level;
		this.source = source;
	}
}
