package com.carlostm2.rpgmod.client;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.client.screen.ClassSelectScreen;
import com.carlostm2.rpgmod.client.screen.RpgMenuScreen;
import com.carlostm2.rpgmod.item.RpgItems;
import com.carlostm2.rpgmod.net.ChooseClassPayload;
import com.carlostm2.rpgmod.rpg.Progression;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.rpg.RpgClass;
import com.carlostm2.rpgmod.rpg.RpgData;
import com.carlostm2.rpgmod.rpg.StatEffects;
import com.carlostm2.rpgmod.spell.SpellEngine;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;

/**
 * Test du client (seulement avec -Drpgmod.clienttest=true) : ouvre chaque écran du mod, lance des sorts
 * en vue à la troisième personne et prend des captures d'écran (publiées par la CI).
 */
public final class ClientSelfTest {
	private static int ticks = -1;
	private static boolean stopAsked, done;

	/** Vrai tant que le test tourne : l'arrêt demandé est différé (puis relancé à la fin). */
	public static boolean holdStop() {
		if (!Boolean.getBoolean("rpgmod.clienttest") || done) return false;
		if (!stopAsked) RpgMod.LOGGER.info("CLIENTTEST arrêt différé jusqu'à la fin des captures");
		stopAsked = true;
		return true;
	}

	private ClientSelfTest() {
	}

	public static void init() {
		if (!Boolean.getBoolean("rpgmod.clienttest")) return;
		ClientTickEvents.END_CLIENT_TICK.register(ClientSelfTest::renameGuiShots);
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (mc.player == null || mc.level == null) return;
			ticks++;
			try {
				step(mc, ticks);
			} catch (RuntimeException e) {
				RpgMod.LOGGER.error("CLIENTTEST ERREUR à l'étape {}", ticks, e);
			}
		});
	}

	private static net.minecraft.world.item.ItemStack[] forgeSaved;

	private static void equip(net.minecraft.server.level.ServerPlayer sp, String set) {
		String[] pre = {"casque_", "plastron_", "jambieres_", "bottes_"};
		var slots = new net.minecraft.world.entity.EquipmentSlot[]{net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
				net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET};
		for (int i = 0; i < 4; i++) {
			var it = net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(RpgMod.id(pre[i] + set));
			if (it.isPresent()) sp.setItemSlot(slots[i], new net.minecraft.world.item.ItemStack(it.get()));
		}
		RpgMod.LOGGER.info("CLIENTTEST armure {} portée (classe {})", set, RpgAttachments.get(sp).rpgClass());
	}

	private static boolean grabLogged;
	private static final java.util.ArrayDeque<String> GUI_NAMES = new java.util.ArrayDeque<>();
	private static java.util.Set<String> GUI_KNOWN;

	private static java.util.Set<String> listShots(Minecraft mc) {
		java.util.Set<String> out = new java.util.HashSet<>();
		java.io.File[] fs = new java.io.File(mc.gameDirectory, "screenshots").listFiles();
		if (fs != null) for (java.io.File f : fs) out.add(f.getName());
		return out;
	}

	/** Recopie les captures standard sous leur nom, dans l'ordre où elles apparaissent sur le disque. */
	private static void renameGuiShots(Minecraft mc) {
		if (GUI_NAMES.isEmpty() || GUI_KNOWN == null) return;
		java.io.File dir = new java.io.File(mc.gameDirectory, "screenshots");
		java.io.File[] fs = dir.listFiles((d, n) -> n.startsWith("20") && n.endsWith(".png") && !GUI_KNOWN.contains(n));
		if (fs == null || fs.length == 0) return;
		java.util.Arrays.sort(fs, java.util.Comparator.comparingLong(java.io.File::lastModified).thenComparing(java.io.File::getName));
		for (java.io.File f : fs) {
			GUI_KNOWN.add(f.getName());
			String n = GUI_NAMES.pollFirst();
			if (n == null) break;
			try {
				java.nio.file.Files.copy(f.toPath(), new java.io.File(dir, n + ".png").toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			} catch (java.io.IOException ex) {
				RpgMod.LOGGER.warn("CLIENTTEST copie de capture impossible : {}", ex.toString());
			}
		}
	}

	/** Cherche une cible de rendu dans les champs de o, puis un niveau plus bas (moteur de rendu, fenêtre…). */
	private static Object findTarget(Object o, int depth) throws IllegalAccessException {
		if (o == null) return null;
		for (Class<?> k = o.getClass(); k != null && k != Object.class; k = k.getSuperclass())
			for (var f : k.getDeclaredFields()) {
				if (java.lang.reflect.Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive()) continue;
				try {
					f.setAccessible(true);
				} catch (RuntimeException ex) {
					continue;
				}
				Object v = f.get(o);
				if (v == null) continue;
				if (isTarget(v.getClass()) && f.getName().toLowerCase(java.util.Locale.ROOT).contains("main")) return v;
				if (depth == 0 && v.getClass().getName().startsWith("net.minecraft.client")) {
					Object w = findTarget(v, 1);
					if (w != null) return w;
				}
			}
		return null;
	}

	private static boolean isTarget(Class<?> c) {
		for (Class<?> k = c; k != null; k = k.getSuperclass()) if (k.getSimpleName().contains("RenderTarget")) return true;
		return false;
	}

	/** Capture nommée par réflexion (l'accès à la cible de rendu change selon les versions) ; false si indisponible. */
	private static boolean namedGrab(Minecraft mc, String file) {
		try {
			Object target = null;
			for (var m : Minecraft.class.getMethods())
				if (m.getParameterCount() == 0 && isTarget(m.getReturnType()) && m.getName().toLowerCase(java.util.Locale.ROOT).contains("main")) {
					target = m.invoke(mc);
					break;
				}
			if (target == null) target = findTarget(mc, 0);
			if (!grabLogged) {
				grabLogged = true;
				StringBuilder sb = new StringBuilder();
				for (var m : Screenshot.class.getMethods()) if (m.getName().equals("grab")) sb.append(java.util.Arrays.toString(m.getParameterTypes())).append(' ');
				RpgMod.LOGGER.info("CLIENTTEST capture nommée : cible {} ; grab {}", target == null ? "introuvable" : target.getClass().getName(), sb);
			}
			if (target == null) return false;
			for (var m : Screenshot.class.getMethods()) {
				var t = m.getParameterTypes();
				if (!m.getName().equals("grab") || t.length < 4 || t[0] != java.io.File.class || t[1] != String.class || !t[2].isInstance(target)) continue;
				java.util.function.Consumer<Object> done = c -> {
				};
				if (t.length == 4) m.invoke(null, mc.gameDirectory, file, target, done);
				else if (t.length == 5 && t[3] == int.class) m.invoke(null, mc.gameDirectory, file, target, 1, done);
				else continue;
				return true;
			}
		} catch (ReflectiveOperationException | RuntimeException ex) {
			RpgMod.LOGGER.warn("CLIENTTEST capture nommée impossible : {}", ex.toString());
		}
		return false;
	}

	private static void shot(Minecraft mc, String name) {
		// Fichier nommé d'après la capture : plus de collisions quand deux captures tombent dans la même seconde.
		// Les écrans (menus) se composent à part : capture standard pour eux, capture nommée pour le monde.
		boolean gui = mc.gui.screen() != null && !(mc.gui.screen() instanceof HoldScreen);
		if (gui || !namedGrab(mc, name + ".png")) {
			// Capture standard (nom horodaté) : on la recopiera sous son nom dès qu'elle apparaît sur le disque.
			if (GUI_KNOWN == null) GUI_KNOWN = listShots(mc);
			GUI_NAMES.addLast(name);
			Screenshot.grab(mc, false);
		}
		RpgMod.LOGGER.info("CLIENTTEST capture {} (écran : {})", name, mc.gui.screen() == null ? "aucun" : mc.gui.screen().getClass().getSimpleName());
		if (mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> cs) {
			var a = (com.carlostm2.rpgmod.mixin.ContainerScreenAccessor) cs;
			StringBuilder sb = new StringBuilder();
			for (var w : net.fabricmc.fabric.api.client.screen.v1.Screens.getWidgets(cs)) {
				sb.append(w.getMessage().getString()).append('@').append(w.getX()).append(',').append(w.getY()).append(w.visible ? "" : "(caché)").append(' ');
			}
			RpgMod.LOGGER.info("CLIENTTEST inventaire left={} top={} écran={}x{} boutons : {}", a.rpgmod$left(), a.rpgmod$top(), cs.width, cs.height, sb);
		}
	}

	/** Exécute une action sur le serveur intégré, avec le joueur côté serveur. */
	private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
		MinecraftServer server = mc.getSingleplayerServer();
		if (server == null) return;
		server.execute(() -> {
			if (server.getPlayerList().getPlayers().isEmpty()) return;
			action.accept(server.getPlayerList().getPlayers().get(0));
		});
	}

	/** Change la classe du joueur côté serveur, le monte au niveau 50 et lui donne son arme. */
	private static void becomeClass(Minecraft mc, RpgClass c) {
		server(mc, sp -> {
			RpgAttachments.set(sp, RpgData.DEFAULT.withClass(c.id));
			SpellEngine.reset(sp);
			Progression.addXp(sp, 10_000_000);
			sp.setItemInHand(InteractionHand.MAIN_HAND, RpgItems.starter(c)[0]);
			StatEffects.apply(sp);
			RpgAttachments.set(sp, RpgAttachments.get(sp).withMana(1000));
		});
	}

	private static void spawnTargets(Minecraft mc) {
		server(mc, sp -> {
			Vec3 look = sp.getLookAngle();
			Vec3 fwd = new Vec3(look.x, 0, look.z).normalize();
			Vec3 side = new Vec3(-fwd.z, 0, fwd.x);
			net.minecraft.world.entity.EntityType<?>[] types = {
					com.carlostm2.rpgmod.mob.Monsters.GOULE_DES_MARAIS, com.carlostm2.rpgmod.mob.Monsters.BRIGAND_DES_STEPPES,
					com.carlostm2.rpgmod.mob.Monsters.ARAIGNEE_TISSEUSE, com.carlostm2.rpgmod.mob.Monsters.CHAMPIGNON_EXPLOSIF,
					com.carlostm2.rpgmod.mob.Monsters.RODEUR_DE_JUNGLE, com.carlostm2.rpgmod.mob.Monsters.ARCHER_SYLVESTRE,
					com.carlostm2.rpgmod.mob.Monsters.ANCIEN_FORET_SOMBRE, com.carlostm2.rpgmod.mob.Monsters.MOMIE_DES_SABLES,
					com.carlostm2.rpgmod.mob.Monsters.SPECTRE_DE_GIVRE, com.carlostm2.rpgmod.mob.Monsters.YETI};
			for (int i = 0; i < types.length; i++) {
				net.minecraft.world.entity.Entity e = types[i].create(sp.level(), EntitySpawnReason.COMMAND);
				if (!(e instanceof Mob z)) continue;
				Vec3 at = sp.position().add(fwd.scale(7)).add(side.scale((i - 4.5) * 1.6));
				z.setPos(at.x, sp.getY(), at.z);
				z.setNoAi(true);
				z.setYRot((float) Math.toDegrees(Math.atan2(fwd.x, -fwd.z)));
				z.setYHeadRot(z.getYRot());
				sp.level().addFreshEntity(z);
			}
		});
	}

	private static void cast(Minecraft mc, int slot) {
		server(mc, sp -> {
			RpgAttachments.set(sp, RpgAttachments.get(sp).withMana(1000));
			SpellEngine.cast(sp, slot);
		});
	}

	private static void step(Minecraft mc, int t) {
		switch (t) {
			case 2 -> mc.gui.setScreen(new ClassSelectScreen());
			case 5 -> shot(mc, "01_choix_classe");
			case 6 -> {
				mc.gui.setScreen(null);
				ClientPlayNetworking.send(new ChooseClassPayload("guerrier"));
				becomeClass(mc, RpgClass.GUERRIER);
				server(mc, sp -> {
					for (int i = 0; i < 4; i++) {
						sp.setItemSlot(com.carlostm2.rpgmod.item.Equipment.ARMOR_SLOTS[i], com.carlostm2.rpgmod.item.Equipment.createArmor(
								com.carlostm2.rpgmod.item.ArmorSet.CHEVALIER, i, 20, com.carlostm2.rpgmod.item.ItemRarity.EPIQUE, sp.getRandom()));
					}
					for (int k = 0; k < 3; k++) {
						sp.setItemInHand(InteractionHand.OFF_HAND, com.carlostm2.rpgmod.item.Equipment.createJewel(
								com.carlostm2.rpgmod.item.Equipment.allJewels().get(k * 6 + k), 20,
								com.carlostm2.rpgmod.item.ItemRarity.LEGENDAIRE, sp.getRandom()));
						com.carlostm2.rpgmod.item.JewelItem.equip(sp, InteractionHand.OFF_HAND);
					}
				});
			}
			case 8 -> {
				mc.gui.setScreen(null);
				com.carlostm2.rpgmod.client.hud.Toasts.handle(new com.carlostm2.rpgmod.net.UiPayload(
						net.minecraft.network.chat.Component.literal("Quête « Myriade » : 2/4 Éclats de forme."), 0xFFAA00, java.util.List.of()), false);
				com.carlostm2.rpgmod.client.hud.Toasts.handle(new com.carlostm2.rpgmod.net.UiPayload(
						net.minecraft.network.chat.Component.literal("Tu essaies l'élément Feu pendant 3 min."), 0x55FFFF, java.util.List.of()), false);
			}
			case 9 -> com.carlostm2.rpgmod.client.hud.Toasts.handle(new com.carlostm2.rpgmod.net.UiPayload(
					net.minecraft.network.chat.Component.literal("Forme de base : choisis l'arme de départ de Shinra Tengen."), 0xFFFF55,
					java.util.List.of(new com.carlostm2.rpgmod.net.UiPayload.Option("Épée", "", "Guerrier : sorts et ultime de cette classe"),
							new com.carlostm2.rpgmod.net.UiPayload.Option("Katana", "", "Guerrier : sorts et ultime de cette classe"))), true);
			case 11 -> shot(mc, "02_dialogue_et_notifications");
			case 13 -> mc.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
			case 15 -> shot(mc, "02b_inventaire_menus");
			case 16 -> mc.gui.setScreen(new RpgMenuScreen(RpgMenuScreen.Tab.PERSONNAGE));
			case 18 -> shot(mc, "02_menu_personnage");
			case 19 -> mc.gui.setScreen(new RpgMenuScreen(RpgMenuScreen.Tab.SORTS));
			case 25 -> shot(mc, "03_menu_sorts");
			case 26 -> mc.gui.setScreen(new RpgMenuScreen(RpgMenuScreen.Tab.EQUIPEMENT));
			case 32 -> shot(mc, "04_menu_equipement");
			case 30 -> server(mc, sp -> sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL));
			case 31 -> server(mc, sp -> {
				for (String id : new String[]{"puissance", "puissance", "economie", "harmonie", "harmonie", "celerite"})
					com.carlostm2.rpgmod.rpg.Talents.spend(sp, id);
			});
			case 33 -> mc.gui.setScreen(new RpgMenuScreen(RpgMenuScreen.Tab.TALENTS));
			case 40 -> shot(mc, "04b_talents");
			case 42 -> mc.gui.setScreen(new com.carlostm2.rpgmod.client.screen.ClassSelectScreen(true));
			case 46 -> shot(mc, "04c_deuxieme_classe");
			case 47 -> {
				// Établi de forgemagie : plastron d'Éclipse en main gauche, rune en main droite.
				server(mc, sp -> {
					forgeSaved = new net.minecraft.world.item.ItemStack[]{sp.getMainHandItem().copy(), sp.getOffhandItem().copy()};
					sp.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, com.carlostm2.rpgmod.item.Equipment.createArmor(
							com.carlostm2.rpgmod.item.ArmorSet.ECLIPSE, 1, 150, com.carlostm2.rpgmod.item.ItemRarity.EPIQUE, sp.getRandom()));
					sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(
							com.carlostm2.rpgmod.item.Materials.item(com.carlostm2.rpgmod.item.Material.RUNE_DE_FORGEMAGIE), 3));
				});
			}
			case 49 -> {
				mc.gui.setScreen(new com.carlostm2.rpgmod.client.screen.ForgeScreen());
			}
			case 54 -> shot(mc, "04d_forgemagie");
			case 55 -> {
				mc.gui.setScreen(null);
				server(mc, sp -> {
					if (forgeSaved == null) return;
					sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, forgeSaved[0]);
					sp.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, forgeSaved[1]);
				});
			}
			case 48 -> {
				RpgMod.LOGGER.info("CLIENTTEST classe reçue : {}", RpgAttachments.get(mc.player).rpgClass());
				mc.gui.setScreen(null);
				mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
				spawnTargets(mc);
				// Familier : une abeille dorée à l'épaule, visible sur la capture des monstres.
				server(mc, sp -> {
					var egg = new net.minecraft.world.item.ItemStack(com.carlostm2.rpgmod.item.Pets.item(com.carlostm2.rpgmod.item.Pets.Pet.ABEILLE));
					egg.set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
					sp.getInventory().add(egg);
				});
			}
			case 56 -> {
				// La synchronisation de la classe peut arriver quelques ticks plus tard : on la relit ici.
				RpgMod.LOGGER.info("CLIENTTEST classe reçue : {}", RpgAttachments.get(mc.player).rpgClass());
				shot(mc, "05a_monstres");
			}
			case 58 -> server(mc, sp -> {
				var l = (net.minecraft.server.level.ServerLevel) sp.level();
				// (La capitale est construite et photographiée dans la vitrine : ici on ne fait que monter la caméra.)
				sp.getAbilities().mayfly = true;
				sp.getAbilities().flying = true;
				sp.onUpdateAbilities();
				sp.teleportTo(l, sp.getX(), sp.getY() + 24, sp.getZ(), java.util.Set.of(), 180f, 30f, false);
			});
			case 61 -> {
				// Familier à l'épaule : vue de face, en plein ciel (le joueur vole 24 blocs plus haut).
				mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
			}
			case 65 -> shot(mc, "05b_familier");
			case 66 -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			case 68 -> shot(mc, "10_capitale");
			case 70 -> server(mc, sp -> {
				var l = (net.minecraft.server.level.ServerLevel) sp.level();
				var inv = sp.getInventory();
				for (int i = 0; i < inv.getContainerSize(); i++)
					if (com.carlostm2.rpgmod.item.Pets.of(inv.getItem(i)) != null) inv.setItem(i, net.minecraft.world.item.ItemStack.EMPTY);
				// Les monstres à forme custom : petits devant, grands derrière.
				String[] ids = {"fourmi_soldat", "champignon_rodeur", "mante_geante", "rampant_des_abysses", "basilic_des_sables",
						"golem_de_cristal", "scarabee_titan", "wyverne_des_falaises", "loup_garou", "treant_corrompu"};
				sp.teleportTo(l, sp.getX(), sp.getY() - 20, sp.getZ() + 0.0, java.util.Set.of(), 0f, 16f, false);
				var base = sp.blockPosition();
				for (int x = -14; x <= 14; x++)
					for (int z = 4; z <= 20; z++) {
						var g = base.offset(x, -3, z);
						l.setBlockAndUpdate(g, net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState());
						for (int y = -2; y < 6; y++) l.setBlockAndUpdate(base.offset(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
					}
				for (int i = 0; i < ids.length; i++) {
					var et = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(RpgMod.id(ids[i]));
					var m = (net.minecraft.world.entity.Mob) et.create(l, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
					if (m == null) continue;
					boolean back = i >= 5;
					m.setPos(base.getX() + 0.5 + (i % 5 - 2) * (back ? 5.0 : 3.2), base.getY() - 2, base.getZ() + (back ? 15.5 : 8.5));
					m.setNoAi(true);
					m.setYRot(180);
					m.setYHeadRot(180);
					l.addFreshEntity(m);
				}
			});
			case 78 -> shot(mc, "11_monstres");
			case 79 -> server(mc, sp -> {
				// Une faille de portail rouge au milieu de la prairie (les monstres sont retirés).
				var l = (net.minecraft.server.level.ServerLevel) sp.level();
				for (var e : l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(30))) e.discard();
				var g = com.carlostm2.rpgmod.dungeon.Gates.create(l, sp.blockPosition().offset(0, -2, 11), 60, com.carlostm2.rpgmod.dungeon.Gates.Rank.S, true);
				RpgMod.LOGGER.info("CLIENTTEST faille : {}", g.pos);
			});
			case 85 -> shot(mc, "11b_faille");
			case 86 -> {
				com.carlostm2.rpgmod.client.hud.Toasts.clear();
				mc.options.setCameraType(CameraType.FIRST_PERSON);
				server(mc, sp -> {
					// Petite estrade en hauteur, au calme, avec les blocs pratiques alignés devant le joueur.
					var l = (net.minecraft.server.level.ServerLevel) sp.level();
					var base = sp.blockPosition().above(30);
					for (var e : l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(80))) e.discard();
					for (int x = -5; x <= 5; x++)
						for (int z = -2; z <= 7; z++) {
							l.setBlockAndUpdate(base.offset(x, -1, z), (x + z) % 2 == 0 ? net.minecraft.world.level.block.Blocks.POLISHED_DEEPSLATE.defaultBlockState()
									: net.minecraft.world.level.block.Blocks.DEEPSLATE_TILES.defaultBlockState());
							for (int y = 0; y < 4; y++) l.setBlockAndUpdate(base.offset(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
						}
					// Sol en damier de marbre, mur du fond en blocs royaux et nouveaux minerais.
					java.util.function.Function<String, net.minecraft.world.level.block.state.BlockState> B = id ->
							net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(RpgMod.id(id)).defaultBlockState();
					for (int x = -5; x <= 5; x++)
						for (int z = -2; z <= 7; z++) l.setBlockAndUpdate(base.offset(x, -1, z), B.apply((x + z) % 2 == 0 ? "marbre_blanc" : "marbre_noir"));
					String[] wall = {"pilier_royal", "brique_royale", "minerai_de_glacite", "pierre_royale", "minerai_de_titanite", "dalle_doree",
							"minerai_de_spectrite", "pierre_royale", "minerai_de_fulgurite", "brique_royale", "pilier_royal"};
					for (int x = -5; x <= 5; x++)
						for (int y = 0; y < 3; y++)
							l.setBlockAndUpdate(base.offset(-x, y, 7), B.apply(y == 1 || wall[x + 5].equals("pilier_royal") ? wall[x + 5] : (y == 2 ? "dalle_doree" : "brique_royale")));
					l.setBlockAndUpdate(base.offset(0, 2, 7), B.apply("minerai_d_ascendium"));
					l.setBlockAndUpdate(base.offset(-4, 0, 4), com.carlostm2.rpgmod.world.UtilityBlocks.AUTEL.defaultBlockState());
					l.setBlockAndUpdate(base.offset(2, 0, 3), com.carlostm2.rpgmod.world.UtilityBlocks.ETABLI.defaultBlockState());
					l.setBlockAndUpdate(base.offset(0, 0, 4), com.carlostm2.rpgmod.world.UtilityBlocks.PIERRE.defaultBlockState());
					l.setBlockAndUpdate(base.offset(-2, 0, 3), com.carlostm2.rpgmod.world.UtilityBlocks.COFFRE.defaultBlockState());
					l.setBlockAndUpdate(base.offset(4, 0, 4), com.carlostm2.rpgmod.world.RpgBlocks.ETABLI_DE_FORGEMAGIE.defaultBlockState());
					sp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(com.carlostm2.rpgmod.item.Consumables.RETOUR));
					sp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, new net.minecraft.world.item.ItemStack(com.carlostm2.rpgmod.item.Consumables.GROUPE));
					sp.teleportTo(l, base.getX() + 0.5, base.getY(), base.getZ() + 0.5, java.util.Set.of(), 0f, 28f, false);
				});
			}
			case 91 -> {
				com.carlostm2.rpgmod.client.hud.Toasts.clear();
				server(mc, sp -> {
					for (var e : sp.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(80))) e.discard();
					RpgMod.LOGGER.info("CLIENTTEST blocs : joueur en {} regard {} / {}", sp.blockPosition(), sp.getYRot(), sp.getXRot());
				});
			}
			case 93 -> {
				shot(mc, "11c_blocs_pratiques");
				mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
				com.carlostm2.rpgmod.client.screen.CarnetTab.showSection(4);
				mc.gui.setScreen(new RpgMenuScreen(RpgMenuScreen.Tab.CARNET));
			}
			case 94 -> shot(mc, "12_carnet");
			case 95 -> {
				mc.gui.setScreen(new HoldScreen());
				mc.options.setCameraType(CameraType.FIRST_PERSON);
			}
			case 96 -> server(mc, sp -> {
				// Combat élémentaire : 3 zombies à l'aura du Vent devant le joueur, élément Feu, épée de Foudre.
				var l = (net.minecraft.server.level.ServerLevel) sp.level();
				for (var e : l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(30))) e.discard();
				com.carlostm2.rpgmod.rpg.RpgAttachments.setElement(sp, com.carlostm2.rpgmod.rpg.Element.FEU);
				var sword = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD);
				sword.set(com.carlostm2.rpgmod.item.RpgItems.DATA, new com.carlostm2.rpgmod.item.RpgItemData("rare", 60, java.util.Map.of("DEG_FOUDRE", 30)));
				sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, sword);
				sp.setXRot(10);
				var look = net.minecraft.world.phys.Vec3.directionFromRotation(0, sp.getYRot());
				var side = new net.minecraft.world.phys.Vec3(-look.z, 0, look.x);
				for (int i = 0; i < 3; i++) {
					var z = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(l, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
					var at = sp.position().add(look.scale(4.5)).add(side.scale((i - 1) * 2.2));
					z.setPos(at.x, sp.getY(), at.z);
					z.setNoAi(true);
					z.setYRot(sp.getYRot() + 180);
					z.setYHeadRot(sp.getYRot() + 180);
					com.carlostm2.rpgmod.rpg.RpgAttachments.setAura(z, com.carlostm2.rpgmod.rpg.Element.VENT);
					z.addTag("rpgmod_combat_test");
					l.addFreshEntity(z);
				}
			});
			case 98, 101, 104 -> server(mc, sp -> {
				var l = (net.minecraft.server.level.ServerLevel) sp.level();
				var zs = l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(10), e -> e.entityTags().contains("rpgmod_combat_test"));
				for (var z : zs) {
					// coup d'épée (Foudre, pose la marque) puis sort (Feu) : Surchauffe, et « FAIBLE ! » car le Feu bat le Vent
					z.damageCooldownTime = 0;
					z.hurtServer(l, sp.damageSources().playerAttack(sp), 6f);
					z.damageCooldownTime = 0;
					com.carlostm2.rpgmod.spell.Caster.SPELL_DAMAGE.set(true);
					try {
						z.hurtServer(l, l.damageSources().indirectMagic(sp, sp), 9f);
					} finally {
						com.carlostm2.rpgmod.spell.Caster.SPELL_DAMAGE.set(false);
					}
					z.setHealth(z.getMaxHealth());
				}
				RpgMod.LOGGER.info("CLIENTTEST combat élémentaire : {} cibles, textes {}", zs.size(), com.carlostm2.rpgmod.spell.FloatingText.shown);
			});
			case 106 -> {
				int texts = 0, hurt = 0;
				for (var e : mc.level.entitiesForRendering()) {
					if (e instanceof net.minecraft.world.entity.Display.TextDisplay) texts++;
					if (e instanceof net.minecraft.world.entity.monster.zombie.Zombie z && z.hurtTime > 0) hurt++;
				}
				RpgMod.LOGGER.info("CLIENTTEST combat vu par le client : {} textes flottants, {} zombies touchés", texts, hurt);
				shot(mc, "13_combat_elementaire");
			}
			case 108 -> server(mc, sp -> {
				var l = (net.minecraft.server.level.ServerLevel) sp.level();
				for (var e : l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(30))) e.discard();
			});
			// Menu Personnage : panneau Éléments (élément choisi encadré, ★ sur l'élément de prédilection de la classe).
			case 110 -> mc.gui.setScreen(new RpgMenuScreen(RpgMenuScreen.Tab.PERSONNAGE));
			case 117 -> shot(mc, "14_elements_etoile");
			case 118 -> mc.gui.setScreen(new HoldScreen());
			// Titan des Éléments sur son autel.
			case 119 -> server(mc, sp -> {
				var l = (net.minecraft.server.level.ServerLevel) sp.level();
				var a = com.carlostm2.rpgmod.event.WorldBoss.altar(l);
				sp.teleportTo(l, a.getX() + 0.5, a.getY() + 9, a.getZ() - 26.5, java.util.Set.of(), 0f, 18f, false);
				var m = com.carlostm2.rpgmod.event.WorldBoss.spawn(l);
				if (m != null) m.setNoAi(true);
				RpgMod.LOGGER.info("CLIENTTEST titan : autel {}, titan {}", a.toShortString(), m != null);
			});
			// Armures 3D (lot Astra 01) portées par le joueur : Dragon + claymore, puis Chevalier (variante selon la classe).
			case 59 -> {
				mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
				mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); // capture nette : sans chat
				server(mc, sp -> {
					var d0 = RpgAttachments.get(sp);
					if (d0.level() < 100) RpgAttachments.set(sp, d0.withProgress(100, 0, d0.points()));
					equip(sp, "dragon");
					sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(
							net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(RpgMod.id("claymore_draconique"))));
				});
			}
			case 62 -> shot(mc, "05c_armure_dragon");
			case 63 -> server(mc, sp -> equip(sp, "chevalier"));
			case 64 -> shot(mc, "05d_armure_chevalier");
			case 67 -> {
				mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.FULL);
				mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
				server(mc, sp -> {
					for (var sl : new net.minecraft.world.entity.EquipmentSlot[]{net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
							net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET})
						sp.setItemSlot(sl, net.minecraft.world.item.ItemStack.EMPTY);
					sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
				});
			}
			case 140 -> shot(mc, "15_titan");
			case 142 -> server(mc, sp -> {
				var m = com.carlostm2.rpgmod.event.WorldBoss.active();
				if (m != null) m.discard();
			});
			// Sanctuaire de l'Éveil, bâti au point d'apparition à l'arrivée du joueur : vue plongeante.
			case 143 -> server(mc, sp -> {
				var l = (net.minecraft.server.level.ServerLevel) sp.level();
				// Le point d'apparition du monde de test est occupé par la capitale d'essai : on bâtit le sanctuaire à l'écart.
				var sp0 = sp.blockPosition().offset(-420, 0, 380);
				int y = com.carlostm2.rpgmod.world.SpawnSanctuary.build(l, sp0.getX(), sp0.getZ());
				sp.teleportTo(l, sp0.getX() + 0.5, y + 15, sp0.getZ() - 31.5, java.util.Set.of(), 0f, 26f, false);
			});
			case 157 -> shot(mc, "16_sanctuaire_eveil");
			default -> {
				if (REGION_ONLY && t >= 160) {
					// Passage « région » : seulement la région de 500 × 500 et ses vues.
					if (!regionShown) regionStep(mc);
					else if (!done) {
						RpgMod.LOGGER.info("CLIENTTEST classe reçue : {}", RpgAttachments.get(mc.player).rpgClass());
						RpgMod.LOGGER.info("CLIENTTEST FIN OK");
						mc.gui.setScreen(null);
						done = true;
						if (stopAsked) mc.stop();
					}
					return;
				}
				if (t >= 160 && t < 160 + SHOW) showStep(mc, t - 160);
				int d0 = 160 + SHOW;
				if (t >= d0 && t < d0 + DUNGEON_SHOTS.length * 260) dungeonStep(mc, t - d0);
				int pe = d0 + DUNGEON_SHOTS.length * 260 + 5;
				// Le Plan élémentaire : on y entre, on laisse les îles se générer, puis une vue.
				if (t >= pe && t < pe + 478 && mc.gui.screen() == null) mc.gui.setScreen(new HoldScreen());
				if (t == pe) {
					mc.options.setCameraType(CameraType.FIRST_PERSON);
					server(mc, sp -> {
						// Directement sur une île (le joueur sort tout juste d'un donjon).
						var pe0 = sp.level().getServer().getLevel(com.carlostm2.rpgmod.world.PlanElementaire.DIM);
						var isl = pe0 == null ? null : com.carlostm2.rpgmod.world.PlanElementaire.landForTest(pe0);
						if (isl != null) com.carlostm2.rpgmod.dungeon.DungeonInstance.tp(sp, pe0, isl.getX() + 0.5, isl.getY(), isl.getZ() + 0.5);
						if (isl != null) com.carlostm2.rpgmod.quest.QuestNpcs.ensureYsolde(pe0, isl.offset(1, 0, 3));
						sp.setYRot(35f);
						sp.setXRot(12f);
						RpgMod.LOGGER.info("CLIENTTEST plan élémentaire : {} en {}", sp.level().dimension().identifier(), sp.blockPosition());
					});
				}
				if (t == pe + 150) com.carlostm2.rpgmod.client.hud.Toasts.clear();
				if (t == pe + 155) shot(mc, "17_plan_elementaire");
				if (t == pe + 158) server(mc, sp -> {
					// Les 8 monstres du Plan alignés devant le joueur, immobiles.
					var l = (net.minecraft.server.level.ServerLevel) sp.level();
					for (var e : l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(40))) e.discard();
					String[] ids = {"golem_de_magma", "salamandre_ardente", "sentinelle_de_givre", "naiade_glaciale", "gardien_sylvestre", "druide_corrompu",
							"djinn_des_vents", "harpie_celeste"};
					var base = sp.blockPosition();
					for (int x = -6; x <= 6; x++) for (int z = 2; z <= 9; z++) {
						l.setBlockAndUpdate(base.offset(x, -1, z), net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ.defaultBlockState());
						for (int y = 0; y < 5; y++) l.setBlockAndUpdate(base.offset(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
					}
					for (int i = 0; i < ids.length; i++) {
						var et = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(RpgMod.id(ids[i]));
						var m = (net.minecraft.world.entity.Mob) et.create(l, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
						if (m == null) continue;
						boolean back = i % 2 == 1;
						m.setPos(base.getX() + 0.5 + (i / 2 - 1.5) * 3.0 + (back ? 1.5 : 0), base.getY(), base.getZ() + (back ? 8.5 : 5.0));
						m.setNoAi(true);
						m.setNoGravity(true);
						m.setYRot(180);
						m.setYHeadRot(180);
						l.addFreshEntity(m);
					}
					sp.teleportTo(l, base.getX() + 0.5, base.getY(), base.getZ() + 0.5, java.util.Set.of(), 0f, 10f, false);
				});
				if (t == pe + 172) com.carlostm2.rpgmod.client.hud.Toasts.clear();
				if (t == pe + 175) shot(mc, "17b_monstres_du_plan");
				if (t == pe + 180) server(mc, sp -> {
					var ro = sp.level().getServer().getLevel(com.carlostm2.rpgmod.world.RoyaumeOmbres.DIM);
					var isl = ro == null ? null : com.carlostm2.rpgmod.world.RoyaumeOmbres.landForTest(ro);
					if (isl != null) com.carlostm2.rpgmod.dungeon.DungeonInstance.tp(sp, ro, isl.getX() + 0.5, isl.getY() + 6, isl.getZ() + 0.5);
					sp.setYRot(200f);
					sp.setXRot(15f);
					sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.NIGHT_VISION, 20 * 60, 0, false, false));
					RpgMod.LOGGER.info("CLIENTTEST royaume des ombres : {} en {}", sp.level().dimension().identifier(), sp.blockPosition());
				});
				if (t == pe + 325) com.carlostm2.rpgmod.client.hud.Toasts.clear();
				if (t == pe + 330) shot(mc, "17c_royaume_des_ombres");
				if (t == pe + 335) server(mc, sp -> {
					var ap = sp.level().getServer().getLevel(com.carlostm2.rpgmod.world.AbyssesProfondes.DIM);
					var f = ap == null ? null : com.carlostm2.rpgmod.world.AbyssesProfondes.floorForTest(ap);
					if (f != null) com.carlostm2.rpgmod.dungeon.DungeonInstance.tp(sp, ap, f.getX() + 0.5, f.getY(), f.getZ() + 0.5);
					sp.setXRot(5f);
					sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.NIGHT_VISION, 20 * 60, 0, false, false));
					RpgMod.LOGGER.info("CLIENTTEST abysses profondes : {} en {}", sp.level().dimension().identifier(), sp.blockPosition());
				});
				if (t == pe + 455) com.carlostm2.rpgmod.client.hud.Toasts.clear();
				if (t == pe + 460) shot(mc, "17d_abysses_profondes");
				// HUD de Myriade : le joueur devient Myriade le temps d'une capture (deux formes, ultime en recharge).
				if (t == pe + 462) server(mc, sp -> {
					var at = (net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) sp;
					at.setAttached(com.carlostm2.rpgmod.rpg.Myriade.IS, true);
					at.setAttached(com.carlostm2.rpgmod.rpg.Myriade.FORMS, java.util.List.of("EPEE", "LANCE"));
					at.setAttached(com.carlostm2.rpgmod.rpg.Myriade.ULT_CHOICE, "enso");
					at.setAttached(com.carlostm2.rpgmod.rpg.Myriade.ULT_AT, sp.level().getGameTime() + 20 * 47);
					sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, com.carlostm2.rpgmod.rpg.Myriade.weapon(sp,
							com.carlostm2.rpgmod.rpg.Myriade.forms(sp), 1));
					sp.removeEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION);
				});
				if (t == pe + 470) com.carlostm2.rpgmod.client.hud.Toasts.clear();
				if (t == pe + 474) shot(mc, "18_hud_myriade");
				if (t == pe + 476) server(mc, sp -> ((net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) sp).setAttached(com.carlostm2.rpgmod.rpg.Myriade.IS, false));
				int rEnd = pe + 480;
				if (t == rEnd) {
					RpgMod.LOGGER.info("CLIENTTEST classe reçue : {}", RpgAttachments.get(mc.player).rpgClass());
					RpgMod.LOGGER.info("CLIENTTEST FIN OK");
					mc.gui.setScreen(null);
					done = true;
					if (stopAsked) mc.stop();
				}
			}
		}
	}

	/** Écran invisible : l'outil de CI attend qu'aucun écran ne soit ouvert avant de quitter le monde. */
	static final class HoldScreen extends net.minecraft.client.gui.screens.Screen {
		HoldScreen() {
			super(net.minecraft.network.chat.Component.literal(""));
		}

		@Override
		public void extractBackground(net.minecraft.client.gui.GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		}

		@Override
		public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		}

		@Override
		public boolean isPauseScreen() {
			return false;
		}

		@Override
		public boolean shouldCloseOnEsc() {
			return false;
		}
	}

	/** Vitrine : construction puis une capture par pièce (et deux gros plans). */
	private static final int SHOW = 30 + 36 * 120 + 3000;
	private static volatile java.util.List<com.carlostm2.rpgmod.world.Showcase.Placed> placed = java.util.List.of();
	private static int waitShift = -1;
	private static java.util.List<double[]> land = java.util.List.of();

	private static final boolean REGION_ONLY = Boolean.getBoolean("rpgmod.regiontest");
	private static boolean regionStarted, regionShown;
	private static int regionHold, regionTick;

	/**
	 * Région de 500 × 500 : on lance le chantier loin du reste, on attend qu'il soit fini (le test « retient » son
	 * compteur pendant ce temps), puis quatre vues : vue aérienne, porte est, colline du château, pont et rivière.
	 */
	private static void regionStep(Minecraft mc) {
		regionHold++;
		// Une téléportation lointaine ouvre un écran de chargement ; à sa fermeture, l'outil de CI quitterait le monde :
		// on remet l'écran invisible à chaque tick.
		if (mc.gui.screen() == null) mc.gui.setScreen(new HoldScreen());
		if (!regionStarted) {
			regionStarted = true;
			server(mc, sp -> {
				var l = sp.level().getServer().overworld();
				int x = (int) sp.getX() + 1400, z = (int) sp.getZ();
				com.carlostm2.rpgmod.world.Region.start(l, x, z);
				RpgMod.LOGGER.info("CLIENTTEST région lancée en {} {} ({} étapes)", x, z, com.carlostm2.rpgmod.world.Region.total);
			});
			return;
		}
		if (!com.carlostm2.rpgmod.world.Region.done) {
			if (regionHold % 200 == 0) RpgMod.LOGGER.info("CLIENTTEST région : {}/{}", com.carlostm2.rpgmod.world.Region.progress, com.carlostm2.rpgmod.world.Region.total);
			return;
		}
		regionTick++;
		var c = com.carlostm2.rpgmod.world.Region.center;
		// Faille de vitrine (seulement pour les captures), près de la route de l'est.
		if (regionTick == 1) server(mc, sp -> com.carlostm2.rpgmod.dungeon.Rifts.showcase((net.minecraft.server.level.ServerLevel) sp.level(), c.getX() + 180, c.getZ() + 40));
		// Capitales des autres royaumes avec leur merveille, puis les bâtiments isolés : une construction par tick,
		// au nord de la région ; leurs vues s'ajoutent à la fin de la liste.
		var others = new java.util.ArrayList<com.carlostm2.rpgmod.kingdom.Kingdom>();
		for (var k : com.carlostm2.rpgmod.kingdom.Kingdom.values()) if (com.carlostm2.rpgmod.kingdom.Landmarks.name(k) != null) others.add(k);
		if (regionTick >= 2 && regionTick < 2 + others.size()) {
			var k = others.get(regionTick - 2);
			int i = regionTick - 2;
			server(mc, sp -> {
				var l = (net.minecraft.server.level.ServerLevel) sp.level();
				var cap = com.carlostm2.rpgmod.kingdom.Capital.build(l, new net.minecraft.core.BlockPos(c.getX() - 340 + i * 170, 0, c.getZ() - 520), k);
				var w = com.carlostm2.rpgmod.kingdom.Landmarks.build(l, k, cap);
				com.carlostm2.rpgmod.kingdom.Suburbs.build(l, k, cap);
				com.carlostm2.rpgmod.kingdom.Growth.grow(l, k, cap, 12);
				RpgMod.LOGGER.info("CLIENTTEST merveille de {} en {}", k.name, w);
				if (w != null) {
					// vue de face : les merveilles à entrée ouest (forge, fosse) se regardent depuis l'ouest
					boolean west = k == com.carlostm2.rpgmod.kingdom.Kingdom.KHAZ_DURIM || k == com.carlostm2.rpgmod.kingdom.Kingdom.GOR_THAK;
					double[] v1 = west ? new double[]{w.getX() - 30.5, w.getY() + 9, w.getZ() + 6.5, 258, 12}
							: new double[]{w.getX() + 0.5 - 4, w.getY() + 12, w.getZ() + 34.5, 172, 16};
					double[] v2 = {cap.getX() + 0.5, cap.getY() + 40, cap.getZ() + 70.5, 180, 30};
					double[] v3 = {cap.getX() - 18.5, cap.getY() + 8, cap.getZ() + 68.5, 195, 8};
					double[] v4 = {cap.getX() + 0.5, cap.getY() + 75, cap.getZ() + 120.5, 180, 38};
					mc.execute(() -> {
						com.carlostm2.rpgmod.world.Region.views.add(v1);
						com.carlostm2.rpgmod.world.Region.views.add(v2);
						com.carlostm2.rpgmod.world.Region.views.add(v3);
						com.carlostm2.rpgmod.world.Region.views.add(v4);
					});
				}
			});
		}
		int wk = regionTick - 2 - others.size();
		if (wk >= 0 && wk < com.carlostm2.rpgmod.world.Wilds.Kind.values().length) {
			var kind = com.carlostm2.rpgmod.world.Wilds.Kind.values()[wk];
			server(mc, sp -> {
				var l = (net.minecraft.server.level.ServerLevel) sp.level();
				int x = c.getX() - 120 + wk * 60, z = c.getZ() - 330;
				l.getChunk(x >> 4, z >> 4);
				int y = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
				com.carlostm2.rpgmod.world.Wilds.build(l, x, y, z, kind, l.getRandom());
				double[] v = {x + 0.5 + 12, y + 7, z + 0.5 + 18, 146, 14};
				mc.execute(() -> com.carlostm2.rpgmod.world.Region.views.add(v));
			});
		}
		double[][] views = com.carlostm2.rpgmod.world.Region.views.toArray(new double[0][]);
		int k = (regionTick - 1) / 180, ph = (regionTick - 1) % 180;
		if (k >= views.length) {
			regionShown = true;
			return;
		}
		if (ph == 0) {
			if (k == 0) mc.options.renderDistance().set(20);
			double[] v = views[k];
			server(mc, sp -> {
				var l = sp.level().getServer().overworld();
				var srv = l.getServer();
				for (String cmd : new String[]{"time set day", "time set 6000", "weather clear"}) {
					try {
						int res = srv.getCommands().getDispatcher().execute(cmd, srv.createCommandSourceStack().withSuppressedOutput());
						RpgMod.LOGGER.info("CLIENTTEST commande « {} » : {}", cmd, res);
					} catch (Exception e) {
						RpgMod.LOGGER.info("CLIENTTEST commande « {} » refusée : {}", cmd, e.getMessage());
					}
				}
				sp.getAbilities().flying = true;
				sp.onUpdateAbilities();
				sp.teleportTo(l, v[0], v[1], v[2], java.util.Set.of(), (float) v[3], (float) v[4], false);
			});
		}
		if (ph == 172) shot(mc, "40_region_" + k);
	}

	private static void showStep(Minecraft mc, int t) {
		if (mc.gui.screen() == null) mc.gui.setScreen(new HoldScreen());
		if (t == 0) server(mc, sp -> {
			sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
			sp.getAbilities().flying = true;
			sp.onUpdateAbilities();
			var l = sp.level().getServer().overworld();
			long t0 = System.currentTimeMillis();
			var list = new java.util.ArrayList<>(com.carlostm2.rpgmod.world.Showcase.buildAll(l, (int) sp.getX() + 40, (int) sp.getZ() + 60));
			// Les constructions du monde, pour les juger avec le même œil : capitale, fort, crypte, camp, ruine.
			int bx = (int) sp.getX() + 40, bz = (int) sp.getZ() - 120;
			try {
				var c = com.carlostm2.rpgmod.kingdom.Capital.build(l, new net.minecraft.core.BlockPos(bx, 0, bz), com.carlostm2.rpgmod.kingdom.Kingdom.ALDORIA);
				list.add(new com.carlostm2.rpgmod.world.Showcase.Placed("capitale", c, 42));
			} catch (RuntimeException ex) {
				RpgMod.LOGGER.warn("CLIENTTEST capitale : {}", ex.toString());
			}
			var rnd = net.minecraft.util.RandomSource.create(5);
			int[] xs = {bx + 90, bx + 140, bx + 190};
			var kinds = com.carlostm2.rpgmod.world.Sites.Kind.values();
			for (int i = 0; i < kinds.length && i < xs.length; i++) {
				var at = new net.minecraft.core.BlockPos(xs[i], l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, xs[i], bz), bz);
				l.getChunk(xs[i] >> 4, bz >> 4);
				at = new net.minecraft.core.BlockPos(xs[i], l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, xs[i], bz), bz);
				com.carlostm2.rpgmod.world.Sites.build(l, at, kinds[i], rnd);
				list.add(new com.carlostm2.rpgmod.world.Showcase.Placed(kinds[i].name(), at, 13));
			}
			for (var rk : new com.carlostm2.rpgmod.world.Ruins.Kind[]{com.carlostm2.rpgmod.world.Ruins.Kind.TOUR, com.carlostm2.rpgmod.world.Ruins.Kind.SANCTUAIRE}) {
				int rx = bx + (rk == com.carlostm2.rpgmod.world.Ruins.Kind.TOUR ? 240 : 290);
				l.getChunk(rx >> 4, bz >> 4);
				var at = new net.minecraft.core.BlockPos(rx, l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, rx, bz), bz);
				var c = com.carlostm2.rpgmod.world.Ruins.build(l, at, rk, rnd);
				list.add(new com.carlostm2.rpgmod.world.Showcase.Placed(rk.name(), c == null ? at : c, 11));
			}
			long tl = System.currentTimeMillis();
			try {
				land = com.carlostm2.rpgmod.world.Landscape.build(l, (int) sp.getX() + 40, (int) sp.getZ() + 320);
			} catch (RuntimeException ex) {
				RpgMod.LOGGER.warn("CLIENTTEST paysage : {}", ex.toString());
			}
			RpgMod.LOGGER.info("CLIENTTEST paysage construit en {} ms, {} vues", System.currentTimeMillis() - tl, land.size());
			placed = list;
			RpgMod.LOGGER.info("CLIENTTEST vitrine construite en {} ms : {}", System.currentTimeMillis() - t0, placed);
		});
		if (t < 30) return;
		// La construction prend plusieurs secondes côté serveur : on attend qu'elle soit finie.
		if (placed.isEmpty() || waitShift < 0) {
			if (!placed.isEmpty()) waitShift = t - 30;
			return;
		}
		int k = (t - 30 - waitShift) / 120, ph = (t - 30 - waitShift) % 120;
		if (k >= placed.size() + 13 + land.size()) return;
		if (ph == 10) server(mc, sp -> {
			if (placed.isEmpty()) return;
			double[] v;
			if (k >= placed.size() + 13) v = land.get(k - placed.size() - 13).clone();
			else if (k < placed.size()) v = com.carlostm2.rpgmod.world.Showcase.view(placed.get(k));
			else if (k >= placed.size() + 2) {
				// Intérieurs : pièce à vivre et chambre de la maison, puis la taverne de la capitale.
				var h = placed.get(1).base();
				int i = k - placed.size() - 2;
				if (i == 0) v = new double[]{h.getX() + 4.5, h.getY() + 2.3, h.getZ() + 2.5, 128, 22};
				else if (i == 1) v = new double[]{h.getX() + 5.5, h.getY() + 6.6, h.getZ() + 3.5, 130, 18};
				else if (i == 10) {
					// Manoir vu de trois quarts sud-est, en hauteur.
					var mb = placed.stream().filter(p -> p.name().equals("manoir")).findFirst().map(com.carlostm2.rpgmod.world.Showcase.Placed::base).orElse(h);
					v = new double[]{mb.getX() + 24.5, mb.getY() + 10, mb.getZ() + 26.5, 135, 22};
				} else if (i == 9) {
					// Cave à fûts sous la taverne de la capitale.
					var c = placed.stream().filter(p -> p.name().equals("capitale")).findFirst().map(com.carlostm2.rpgmod.world.Showcase.Placed::base).orElse(h);
					v = new double[]{c.getX() - 22.5, c.getY() - 4.4, c.getZ() - 10.5, -90, 6};
				} else if (i >= 7) {
					// Intérieurs des sites : niches de la crypte, chambrée du fort.
					String want = i == 7 ? "CRYPTE" : "FORT";
					var sb = placed.stream().filter(p -> p.name().equals(want)).findFirst().map(com.carlostm2.rpgmod.world.Showcase.Placed::base).orElse(h);
					if (i == 7) v = new double[]{sb.getX() + 0.5, sb.getY() - 11 + 2.4, sb.getZ() - 9 - 0.5, 180, 12};
					else v = new double[]{sb.getX() + 1.5, sb.getY() + 1.7, sb.getZ() + 0.5, -90, 22};
				} else if (i >= 4) {
					var c = placed.stream().filter(p -> p.name().equals("capitale")).findFirst().map(com.carlostm2.rpgmod.world.Showcase.Placed::base).orElse(h);
					var lv = (net.minecraft.server.level.ServerLevel) sp.level();
					if (i == 4) v = new double[]{c.getX() + 0.5, c.getY() + 2.6, c.getZ() - 15.5, 180, 10}; // salle du trône
					else if (i == 5) {
						// Les cinq boss alignés au sud de la capitale, immobiles, face à la caméra.
						var ids = new net.minecraft.world.entity.EntityType<?>[]{com.carlostm2.rpgmod.mob.Monsters.ROI_DES_GOULES, com.carlostm2.rpgmod.mob.Monsters.COLOSSE_DE_LA_FORET,
								com.carlostm2.rpgmod.mob.Monsters.YETI_ALPHA, com.carlostm2.rpgmod.mob.Monsters.GARDIEN_DES_SABLES, com.carlostm2.rpgmod.mob.Monsters.HERAUT_DU_NEANT,
								com.carlostm2.rpgmod.mob.Monsters.GARDIEN_DU_TEMPS, com.carlostm2.rpgmod.mob.Monsters.GARDIEN_DE_L_ESPACE};
						int bz = c.getZ() + 60;
						for (int n = 0; n < ids.length; n++) {
							int bx = c.getX() + (n - 3) * 8;
							lv.getChunk(bx >> 4, bz >> 4);
							int gy = lv.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
							var m = (net.minecraft.world.entity.Mob) ids[n].create(lv, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
							if (m == null) continue;
							m.setPos(bx + 0.5, gy, bz + 0.5);
							m.setNoAi(true);
							m.setYRot(180);
							m.setYHeadRot(180);
							m.setYBodyRot(180);
							lv.addFreshEntity(m);
						}
						int gy = lv.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX(), bz);
						v = new double[]{c.getX() + 0.5, gy + 8, bz - 32.5, 0, 9};
					} else {
						// Une faille de portail (rang S, rouge) à l'est.
						int gx = c.getX() + 70, gz = c.getZ() + 60;
						lv.getChunk(gx >> 4, gz >> 4);
						int gy = lv.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, gx, gz);
						com.carlostm2.rpgmod.dungeon.Gates.create(lv, new net.minecraft.core.BlockPos(gx, gy, gz), 60, com.carlostm2.rpgmod.dungeon.Gates.Rank.S, true);
						v = new double[]{gx - 9.5, gy + 6, gz - 9.5, -45, 25};
					}
				} else if (i == 3) {
					// Façade de la taverne vue de la rue : patine, habillage au pied des murs.
					var c = placed.stream().filter(p -> p.name().equals("capitale")).findFirst().map(com.carlostm2.rpgmod.world.Showcase.Placed::base).orElse(h);
					v = new double[]{c.getX() - 11.5, c.getY() + 3.5, c.getZ() - 1.5, 125, 14};
				} else {
					var c = placed.stream().filter(p -> p.name().equals("capitale")).findFirst().map(com.carlostm2.rpgmod.world.Showcase.Placed::base).orElse(h);
					v = new double[]{c.getX() - 15.5, c.getY() + 2.4, c.getZ() - 8.5, 125, 18};
				}
			} else {
				// Gros plans : pied de la tour, puis sous la coupole du temple.
				var p = placed.get(k == placed.size() ? 2 : 3);
				v = k == placed.size() ? new double[]{p.base().getX() - 9.5, p.base().getY() + 3, p.base().getZ() + 9.5, -135, 5}
						: new double[]{p.base().getX() + 0.5, p.base().getY() + 2, p.base().getZ() + 5.5, 180, -35};
			}
			// Caméra dans le relief (falaise, colline) : on la monte jusqu'à l'air libre, puis on la recule si besoin.
			var lvl = sp.level();
			for (int n = 0; n < 60; n++) {
				var bp = net.minecraft.core.BlockPos.containing(v[0], v[1], v[2]);
				if (lvl.getBlockState(bp).isAir() && lvl.getBlockState(bp.above()).isAir()) break;
				v[1] += 1;
				v[4] += 0.8;
			}
			// Feuillage entre la caméra et la construction : on monte jusqu'à voir par-dessus les arbres.
			if (k < placed.size()) {
				var pb = placed.get(k).base();
				var tgt = new net.minecraft.world.phys.Vec3(pb.getX() + 0.5, pb.getY() + placed.get(k).size() * 0.3, pb.getZ() + 0.5);
				for (int up = 0; up < 6; up++) {
					var cam = new net.minecraft.world.phys.Vec3(v[0], v[1], v[2]);
					int blocked = 0;
					for (double f = 0.05; f < 0.75; f += 0.02) {
						var q = cam.add(tgt.subtract(cam).scale(f));
						if (!lvl.getBlockState(net.minecraft.core.BlockPos.containing(q)).isAir()) blocked++;
					}
					if (blocked <= 2) break;
					v[1] += 5;
					double dx = tgt.x - v[0], dy = tgt.y - v[1], dz = tgt.z - v[2];
					v[4] = -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
				}
			}
			sp.teleportTo((net.minecraft.server.level.ServerLevel) sp.level(), v[0], v[1], v[2], java.util.Set.of(), (float) v[3], (float) v[4], false);
		});
		if (ph == 115) shot(mc, "30_vitrine_" + k);
	}

	/** Donjon, salle (-1 = épreuve 0, -2 = épreuve 1). */
	private static final Object[][] DUNGEON_SHOTS = {
			{"crypte_des_marais", 202}, {"crypte_des_marais", 100}, {"crypte_des_marais", 1}, {"crypte_des_marais", -1}, {"tombeau_des_sables", 2}, {"tombeau_des_sables", -2},
			{"glacier_hurlant", 1}, {"caverne_de_cristal", 2}, {"citadelle_du_neant", 5}, {"ruines_de_la_jungle", -1}, {"mine_abandonnee", 1}, {"sanctuaire_des_quatre_vents", 1}};

	/** Toutes les 50 ticks : (re)lance le donjon si besoin, place la caméra, puis capture. */
	private static void dungeonStep(Minecraft mc, int t) {
		int k = t / 260, ph = t % 260;
		// L'outil de CI quitte le monde dès qu'aucun écran n'est ouvert : on remet l'écran invisible.
		if (mc.gui.screen() == null) mc.gui.setScreen(new HoldScreen());
		String id = (String) DUNGEON_SHOTS[k][0];
		int room = (Integer) DUNGEON_SHOTS[k][1];
		boolean fresh = k == 0 || !id.equals(DUNGEON_SHOTS[k - 1][0]);
		if (ph == 0) server(mc, sp -> {
			sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
			if (fresh) com.carlostm2.rpgmod.dungeon.Dungeons.leave(sp);
		});
		if (ph == 3 && fresh) server(mc, sp -> RpgMod.LOGGER.info("CLIENTTEST donjon {} lancé={}", id, com.carlostm2.rpgmod.dungeon.Dungeons.start(sp, id)));
		if (ph == 150) server(mc, sp -> {
			var inst = com.carlostm2.rpgmod.dungeon.Dungeons.instanceOf(sp);
			if (inst == null) {
				RpgMod.LOGGER.info("CLIENTTEST donjon {} pas prêt", id);
				return;
			}
			double[] v = room >= 200 ? inst.centerView(room - 200) : room >= 100 ? inst.secretView(room - 100) : room >= 0 ? inst.view(room) : inst.trialView(-room - 1);
			if (v == null) return;
			sp.getAbilities().flying = true;
			sp.onUpdateAbilities();
			sp.teleportTo(inst.level(), v[0], v[1], v[2], java.util.Set.of(), (float) v[3], (float) v[4], false);
			for (var m : inst.aliveMobs()) m.setNoAi(true);
		});
		if (ph == 255) shot(mc, "20_" + id + "_" + room);
	}
}
