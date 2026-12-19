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
	public static final String WEAPON_NAME = "Shinra Tengen";
	public static final int ECLATS = 4, FORGERON_LEVEL = 30;
	public static final List<Element> BASE = List.of(Element.FEU, Element.EAU, Element.VENT, Element.TERRE, Element.FOUDRE, Element.LUMIERE, Element.OMBRE);
	
	/** 1 = joueur Myriade. */
	public static final AttachmentType<Boolean> IS = AttachmentRegistry.create(RpgMod.id("myriade"),
			b -> b.persistent(Codec.BOOL).initializer(() -> false).copyOnDeath()
					.syncWith(net.minecraft.network.codec.ByteBufCodecs.BOOL, AttachmentSyncPredicate.targetOnly()));
	/** Étape de la quête (0 = aucune, 1 = éclats, 2 = forge). */
	public static final AttachmentType<Integer> STAGE = AttachmentRegistry.create(RpgMod.id("myriade_quete"),
			b -> b.persistent(Codec.INT).initializer(() -> 0).copyOnDeath());
	/** Formes choisies (noms de WeaponKind), 4 au maximum ; la première est la forme de base (Épée ou Katana). */
	/** Ultime choisi : mille_coups (défaut), enso ou eclat. */
	public static final AttachmentType<String> ULT_CHOICE = AttachmentRegistry.create(RpgMod.id("myriade_ultime"),
			b -> b.persistent(com.mojang.serialization.Codec.STRING).copyOnDeath()
					.syncWith(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8, AttachmentSyncPredicate.targetOnly()));
	/** Moment (temps du monde) où l'ultime sera prêt : affiché par le HUD de Myriade. */
	public static final AttachmentType<Long> ULT_AT = AttachmentRegistry.create(RpgMod.id("myriade_ultime_pret"),
			b -> b.initializer(() -> 0L).syncWith(net.minecraft.network.codec.ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.targetOnly()));
	public static final AttachmentType<List<String>> FORMS = AttachmentRegistry.create(RpgMod.id("myriade_formes"),
			b -> b.persistent(Codec.STRING.listOf()).initializer(ArrayList::new).copyOnDeath());
	/** Élément gravé sur chaque forme (même ordre que FORMS ; "" = aucun). */
	public static final AttachmentType<List<String>> FORM_ELEMENTS = AttachmentRegistry.create(RpgMod.id("myriade_runes"),
			b -> b.persistent(Codec.STRING.listOf()).initializer(ArrayList::new).copyOnDeath());
	/** Essai d'un élément avec un fragment : fin de l'essai (temps de jeu), 0 = aucun. */
	public static final AttachmentType<Long> TRIAL = AttachmentRegistry.create(RpgMod.id("essai_element"),
			b -> b.persistent(Codec.LONG).initializer(() -> 0L).copyOnDeath());
	public static final int TRIAL_TICKS = 20 * 180;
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
			onMasterDeath(e);
			if (src.getEntity() instanceof ServerPlayer p) onKill(p, e);
		});
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			USED.clear();
			STATE.clear();
			STATE_READY.clear();
			LAST_SWITCH.clear();
			ULT_READY.clear();
			MASTERS.clear();
		});
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(s -> {
			if (s.getTickCount() % 10 == 0) tickMasters();
			if (s.getTickCount() % 40 != 0) return;
			for (ServerPlayer p : s.getPlayerList().getPlayers()) {
				boolean o = eligible(p);
				if (o != ((AttachmentTarget) p).getAttachedOrElse(OFFER, false)) ((AttachmentTarget) p).setAttached(OFFER, o);
				if (is(p)) grow(p);
				endTrial(p, false);
				if (stage(p) > 0 && !owner(p).isEmpty()) cancel(p);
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
				&& (RpgAttachments.element(p).isEmpty() || ((AttachmentTarget) p).getAttachedOrElse(TRIAL, 0L) > 0) && Professions.level100(p, Profession.FORGERON) >= FORGERON_LEVEL && tested(p) >= BASE.size();
	}

	/** Termine l'essai d'élément quand il expire (ou tout de suite si {@code now}). */
	public static void endTrial(ServerPlayer p, boolean now) {
		var at = (AttachmentTarget) p;
		long end = at.getAttachedOrElse(TRIAL, 0L);
		if (end <= 0 || (!now && p.level().getGameTime() < end)) return;
		at.setAttached(TRIAL, 0L);
		RpgAttachments.setElement(p, null);
		StatEffects.apply(p);
		if (!now) com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("L'essai d'élément est terminé.").withStyle(ChatFormatting.GRAY));
	}

	/** Un joueur en quête (ou Myriade) ne peut plus choisir d'élément. */
	public static boolean blocksElement(Player p) {
		return is(p) || stage(p) > 0;
	}

	public static void tryFragment(ServerPlayer p, int i) {
		Element e = BASE.get(i);
		var t = (AttachmentTarget) p;
		t.setAttached(TESTED, t.getAttachedOrElse(TESTED, 0) | (1 << i));
		// Essai réel : sans élément choisi, on porte cet élément 3 minutes (sorts, bonus, spécialité).
		var at = (AttachmentTarget) p;
		boolean trial = at.getAttachedOrElse(TRIAL, 0L) > 0;
		if (!is(p) && (RpgAttachments.element(p).isEmpty() || trial)) {
			RpgAttachments.setElement(p, e);
			at.setAttached(TRIAL, p.level().getGameTime() + TRIAL_TICKS);
			StatEffects.apply(p);
		} else Effects.apply(p, Fx.DAMAGE_BUFF_2, 20 * 60, 0.05, p);
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Tu essaies l'élément " + e.displayName + " pendant 3 min : " + e.effect).withStyle(ChatFormatting.AQUA)
				.append(Component.literal(" (" + tested(p) + "/7 éléments essayés)").withStyle(ChatFormatting.GRAY)));
	}

	/** Action du bouton caché : on renonce à tous les éléments, la quête commence. */
	public static void refuse(ServerPlayer p) {
		if (!eligible(p)) return;
		endTrial(p, true);
		((AttachmentTarget) p).setAttached(STAGE, 1);
		((AttachmentTarget) p).setAttached(OFFER, false);
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Tu refuses tous les éléments. Une voix murmure : « Celui qui ne choisit rien peut tout devenir. "
				+ "Rapporte-moi " + ECLATS + " Éclats de forme, arrachés aux champions et aux boss. »").withStyle(ChatFormatting.LIGHT_PURPLE));
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Quête « Myriade » : 0/" + ECLATS + " Éclats de forme.").withStyle(ChatFormatting.GOLD));
	}

	private static void onKill(ServerPlayer p, LivingEntity e) {
		var r = p.getRandom();
		int lv = RpgAttachments.get(p).level();
		// Fragments élémentaires : pour essayer les éléments avant de choisir (niveaux 1 à 60).
		if (lv <= 60 && r.nextDouble() < 0.012)
			e.spawnAtLocation((net.minecraft.server.level.ServerLevel) e.level(), new ItemStack(FRAGMENTS.get(r.nextInt(FRAGMENTS.size()))));
		boolean strong = com.carlostm2.rpgmod.mob.Champions.is(e) || e.getMaxHealth() >= 300;
		if (stage(p) == 1 && strong && r.nextDouble() < 0.35) {
			int n = ((AttachmentTarget) p).getAttachedOrElse(SHARDS, 0) + 1;
			((AttachmentTarget) p).setAttached(SHARDS, n);
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Quête « Myriade » : " + n + "/" + ECLATS + " Éclats de forme.").withStyle(ChatFormatting.GOLD));
			if (n >= ECLATS) {
				((AttachmentTarget) p).setAttached(STAGE, 2);
				com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Les éclats vibrent. Accroupis-toi et frappe une enclume (clic droit) : le Maître d'armes viendra te juger.")
						.withStyle(ChatFormatting.LIGHT_PURPLE));
			}
		}
	}

	/** Quête prise par un autre joueur : elle disparaît sans bruit (pas de limite de temps). */
	private static void cancel(ServerPlayer p) {
		((AttachmentTarget) p).setAttached(STAGE, 0);
		((AttachmentTarget) p).setAttached(SHARDS, 0);
	}

	// ------------------------------------------------------------------ Maître d'armes (étape 2 de la quête)

	public static final String MASTER_TAG = "rpg_maitre_armes";
	private static final java.util.Map<net.minecraft.world.entity.Mob, int[]> MASTERS = new java.util.HashMap<>();
	private static final java.util.Map<LivingEntity, ServerPlayer> MASTER_OWNER = new java.util.WeakHashMap<>();
	private static final net.minecraft.world.item.Item[] MASTER_WEAPONS = {net.minecraft.world.item.Items.NETHERITE_SWORD,
			net.minecraft.world.item.Items.TRIDENT, net.minecraft.world.item.Items.NETHERITE_AXE, net.minecraft.world.item.Items.MACE};
	private static final String[] MASTER_FORMS = {"l'Épée", "la Lance", "la Hache", "la Masse"};

	/** Appelle le Maître d'armes (un seul à la fois par joueur) ; il change d'arme tous les 25 % de PV. */
	private static void summonMaster(ServerPlayer p) {
		for (var m : MASTERS.keySet())
			if (m.isAlive() && m.entityTags().contains("owner:" + p.getUUID())) {
				com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Le Maître d'armes t'attend déjà.").withStyle(ChatFormatting.GRAY));
				return;
			}
		var l = p.level();
		var m = net.minecraft.world.entity.EntityTypes.WITHER_SKELETON.create(l, net.minecraft.world.entity.EntitySpawnReason.EVENT);
		if (m == null) return;
		var look = p.getLookAngle().multiply(1, 0, 1).normalize().scale(6);
		m.snapTo(p.getX() + look.x, p.getY(), p.getZ() + look.z, p.getYRot() + 180, 0);
		m.addTag(MASTER_TAG);
		m.addTag("owner:" + p.getUUID());
		m.setCustomName(Component.literal("Maître d'armes").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
		m.setCustomNameVisible(true);
		m.setPersistenceRequired();
		m.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(MASTER_WEAPONS[0]));
		m.setDropChance(net.minecraft.world.entity.EquipmentSlot.MAINHAND, 0);
		com.carlostm2.rpgmod.world.MobLevels.apply(m, Math.max(50, RpgAttachments.get(p).level() + 3));
		var hp = m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
		if (hp != null) {
			hp.setBaseValue(hp.getBaseValue() * 6);
			m.setHealth(m.getMaxHealth());
		}
		m.setTarget(p);
		l.addFreshEntity(m);
		MASTERS.put(m, new int[]{0});
		MASTER_OWNER.put(m, p);
		l.sendParticles(net.minecraft.core.particles.ParticleTypes.REVERSE_PORTAL, m.getX(), m.getY() + 1, m.getZ(), 80, 0.6, 1, 0.6, 0.2);
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("« Tu veux toutes les formes ? Alors survis à toutes les miennes. »").withStyle(ChatFormatting.LIGHT_PURPLE));
	}

	private static void tickMasters() {
		MASTERS.entrySet().removeIf(en -> {
			var m = en.getKey();
			if (!m.isAlive() || m.isRemoved()) {
				// Mort (et pas simple disparition) : compte même si l'événement de mort n'est pas passé.
				if (m.isDeadOrDying() || m.getRemovalReason() == net.minecraft.world.entity.Entity.RemovalReason.KILLED) onMasterDeath(m);
				return true;
			}
			int phase = Math.min(3, (int) ((1 - m.getHealth() / m.getMaxHealth()) * 4));
			if (phase > en.getValue()[0]) {
				en.getValue()[0] = phase;
				m.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(MASTER_WEAPONS[phase]));
				var fx = switch (phase) {
					case 1 -> net.minecraft.world.effect.MobEffects.SPEED;
					case 2 -> net.minecraft.world.effect.MobEffects.STRENGTH;
					default -> net.minecraft.world.effect.MobEffects.RESISTANCE;
				};
				m.addEffect(new net.minecraft.world.effect.MobEffectInstance(fx, 20 * 600, 1));
				((net.minecraft.server.level.ServerLevel) m.level()).sendParticles(net.minecraft.core.particles.ParticleTypes.SWEEP_ATTACK,
						m.getX(), m.getY() + 1, m.getZ(), 12, 1, 0.5, 1, 0);
				for (ServerPlayer pl : ((net.minecraft.server.level.ServerLevel) m.level()).players())
					if (pl.distanceToSqr(m) < 40 * 40)
						pl.sendOverlayMessage(Component.literal("Le Maître d'armes prend " + MASTER_FORMS[phase] + " !").withStyle(ChatFormatting.LIGHT_PURPLE));
			}
			return false;
		});
	}

	private static void onMasterDeath(LivingEntity e) {
		if (!e.entityTags().contains(MASTER_TAG)) return;
		ServerPlayer known = MASTER_OWNER.remove(e);
		if (known != null) {
			defeated(known);
			return;
		}
		for (String t : e.entityTags())
			if (t.startsWith("owner:")) {
				java.util.UUID id = java.util.UUID.fromString(t.substring(6));
				ServerPlayer p = e.level().getServer().getPlayerList().getPlayer(id);
				if (p == null && e.level().getPlayerByUUID(id) instanceof ServerPlayer sp) p = sp;
				if (p != null) defeated(p);
			}
	}

	private static void defeated(ServerPlayer p) {
		if (stage(p) != 2) return;
		((AttachmentTarget) p).setAttached(STAGE, 3);
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("« Tu as tenu face à mes quatre formes. Forge ton Noyau. » "
				+ "Accroupis-toi et frappe une enclume.").withStyle(ChatFormatting.LIGHT_PURPLE));
	}

	/** Forge du noyau (visible et possible pour le seul joueur de la quête) : changement total de classe. */
	public static boolean forge(ServerPlayer p) {
		if (stage(p) == 2) {
			if (!owner(p).isEmpty()) {
				cancel(p);
				return true;
			}
			summonMaster(p);
			return true;
		}
		if (stage(p) != 3) return false;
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
		RpgAttachments.set(p, d);
		t.setAttached(FORMS, new ArrayList<>());
		p.level().sendParticles(net.minecraft.core.particles.ParticleTypes.TOTEM_OF_UNDYING, p.getX(), p.getY() + 1, p.getZ(), 60, 0.6, 1, 0.6, 0.4);
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Le Noyau s'éveille entre tes mains. Tu es Myriade.").withStyle(ChatFormatting.GOLD));
		offerForms(p);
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
		st.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
		String stade = lv >= 200 ? " ✦ Stade final" : lv >= 160 ? " · Stade III" : lv >= 100 ? " · Stade II" : " · Stade I";
		st.set(DataComponents.CUSTOM_NAME, Component.literal(WEAPON_NAME + " — " + forms.get(i).displayName + stade)
				.withStyle(lv >= 200 ? ChatFormatting.GOLD : ChatFormatting.LIGHT_PURPLE));
		return st;
	}

	private static CompoundTag tag(ItemStack st) {
		return st.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
	}

	public static int formIndex(ItemStack st) {
		return st.isEmpty() ? -1 : tag(st).getIntOr("myriade_forme", -1);
	}

	public static List<WeaponKind> forms(Player p) {
		List<WeaponKind> out = new ArrayList<>();
		for (String s : ((AttachmentTarget) p).getAttachedOrElse(FORMS, List.of()))
			try {
				out.add(WeaponKind.valueOf(s));
			} catch (IllegalArgumentException ignored) {
			}
		return out;
	}

	/** Choix des formes : d'abord la base (Épée ou Katana), puis 3 autres armes. */
	public static void offerForms(ServerPlayer p) {
		List<WeaponKind> f = forms(p);
		if (f.size() >= 4) return;
		net.minecraft.network.chat.MutableComponent line = Component.literal(f.isEmpty() ? "Forme de base : " : "Forme " + (f.size() + 1) + "/4 : ")
				.withStyle(ChatFormatting.YELLOW);
		for (WeaponKind k : WeaponKind.values()) {
			if (!k.modItem || f.contains(k) || (f.isEmpty() && k != WeaponKind.EPEE && k != WeaponKind.KATANA)) continue;
			line.append(Component.literal("[" + k.displayName + "] ").withStyle(st -> st.withColor(ChatFormatting.LIGHT_PURPLE)
					.withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand("/rpg myriade forme " + k.name()))
					.withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(Component.literal(k.clazz.displayName + " : sorts et ultime de cette classe")))));
		}
		com.carlostm2.rpgmod.net.Ui.say(p, line);
	}

	public static void chooseForm(ServerPlayer p, String id) {
		if (!is(p)) return;
		List<WeaponKind> f = forms(p);
		WeaponKind k;
		try {
			k = WeaponKind.valueOf(id);
		} catch (IllegalArgumentException e) {
			return;
		}
		if (f.size() >= 4 || !k.modItem || f.contains(k) || (f.isEmpty() && k != WeaponKind.EPEE && k != WeaponKind.KATANA)) return;
		List<String> nu = new ArrayList<>(((AttachmentTarget) p).getAttachedOrElse(FORMS, List.of()));
		nu.add(k.name());
		((AttachmentTarget) p).setAttached(FORMS, nu);
		if (nu.size() == 1) {
			RpgAttachments.set(p, RpgAttachments.get(p).withClass(k.clazz.id));
			ItemStack w0 = weapon(p, forms(p), 0);
			if (!p.getInventory().add(w0)) p.spawnAtLocation(p.level(), w0);
			StatEffects.apply(p);
			com.carlostm2.rpgmod.spell.SpellEngine.autofill(p);
		}
		if (nu.size() == 4) offerRunes(p);
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Forme ajoutée : " + k.displayName + ". Touche Y (ou accroupi + clic droit avec l'arme) : forme suivante ; touche U : changer d'ultime.")
				.withStyle(ChatFormatting.GOLD));
		offerForms(p);
	}

	/** Touche « forme suivante » : Shinra Tengen doit être en main (main principale ou secondaire). */
	public static void switchFormKey(ServerPlayer p) {
		if (!is(p)) return;
		for (var hand : net.minecraft.world.InteractionHand.values())
			if (formIndex(p.getItemInHand(hand)) >= 0) {
				switchForm(p, hand);
				return;
			}
		p.sendOverlayMessage(Component.literal("Prends " + WEAPON_NAME + " en main pour changer de forme.").withStyle(ChatFormatting.GRAY));
	}

	/** Touche « ultime suivant » : Mille Coups → Ensō → Éclat originel. */
	public static void cycleUltimate(ServerPlayer p) {
		if (!is(p)) return;
		String cur = ((net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) p).getAttachedOrElse(ULT_CHOICE, "mille_coups");
		String next = switch (cur) {
			case "mille_coups" -> "enso";
			case "enso" -> "eclat";
			default -> "mille_coups";
		};
		((net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) p).setAttached(ULT_CHOICE, next);
		p.sendOverlayMessage(Component.literal("Ultime : " + chosenUltimate(p).name()).withStyle(ChatFormatting.LIGHT_PURPLE));
	}

	private static void switchForm(ServerPlayer p, net.minecraft.world.InteractionHand hand) {
		if (!is(p)) return;
		long now = p.level().getGameTime();
		if (now - LAST_SWITCH.getOrDefault(p.getUUID(), -100L) < 20) return;
		LAST_SWITCH.put(p.getUUID(), now);
		ItemStack st = p.getItemInHand(hand);
		List<WeaponKind> f = forms(p);
		if (f.isEmpty()) return;
		int next = (formIndex(st) + 1) % f.size();
		p.setItemInHand(hand, weapon(p, f, next));
		RpgAttachments.set(p, RpgAttachments.get(p).withClass(f.get(next).clazz.id));
		RpgAttachments.setElement(p, runeOf(p, next));
		StatEffects.apply(p);
		com.carlostm2.rpgmod.spell.SpellEngine.autofill(p);
		onFormUsed(p, next, now);
		p.sendOverlayMessage(Component.literal("Forme : " + f.get(next).displayName).withStyle(ChatFormatting.LIGHT_PURPLE));
	}

	/** Menu de Myriade (fenêtre) : formes, runes, état de l'arme, et boutons. */
	public static void menu(ServerPlayer p) {
		if (!is(p)) return;
		List<WeaponKind> f = forms(p);
		net.minecraft.network.chat.MutableComponent t = Component.literal("✦ " + WEAPON_NAME + "\n").withStyle(ChatFormatting.LIGHT_PURPLE);
		int lv = RpgAttachments.get(p).level();
		t.append(Component.literal((lv >= 200 ? "Stade final" : lv >= 160 ? "Stade III" : lv >= 100 ? "Stade II" : "Stade I") + "\n").withStyle(ChatFormatting.GOLD));
		for (int i = 0; i < 4; i++)
			t.append(Component.literal((i < f.size() ? "• " + f.get(i).displayName + " — " + runeName(p, i) : "• (forme libre)") + "\n")
					.withStyle(i < f.size() ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY));
		List<com.carlostm2.rpgmod.net.UiPayload.Option> o = new ArrayList<>();
		if (f.size() < 4) o.add(new com.carlostm2.rpgmod.net.UiPayload.Option("Choisir une forme", "/rpg myriade formes", "Ajouter une forme (4 au total)"));
		if (!f.isEmpty()) o.add(new com.carlostm2.rpgmod.net.UiPayload.Option("Graver des runes", "/rpg myriade runes", "Un élément par forme (1 fragment)"));
		String cur = ((net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) p).getAttachedOrElse(ULT_CHOICE, "mille_coups");
		for (String[] u : new String[][]{{"mille_coups", "Mille Coups", "Des dizaines d'entailles sur une cible, puis un coup géant"},
				{"enso", "Ensō", "Un cercle parfait : tout autour de toi (7 blocs), ralentit"}, {"eclat", "Éclat originel", "Un trait de lumière de 24 blocs qui traverse tout"}})
			o.add(new com.carlostm2.rpgmod.net.UiPayload.Option((u[0].equals(cur) ? "✦ " : "Ultime : ") + u[1], "/rpg myriade ultime " + u[0], u[2]));
		o.add(new com.carlostm2.rpgmod.net.UiPayload.Option("Fermer", "", ""));
		com.carlostm2.rpgmod.net.Ui.dialog(p, t, o);
	}

	/** Rune d'élément : chaque forme porte son élément (coût : un fragment de cet élément). */
	public static void offerRunes(ServerPlayer p) {
		List<WeaponKind> f = forms(p);
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Grave un élément sur chaque forme (coûte 1 fragment de l'élément) :").withStyle(ChatFormatting.LIGHT_PURPLE));
		for (int i = 0; i < f.size(); i++) {
			net.minecraft.network.chat.MutableComponent line = Component.literal(" " + f.get(i).displayName + " (" + runeName(p, i) + ") : ").withStyle(ChatFormatting.YELLOW);
			for (Element e : BASE) {
				final int slot = i;
				line.append(Component.literal("[" + e.displayName + "] ").withStyle(st -> st.withColor(ChatFormatting.AQUA)
						.withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand("/rpg myriade rune " + slot + " " + e.name()))));
			}
			com.carlostm2.rpgmod.net.Ui.say(p, line);
		}
	}

	private static String runeName(Player p, int i) {
		Element e = runeOf(p, i);
		return e == null ? "sans élément" : e.displayName;
	}

	public static Element runeOf(Player p, int i) {
		List<String> r = ((AttachmentTarget) p).getAttachedOrElse(FORM_ELEMENTS, List.of());
		if (i < 0 || i >= r.size() || r.get(i).isEmpty()) return null;
		try {
			return Element.valueOf(r.get(i));
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	public static void engrave(ServerPlayer p, int slot, String id) {
		if (!is(p) || slot < 0 || slot >= forms(p).size()) return;
		Element e;
		try {
			e = Element.valueOf(id);
		} catch (IllegalArgumentException ex) {
			return;
		}
		int fi = BASE.indexOf(e);
		if (fi < 0) return;
		if (!p.isCreative()) {
			int found = -1;
			for (int k = 0; k < p.getInventory().getContainerSize(); k++) if (p.getInventory().getItem(k).is(FRAGMENTS.get(fi))) found = k;
			if (found < 0) {
				com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Il te faut un " + Component.translatable(FRAGMENTS.get(fi).getDescriptionId()).getString() + ".").withStyle(ChatFormatting.RED));
				return;
			}
			p.getInventory().getItem(found).shrink(1);
		}
		List<String> r = new ArrayList<>(((AttachmentTarget) p).getAttachedOrElse(FORM_ELEMENTS, List.of()));
		while (r.size() < forms(p).size()) r.add("");
		r.set(slot, e.name());
		((AttachmentTarget) p).setAttached(FORM_ELEMENTS, r);
		ItemStack held = p.getMainHandItem();
		if (formIndex(held) == slot) RpgAttachments.setElement(p, e);
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal(forms(p).get(slot).displayName + " : élément " + e.displayName + " gravé.").withStyle(ChatFormatting.GOLD));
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
		int lv = RpgAttachments.get(p).level();
		// Effets cachés de Shinra Tengen (non affichés) : ils s'éveillent avec les stades de l'arme.
		boolean finalStage = lv >= 200;
		Effects.apply(p, Fx.MILLE_TECHNIQUES, 120, (finalStage ? 0.12 : 0.08) * recent, p);
		if (lv >= 100) p.heal(p.getMaxHealth() * 0.02f); // Stade II : chaque changement soigne un peu.
		if (lv >= 160) { // Stade III : chaque changement libère une onde autour de toi.
			for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(3),
					x -> x != p && x instanceof net.minecraft.world.entity.monster.Enemy && x.isAlive()))
				e.hurtServer(p.level(), p.damageSources().playerAttack(p), 4f + lv * 0.05f);
			p.level().sendParticles(net.minecraft.core.particles.ParticleTypes.SWEEP_ATTACK, p.getX(), p.getY() + 1, p.getZ(), 6, 1.5, 0.2, 1.5, 0);
		}
		if (window >= 4 && now >= STATE_READY.getOrDefault(p.getUUID(), 0L)) {
			STATE.add(p.getUUID());
			STATE_READY.put(p.getUUID(), now + (finalStage ? 400 : 600)); // Stade final : recharge 20 s au lieu de 30 s.
			p.sendOverlayMessage(Component.literal("État Myriade : ton prochain sort n'a pas de recharge !").withStyle(ChatFormatting.GOLD));
			p.level().sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 30, 0.5, 0.8, 0.5, 0.05);
		}
	}

	/** Ultime de Myriade : « Mille Coups » (recharge 120 s). */
	public static final int ULT_COOLDOWN = 20 * 120;
	private static final java.util.Map<java.util.UUID, Long> ULT_READY = new java.util.HashMap<>();
	public static com.carlostm2.rpgmod.spell.Spell MILLE_COUPS;

	/** Déclaré avec les sorts (classe support : Guerrier, niveau 999 : jamais dans un arbre ni au choix). */
	public static void registerUltimate() {
		MILLE_COUPS = com.carlostm2.rpgmod.spell.Spells.add(RpgClass.GUERRIER, 999, "myriade_mille_coups", "Mille Coups", 0, 120, 40, false,
				"Tu disparais : des dizaines d'entailles frappent la cible de tous côtés, puis un dernier coup géant.", c -> {
					net.minecraft.world.entity.LivingEntity t = c.lookTarget(20);
					if (t == null) {
						var f = c.enemiesInFront(20, 0.5);
						t = f.isEmpty() ? null : f.get(0);
					}
					if (t == null) return com.carlostm2.rpgmod.spell.Spell.Result.FAIL;
					final net.minecraft.world.entity.LivingEntity target = t;
					boolean state = consumeState(c.p);
					float mult = state ? 1.5f : 1f;
					c.p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.INVISIBILITY, 34, 0, false, false));
					c.p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE, 34, 4, false, false));
					c.burst(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, c.center(c.p), 30, 0.4, 0.05);
					c.sound(net.minecraft.sounds.SoundEvents.ENDERMAN_TELEPORT, 1f, 1.5f);
					var rnd = c.p.getRandom();
					// 15 entailles en 1,5 s, de tous les côtés.
					com.carlostm2.rpgmod.spell.Tasks.repeat(2, 15, i -> {
						if (!target.isAlive()) return false;
						var mid = c.center(target);
						var dir = new net.minecraft.world.phys.Vec3(rnd.nextGaussian(), rnd.nextGaussian() * 0.6, rnd.nextGaussian()).normalize().scale(1.6);
						c.line(net.minecraft.core.particles.ParticleTypes.SWEEP_ATTACK, mid.add(dir), mid.subtract(dir), 0.8);
						c.line(net.minecraft.core.particles.ParticleTypes.END_ROD, mid.add(dir), mid.subtract(dir), 0.3);
						c.damage(target, 0.12f * mult);
						c.soundAt(mid, net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 1.2f + rnd.nextFloat() * 0.6f);
						return true;
					});
					// Le dernier coup : derrière la cible.
					com.carlostm2.rpgmod.spell.Tasks.later(32, () -> {
						if (!c.p.isAlive()) return;
						var behind = target.position().subtract(target.getLookAngle().multiply(1.6, 0, 1.6));
						c.moveTo(behind);
						if (target.isAlive()) c.damage(target, 1.6f * mult);
						var mid = c.center(target);
						c.line(net.minecraft.core.particles.ParticleTypes.END_ROD, mid.add(-3, 2, -3), mid.add(3, -1, 3), 0.15);
						c.burst(net.minecraft.core.particles.ParticleTypes.EXPLOSION_EMITTER, mid, 1, 0, 0);
						c.burst(net.minecraft.core.particles.ParticleTypes.EXPLOSION, mid, 4, 0.8, 0);
						c.soundAt(mid, net.minecraft.sounds.SoundEvents.TRIDENT_THUNDER.value(), 1f, 1.4f);
					});
					return com.carlostm2.rpgmod.spell.Spell.Result.CAST;
				});
		com.carlostm2.rpgmod.spell.kit.HiddenSpells.EXCLUDED.add(MILLE_COUPS.id());
		// Ensō : un cercle parfait tracé d'un seul geste, tout autour de toi.
		ENSO = com.carlostm2.rpgmod.spell.Spells.add(RpgClass.GUERRIER, 999, "myriade_enso", "Ensō", 0, 120, 40, false,
				"Un seul geste trace un cercle parfait : tout ce qui est à 7 blocs est tranché et ralenti.", c -> {
					var es = c.enemiesAround(c.center(c.p), 7);
					if (es.isEmpty()) return com.carlostm2.rpgmod.spell.Spell.Result.FAIL;
					float mult = consumeState(c.p) ? 1.5f : 1f;
					var mid = c.center(c.p);
					for (int i = 0; i < 48; i++) {
						double a = Math.PI * 2 * i / 48;
						c.burst(net.minecraft.core.particles.ParticleTypes.END_ROD, mid.add(Math.cos(a) * 6, 0, Math.sin(a) * 6), 2, 0.05, 0.01);
					}
					c.sound(net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.6f);
					com.carlostm2.rpgmod.spell.Tasks.later(6, () -> {
						for (var t : es) {
							if (!t.isAlive()) continue;
							c.damage(t, 1.1f * mult);
							t.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, 60, 2));
							c.burst(net.minecraft.core.particles.ParticleTypes.SWEEP_ATTACK, c.center(t), 2, 0.2, 0);
						}
						c.soundAt(mid, net.minecraft.sounds.SoundEvents.TRIDENT_THUNDER.value(), 0.8f, 1.8f);
					});
					return com.carlostm2.rpgmod.spell.Spell.Result.CAST;
				});
		// Éclat originel : la lame se déploie en un trait de lumière qui traverse tout devant toi.
		ECLAT_ORIGINEL = com.carlostm2.rpgmod.spell.Spells.add(RpgClass.GUERRIER, 999, "myriade_eclat", "Éclat originel", 0, 120, 40, false,
				"La lame devient un trait de lumière de 24 blocs : tout ce qu'il traverse est frappé, le premier deux fois plus fort.", c -> {
					var es = new java.util.ArrayList<>(c.enemiesInFront(24, 0.85));
					if (es.isEmpty()) return com.carlostm2.rpgmod.spell.Spell.Result.FAIL;
					float mult = consumeState(c.p) ? 1.5f : 1f;
					var from = c.p.getEyePosition();
					var to = from.add(c.p.getLookAngle().scale(24));
					c.line(net.minecraft.core.particles.ParticleTypes.END_ROD, from, to, 0.25);
					c.line(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, from, to, 0.5);
					c.sound(net.minecraft.sounds.SoundEvents.BEACON_ACTIVATE, 1f, 1.6f);
					es.sort(java.util.Comparator.comparingDouble(t -> t.distanceToSqr(c.p)));
					for (int i = 0; i < es.size(); i++) if (es.get(i).isAlive()) c.damage(es.get(i), (i == 0 ? 1.8f : 0.9f) * mult);
					return com.carlostm2.rpgmod.spell.Spell.Result.CAST;
				});
		com.carlostm2.rpgmod.spell.kit.HiddenSpells.EXCLUDED.add(ENSO.id());
		com.carlostm2.rpgmod.spell.kit.HiddenSpells.EXCLUDED.add(ECLAT_ORIGINEL.id());
	}

	public static com.carlostm2.rpgmod.spell.Spell ENSO, ECLAT_ORIGINEL;

	public static com.carlostm2.rpgmod.spell.Spell chosenUltimate(ServerPlayer p) {
		return switch (((net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) p).getAttachedOrElse(ULT_CHOICE, "mille_coups")) {
			case "enso" -> ENSO;
			case "eclat" -> ECLAT_ORIGINEL;
			default -> MILLE_COUPS;
		};
	}

	/** Change d'ultime (hors recharge). */
	public static void chooseUltimate(ServerPlayer p, String id) {
		if (!is(p) || !(id.equals("mille_coups") || id.equals("enso") || id.equals("eclat"))) return;
		((net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) p).setAttached(ULT_CHOICE, id);
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Ultime de Shinra Tengen : " + chosenUltimate(p).name() + ".").withStyle(ChatFormatting.LIGHT_PURPLE));
	}

	public static void ultimate(ServerPlayer p) {
		var ult = chosenUltimate(p);
		if (!is(p) || ult == null || forms(p).isEmpty()) return;
		long now = p.level().getGameTime();
		long ready = ULT_READY.getOrDefault(p.getUUID(), 0L);
		if (now < ready) {
			p.sendOverlayMessage(Component.literal(ult.name() + " : encore " + (ready - now) / 20 + " s").withStyle(ChatFormatting.GRAY));
			return;
		}
		if (ult.action().cast(new com.carlostm2.rpgmod.spell.Caster(p, ult)) == com.carlostm2.rpgmod.spell.Spell.Result.CAST) {
			ULT_READY.put(p.getUUID(), now + ULT_COOLDOWN);
			((AttachmentTarget) p).setAttached(ULT_AT, now + ULT_COOLDOWN);
			p.sendOverlayMessage(Component.literal(ult.name() + " !").withStyle(ChatFormatting.LIGHT_PURPLE));
		} else p.sendOverlayMessage(Component.literal("Aucune cible.").withStyle(ChatFormatting.GRAY));
	}

	/** Consommé par le lancement d'un sort : vrai si l'état Myriade annule la recharge. */
	public static boolean consumeState(ServerPlayer p) {
		return STATE.remove(p.getUUID());
	}

	/** Sorts au choix dans toutes les classes, débloqués au fil des niveaux ; ultime : celui de la forme tenue. */
	public static boolean spellAllowed(Player p, RpgData d, com.carlostm2.rpgmod.spell.Spell s) {
		if (s.ultimate()) return d.clazz().orElse(null) == s.clazz() && d.level() >= s.level();
		return s.level() <= d.level();
	}

	/** L'arme suit le niveau du joueur. */
	private static void grow(ServerPlayer p) {
		ItemStack st = p.getMainHandItem();
		int i = formIndex(st);
		if (i < 0) return;
		int lv = RpgAttachments.get(p).level();
		if (tag(st).getIntOr("myriade_niveau", lv) < lv && i < forms(p).size())
			p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, weapon(p, forms(p), i));
	}
}
