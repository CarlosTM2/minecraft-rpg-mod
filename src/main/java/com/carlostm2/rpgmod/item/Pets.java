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
		POUSSIN("poussin", "Poussin", ItemRarity.COMMUN, () -> EntityTypes.CHICKEN, true, "#ffe070", "#ffa020", Stat.VITALITE, 2, Stat.CHANCE, 1),
		RENARDEAU("renardeau", "Renardeau", ItemRarity.RARE, () -> EntityTypes.FOX, true, "#e07a30", "#fff0e0", Stat.AGILITE, 5, null, 0),
		PERROQUET("perroquet", "Perroquet des îles", ItemRarity.RARE, () -> EntityTypes.PARROT, false, "#e03030", "#30a0e0", Stat.CHANCE, 5, null, 0),
		GRENOUILLE("grenouille", "Grenouille des marais", ItemRarity.RARE, () -> EntityTypes.FROG, false, "#c08040", "#70a040", Stat.FORCE, 5, null, 0),
		ABEILLE("abeille", "Abeille dorée", ItemRarity.EPIQUE, () -> EntityTypes.BEE, true, "#f0c030", "#2a2a2a", Stat.VITALITE, 4, Stat.CHANCE, 3),
		AXOLOTL("axolotl", "Axolotl", ItemRarity.EPIQUE, () -> EntityTypes.AXOLOTL, true, "#f0a0c0", "#d04080", Stat.VITALITE, 7, null, 0),
		ESPRIT("esprit", "Esprit lumineux", ItemRarity.LEGENDAIRE, () -> EntityTypes.ALLAY, false, "#60d0ff", "#e0ffff", Stat.SAGESSE, 6, Stat.INTELLIGENCE, 5);

		public final String id, name, shell, spots;
		public final ItemRarity rarity;
		final Supplier<EntityType<?>> type;
		final boolean baby;
		final Map<Stat, Integer> bonus = new EnumMap<>(Stat.class);

		Pet(String id, String name, ItemRarity rarity, Supplier<EntityType<?>> type, boolean baby, String shell, String spots, Stat s1, int v1, Stat s2, int v2) {
			this.id = id;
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

	/** Bonus de caractéristique du familier actif. */
	public static int bonus(Player p, Stat s) {
		Pet pet = activePet(p);
		return pet == null ? 0 : pet.bonus.getOrDefault(s, 0);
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
			sp.sendOverlayMessage(Component.literal(on ? pet.name + " t'accompagne (" + pet.bonusText() + ")." : pet.name + " retourne dans son œuf.")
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
			sp.sendSystemMessage(Component.literal("L'œuf éclot : " + pet.name + " (" + pet.rarity.displayName.toLowerCase() + ") !")
					.withStyle(st -> st.withColor(pet.rarity.color).withBold(true)));
			return InteractionResult.SUCCESS;
		}
	}
}
