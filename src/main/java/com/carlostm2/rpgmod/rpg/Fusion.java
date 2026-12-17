package com.carlostm2.rpgmod.rpg;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import com.carlostm2.rpgmod.RpgMod;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

/**
 * Éléments cachés (Temps, Espace), obtenus en battant leur boss caché, et fusions d'éléments au niveau 100 :
 * <ul>
 * <li>Vide = lumière + ombre (coûte 12 cristaux élémentaires) ;</li>
 * <li>Éternité = lumière + Temps ;</li>
 * <li>Abîme = ombre + Espace, unique sur le serveur (premier arrivé, premier servi, jamais libéré).</li>
 * </ul>
 * Une fusion renforce l'élément du joueur (+15 % de dégâts élémentaires) et ouvre certains Éveils cachés.
 */
public final class Fusion {
	public static final int LEVEL = 100;

	public enum Hidden {
		TEMPS("temps", "Temps", 0xE8C766), ESPACE("espace", "Espace", 0x5A7BFF);
		public final String id, displayName;
		public final int color;

		Hidden(String id, String n, int c) {
			this.id = id;
			displayName = n;
			color = c;
		}
	}

	public enum Kind {
		VIDE("vide", "Vide", 0xB070FF, Element.LUMIERE, Element.OMBRE, null, "Lumière + ombre (tes deux éléments), 12 cristaux élémentaires"),
		ETERNITE("eternite", "Éternité", 0xFFE9A8, Element.LUMIERE, null, Hidden.TEMPS, "Lumière + Temps (vaincre le Gardien du Temps)"),
		ABIME("abime", "Abîme", 0x2B1747, Element.OMBRE, null, Hidden.ESPACE, "Ombre + Espace (vaincre le Gardien de l'Espace) — unique sur le serveur");
		public final String id, displayName, recipe;
		public final int color;
		final Element a, b;
		final Hidden hidden;

		Kind(String id, String n, int c, Element a, Element b, Hidden h, String recipe) {
			this.id = id;
			displayName = n;
			color = c;
			this.a = a;
			this.b = b;
			hidden = h;
			this.recipe = recipe;
		}

		public static Optional<Kind> byId(String id) {
			for (Kind k : values()) if (k.id.equals(id)) return Optional.of(k);
			return Optional.empty();
		}
	}

	/** Éléments cachés débloqués, séparés par des virgules. */
	public static final AttachmentType<String> HIDDEN = AttachmentRegistry.create(RpgMod.id("elements_caches"), b -> b
			.persistent(com.mojang.serialization.Codec.STRING).initializer(() -> "").copyOnDeath()
			.syncWith(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8, AttachmentSyncPredicate.targetOnly()));
	/** Fusion du joueur ("" = aucune). */
	public static final AttachmentType<String> FUSION = AttachmentRegistry.create(RpgMod.id("fusion"), b -> b
			.persistent(com.mojang.serialization.Codec.STRING).initializer(() -> "").copyOnDeath()
			.syncWith(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8, AttachmentSyncPredicate.targetOnly()));
	/** Sur l'Overworld : nom du détenteur de l'Abîme. */
	public static final AttachmentType<String> ABYSS_OWNER = AttachmentRegistry.create(RpgMod.id("abime_detenteur"), b -> b
			.persistent(com.mojang.serialization.Codec.STRING).initializer(() -> ""));

	private Fusion() {
	}

	public static void init() {
		RUNE_DU_TEMPS = regRune("rune_du_temps", Hidden.TEMPS);
		RUNE_DE_L_ESPACE = regRune("rune_de_l_espace", Hidden.ESPACE);
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(Fusion::tick);
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.register((e, src) -> onBossDeath(e));
	}

	public static Set<Hidden> hidden(net.minecraft.world.entity.player.Player p) {
		Set<Hidden> out = new HashSet<>();
		for (String s : ((AttachmentTarget) p).getAttachedOrElse(HIDDEN, "").split(","))
			for (Hidden h : Hidden.values()) if (h.id.equals(s)) out.add(h);
		return out;
	}

	public static boolean has(net.minecraft.world.entity.player.Player p, Hidden h) {
		return hidden(p).contains(h);
	}

	/**
	 * Le 2e emplacement d'élément est partagé : un 2e élément choisi OU un élément caché (Temps, Espace). Il est libre
	 * quand aucun des deux n'y est.
	 */
	public static boolean slot2Free(net.minecraft.world.entity.player.Player p) {
		return RpgAttachments.element2(p).isEmpty() && hidden(p).isEmpty();
	}

	public static Item RUNE_DU_TEMPS, RUNE_DE_L_ESPACE;

	public static Item rune(Hidden h) {
		return h == Hidden.TEMPS ? RUNE_DU_TEMPS : RUNE_DE_L_ESPACE;
	}

	/** Rune d'élément caché : la poser dans le 2e emplacement d'élément quand il est libre. */
	public static class HiddenRune extends Item {
		final Hidden h;

		public HiddenRune(Properties p, Hidden h) {
			super(p);
			this.h = h;
		}

		@Override
		public net.minecraft.world.InteractionResult use(Level level, net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand) {
			if (!(player instanceof ServerPlayer p)) return net.minecraft.world.InteractionResult.SUCCESS;
			if (has(p, h)) {
				p.sendOverlayMessage(Component.literal("Tu possèdes déjà l'élément " + h.displayName + ".").withStyle(ChatFormatting.RED));
				return net.minecraft.world.InteractionResult.FAIL;
			}
			if (RpgAttachments.element(p).isEmpty() || RpgAttachments.get(p).level() < Element.SECOND_LEVEL) {
				p.sendOverlayMessage(Component.literal("Il faut un élément principal et le niveau 150 pour ouvrir le 2e emplacement.").withStyle(ChatFormatting.RED));
				return net.minecraft.world.InteractionResult.FAIL;
			}
			if (!slot2Free(p)) {
				p.sendOverlayMessage(Component.literal("Ton 2e emplacement d'élément est pris : vide-le avec une Pierre de réharmonisation (accroupi).")
						.withStyle(ChatFormatting.RED));
				return net.minecraft.world.InteractionResult.FAIL;
			}
			player.getItemInHand(hand).shrink(1);
			unlock(p, h);
			((ServerLevel) level).sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 50, 0.5, 0.8, 0.5, 0.1);
			return net.minecraft.world.InteractionResult.SUCCESS;
		}
	}

	private static Item regRune(String id, Hidden h) {
		var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ITEM, RpgMod.id(id));
		return net.minecraft.core.Registry.register(net.minecraft.core.registries.BuiltInRegistries.ITEM, key,
				new HiddenRune(new Item.Properties().setId(key).stacksTo(1)
						.component(net.minecraft.core.component.DataComponents.TOOLTIP_STYLE, com.carlostm2.rpgmod.item.ItemRarity.MYTHIQUE.tooltipStyle()), h));
	}

	/** Vide le 2e emplacement ; l'élément caché qui s'y trouvait revient sous forme de rune. */
	public static void clearSlot2(ServerPlayer p) {
		for (Hidden h : hidden(p)) {
			ItemStack r = new ItemStack(rune(h));
			if (!p.getInventory().add(r)) p.spawnAtLocation((ServerLevel) p.level(), r);
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("L'élément " + h.displayName + " se replie dans une rune : réutilise-la quand tu veux.").withStyle(ChatFormatting.LIGHT_PURPLE));
		}
		((AttachmentTarget) p).setAttached(HIDDEN, "");
		RpgAttachments.setElement2(p, null);
		Optional<Kind> f = fusion(p);
		if (f.isPresent() && f.get() != Kind.ABIME) ((AttachmentTarget) p).setAttached(FUSION, "");
	}

	/** Boss caché vaincu : l'élément va dans le 2e emplacement s'il est libre, sinon le joueur reçoit sa rune. */
	static void reward(ServerPlayer p, Hidden h) {
		if (has(p, h)) return;
		if (slot2Free(p) && RpgAttachments.element(p).isPresent() && RpgAttachments.get(p).level() >= Element.SECOND_LEVEL) {
			unlock(p, h);
			return;
		}
		ItemStack r = new ItemStack(rune(h));
		if (!p.getInventory().add(r)) p.spawnAtLocation((ServerLevel) p.level(), r);
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✦ Tu obtiens la ").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)
				.append(Component.literal(r.getHoverName().getString()).withStyle(st -> st.withColor(h.color)))
				.append(Component.literal(" : ton 2e emplacement d'élément n'est pas libre (ou pas encore ouvert au niveau 150). Utilise la rune quand il le sera.")
						.withStyle(ChatFormatting.GRAY)));
	}

	public static void rewardForTest(ServerPlayer p, Hidden h) {
		reward(p, h);
	}

	static void unlock(ServerPlayer p, Hidden h) {
		if (has(p, h)) return;
		((AttachmentTarget) p).setAttached(HIDDEN, h.id);
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✦ Élément caché débloqué : ").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)
				.append(Component.literal(h.displayName).withStyle(st -> st.withColor(h.color))));
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal(h == Hidden.TEMPS
				? "Il occupe ton 2e emplacement d'élément. Avec la lumière : fusion Éternité. Voleur + foudre : Éveil caché du Chronomancien."
				: "Il occupe ton 2e emplacement d'élément. Avec l'ombre : fusion Abîme (une seule sur tout le serveur).").withStyle(ChatFormatting.GRAY));
		com.carlostm2.rpgmod.title.Titles.count(p, "element_" + h.id, 1);
		Ascension.checkHidden(p);
	}

	public static Optional<Kind> fusion(net.minecraft.world.entity.player.Player p) {
		return Kind.byId(((AttachmentTarget) p).getAttachedOrElse(FUSION, ""));
	}

	/** Fusions possibles maintenant (élément, éléments cachés, niveau). */
	public static java.util.List<Kind> available(ServerPlayer p) {
		java.util.List<Kind> out = new java.util.ArrayList<>();
		Element e = RpgAttachments.element(p).orElse(null);
		if (e == null || RpgAttachments.get(p).level() < LEVEL || fusion(p).isPresent()) return out;
		for (Kind k : Kind.values()) {
			boolean base = k.b != null ? RpgAttachments.hasElement(p, k.a) && RpgAttachments.hasElement(p, k.b) : RpgAttachments.hasElement(p, k.a);
			if (!base) continue;
			if (k.hidden != null && !has(p, k.hidden)) continue;
			out.add(k);
		}
		return out;
	}

	/** Message cliquable des fusions possibles. */
	public static void offer(ServerPlayer p) {
		var list = available(p);
		if (list.isEmpty()) return;
		MutableComponent line = Component.literal("✦ Fusion d'éléments possible : ").withStyle(ChatFormatting.LIGHT_PURPLE);
		for (Kind k : list)
			line.append(Component.literal("[" + k.displayName + "] ").withStyle(st -> st.withColor(k.color | 0x202020)
					.withClickEvent(new ClickEvent.RunCommand("/rpg fusion " + k.id))
					.withHoverEvent(new HoverEvent.ShowText(Component.literal(k.recipe)))));
		com.carlostm2.rpgmod.net.Ui.say(p, line);
	}

	/** /rpg fusion &lt;id&gt;. */
	public static void fuse(ServerPlayer p, String id) {
		Kind k = Kind.byId(id).orElse(null);
		if (k == null || !available(p).contains(k)) {
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Cette fusion n'est pas possible pour toi (niveau 100, bon élément, élément caché).").withStyle(ChatFormatting.RED));
			return;
		}
		MinecraftServer srv = p.level().getServer();
		ServerLevel ow = srv.overworld();
		if (k == Kind.ABIME) {
			String owner = ((AttachmentTarget) ow).getAttachedOrElse(ABYSS_OWNER, "");
			if (!owner.isEmpty()) {
				com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("L'Abîme appartient déjà à " + owner + ". Il n'y en a qu'un sur le serveur.").withStyle(ChatFormatting.DARK_PURPLE));
				return;
			}
		}
		if (k == Kind.VIDE) {
			var crystal = com.carlostm2.rpgmod.item.Materials.item(com.carlostm2.rpgmod.item.Material.CRISTAL_ELEMENTAIRE);
			int have = com.carlostm2.rpgmod.prof.Crafting.count(p, crystal);
			if (have < 12) {
				com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Il faut 12 cristaux élémentaires (tu en as " + have + ").").withStyle(ChatFormatting.RED));
				return;
			}
			int left = 12;
			var inv = p.getInventory();
			for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
				var st = inv.getItem(i);
				if (!st.is(crystal)) continue;
				int take = Math.min(left, st.getCount());
				st.shrink(take);
				left -= take;
			}
		}
		if (k == Kind.ABIME) ((AttachmentTarget) ow).setAttached(ABYSS_OWNER, p.getName().getString());
		((AttachmentTarget) p).setAttached(FUSION, k.id);
		Component msg = Component.literal("✦ FUSION ✦ " + p.getName().getString() + " maîtrise désormais l'élément ").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)
				.append(Component.literal(k.displayName).withStyle(st -> st.withColor(k.color | 0x202020)));
		for (ServerPlayer o : srv.getPlayerList().getPlayers()) com.carlostm2.rpgmod.net.Ui.say(o, msg);
		((ServerLevel) p.level()).sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 150, 0.7, 1.4, 0.7, 0.2);
		com.carlostm2.rpgmod.title.Titles.count(p, "fusion_" + k.id, 1);
		Ascension.checkHidden(p);
	}

	/** Bonus de dégâts élémentaires d'une fusion. */
	public static float damageMult(ServerPlayer p) {
		return fusion(p).isPresent() ? 1.15f : 1f;
	}

	// ------------------------------------------------------------------ apparitions des boss cachés

	private static void tick(MinecraftServer srv) {
		if (srv.getTickCount() % 1200 != 0) return; // une fois par minute
		for (ServerPlayer p : srv.getPlayerList().getPlayers()) {
			int lvl = RpgAttachments.get(p).level();
			ServerLevel l = (ServerLevel) p.level();
			if (bossNear(l, p)) continue;
			// Gardien du Temps : la nuit dans l'Overworld, 1 chance sur 45 par minute (≈ une nuit sur quatre), niveau 100+.
			if (l.dimension() == Level.OVERWORLD && lvl >= 100 && !has(p, Hidden.TEMPS) && l.isDarkOutside() && p.getRandom().nextInt(45) == 0)
				spawn(l, p, com.carlostm2.rpgmod.mob.Monsters.GARDIEN_DU_TEMPS, Math.max(110, lvl), "Les aiguilles s'arrêtent… le Gardien du Temps apparaît !");
			// Gardien de l'Espace : dans l'End, niveau 150+, 1 chance sur 40 par minute.
			if (l.dimension() == Level.END && lvl >= 150 && !has(p, Hidden.ESPACE) && p.getRandom().nextInt(40) == 0)
				spawn(l, p, com.carlostm2.rpgmod.mob.Monsters.GARDIEN_DE_L_ESPACE, Math.max(160, lvl), "Les étoiles se tordent… le Gardien de l'Espace apparaît !");
			// Souverain des Braises (Nether, niveau 100+) et Archonte du Vide (End, niveau 150+) : 1 chance sur 40 par minute.
			else if (l.dimension() == Level.NETHER && lvl >= 100 && p.getRandom().nextInt(40) == 0)
				spawn(l, p, com.carlostm2.rpgmod.mob.Monsters.SOUVERAIN_DES_BRAISES, Math.max(120, Math.min(140, lvl)), "La lave gronde… le Souverain des Braises s'éveille !");
			else if (l.dimension() == Level.END && lvl >= 150 && p.getRandom().nextInt(40) == 0)
				spawn(l, p, com.carlostm2.rpgmod.mob.Monsters.ARCHONTE_DU_VIDE, Math.max(175, lvl), "Le vide s'ouvre… l'Archonte du Vide descend !");
		}
	}

	private static boolean bossNear(ServerLevel l, ServerPlayer p) {
		return !l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(96),
				m -> m.getType() == com.carlostm2.rpgmod.mob.Monsters.GARDIEN_DU_TEMPS || m.getType() == com.carlostm2.rpgmod.mob.Monsters.GARDIEN_DE_L_ESPACE
						|| m.getType() == com.carlostm2.rpgmod.mob.Monsters.SOUVERAIN_DES_BRAISES || m.getType() == com.carlostm2.rpgmod.mob.Monsters.ARCHONTE_DU_VIDE).isEmpty();
	}

	public static Mob spawn(ServerLevel l, ServerPlayer near, net.minecraft.world.entity.EntityType<? extends Mob> type, int level, String announce) {
		double a = near.getRandom().nextDouble() * Math.PI * 2;
		int x = (int) (near.getX() + Math.cos(a) * 12), z = (int) (near.getZ() + Math.sin(a) * 12);
		l.getChunk(x >> 4, z >> 4);
		int y = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		if (y <= l.getMinY() + 1) y = (int) near.getY();
		Mob b = type.create(l, net.minecraft.world.entity.EntitySpawnReason.EVENT);
		if (b == null) return null;
		b.setPos(x + 0.5, y, z + 0.5);
		((AttachmentTarget) b).setAttached(com.carlostm2.rpgmod.world.MobLevels.LEVEL, Math.min(Progression.MAX_LEVEL, level));
		com.carlostm2.rpgmod.world.MobLevels.apply(b, Math.min(Progression.MAX_LEVEL, level));
		b.setHealth(b.getMaxHealth());
		b.addTag("rpgmod_boss_cache");
		l.addFreshEntity(b);
		for (ServerPlayer o : l.players())
			if (o.distanceToSqr(b) < 96 * 96) com.carlostm2.rpgmod.net.Ui.say(o, Component.literal("✦ " + announce).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
		return b;
	}

	/** Boss caché vaincu : élément caché pour tous les joueurs à 40 blocs. */
	private static void onBossDeath(LivingEntity e) {
		if (!(e.level() instanceof ServerLevel l)) return;
		Hidden h = e.getType() == com.carlostm2.rpgmod.mob.Monsters.GARDIEN_DU_TEMPS ? Hidden.TEMPS
				: e.getType() == com.carlostm2.rpgmod.mob.Monsters.GARDIEN_DE_L_ESPACE ? Hidden.ESPACE : null;
		if (h == null) return;
		for (ServerPlayer p : l.players()) if (p.distanceToSqr(e) < 40 * 40 && p.isAlive()) reward(p, h);
	}

	/** Pour /rpg ascension. */
	public static String summary(ServerPlayer p) {
		StringBuilder s = new StringBuilder();
		for (Hidden h : hidden(p)) s.append(s.length() == 0 ? "" : ", ").append(h.displayName);
		return "Éléments cachés : " + (s.length() == 0 ? "aucun" : s) + " · Fusion : " + fusion(p).map(k -> k.displayName).orElse("aucune");
	}
}
