package com.carlostm2.rpgmod.command;

import com.carlostm2.rpgmod.rpg.Progression;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.rpg.RpgData;
import com.carlostm2.rpgmod.rpg.StatEffects;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** /rpg info pour tous ; /rpg xp et /rpg reset pour les opérateurs (tests). */
public final class RpgCommands {
	private RpgCommands() {
	}

	public static void init() {
		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> dispatcher.register(
				Commands.literal("rpg")
						.then(Commands.literal("info").executes(ctx -> {
							ServerPlayer p = ctx.getSource().getPlayerOrException();
							RpgData d = RpgAttachments.get(p);
							String cls = d.clazz().map(c -> c.displayName).orElse("aucune");
							ctx.getSource().sendSuccess(() -> Component.literal(
									"Classe : " + cls + " | Niveau " + d.level() + " | XP " + d.xp() + "/" + Progression.xpToNext(d.level())
											+ " | Points : " + d.points()), false);
							return 1;
						}))
						.then(Commands.literal("guilde")
								.executes(ctx -> {
									com.carlostm2.rpgmod.social.Guilds.send(ctx.getSource().getPlayerOrException());
									var gp = ctx.getSource().getPlayerOrException();
									var g = com.carlostm2.rpgmod.social.Guilds.of(gp);
									gp.sendSystemMessage(Component.literal(g == null ? "Pas de guilde. /rpg guilde creer <nom> (5 000 pièces)"
											: "Guilde « " + g.name() + " » : " + String.join(", ", g.names()) + " — banque " + com.carlostm2.rpgmod.item.Economy.format(g.bank())));
									return 1;
								})
								.then(Commands.literal("creer").then(Commands.argument("nom", com.mojang.brigadier.arguments.StringArgumentType.greedyString()).executes(ctx ->
										guildResult(ctx.getSource().getPlayerOrException(), com.carlostm2.rpgmod.social.Guilds.create(ctx.getSource().getPlayerOrException(),
												com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "nom"))))))
								.then(Commands.literal("inviter").then(Commands.argument("joueur", net.minecraft.commands.arguments.EntityArgument.player()).executes(ctx ->
										guildResult(ctx.getSource().getPlayerOrException(), com.carlostm2.rpgmod.social.Guilds.invite(ctx.getSource().getPlayerOrException(),
												net.minecraft.commands.arguments.EntityArgument.getPlayer(ctx, "joueur"))))))
								.then(Commands.literal("rejoindre").then(Commands.argument("nom", com.mojang.brigadier.arguments.StringArgumentType.greedyString()).executes(ctx ->
										guildResult(ctx.getSource().getPlayerOrException(), com.carlostm2.rpgmod.social.Guilds.join(ctx.getSource().getPlayerOrException(),
												com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "nom"))))))
								.then(Commands.literal("coffre").executes(ctx -> {
									var sp = ctx.getSource().getPlayerOrException();
									if (!com.carlostm2.rpgmod.item.Storage.nearBanker(sp)) return guildResult(sp, "Le coffre de guilde s'ouvre près d'un banquier.");
									return guildResult(sp, com.carlostm2.rpgmod.item.Storage.openGuildChest(sp));
								}))
								.then(Commands.literal("quitter").executes(ctx ->
										guildResult(ctx.getSource().getPlayerOrException(), com.carlostm2.rpgmod.social.Guilds.leave(ctx.getSource().getPlayerOrException()))))
								.then(Commands.literal("exclure").then(Commands.argument("nom", com.mojang.brigadier.arguments.StringArgumentType.word()).executes(ctx ->
										guildResult(ctx.getSource().getPlayerOrException(), com.carlostm2.rpgmod.social.Guilds.kick(ctx.getSource().getPlayerOrException(),
												com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "nom"))))))
								.then(Commands.literal("deposer").then(Commands.argument("montant", IntegerArgumentType.integer(1)).executes(ctx ->
										guildResult(ctx.getSource().getPlayerOrException(), com.carlostm2.rpgmod.social.Guilds.deposit(ctx.getSource().getPlayerOrException(),
												IntegerArgumentType.getInteger(ctx, "montant"))))))
								.then(Commands.literal("retirer").then(Commands.argument("montant", IntegerArgumentType.integer(1)).executes(ctx ->
										guildResult(ctx.getSource().getPlayerOrException(), com.carlostm2.rpgmod.social.Guilds.withdraw(ctx.getSource().getPlayerOrException(),
												IntegerArgumentType.getInteger(ctx, "montant")))))))
						.then(Commands.literal("g").then(Commands.argument("message", com.mojang.brigadier.arguments.StringArgumentType.greedyString()).executes(ctx -> {
							com.carlostm2.rpgmod.social.Guilds.chat(ctx.getSource().getPlayerOrException(), com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "message"));
							return 1;
						})))
						.then(Commands.literal("sac").then(Commands.literal("option").then(Commands.argument("module", com.mojang.brigadier.arguments.StringArgumentType.word()).executes(ctx -> {
							var sp = ctx.getSource().getPlayerOrException();
							var bag = sp.getMainHandItem();
							var m = com.carlostm2.rpgmod.item.Storage.Module.byId(com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "module"));
							if (!(bag.getItem() instanceof com.carlostm2.rpgmod.item.Storage.Backpack) || m == null) return guildResult(sp, "Tiens le sac en main.");
							String err = com.carlostm2.rpgmod.item.Storage.toggle(bag, m);
							if (err == null) com.carlostm2.rpgmod.item.Storage.showOptions(sp, bag);
							return guildResult(sp, err);
						}))))
						.then(Commands.literal("sanctuaire")
								.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
								.executes(ctx -> {
									var pos = ctx.getSource().getPlayerOrException().blockPosition();
									int y = com.carlostm2.rpgmod.world.SpawnSanctuary.build(ctx.getSource().getLevel(), pos.getX(), pos.getZ());
									ctx.getSource().sendSuccess(() -> Component.literal("Sanctuaire de l'Éveil bâti ici (sol " + y + ")."), true);
									return 1;
								}))
						.then(Commands.literal("banque")
								.executes(ctx -> {
									var sp = ctx.getSource().getPlayerOrException();
									if (!com.carlostm2.rpgmod.item.Storage.nearBanker(sp))
										return guildResult(sp, "Il faut être près d'un banquier (bâtiment du point d'apparition). Solde : "
												+ com.carlostm2.rpgmod.item.Economy.format(com.carlostm2.rpgmod.item.Storage.coins(sp)));
									com.carlostm2.rpgmod.item.Storage.openBank(sp);
									return 1;
								})
								.then(Commands.literal("deposer").then(Commands.argument("montant", IntegerArgumentType.integer(1)).executes(ctx -> {
									var sp = ctx.getSource().getPlayerOrException();
									if (!com.carlostm2.rpgmod.item.Storage.nearBanker(sp)) return guildResult(sp, "Il faut être près d'un banquier.");
									return guildResult(sp, com.carlostm2.rpgmod.item.Storage.deposit(sp, IntegerArgumentType.getInteger(ctx, "montant")));
								})))
								.then(Commands.literal("retirer").then(Commands.argument("montant", IntegerArgumentType.integer(1)).executes(ctx -> {
									var sp = ctx.getSource().getPlayerOrException();
									if (!com.carlostm2.rpgmod.item.Storage.nearBanker(sp)) return guildResult(sp, "Il faut être près d'un banquier.");
									return guildResult(sp, com.carlostm2.rpgmod.item.Storage.withdraw(sp, IntegerArgumentType.getInteger(ctx, "montant")));
								}))))
						.then(Commands.literal("duel")
								.executes(ctx -> {
									com.carlostm2.rpgmod.social.Duels.board(ctx.getSource().getPlayerOrException());
									return 1;
								})
								.then(Commands.literal("defier").then(Commands.argument("joueur", net.minecraft.commands.arguments.EntityArgument.player()).executes(ctx ->
										guildResult(ctx.getSource().getPlayerOrException(), com.carlostm2.rpgmod.social.Duels.challenge(ctx.getSource().getPlayerOrException(),
												net.minecraft.commands.arguments.EntityArgument.getPlayer(ctx, "joueur"))))))
								.then(Commands.literal("accepter").executes(ctx ->
										guildResult(ctx.getSource().getPlayerOrException(), com.carlostm2.rpgmod.social.Duels.accept(ctx.getSource().getPlayerOrException()))))
								.then(Commands.literal("refuser").executes(ctx ->
										guildResult(ctx.getSource().getPlayerOrException(), com.carlostm2.rpgmod.social.Duels.refuse(ctx.getSource().getPlayerOrException()))))
								.then(Commands.literal("abandonner").executes(ctx ->
										guildResult(ctx.getSource().getPlayerOrException(), com.carlostm2.rpgmod.social.Duels.forfeit(ctx.getSource().getPlayerOrException()))))
								.then(Commands.literal("classement").executes(ctx -> {
									com.carlostm2.rpgmod.social.Duels.board(ctx.getSource().getPlayerOrException());
									return 1;
								}))
								.then(Commands.literal("construire")
										.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
										.executes(ctx -> {
											var sp = ctx.getSource().getPlayerOrException();
											var pos = sp.blockPosition();
											for (Runnable r : com.carlostm2.rpgmod.world.DuelArena.steps(ctx.getSource().getLevel(), pos.getX(), pos.getY(), pos.getZ())) r.run();
											ctx.getSource().sendSuccess(() -> Component.literal("Cercle des Duellistes construit ici (" + pos.toShortString() + ")."), true);
											return 1;
										}))
								.then(Commands.literal("construire").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(ctx -> {
									var sp = ctx.getSource().getPlayerOrException();
									var l = ctx.getSource().getLevel();
									var at = sp.blockPosition();
									for (Runnable r : com.carlostm2.rpgmod.world.DuelArena.steps(l, at.getX(), at.getY(), at.getZ())) r.run();
									ctx.getSource().sendSuccess(() -> Component.literal("Cercle des Duellistes construit ici."), true);
									return 1;
								})))
						.then(Commands.literal("ville").executes(ctx -> {
							com.carlostm2.rpgmod.kingdom.CityProgress.show(ctx.getSource().getPlayerOrException());
							return 1;
						}).then(Commands.literal("livrer").executes(ctx -> {
							var sp = ctx.getSource().getPlayerOrException();
							String err = com.carlostm2.rpgmod.kingdom.CityProgress.deliver(sp);
							if (err != null) sp.sendSystemMessage(Component.literal(err).withStyle(net.minecraft.ChatFormatting.RED));
							com.carlostm2.rpgmod.kingdom.CityProgress.show(sp);
							return 1;
						})))
						.then(Commands.literal("eveil").executes(ctx -> {
							com.carlostm2.rpgmod.quest.Quests.startFirst(ctx.getSource().getPlayerOrException());
							return 1;
						}))
						.then(Commands.literal("hdv")
								.then(Commands.literal("vendre").then(Commands.argument("prix", IntegerArgumentType.integer(1)).executes(ctx ->
										guildResult(ctx.getSource().getPlayerOrException(), com.carlostm2.rpgmod.social.AuctionHouse.sell(ctx.getSource().getPlayerOrException(),
												IntegerArgumentType.getInteger(ctx, "prix")))))))
						.then(Commands.literal("groupe")
								.executes(ctx -> {
									com.carlostm2.rpgmod.party.Parties.list(ctx.getSource().getPlayerOrException());
									return 1;
								})
								.then(Commands.literal("inviter").then(Commands.argument("joueur", net.minecraft.commands.arguments.EntityArgument.player()).executes(ctx -> {
									com.carlostm2.rpgmod.party.Parties.invite(ctx.getSource().getPlayerOrException(),
											net.minecraft.commands.arguments.EntityArgument.getPlayer(ctx, "joueur"));
									return 1;
								})))
								.then(Commands.literal("exclure").then(Commands.argument("joueur", net.minecraft.commands.arguments.EntityArgument.player()).executes(ctx -> {
									com.carlostm2.rpgmod.party.Parties.kick(ctx.getSource().getPlayerOrException(),
											net.minecraft.commands.arguments.EntityArgument.getPlayer(ctx, "joueur"));
									return 1;
								})))
								.then(Commands.literal("accepter").executes(ctx -> {
									com.carlostm2.rpgmod.party.Parties.accept(ctx.getSource().getPlayerOrException());
									return 1;
								}))
								.then(Commands.literal("quitter").executes(ctx -> {
									com.carlostm2.rpgmod.party.Parties.leave(ctx.getSource().getPlayerOrException());
									return 1;
								}))
								.then(Commands.literal("pret").executes(ctx -> {
									com.carlostm2.rpgmod.party.ReadyCheck.answer(ctx.getSource().getPlayerOrException(), true);
									return 1;
								}))
								.then(Commands.literal("passe").executes(ctx -> {
									com.carlostm2.rpgmod.party.ReadyCheck.answer(ctx.getSource().getPlayerOrException(), false);
									return 1;
								}))
								.then(Commands.literal("lancer").executes(ctx -> {
									com.carlostm2.rpgmod.party.ReadyCheck.launchNow(ctx.getSource().getPlayerOrException());
									return 1;
								}))
								.then(Commands.literal("annuler").executes(ctx -> {
									com.carlostm2.rpgmod.party.ReadyCheck.cancel(ctx.getSource().getPlayerOrException());
									return 1;
								}))
								.then(Commands.literal("refuser").executes(ctx -> {
									com.carlostm2.rpgmod.party.Parties.decline(ctx.getSource().getPlayerOrException());
									return 1;
								}))
								.then(Commands.literal("eveil").executes(ctx -> {
							com.carlostm2.rpgmod.quest.Quests.startFirst(ctx.getSource().getPlayerOrException());
							return 1;
						}))
						.then(Commands.literal("quitter").executes(ctx -> {
									com.carlostm2.rpgmod.party.Parties.leave(ctx.getSource().getPlayerOrException());
									return 1;
								})))
						.then(Commands.literal("fusion")
								.then(Commands.argument("id", com.mojang.brigadier.arguments.StringArgumentType.word()).executes(ctx -> {
									com.carlostm2.rpgmod.rpg.Fusion.fuse(ctx.getSource().getPlayerOrException(),
											com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "id"));
									return 1;
								})))
						.then(Commands.literal("boss_cache")
								.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
								.then(Commands.literal("temps").executes(ctx -> {
									ServerPlayer p = ctx.getSource().getPlayerOrException();
									com.carlostm2.rpgmod.rpg.Fusion.spawn((net.minecraft.server.level.ServerLevel) p.level(), p,
											com.carlostm2.rpgmod.mob.Monsters.GARDIEN_DU_TEMPS, Math.max(110, RpgAttachments.get(p).level()), "Le Gardien du Temps apparaît !");
									return 1;
								}))
								.then(Commands.literal("espace").executes(ctx -> {
									ServerPlayer p = ctx.getSource().getPlayerOrException();
									com.carlostm2.rpgmod.rpg.Fusion.spawn((net.minecraft.server.level.ServerLevel) p.level(), p,
											com.carlostm2.rpgmod.mob.Monsters.GARDIEN_DE_L_ESPACE, Math.max(160, RpgAttachments.get(p).level()), "Le Gardien de l'Espace apparaît !");
									return 1;
								})))
						.then(Commands.literal("ascension").executes(ctx -> {
							com.carlostm2.rpgmod.rpg.Ascension.status(ctx.getSource().getPlayerOrException());
							return 1;
						}))
						.then(Commands.literal("myriade").executes(ctx -> {
									com.carlostm2.rpgmod.rpg.Myriade.menu(ctx.getSource().getPlayerOrException());
									return 1;
								}).then(Commands.literal("rune")
								.then(Commands.argument("forme", IntegerArgumentType.integer(0, 3))
										.then(Commands.argument("element", com.mojang.brigadier.arguments.StringArgumentType.word()).executes(ctx -> {
											com.carlostm2.rpgmod.rpg.Myriade.engrave(ctx.getSource().getPlayerOrException(),
													IntegerArgumentType.getInteger(ctx, "forme"), com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "element"));
											return 1;
										}))))
								.then(Commands.literal("formes").executes(ctx -> {
									com.carlostm2.rpgmod.rpg.Myriade.offerForms(ctx.getSource().getPlayerOrException());
									return 1;
								}))
								.then(Commands.literal("runes").executes(ctx -> {
									com.carlostm2.rpgmod.rpg.Myriade.offerRunes(ctx.getSource().getPlayerOrException());
									return 1;
								}))
								.then(Commands.literal("ultime")
										.then(Commands.argument("id", com.mojang.brigadier.arguments.StringArgumentType.word()).executes(ctx -> {
											com.carlostm2.rpgmod.rpg.Myriade.chooseUltimate(ctx.getSource().getPlayerOrException(),
													com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "id"));
											return 1;
										})))
								.then(Commands.literal("forme")
								.then(Commands.argument("arme", com.mojang.brigadier.arguments.StringArgumentType.word()).executes(ctx -> {
									com.carlostm2.rpgmod.rpg.Myriade.chooseForm(ctx.getSource().getPlayerOrException(),
											com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "arme"));
									return 1;
								}))))
						.then(Commands.literal("classe2")
								.then(Commands.argument("classe", com.mojang.brigadier.arguments.StringArgumentType.word()).executes(ctx -> {
									com.carlostm2.rpgmod.rpg.Ascension.chooseSecond(ctx.getSource().getPlayerOrException(),
											com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "classe"));
									return 1;
								})))
						.then(Commands.literal("sort")
								.then(Commands.argument("emplacement", IntegerArgumentType.integer(1, 4))
										.then(Commands.argument("id", com.mojang.brigadier.arguments.StringArgumentType.word()).executes(ctx -> {
											ServerPlayer p = ctx.getSource().getPlayerOrException();
											int slot = IntegerArgumentType.getInteger(ctx, "emplacement") - 1;
											String id = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "id");
											com.carlostm2.rpgmod.spell.SpellEngine.setSlot(p, slot, id);
											p.sendSystemMessage(Component.literal("Sort placé en touche " + (slot + 1) + ".").withStyle(net.minecraft.ChatFormatting.GREEN));
											return 1;
										}))))
						.then(Commands.literal("quitter").executes(ctx -> {
							ServerPlayer p = ctx.getSource().getPlayerOrException();
							if (!com.carlostm2.rpgmod.tower.Towers.leave(p)) com.carlostm2.rpgmod.dungeon.Dungeons.leave(p);
							return 1;
						}))
						.then(Commands.literal("tour")
								.then(Commands.literal("classement").executes(ctx -> {
									com.carlostm2.rpgmod.tower.Towers.ranking(ctx.getSource().getPlayerOrException());
									return 1;
								}))
								.then(Commands.argument("etage", IntegerArgumentType.integer(1, 100)).executes(ctx -> {
									ServerPlayer p = ctx.getSource().getPlayerOrException();
									if (!p.getInventory().contains(new net.minecraft.world.item.ItemStack(com.carlostm2.rpgmod.tower.Towers.SCEAU_DE_LA_TOUR)) && !p.isCreative()) {
										p.sendOverlayMessage(net.minecraft.network.chat.Component.literal("Il te faut le Sceau de la Tour."));
										return 0;
									}
									com.carlostm2.rpgmod.tower.Towers.start(p, IntegerArgumentType.getInteger(ctx, "etage"));
									return 1;
								})))
						.then(Commands.literal("abysses")
								.then(Commands.literal("sortir").executes(ctx -> {
									com.carlostm2.rpgmod.tower.Abysses.leave(ctx.getSource().getPlayerOrException());
									return 1;
								}))
								.executes(ctx -> {
									com.carlostm2.rpgmod.tower.Abysses.enter(ctx.getSource().getPlayerOrException());
									return 1;
								}))
						.then(Commands.literal("mystere").then(Commands.argument("offre", IntegerArgumentType.integer(1, 9)).executes(ctx -> {
							com.carlostm2.rpgmod.event.MysteryMerchant.buy(ctx.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(ctx, "offre"));
							return 1;
						})))
						.then(Commands.literal("quotidien").executes(ctx -> {
							ServerPlayer p = ctx.getSource().getPlayerOrException();
							com.carlostm2.rpgmod.event.Daily.ensure(p);
							com.carlostm2.rpgmod.event.Daily.window(p, com.carlostm2.rpgmod.event.Daily.data(p));
							return 1;
						}))
						.then(Commands.literal("bourse").executes(ctx -> {
							ServerPlayer p = ctx.getSource().getPlayerOrException();
							ctx.getSource().sendSuccess(() -> Component.literal("Bourse : " + com.carlostm2.rpgmod.item.Economy.format(
									com.carlostm2.rpgmod.item.Economy.purse(p))), false);
							return 1;
						}))
						.then(Commands.literal("vendre").executes(ctx -> {
							ServerPlayer p = ctx.getSource().getPlayerOrException();
							net.minecraft.world.item.ItemStack held = p.getMainHandItem();
							int price = com.carlostm2.rpgmod.item.Economy.value(held);
							if (price <= 0) {
								ctx.getSource().sendFailure(Component.literal("Tiens en main un objet RPG (arme, armure, bijou) pour le vendre."));
								return 0;
							}
							Component name = held.getHoverName();
							p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
							com.carlostm2.rpgmod.item.Economy.give(p, price);
							ctx.getSource().sendSuccess(() -> Component.literal("Vendu ").append(name)
									.append(Component.literal(" pour " + com.carlostm2.rpgmod.item.Economy.format(price))), false);
							return 1;
						}))
						.then(Commands.literal("perf")
								.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
								.executes(ctx -> {
									ctx.getSource().sendSuccess(() -> Component.literal(com.carlostm2.rpgmod.world.Perf.report()), false);
									return 1;
								}))
						.then(Commands.literal("effets")
								.then(Commands.literal("reduits").executes(ctx -> {
									var sp = ctx.getSource().getPlayerOrException();
									sp.addTag(com.carlostm2.rpgmod.spell.Caster.REDUCED_TAG);
									ctx.getSource().sendSuccess(() -> Component.literal("Effets des sorts des autres joueurs réduits (tes propres sorts restent complets)."), false);
									return 1;
								}))
								.then(Commands.literal("complets").executes(ctx -> {
									var sp = ctx.getSource().getPlayerOrException();
									sp.removeTag(com.carlostm2.rpgmod.spell.Caster.REDUCED_TAG);
									ctx.getSource().sendSuccess(() -> Component.literal("Effets des sorts des autres joueurs complets."), false);
									return 1;
								})))
						.then(Commands.literal("paysage")
								.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
								.executes(ctx -> {
									var src = ctx.getSource();
									var pos = src.getPosition();
									var v = com.carlostm2.rpgmod.world.Landscape.build(src.getLevel(), (int) pos.x + 10, (int) pos.z);
									src.sendSuccess(() -> Component.literal("Paysage sculpté vers l'est (240 × 110 blocs) : canyon, rivière, cascade, grotte, pont et village."), true);
									return 1;
								}))
						.then(Commands.literal("epreuve")
								.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
								.executes(ctx -> {
									// Lance l'Épreuve des Éléments à l'autel le plus proche (rayon 40), sans condition de niveau ni d'attente.
									var p = ctx.getSource().getPlayerOrException();
									var l = ctx.getSource().getLevel();
									net.minecraft.core.BlockPos found = null;
									for (net.minecraft.core.BlockPos q : net.minecraft.core.BlockPos.betweenClosed(p.blockPosition().offset(-40, -10, -40), p.blockPosition().offset(40, 10, 40)))
										if (l.getBlockState(q).is(net.minecraft.world.level.block.Blocks.LODESTONE)
												&& l.getBlockState(q.above()).is(net.minecraft.world.level.block.Blocks.AMETHYST_CLUSTER)) {
											found = q.immutable();
											break;
										}
									if (found == null) {
										ctx.getSource().sendFailure(Component.literal("Aucun autel du Temple des Éléments à 40 blocs."));
										return 0;
									}
									com.carlostm2.rpgmod.dungeon.ElementTrial.start(l, found, java.util.List.of(p),
											Math.max(com.carlostm2.rpgmod.dungeon.ElementTrial.MIN_LEVEL, RpgAttachments.get(p).level()));
									return 1;
								}))
						.then(Commands.literal("citadelle")
								.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
								.executes(ctx -> {
									// Citadelle du Crépuscule centrée 90 blocs au sud du joueur, porte tournée vers lui.
									var src = ctx.getSource();
									var p = src.getPosition();
									var steps = com.carlostm2.rpgmod.world.Citadel.steps(src.getLevel(), (int) p.x, (int) p.y - 1, (int) p.z + 90, -Math.PI / 2);
									com.carlostm2.rpgmod.spell.Tasks.repeat(2, steps.size(), i -> {
										steps.get(i).run();
										return true;
									});
									src.sendSuccess(() -> Component.literal("Citadelle du Crépuscule en construction (90 blocs au sud)."), true);
									return 1;
								}))
						.then(Commands.literal("isole")
								.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
								.then(Commands.argument("type", com.mojang.brigadier.arguments.StringArgumentType.word())
										.suggests((c, b) -> {
											for (var k : com.carlostm2.rpgmod.world.Wilds.Kind.values()) b.suggest(k.name().toLowerCase());
											return b.buildFuture();
										})
										.executes(ctx -> {
											var src = ctx.getSource();
											var k = com.carlostm2.rpgmod.world.Wilds.Kind.valueOf(com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "type").toUpperCase());
											var p = src.getPosition();
											com.carlostm2.rpgmod.world.Wilds.build(src.getLevel(), (int) p.x, (int) p.y, (int) p.z + 14, k, src.getLevel().getRandom());
											src.sendSuccess(() -> Component.literal(k + " construit(e) 14 blocs au sud."), true);
											return 1;
										})))
						.then(Commands.literal("merveille")
								.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
								.then(Commands.argument("royaume", com.mojang.brigadier.arguments.StringArgumentType.word())
										.executes(ctx -> {
											var src = ctx.getSource();
											var k = com.carlostm2.rpgmod.kingdom.Kingdom.byId(com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "royaume"));
											if (k == null) return 0;
											var p = src.getPosition();
											// la merveille est bâtie à l'est d'une « capitale » fictive placée ici
											var at = com.carlostm2.rpgmod.kingdom.Landmarks.build(src.getLevel(), k, net.minecraft.core.BlockPos.containing(p).offset(-com.carlostm2.rpgmod.kingdom.Capital.HALF - 26, 0, 20));
											src.sendSuccess(() -> Component.literal("Merveille bâtie en " + at), true);
											return 1;
										})))
						.then(Commands.literal("carnet")
								.executes(ctx -> {
									// Carnet de découvertes : lieux trouvés, et direction des autres.
									var sp = ctx.getSource().getPlayerOrException();
									var l = ctx.getSource().getLevel();
									sp.sendSystemMessage(Component.literal("— Carnet de découvertes (" + com.carlostm2.rpgmod.event.Discoveries.count(sp) + "/"
											+ com.carlostm2.rpgmod.event.Discoveries.NAMES.size() + ") —").withStyle(net.minecraft.ChatFormatting.GOLD));
									for (var e : com.carlostm2.rpgmod.event.Discoveries.NAMES.entrySet()) {
										boolean k = com.carlostm2.rpgmod.event.Discoveries.known(sp, e.getKey());
										var pos = com.carlostm2.rpgmod.event.Discoveries.place(l, e.getKey());
										String where = "";
										if (!k && pos != null) {
											double dx = pos.getX() - sp.getX(), dz = pos.getZ() - sp.getZ();
											String[] n = {"est", "sud-est", "sud", "sud-ouest", "ouest", "nord-ouest", "nord", "nord-est"};
											where = " — " + (int) Math.sqrt(dx * dx + dz * dz) + " blocs au " + n[Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(dz, dx)) / 45.0), 8)];
										}
										sp.sendSystemMessage(Component.literal((k ? "✔ " + e.getValue() : "✘ ???" + where))
												.withStyle(k ? net.minecraft.ChatFormatting.GREEN : net.minecraft.ChatFormatting.GRAY));
									}
									return 1;
								}))
						.then(Commands.literal("faille")
								.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
								.executes(ctx -> {
									var sp = ctx.getSource().getPlayerOrException();
									var r = com.carlostm2.rpgmod.dungeon.Rifts.openNear(sp);
									if (r == null) {
										ctx.getSource().sendFailure(Component.literal("Aucun emplacement libre (trop près d'une ville)."));
										return 0;
									}
									ctx.getSource().sendSuccess(() -> Component.literal("Faille ouverte en " + r.centre.toShortString() + "."), true);
									return 1;
								}))
						.then(Commands.literal("arene")
								.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
								.executes(ctx -> {
									var src = ctx.getSource();
									var p = src.getPosition();
									var steps = com.carlostm2.rpgmod.dungeon.Arena.steps(src.getLevel(), (int) p.x, (int) p.y, (int) p.z + 55);
									com.carlostm2.rpgmod.spell.Tasks.repeat(2, steps.size(), i -> {
										steps.get(i).run();
										return true;
									});
									src.sendSuccess(() -> Component.literal("Arène des Champions en construction (55 blocs au sud)."), true);
									return 1;
								}))
						.then(Commands.literal("titan")
								.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
								.executes(ctx -> {
									var m = com.carlostm2.rpgmod.event.WorldBoss.spawn(ctx.getSource().getLevel());
									ctx.getSource().sendSuccess(() -> Component.literal(m == null ? "Le Titan n'a pas pu apparaître."
											: "Titan des Éléments éveillé en " + m.blockPosition().toShortString() + "."), true);
									return 1;
								}))
						.then(Commands.literal("hebdo")
								.executes(ctx -> {
									com.carlostm2.rpgmod.event.Weekly.show(ctx.getSource().getPlayerOrException());
									return 1;
								}))
						.then(Commands.literal("halle")
								.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
								.executes(ctx -> {
									var src = ctx.getSource();
									var p = src.getPosition();
									var steps = com.carlostm2.rpgmod.world.Market.steps(src.getLevel(), (int) p.x, (int) p.y, (int) p.z + 15);
									com.carlostm2.rpgmod.spell.Tasks.repeat(2, steps.size(), i -> {
										steps.get(i).run();
										return true;
									});
									src.sendSuccess(() -> Component.literal("Halle du Carrefour en construction (15 blocs au sud)."), true);
									return 1;
								}))
						.then(Commands.literal("observatoire")
								.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
								.executes(ctx -> {
									var src = ctx.getSource();
									var p = src.getPosition();
									var steps = com.carlostm2.rpgmod.world.Observatory.steps(src.getLevel(), (int) p.x, (int) p.y, (int) p.z + 20);
									com.carlostm2.rpgmod.spell.Tasks.repeat(2, steps.size(), i -> {
										steps.get(i).run();
										return true;
									});
									src.sendSuccess(() -> Component.literal("Tour de l'Astrologue en construction (20 blocs au sud)."), true);
									return 1;
								}))
						.then(Commands.literal("pantheon")
								.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
								.executes(ctx -> {
									// Panthéon des Classes centré 30 blocs au sud du joueur.
									var src = ctx.getSource();
									var p = src.getPosition();
									var steps = com.carlostm2.rpgmod.world.Pantheon.steps(src.getLevel(), (int) p.x, (int) p.y, (int) p.z + 30);
									com.carlostm2.rpgmod.spell.Tasks.repeat(2, steps.size(), i -> {
										steps.get(i).run();
										return true;
									});
									src.sendSuccess(() -> Component.literal("Panthéon des Classes en construction (30 blocs au sud)."), true);
									return 1;
								}))
						.then(Commands.literal("temple")
								.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
								.executes(ctx -> {
									// Temple des Éléments centré 50 blocs devant le joueur (au sud), construit en quelques ticks.
									var src = ctx.getSource();
									var p = src.getPosition();
									var steps = com.carlostm2.rpgmod.world.Temple.steps(src.getLevel(), (int) p.x, (int) p.y, (int) p.z + 50);
									com.carlostm2.rpgmod.spell.Tasks.repeat(2, steps.size(), i -> {
										steps.get(i).run();
										return true;
									});
									src.sendSuccess(() -> Component.literal("Temple des Éléments en construction (76 × 76 blocs, 50 blocs au sud)."), true);
									return 1;
								}))
						.then(Commands.literal("grotte")
								.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
								.executes(ctx -> {
									// Grotte à la Wynncraft devant le joueur (l'entrée lui fait face, la galerie part vers le nord).
									var src = ctx.getSource();
									var p = src.getPosition();
									var lvl = src.getLevel();
									var base = net.minecraft.core.BlockPos.containing(p.x, p.y, p.z - 12);
									com.carlostm2.rpgmod.world.Sites.build(lvl, base, com.carlostm2.rpgmod.world.Sites.Kind.GROTTE, lvl.getRandom());
									src.sendSuccess(() -> Component.literal("Grotte construite : « " + com.carlostm2.rpgmod.world.Caves.name(base) + " »."), true);
									return 1;
								}))
						.then(Commands.literal("region")
								.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
								.executes(ctx -> {
									// Région de 500 × 500 centrée sur le joueur : construite en plusieurs centaines de ticks.
									var src = ctx.getSource();
									var p = src.getPosition();
									com.carlostm2.rpgmod.world.Region.start(src.getLevel(), (int) Math.floor(p.x), (int) Math.floor(p.z));
									src.sendSuccess(() -> Component.literal("Construction d'une région de 500 × 500 lancée ("
											+ com.carlostm2.rpgmod.world.Region.total + " étapes, une par tick). Attention : tout le terrain autour de toi va changer."), true);
									return 1;
								}))
						.then(Commands.literal("formes")
								.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
								.executes(ctx -> {
									// Galerie des monstres à forme custom : en rangées devant le joueur, immobiles, pour les admirer.
									var src = ctx.getSource();
									var l = src.getLevel();
									var pos = src.getPosition();
									int n = 0;
									for (var e : com.carlostm2.rpgmod.mob.Bestiary.all().entrySet()) {
										String id = e.getKey().id();
										if (RpgCommands.class.getResource("/assets/rpgmod/formes/" + id + ".json") == null) continue;
										var m = e.getValue().create(l, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
										if (m == null) continue;
										double x = pos.x + (n % 6 - 2.5) * 4.5, z = pos.z + 6 + (n / 6) * 5;
										int y = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
										m.setPos(x, y, z);
										m.setNoAi(true);
										m.setPersistenceRequired();
										m.setYRot(180);
										m.setYHeadRot(180);
										m.setCustomName(Component.translatable("entity.rpgmod." + id));
										l.addFreshEntity(m);
										n++;
									}
									int total = n;
									src.sendSuccess(() -> Component.literal(total + " monstres à forme custom placés devant toi (sans IA)."), true);
									return 1;
								}))
						.then(Commands.literal("vitrine")
								.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
								.executes(ctx -> {
									var src = ctx.getSource();
									var pos = src.getPosition();
									var list = com.carlostm2.rpgmod.world.Showcase.buildAll(src.getLevel(), (int) pos.x, (int) pos.z);
									src.sendSuccess(() -> Component.literal("Vitrine construite vers l'est : " + list.size() + " constructions (puits, tour, temple, arbre-monde)."), true);
									return 1;
								}))
						.then(Commands.literal("pregen")
								.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
								.then(Commands.literal("stop").executes(ctx -> {
									com.carlostm2.rpgmod.world.Pregen.stop(ctx.getSource());
									return 1;
								}))
								.then(Commands.argument("rayon", IntegerArgumentType.integer(1, 200)).executes(ctx -> {
									var src = ctx.getSource();
									var pos = src.getPosition();
									com.carlostm2.rpgmod.world.Pregen.start(src, src.getLevel(), (int) pos.x, (int) pos.z, IntegerArgumentType.getInteger(ctx, "rayon"));
									return 1;
								})))
						.then(Commands.literal("budget")
								.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
								.then(Commands.argument("ms", IntegerArgumentType.integer(1, 20)).executes(ctx -> {
									com.carlostm2.rpgmod.world.BuildQueue.budgetMs = IntegerArgumentType.getInteger(ctx, "ms");
									ctx.getSource().sendSuccess(() -> Component.literal("Budget de construction : " + com.carlostm2.rpgmod.world.BuildQueue.budgetMs + " ms par tick."), true);
									return 1;
								})))
						.then(Commands.literal("xp")
								.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
								.then(Commands.argument("montant", IntegerArgumentType.integer(1)).executes(ctx -> {
									ServerPlayer p = ctx.getSource().getPlayerOrException();
									Progression.addXp(p, IntegerArgumentType.getInteger(ctx, "montant"));
									return 1;
								})))
						.then(Commands.literal("reset")
								.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
								.executes(ctx -> {
									ServerPlayer p = ctx.getSource().getPlayerOrException();
									RpgAttachments.set(p, RpgData.DEFAULT);
									com.carlostm2.rpgmod.rpg.Talents.wipe(p);
									RpgAttachments.setElement(p, null);
									RpgAttachments.setSecondClass(p, null);
									RpgAttachments.setAwakening(p, "");
									com.carlostm2.rpgmod.spell.SpellEngine.reset(p);
									StatEffects.apply(p);
									ctx.getSource().sendSuccess(() -> Component.literal("Données RPG remises à zéro."), false);
									return 1;
								}))
		));
	}

	/** Affiche l'erreur d'une action de guilde ou d'hôtel des ventes. */
	private static int guildResult(ServerPlayer p, String err) {
		if (err != null) p.sendSystemMessage(Component.literal(err).withStyle(net.minecraft.ChatFormatting.RED));
		return err == null ? 1 : 0;
	}
}
