package com.carlostm2.rpgmod.rpg;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import com.carlostm2.rpgmod.spell.Constructs;
import com.carlostm2.rpgmod.spell.Effects;
import com.carlostm2.rpgmod.spell.Passives;
import com.carlostm2.rpgmod.spell.SpellEngine;
import com.carlostm2.rpgmod.spell.Tasks;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** XP des monstres, régénération du mana, application des stats. */
public final class RpgEvents {
	private static int tick;
	/** Sur l'Overworld : les règles par défaut du mod ont déjà été posées une fois. */
	public static final net.fabricmc.fabric.api.attachment.v1.AttachmentType<Boolean> RULES_SET =
			net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry.create(com.carlostm2.rpgmod.RpgMod.id("regles_posees"), b -> b
					.persistent(com.mojang.serialization.Codec.BOOL));

	private RpgEvents() {
	}

	public static void init() {
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (source.getEntity() instanceof ServerPlayer killer && !(entity instanceof Player)) {
				Passives.onKill(killer, entity);
				// Conditions des Éveils cachés : le Wither tué à l'arc en plein jour (Élu d'Apollon), les Gardiens anciens (Élu de Poséidon).
				if (entity.getType() == net.minecraft.world.entity.EntityTypes.WITHER && source.is(net.minecraft.world.damagesource.DamageTypes.ARROW)
						&& !killer.level().isDarkOutside())
					com.carlostm2.rpgmod.title.Titles.count(killer, "wither_arc_jour", 1);
				if (entity.getType() == net.minecraft.world.entity.EntityTypes.ELDER_GUARDIAN) com.carlostm2.rpgmod.title.Titles.count(killer, "gardiens_anciens", 1);
				// Compteurs des autres quêtes d'Éveils cachés.
				var held = com.carlostm2.rpgmod.item.RpgItems.kindOf(killer.getMainHandItem());
				if (killer.isInvisible()) com.carlostm2.rpgmod.title.Titles.count(killer, "kills_invisible", 1);
				if (held == com.carlostm2.rpgmod.item.WeaponKind.EPEE || held == com.carlostm2.rpgmod.item.WeaponKind.KATANA)
					com.carlostm2.rpgmod.title.Titles.count(killer, "kills_epee", 1);
				if (killer.level().dimension() == net.minecraft.world.level.Level.NETHER) com.carlostm2.rpgmod.title.Titles.count(killer, "ames_nether", 1);
				if (entity instanceof com.carlostm2.rpgmod.mob.Bosses.Boss && killer.getHealth() < killer.getMaxHealth() * 0.25f)
					com.carlostm2.rpgmod.title.Titles.count(killer, "boss_martyr", 1);
				if (held == com.carlostm2.rpgmod.item.WeaponKind.KATANA && entity.getType() == com.carlostm2.rpgmod.mob.Monsters.GARDIEN_DE_L_ESPACE)
					com.carlostm2.rpgmod.title.Titles.count(killer, "espace_katana", 1);
				Ascension.checkHidden(killer);
				com.carlostm2.rpgmod.quest.Quests.onKill(killer, entity);
				// Les titres de chasse comptent les monstres hostiles, pas les animaux.
				if (entity instanceof net.minecraft.world.entity.monster.Enemy) {
					com.carlostm2.rpgmod.title.Titles.count(killer, "kills", 1);
					// Carnet de chasse : une ligne par espèce du mod.
					var tid = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
					if (tid != null && tid.getNamespace().equals(com.carlostm2.rpgmod.RpgMod.MOD_ID)) com.carlostm2.rpgmod.title.Titles.count(killer, "chasse_" + tid.getPath(), 1);
					if (killer.level().isDarkOutside()) com.carlostm2.rpgmod.title.Titles.count(killer, "kills_nuit", 1);
				}
				if (entity instanceof com.carlostm2.rpgmod.mob.Bosses.Boss || entity.entityTags().contains(com.carlostm2.rpgmod.dungeon.Dungeons.ELITE_TAG)) {
					for (ServerPlayer o : killer.level().players()) {
						if (o == killer || o.distanceToSqr(killer) < 32 * 32) {
							com.carlostm2.rpgmod.title.Titles.count(o, "boss", 1);
							if (entity instanceof com.carlostm2.rpgmod.mob.Bosses.HerautDuNeant) com.carlostm2.rpgmod.title.Titles.count(o, "heraut", 1);
						}
					}
				}
				int mobLevel = com.carlostm2.rpgmod.world.MobLevels.get(entity);
				int xp = xpFor(entity);
				// Monstres bien plus forts que soi : l'XP est celle d'un monstre de son niveau + 5, pour ne pas
				// sauter dix niveaux en quelques coups au début.
				int pl = RpgAttachments.get(killer).level();
				if (mobLevel > pl + 5) xp = (int) Math.max(1, Math.round(xp * baseXp(pl + 5) / baseXp(mobLevel)));
				// Peu d'XP sur les monstres bien plus faibles que soi.
				if (mobLevel > 0 && mobLevel < RpgAttachments.get(killer).level() - 10) xp = Math.max(1, xp / 4);
				com.carlostm2.rpgmod.mob.Sizes.Size size = com.carlostm2.rpgmod.mob.Sizes.of(entity);
				if (size != null) xp = Math.max(1, (int) Math.round(xp * size.reward));
				Progression.addXp(killer, xp);
				if (mobLevel > 0 && (size != com.carlostm2.rpgmod.mob.Sizes.Size.MINUSCULE || killer.getRandom().nextFloat() < 0.6f))
					com.carlostm2.rpgmod.item.Loot.onKill(killer, entity, mobLevel);
				// Grand : un tirage de plus ; colosse : trois tirages et un sac de butin.
				if (mobLevel > 0 && size == com.carlostm2.rpgmod.mob.Sizes.Size.GRAND) com.carlostm2.rpgmod.item.Loot.onKill(killer, entity, mobLevel);
				if (mobLevel > 0 && size == com.carlostm2.rpgmod.mob.Sizes.Size.COLOSSE) {
					for (int k = 0; k < 3; k++) com.carlostm2.rpgmod.item.Loot.onKill(killer, entity, mobLevel);
					entity.spawnAtLocation(killer.level(), com.carlostm2.rpgmod.item.LootBags.stack(killer.getRandom().nextFloat() < 0.25f
							? com.carlostm2.rpgmod.item.LootBags.Tier.COFFRET : com.carlostm2.rpgmod.item.LootBags.Tier.SAC));
					com.carlostm2.rpgmod.title.Titles.count(killer, "colosses", 1);
				}
				// Champion : deux tirages de butin en plus.
				if (mobLevel > 0 && com.carlostm2.rpgmod.mob.Champions.is(entity)) {
					com.carlostm2.rpgmod.item.Loot.onKill(killer, entity, mobLevel);
					com.carlostm2.rpgmod.item.Loot.onKill(killer, entity, mobLevel);
					com.carlostm2.rpgmod.title.Titles.count(killer, "champions", 1);
				}
				if (entity instanceof com.carlostm2.rpgmod.mob.RpgMob rm) {
					rm.loot(killer.getRandom(), st -> entity.spawnAtLocation(killer.level(), st));
				}
			}
			if (entity instanceof ServerPlayer dead) com.carlostm2.rpgmod.title.Titles.count(dead, "morts", 1);
			Effects.clear(entity);
		});

		ServerPlayerEvents.JOIN.register(player -> {
			StatEffects.apply(player);
			SpellEngine.autofill(player);
			if (!RpgAttachments.get(player).hasClass()) {
				com.carlostm2.rpgmod.net.Ui.say(player, Component.literal("Bienvenue, Éveillé ! Appuie sur ").withStyle(ChatFormatting.GOLD)
						.append(Component.keybind("key.rpgmod.stats").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD))
						.append(Component.literal(" pour ouvrir ton menu et choisir ta classe.").withStyle(ChatFormatting.GOLD)));
			} else if (!com.carlostm2.rpgmod.quest.Quests.data(player).isActive("main_1") && !com.carlostm2.rpgmod.quest.Quests.data(player).isDone("main_1")) {
				com.carlostm2.rpgmod.quest.Quests.suggestFirst(player);
			}
		});

		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			StatEffects.apply(newPlayer);
			newPlayer.setHealth(newPlayer.getMaxHealth());
		});

		ServerPlayerEvents.LEAVE.register(Passives::forget);

		// On garde son inventaire à la mort : activé une seule fois, à la première ouverture du monde avec le mod.
		// Ensuite, c'est le choix de l'administrateur (/gamerule keepInventory) qui compte.
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			var ow = (net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) server.overworld();
			if (!Boolean.TRUE.equals(ow.getAttached(RULES_SET))) {
				// Seulement pour un monde neuf : une ancienne partie garde son réglage.
				if (server.overworld().getGameTime() < 12000)
					server.overworld().getGameRules().set(net.minecraft.world.level.gamerules.GameRules.KEEP_INVENTORY, true, server);
				ow.setAttached(RULES_SET, true);
			}
		});

		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			Tasks.clear();
			Constructs.clear();
			com.carlostm2.rpgmod.spell.Visual.removeAll();
		});
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents.ENTITY_LOAD.register((entity, level) ->
				com.carlostm2.rpgmod.spell.Visual.onEntityLoad(entity));

		ServerTickEvents.END_SERVER_TICK.register(server -> {
			Effects.tick();
			Tasks.tick();
			Constructs.tick(server);
			com.carlostm2.rpgmod.item.Economy.tick(server);
			com.carlostm2.rpgmod.spell.Stealth.tick(server);
			Passives.tick(server);
			if (++tick % 20 != 0) return;
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				RpgData d = RpgAttachments.get(p);
				if (!d.hasClass()) continue;
				float max = Stats.maxMana(p);
				if (d.mana() < max) {
					RpgAttachments.set(p, d.withMana(Math.min(max, d.mana() + Stats.manaRegen(p))));
				} else if (d.mana() > max) {
					RpgAttachments.set(p, d.withMana(max));
				}
			}
		});
	}

	/** XP selon la robustesse du monstre (2 XP par PV max). */
	/**
	 * XP selon le niveau du monstre (≈ 10 à 25 monstres de son niveau par niveau gagné), multipliée pour les
	 * monstres plus solides que la normale (élites, boss : jusqu'à ×30).
	 */
	public static double baseXp(int l) {
		return 10 + 3 * l + l * l / 10.0;
	}

	public static int xpFor(LivingEntity entity) {
		int l = Math.max(1, com.carlostm2.rpgmod.world.MobLevels.get(entity));
		double base = 10 + 3 * l + l * l / 10.0;
		double expected = 20 * com.carlostm2.rpgmod.world.MobLevels.HP_SCALE * com.carlostm2.rpgmod.world.MobLevels.healthMult(l);
		double tough = Math.max(0.5, Math.min(30, entity.getMaxHealth() / expected));
		return (int) Math.max(1, Math.round(base * tough));
	}
}
