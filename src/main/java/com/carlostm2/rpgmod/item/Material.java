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
