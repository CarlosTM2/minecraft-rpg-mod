package com.carlostm2.rpgmod.item;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.rpg.Stat;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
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
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Familiers : de petits compagnons qui flottent à l'épaule du joueur (à la Hypixel) et donnent un bonus de
 * caractéristiques. Un familier s'appelle et se renvoie d'un clic droit sur son œuf ; un seul à la fois. L'œuf actif
 * brille (c'est ce qui compte, côté client comme côté serveur, pour le bonus).
 */
public final class Pets {
	private Pets() {
	}

	public static final String TAG = "rpgmod_familier";

	public enum Pet {
		POUSSIN("poussin", "Poussin", ItemRarity.COMMUN, () -> EntityTypes.CHICKEN, true, "#ffe070", "#ffa020", Stat.VITALITE, 2, Stat.CHANCE, 1, "Chute lente quand tu tombes de haut."),
		RENARDEAU("renardeau", "Renardeau", ItemRarity.RARE, () -> EntityTypes.FOX, true, "#e07a30", "#fff0e0", Stat.AGILITE, 5, null, 0, "Ramasse les objets au sol à 6 blocs (8 au niveau 20)."),
		PERROQUET("perroquet", "Perroquet des îles", ItemRarity.RARE, () -> EntityTypes.PARROT, false, "#e03030", "#30a0e0", Stat.CHANCE, 5, null, 0, "30 % de chances de pièces en plus à chaque monstre tué."),
		GRENOUILLE("grenouille", "Grenouille des marais", ItemRarity.RARE, () -> EntityTypes.FROG, false, "#c08040", "#70a040", Stat.FORCE, 5, null, 0, "Saut amélioré permanent."),
		ABEILLE("abeille", "Abeille dorée", ItemRarity.EPIQUE, () -> EntityTypes.BEE, true, "#f0c030", "#2a2a2a", Stat.VITALITE, 4, Stat.CHANCE, 3, "Régénère 1 PV toutes les 4 s (2 au niveau 10+)."),
		AXOLOTL("axolotl", "Axolotl", ItemRarity.EPIQUE, () -> EntityTypes.AXOLOTL, true, "#f0a0c0", "#d04080", Stat.VITALITE, 7, null, 0, "Respiration aquatique, et régénération sous l'eau."),
		ESPRIT("esprit", "Esprit lumineux", ItemRarity.LEGENDAIRE, () -> EntityTypes.ALLAY, false, "#60d0ff", "#e0ffff", Stat.SAGESSE, 6, Stat.INTELLIGENCE, 5, "Régénère 1 % du mana max par seconde (+0,1 % par niveau)."),
		CHAUVE_SOURIS("chauve_souris", "Chauve-souris de l'ombre", ItemRarity.LEGENDAIRE, () -> EntityTypes.BAT, false, "#3a2a4a", "#a070c0", Stat.AGILITE, 7, Stat.CHANCE, 4,
				"Vision nocturne permanente (idéale dans le Royaume des Ombres et les cavernes)."),
		TORTUE("tortue", "Tortue ancienne", ItemRarity.LEGENDAIRE, () -> EntityTypes.TURTLE, true, "#4a8a40", "#c0a060", Stat.VITALITE, 9, null, 0,
				"Sous 30 % de PV : Résistance I (Résistance II au niveau 20+)."),
		DRAGONNET("dragonnet", "Dragonnet de braise", ItemRarity.MYTHIQUE, () -> EntityTypes.VEX, false, "#c03010", "#f0c040", Stat.FORCE, 8, Stat.INTELLIGENCE, 6,
				"Immunité au feu et à la lave, et +10 % de vitesse de déplacement.");

		public final String id, name, shell, spots, ability;
		public final ItemRarity rarity;
		final Supplier<EntityType<?>> type;
		final boolean baby;
		final Map<Stat, Integer> bonus = new EnumMap<>(Stat.class);

		Pet(String id, String name, ItemRarity rarity, Supplier<EntityType<?>> type, boolean baby, String shell, String spots, Stat s1, int v1, Stat s2, int v2, String ability) {
			this.id = id;
			this.ability = ability;
			this.name = name;
			this.rarity = rarity;
			this.type = type;
			this.baby = baby;
			this.shell = shell;
			this.spots = spots;
			bonus.put(s1, v1);
			if (s2 != null) bonus.put(s2, v2);
		}

		public Map<Stat, Integer> bonus() {
			return bonus;
		}

		public String bonusText() {
			StringBuilder b = new StringBuilder();
			for (var e : bonus.entrySet()) {
				if (b.length() > 0) b.append(", ");
				b.append("+").append(e.getValue()).append(" ").append(e.getKey().displayName);
			}
			return b.toString();
		}
	}

	private static final Map<Pet, Item> ITEMS = new EnumMap<>(Pet.class);
	private static final Map<Item, Pet> BY_ITEM = new HashMap<>();
	public static Item OEUF_MYSTERE;
	/** Familier invoqué par joueur (côté serveur). */
	private static final Map<UUID, Entity> OUT = new HashMap<>();

	public static void init() {
		for (Pet p : Pet.values()) {
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, RpgMod.id("familier_" + p.id));
			Item it = Registry.register(BuiltInRegistries.ITEM, key, new PetItem(new Item.Properties().setId(key).stacksTo(1), p));
			ITEMS.put(p, it);
			BY_ITEM.put(it, p);
			Curios.ALL.add(it);
		}
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, RpgMod.id("oeuf_mystere"));
		OEUF_MYSTERE = Registry.register(BuiltInRegistries.ITEM, key, new MysteryEgg(new Item.Properties().setId(key).stacksTo(16)));
		Curios.ALL.add(OEUF_MYSTERE);
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(Pets::tick);
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amount) -> !e.entityTags().contains(TAG));
		// Un familier rechargé depuis la sauvegarde (déconnexion brutale) est un orphelin : on le retire.
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents.ENTITY_LOAD.register((e, l) -> {
			if (e.entityTags().contains(TAG) && !OUT.containsValue(e)) e.discard();
		});
		net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((h, srv) -> dismiss(h.player.getUUID()));
		// XP du familier : 1 par monstre tué, 20 par boss ; le Perroquet rapporte des pièces.
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.register((e, src) -> {
			if (!(src.getEntity() instanceof ServerPlayer sp) || !(e instanceof net.minecraft.world.entity.monster.Enemy)) return;
			ItemStack st = activeStack(sp);
			Pet pet = of(st);
			if (pet == null) return;
			boolean boss = e instanceof com.carlostm2.rpgmod.mob.Bosses.Boss;
			int up = addXp(st, boss ? 20 : 1);
			if (up > 0) {
				com.carlostm2.rpgmod.net.Ui.say(sp, Component.literal("✦ " + pet.name + " passe au niveau " + up + " ! (" + bonusText(pet, up) + ")")
						.withStyle(st2 -> st2.withColor(pet.rarity.color).withBold(true)));
				sp.level().playSound(null, sp.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6f, 1.8f);
			}
			if (pet == Pet.PERROQUET && sp.getRandom().nextFloat() < 0.3f) {
				int lvl = com.carlostm2.rpgmod.world.MobLevels.get(e);
				Economy.give(sp, Math.max(1, Math.round(lvl * (1 + 0.05f * level(st)))));
			}
		});
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPING.register(srv -> {
			for (Entity e : OUT.values()) e.discard();
			OUT.clear();
		});
	}

	public static Item item(Pet p) {
		return ITEMS.get(p);
	}

	public static Pet of(ItemStack s) {
		return s.isEmpty() ? null : BY_ITEM.get(s.getItem());
	}

	public static boolean active(ItemStack s) {
		return of(s) != null && Boolean.TRUE.equals(s.get(DataComponents.ENCHANTMENT_GLINT_OVERRIDE));
	}

	/** Familier actif du joueur (œuf brillant dans l'inventaire), ou null. Fonctionne des deux côtés. */
	public static Pet activePet(Player p) {
		var inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) if (active(inv.getItem(i))) return of(inv.getItem(i));
		return null;
	}

	public static final int MAX_LEVEL = 20;

	/** Œuf actif de l'inventaire, ou vide. */
	public static ItemStack activeStack(Player p) {
		var inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) if (active(inv.getItem(i))) return inv.getItem(i);
		return ItemStack.EMPTY;
	}

	public static int xp(ItemStack s) {
		var cd = s.get(DataComponents.CUSTOM_DATA);
		return cd == null ? 0 : cd.copyTag().getIntOr("familier_xp", 0);
	}

	/** XP cumulée pour atteindre le niveau L (10·L·(L-1)) : niveau 2 à 20 XP, niveau 20 à 3 800. */
	public static int xpFor(int level) {
		return 10 * level * (level - 1);
	}

	public static int level(ItemStack s) {
		int x = xp(s), l = 1;
		while (l < MAX_LEVEL && x >= xpFor(l + 1)) l++;
		return l;
	}

	/** Ajoute de l'XP à l'œuf ; renvoie le nouveau niveau s'il a monté, sinon 0. */
	public static int addXp(ItemStack s, int amount) {
		int before = level(s);
		var tag = s.get(DataComponents.CUSTOM_DATA) == null ? new net.minecraft.nbt.CompoundTag() : s.get(DataComponents.CUSTOM_DATA).copyTag();
		tag.putInt("familier_xp", Math.min(xpFor(MAX_LEVEL), xp(s) + amount));
		s.set(DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
		int after = level(s);
		return after > before ? after : 0;
	}

	/** Bonus d'une caractéristique pour un œuf : la base, +10 % par niveau au-delà du premier (×2,9 au niveau 20). */
	public static int bonus(Pet pet, int level, Stat s) {
		int base = pet.bonus.getOrDefault(s, 0);
		return base == 0 ? 0 : (int) Math.round(base * (1 + 0.1 * (level - 1)));
	}

	/** Bonus de caractéristique du familier actif. */
	public static int bonus(Player p, Stat s) {
		ItemStack st = activeStack(p);
		Pet pet = of(st);
		return pet == null ? 0 : bonus(pet, level(st), s);
	}

	/** Tire un familier selon la rareté (commun 40, rare 15 chacun, épique 7, légendaire 2). */
	public static Pet roll(RandomSource r) {
		Map<Pet, Integer> w = new LinkedHashMap<>();
		for (Pet p : Pet.values())
			w.put(p, switch (p.rarity) {
				case COMMUN -> 40;
				case RARE -> 15;
				case EPIQUE -> 7;
				default -> 2;
			});
		int total = w.values().stream().mapToInt(Integer::intValue).sum(), k = r.nextInt(total);
		for (var e : w.entrySet()) {
			k -= e.getValue();
			if (k < 0) return e.getKey();
		}
		return Pet.POUSSIN;
	}

	public static void dismiss(UUID u) {
		Entity e = OUT.remove(u);
		if (e != null) e.discard();
	}

	private static void tick(MinecraftServer srv) {
		for (ServerPlayer p : srv.getPlayerList().getPlayers()) {
			Pet pet = p.isSpectator() || !p.isAlive() ? null : activePet(p);
			Entity cur = OUT.get(p.getUUID());
			if (pet == null) {
				if (cur != null) dismiss(p.getUUID());
				continue;
			}
			if (cur == null || cur.isRemoved() || cur.level() != p.level() || cur.getType() != pet.type.get()) {
				if (cur != null) dismiss(p.getUUID());
				cur = spawn((ServerLevel) p.level(), p, pet);
				if (cur == null) continue;
				OUT.put(p.getUUID(), cur);
			}
			follow(p, cur);
			if (p.tickCount % 20 == 0) ability(p, pet, level(activeStack(p)));
		}
	}

	public static String bonusText(Pet pet, int level) {
		StringBuilder b = new StringBuilder();
		for (Stat s : pet.bonus.keySet()) {
			if (b.length() > 0) b.append(", ");
			b.append("+").append(bonus(pet, level, s)).append(" ").append(s.displayName);
		}
		return b.toString();
	}

	/** Capacité du familier, appelée chaque seconde. */
	private static void ability(ServerPlayer p, Pet pet, int lvl) {
		switch (pet) {
			case POUSSIN -> {
				if (p.fallDistance > 4 && !p.onGround())
					p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOW_FALLING, 40, 0, false, false, true));
			}
			case RENARDEAU -> {
				double r = 6 + lvl / 10.0;
				for (var it : p.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(r)))
					if (!it.hasPickUpDelay()) it.setPos(p.getX(), p.getY() + 0.3, p.getZ());
			}
			case GRENOUILLE -> p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.JUMP_BOOST, 60, 0, false, false, true));
			case ABEILLE -> {
				if (p.tickCount % 80 == 0 && p.getHealth() < p.getMaxHealth()) p.heal(lvl >= 10 ? 2f : 1f);
			}
			case AXOLOTL -> {
				p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WATER_BREATHING, 60, 0, false, false, true));
				if (p.isInWater() && p.getHealth() < p.getMaxHealth()) p.heal(1f);
			}
			case CHAUVE_SOURIS -> p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.NIGHT_VISION, 300, 0, false, false, true));
			case TORTUE -> {
				if (p.getHealth() < p.getMaxHealth() * 0.3f)
					p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE, 40, lvl >= 20 ? 1 : 0, false, false, true));
			}
			case DRAGONNET -> {
				p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, 60, 0, false, false, true));
				p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SPEED, 60, 0, false, false, true));
			}
			case ESPRIT -> {
				var d = com.carlostm2.rpgmod.rpg.RpgAttachments.get(p);
				float max = com.carlostm2.rpgmod.rpg.Stats.maxMana(p);
				if (d.mana() < max) com.carlostm2.rpgmod.rpg.RpgAttachments.set(p, d.withMana(Math.min(max, d.mana() + max * (0.01f + 0.001f * lvl))));
			}
			default -> {
			}
		}
	}

	private static Entity spawn(ServerLevel l, ServerPlayer p, Pet pet) {
		Entity e = pet.type.get().create(l, EntitySpawnReason.MOB_SUMMONED);
		if (!(e instanceof Mob m)) return null;
		m.setNoAi(true);
		m.setNoGravity(true);
		m.setSilent(true);
		m.addTag(TAG);
		if (pet.baby && m instanceof AgeableMob a) a.setAge(-24000 * 50);
		m.setCustomName(Component.literal(pet.name + " de " + p.getName().getString()).withStyle(st -> st.withColor(pet.rarity.color)));
		m.setCustomNameVisible(false);
		var here = target(p, 0);
		m.setPos(here.x, here.y, here.z);
		l.addFreshEntity(m);
		l.sendParticles(ParticleTypes.HAPPY_VILLAGER, here.x, here.y + 0.3, here.z, 8, 0.3, 0.3, 0.3, 0);
		return m;
	}

	/** Point de l'épaule droite, légèrement en arrière, avec un balancement. */
	static net.minecraft.world.phys.Vec3 target(Player p, int age) {
		double yaw = Math.toRadians(p.getYRot());
		double rx = -Math.cos(yaw), rz = -Math.sin(yaw); // droite du joueur
		double bx = Math.sin(yaw), bz = -Math.cos(yaw); // arrière
		double bob = Math.sin(age * 0.12) * 0.12;
		return new net.minecraft.world.phys.Vec3(p.getX() + rx * 0.9 + bx * 0.5, p.getY() + 1.1 + bob, p.getZ() + rz * 0.9 + bz * 0.5);
	}

	private static void follow(Player p, Entity e) {
		var t = target(p, e.tickCount);
		var now = e.position();
		var next = now.distanceToSqr(t) > 64 ? t : now.lerp(t, 0.35);
		e.setPos(next.x, next.y, next.z);
		e.setYRot(p.getYRot());
		if (e instanceof Mob m) {
			m.setYHeadRot(p.getYHeadRot());
			m.setYBodyRot(p.getYRot());
		}
	}

	// ------------------------------------------------------------------ objets

	public static class PetItem extends Item {
		final Pet pet;

		public PetItem(Properties p, Pet pet) {
			super(p);
			this.pet = pet;
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
			ItemStack st = player.getItemInHand(hand);
			boolean on = !active(st);
			// un seul familier à la fois
			var inv = sp.getInventory();
			for (int i = 0; i < inv.getContainerSize(); i++) if (of(inv.getItem(i)) != null) inv.getItem(i).remove(DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
			if (on) st.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
			else dismiss(sp.getUUID());
			sp.sendOverlayMessage(Component.literal(on ? pet.name + " (niv. " + level(st) + ") t'accompagne : " + bonusText(pet, level(st)) + "." : pet.name + " retourne dans son œuf.")
					.withStyle(on ? ChatFormatting.GREEN : ChatFormatting.GRAY));
			level.playSound(null, sp.blockPosition(), on ? SoundEvents.CHICKEN_EGG : SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 1f, on ? 1.2f : 0.8f);
			return InteractionResult.SUCCESS;
		}
	}

	public static class MysteryEgg extends Item {
		public MysteryEgg(Properties p) {
			super(p);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			if (!(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
			Pet pet = roll(sp.getRandom());
			if (!sp.isCreative()) player.getItemInHand(hand).shrink(1);
			ItemStack out = new ItemStack(item(pet));
			if (!sp.getInventory().add(out) && !out.isEmpty()) sp.spawnAtLocation(sl, out);
			sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, sp.getX(), sp.getY() + 1.2, sp.getZ(), 30, 0.4, 0.5, 0.4, 0.2);
			sl.playSound(null, sp.blockPosition(), SoundEvents.TURTLE_EGG_HATCH, SoundSource.PLAYERS, 1f, 1f);
			com.carlostm2.rpgmod.net.Ui.say(sp, Component.literal("L'œuf éclot : " + pet.name + " (" + pet.rarity.displayName.toLowerCase() + ") !")
					.withStyle(st -> st.withColor(pet.rarity.color).withBold(true)));
			return InteractionResult.SUCCESS;
		}
	}
}
