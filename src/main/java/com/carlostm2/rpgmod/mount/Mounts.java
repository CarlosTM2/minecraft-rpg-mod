package com.carlostm2.rpgmod.mount;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.item.ItemRarity;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.world.RpgDims;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Montures : un sifflet appelle sa monture (sellée, apprivoisée, liée au joueur) et la renvoie. Une seule à la
 * fois ; elle repart si on la laisse seule, et revient 60 s après avoir été mise à terre. Pas dans les instances.
 */
public final class Mounts {
	public static final String TAG = "rpgmod_monture";

	public enum Kind {
		CHEVAL_DE_TRAIT("cheval_de_trait", "Cheval de trait", ItemRarity.COMMUN, 6, EntityTypes.HORSE, 0.22, 0.6, 30, null,
				"Pas pressé, mais il arrive toujours."),
		CHAMEAU_DES_DUNES("chameau_des_dunes", "Chameau des dunes", ItemRarity.RARE, 17, EntityTypes.CAMEL, 0.2, 0.42, 45, null,
				"Deux places. Ne lui parle pas de sa bosse."),
		DESTRIER("destrier", "Destrier", ItemRarity.RARE, 28, EntityTypes.HORSE, 0.29, 0.8, 40, null,
				"Monture des chevaliers d'Aldoria."),
		CHEVAL_PUTRIDE("cheval_putride", "Cheval putride", ItemRarity.EPIQUE, 46, EntityTypes.ZOMBIE_HORSE, 0.27, 0.75, 70, ParticleTypes.SPORE_BLOSSOM_AIR,
				"Il ne sent pas bon, mais il ne meurt pas facilement."),
		COURSIER_SQUELETTE("coursier_squelette", "Coursier squelette", ItemRarity.EPIQUE, 53, EntityTypes.SKELETON_HORSE, 0.32, 0.95, 35, ParticleTypes.ASH,
				"Rien que des os, et beaucoup de vitesse."),
		DESTRIER_ROYAL("destrier_royal", "Destrier royal", ItemRarity.LEGENDAIRE, 67, EntityTypes.HORSE, 0.35, 1.0, 60, ParticleTypes.END_ROD,
				"Né dans les écuries du palais. Il laisse une traînée de lumière."),
		MONTURE_SPECTRALE("monture_spectrale", "Monture spectrale", ItemRarity.MYTHIQUE, 88, EntityTypes.SKELETON_HORSE, 0.39, 1.15, 55, ParticleTypes.SOUL_FIRE_FLAME,
				"Revenue des Abysses. Ses sabots ne touchent pas tout à fait le sol."),
		GHAST_CELESTE("ghast_celeste", "Ghast céleste", ItemRarity.MYTHIQUE, 100, EntityTypes.HAPPY_GHAST, 0.09, 0, 120, ParticleTypes.CLOUD,
				"Une monture qui vole : idéale entre les îles du Plan élémentaire. Regarde où tu veux aller.");

		public final String id;
		public final String displayName;
		public final ItemRarity rarity;
		public final int level;
		public final EntityType<?> type;
		public final double speed;
		public final double jump;
		public final double health;
		public final ParticleOptions trail;
		public final String text;

		Kind(String id, String displayName, ItemRarity rarity, int level, EntityType<?> type, double speed, double jump, double health,
			 ParticleOptions trail, String text) {
			this.id = id;
			this.displayName = displayName;
			this.rarity = rarity;
			this.level = level;
			this.type = type;
			this.speed = speed;
			this.jump = jump;
			this.health = health;
			this.trail = trail;
			this.text = text;
		}
	}

	private record Active(UUID entity, ServerLevel level, Kind kind, int[] idle) {
	}

	private static final Map<Kind, Item> WHISTLES = new EnumMap<>(Kind.class);
	private static final Map<UUID, Active> ACTIVE = new HashMap<>();
	/** Fin du temps de repos après une chute de la monture (ticks serveur). */
	private static final Map<UUID, Long> COOLDOWN = new HashMap<>();
	private static long tick;

	private Mounts() {
	}

	public static void init() {
		for (Kind k : Kind.values()) {
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, RpgMod.id("sifflet_" + k.id));
			Item item = Registry.register(BuiltInRegistries.ITEM, key, new MountWhistleItem(new Item.Properties().setId(key).stacksTo(1)
					.component(DataComponents.TOOLTIP_STYLE, k.rarity.tooltipStyle()), k));
			WHISTLES.put(k, item);
		}
		ServerTickEvents.END_SERVER_TICK.register(Mounts::tick);
		// Pas de dégâts de chute, et une monture « tuée » repart au lieu de mourir (pas de butin à récupérer).
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amount) -> !(e.entityTags().contains(TAG) && src.is(DamageTypeTags.IS_FALL)));
		ServerLivingEntityEvents.ALLOW_DEATH.register((e, src, amount) -> {
			if (!e.entityTags().contains(TAG)) return true;
			UUID owner = ownerOf(e);
			if (owner != null) {
				ACTIVE.remove(owner);
				COOLDOWN.put(owner, tick + 1200);
				if (e.level().getServer().getPlayerList().getPlayer(owner) instanceof ServerPlayer p)
					com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Ta monture est à terre. Elle pourra revenir dans 60 secondes.").withStyle(ChatFormatting.RED));
			}
			if (e.level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.POOF, e.getX(), e.getY() + 1, e.getZ(), 20, 0.5, 0.5, 0.5, 0.02);
			e.discard();
			return false;
		});
		// Les montures d'une ancienne session (rechargées avec le monde) disparaissent.
		ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
			if (!e.entityTags().contains(TAG)) return;
			UUID owner = ownerOf(e);
			Active a = owner == null ? null : ACTIVE.get(owner);
			if (a == null || !a.entity().equals(e.getUUID())) e.discard();
		});
		// Seul le propriétaire monte, et personne n'ouvre l'inventaire de la monture.
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (!entity.entityTags().contains(TAG)) return InteractionResult.PASS;
			UUID owner = ownerOf(entity);
			if (player.isShiftKeyDown() || owner == null || !owner.equals(player.getUUID())) {
				if (!level.isClientSide() && owner != null && !owner.equals(player.getUUID()))
					player.sendOverlayMessage(Component.literal("Ce n'est pas ta monture.").withStyle(ChatFormatting.RED));
				// Le chameau a deux places : un allié peut monter derrière.
				if (entity.getType() == EntityTypes.CAMEL && !player.isShiftKeyDown() && entity.getPassengers().size() == 1) return InteractionResult.PASS;
				return InteractionResult.FAIL;
			}
			return InteractionResult.PASS;
		});
		ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> dismiss(h.player, false));
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			ACTIVE.clear();
			COOLDOWN.clear();
		});
	}

	public static Item item(Kind k) {
		return WHISTLES.get(k);
	}

	public static ItemStack whistle(Kind k) {
		return new ItemStack(WHISTLES.get(k));
	}

	/** Sifflet au hasard parmi les montures de ce niveau (les plus rares sont bien plus difficiles), ou vide. */
	public static ItemStack randomWhistle(int level, RandomSource r) {
		List<Kind> ok = new ArrayList<>();
		for (Kind k : Kind.values()) if (k.level <= level + 5) ok.add(k);
		if (ok.isEmpty()) return ItemStack.EMPTY;
		Kind k = ok.get(r.nextInt(ok.size()));
		double keep = switch (k.rarity) {
			case COMMUN -> 1;
			case RARE -> 0.6;
			case EPIQUE -> 0.3;
			case LEGENDAIRE -> 0.06;
			default -> 0.01;
		};
		return r.nextDouble() < keep ? whistle(k) : ItemStack.EMPTY;
	}

	/** Récompense de fin de donjon, raid ou boss : une chance de sifflet. */
	/** Variante pour les récompenses montrées par la machine à sous. */
	public static void bonusDrop(ServerPlayer p, int level, double chance, List<ItemStack> out) {
		if (p.getRandom().nextDouble() >= chance) return;
		ItemStack w = randomWhistle(level, p.getRandom());
		if (!w.isEmpty()) out.add(w);
	}

	public static void bonusDrop(ServerPlayer p, int level, double chance) {
		if (p.getRandom().nextDouble() >= chance) return;
		ItemStack w = randomWhistle(level, p.getRandom());
		if (w.isEmpty()) return;
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Récompense : ").withStyle(ChatFormatting.GRAY).append(w.getHoverName()));
		if (!p.getInventory().add(w) && !w.isEmpty()) p.spawnAtLocation(p.level(), w);
	}

	private static UUID ownerOf(Entity e) {
		for (String t : e.entityTags()) {
			if (t.startsWith(TAG + "_")) {
				try {
					return UUID.fromString(t.substring(TAG.length() + 1));
				} catch (IllegalArgumentException ignored) {
				}
			}
		}
		return null;
	}

	public static Entity active(ServerPlayer p) {
		Active a = ACTIVE.get(p.getUUID());
		return a == null ? null : a.level().getEntity(a.entity());
	}

	/** Renvoie la monture du joueur. */
	public static boolean dismiss(ServerPlayer p, boolean message) {
		Active a = ACTIVE.remove(p.getUUID());
		if (a == null) return false;
		Entity e = a.level().getEntity(a.entity());
		if (e != null) {
			a.level().sendParticles(ParticleTypes.CLOUD, e.getX(), e.getY() + 1, e.getZ(), 15, 0.5, 0.5, 0.5, 0.02);
			e.ejectPassengers();
			e.discard();
		}
		if (message) p.sendOverlayMessage(Component.literal("Ta monture repart.").withStyle(ChatFormatting.GRAY));
		return true;
	}

	/** Appelle (ou renvoie) la monture de ce sifflet. */
	public static String use(ServerPlayer p, Kind k) {
		Active cur = ACTIVE.get(p.getUUID());
		if (cur != null) {
			boolean same = cur.kind() == k;
			dismiss(p, true);
			if (same) return "renvoyée";
		}
		if (RpgAttachments.get(p).level() < k.level) {
			p.sendOverlayMessage(Component.literal("Niveau " + k.level + " requis pour cette monture.").withStyle(ChatFormatting.RED));
			return "niveau";
		}
		if (RpgDims.inInstance(p) || RpgDims.inLegacyArena(p)) {
			p.sendOverlayMessage(Component.literal("Les montures n'entrent pas ici.").withStyle(ChatFormatting.RED));
			return "instance";
		}
		Long cd = COOLDOWN.get(p.getUUID());
		if (cd != null && cd > tick) {
			p.sendOverlayMessage(Component.literal("Ta monture se repose encore " + ((cd - tick) / 20 + 1) + " s.").withStyle(ChatFormatting.RED));
			return "repos";
		}
		if (p.isPassenger()) p.stopRiding();
		ServerLevel level = (ServerLevel) p.level();
		if (!(k.type.create(level, EntitySpawnReason.MOB_SUMMONED) instanceof net.minecraft.world.entity.Mob h)) return "type";
		h.setPos(p.getX(), p.getY(), p.getZ());
		h.setYRot(p.getYRot());
		if (h instanceof AbstractHorse horse) {
			horse.setTamed(true);
			horse.setOwner(p);
			horse.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
			var speed = horse.getAttribute(Attributes.MOVEMENT_SPEED);
			if (speed != null) speed.setBaseValue(k.speed);
			var jump = horse.getAttribute(Attributes.JUMP_STRENGTH);
			if (jump != null) jump.setBaseValue(k.jump);
		} else {
			// Monture volante (ghast joyeux) : un harnais, et une vitesse de vol réglée.
			h.setItemSlot(EquipmentSlot.BODY, new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse("minecraft:light_blue_harness"))));
			var fly = h.getAttribute(Attributes.FLYING_SPEED);
			if (fly != null) fly.setBaseValue(k.speed);
			h.setPos(p.getX(), p.getY() + 0.5, p.getZ());
		}
		var hp = h.getAttribute(Attributes.MAX_HEALTH);
		if (hp != null) hp.setBaseValue(k.health);
		h.setHealth((float) k.health);
		h.addTag(TAG);
		h.addTag(TAG + "_" + p.getUUID());
		h.setCustomName(Component.literal(k.displayName).withStyle(st -> st.withColor(k.rarity.color)));
		// Enregistrée avant l'ajout : sinon le nettoyage au chargement la prendrait pour une monture oubliée.
		ACTIVE.put(p.getUUID(), new Active(h.getUUID(), level, k, new int[1]));
		if (!level.addFreshEntity(h)) {
			ACTIVE.remove(p.getUUID());
			return "ajout";
		}
		boolean rode = p.startRiding(h, true, true);
		level.sendParticles(ParticleTypes.CLOUD, h.getX(), h.getY() + 1, h.getZ(), 20, 0.6, 0.6, 0.6, 0.02);
		level.playSound(null, p.blockPosition(), SoundEvents.HORSE_AMBIENT, SoundSource.PLAYERS, 1f, 1f);
		com.carlostm2.rpgmod.title.Titles.count(p, "montures", 1);
		return rode ? null : "selle";
	}

	private static void tick(MinecraftServer server) {
		tick++;
		if (ACTIVE.isEmpty()) return;
		for (var it = ACTIVE.entrySet().iterator(); it.hasNext(); ) {
			var en = it.next();
			Active a = en.getValue();
			Entity e = a.level().getEntity(a.entity());
			ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
			if (e == null || !e.isAlive() || p == null) {
				if (e != null) e.discard();
				it.remove();
				continue;
			}
			boolean ridden = e.hasPassenger(p);
			if (ridden && a.kind().trail != null && tick % 3 == 0)
				a.level().sendParticles(a.kind().trail, e.getX(), e.getY() + 0.4, e.getZ(), 2, 0.3, 0.2, 0.3, 0.01);
			if (tick % 20 != 0) continue;
			// Laissée seule 30 s, ou trop loin de son cavalier : elle repart.
			a.idle()[0] = ridden ? 0 : a.idle()[0] + 1;
			if (a.idle()[0] >= 30 || e.level() != p.level() || e.distanceToSqr(p) > 64 * 64 || RpgDims.inInstance(p)) {
				e.discard();
				it.remove();
				p.sendOverlayMessage(Component.literal("Ta monture est repartie. Siffle pour la rappeler.").withStyle(ChatFormatting.GRAY));
			}
		}
	}
}
