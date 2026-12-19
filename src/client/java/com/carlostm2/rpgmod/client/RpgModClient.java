package com.carlostm2.rpgmod.client;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.client.hud.RpgHud;
import com.carlostm2.rpgmod.client.hud.SpellHud;
import com.carlostm2.rpgmod.client.screen.ClassSelectScreen;
import com.carlostm2.rpgmod.client.screen.RpgMenuScreen;
import com.carlostm2.rpgmod.net.CastSpellPayload;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;

public class RpgModClient implements ClientModInitializer {
	public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(RpgMod.id("rpg"));
	public static KeyMapping statsKey;
	private static int attackTimer = 3;
	/** Sorts 1 à 5 puis ultime : R, G, V, B, N, H (modifiables dans les options). */
	public static final KeyMapping[] SPELL_KEYS = new KeyMapping[6];
	private static KeyMapping myriadeKey, historyKey, myriadeFormKey, myriadeUltChoiceKey;
	private static final int[] DEFAULT_KEYS = {InputConstants.KEY_R, InputConstants.KEY_G, InputConstants.KEY_V,
			InputConstants.KEY_B, InputConstants.KEY_N, InputConstants.KEY_H};
	private static final String[] DEFAULT_LABELS = {"R", "G", "V", "B", "N", "H"};

	@Override
	public void onInitializeClient() {
		Armor3D.init();
		com.carlostm2.rpgmod.world.UtilityBlocks.OPEN_CRAFT = () -> net.minecraft.client.Minecraft.getInstance().gui.setScreen(
				new com.carlostm2.rpgmod.client.screen.RpgMenuScreen(com.carlostm2.rpgmod.client.screen.RpgMenuScreen.Tab.METIERS));
		com.carlostm2.rpgmod.prof.Forgemagie.OPEN_BENCH = () -> net.minecraft.client.Minecraft.getInstance().gui.setScreen(new com.carlostm2.rpgmod.client.screen.ForgeScreen());
		// Marchands de la Halle du Carrefour : clic droit = onglet Marchand du menu.
		net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (!level.isClientSide() || !(entity instanceof net.minecraft.world.entity.npc.villager.Villager) || entity.getCustomName() == null
					|| !com.carlostm2.rpgmod.world.Market.MERCHANTS.contains(entity.getCustomName().getString()))
				return net.minecraft.world.InteractionResult.PASS;
			if (hand == net.minecraft.world.InteractionHand.MAIN_HAND)
				net.minecraft.client.Minecraft.getInstance().gui.setScreen(new com.carlostm2.rpgmod.client.screen.RpgMenuScreen(
						com.carlostm2.rpgmod.client.screen.RpgMenuScreen.Tab.MARCHAND));
			return net.minecraft.world.InteractionResult.SUCCESS;
		});
		statsKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.rpgmod.stats", InputConstants.KEY_K, CATEGORY));
		myriadeKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.rpgmod.myriade_ult", InputConstants.KEY_J, CATEGORY));
		historyKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.rpgmod.notifications", InputConstants.KEY_O, CATEGORY));
		myriadeFormKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.rpgmod.myriade_form", InputConstants.KEY_Y, CATEGORY));
		myriadeUltChoiceKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.rpgmod.myriade_ult_choice", InputConstants.KEY_U, CATEGORY));
		for (int i = 0; i < SPELL_KEYS.length; i++) {
			String name = i == 5 ? "key.rpgmod.ultimate" : "key.rpgmod.spell" + (i + 1);
			SPELL_KEYS[i] = KeyMappingHelper.registerKeyMapping(new KeyMapping(name, DEFAULT_KEYS[i], CATEGORY));
		}

		// HUD façon Wynncraft : nos barres remplacent les cœurs, la faim, l'armure et le niveau vanilla.
		HudElementRegistry.removeElement(net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements.HEALTH_BAR);
		HudElementRegistry.removeElement(net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements.FOOD_BAR);
		HudElementRegistry.removeElement(net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements.ARMOR_BAR);
		// Le nom de l'objet en main passe au-dessus de la barre de sorts.
		HudElementRegistry.removeElement(net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements.HELD_ITEM_TOOLTIP);
		HudElementRegistry.addLast(RpgMod.id("nom_en_main"), com.carlostm2.rpgmod.client.hud.HeldNameHud::extract);
		HudElementRegistry.removeElement(net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements.EXPERIENCE_LEVEL);
		HudElementRegistry.attachElementBefore(net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements.INFO_BAR, RpgMod.id("xp_sync"), RpgHud::syncXp);
		HudElementRegistry.attachElementAfter(net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements.INFO_BAR, RpgMod.id("bars"), RpgHud::extractBars);
		HudElementRegistry.addLast(RpgMod.id("hud"), RpgHud::extract);
		HudElementRegistry.addLast(RpgMod.id("spells"), SpellHud::extract);
		HudElementRegistry.addLast(RpgMod.id("target"), com.carlostm2.rpgmod.client.hud.TargetHud::extract);
		HudElementRegistry.addLast(RpgMod.id("myriade"), com.carlostm2.rpgmod.client.hud.MyriadeHud::extract);
		HudElementRegistry.addLast(RpgMod.id("quests"), com.carlostm2.rpgmod.client.hud.QuestTracker::extract);
		HudElementRegistry.addLast(RpgMod.id("machine_a_sous"), com.carlostm2.rpgmod.client.hud.SlotMachineHud::extract);
		HudElementRegistry.addLast(RpgMod.id("notifications"), com.carlostm2.rpgmod.client.hud.Toasts::extract);
		com.carlostm2.rpgmod.client.hud.Toasts.init();
		com.carlostm2.rpgmod.client.hud.SlotMachineHud.init();
		com.carlostm2.rpgmod.client.screen.SocialTabs.init();
		com.carlostm2.rpgmod.client.screen.ReadyCheckScreen.register();
		ItemTooltips.init();
		MonsterRenderers.init();
		SpellAnimations.init();
		ClientSelfTest.init();

		com.carlostm2.rpgmod.client.hud.HudConfig.load();
		com.carlostm2.rpgmod.client.screen.InventoryShortcuts.init();
		// Le tutoriel vanilla (« Move with W, A, S and D ») cachait le suivi des quêtes : le mod a son propre guide.
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (mc.options != null && mc.options.tutorialStep != net.minecraft.client.tutorial.TutorialSteps.NONE) {
				mc.options.tutorialStep = net.minecraft.client.tutorial.TutorialSteps.NONE;
				mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
			}
		});
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			com.carlostm2.rpgmod.client.screen.DialogScreen.tick(mc);
			while (statsKey.consumeClick()) {
				if (mc.player == null) continue;
				if (RpgAttachments.get(mc.player).hasClass()) {
					mc.gui.setScreen(new RpgMenuScreen());
				} else {
					mc.gui.setScreen(new ClassSelectScreen());
				}
			}
			// Attaque de base à distance : clic gauche maintenu avec un bâton de mage ou un grimoire.
			if (mc.player != null && mc.gui.screen() == null && mc.options.keyAttack.isDown()
					&& com.carlostm2.rpgmod.spell.BasicAttacks.isRangedWeapon(com.carlostm2.rpgmod.item.RpgItems.kindOf(mc.player.getMainHandItem()))
					&& ++attackTimer >= 3) {
				attackTimer = 0;
				ClientPlayNetworking.send(new com.carlostm2.rpgmod.net.BasicAttackPayload());
			}
			while (historyKey.consumeClick())
				if (mc.gui.screen() == null) mc.gui.setScreen(new com.carlostm2.rpgmod.client.screen.HistoryScreen());
			while (myriadeFormKey.consumeClick())
				if (mc.player != null && com.carlostm2.rpgmod.rpg.Myriade.is(mc.player))
					ClientPlayNetworking.send(new com.carlostm2.rpgmod.net.ActionPayload("myriade_forme", ""));
			while (myriadeUltChoiceKey.consumeClick())
				if (mc.player != null && com.carlostm2.rpgmod.rpg.Myriade.is(mc.player))
					ClientPlayNetworking.send(new com.carlostm2.rpgmod.net.ActionPayload("myriade_ult_suivant", ""));
			while (myriadeKey.consumeClick())
				if (mc.player != null && com.carlostm2.rpgmod.rpg.Myriade.is(mc.player))
					ClientPlayNetworking.send(new com.carlostm2.rpgmod.net.ActionPayload("myriade_ult", ""));
			for (int i = 0; i < SPELL_KEYS.length; i++) {
				while (SPELL_KEYS[i].consumeClick()) {
					if (mc.player != null && RpgAttachments.get(mc.player).hasClass()) {
						ClientPlayNetworking.send(new CastSpellPayload(i));
					}
				}
			}
		});
	}

	/** Lettre de la touche d'un emplacement de sort, pour l'affichage. */
	public static String spellKeyLabel(int slot) {
		KeyMapping k = slot >= 0 && slot < SPELL_KEYS.length ? SPELL_KEYS[slot] : null;
		if (k == null) return "?";
		try {
			String s = k.getTranslatedKeyMessage().getString();
			return s.length() <= 3 ? s.toUpperCase() : s.substring(0, 3);
		} catch (RuntimeException e) {
			return DEFAULT_LABELS[slot];
		}
	}
}
