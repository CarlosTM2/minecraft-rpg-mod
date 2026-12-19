package com.carlostm2.rpgmod;

import com.carlostm2.rpgmod.command.RpgCommands;
import com.carlostm2.rpgmod.item.RpgItems;
import com.carlostm2.rpgmod.world.MobLevels;
import com.carlostm2.rpgmod.net.RpgNetwork;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.rpg.RpgEvents;
import com.carlostm2.rpgmod.spell.SpellEngine;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class RpgMod implements ModInitializer {
	public static final String MOD_ID = "rpgmod";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		RpgItems.init();
		com.carlostm2.rpgmod.item.FxItems.init();
		com.carlostm2.rpgmod.item.Equipment.init();
		com.carlostm2.rpgmod.item.LevelGate.init();
		com.carlostm2.rpgmod.world.DropSweep.init();
		com.carlostm2.rpgmod.item.Relics.init();
		com.carlostm2.rpgmod.item.Curios.init();
		com.carlostm2.rpgmod.item.Treasure.init();
		com.carlostm2.rpgmod.item.Storage.init();
		com.carlostm2.rpgmod.prof.Tools.init();
		com.carlostm2.rpgmod.rpg.Myriade.init();
		com.carlostm2.rpgmod.party.ReadyCheck.init();
		com.carlostm2.rpgmod.net.Ui.init();
		com.carlostm2.rpgmod.quest.QuestGivers.init();
		com.carlostm2.rpgmod.rpg.SansClasse.init();
		com.carlostm2.rpgmod.world.UtilityBlocks.init();
		com.carlostm2.rpgmod.world.PlanElementaire.init();
		com.carlostm2.rpgmod.world.RoyaumeOmbres.init();
		com.carlostm2.rpgmod.world.AbyssesProfondes.init();
		com.carlostm2.rpgmod.quest.QuestNpcs.init();
		com.carlostm2.rpgmod.item.BossTrophies.init();
		com.carlostm2.rpgmod.item.Consumables.init();
		com.carlostm2.rpgmod.item.Pets.init();
		com.carlostm2.rpgmod.rpg.Talents.init();
		com.carlostm2.rpgmod.event.WorldBoss.init();
		com.carlostm2.rpgmod.event.Weekly.init();
		com.carlostm2.rpgmod.kingdom.Upgrades.init();
		com.carlostm2.rpgmod.social.Guilds.init();
		com.carlostm2.rpgmod.social.AuctionHouse.init();
		com.carlostm2.rpgmod.world.ChestLabels.init();
		com.carlostm2.rpgmod.world.SpawnSanctuary.init();
		com.carlostm2.rpgmod.social.Duels.init();
		com.carlostm2.rpgmod.mob.Mimics.init();
		com.carlostm2.rpgmod.world.Pantheon.init();
		com.carlostm2.rpgmod.mob.Monsters.init();
		com.carlostm2.rpgmod.world.RpgBlocks.init();
		com.carlostm2.rpgmod.item.Materials.init();
		com.carlostm2.rpgmod.mob.Bestiary.init();
		com.carlostm2.rpgmod.party.Parties.init();
		com.carlostm2.rpgmod.world.BuildQueue.init();
		com.carlostm2.rpgmod.world.Perf.init();
		com.carlostm2.rpgmod.world.Pregen.init();
		com.carlostm2.rpgmod.item.Economy.init();
		com.carlostm2.rpgmod.mount.Mounts.init();
		com.carlostm2.rpgmod.item.LootBags.init();
		com.carlostm2.rpgmod.card.Cards.init();
		com.carlostm2.rpgmod.world.Archipel.init();
		com.carlostm2.rpgmod.rpg.ElementStats.init();
		com.carlostm2.rpgmod.dungeon.Dungeons.init();
		com.carlostm2.rpgmod.raid.Raids.init();
		com.carlostm2.rpgmod.world.RpgDims.init();
		com.carlostm2.rpgmod.world.Ruins.init();
		com.carlostm2.rpgmod.mob.Champions.init();
		com.carlostm2.rpgmod.mob.Tactics.init();
		com.carlostm2.rpgmod.dungeon.Gates.init();
		com.carlostm2.rpgmod.kingdom.Kingdoms.init();
		com.carlostm2.rpgmod.event.WorldEvents.init();
		com.carlostm2.rpgmod.event.MysteryMerchant.init();
		com.carlostm2.rpgmod.event.Daily.init();
		com.carlostm2.rpgmod.tower.Towers.init();
		com.carlostm2.rpgmod.tower.Abysses.init();
		com.carlostm2.rpgmod.world.Sites.init();
		com.carlostm2.rpgmod.quest.Quests.init();
		com.carlostm2.rpgmod.title.Titles.init();
		com.carlostm2.rpgmod.prof.Professions.init();
		RpgAttachments.init();
		com.carlostm2.rpgmod.rpg.Fusion.init();
		com.carlostm2.rpgmod.dungeon.ElementTrial.init();
		com.carlostm2.rpgmod.dungeon.Arena.init();
		com.carlostm2.rpgmod.dungeon.Rifts.init();
		com.carlostm2.rpgmod.event.Discoveries.init();
		com.carlostm2.rpgmod.world.Wilds.init();
		com.carlostm2.rpgmod.kingdom.Growth.init();
		com.carlostm2.rpgmod.world.Market.init();
		com.carlostm2.rpgmod.prof.Forgemagie.init();
		MobLevels.init();
		SpellEngine.init();
		RpgNetwork.init();
		RpgEvents.init();
		RpgCommands.init();
		SelfTest.init();
		LOGGER.info("RPG Mod chargé.");
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
