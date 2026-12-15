package com.carlostm2.rpgmod.rpg;

import java.util.ArrayList;
import java.util.List;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.item.ItemRarity;
import com.carlostm2.rpgmod.item.RpgItems;
import com.carlostm2.rpgmod.item.WeaponKind;
import com.carlostm2.rpgmod.prof.Profession;
import com.carlostm2.rpgmod.prof.Professions;
import com.carlostm2.rpgmod.spell.Effects;
import com.carlostm2.rpgmod.spell.Fx;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.AnvilBlock;

/**
 * Myriade : classe personnelle, unique sur le serveur. On la débloque en refusant tous les éléments au niveau 50
 * (Forgeron 30 et les 7 fragments élémentaires essayés), puis par une quête : 4 Éclats de forme (champions et boss),
 * forgés à l'enclume en Noyau de Myriade. Le joueur change totalement de classe et reçoit son arme à 4 formes, qui
 * grandit avec lui. Passif « Mille Techniques » : +8 % de dégâts par forme différente utilisée (6 s, ×4) ; 4 formes
 * en 15 s = état Myriade (prochain sort sans recharge), recharge 30 s.
 */
public final class Myriade {
	public static final String WEAPON_NAME = "Arme de Myriade";
	public static final int SPELL_CAP = 60, ECLATS = 4, FORGERON_LEVEL = 30;
	public static final List<Element> BASE = List.of(Element.FEU, Element.EAU, Element.VENT, Element.TERRE, Element.FOUDRE, Element.LUMIERE, Element.OMBRE);
	public static final List<WeaponKind> DEFAULT_FORMS = List.of(WeaponKind.EPEE, WeaponKind.LANCE, WeaponKind.FAUX, WeaponKind.BATON_MAGE);

	/** 1 = joueur Myriade. */
	public static final AttachmentType<Boolean> IS = AttachmentRegistry.create(RpgMod.id("myriade"),
			b -> b.persistent(Codec.BOOL).initializer(() -> false).copyOnDeath());
	/** Étape de la quête (0 = aucune, 1 = éclats, 2 = forge). */
	public static final AttachmentType<Integer> STAGE = AttachmentRegistry.create(RpgMod.id("myriade_quete"),
			b -> b.persistent(Codec.INT).initializer(() -> 0).copyOnDeath());
	public static final AttachmentType<Integer> SHARDS = AttachmentRegistry.create(RpgMod.id("myriade_eclats"),
			b -> b.persistent(Codec.INT).initializer(() -> 0).copyOnDeath());
	/** Éléments essayés avec un fragment (bits dans l'ordre de BASE). */
	public static final AttachmentType<Integer> TESTED = AttachmentRegistry.create(RpgMod.id("fragments_essayes"),
			b -> b.persistent(Codec.INT).initializer(() -> 0).copyOnDeath());
	/** Le bouton caché « Refuser tous les éléments » est proposé (synchronisé au joueur seul). */
	public static final AttachmentType<Boolean> OFFER = AttachmentRegistry.create(RpgMod.id("myriade_offre"),
			b -> b.initializer(() -> false).syncWith(net.minecraft.network.codec.ByteBufCodecs.BOOL, AttachmentSyncPredicate.targetOnly()));
	/** Monde : UUID du joueur Myriade ("" = libre). */
	public static final AttachmentType<String> OWNER = AttachmentRegistry.create(RpgMod.id("myriade_porteur"),
			b -> b.persistent(Codec.STRING).initializer(() -> ""));

	public static final List<Item> FRAGMENTS = new ArrayList<>();
	public static Item ECLAT, NOYAU;
	private static final java.util.Map<java.util.UUID, long[]> USED = new java.util.HashMap<>();
	private static final java.util.Map<java.util.UUID, Long> STATE_READY = new java.util.HashMap<>(), LAST_SWITCH = new java.util.HashMap<>();
	private static final java.util.Set<java.util.UUID> STATE = new java.util.HashSet<>();

	private Myriade() {
	}

	private static Item reg(String id, java.util.function.Function<Item.Properties, Item> f) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, RpgMod.id(id));
		return Registry.register(BuiltInRegistries.ITEM, key, f.apply(new Item.Properties().setId(key)));
	}

	public static void init() {
		for (Element e : BASE) FRAGMENTS.add(reg("fragment_" + e.id, p -> new Item(p.stacksTo(16))));
		ECLAT = reg("eclat_de_forme", p -> new Item(p.stacksTo(16)));
		NOYAU = reg("noyau_de_myriade", p -> new Item(p.stacksTo(1)));
		net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.register((player, level, hand) -> {
			if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
			ItemStack st = player.getItemInHand(hand);
			int fi = FRAGMENTS.indexOf(st.getItem());
			if (fi >= 0) {
				tryFragment(sp, fi);
				st.shrink(1);
				return InteractionResult.SUCCESS;
			}
			if (player.isShiftKeyDown() && formIndex(st) >= 0) {
				switchForm(sp, hand);
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		});
		net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (!(player instanceof ServerPlayer sp) || !player.isShiftKeyDown()) return InteractionResult.PASS;
			if (!(level.getBlockState(hit.getBlockPos()).getBlock() instanceof AnvilBlock)) return InteractionResult.PASS;
			return forge(sp) ? InteractionResult.SUCCESS : InteractionResult.PASS;
		});
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.register((e, src) -> {
			if (src.getEntity() instanceof ServerPlayer p) onKill(p, e);
		});
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(s -> {
			if (s.getTickCount() % 40 != 0) return;
			for (ServerPlayer p : s.getPlayerList().getPlayers()) {
				boolean o = eligible(p);
				if (o != ((AttachmentTarget) p).getAttachedOrElse(OFFER, false)) ((AttachmentTarget) p).setAttached(OFFER, o);
				if (is(p)) grow(p);
			}
		});
	}

	public static boolean is(Player p) {
		return ((AttachmentTarget) p).getAttachedOrElse(IS, false);
	}

	public static int stage(Player p) {
		return ((AttachmentTarget) p).getAttachedOrElse(STAGE, 0);
	}

	private static String owner(ServerPlayer p) {
		return ((AttachmentTarget) p.level().getServer().overworld()).getAttachedOrElse(OWNER, "");
	}

	public static int tested(Player p) {
		return Integer.bitCount(((AttachmentTarget) p).getAttachedOrElse(TESTED, 0));
	}

	/** Conditions du bouton caché : niveau 50+, sans élément, Forgeron 30, 7 fragments essayés, Myriade libre. */
	public static boolean eligible(ServerPlayer p) {
		return !is(p) && stage(p) == 0 && owner(p).isEmpty() && RpgAttachments.get(p).level() >= Element.UNLOCK_LEVEL
				&& RpgAttachments.element(p).isEmpty() && Professions.level(p, Profession.FORGERON) >= FORGERON_LEVEL && tested(p) >= BASE.size();
	}

	/** Un joueur en quête (ou Myriade) ne peut plus choisir d'élément. */
	public static boolean blocksElement(Player p) {
		return is(p) || stage(p) > 0;
	}

	private static void tryFragment(ServerPlayer p, int i) {
		Element e = BASE.get(i);
		var t = (AttachmentTarget) p;
		t.setAttached(TESTED, t.getAttachedOrElse(TESTED, 0) | (1 << i));
		Effects.apply(p, Fx.DAMAGE_BUFF_2, 20 * 60, 0.05, p);
		p.sendSystemMessage(Component.literal("Tu goûtes à l'élément " + e.displayName + " : " + e.effect).withStyle(ChatFormatting.AQUA)
				.append(Component.literal(" (" + tested(p) + "/7 éléments essayés)").withStyle(ChatFormatting.GRAY)));
	}

	/** Action du bouton caché : on renonce à tous les éléments, la quête commence. */
	public static void refuse(ServerPlayer p) {
		if (!eligible(p)) return;
		((AttachmentTarget) p).setAttached(STAGE, 1);
		((AttachmentTarget) p).setAttached(OFFER, false);
		p.sendSystemMessage(Component.literal("Tu refuses tous les éléments. Une voix murmure : « Celui qui ne choisit rien peut tout devenir. "
				+ "Rapporte-moi " + ECLATS + " Éclats de forme, arrachés aux champions et aux boss. »").withStyle(ChatFormatting.LIGHT_PURPLE));
		p.sendSystemMessage(Component.literal("Quête « Myriade » : 0/" + ECLATS + " Éclats de forme.").withStyle(ChatFormatting.GOLD));
	}

	private static void onKill(ServerPlayer p, LivingEntity e) {
		var r = p.getRandom();
		int lv = RpgAttachments.get(p).level();
		// Fragments élémentaires : pour essayer les éléments avant de choisir (niveaux 1 à 60).
		if (lv <= 60 && r.nextDouble() < 0.012)
			e.spawnAtLocation((net.minecraft.server.level.ServerLevel) e.level(), new ItemStack(FRAGMENTS.get(r.nextInt(FRAGMENTS.size()))));
		if (stage(p) == 1 && !owner(p).isEmpty()) {
			cancel(p);
			return;
		}
		boolean strong = com.carlostm2.rpgmod.mob.Champions.is(e) || e.getMaxHealth() >= 300;
		if (stage(p) == 1 && strong && r.nextDouble() < 0.35) {
			int n = ((AttachmentTarget) p).getAttachedOrElse(SHARDS, 0) + 1;
			((AttachmentTarget) p).setAttached(SHARDS, n);
			p.sendSystemMessage(Component.literal("Quête « Myriade » : " + n + "/" + ECLATS + " Éclats de forme.").withStyle(ChatFormatting.GOLD));
			if (n >= ECLATS) {
				((AttachmentTarget) p).setAttached(STAGE, 2);
				p.sendSystemMessage(Component.literal("Les éclats vibrent. Accroupis-toi et frappe une enclume (clic droit) pour forger le Noyau de Myriade.")
						.withStyle(ChatFormatting.LIGHT_PURPLE));
			}
		}
	}

	/** Course : si un autre joueur a déjà forgé le noyau, la quête s'arrête (lot de consolation). */
	private static void cancel(ServerPlayer p) {
		((AttachmentTarget) p).setAttached(STAGE, 0);
		((AttachmentTarget) p).setAttached(SHARDS, 0);
		com.carlostm2.rpgmod.item.Economy.give(p, 20000);
		p.sendSystemMessage(Component.literal("Quelqu'un a forgé le Noyau de Myriade avant toi. La quête s'éteint ; tu peux de nouveau choisir un élément.")
				.withStyle(ChatFormatting.GRAY));
	}

	/** Forge du noyau (visible et possible pour le seul joueur de la quête) : changement total de classe. */
	public static boolean forge(ServerPlayer p) {
		if (stage(p) != 2) return false;
		if (!owner(p).isEmpty()) {
			cancel(p);
			return true;
		}
		var w = (AttachmentTarget) p.level().getServer().overworld();
		w.setAttached(OWNER, p.getUUID().toString());
		var t = (AttachmentTarget) p;
		t.setAttached(STAGE, 0);
		t.setAttached(SHARDS, 0);
		t.setAttached(IS, true);
		RpgData d = RpgAttachments.get(p).withStatsRefunded();
		RpgAttachments.set(p, d.withClass(DEFAULT_FORMS.get(0).clazz.id));
		ItemStack w0 = weapon(p, DEFAULT_FORMS, 0);
		if (!p.getInventory().add(w0)) p.spawnAtLocation(p.level(), w0);
		StatEffects.apply(p);
		com.carlostm2.rpgmod.spell.SpellEngine.autofill(p);
		p.level().sendParticles(net.minecraft.core.particles.ParticleTypes.TOTEM_OF_UNDYING, p.getX(), p.getY() + 1, p.getZ(), 60, 0.6, 1, 0.6, 0.4);
		p.level().getServer().getPlayerList().broadcastSystemMessage(Component.literal(p.getName().getString()
				+ " a forgé le Noyau de Myriade. Il n'y aura pas d'autre Myriade sur ce monde.").withStyle(ChatFormatting.LIGHT_PURPLE), false);
		p.sendSystemMessage(Component.literal("Tu es Myriade. Accroupi + clic droit avec ton arme : changer de forme.").withStyle(ChatFormatting.GOLD));
		return true;
	}

	private static ItemRarity rarityFor(int level) {
		return level >= 160 ? ItemRarity.MYTHIQUE : level >= 100 ? ItemRarity.LEGENDAIRE : ItemRarity.EPIQUE;
	}

	/** L'arme à la forme {@code i}, au niveau du joueur (elle grandit avec lui). */
	public static ItemStack weapon(ServerPlayer p, List<WeaponKind> forms, int i) {
		int lv = RpgAttachments.get(p).level();
		ItemStack st = RpgItems.create(forms.get(i), lv, rarityFor(lv), p.getRandom());
		CompoundTag tag = new CompoundTag();
		tag.putInt("myriade_forme", i);
		tag.putInt("myriade_niveau", lv);
		StringBuilder sb = new StringBuilder();
		for (WeaponKind k : forms) sb.append(sb.length() == 0 ? "" : ",").append(k.name());
		tag.putString("myriade_formes", sb.toString());
		st.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
		st.set(DataComponents.CUSTOM_NAME, Component.literal(WEAPON_NAME + " — " + forms.get(i).displayName).withStyle(ChatFormatting.LIGHT_PURPLE));
		return st;
	}

	private static CompoundTag tag(ItemStack st) {
		return st.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
	}

	public static int formIndex(ItemStack st) {
		return st.isEmpty() ? -1 : tag(st).getIntOr("myriade_forme", -1);
	}

	private static List<WeaponKind> forms(ItemStack st) {
		List<WeaponKind> out = new ArrayList<>();
		for (String s : tag(st).getStringOr("myriade_formes", "").split(","))
			try {
				out.add(WeaponKind.valueOf(s));
			} catch (IllegalArgumentException ignored) {
			}
		return out.isEmpty() ? DEFAULT_FORMS : out;
	}

	private static void switchForm(ServerPlayer p, net.minecraft.world.InteractionHand hand) {
		if (!is(p)) return;
		long now = p.level().getGameTime();
		if (now - LAST_SWITCH.getOrDefault(p.getUUID(), -100L) < 20) return;
		LAST_SWITCH.put(p.getUUID(), now);
		ItemStack st = p.getItemInHand(hand);
		List<WeaponKind> f = forms(st);
		int next = (formIndex(st) + 1) % f.size();
		p.setItemInHand(hand, weapon(p, f, next));
		RpgAttachments.set(p, RpgAttachments.get(p).withClass(f.get(next).clazz.id));
		StatEffects.apply(p);
		com.carlostm2.rpgmod.spell.SpellEngine.autofill(p);
		onFormUsed(p, next, now);
		p.sendOverlayMessage(Component.literal("Forme : " + f.get(next).displayName).withStyle(ChatFormatting.LIGHT_PURPLE));
	}

	/** Mille Techniques : bonus par forme différente (6 s), état Myriade si 4 formes en 15 s (recharge 30 s). */
	private static void onFormUsed(ServerPlayer p, int form, long now) {
		long[] used = USED.computeIfAbsent(p.getUUID(), k -> new long[]{-9999, -9999, -9999, -9999});
		if (form < used.length) used[form] = now;
		int recent = 0, window = 0;
		for (long u : used) {
			if (now - u <= 120) recent++;
			if (now - u <= 300) window++;
		}
		Effects.apply(p, Fx.MILLE_TECHNIQUES, 120, 0.08 * recent, p);
		if (window >= 4 && now >= STATE_READY.getOrDefault(p.getUUID(), 0L)) {
			STATE.add(p.getUUID());
			STATE_READY.put(p.getUUID(), now + 600);
			p.sendOverlayMessage(Component.literal("État Myriade : ton prochain sort n'a pas de recharge !").withStyle(ChatFormatting.GOLD));
			p.level().sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 30, 0.5, 0.8, 0.5, 0.05);
		}
	}

	/** Consommé par le lancement d'un sort : vrai si l'état Myriade annule la recharge. */
	public static boolean consumeState(ServerPlayer p) {
		return STATE.remove(p.getUUID());
	}

	/** Sorts accessibles : ceux de la classe de la forme tenue, sans ultime, jusqu'au niveau 60. */
	public static boolean spellAllowed(RpgData d, com.carlostm2.rpgmod.spell.Spell s) {
		return !s.ultimate() && d.clazz().orElse(null) == s.clazz() && s.level() <= Math.min(SPELL_CAP, d.level());
	}

	/** L'arme suit le niveau du joueur. */
	private static void grow(ServerPlayer p) {
		ItemStack st = p.getMainHandItem();
		int i = formIndex(st);
		if (i < 0) return;
		int lv = RpgAttachments.get(p).level();
		if (tag(st).getIntOr("myriade_niveau", lv) < lv) p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, weapon(p, forms(st), i));
	}
}
