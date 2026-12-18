package com.carlostm2.rpgmod.spell;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.rpg.RpgClass;
import com.carlostm2.rpgmod.rpg.RpgData;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.List;

/** Lancer des sorts : vérifications, coût, recharge, emplacements. */
public final class SpellEngine {
	public static final AttachmentType<SpellData> DATA = AttachmentRegistry.create(RpgMod.id("spells"), b -> b
			.persistent(SpellData.CODEC)
			.initializer(() -> SpellData.DEFAULT)
			.copyOnDeath()
			.syncWith(SpellData.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

	private SpellEngine() {
	}

	public static void init() {
		Spells.init();
	}

	public static SpellData spells(Player p) {
		return ((AttachmentTarget) p).getAttachedOrCreate(DATA);
	}

	public static void setSpells(Player p, SpellData d) {
		((AttachmentTarget) p).setAttached(DATA, d);
	}

	public static boolean unlocked(RpgData d, Spell s) {
		return d.clazz().orElse(null) == s.clazz() && d.level() >= s.level();
	}

	/** Comme {@link #unlocked(RpgData, Spell)}, plus les sorts de la deuxième classe (jusqu'au niveau 60, sans ultime). */
	public static boolean unlocked(Player p, Spell s) {
		RpgData d = RpgAttachments.get(p);
		if (com.carlostm2.rpgmod.rpg.Myriade.is(p)) return com.carlostm2.rpgmod.rpg.Myriade.spellAllowed(p, d, s);
		if (d.clazz().orElse(null) == com.carlostm2.rpgmod.rpg.RpgClass.SANS_CLASSE) return com.carlostm2.rpgmod.rpg.SansClasse.allowed(p, d, s);
		// Sorts d'Éveil caché : seulement pour leur porteur.
		if (com.carlostm2.rpgmod.spell.kit.HiddenSpells.is(s.id())) return com.carlostm2.rpgmod.spell.kit.HiddenSpells.owns(p, s) && d.level() >= s.level();
		if (unlocked(d, s)) return true;
		return !s.ultimate() && s.level() <= com.carlostm2.rpgmod.rpg.Ascension.SECOND_SPELL_LEVEL
				&& RpgAttachments.secondClass(p).orElse(null) == s.clazz();
	}

	public static void cast(ServerPlayer p, int slot) {
		if (slot < 0 || slot >= SpellData.SLOTS || !p.isAlive() || p.isSpectator()) return;
		RpgData d = RpgAttachments.get(p);
		SpellData sd = spells(p);
		Spell s = Spells.get(sd.slot(slot));
		if (s == null) {
			hint(p, slot == SpellData.ULT_SLOT ? "Ultime débloqué au niveau 50." : "Aucun sort dans cet emplacement (K > Sorts).");
			return;
		}
		if (!unlocked(p, s)) return;
		if (com.carlostm2.rpgmod.item.Gear.classWeapon(p) == null) {
			hint(p, "Il faut une arme de " + s.clazz().displayName + " en main pour lancer ses sorts.");
			return;
		}
		if (Effects.has(p, Fx.STUN)) {
			hint(p, "Étourdi !");
			return;
		}
		long now = p.level().getGameTime();
		long end = sd.cooldownEnd(s.id());
		// Le tir chargé se relâche même pendant sa recharge.
		boolean releasing = Effects.has(p, Fx.CHARGING) && s.id().equals("chasseur/tir_charge");
		if (end > now && !releasing) {
			hint(p, s.name() + " : encore " + String.format("%.1f", (end - now) / 20.0) + " s");
			return;
		}
		if (d.mana() < manaCost(p, s) && !releasing) {
			hint(p, "Pas assez de mana (" + Math.round(manaCost(p, s)) + ").");
			return;
		}
		Spell.Result r = s.action().cast(new Caster(p, s));
		if (r == Spell.Result.CAST) {
			charge(p, s);
			animate(p, s);
			if (s.baseDamage() <= 0) Elements.onUtilityCast(new Caster(p, s));
			if (Effects.has(p, Fx.OVERCHARGE) && !s.id().endsWith("/surcharge")) {
				double left = Effects.value(p, Fx.OVERCHARGE) - 1;
				p.hurtServer(p.level(), p.damageSources().magic(), p.getMaxHealth() * 0.03f);
				if (left <= 0) Effects.remove(p, Fx.OVERCHARGE);
				else Effects.apply(p, Fx.OVERCHARGE, 600, left, p);
			}
		}
	}

	/** Envoie l'animation du sort au lanceur et aux joueurs qui le voient. */
	public static void animate(ServerPlayer p, Spell s) {
		int anim = animationOf(s);
		var payload = new com.carlostm2.rpgmod.net.CastAnimPayload(p.getId(), anim);
		if (p.connection != null) net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p, payload);
		for (ServerPlayer other : net.fabricmc.fabric.api.networking.v1.PlayerLookup.tracking(p)) {
			if (other != p) net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(other, payload);
		}
	}

	/** Pose du personnage pour chaque sort. */
	public static int animationOf(Spell s) {
		int SWING = 0, THRUST = 1, CAST = 2, BOW = 3, SLAM = 4, SPIN = 5, SPREAD = 6, UP = 7, SPIN_SPREAD = 8, GUARD = 9, DASH = 10;
		return switch (s.id()) {
			case "guerrier/lame_du_jugement", "lancier/foret_de_lances" -> SLAM;
			case "gardien/egide", "mecanicien/forteresse_mecanique", "gardien/provocation", "moine/aura_de_serenite" -> SPREAD;
			case "faucheur/faux_du_trepas" -> SPIN_SPREAD;
			case "mage/tempete_arcanique", "invocateur/totem_ancestral", "moine/esprit_du_temple", "guerrier/cri_de_guerre",
				 "moine/concentration", "moine/meditation", "invocateur/lien_spirituel" -> UP;
			case "guerrier/tourbillon", "faucheur/fauche", "moine/balayage" -> SPIN;
			case "guerrier/parade", "gardien/posture_defensive", "gardien/ancrage", "mage/bouclier_de_mana" -> GUARD;
			case "guerrier/charge", "lancier/percee", "voleur/roulade", "voleur/pas_de_l_ombre", "voleur/mille_entailles",
				 "faucheur/pas_spectral", "moine/pas_leger", "gardien/interposition" -> DASH;
			default -> {
				if (s.clazz() == com.carlostm2.rpgmod.rpg.RpgClass.CHASSEUR) yield BOW;
				if (s.clazz() == com.carlostm2.rpgmod.rpg.RpgClass.LANCIER) yield THRUST;
				if (s.magic()) yield CAST;
				yield SWING;
			}
		};
	}


	/** Applique le coût en mana et la recharge d'un sort. */
	public static void charge(ServerPlayer p, Spell s) {
		long now = p.level().getGameTime();
		RpgData after = RpgAttachments.get(p);
		RpgAttachments.set(p, after.withMana(Math.max(0, after.mana() - manaCost(p, s))));
		if (com.carlostm2.rpgmod.rpg.Myriade.is(p) && com.carlostm2.rpgmod.rpg.Myriade.consumeState(p)) return;
		setSpells(p, spells(p).withCooldown(s.id(), now + cooldown(p, s), now));
	}

	/** Le grimoire réduit de 20 % le coût en mana et la recharge des sorts. */
	private static boolean grimoire(ServerPlayer p) {
		return com.carlostm2.rpgmod.item.Gear.holds(p, com.carlostm2.rpgmod.item.WeaponKind.GRIMOIRE);
	}

	public static float manaCost(ServerPlayer p, Spell s) {
		float m = grimoire(p) ? 0.8f : 1f;
		if (com.carlostm2.rpgmod.item.Equipment.fullSet(p, com.carlostm2.rpgmod.item.ArmorSet.ARCANISTE)) m *= 0.85f;
		if (Effects.has(p, Fx.OVERCHARGE) && !s.id().endsWith("/surcharge")) m *= 2f;
		return s.mana() * m * com.carlostm2.rpgmod.rpg.Talents.mana(p);
	}

	public static int cooldown(ServerPlayer p, Spell s) {
		float m = grimoire(p) ? 0.8f : 1f;
		if (com.carlostm2.rpgmod.item.Equipment.fullSet(p, com.carlostm2.rpgmod.item.ArmorSet.INGENIEUR)) m *= 0.85f;
		if (com.carlostm2.rpgmod.item.Relics.has(p, com.carlostm2.rpgmod.item.Relics.Relic.SABLIER_FIGE)) m *= 0.88f;
		// lignes de sort de l'équipement (plafond 40 %)
		m *= 1f - Math.min(40, com.carlostm2.rpgmod.item.ItemProfiles.spellBonus(p, com.carlostm2.rpgmod.item.ItemProfiles.SORT_CD, s.id())) / 100f;
		return Math.round(s.cooldown() * m * com.carlostm2.rpgmod.rpg.Talents.cooldown(p, s));
	}

	private static void hint(ServerPlayer p, String text) {
		p.sendOverlayMessage(Component.literal(text).withStyle(ChatFormatting.RED));
	}

	/** Remplit les emplacements vides avec les sorts débloqués. */
	public static void autofill(ServerPlayer p) {
		RpgData d = RpgAttachments.get(p);
		RpgClass c = d.clazz().orElse(null);
		if (c == null) return;
		SpellData sd = spells(p);
		boolean myr = com.carlostm2.rpgmod.rpg.Myriade.is(p);
		for (Spell s : Spells.of(c)) {
			if (!(myr ? com.carlostm2.rpgmod.rpg.Myriade.spellAllowed(p, d, s) : unlocked(d, s)) || sd.slots().contains(s.id())) continue;
			for (int i = 0; i < SpellData.ULT_SLOT; i++) {
				Spell current = Spells.get(sd.slot(i));
				if (current == null || !(myr ? com.carlostm2.rpgmod.rpg.Myriade.spellAllowed(p, d, current) : unlocked(d, current))) {
					sd = sd.withSlot(i, s.id());
					break;
				}
			}
		}
		Spell ult = Spells.ultimateOf(c);
		if (ult != null && unlocked(d, ult) && !ult.id().equals(sd.slot(SpellData.ULT_SLOT))) {
			sd = sd.withSlot(SpellData.ULT_SLOT, ult.id());
		}
		setSpells(p, sd);
	}

	/** Le joueur place un sort dans un emplacement (vide = retirer). */
	public static void setSlot(ServerPlayer p, int slot, String spellId) {
		if (slot < 0 || slot >= SpellData.ULT_SLOT) return;
		RpgData d = RpgAttachments.get(p);
		if (!spellId.isEmpty()) {
			Spell s = Spells.get(spellId);
			if (s == null || s.ultimate() || !unlocked(p, s)) return;
		}
		setSpells(p, spells(p).withSlot(slot, spellId));
	}

	/** Réduit la recharge restante d'un sort d'une part de sa recharge totale. */
	public static void reduceCooldown(ServerPlayer p, String spellId, double fraction) {
		Spell s = Spells.get(spellId);
		if (s == null) return;
		SpellData sd = spells(p);
		long now = p.level().getGameTime();
		long end = sd.cooldownEnd(spellId) - Math.round(s.cooldown() * fraction);
		setSpells(p, sd.withCooldown(spellId, end, now));
	}

	/** Recharge entièrement le sort équipé dont la recharge est la plus longue. */
	public static void resetLongestCooldown(ServerPlayer p) {
		SpellData sd = spells(p);
		long now = p.level().getGameTime();
		String best = null;
		long bestEnd = now;
		List<String> slots = sd.slots();
		for (int i = 0; i < SpellData.ULT_SLOT && i < slots.size(); i++) {
			long e = sd.cooldownEnd(slots.get(i));
			if (e > bestEnd) {
				bestEnd = e;
				best = slots.get(i);
			}
		}
		if (best != null) setSpells(p, sd.withCooldown(best, now, now));
	}

	public static void reset(ServerPlayer p) {
		setSpells(p, SpellData.DEFAULT);
	}
}
