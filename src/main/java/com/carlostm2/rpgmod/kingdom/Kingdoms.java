package com.carlostm2.rpgmod.kingdom;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.item.Economy;
import com.carlostm2.rpgmod.item.FreeGear;
import com.carlostm2.rpgmod.mob.Champions;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Royaumes : emplacement et construction des capitales, PNJ, réputation (paliers, réductions chez les
 * marchands, anneau royal, titre d'Exalté) et primes du héraut.
 */
public final class Kingdoms {
	public static final AttachmentType<ReputationData> DATA = AttachmentRegistry.create(RpgMod.id("royaumes"), b -> b
			.persistent(ReputationData.CODEC)
			.initializer(() -> ReputationData.EMPTY)
			.copyOnDeath()
			.syncWith(ReputationData.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));
	/** Sur l'Overworld : royaume → position de la capitale. */
	public static final AttachmentType<Map<String, Long>> CAPITALS = AttachmentRegistry.create(RpgMod.id("capitales"), b -> b
			.persistent(com.mojang.serialization.Codec.unboundedMap(com.mojang.serialization.Codec.STRING, com.mojang.serialization.Codec.LONG))
			.initializer(HashMap::new));
	/** Sur l'Overworld : capitales déjà construites. */
	public static final AttachmentType<Map<String, Boolean>> BUILT = AttachmentRegistry.create(RpgMod.id("capitales_construites"), b -> b
			.persistent(com.mojang.serialization.Codec.unboundedMap(com.mojang.serialization.Codec.STRING, com.mojang.serialization.Codec.BOOL))
			.initializer(HashMap::new));

	public static final String NPC_TAG = "rpgmod_pnj";
	/** PNJ chargés, ramenés près de leur poste s'ils s'éloignent. */
	private static final java.util.Set<net.minecraft.world.entity.PathfinderMob> NPCS =
			java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
	/** Rayon des terres d'une capitale (en plus de ses biomes) pour la réputation et les réductions. */
	public static final int CAPITAL_RADIUS = 96;

	private Kingdoms() {
	}

	public static void init() {
		ServerLifecycleEvents.SERVER_STARTED.register(Kingdoms::locate);
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(srv -> {
			job = null;
			NPCS.clear();
		});
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
			if (e instanceof net.minecraft.world.entity.PathfinderMob m && e.entityTags().contains(NPC_TAG)) {
				// Anciens PNJ figés : ils retrouvent leurs mouvements, avec leur poste actuel comme point d'attache.
				if (m.isNoAi() && !e.entityTags().contains(com.carlostm2.rpgmod.event.MysteryMerchant.TAG)) m.setNoAi(false);
				if (home(m) == null) setHome(m, m.blockPosition(), roleOf(m).equals("souverain") ? 3 : roleOf(m).equals("garde") ? 18 : 8);
				NPCS.add(m);
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 40 == 0) leash();
			if (job != null) advanceJob(server.overworld());
			else if (server.getTickCount() % 100 == 0) tryBuild(server.overworld());
			if (server.getTickCount() % 200 == 0) syncCapitals(server);
		});
		// PNJ invulnérables.
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !entity.entityTags().contains(NPC_TAG));
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (!entity.entityTags().contains(NPC_TAG)) return InteractionResult.PASS;
			if (player instanceof ServerPlayer sp && hand == net.minecraft.world.InteractionHand.MAIN_HAND) talk(sp, entity);
			return InteractionResult.SUCCESS;
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (source.getEntity() instanceof ServerPlayer p && entity instanceof Mob m && !entity.entityTags().contains(NPC_TAG)) onKill(p, m);
		});
	}

	// ------------------------------------------------------------------ données

	public static ReputationData data(Player p) {
		return ((AttachmentTarget) p).getAttachedOrElse(DATA, ReputationData.EMPTY);
	}

	static void setData(ServerPlayer p, ReputationData d) {
		((AttachmentTarget) p).setAttached(DATA, d);
	}

	public static Map<String, Long> capitals(ServerLevel ow) {
		return ((AttachmentTarget) ow).getAttachedOrCreate(CAPITALS);
	}

	public static BlockPos capital(ServerLevel ow, Kingdom k) {
		Long l = capitals(ow).get(k.id);
		return l == null ? null : BlockPos.of(l);
	}

	public static Kingdom.Tier tier(Player p, Kingdom k) {
		return Kingdom.Tier.of(data(p).of(k));
	}

	/** Royaume dont on foule les terres ici (biome ou abords de la capitale), ou null. */
	public static Kingdom at(ServerLevel l, BlockPos pos) {
		if (l.dimension() != Level.OVERWORLD) return null;
		for (Kingdom k : Kingdom.values()) {
			BlockPos c = capital(l, k);
			if (c != null && c.distSqr(pos) < (long) CAPITAL_RADIUS * CAPITAL_RADIUS) return k;
		}
		var biome = l.getBiome(pos);
		for (Kingdom k : Kingdom.values()) for (var key : k.biomes) if (biome.is(key)) return k;
		return null;
	}

	/** Réduction chez les marchands, si on est dans une capitale où l'on a bonne réputation. */
	/**
	 * Remise chez les marchands d'une capitale où l'on a bonne réputation. Calculée à partir des données du
	 * joueur (synchronisées) : le menu du client et le serveur trouvent toujours le même prix.
	 */
	public static float discount(Player p) {
		if (p.level().dimension() != Level.OVERWORLD) return 0;
		ReputationData d = data(p);
		for (Kingdom k : Kingdom.values()) {
			Long c = d.capitals().get(k.id);
			if (c != null && BlockPos.of(c).distSqr(p.blockPosition()) < 80 * 80) return Kingdom.Tier.of(d.of(k)).discount;
		}
		return 0;
	}

	public static void addRep(ServerPlayer p, Kingdom k, int amount) {
		ReputationData d = data(p);
		Kingdom.Tier before = Kingdom.Tier.of(d.of(k));
		d = d.add(k, amount);
		setData(p, d);
		Kingdom.Tier after = Kingdom.Tier.of(d.of(k));
		if (after != before) {
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("★ Réputation auprès de " + k.name + " : " + after.label + " !").withStyle(st -> st.withColor(k.color).withBold(true))
					.append(Component.literal(after.discount > 0 ? "  (-" + Math.round(after.discount * 100) + " % chez ses marchands)" : "").withStyle(ChatFormatting.GRAY)));
			p.level().playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.8f, 1.2f);
			if (after == Kingdom.Tier.REVERE) com.carlostm2.rpgmod.net.Ui.say(p, Component.literal(k.ruler + " souhaite te voir dans sa capitale.").withStyle(ChatFormatting.GOLD));
			if (after == Kingdom.Tier.EXALTE) com.carlostm2.rpgmod.title.Titles.count(p, "exalte_" + k.id, 1);
		}
	}

	private static void onKill(ServerPlayer p, Mob m) {
		if (!(p.level() instanceof ServerLevel l)) return;
		Kingdom k = at(l, m.blockPosition());
		if (k == null) return;
		addRep(p, k, Champions.is(m) ? 10 : 1);
		ReputationData d = data(p);
		if (d.bounty().equals(k.id) && d.progress() < d.goal()) {
			d = d.withBounty(d.bounty(), d.progress() + 1, d.goal());
			setData(p, d);
			if (d.progress() >= d.goal()) {
				com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Prime de " + k.name + " remplie ! Retourne voir le héraut de la capitale.").withStyle(ChatFormatting.GREEN));
			} else if (d.progress() % 5 == 0) {
				p.sendOverlayMessage(Component.literal("Prime de " + k.name + " : " + d.progress() + " / " + d.goal()).withStyle(ChatFormatting.YELLOW));
			}
		}
	}

	private static void syncCapitals(MinecraftServer server) {
		Map<String, Long> caps = capitals(server.overworld());
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			ReputationData d = data(p);
			if (!d.capitals().equals(caps)) setData(p, d.withCapitals(caps));
		}
	}

	// ------------------------------------------------------------------ capitales

	/** Au démarrage : trouve un emplacement pour chaque capitale qui n'en a pas encore. */
	static void locate(MinecraftServer server) {
		ServerLevel ow = server.overworld();
		Map<String, Long> caps = capitals(ow);
		if (caps.size() == Kingdom.values().length) return;
		BlockPos spawn = ow.getRespawnData().pos();
		Map<String, Long> out = new HashMap<>(caps);
		for (Kingdom k : Kingdom.values()) {
			if (out.containsKey(k.id)) continue;
			double a = Math.toRadians(k.angle);
			BlockPos guess = spawn.offset((int) (Math.cos(a) * k.distance), 0, (int) (Math.sin(a) * k.distance));
			BlockPos found = guess;
			try {
				var res = ow.findClosestBiome3d(h -> isOf(h, k), guess.atY(64), 1200, 48, 64);
				if (res != null) found = res.getFirst();
			} catch (RuntimeException ex) {
				RpgMod.LOGGER.warn("Capitale de {} : recherche du biome impossible ({})", k.name, ex.toString());
			}
			out.put(k.id, found.atY(64).asLong());
			RpgMod.LOGGER.info("Capitale de {} placée en {} {}", k.name, found.getX(), found.getZ());
		}
		((AttachmentTarget) ow).setAttached(CAPITALS, out);
	}

	private static boolean isOf(net.minecraft.core.Holder<Biome> h, Kingdom k) {
		for (var key : k.biomes) if (h.is(key)) return true;
		return false;
	}

	/** Construit une capitale dès qu'un joueur en approche et que ses chunks sont chargés. */
	static void tryBuild(ServerLevel ow) {
		Map<String, Boolean> built = ((AttachmentTarget) ow).getAttachedOrCreate(BUILT);
		for (Kingdom k : Kingdom.values()) {
			// « v3_ » : version actuelle des capitales. Une ancienne capitale est reconstruite au même endroit.
			if (built.getOrDefault("v3_" + k.id, false)) {
				// capitale déjà bâtie (monde plus ancien) : sa merveille arrive à la prochaine visite
				BlockPos cc = capital(ow, k);
				if (cc != null && !built.getOrDefault("faubourg_" + k.id, false) && Landmarks.name(k) != null)
					for (ServerPlayer p : ow.players()) if (p.blockPosition().distSqr(cc.atY(p.getBlockY())) < 160 * 160) {
						buildWonder(ow, k, cc);
						com.carlostm2.rpgmod.event.Discoveries.register(ow, "capitale_" + k.id, cc);
						return;
					}
				continue;
			}
			BlockPos c = capital(ow, k);
			if (c == null) continue;
			boolean near = false;
			for (ServerPlayer p : ow.players()) if (p.blockPosition().distSqr(c.atY(p.getBlockY())) < 160 * 160) near = true;
			if (!near) continue;
			int r = Capital.HALF + 2;
			if (!ow.hasChunk((c.getX() - r) >> 4, (c.getZ() - r) >> 4) || !ow.hasChunk((c.getX() + r) >> 4, (c.getZ() + r) >> 4)
					|| !ow.hasChunk((c.getX() - r) >> 4, (c.getZ() + r) >> 4) || !ow.hasChunk((c.getX() + r) >> 4, (c.getZ() - r) >> 4)) continue;
			boolean rebuild = built.getOrDefault(k.id, false);
			// Terrain où des joueurs ont déjà passé du temps : on ne rase rien, la capitale est déplacée plus loin.
			if (!rebuild && Capital.occupied(ow, c, 20L * 60 * 2)) {
				double a = Math.toRadians(k.angle);
				BlockPos moved = c.offset((int) (Math.cos(a) * 140), 0, (int) (Math.sin(a) * 140));
				Map<String, Long> caps = new HashMap<>(capitals(ow));
				caps.put(k.id, moved.asLong());
				((AttachmentTarget) ow).setAttached(CAPITALS, caps);
				RpgMod.LOGGER.info("Capitale de {} : terrain déjà occupé par des joueurs en {}, déplacée en {}", k.name, c, moved);
				return;
			}
			if (rebuild) {
				for (var e : ow.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new net.minecraft.world.phys.AABB(c).inflate(45, 40, 45),
						e -> e.entityTags().contains("rpgmod_royaume_" + k.id))) e.discard();
			}
			job = Capital.plan(ow, c, k);
			return;
		}
	}

	/** Bâtit la merveille d'un royaume à côté de sa capitale, et l'inscrit (carnet, état). */
	public static void buildWonder(ServerLevel ow, Kingdom k, BlockPos capital) {
		Map<String, Boolean> was = ((AttachmentTarget) ow).getAttachedOrCreate(BUILT);
		BlockPos w = was.getOrDefault("merveille_" + k.id, false) ? null : Landmarks.build(ow, k, capital);
		if (Landmarks.name(k) != null && !was.getOrDefault("faubourg_" + k.id, false)) {
			Suburbs.build(ow, k, capital);
			Growth.grow(ow, k, capital, 3);
		}
		Map<String, Boolean> nb = new HashMap<>(was);
		nb.put("merveille_" + k.id, true);
		nb.put("faubourg_" + k.id, true);
		((AttachmentTarget) ow).setAttached(BUILT, nb);
		if (w != null) {
			com.carlostm2.rpgmod.event.Discoveries.register(ow, "merveille_" + k.id, w);
			RpgMod.LOGGER.info("Merveille de {} bâtie en {}", k.name, w);
		}
	}

	/** Chantier de capitale en cours : une étape par tick, tant que ses chunks restent chargés. */
	private static Capital.Job job;

	private static void advanceJob(ServerLevel ow) {
		if (job == null) return;
		BlockPos c = job.center;
		int r = Capital.HALF + 3;
		if (!ow.hasChunk((c.getX() - r) >> 4, (c.getZ() - r) >> 4) || !ow.hasChunk((c.getX() + r) >> 4, (c.getZ() + r) >> 4)
				|| !ow.hasChunk((c.getX() - r) >> 4, (c.getZ() + r) >> 4) || !ow.hasChunk((c.getX() + r) >> 4, (c.getZ() - r) >> 4)) return;
		if (job.step()) return;
		Kingdom k = job.kingdom;
		BlockPos at = job.center;
		job = null;
		Map<String, Boolean> nb = new HashMap<>(((AttachmentTarget) ow).getAttachedOrCreate(BUILT));
		nb.put(k.id, true);
		nb.put("v3_" + k.id, true);
		((AttachmentTarget) ow).setAttached(BUILT, nb);
		Map<String, Long> caps = new HashMap<>(capitals(ow));
		caps.put(k.id, at.asLong());
		((AttachmentTarget) ow).setAttached(CAPITALS, caps);
		buildWonder(ow, k, at);
		com.carlostm2.rpgmod.event.Discoveries.register(ow, "capitale_" + k.id, at);
		for (ServerPlayer p : ow.players()) if (p.blockPosition().distSqr(at) < 300 * 300) {
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Tu aperçois les remparts de " + k.name + ", capitale des " + k.people + ".")
					.withStyle(st -> st.withColor(k.color).withItalic(true)));
		}
	}

	// ------------------------------------------------------------------ dialogues

	private static MutableComponent says(Entity npc, String text) {
		return Component.literal("[").withStyle(ChatFormatting.DARK_GRAY)
				.append(npc.getDisplayName().copy())
				.append(Component.literal("] ").withStyle(ChatFormatting.DARK_GRAY))
				.append(Component.literal(text).withStyle(ChatFormatting.WHITE));
	}

	static Kingdom kingdomOf(Entity npc) {
		for (String t : npc.entityTags()) if (t.startsWith("rpgmod_royaume_")) return Kingdom.byId(t.substring(15));
		return null;
	}

	static String roleOf(Entity npc) {
		for (String t : npc.entityTags()) if (t.startsWith("rpgmod_role_")) return t.substring(12);
		return "";
	}

	static void talk(ServerPlayer p, Entity npc) {
		if (npc.entityTags().contains(com.carlostm2.rpgmod.event.MysteryMerchant.TAG)) {
			com.carlostm2.rpgmod.event.MysteryMerchant.talk(p, npc);
			return;
		}
		Kingdom k = kingdomOf(npc);
		if (k == null) return;
		ReputationData d = data(p);
		Kingdom.Tier tier = Kingdom.Tier.of(d.of(k));
		npc.level().playSound(null, npc.blockPosition(), SoundEvents.VILLAGER_AMBIENT, SoundSource.NEUTRAL, 1f, k.scale < 0.9 ? 1.4f : k.scale > 1.1 ? 0.7f : 1f);
		switch (roleOf(npc)) {
			case "souverain" -> {
				com.carlostm2.rpgmod.net.Ui.say(p, says(npc, k.lore));
				Kingdom.Tier next = tier.next();
				com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Ta réputation : " + tier.label + " (" + d.of(k) + (next != null ? " / " + next.min : "") + ")")
						.withStyle(st -> st.withColor(k.color)));
				String key = "anneau_" + k.id;
				if (tier.ordinal() >= Kingdom.Tier.REVERE.ordinal() && !d.claimed().getOrDefault(key, false)) {
					var u = FreeGear.byId("royal_" + k.id);
					if (u != null) {
						ItemStack ring = FreeGear.unique(u);
						if (!p.getInventory().add(ring)) p.spawnAtLocation((ServerLevel) p.level(), ring);
						setData(p, d.claim(key));
						com.carlostm2.rpgmod.net.Ui.say(p, says(npc, "Tu as gagné la confiance de mon peuple. Porte ceci, et qu'on sache qui tu sers.")
								.append(Component.literal("  → ").withStyle(ChatFormatting.GRAY)).append(ring.getHoverName()));
					}
				} else if (tier.ordinal() < Kingdom.Tier.AMI.ordinal()) {
					com.carlostm2.rpgmod.net.Ui.say(p, says(npc, "Je ne te connais pas encore. Chasse les monstres sur nos terres et accepte les primes de mon héraut."));
				}
			}
			case "heraut" -> bounty(p, npc, k);
			case "marchand" -> com.carlostm2.rpgmod.net.Ui.say(p, says(npc, "Ouvre ton menu, onglet Marchand." + (tier.discount > 0
					? " Pour un ami de " + k.name + ", c'est " + Math.round(tier.discount * 100) + " % de moins." : " Les amis du royaume paient moins cher.")));
			case "forgeron" -> com.carlostm2.rpgmod.net.Ui.say(p, says(npc, List.of(
					"Les matériaux des monstres de ta zone font les meilleures pièces. Onglet Métiers du menu.",
					"Une panoplie complète vaut mieux que dix pièces dépareillées.",
					"Les champions lâchent plus que les autres. Méfie-toi des explosifs.").get(p.getRandom().nextInt(3))));
			case "aubergiste" -> com.carlostm2.rpgmod.quest.QuestGivers.open(p, npc, rumor(p, k));
			case "garde" -> com.carlostm2.rpgmod.net.Ui.say(p, says(npc, "Circule, Éveillé. Et si tu vois un portail rouge, préviens tout le monde."));
			case "banquier" -> com.carlostm2.rpgmod.net.Ui.say(p, says(npc, "Ton or est en sûreté chez nous. Clic droit : ton coffre. Accroupi : le coffre de guilde."));
			default -> com.carlostm2.rpgmod.net.Ui.say(p, says(npc, List.of("Belle journée, n'est-ce pas ?", "On dit que les portails s'ouvrent plus souvent ces temps-ci.",
					"Le souverain reçoit au palais, au nord de la place.", "Ne t'éloigne pas trop de la route la nuit.").get(p.getRandom().nextInt(4))));
		}
	}

	/** L'aubergiste donne des rumeurs : souvent l'emplacement d'une autre capitale. */
	private static String rumor(ServerPlayer p, Kingdom here) {
		ServerLevel ow = (ServerLevel) p.level();
		Kingdom[] ks = Kingdom.values();
		Kingdom other = ks[p.getRandom().nextInt(ks.length)];
		BlockPos c = capital(ow, other);
		if (other != here && c != null && p.getRandom().nextFloat() < 0.7f) {
			return "Des marchands reviennent de " + other.name + ", chez les " + other.people + ". Ils disent que c'est vers " + c.getX() + " " + c.getZ() + ".";
		}
		return List.of("Un portail rouge s'est ouvert la semaine dernière. Personne ne l'a fermé à temps… on a perdu une ferme.",
				"Il paraît que des raids s'organisent pour abattre le Héraut du Néant.",
				"Les bâtiments en ruine cachent parfois des coffres. Les brigands les pillent avant toi.",
				"Les monstres qui brillent bizarrement sont des champions. Ils rapportent gros.").get(p.getRandom().nextInt(4));
	}

	private static void bounty(ServerPlayer p, Entity npc, Kingdom k) {
		ReputationData d = data(p);
		int lvl = RpgAttachments.get(p).level();
		if (d.bounty().equals(k.id)) {
			if (d.progress() >= d.goal()) {
				int coins = 200 + lvl * lvl * 3;
				Economy.give(p, coins);
				com.carlostm2.rpgmod.rpg.Progression.addXp(p, com.carlostm2.rpgmod.rpg.Progression.xpToNext(Math.max(1, lvl)) / 4);
				setData(p, d.withBounty("", 0, 0));
				addRep(p, k, 150);
				com.carlostm2.rpgmod.title.Titles.count(p, "primes", 1);
				com.carlostm2.rpgmod.net.Ui.say(p, says(npc, "Beau travail. Voici ta récompense : " + Economy.format(coins) + ", et la gratitude de " + k.name + " (+150)."));
			} else {
				com.carlostm2.rpgmod.net.Ui.say(p, says(npc, "Ta prime n'est pas finie : " + d.progress() + " / " + d.goal() + " monstres sur nos terres."));
			}
			return;
		}
		if (!d.bounty().isEmpty() && d.progress() < d.goal()) {
			Kingdom o = Kingdom.byId(d.bounty());
			com.carlostm2.rpgmod.net.Ui.say(p, says(npc, "Tu travailles déjà pour " + (o == null ? "un autre royaume" : o.name) + ". Reviens quand tu auras fini."));
			return;
		}
		int goal = 15 + p.getRandom().nextInt(11);
		setData(p, d.withBounty(k.id, 0, goal));
		com.carlostm2.rpgmod.net.Ui.say(p, says(npc, "Prime du royaume : abats " + goal + " monstres sur les terres de " + k.name
				+ " (les biomes du royaume ou les abords de la capitale), puis reviens me voir."));
	}

	/** Point d'attache d'un PNJ : il se promène autour, dans ce rayon. */
	public static void setHome(net.minecraft.world.entity.LivingEntity e, BlockPos p, int radius) {
		for (String t : new java.util.ArrayList<>(e.entityTags())) if (t.startsWith("rpgmod_poste_")) e.removeTag(t);
		e.addTag("rpgmod_poste_" + p.getX() + "_" + p.getY() + "_" + p.getZ() + "_" + radius);
		if (e instanceof net.minecraft.world.entity.PathfinderMob m) NPCS.add(m);
	}

	/** {x, y, z, rayon} ou null. */
	static int[] home(Entity e) {
		for (String t : e.entityTags()) {
			if (!t.startsWith("rpgmod_poste_")) continue;
			String[] p = t.substring(13).split("_");
			try {
				return new int[]{Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3])};
			} catch (RuntimeException ex) {
				return null;
			}
		}
		return null;
	}

	/** Ramène vers leur poste les PNJ qui s'en éloignent (en marchant, ou par téléportation s'ils sont trop loin). */
	private static void leash() {
		for (var m : new java.util.ArrayList<>(NPCS)) {
			if (m.isRemoved() || !m.isAlive()) {
				NPCS.remove(m);
				continue;
			}
			int[] h = home(m);
			if (h == null) continue;
			double dx = m.getX() - h[0] - 0.5, dz = m.getZ() - h[2] - 0.5, dy = m.getY() - h[1];
			double d2 = dx * dx + dz * dz;
			if (d2 > (h[3] + 16) * (h[3] + 16) || Math.abs(dy) > 12) {
				m.teleportTo(h[0] + 0.5, h[1], h[2] + 0.5);
				m.getNavigation().stop();
			} else if (d2 > h[3] * h[3]) {
				m.getNavigation().moveTo(h[0] + 0.5, h[1], h[2] + 0.5, 0.6);
			}
		}
	}

	/** Les PNJ d'une capitale, par rôle (pour la construction et les tests). */
	public static void tagNpc(LivingEntity e, Kingdom k, String role) {
		e.addTag(NPC_TAG);
		e.addTag("rpgmod_royaume_" + k.id);
		e.addTag("rpgmod_role_" + role);
	}
}
