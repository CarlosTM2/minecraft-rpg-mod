package com.carlostm2.rpgmod.client.hud;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.spell.Spell;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;

/** Icône de chaque sort (sprites dans textures/gui/sprites/spell). */
public final class SpellIcons {
	private static final Map<String, String> ICON = new HashMap<>();

	static {
		String[][] m = {
				// Guerrier
				{"frappe_puissante", "sword"}, {"charge", "dash"}, {"cri_de_guerre", "horn"}, {"tourbillon", "tornado"}, {"parade", "shield"},
				{"bond", "boot"}, {"lame_du_jugement", "blade_big"}, {"brise_armure", "sword"}, {"entaille", "drop"}, {"second_souffle", "heart"}, {"lame_d_onde", "wave"},
				// Gardien
				{"coup_assommant", "fist"}, {"provocation", "horn"}, {"posture_defensive", "shield"}, {"seisme", "rock"}, {"interposition", "dash"},
				{"ancrage", "chain"}, {"egide", "dome"}, {"renvoi", "shield"}, {"fortification", "shield"}, {"bastion", "dome"}, {"poussee", "wave"},
				// Voleur
				{"coup_sournois", "dagger"}, {"roulade", "boot"}, {"lancer_de_dagues", "dagger"}, {"lames_empoisonnees", "drop"}, {"pas_de_l_ombre", "swirl"},
				{"invisibilite", "eye"}, {"mille_entailles", "dagger"}, {"bombe_fumigene", "bomb"}, {"marque_mortelle", "target"}, {"vol_a_la_tire", "dagger"}, {"danse_des_lames", "tornado"},
				// Moine
				{"frappe_de_paume", "fist"}, {"concentration", "eye"}, {"meditation", "lotus"}, {"balayage", "wave"}, {"pas_leger", "boot"},
				{"aura_de_serenite", "lotus"}, {"esprit_du_temple", "crown"}, {"chant_de_vigueur", "horn"}, {"points_vitaux", "target"}, {"contre", "fist"}, {"coup_du_ki", "burst"},
				// Chasseur
				{"tir_charge", "arrow"}, {"tir_de_recul", "boot"}, {"pluie_de_fleches", "rain"}, {"fleche_percante", "arrow"}, {"piege_a_machoires", "trap"},
				{"volee", "rain"}, {"oeil_du_faucon", "eye"}, {"marque_du_predateur", "target"}, {"fleche_marquante", "target"}, {"fleche_a_fragmentation", "bomb"}, {"tir_de_precision", "target"},
				// Mage
				{"projectile_arcanique", "orb"}, {"bouclier_de_mana", "dome"}, {"clignement", "swirl"}, {"nova_arcanique", "burst"}, {"chaines_arcaniques", "chain"},
				{"siphon_de_mana", "drop"}, {"tempete_arcanique", "bolt"}, {"sceau_de_pesanteur", "target"}, {"mur_arcanique", "shield"}, {"surcharge", "bolt"}, {"meteore", "meteor"},
				// Lancier
				{"estoc", "spear"}, {"plongeon", "boot"}, {"ligne_de_piques", "rock"}, {"javelot", "spear"}, {"ruee_vers_la_lance", "dash"},
				{"percee", "spear"}, {"foret_de_lances", "rain"}, {"harpon", "chain"}, {"fauchage", "wave"}, {"pluie_de_javelots", "rain"}, {"transpercer", "spear"},
				// Faucheur
				{"fauche", "scythe"}, {"offrande_d_ames", "spirit"}, {"pas_spectral", "swirl"}, {"malediction", "skull"}, {"drain_de_vie", "heart"},
				{"faux_tournoyante", "tornado"}, {"faux_du_trepas", "scythe"}, {"terreur", "skull"}, {"couperet", "scythe"}, {"linceul", "spirit"}, {"moisson", "scythe"},
				// Invocateur
				{"esprit_follet", "spirit"}, {"totem_de_soin", "totem"}, {"lien_spirituel", "chain"}, {"esprit_gardien", "spirit"}, {"echange", "swirl"},
				{"totem_d_entrave", "totem"}, {"totem_ancestral", "totem"}, {"essaim", "spirit"}, {"sacrifice", "burst"}, {"esprit_colosse", "spirit"}, {"tornade_d_esprits", "tornado"},
				// Mécanicien
				{"tourelle", "gear"}, {"cle_a_molette", "wrench"}, {"grenade", "bomb"}, {"mine", "bomb"}, {"grappin", "chain"},
				{"bouclier_deployable", "shield"}, {"forteresse_mecanique", "cannon"}, {"turbo", "gear"}, {"filet", "net"}, {"drone", "drone"}, {"obus", "cannon"},
		};
		for (String[] e : m) ICON.put(e[0], e[1]);
	}

	private SpellIcons() {
	}

	public static Identifier of(Spell s) {
		return of(s.id());
	}

	public static Identifier of(String id) {
		// Chaque sort a sa propre icône : spell/s_<classe>_<sort>.
		if (id.indexOf('/') > 0) return RpgMod.id("spell/s_" + id.replace('/', '_'));
		String key = id;
		return RpgMod.id("spell/" + ICON.getOrDefault(key, "burst"));
	}

	public static void draw(GuiGraphicsExtractor g, Spell s, int x, int y, int size) {
		g.blitSprite(RenderPipelines.GUI_TEXTURED, of(s), x, y, size, size);
	}
}
