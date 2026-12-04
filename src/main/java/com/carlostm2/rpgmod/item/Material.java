package com.carlostm2.rpgmod.item;

/**
 * Matériaux d'artisanat : butin des monstres et récoltes. Chacun a une rareté et un niveau (le palier
 * de recettes où il sert). {@code source} est affiché dans l'infobulle.
 */
public enum Material {
	// Monstres.
	CHAIR_PUTRIDE("chair_putride", "Chair putride", ItemRarity.COMMUN, 1, "Goules des marais"),
	COEUR_DE_GOULE("coeur_de_goule", "Cœur de goule", ItemRarity.RARE, 10, "Goules des marais"),
	SOIE_TISSEUSE("soie_tisseuse", "Soie tisseuse", ItemRarity.COMMUN, 1, "Araignées tisseuses, araignées"),
	GLANDE_VENIMEUSE("glande_venimeuse", "Glande venimeuse", ItemRarity.RARE, 30, "Araignées tisseuses"),
	INSIGNE_DE_BRIGAND("insigne_de_brigand", "Insigne de brigand", ItemRarity.COMMUN, 15, "Brigands des steppes"),
	LAME_EBRECHEE("lame_ebrechee", "Lame ébréchée", ItemRarity.RARE, 15, "Brigands des steppes"),
	SPORE_EXPLOSIVE("spore_explosive", "Spore explosive", ItemRarity.COMMUN, 15, "Champignons explosifs, creepers"),
	PLUME_SYLVESTRE("plume_sylvestre", "Plume sylvestre", ItemRarity.COMMUN, 30, "Archers sylvestres, squelettes"),
	CROC_DE_RODEUR("croc_de_rodeur", "Croc de rôdeur", ItemRarity.COMMUN, 45, "Rôdeurs de jungle"),
	PELAGE_TACHETE("pelage_tachete", "Pelage tacheté", ItemRarity.RARE, 45, "Rôdeurs de jungle"),
	ECORCE_ANCIENNE("ecorce_ancienne", "Écorce ancienne", ItemRarity.RARE, 45, "Anciens de la forêt sombre"),
	COEUR_DE_L_ANCIEN("coeur_de_l_ancien", "Cœur de l'Ancien", ItemRarity.EPIQUE, 60, "Anciens de la forêt sombre"),
	BANDELETTES("bandelettes", "Bandelettes", ItemRarity.COMMUN, 60, "Momies des sables, zombies"),
	AMULETTE_DES_SABLES("amulette_des_sables", "Amulette des sables", ItemRarity.RARE, 60, "Momies des sables"),
	ESSENCE_DE_GIVRE("essence_de_givre", "Essence de givre", ItemRarity.RARE, 60, "Spectres de givre"),
	FOURRURE_DE_YETI("fourrure_de_yeti", "Fourrure de yéti", ItemRarity.COMMUN, 75, "Yétis"),
	CORNE_DE_YETI("corne_de_yeti", "Corne de yéti", ItemRarity.EPIQUE, 90, "Yétis"),
	// Tous les monstres, selon leur niveau.
	ECUSSON_DECHU("ecusson_dechu", "Écusson déchu", ItemRarity.COMMUN, 20, "Chevaliers déchus"),
	ACIER_MAUDIT("acier_maudit", "Acier maudit", ItemRarity.RARE, 30, "Chevaliers déchus"),
	FIOLE_TROUBLE("fiole_trouble", "Fiole trouble", ItemRarity.COMMUN, 20, "Sorcières des marais"),
	MANDRAGORE("mandragore", "Mandragore", ItemRarity.RARE, 30, "Sorcières des marais"),
	GELEE_TOXIQUE("gelee_toxique", "Gelée toxique", ItemRarity.COMMUN, 20, "Vases toxiques"),
	CROC_VENIMEUX("croc_venimeux", "Croc venimeux", ItemRarity.COMMUN, 60, "Araignées des cavernes"),
	CENDRE_VIVE("cendre_vive", "Cendre vive", ItemRarity.COMMUN, 60, "Esprits de braise"),
	COEUR_DE_BRAISE("coeur_de_braise", "Cœur de braise", ItemRarity.EPIQUE, 70, "Esprits de braise"),
	CUIR_DES_BADLANDS("cuir_des_badlands", "Cuir des badlands", ItemRarity.COMMUN, 60, "Bêtes des badlands"),
	CORNE_DE_BETE("corne_de_bete", "Corne de bête", ItemRarity.RARE, 70, "Bêtes des badlands"),
	PARCHEMIN_INTERDIT("parchemin_interdit", "Parchemin interdit", ItemRarity.RARE, 80, "Cultistes du Néant"),
	OEIL_DU_NEANT("oeil_du_neant", "Œil du Néant", ItemRarity.EPIQUE, 85, "Cultistes du Néant"),
	// Pêche, ferme, cuisine et récoltes avancées (métiers v2).
	ECAILLE_IRISEE("ecaille_iridescente", "Écaille irisée", ItemRarity.COMMUN, 1, "Pêche"),
	POISSON_LUNE("poisson_lune", "Poisson-lune", ItemRarity.RARE, 20, "Pêche (la nuit)"),
	PERLE_DES_PROFONDEURS("perle_des_profondeurs", "Perle des profondeurs", ItemRarity.RARE, 35, "Pêche"),
	ANGUILLE_ABYSSALE("anguille_abyssale", "Anguille abyssale", ItemRarity.EPIQUE, 70, "Pêche (niveau 50+)"),
	BLE_DORE("ble_dore", "Blé doré", ItemRarity.COMMUN, 1, "Récoltes mûres"),
	EPICE_SOLAIRE("epice_solaire", "Épice solaire", ItemRarity.RARE, 25, "Récoltes mûres (niveau 15+)"),
	RACINE_DE_SANG("racine_de_sang", "Racine de sang", ItemRarity.RARE, 45, "Récoltes : betteraves et verrues du Nether"),
	MIEL_ROYAL("miel_royal", "Miel royal", ItemRarity.EPIQUE, 60, "Récoltes mûres (niveau 40+)"),
	VIANDE_DE_BETE("viande_de_bete", "Viande de bête", ItemRarity.COMMUN, 10, "Animaux, bêtes, yétis, rôdeurs"),
	RESINE_AMBREE("resine_ambree", "Résine ambrée", ItemRarity.RARE, 40, "Bûcheronnage (niveau 20+)"),
	PEPITE_D_ASTRITE("pepite_d_astrite", "Pépite d'astrite", ItemRarity.EPIQUE, 75, "Minage : minerais profonds (niveau 40+)"),
	LOTUS_DES_CIMES("lotus_des_cimes", "Lotus des cimes", ItemRarity.EPIQUE, 70, "Herboristerie : fleurs en altitude (niveau 40+)"),
	// Ingrédients de monstres (trois paliers par famille) et minerais des nouveaux gisements.
	CHAIR_RANCE("chair_rance", "Chair rance", ItemRarity.COMMUN, 1, "Zombies, noyés, zombies du désert"),
	CERVELLE_PUTREFIEE("cervelle_putrefiee", "Cervelle putréfiée", ItemRarity.RARE, 30, "Zombies de niveau 30+"),
	COEUR_DE_REVENANT("coeur_de_revenant", "Cœur de revenant", ItemRarity.EPIQUE, 60, "Zombies de niveau 60+"),
	OS_POLI("os_poli", "Os poli", ItemRarity.COMMUN, 1, "Squelettes, vagabonds, embourbés"),
	MOELLE_SPECTRALE("moelle_spectrale", "Moelle spectrale", ItemRarity.RARE, 30, "Squelettes de niveau 30+"),
	CRANE_DE_LICHE("crane_de_liche", "Crâne de liche", ItemRarity.EPIQUE, 60, "Squelettes de niveau 60+"),
	PATTE_D_ARAIGNEE("patte_d_araignee", "Patte d'araignée", ItemRarity.COMMUN, 1, "Araignées"),
	OEIL_A_FACETTES("oeil_a_facettes", "Œil à facettes", ItemRarity.RARE, 30, "Araignées de niveau 30+"),
	SOIE_DE_REINE("soie_de_reine", "Soie de reine", ItemRarity.EPIQUE, 60, "Araignées de niveau 60+"),
	POUDRE_INSTABLE("poudre_instable", "Poudre instable", ItemRarity.COMMUN, 1, "Creepers"),
	NOYAU_D_ETINCELLES("noyau_d_etincelles", "Noyau d'étincelles", ItemRarity.RARE, 30, "Creepers de niveau 30+"),
	COEUR_DETONANT("coeur_detonant", "Cœur détonant", ItemRarity.EPIQUE, 60, "Creepers de niveau 60+"),
	PERLE_FISSUREE("perle_fissuree", "Perle fissurée", ItemRarity.COMMUN, 10, "Endermen"),
	CRISTAL_DU_VIDE("cristal_du_vide", "Cristal du vide", ItemRarity.RARE, 35, "Endermen de niveau 35+"),
	ESSENCE_D_ENDER("essence_d_ender", "Essence d'ender", ItemRarity.EPIQUE, 65, "Endermen de niveau 65+"),
	HERBE_MAUDITE("herbe_maudite", "Herbe maudite", ItemRarity.COMMUN, 5, "Sorcières"),
	FIOLE_DE_MALEFICE("fiole_de_malefice", "Fiole de maléfice", ItemRarity.RARE, 30, "Sorcières de niveau 30+"),
	GRIMOIRE_DECHIRE("grimoire_dechire", "Grimoire déchiré", ItemRarity.EPIQUE, 60, "Sorcières de niveau 60+"),
	GELEE_ELASTIQUE("gelee_elastique", "Gelée élastique", ItemRarity.COMMUN, 1, "Slimes, cubes de magma"),
	NOYAU_DE_GELEE("noyau_de_gelee", "Noyau de gelée", ItemRarity.RARE, 30, "Slimes de niveau 30+"),
	MAGMA_CONDENSE("magma_condense", "Magma condensé", ItemRarity.EPIQUE, 60, "Cubes de magma de niveau 60+"),
	INSIGNE_D_ILLAGEOIS("insigne_d_illageois", "Insigne d'illageois", ItemRarity.COMMUN, 10, "Pillards, vindicateurs, évocateurs"),
	HACHE_RUNIQUE("hache_runique", "Hache runique", ItemRarity.RARE, 35, "Illageois de niveau 35+"),
	TOTEM_BRISE("totem_brise", "Totem brisé", ItemRarity.EPIQUE, 65, "Illageois de niveau 65+"),
	MEMBRANE_DECHIREE("membrane_dechiree", "Membrane déchirée", ItemRarity.COMMUN, 10, "Phantoms"),
	ECAILLE_NOCTURNE("ecaille_nocturne", "Écaille nocturne", ItemRarity.RARE, 40, "Phantoms de niveau 40+"),
	AILE_DU_CAUCHEMAR("aile_du_cauchemar", "Aile du cauchemar", ItemRarity.EPIQUE, 70, "Phantoms de niveau 70+"),
	ECAILLE_PRISMARINE("ecaille_prismarine", "Écaille de prismarine", ItemRarity.RARE, 20, "Gardiens"),
	OEIL_DU_GARDIEN("oeil_du_gardien", "Œil du gardien", ItemRarity.EPIQUE, 55, "Gardiens de niveau 55+"),
	CENDRE_DE_BLAZE("cendre_de_blaze", "Cendre de blaze", ItemRarity.RARE, 25, "Blazes"),
	COEUR_DE_BLAZE("coeur_de_blaze", "Cœur de blaze", ItemRarity.EPIQUE, 55, "Blazes de niveau 55+"),
	OS_CARBONISE("os_carbonise", "Os carbonisé", ItemRarity.COMMUN, 20, "Squelettes wither, piglins"),
	PEPITE_DE_BASTION("pepite_de_bastion", "Pépite de bastion", ItemRarity.RARE, 40, "Piglins et brutes de niveau 40+"),
	DEFENSE_DE_HOGLIN("defense_de_hoglin", "Défense de hoglin", ItemRarity.EPIQUE, 70, "Hoglins et brutes de niveau 70+"),
	RUNE_ANTIQUE("rune_antique", "Rune antique", ItemRarity.LEGENDAIRE, 80, "Tous les monstres de niveau 80+ (très rare)"),
	LARME_DE_L_ABYSSE("larme_de_l_abysse", "Larme de l'abysse", ItemRarity.LEGENDAIRE, 90, "Monstres des Abysses (très rare)"),
	CRISTAL_DE_LUMICITE("cristal_de_lumicite", "Cristal de lumicite", ItemRarity.COMMUN, 5, "Minage : lumicite (Overworld, en hauteur)"),
	ORICHALQUE_BRUT("orichalque_brut", "Orichalque brut", ItemRarity.RARE, 25, "Minage : orichalque (Mineur 15+)"),
	ADAMANTITE_BRUTE("adamantite_brute", "Adamantite brute", ItemRarity.RARE, 45, "Minage : adamantite, sous la couche 0 (Mineur 30+)"),
	INFERNITE_BRUTE("infernite_brute", "Infernite brute", ItemRarity.EPIQUE, 65, "Minage : infernite, dans le Nether (Mineur 45+)"),
	ASTRALITE_BRUTE("astralite_brute", "Astralite brute", ItemRarity.EPIQUE, 85, "Minage : astralite, dans l'End (Mineur 60+)"),
	FRAGMENT_D_AME("fragment_d_ame", "Fragment d'âme", ItemRarity.RARE, 1, "Tous les monstres"),
	ECLAT_RUNIQUE("eclat_runique", "Éclat runique", ItemRarity.RARE, 60, "Monstres de niveau 60+"),
	PLUME_CELESTE("plume_celeste", "Plume céleste", ItemRarity.EPIQUE, 75, "Monstres de niveau 75+"),
	FRAGMENT_ABYSSAL("fragment_abyssal", "Fragment abyssal", ItemRarity.EPIQUE, 90, "Monstres de niveau 90+"),
	CRISTAL_ELEMENTAIRE("cristal_elementaire", "Cristal élémentaire", ItemRarity.LEGENDAIRE, 50, "Monstres de niveau 50+ (très rare)"),
	ETOILE_DU_NEANT("etoile_du_neant", "Étoile du néant", ItemRarity.MYTHIQUE, 80, "Monstres de niveau 80+ (extrêmement rare)"),
	// Récoltes.
	MINERAI_DE_MITHRIL("minerai_de_mithril", "Minerai de mithril", ItemRarity.RARE, 15, "Minage : minerais de fer"),
	ECLAT_D_OBSIDIENNE("eclat_d_obsidienne", "Éclat d'obsidienne", ItemRarity.RARE, 45, "Minage : minerais des profondeurs, obsidienne"),
	GEMME_BRUTE("gemme_brute", "Gemme brute", ItemRarity.EPIQUE, 75, "Minage : diamant, émeraude, lapis, redstone"),
	CRISTAL_DRACONIQUE("cristal_draconique", "Cristal draconique", ItemRarity.LEGENDAIRE, 90, "Minage : tous les minerais (très rare)"),
	BOIS_ANCIEN("bois_ancien", "Bois ancien", ItemRarity.COMMUN, 1, "Bûcheronnage : bûches"),
	SEVE_DOREE("seve_doree", "Sève dorée", ItemRarity.RARE, 30, "Bûcheronnage : bûches (rare)"),
	HERBE_MEDICINALE("herbe_medicinale", "Herbe médicinale", ItemRarity.COMMUN, 1, "Herboristerie : herbes, fougères, fleurs"),
	FLEUR_DE_LUNE("fleur_de_lune", "Fleur de lune", ItemRarity.RARE, 30, "Herboristerie : fleurs (rare)"),
	CHAMPIGNON_LUMINEUX("champignon_lumineux", "Champignon lumineux", ItemRarity.RARE, 15, "Herboristerie : champignons");

	public final String id;
	public final String displayName;
	public final ItemRarity rarity;
	public final int level;
	public final String source;

	Material(String id, String displayName, ItemRarity rarity, int level, String source) {
		this.id = id;
		this.displayName = displayName;
		this.rarity = rarity;
		this.level = level;
		this.source = source;
	}
}
