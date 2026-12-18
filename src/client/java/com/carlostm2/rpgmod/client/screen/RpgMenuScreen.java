package com.carlostm2.rpgmod.client.screen;

import com.carlostm2.rpgmod.client.RpgModClient;
import com.carlostm2.rpgmod.item.Gear;
import com.carlostm2.rpgmod.item.RpgItems;
import com.carlostm2.rpgmod.item.WeaponKind;
import com.carlostm2.rpgmod.net.AllocateStatPayload;
import com.carlostm2.rpgmod.net.SetSlotPayload;
import com.carlostm2.rpgmod.rpg.Progression;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.rpg.RpgClass;
import com.carlostm2.rpgmod.rpg.RpgData;
import com.carlostm2.rpgmod.rpg.Stat;
import com.carlostm2.rpgmod.rpg.Stats;
import com.carlostm2.rpgmod.spell.FutureSpells;
import com.carlostm2.rpgmod.spell.Spell;
import com.carlostm2.rpgmod.spell.SpellData;
import com.carlostm2.rpgmod.spell.SpellEngine;
import com.carlostm2.rpgmod.spell.SpellMath;
import com.carlostm2.rpgmod.spell.Spells;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Menu principal du MMO RPG (touche K) : onglets Personnage, Sorts (arbre) et Équipement.
 * Les boutons gèrent les clics ; tout le décor est dessiné par-dessus.
 */
public class RpgMenuScreen extends Screen {
	public enum Tab {
		PERSONNAGE("Personnage", 0), SORTS("Sorts", 0), TALENTS("Talents", 0), EQUIPEMENT("Équipement", 0), TITRES("Titres", 0), CARTES("Cartes", 0), CARNET("Carnet", 0),
		METIERS("Métiers", 1), MARCHAND("Marchand", 1), QUETES("Quêtes", 1), ROYAUMES("Royaumes", 1), GUILDE("Guilde", 1), VENTES("Ventes", 1), BANQUE("Banque", 1), RACCOURCIS("Raccourcis", 1);

		final String label;
		/** 0 = onglets au-dessus du panneau (le personnage), 1 = en dessous (le monde). */
		final int row;

		Tab(String label, int row) {
			this.label = label;
			this.row = row;
		}
	}

	private static final int W = 400, H = 250;
	private static final int GOLD = 0xFFD4AC0D, GOLD_DARK = 0xFF7D6608, TEXT = 0xFFEDE6D6, MUTED = 0xFF9A9384;
	private static final int[] TREE_LEVELS = {1, 10, 20, 30, 40, 50, 60, 70, 80, 90};

	/** Les 7 éléments de base (choisis au niveau 50) : nom, couleur, effet. */
	private static final Object[][] ELEMENTS = {
			{"Feu", 0xFFE74C3C, "Brûle les ennemis touchés."},
			{"Eau", 0xFF3498DB, "Ralentit puis gèle les ennemis."},
			{"Vent", 0xFFA3E4D7, "Repousse les ennemis et accélère le lanceur."},
			{"Terre", 0xFFA0522D, "Étourdit et renforce la défense."},
			{"Foudre", 0xFFF4D03F, "Rebondit d'un ennemi à l'autre."},
			{"Lumière", 0xFFFDFEFE, "Soigne les alliés et aveugle les ennemis."},
			{"Ombre", 0xFF6C3483, "Draine la vie et affaiblit les ennemis."},
	};

	private static final String[] ELEMENT_ICONS = {"flame", "drop", "tornado", "rock", "bolt", "crown", "swirl"};

	/** "Brise-armure" → "brise_armure" (identifiant d'icône). */
	static String slug(String name) {
		String n = java.text.Normalizer.normalize(name.toLowerCase(java.util.Locale.ROOT), java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
		return n.replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
	}

	private final ProfessionsTab professions = new ProfessionsTab();
	private final ShopTab shop = new ShopTab();
	private final QuestsTab quests = new QuestsTab();
	private final TitlesTab titles = new TitlesTab();
	private final TalentsTab talents = new TalentsTab();
	private final CarnetTab carnet = new CarnetTab();
	private final KingdomsTab kingdoms = new KingdomsTab();
	private final CardsTab cards = new CardsTab();

	void panelPublic(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, String title) {
		panel(g, x1, y1, x2, y2, title);
	}

	private Tab tab;
	private int left, top;
	private Spell selected;

	private final List<Node> nodes = new ArrayList<>();
	private final List<Button> slotButtons = new ArrayList<>();
	private final List<Button> statButtons = new ArrayList<>();

	/** Un nœud de l'arbre de sorts. */
	private record Node(int level, Spell spell, FutureSpells.Entry future, Button button) {
	}

	public RpgMenuScreen(Tab tab) {
		super(Component.literal("Menu du personnage"));
		this.tab = tab;
	}

	public RpgMenuScreen() {
		this(Tab.PERSONNAGE);
	}

	private Player player() {
		return minecraft == null ? null : minecraft.player;
	}

	@Override
	protected void init() {
		initInner();
		hideOffscreen();
	}

	/**
	 * Un bouton entièrement hors de l'écran (petite fenêtre, grande échelle d'interface) ferait planter le rendu
	 * (zone de découpe de hauteur nulle) : on le cache.
	 */
	private void hideOffscreen() {
		for (var c : children()) {
			if (c instanceof net.minecraft.client.gui.components.AbstractWidget w
					&& (w.getY() + w.getHeight() <= 1 || w.getY() >= height - 1 || w.getX() >= width - 1 || w.getX() + w.getWidth() <= 1)) w.visible = false;
		}
	}

	private void initInner() {
		left = (width - W) / 2;
		// Deux rangées d'onglets au-dessus du panneau (30 px) : on décale le panneau vers le bas si besoin.
		top = Math.max(36, (height - H) / 2 + 18);
		nodes.clear();
		slotButtons.clear();
		statButtons.clear();
		Player p = player();
		if (p == null) return;
		RpgData d = RpgAttachments.get(p);

		// Onglets.
		int tx = left + 8;
		int[] txs = {tx, tx};
		for (Tab t : Tab.values()) {
			int w = font.width(t.label) + 6;
			addRenderableWidget(Button.builder(Component.literal(t.label), b -> {
				tab = t;
				rebuildWidgets();
			}).bounds(txs[t.row], t.row == 0 ? top - 36 : top - 18, w, 18).build());
			txs[t.row] += w + 2;
		}

		switch (tab) {
			case PERSONNAGE -> {
				initCharacter(d);
				if (d.level() >= com.carlostm2.rpgmod.rpg.Ascension.SECOND_CLASS_LEVEL && com.carlostm2.rpgmod.rpg.RpgAttachments.secondClass(p).isEmpty()
						&& com.carlostm2.rpgmod.rpg.RpgAttachments.awakeningId(p).isEmpty())
					addRenderableWidget(Button.builder(Component.literal("✦ Choisir ma 2e classe"), b -> net.minecraft.client.Minecraft.getInstance().gui.setScreen(new ClassSelectScreen(true)))
							.bounds(left + 14, top + H - 30, 170, 18).build());
			}
			case SORTS -> initSpells(p, d);
			case TALENTS -> talents.init(left, top, W, p, this::addRenderableWidget);
			case CARNET -> carnet.init(left, top, W, this::addRenderableWidget, this::rebuildWidgets);
			case GUILDE -> SocialTabs.initGuild();
			case BANQUE -> SocialTabs.initBank(left, top, W, this::addRenderableWidget);
			case RACCOURCIS -> initShortcuts(p);
			case VENTES -> SocialTabs.initAuctions(left, top, W, this::addRenderableWidget, this::rebuildWidgets);
			case EQUIPEMENT -> initEquipment();
			case METIERS -> professions.init(left, top, W, p, this::addRenderableWidget, this::rebuildWidgets);
			case MARCHAND -> shop.init(left, top, p, this::addRenderableWidget, this::rebuildWidgets);
			case QUETES -> quests.init(left, top, W, H, p, this::addRenderableWidget, this::rebuildWidgets);
			case TITRES -> titles.init(left, top, p, this::addRenderableWidget, this::rebuildWidgets);
			case CARTES -> cards.init(left, top, W, H, p, this::addRenderableWidget, this::rebuildWidgets);
			case ROYAUMES -> {
			}
		}
	}

	private final List<Button> jewelButtons = new ArrayList<>();

	/** Raccourcis : tout ce qui passait par des commandes, en boutons (la réponse s'affiche à l'écran). */
	private void initShortcuts(Player p) {
		java.util.List<String[]> b = new java.util.ArrayList<>(java.util.List.of(
				new String[]{"♟ Mon groupe", "rpg groupe", "Membres, inviter un joueur proche, exclure, quitter"},
				new String[]{"⌂ Ma ville", "rpg ville", "Niveau, commandes et paliers de la ville proche"},
				new String[]{"⇪ Livrer à la ville", "rpg ville livrer", "Donne tes matériaux et blocs pour la construction en cours"},
				new String[]{"☀ Quêtes du jour", "rpg quotidien", "Tes 3 tâches du jour"},
				new String[]{"★ Défis de la semaine", "rpg hebdo", "Défis hebdomadaires et récompenses"},
				new String[]{"≡ Classement", "rpg classement", "Les meilleurs joueurs du serveur"},
				new String[]{"✚ Mes effets", "rpg effets", "Bonus et effets actifs"},
				new String[]{"⚔ Titan", "rpg titan", "Prochain Titan et ta participation"},
				new String[]{"⇦ Quitter le donjon", "rpg quitter", "Sortir du donjon, du raid ou de la Tour"}));
		if (com.carlostm2.rpgmod.rpg.Myriade.is(p)) {
			b.add(new String[]{"✦ Formes de Myriade", "rpg myriade formes", "Choisir tes formes"});
			b.add(new String[]{"✦ Runes d'élément", "rpg myriade runes", "Graver un élément sur chaque forme"});
		}
		int bw = (W - 40) / 2;
		for (int i = 0; i < b.size(); i++) {
			String[] it = b.get(i);
			Button btn = Button.builder(Component.literal(it[0]), x -> {
				onClose();
				if (minecraft != null && minecraft.player != null) minecraft.player.connection.sendCommand(it[1]);
			}).bounds(left + 14 + (i % 2) * (bw + 12), top + 30 + (i / 2) * 26, bw, 20).build();
			btn.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(it[2])));
			addRenderableWidget(btn);
		}
		addRenderableWidget(Button.builder(Component.literal("✉ Notifications récentes (O)"), x -> minecraft.gui.setScreen(new HistoryScreen()))
				.bounds(left + 14, top + 30 + ((b.size() + 1) / 2) * 26 + 6, W - 28, 20).build());
	}

	private void initEquipment() {
		jewelButtons.clear();
		for (int i = 0; i < com.carlostm2.rpgmod.item.Jewel.SLOTS; i++) {
			final int slot = i;
			Button b = addRenderableWidget(Button.builder(Component.empty(), btn ->
					ClientPlayNetworking.send(new com.carlostm2.rpgmod.net.UnequipJewelPayload(slot)))
					.bounds(left + 208, top + 44 + i * 30, 20, 20).build());
			jewelButtons.add(b);
		}
	}

	private void initCharacter(RpgData d) {
		Stat[] stats = Stat.values();
		for (int i = 0; i < stats.length; i++) {
			final int idx = i;
			int y = top + 76 + i * 20;
			Button b1 = addRenderableWidget(Button.builder(Component.literal("+1"), b -> allocate(idx, 1))
					.bounds(left + 136, y, 22, 16).build());
			Button b5 = addRenderableWidget(Button.builder(Component.literal("+5"), b -> allocate(idx, 5))
					.bounds(left + 160, y, 22, 16).build());
			statButtons.add(b1);
			statButtons.add(b5);
		}
		addRenderableWidget(Button.builder(Component.literal("Déplacer le HUD"), b -> minecraft.gui.setScreen(new HudEditScreen(this)))
				.bounds(left + W - 96, top + 4, 88, 16).build());
		// Éléments : cliquables à partir du niveau 50.
		elementButtons.clear();
		com.carlostm2.rpgmod.rpg.Element[] els = com.carlostm2.rpgmod.rpg.Element.values();
		for (int i = 0; i < els.length; i++) {
			com.carlostm2.rpgmod.rpg.Element e = els[i];
			Button b = addRenderableWidget(Button.builder(Component.literal(e.displayName), btn -> {
				net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.carlostm2.rpgmod.net.ChooseElementPayload(e.id));
			}).bounds(left + 204 + i * 26, top + 210, 22, 22).build());
			b.active = d.level() >= com.carlostm2.rpgmod.rpg.Element.UNLOCK_LEVEL;
			elementButtons.add(b);
		}
		// Bouton caché : seulement pour qui remplit les conditions de Myriade (le serveur revérifie).
		if (((net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) player()).getAttachedOrElse(com.carlostm2.rpgmod.rpg.Myriade.OFFER, false))
			addRenderableWidget(Button.builder(Component.literal("Refuser tous les éléments").withStyle(ChatFormatting.LIGHT_PURPLE), btn -> {
				net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.carlostm2.rpgmod.net.ActionPayload("myriade_refuse", ""));
				onClose();
			}).bounds(left + 204, top + 234, 7 * 26 - 4, 16).build());
	}

	private final List<Button> elementButtons = new ArrayList<>();

	private void allocate(int stat, int amount) {
		ClientPlayNetworking.send(new AllocateStatPayload(stat, amount));
	}

	/** Myriade : classe dont on parcourt l'arbre de sorts (tous les sorts du jeu sont au choix). */
	private static RpgClass myriadeView;

	private void initSpells(Player p, RpgData d) {
		RpgClass c = d.clazz().orElse(null);
		if (c == null) return;
		boolean myr = com.carlostm2.rpgmod.rpg.Myriade.is(p) || c == RpgClass.SANS_CLASSE;
		if (myr) {
			if (myriadeView == null) myriadeView = c == RpgClass.SANS_CLASSE ? RpgClass.GUERRIER : c;
			c = myriadeView;
			addRenderableWidget(Button.builder(Component.literal("◀ " + c.displayName + " ▶").withStyle(ChatFormatting.LIGHT_PURPLE), btn -> {
				RpgClass[] all = RpgClass.values();
				myriadeView = all[(myriadeView.ordinal() + 1) % all.length];
				rebuildWidgets();
			}).bounds(left + 268, top + 26, 124, 16).build());
		}
		List<Spell> spells = Spells.of(c);
		List<FutureSpells.Entry> future = FutureSpells.of(c);
		for (int i = 0; i < TREE_LEVELS.length; i++) {
			int level = TREE_LEVELS[i];
			Spell s = spells.stream().filter(x -> x.level() == level).findFirst().orElse(null);
			FutureSpells.Entry f = s != null ? null : future.stream().filter(x -> x.level() == level).findFirst().orElse(null);
			int[] pos = nodePos(i);
			Button b = addRenderableWidget(Button.builder(Component.empty(), btn -> {
				if (s != null && !s.ultimate() && (myr ? SpellEngine.unlocked(p, s) : SpellEngine.unlocked(d, s))) selected = s;
			}).bounds(pos[0], pos[1], 30, 30).build());
			nodes.add(new Node(level, s, f, b));
		}
		Spell ult = Spells.ultimateOf(c);
		if (ult != null) {
			int[] pos = ultPos();
			Button b = addRenderableWidget(Button.builder(Component.empty(), btn -> {
			}).bounds(pos[0], pos[1], 34, 34).build());
			nodes.add(new Node(50, ult, null, b));
		}
		// Rangée des sorts utilitaires (niveaux 25 et 45).
		List<Spell> utils = com.carlostm2.rpgmod.spell.kit.UtilitySpells.of(c);
		for (int j = 0; j < utils.size(); j++) {
			Spell s = utils.get(j);
			int[] pos = utilPos(j);
			Button b = addRenderableWidget(Button.builder(Component.empty(), btn -> {
				if (myr ? SpellEngine.unlocked(p, s) : SpellEngine.unlocked(d, s)) selected = s;
			}).bounds(pos[0], pos[1], 30, 30).build());
			nodes.add(new Node(s.level(), s, null, b));
		}
		// Sorts d'Éveil caché : visibles seulement pour leur porteur (ou Myriade).
		int hj = utils.size();
		for (Spell s : com.carlostm2.rpgmod.spell.kit.HiddenSpells.of(c)) {
			if (!myr && !com.carlostm2.rpgmod.spell.kit.HiddenSpells.owns(p, s)) continue;
			int[] pos = utilPos(hj++);
			Button b = addRenderableWidget(Button.builder(Component.empty(), btn -> {
				if (SpellEngine.unlocked(p, s)) selected = s;
			}).bounds(pos[0], pos[1], 30, 30).build());
			nodes.add(new Node(s.level(), s, null, b));
		}
		for (int i = 0; i < SpellData.ULT_SLOT; i++) {
			final int slot = i;
			Button b = addRenderableWidget(Button.builder(Component.empty(), btn -> {
				if (selected != null) {
					ClientPlayNetworking.send(new SetSlotPayload(slot, selected.id()));
					selected = null;
				}
			}).bounds(left + 268, top + 45 + i * 21, 104, 20).build());
			slotButtons.add(b);
			addRenderableWidget(Button.builder(Component.literal("✕"), btn -> ClientPlayNetworking.send(new SetSlotPayload(slot, "")))
					.bounds(left + 374, top + 45 + i * 21, 18, 20).build());
		}
	}

	/** Position des nœuds : deux rangées de 5 (niveaux 1 à 40, puis 50 à 90). */
	private int[] nodePos(int i) {
		int row = i / 5, col = i % 5;
		return new int[]{left + 16 + col * 48, top + 40 + row * 78};
	}

	/** Sorts utilitaires : 3e rangée, à droite de l'ultime. */
	private int[] utilPos(int j) {
		return new int[]{left + 16 + (2 + j) * 48, top + 196};
	}

	private int[] ultPos() {
		int[] p50 = nodePos(5);
		return new int[]{p50[0] - 2, p50[1] + 46};
	}

	// ---------------------------------------------------------------- rendu

	/** Fond : cadre, panneaux et textes (les boutons sont dessinés par-dessus). */
	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(g, mouseX, mouseY, partialTick);
		Player p = player();
		if (p == null) return;
		RpgData d = RpgAttachments.get(p);
		RpgClass c = d.clazz().orElse(null);

		frame(g, left, top, left + W, top + H);
		int classColor = c == null ? 0xFFFFFFFF : (c.color | 0xFF000000);
		g.fillGradient(left + 2, top + 2, left + W - 2, top + 22, (classColor & 0x00FFFFFF) | 0xAA000000, 0x00000000);
		g.text(font, (c == null ? "Sans classe" : c.displayName) + "  ·  Niveau " + d.level(), left + 10, top + 8, classColor, true);
		String purse = "Bourse : " + com.carlostm2.rpgmod.item.Economy.format(com.carlostm2.rpgmod.item.Economy.purse(p));
		g.text(font, purse, left + W / 2 - font.width(purse) / 2 + 30, top + 8, 0xFFF0C040, true);
		if (tab != Tab.PERSONNAGE) g.text(font, tab.label, left + W - 10 - font.width(tab.label), top + 8, GOLD, true);
		// Onglet actif souligné.
		highlightTabs(g);

		switch (tab) {
			case PERSONNAGE -> drawCharacter(g, p, d, c, mouseX, mouseY);
			case SORTS -> drawSpells(g, p, d, c, mouseX, mouseY);
			case TALENTS -> talents.draw(this, g, font, left, top, W, H, p);
			case CARNET -> carnet.draw(this, g, font, left, top, W, H, p);
			case GUILDE -> SocialTabs.drawGuild(this, g, font, left, top, W, H);
			case BANQUE -> SocialTabs.drawBank(this, g, font, left, top, W, H);
			case VENTES -> SocialTabs.drawAuctions(this, g, font, left, top, W, H);
			case EQUIPEMENT -> drawEquipment(g, p, d, mouseX, mouseY);
			case METIERS -> professions.drawBackground(this, g, font, left, top, W, H, p, mouseX, mouseY);
			case MARCHAND -> shop.drawBackground(this, g, font, left, top, W, H, p, mouseX, mouseY);
			case QUETES -> quests.drawBackground(this, g, font, left, top, W, H, p, mouseX, mouseY);
			case TITRES -> titles.drawBackground(this, g, font, left, top, W, H, p);
			case CARTES -> cards.drawBackground(this, g, font, left, top, W, H, p);
			case ROYAUMES -> kingdoms.draw(this, g, font, left, top, W, H, p);
		}
	}

	/** Premier plan : boutons, puis nœuds et emplacements de l'arbre dessinés par-dessus. */
	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		Player p = player();
		if (p != null) {
			int points = RpgAttachments.get(p).points();
			for (Button b : statButtons) b.active = points > 0;
		}
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		if (p != null && tab == Tab.EQUIPEMENT) drawJewelSlots(g, p, mouseX, mouseY);
		if (p != null && tab == Tab.METIERS) professions.drawForeground(g, font, p, mouseX, mouseY);
		if (p != null && tab == Tab.MARCHAND) shop.refresh(p);
		if (p != null && tab == Tab.QUETES) quests.drawForeground(g, font, p, mouseX, mouseY);
		if (p != null && tab == Tab.TITRES) titles.drawForeground(g, font, p, mouseX, mouseY);
		if (p != null && tab == Tab.CARTES) cards.drawForeground(g, font, p, mouseX, mouseY);
		if (p != null && tab == Tab.PERSONNAGE) drawElements(g, left + 204, top + 210, RpgAttachments.get(p), mouseX, mouseY);
		if (p == null || tab != Tab.SORTS) return;
		RpgData d = RpgAttachments.get(p);
		SpellData sd = SpellEngine.spells(p);
		for (Node n : nodes) drawNode(g, p, d, sd, n, mouseX, mouseY);
		for (int i = 0; i < slotButtons.size(); i++) {
			Button b = slotButtons.get(i);
			Spell s = Spells.get(sd.slot(i));
			int bx = b.getX(), by = b.getY();
			boolean hover = b.isHovered();
			g.fill(bx, by, bx + 104, by + 20, hover && selected != null ? 0xFF3D3420 : 0xFF221D16);
			g.outline(bx, by, 104, 20, selected != null ? GOLD : 0xFF5A5040);
			g.text(font, RpgModClient.spellKeyLabel(i), bx + 4, by + 6, GOLD, true);
			if (s != null) com.carlostm2.rpgmod.client.hud.SpellIcons.draw(g, s, bx + 14, by + 2, 16);
			g.text(font, s == null ? "—" : trim(s.name(), 70), bx + 33, by + 6, s == null ? MUTED : TEXT, false);
		}
	}

	private void highlightTabs(GuiGraphicsExtractor g) {
		int[] txs = {left + 8, left + 8};
		for (Tab t : Tab.values()) {
			int w = font.width(t.label) + 6;
			int tx = txs[t.row];
			if (t == tab) {
				int ty = t.row == 0 ? top - 36 : top - 18;
				g.fill(tx, ty + 16, tx + w, ty + 18, GOLD);
			}
			txs[t.row] += w + 2;
		}
	}

	private static final net.minecraft.resources.Identifier PANEL = com.carlostm2.rpgmod.RpgMod.id("menu/panel");

	private void frame(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2) {
		g.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, PANEL, x1, y1, x2 - x1, y2 - y1);
	}

	private void panel(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, String title) {
		g.fill(x1, y1, x2, y2, 0x55000000);
		g.outline(x1, y1, x2 - x1, y2 - y1, 0xAA7D6608);
		if (title != null) {
			g.fillGradient(x1 + 1, y1 + 1, x2 - 1, y1 + 12, 0xAA5A4410, 0x331A1408);
			g.fill(x1 + 1, y1 + 12, x2 - 1, y1 + 13, 0xCCD4AC0D);
			g.text(font, "◆ " + title, x1 + 4, y1 + 2, GOLD, true);
		}
	}

	private void bar(GuiGraphicsExtractor g, int x, int y, int w, float ratio, int color, String label) {
		ratio = Math.max(0, Math.min(1, ratio));
		g.fill(x, y, x + w, y + 9, 0xFF222222);
		g.fillGradient(x, y, x + Math.round(w * ratio), y + 9, color, (color & 0xFEFEFE) >> 1 | 0xFF000000);
		g.outline(x, y, w, 9, 0xFF000000);
		g.centeredText(font, label, x + w / 2, y + 1, 0xFFFFFFFF);
	}

	// ---------------------------------------------------------------- onglet Personnage

	private void drawCharacter(GuiGraphicsExtractor g, Player p, RpgData d, RpgClass c, int mx, int my) {
		// Colonne de gauche : progression et caractéristiques.
		panel(g, left + 8, top + 28, left + 190, top + H - 8, "Progression");
		boolean maxed = d.level() >= Progression.MAX_LEVEL;
		float xpRatio = maxed ? 1 : (float) d.xp() / Progression.xpToNext(d.level());
		bar(g, left + 14, top + 44, 170, xpRatio, 0xFF27AE60, maxed ? "Niveau max" : d.xp() + " / " + Progression.xpToNext(d.level()) + " XP");
		g.text(font, "Points à répartir : " + d.points(), left + 14, top + 58, d.points() > 0 ? 0xFF7DCEA0 : MUTED, true);

		Stat[] stats = Stat.values();
		for (int i = 0; i < stats.length; i++) {
			Stat s = stats[i];
			int y = top + 76 + i * 20;
			int gear = Gear.bonus(p, s);
			g.text(font, s.displayName, left + 14, y + 4, TEXT, true);
			String v = d.stat(s) + (gear > 0 ? " +" + gear : "");
			g.text(font, v, left + 128 - font.width(v), y + 4, 0xFFF7DC6F, true);
			if (inside(mx, my, left + 12, y, 120, 16)) {
				g.setComponentTooltipForNextFrame(font, List.of(
						Component.literal(s.displayName).withStyle(ChatFormatting.GOLD),
						Component.literal(s.description).withStyle(ChatFormatting.GRAY),
						Component.literal("Points : " + d.stat(s) + (gear > 0 ? "  ·  Équipement : +" + gear : "")).withStyle(ChatFormatting.DARK_GRAY)), mx, my);
			}
		}

		// Colonne de droite : valeurs calculées, passif, éléments.
		int x = left + 198;
		panel(g, x, top + 28, left + W - 8, top + 132, "Caractéristiques");
		float maxMana = Stats.maxMana(p);
		String[][] lines = {
				{"PV max", String.format("%.0f", p.getMaxHealth())},
				{"Mana max", String.format("%.0f", maxMana)},
				{"Régén. mana", String.format("%.1f / s", Stats.manaRegen(p))},
				{"Dégâts physiques", String.format("+%d %%", Stats.total(p, Stat.FORCE))},
				{"Sorts (" + com.carlostm2.rpgmod.spell.SpellMath.spellStat(p, null).displayName + ")",
						String.format("+%d %%", Stats.total(p, com.carlostm2.rpgmod.spell.SpellMath.spellStat(p, null)))},
				{"Vitesse d'attaque", String.format("+%.1f %%", 0.5 * Stats.total(p, Stat.AGILITE))},
				{"Critique", String.format("%.1f %%", 0.2 * Stats.total(p, Stat.CHANCE))},
				{"Ascension", com.carlostm2.rpgmod.rpg.RpgAttachments.mastery(p) ? "Maîtrise"
						: com.carlostm2.rpgmod.rpg.RpgAttachments.awakening(p).map(a -> a.displayName)
						.orElse(com.carlostm2.rpgmod.rpg.RpgAttachments.secondClass(p).map(k -> "+ " + k.displayName).orElse("—"))},
		};
		for (int i = 0; i < lines.length; i++) {
			int y = top + 44 + i * 11;
			g.text(font, lines[i][0], x + 6, y, MUTED, false);
			g.text(font, lines[i][1], left + W - 14 - font.width(lines[i][1]), y, TEXT, false);
		}

		panel(g, x, top + 136, left + W - 8, top + 190, c == null ? "Passif" : "Passif : " + c.passiveName());
		if (c != null) g.textWithWordWrap(font, Component.literal(c.passive()), x + 6, top + 151, W - 214, 0xFFD5D0C4);

		panel(g, x, top + 194, left + W - 8, top + H - 8, elementsTitle());
	}

	/** Titre du panneau : tes deux éléments actifs (sorts, arme) et la réaction qu'ils déclenchent. */
	private String elementsTitle() {
		var act = com.carlostm2.rpgmod.rpg.ElementStats.active(player());
		var second = RpgAttachments.element2(player()).orElse(null);
		if (act[0] != null && second != null) return "Éléments : " + act[0].displayName + " + " + second.displayName;
		var hid = com.carlostm2.rpgmod.rpg.Fusion.hidden(player());
		if (act[0] != null && !hid.isEmpty()) return "Éléments : " + act[0].displayName + " + " + hid.iterator().next().displayName;
		if (act[0] == null && act[1] == null) return "Éléments";
		if (act[0] == null || act[1] == null) return "Élément : " + (act[0] != null ? act[0] : act[1]).displayName;
		return "Sorts : " + act[0].displayName + " · Arme : " + act[1].displayName;
	}

	private static String elementState(RpgData d, com.carlostm2.rpgmod.rpg.Element chosen, com.carlostm2.rpgmod.rpg.Element chosen2, boolean isChosen, boolean isSecond) {
		if (isChosen) return "Ton élément principal";
		if (isSecond) return "Ton deuxième élément";
		if (d.level() < com.carlostm2.rpgmod.rpg.Element.UNLOCK_LEVEL) return "Se débloque au niveau 50";
		if (chosen == null) return "Clique pour en faire ton élément principal (définitif)";
		var hid = com.carlostm2.rpgmod.rpg.Fusion.hidden(net.minecraft.client.Minecraft.getInstance().player);
		if (!hid.isEmpty()) return "2e emplacement : " + hid.iterator().next().displayName + " (élément caché)";
		if (chosen2 == null) return d.level() >= com.carlostm2.rpgmod.rpg.Element.SECOND_LEVEL
				? "Clique pour en faire ton deuxième élément (définitif)" : "Deuxième élément au niveau 150";
		return "Change avec une Pierre de réharmonisation";
	}

	private void drawElements(GuiGraphicsExtractor g, int x, int y, RpgData d, int mx, int my) {
		boolean open = d.level() >= 50;
		com.carlostm2.rpgmod.rpg.Element chosen = RpgAttachments.element(player()).orElse(null);
		com.carlostm2.rpgmod.rpg.Element chosen2 = RpgAttachments.element2(player()).orElse(null);
		for (int i = 0; i < ELEMENTS.length; i++) {
			int ex = x + i * 26;
			int color = (int) ELEMENTS[i][1];
			boolean isSecond = chosen2 != null && chosen2.ordinal() == i;
			boolean isChosen = chosen != null && chosen.ordinal() == i;
			g.fill(ex, y, ex + 22, y + 22, 0xFF1A1612);
			g.fill(ex + 1, y + 1, ex + 21, y + 21, open ? (color & 0x00FFFFFF) | (isChosen ? 0xDD000000 : 0x66000000) : 0x55333333);
			g.outline(ex, y, 22, 22, isChosen ? 0xFFFFD700 : open ? color : 0xFF555555);
			if (isChosen) g.outline(ex - 2, y - 2, 26, 26, 0xFFFFD700);
			if (isSecond) {
				g.fill(ex + 1, y + 1, ex + 21, y + 21, (color & 0x00FFFFFF) | 0xAA000000);
				g.outline(ex - 2, y - 2, 26, 26, 0xFFC0C8D0);
			}
			g.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,
					com.carlostm2.rpgmod.RpgMod.id("spell/" + ELEMENT_ICONS[i]), ex + 3, y + 3, 16, 16);
			if (!open) g.fill(ex + 1, y + 1, ex + 21, y + 21, 0x99101010);
			// Résistance totale à cet élément (équipement + élément choisi), en vert ou en rouge si malus.
			int resAll = com.carlostm2.rpgmod.rpg.ElementStats.resist(player(), com.carlostm2.rpgmod.rpg.Element.values()[i]);
			g.centeredText(font, (resAll > 0 ? "+" : "") + resAll + "%", ex + 11, y + 25,
					resAll > 0 ? 0xFF7DCEA0 : resAll < 0 ? 0xFFE74C3C : 0xFF6B6455);
			if (inside(mx, my, ex, y, 22, 22)) {
				List<Component> tip = new java.util.ArrayList<>(List.of(
						Component.literal((String) ELEMENTS[i][0]).withStyle(s -> s.withColor(color & 0xFFFFFF)),
						Component.literal((String) ELEMENTS[i][2]).withStyle(ChatFormatting.GRAY),
						Component.literal(elementState(d, chosen, chosen2, isChosen, isSecond))
								.withStyle(isChosen ? ChatFormatting.GOLD : isSecond ? ChatFormatting.WHITE : open ? ChatFormatting.GREEN : ChatFormatting.RED),
						Component.literal("S'ajoute à tous tes sorts, et à 1 attaque de base sur 4.").withStyle(ChatFormatting.DARK_GRAY),
						Component.literal("Effet : " + com.carlostm2.rpgmod.rpg.Element.values()[i].effect).withStyle(ChatFormatting.GRAY),
						Component.literal("Élément principal (niv. 50) : +15 % de dégâts à tous tes sorts.").withStyle(ChatFormatting.GOLD),
						Component.literal("2e emplacement (niv. 150, facultatif) : un 2e élément (+8 % sur ses coups) OU un élément caché (Temps, Espace).").withStyle(ChatFormatting.GRAY),
						Component.literal("Tes sorts frappent avec ton élément. Une arme à ligne élémentaire ajoute son élément à tes coups d'arme.")
								.withStyle(ChatFormatting.DARK_AQUA),
						Component.literal(elementWheelLine(com.carlostm2.rpgmod.rpg.Element.values()[i])).withStyle(ChatFormatting.YELLOW),
						Component.literal("Stat de l'élément : " + com.carlostm2.rpgmod.rpg.Element.values()[i].affinity.displayName
								+ " → +1 % à tous tes dégâts par point si c'est ton élément principal (+"
								+ Stats.total(player(), com.carlostm2.rpgmod.rpg.Element.values()[i].affinity) + " %)").withStyle(ChatFormatting.LIGHT_PURPLE),
						Component.literal("Sur une arme de cet élément : +0,5 % par point (max +75 %) → +"
								+ com.carlostm2.rpgmod.rpg.ElementStats.affinity(player(), com.carlostm2.rpgmod.rpg.Element.values()[i]) + " %").withStyle(ChatFormatting.DARK_PURPLE),
						Component.literal("Résistance totale : " + com.carlostm2.rpgmod.rpg.ElementStats.resist(player(), com.carlostm2.rpgmod.rpg.Element.values()[i])
								+ " % (élément choisi : " + com.carlostm2.rpgmod.rpg.ElementStats.innate(player(), com.carlostm2.rpgmod.rpg.Element.values()[i])
								+ " %). Choisir cet élément : +15 % contre lui-même, -10 % contre " + com.carlostm2.rpgmod.rpg.Element.values()[i].counter().displayName + ".")
								.withStyle(ChatFormatting.AQUA),
						Component.literal("Ton équipement : +" + com.carlostm2.rpgmod.rpg.ElementStats.damage(player(), com.carlostm2.rpgmod.rpg.Element.values()[i])
								+ " % de dégâts, " + String.format("%+d", com.carlostm2.rpgmod.rpg.ElementStats.resist(player(), com.carlostm2.rpgmod.rpg.Element.values()[i])
								- com.carlostm2.rpgmod.rpg.ElementStats.innate(player(), com.carlostm2.rpgmod.rpg.Element.values()[i])) + " % de résistance")
								.withStyle(ChatFormatting.AQUA)));
				g.setComponentTooltipForNextFrame(font, tip, mx, my);
			}
		}
	}

	private static String elementWheelLine(com.carlostm2.rpgmod.rpg.Element e) {
		String strong = e.strongAgainst().displayName;
		var weak = e.weakAgainst();
		return "Fort contre " + strong + " (+25 %)" + (weak == null ? "" : ", faible contre " + weak.displayName + " (-20 %)");
	}

	// ---------------------------------------------------------------- onglet Sorts

	private void drawSpells(GuiGraphicsExtractor g, Player p, RpgData d, RpgClass c, int mx, int my) {
		if (c == null) return;
		SpellData sd = SpellEngine.spells(p);
		panel(g, left + 8, top + 28, left + 260, top + H - 8, "Arbre de sorts — " + c.displayName);

		// Liens entre les nœuds.
		for (int i = 0; i < TREE_LEVELS.length - 1; i++) {
			int[] a = nodePos(i), b = nodePos(i + 1);
			boolean on = d.level() >= TREE_LEVELS[i + 1];
			int col = on ? GOLD : 0xFF4A4438;
			if (i == 4) {
				// Fin de la 1re rangée vers le début de la 2e.
				g.fill(a[0] + 14, a[1] + 30, a[0] + 16, a[1] + 38, col);
				g.fill(b[0] + 14, a[1] + 37, a[0] + 16, a[1] + 39, col);
				g.fill(b[0] + 14, a[1] + 38, b[0] + 16, b[1], col);
			} else {
				g.fill(a[0] + 30, a[1] + 14, b[0], a[1] + 16, col);
			}
		}
		int[] p50 = nodePos(5), pu = ultPos();
		g.fill(p50[0] + 14, p50[1] + 30, p50[0] + 16, pu[1], d.level() >= 50 ? 0xFFF4D03F : 0xFF4A4438);
		if (!com.carlostm2.rpgmod.spell.kit.UtilitySpells.of(c).isEmpty()) {
			int[] u0 = utilPos(0);
			g.text(font, "Utilitaires", u0[0] - 52, u0[1] + 11, 0xFF7DCEA0, false);
			int[] u1 = utilPos(1);
			g.fill(u0[0] + 30, u0[1] + 14, u1[0], u0[1] + 16, d.level() >= com.carlostm2.rpgmod.spell.kit.UtilitySpells.LEVEL_CONTROL ? 0xFF7DCEA0 : 0xFF4A4438);
		}

		// Colonne de droite : emplacements, puissance, élément.
		int x = left + 264;
		panel(g, x, top + 28, left + W - 4, top + 168, "Emplacements");
		Spell ult = Spells.get(sd.slot(SpellData.ULT_SLOT));
		g.text(font, RpgModClient.spellKeyLabel(SpellData.ULT_SLOT) + "  ★ " + (ult == null ? "Ultime au niv. 50" : trim(ult.name(), 100)),
				x + 6, top + 153, 0xFFF4D03F, true);

		panel(g, x, top + 172, left + W - 4, top + H - 8, "Puissance");
		g.text(font, "Force " + Stats.total(p, Stat.FORCE) + "  ·  Intel. " + Stats.total(p, Stat.INTELLIGENCE), x + 6, top + 188, TEXT, false);
		g.text(font, String.format("Niveau x%.2f · Classe x%.2f", SpellMath.levelScale(p), SpellMath.classScale(c)), x + 6, top + 200, MUTED, false);
		String el = RpgAttachments.element(p).map(e -> e.displayName).orElse(d.level() >= 50 ? "à choisir (menu Personnage)" : "au niveau 50")
				+ RpgAttachments.element2(p).map(e -> " + " + e.displayName)
						.orElse(com.carlostm2.rpgmod.rpg.Fusion.hidden(p).stream().findFirst().map(h -> " + " + h.displayName).orElse(""));
		g.text(font, "Élément : " + el, x + 6, top + 212, MUTED, false);
		WeaponKind wk = Gear.classWeapon(p);
		g.text(font, "Arme : " + (wk == null ? "aucune !" : wk.displayName), x + 6, top + 224, wk == null ? 0xFFE74C3C : MUTED, false);

		if (selected != null) {
			g.centeredText(font, "Clique un emplacement pour équiper « " + selected.name() + " »", left + 134, top + H - 20, 0xFF7DCEA0);
		}
	}

	private void drawNode(GuiGraphicsExtractor g, Player p, RpgData d, SpellData sd, Node n, int mx, int my) {
		Button b = n.button();
		int x = b.getX(), y = b.getY(), size = b.getWidth();
		RpgClass c = d.clazz().orElse(null);
		boolean isUlt = n.spell() != null && n.spell().ultimate();
		boolean unlocked = n.spell() != null && SpellEngine.unlocked(d, n.spell());
		boolean equipped = n.spell() != null && sd.slots().contains(n.spell().id());
		boolean future = n.spell() == null;
		int classColor = c == null ? 0xFFAAAAAA : (c.color | 0xFF000000);

		int bg = future ? 0xFF1C1A17 : unlocked ? (classColor & 0x00FFFFFF) | 0x99000000 : 0xFF2A2620;
		g.fill(x, y, x + size, y + size, bg);
		int border = isUlt ? 0xFFF4D03F : equipped ? GOLD : unlocked ? classColor : 0xFF4A4438;
		g.outline(x, y, size, size, border);
		if (n.spell() == selected && selected != null) g.outline(x - 2, y - 2, size + 4, size + 4, 0xFF7DCEA0);
		if (b.isHovered()) g.outline(x + 1, y + 1, size - 2, size - 2, 0x88FFFFFF);

		int icon = size - 8;
		net.minecraft.resources.Identifier iconId = future
				? com.carlostm2.rpgmod.client.hud.SpellIcons.of(n.future() == null ? "" : slug(n.future().name()))
				: com.carlostm2.rpgmod.client.hud.SpellIcons.of(n.spell());
		g.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, iconId, x + 4, y + 4, icon, icon);
		if (!unlocked) g.fill(x + 1, y + 1, x + size - 1, y + size - 1, future ? 0xC0100E0C : 0x99100E0C);
		if (isUlt) g.centeredText(font, "★", x + size - 5, y + 2, 0xFFF4D03F);
		g.centeredText(font, isUlt ? "Ultime" : "Niv. " + n.level(), x + size / 2, y + size + 2,
				d.level() >= n.level() ? TEXT : 0xFF6B6455);

		if (b.isHovered()) g.setComponentTooltipForNextFrame(font, tooltip(p, d, n, unlocked, equipped), mx, my);
	}

	/** Ce que chaque élément ajoute à ce sort précis (dans l'ordre de {@link #ELEMENTS}). */
	private static String[] elementEffects(Spell s, double dmg) {
		if (dmg > 0) {
			return new String[]{
					String.format("brûle %.1f dégâts/s pendant 3 s", dmg * 0.25),
					"ralentit 2 s, gèle au 3e coup",
					"repousse de " + (s.ultimate() ? 6 : 3) + " blocs, +20 % vitesse 3 s",
					String.format("étourdit %.1f s, +10 %% défense", s.ultimate() ? 1.5 : 0.5),
					String.format("rebondit sur 2 ennemis (%.1f dégâts)", dmg * 0.5),
					String.format("soigne les alliés proches de %.1f PV", dmg * 0.3),
					String.format("draine %.1f PV, -15 %% dégâts ennemis", dmg * 0.15)};
		}
		return new String[]{
				"enflamme les ennemis à 3 blocs (2 s)",
				"retire les ralentissements et gels subis",
				"+40 % vitesse de déplacement 3 s",
				"+20 % défense 3 s",
				"électrise l'ennemi le plus proche (8 blocs)",
				"soigne les alliés proches (5 % PV max)",
				"affaiblit les ennemis proches 5 s"};
	}

	private List<Component> tooltip(Player p, RpgData d, Node n, boolean unlocked, boolean equipped) {
		List<Component> out = new ArrayList<>();
		if (n.spell() == null) {
			FutureSpells.Entry f = n.future();
			out.add(Component.literal(f == null ? "Sort à venir" : f.name()).withStyle(ChatFormatting.GRAY, ChatFormatting.BOLD));
			out.add(Component.literal("Niveau " + n.level() + " — arrive en V2").withStyle(ChatFormatting.DARK_GRAY));
			if (f != null) wrap(f.effect(), 220).forEach(l -> out.add(Component.literal(l).withStyle(ChatFormatting.GRAY)));
			return out;
		}
		Spell s = n.spell();
		out.add(Component.literal(s.name()).withStyle(s.ultimate() ? ChatFormatting.YELLOW : ChatFormatting.GOLD, ChatFormatting.BOLD));
		out.add(Component.literal((s.ultimate() ? "Ultime" : "Sort") + " · niveau " + s.level() + " · " + (s.magic() ? "magique" : "physique"))
				.withStyle(ChatFormatting.DARK_GRAY));
		if (SpellMath.dealsDamage(s)) {
			out.add(Component.literal(String.format("Dégâts : %.1f par coup", SpellMath.damage(p, s, 1f)))
					.withStyle(ChatFormatting.RED)
					.append(Component.literal(String.format("  (base %.1f)", s.baseDamage())).withStyle(ChatFormatting.DARK_GRAY)));
		} else {
			out.add(Component.literal("Pas de dégâts directs").withStyle(ChatFormatting.DARK_GRAY));
		}
		out.add(Component.literal(String.format("Mana : %d  ·  Recharge : %.1f s", s.mana(), s.cooldown() / 20.0)).withStyle(ChatFormatting.AQUA));
		wrap(s.description(), 220).forEach(l -> out.add(Component.literal(l).withStyle(ChatFormatting.GRAY)));
		out.add(Component.literal("Avec un élément (niveau 50) :").withStyle(ChatFormatting.DARK_AQUA));
		double dmg = SpellMath.dealsDamage(s) ? SpellMath.damage(p, s, 1f) : 0;
		String[] fx = elementEffects(s, dmg);
		int mine = RpgAttachments.element(p).map(Enum::ordinal).orElse(-1);
		for (int i = 0; i < ELEMENTS.length; i++) {
			int color = (int) ELEMENTS[i][1];
			boolean active = i == mine;
			out.add(Component.literal((active ? "▶ " : " ") + ELEMENTS[i][0] + " : ").withStyle(st -> st.withColor(color & 0xFFFFFF).withBold(active))
					.append(Component.literal(fx[i]).withStyle(active ? ChatFormatting.WHITE : ChatFormatting.GRAY)));
		}
		if (!unlocked) out.add(Component.literal("Débloqué au niveau " + s.level()).withStyle(ChatFormatting.RED));
		else if (s.ultimate()) out.add(Component.literal("Toujours équipé sur la touche " + RpgModClient.spellKeyLabel(SpellData.ULT_SLOT)).withStyle(ChatFormatting.YELLOW));
		else if (equipped) out.add(Component.literal("Équipé").withStyle(ChatFormatting.GREEN));
		else out.add(Component.literal("Clique pour l'équiper").withStyle(ChatFormatting.GREEN));
		return out;
	}

	// ---------------------------------------------------------------- onglet Équipement

	private void drawEquipment(GuiGraphicsExtractor g, Player p, RpgData d, int mx, int my) {
		panel(g, left + 8, top + 28, left + 196, top + H - 8, "Équipement porté");
		Object[][] slots = {
				{"Tête", p.getItemBySlot(EquipmentSlot.HEAD)},
				{"Torse", p.getItemBySlot(EquipmentSlot.CHEST)},
				{"Jambes", p.getItemBySlot(EquipmentSlot.LEGS)},
				{"Pieds", p.getItemBySlot(EquipmentSlot.FEET)},
				{"Main droite", p.getMainHandItem()},
				{"Main gauche", p.getOffhandItem()},
		};
		for (int i = 0; i < slots.length; i++) {
			int y = top + 44 + i * 30;
			slot(g, left + 16, y, (ItemStack) slots[i][1], mx, my);
			ItemStack st = (ItemStack) slots[i][1];
			g.text(font, (String) slots[i][0], left + 42, y + 2, MUTED, false);
			g.text(font, st.isEmpty() ? "—" : trim(st.getHoverName().getString(), 140), left + 42, y + 12, TEXT, false);
		}

		panel(g, left + 200, top + 28, left + W - 8, top + H - 8, "Bijoux et panoplies");
		com.carlostm2.rpgmod.item.JewelSlots js = com.carlostm2.rpgmod.item.Equipment.jewels(p);
		for (int i = 0; i < com.carlostm2.rpgmod.item.Jewel.SLOTS; i++) {
			int y = top + 44 + i * 30;
			ItemStack st = js.get(i);
			g.text(font, com.carlostm2.rpgmod.item.Jewel.SLOT_NAMES[i], left + 234, y + 2, MUTED, false);
			g.text(font, st.isEmpty() ? (i == com.carlostm2.rpgmod.item.Jewel.RELIC_SLOT ? "— (relique des grands boss)" : "— (clic droit sur un bijou)") : trim(st.getHoverName().getString(), 150), left + 234, y + 12,
					st.isEmpty() ? 0xFF6B6455 : TEXT, false);
		}
		int y = top + 196;
		boolean any = false;
		for (com.carlostm2.rpgmod.item.ArmorSet set : com.carlostm2.rpgmod.item.ArmorSet.values()) {
			int n = com.carlostm2.rpgmod.item.Equipment.pieces(p, set);
			if (n == 0) continue;
			any = true;
			g.text(font, set.displayName + " " + n + "/" + set.size(), left + 208, y, set.color | 0xFF000000, true);
			StringBuilder b = new StringBuilder();
			for (Object[] t : set.tiers()) if (n >= (int) t[0]) b.append(b.isEmpty() ? "" : " · ").append(t[1]);
			g.text(font, trim(b.isEmpty() ? "2 pièces pour le 1er bonus" : b.toString(), W - 300), left + 290, y, n >= 2 ? 0xFF7DCEA0 : MUTED, false);
			if (inside(mx, my, left + 208, y - 1, W - 220, 11)) {
				List<Component> tip = new ArrayList<>();
				tip.add(Component.literal("Panoplie " + set.of() + " — " + n + "/" + set.size()).withStyle(st -> st.withColor(set.color)));
				for (Object[] t : set.tiers()) tip.add(Component.literal(t[0] + " : " + t[1]).withStyle(n >= (int) t[0] ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY));
				tip.add(Component.literal("Pièces : " + set.composition()).withStyle(ChatFormatting.GRAY));
				g.setComponentTooltipForNextFrame(font, tip, mx, my);
			}
			y += 12;
		}
		if (!any) g.textWithWordWrap(font, Component.literal("Les panoplies vont de 2 à 9 pièces (armures, bijoux, arme). Bonus dès 2 pièces."),
				left + 208, y, W - 224, 0xFF8A8475);
	}

	private void drawJewelSlots(GuiGraphicsExtractor g, Player p, int mx, int my) {
		com.carlostm2.rpgmod.item.JewelSlots js = com.carlostm2.rpgmod.item.Equipment.jewels(p);
		for (int i = 0; i < jewelButtons.size(); i++) {
			Button b = jewelButtons.get(i);
			ItemStack st = js.get(i);
			int x = b.getX(), y = b.getY();
			g.fill(x, y, x + 20, y + 20, 0xFF14110D);
			g.outline(x, y, 20, 20, b.isHovered() && !st.isEmpty() ? GOLD : 0xFF5A5040);
			if (!st.isEmpty()) {
				g.item(st, x + 2, y + 2);
				if (b.isHovered()) {
					List<Component> lines = new ArrayList<>(Screen.getTooltipFromItem(minecraft, st));
					lines.add(Component.literal("Clic : retirer").withStyle(ChatFormatting.YELLOW));
					g.setComponentTooltipForNextFrame(font, lines, mx, my);
				}
			}
		}
	}

	private void slot(GuiGraphicsExtractor g, int x, int y, ItemStack stack, int mx, int my) {
		g.fill(x, y, x + 20, y + 20, 0xFF14110D);
		g.outline(x, y, 20, 20, 0xFF5A5040);
		if (!stack.isEmpty()) {
			g.item(stack, x + 2, y + 2);
			if (inside(mx, my, x, y, 20, 20)) g.setTooltipForNextFrame(font, stack, mx, my);
		}
	}

	// ---------------------------------------------------------------- outils

	private static boolean inside(int mx, int my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	private String trim(String s, int maxWidth) {
		if (font.width(s) <= maxWidth) return s;
		while (s.length() > 1 && font.width(s + "…") > maxWidth) s = s.substring(0, s.length() - 1);
		return s + "…";
	}

	private List<String> wrap(String text, int maxWidth) {
		List<String> lines = new ArrayList<>();
		StringBuilder cur = new StringBuilder();
		for (String word : text.split(" ")) {
			String next = cur.isEmpty() ? word : cur + " " + word;
			if (font.width(next) > maxWidth && !cur.isEmpty()) {
				lines.add(cur.toString());
				cur = new StringBuilder(word);
			} else {
				cur = new StringBuilder(next);
			}
		}
		if (!cur.isEmpty()) lines.add(cur.toString());
		return lines;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
