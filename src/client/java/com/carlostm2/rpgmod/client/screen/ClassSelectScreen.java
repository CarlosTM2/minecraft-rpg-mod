package com.carlostm2.rpgmod.client.screen;

import com.carlostm2.rpgmod.net.ChooseClassPayload;
import com.carlostm2.rpgmod.net.ChooseRacePayload;
import com.carlostm2.rpgmod.race.Race;
import com.carlostm2.rpgmod.race.Races;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.rpg.RpgClass;
import com.carlostm2.rpgmod.rpg.Stat;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Création du personnage : d'abord la race, puis la classe de base (définitives). */
public class ClassSelectScreen extends Screen {
	private RpgClass selected;
	private Race race;
	/** Étape « race » tant que le joueur n'en a pas (ou qu'il vient d'en choisir une sans confirmation serveur). */
	private boolean raceStep;
	private Button confirm;

	public ClassSelectScreen() {
		super(Component.literal("Création du personnage"));
		Minecraft mc = Minecraft.getInstance();
		raceStep = mc.player != null && Races.of(mc.player).isEmpty();
	}

	/** Faut-il ouvrir cet écran (race ou classe manquante) ? */
	public static boolean needed(net.minecraft.world.entity.player.Player p) {
		return Races.of(p).isEmpty() || RpgAttachments.get(p).clazz().isEmpty();
	}

	@Override
	protected void init() {
		int bw = 100, bh = 20, gap = 6, cols = raceStep ? 3 : 2;
		int startX = width / 2 - (cols * bw + (cols - 1) * gap) / 2;
		int startY = 40;
		if (raceStep) {
			Race[] races = Race.values();
			for (int i = 0; i < races.length; i++) {
				Race r = races[i];
				addRenderableWidget(Button.builder(Component.literal(r.displayName).withStyle(st -> st.withColor(r.color)), b -> {
							race = r;
							confirm.active = true;
						})
						.bounds(startX + (i % cols) * (bw + gap), startY + (i / cols) * (bh + 4), bw, bh).build());
			}
		} else {
			RpgClass[] classes = RpgClass.values();
			for (int i = 0; i < classes.length; i++) {
				RpgClass c = classes[i];
				addRenderableWidget(Button.builder(Component.literal(c.displayName), b -> {
							selected = c;
							confirm.active = true;
						})
						.bounds(startX + (i % cols) * (bw + gap), startY + (i / cols) * (bh + 4), bw, bh).build());
			}
		}
		confirm = addRenderableWidget(Button.builder(Component.literal("Confirmer"), b -> {
					if (raceStep && race != null) {
						ClientPlayNetworking.send(new ChooseRacePayload(race.id));
						raceStep = false;
						Minecraft mc = Minecraft.getInstance();
						if (mc.player != null && RpgAttachments.get(mc.player).clazz().isPresent()) onClose();
						else rebuildWidgets();
					} else if (!raceStep && selected != null) {
						ClientPlayNetworking.send(new ChooseClassPayload(selected.id));
						onClose();
					}
				})
				.bounds(width / 2 - 50, height - 34, 100, 20)
				.build());
		confirm.active = false;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		g.centeredText(font, Component.literal(raceStep ? "1. Choisis ta race" : "2. Choisis ta classe"), width / 2, 20, 0xFFFFD700);
		int y = 40 + 5 * 24 + 4;
		if (raceStep) {
			if (race != null) {
				g.centeredText(font, Component.literal(race.displayName), width / 2, y, race.color | 0xFF000000);
				g.centeredText(font, Component.literal(race.description), width / 2, y + 12, 0xFFDDDDDD);
				StringBuilder s = new StringBuilder();
				for (var e : race.stats().entrySet()) s.append("+").append(e.getValue()).append(" ").append(e.getKey().displayName).append("   ");
				g.centeredText(font, Component.literal(s.toString().trim()), width / 2, y + 26, 0xFF7DCEA0);
				g.centeredText(font, Component.literal("Affinité " + race.element.displayName + " : +" + race.elementDamage + " dégâts, +"
						+ race.elementResist + " résistance"), width / 2, y + 38, race.element.color | 0xFF000000);
				g.centeredText(font, Component.literal("Pouvoir : " + race.passive), width / 2, y + 50, 0xFFFFD27F);
			} else {
				g.centeredText(font, Component.literal("Ta race change ta taille, tes stats de départ et te donne un pouvoir."),
						width / 2, y + 10, 0xFFAAAAAA);
			}
		} else if (selected != null) {
			g.centeredText(font, Component.literal(selected.displayName), width / 2, y, selected.color | 0xFF000000);
			g.centeredText(font, Component.literal(selected.description), width / 2, y + 12, 0xFFDDDDDD);
		} else {
			g.centeredText(font, Component.literal("Ce choix est définitif (un Sceau de renaissance permet de recommencer)."),
					width / 2, y + 10, 0xFFAAAAAA);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
