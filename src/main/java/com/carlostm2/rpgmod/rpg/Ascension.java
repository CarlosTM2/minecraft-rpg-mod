package com.carlostm2.rpgmod.rpg;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * Les paliers après le niveau 100 : deuxième classe au niveau 150, Éveil (hybrides) ou Maîtrise (classe unique) au
 * niveau 200. La deuxième classe donne la moitié de ses bonus de classe et ses sorts jusqu'au niveau
 * {@link #SECOND_SPELL_LEVEL} (pas son ultime) : elle complète la classe principale sans la remplacer.
 */
public final class Ascension {
	public static final int SECOND_CLASS_LEVEL = 150, AWAKEN_LEVEL = 200, SECOND_SPELL_LEVEL = 60;

	private Ascension() {
	}

	/** Appelé à chaque passage de niveau. */
	public static void onLevelUp(ServerPlayer p, int from, int to) {
		// Myriade n'a ni deuxième classe, ni Éveil, ni fusion : son arme passe au stade final au niveau 200.
		if (RpgAttachments.get(p).clazz().orElse(null) == RpgClass.SANS_CLASSE) return;
		if (Myriade.is(p)) {
			if (from < AWAKEN_LEVEL && to >= AWAKEN_LEVEL)
				com.carlostm2.rpgmod.net.Ui.say(p, net.minecraft.network.chat.Component.literal("Shinra Tengen atteint son stade final.")
						.withStyle(net.minecraft.ChatFormatting.GOLD, net.minecraft.ChatFormatting.BOLD));
			return;
		}
		if (from < SECOND_CLASS_LEVEL && to >= SECOND_CLASS_LEVEL && RpgAttachments.secondClass(p).isEmpty()) offerSecondClass(p);
		if (from < AWAKEN_LEVEL && to >= AWAKEN_LEVEL) awaken(p);
		if (from < Fusion.LEVEL && to >= Fusion.LEVEL) Fusion.offer(p);
	}

	/** Message cliquable : la liste des classes possibles en deuxième classe. */
	public static void offerSecondClass(ServerPlayer p) {
		if (Myriade.is(p) || RpgAttachments.get(p).clazz().orElse(null) == RpgClass.SANS_CLASSE) return;
		RpgClass main = RpgAttachments.get(p).clazz().orElse(null);
		if (main == null) return;
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✦ Niveau " + SECOND_CLASS_LEVEL + " : tu peux prendre une DEUXIÈME CLASSE ✦").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Elle ajoute la moitié de ses bonus et ses sorts jusqu'au niveau " + SECOND_SPELL_LEVEL
				+ ". Au niveau 200 : un Éveil pour les deux classes, ou la Maîtrise si tu restes " + main.displayName + ". Choix définitif.").withStyle(ChatFormatting.GRAY));
		MutableComponent line = Component.literal("Choisir : ").withStyle(ChatFormatting.YELLOW);
		for (RpgClass c : RpgClass.values()) {
			if (c == main) continue;
			line.append(Component.literal("[" + c.displayName + "] ")
					.withStyle(st -> st.withColor(c.color & 0xFFFFFF)
							.withClickEvent(new ClickEvent.RunCommand("/rpg classe2 " + c.id))
							.withHoverEvent(new HoverEvent.ShowText(Component.literal(c.description)))));
		}
		com.carlostm2.rpgmod.net.Ui.say(p, line);
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("[Rester " + main.displayName + " pur → Maîtrise]").withStyle(st -> st.withColor(ChatFormatting.AQUA)
				.withClickEvent(new ClickEvent.RunCommand("/rpg classe2 aucune"))
				.withHoverEvent(new HoverEvent.ShowText(Component.literal("Au niveau 200, Maîtrise de ta classe et titre de maître.")))));
	}

	/** /rpg classe2 &lt;classe&gt; (ou « aucune »). */
	public static void chooseSecond(ServerPlayer p, String id) {
		if (Myriade.is(p) || RpgAttachments.get(p).clazz().orElse(null) == RpgClass.SANS_CLASSE) return;
		RpgData d = RpgAttachments.get(p);
		RpgClass main = d.clazz().orElse(null);
		if (main == null) return;
		if (d.level() < SECOND_CLASS_LEVEL) {
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("La deuxième classe se choisit au niveau " + SECOND_CLASS_LEVEL + ".").withStyle(ChatFormatting.RED));
			return;
		}
		if (RpgAttachments.secondClass(p).isPresent() || !RpgAttachments.awakeningId(p).isEmpty()) {
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Ton choix est déjà fait.").withStyle(ChatFormatting.RED));
			return;
		}
		if (id.equals("aucune")) {
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Tu restes " + main.displayName + " : au niveau 200, tu obtiendras sa Maîtrise.").withStyle(ChatFormatting.AQUA));
			if (d.level() >= AWAKEN_LEVEL) awaken(p);
			return;
		}
		RpgClass c = RpgClass.byId(id).orElse(null);
		if (c == null || c == main) {
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Classe inconnue.").withStyle(ChatFormatting.RED));
			return;
		}
		RpgAttachments.setSecondClass(p, c);
		StatEffects.apply(p);
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Deuxième classe : ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
				.append(Component.literal(c.displayName).withStyle(st -> st.withColor(c.color & 0xFFFFFF))));
		p.level().sendParticles(ParticleTypes.TOTEM_OF_UNDYING, p.getX(), p.getY() + 1, p.getZ(), 50, 0.5, 0.9, 0.5, 0.3);
		// Ses sorts : cliquer pour les placer dans un emplacement.
		MutableComponent line = Component.literal("Sorts de " + c.displayName + " disponibles : ").withStyle(ChatFormatting.YELLOW);
		for (var s : com.carlostm2.rpgmod.spell.Spells.of(c)) {
			if (s.ultimate() || s.level() > SECOND_SPELL_LEVEL) continue;
			line.append(Component.literal("[" + s.name() + "] ").withStyle(st -> st.withColor(ChatFormatting.WHITE)
					.withClickEvent(new ClickEvent.SuggestCommand("/rpg sort 4 " + s.id()))
					.withHoverEvent(new HoverEvent.ShowText(Component.literal(s.description() + "\nClique, puis choisis l'emplacement (1 à 4).")))));
		}
		com.carlostm2.rpgmod.net.Ui.say(p, line);
		hint(p);
		if (d.level() >= AWAKEN_LEVEL) awaken(p);
	}

	/** Niveau 200 : Éveil (hybride) ou Maîtrise (classe unique). */
	public static void awaken(ServerPlayer p) {
		if (Myriade.is(p) || RpgAttachments.get(p).clazz().orElse(null) == RpgClass.SANS_CLASSE) return;
		if (!RpgAttachments.awakeningId(p).isEmpty()) return;
		RpgData d = RpgAttachments.get(p);
		RpgClass main = d.clazz().orElse(null);
		if (main == null) return;
		var srv = p.level().getServer();
		if (RpgAttachments.secondClass(p).isEmpty()) {
			RpgAttachments.setAwakening(p, "maitrise");
			StatEffects.apply(p);
			announce(p, Component.literal(p.getName().getString() + " a atteint la MAÎTRISE du " + main.displayName + " !").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Passif — Maîtrise : " + AwakeningPassives.Passive.MAITRISE.text).withStyle(ChatFormatting.YELLOW));
			return;
		}
		Element e = RpgAttachments.element(p).orElse(null);
		if (e == null) {
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Ton Éveil t'attend : choisis d'abord ton élément (menu K).").withStyle(ChatFormatting.GOLD));
			return;
		}
		Awakening a = hiddenFor(p).orElse(Awakening.forElement(main, e));
		RpgAttachments.setAwakening(p, a.id());
		StatEffects.apply(p);
		p.setHealth(p.getMaxHealth());
		announce(p, Component.literal("✦ ÉVEIL ✦ " + p.getName().getString() + " devient ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
				.append(Component.literal(a.displayName).withStyle(st -> st.withColor(e.color))));
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal(a.description).withStyle(ChatFormatting.GRAY));
		var ps = AwakeningPassives.of(a);
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Passif d'Éveil — " + ps.displayName + " : ").withStyle(ChatFormatting.GOLD).append(Component.literal(ps.text).withStyle(ChatFormatting.YELLOW)));
		for (Awakening h : Awakening.of(main, true))
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Un Éveil caché existe pour ta classe : " + h.displayName + " — " + h.condition + ".").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
	}

	/** Éveil caché dont toutes les conditions sont remplies (seuls ceux qui ont leur quête codée). */
	public static java.util.Optional<Awakening> hiddenFor(ServerPlayer p) {
		RpgClass main = RpgAttachments.get(p).clazz().orElse(null);
		RpgClass second = RpgAttachments.secondClass(p).orElse(null);
		Element e = RpgAttachments.element(p).orElse(null);
		var t = com.carlostm2.rpgmod.title.Titles.data(p);
		Fusion.Kind fu = Fusion.fusion(p).orElse(null);
		if (main == RpgClass.MAGE && fu == Fusion.Kind.VIDE) return java.util.Optional.of(Awakening.MAGE_DU_VIDE);
		if (main == RpgClass.INVOCATEUR && fu == Fusion.Kind.VIDE) return java.util.Optional.of(Awakening.INVOCATEUR_DU_VIDE);
		if (main == RpgClass.GARDIEN && fu == Fusion.Kind.ABIME) return java.util.Optional.of(Awakening.GARDIEN_DE_L_ABIME);
		if (main == RpgClass.VOLEUR && RpgAttachments.hasElement(p, Element.FOUDRE) && Fusion.has(p, Fusion.Hidden.TEMPS)) return java.util.Optional.of(Awakening.CHRONOMANCIEN);
		for (Quest q : QUESTS)
			if (q.awakening != null && main == q.awakening.clazz && q.done.test(p, t)) return java.util.Optional.of(q.awakening);
		if (main == RpgClass.CHASSEUR && second == RpgClass.MOINE && RpgAttachments.hasElement(p, Element.LUMIERE) && t.counter("wither_arc_jour") >= 1)
			return java.util.Optional.of(Awakening.ELU_D_APOLLON);
		if (main == RpgClass.LANCIER && second == RpgClass.MAGE && RpgAttachments.hasElement(p, Element.EAU) && t.counter("gardiens_anciens") >= 3
				&& p.getInventory().contains(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.TRIDENT)))
			return java.util.Optional.of(Awakening.ELU_DE_POSEIDON);
		return java.util.Optional.empty();
	}

	/**
	 * Quête d'un Éveil caché : quand le joueur remplit la première condition (élément + deuxième classe), un message lui
	 * indique la suite ; quand tout est rempli, l'Éveil caché remplace son Éveil de base (même déjà éveillé).
	 */
	public static void checkHidden(ServerPlayer p) {
		if (Myriade.is(p) || RpgAttachments.get(p).clazz().orElse(null) == RpgClass.SANS_CLASSE) return;
		var h = hiddenFor(p);
		if (h.isEmpty()) return;
		String cur = RpgAttachments.awakeningId(p);
		if (cur.equals(h.get().id())) return;
		if (RpgAttachments.get(p).level() < AWAKEN_LEVEL) {
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✦ Les conditions de l'Éveil caché « " + h.get().displayName + " » sont réunies : il t'attend au niveau 200.").withStyle(ChatFormatting.LIGHT_PURPLE));
			return;
		}
		RpgAttachments.setAwakening(p, "");
		awaken(p);
	}

	/** Quête d'Éveil caché : condition d'entrée (pour l'indice), condition finale, texte de l'indice. */
	record Quest(Awakening awakening, java.util.function.Predicate<ServerPlayer> start,
				 java.util.function.BiPredicate<ServerPlayer, com.carlostm2.rpgmod.title.TitleData> done, String hint) {
	}

	static int c(com.carlostm2.rpgmod.title.TitleData t, String k) {
		return t.counter(k);
	}

	static boolean is(ServerPlayer p, RpgClass main, Element e) {
		return RpgAttachments.get(p).clazz().orElse(null) == main && RpgAttachments.hasElement(p, e);
	}

	/** Les six Éveils cachés « à défi » (les autres dépendent d'une fusion ou d'un élément caché). */
	static final java.util.List<Quest> QUESTS = java.util.List.of(
			new Quest(Awakening.BRETTEUR_DIMENSIONNEL, p -> is(p, RpgClass.GUERRIER, Element.OMBRE),
					(p, t) -> is(p, RpgClass.GUERRIER, Element.OMBRE) && c(t, "espace_katana") >= 1,
					"Bretteur dimensionnel : tranche l'Espace lui-même — achève le Gardien de l'Espace avec un katana en main."),
			new Quest(Awakening.OMBRELAME, p -> is(p, RpgClass.VOLEUR, Element.OMBRE),
					(p, t) -> is(p, RpgClass.VOLEUR, Element.OMBRE) && c(t, "kills_invisible") >= 150,
					"Ombrelame : élimine 150 ennemis sans jamais être vu (en étant invisible)."),
			new Quest(Awakening.MARTYR, p -> is(p, RpgClass.MOINE, Element.OMBRE),
					(p, t) -> is(p, RpgClass.MOINE, Element.OMBRE) && c(t, "boss_martyr") >= 5,
					"Martyr : abats 5 boss en étant toi-même sous 25 % de PV."),
			new Quest(Awakening.MAGE_LAME, p -> RpgAttachments.get(p).clazz().orElse(null) == RpgClass.MAGE && RpgAttachments.secondClass(p).orElse(null) == RpgClass.GUERRIER,
					(p, t) -> RpgAttachments.secondClass(p).orElse(null) == RpgClass.GUERRIER && c(t, "kills_epee") >= 300,
					"Mage-lame : abandonne le bâton — 300 ennemis vaincus avec une épée ou un katana en main."),
			new Quest(Awakening.APOTRE_D_HADES, p -> is(p, RpgClass.FAUCHEUR, Element.OMBRE) || is(p, RpgClass.FAUCHEUR, Element.FEU),
					(p, t) -> (is(p, RpgClass.FAUCHEUR, Element.OMBRE) || is(p, RpgClass.FAUCHEUR, Element.FEU)) && c(t, "ames_nether") >= 666,
					"Apôtre d'Hadès : moissonne 666 âmes dans le Nether."),
			new Quest(Awakening.FORGEUR_D_AUTOMATES, p -> RpgAttachments.get(p).clazz().orElse(null) == RpgClass.MECANICIEN,
					(p, t) -> com.carlostm2.rpgmod.prof.Professions.level100(p, com.carlostm2.rpgmod.prof.Profession.FORGERON) >= 60
							&& RpgAttachments.secondClass(p).orElse(null) == RpgClass.GARDIEN,
					"Forgeur d'automates : deviens Forgeron niveau 120 et prends le Gardien en deuxième classe (blindage du mécha)."));

	/** Premier indice d'une quête cachée (après le choix de la deuxième classe ou de l'élément). */
	public static void hint(ServerPlayer p) {
		RpgClass main = RpgAttachments.get(p).clazz().orElse(null);
		RpgClass second = RpgAttachments.secondClass(p).orElse(null);
		Element e = RpgAttachments.element(p).orElse(null);
		String msg = null;
		if (main == RpgClass.CHASSEUR && second == RpgClass.MOINE && RpgAttachments.hasElement(p, Element.LUMIERE))
			msg = "Quête cachée — Élu d'Apollon : abats le Wither avec tes flèches, en plein jour.";
		else if (main == RpgClass.LANCIER && second == RpgClass.MAGE && RpgAttachments.hasElement(p, Element.EAU))
			msg = "Quête cachée — Élu de Poséidon : vaincs les trois Gardiens anciens d'un monument océanique et garde un trident sur toi.";
		if (msg == null)
			for (Quest q : QUESTS) if (q.start.test(p)) msg = "Quête cachée — " + q.hint;
		if (msg != null) com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✦ " + msg).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
	}

	private static void announce(ServerPlayer p, Component msg) {
		var srv = p.level().getServer();
		if (srv != null) for (ServerPlayer o : srv.getPlayerList().getPlayers()) com.carlostm2.rpgmod.net.Ui.say(o, msg);
		p.level().playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1f, 1f);
		p.level().sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 120, 0.6, 1.4, 0.6, 0.15);
	}

	/** Résumé pour /rpg ascension. */
	public static void status(ServerPlayer p) {
		RpgData d = RpgAttachments.get(p);
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("— Ascension —").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Niveau " + d.level() + " / " + Progression.MAX_LEVEL).withStyle(ChatFormatting.YELLOW));
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Deuxième classe (niv. " + SECOND_CLASS_LEVEL + ") : "
				+ RpgAttachments.secondClass(p).map(c -> c.displayName).orElse(d.level() >= SECOND_CLASS_LEVEL ? "à choisir" : "—")).withStyle(ChatFormatting.GRAY));
		String ev = RpgAttachments.mastery(p) ? "Maîtrise" : RpgAttachments.awakening(p).map(a -> a.displayName).orElse("—");
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Éveil (niv. " + AWAKEN_LEVEL + ") : " + ev).withStyle(ChatFormatting.GRAY));
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal(Fusion.summary(p)).withStyle(ChatFormatting.GRAY));
		hint(p);
		checkHidden(p);
		Fusion.offer(p);
		var ps = AwakeningPassives.of(p);
		if (ps != null) com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Passif : " + ps.displayName + " — " + ps.text).withStyle(ChatFormatting.YELLOW));
		if (d.level() >= SECOND_CLASS_LEVEL && RpgAttachments.secondClass(p).isEmpty() && RpgAttachments.awakeningId(p).isEmpty()) offerSecondClass(p);
	}
}
