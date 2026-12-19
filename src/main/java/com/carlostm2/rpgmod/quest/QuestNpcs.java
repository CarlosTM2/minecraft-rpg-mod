package com.carlostm2.rpgmod.quest;

import java.util.Optional;

import com.carlostm2.rpgmod.RpgMod;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * PNJ de quêtes hors des capitales : Ysolde, Gardienne des Seuils, à l'arrivée de chaque nouveau monde ; un crieur dans
 * certains villages. Et la Boussole de quête, qui pointe vers le donneur de quêtes le plus proche.
 */
public final class QuestNpcs {
	public static final String YSOLDE = "rpgmod_ysolde", CHECKED = "rpgmod_q_vu", CRIER = "rpgmod_crieur";
	public static Item BOUSSOLE;

	private QuestNpcs() {
	}

	public static void init() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, RpgMod.id("boussole_de_quete"));
		BOUSSOLE = Registry.register(BuiltInRegistries.ITEM, key, new CompassItem(new Item.Properties().setId(key).stacksTo(1)));
		// Dans les villages : un villageois sur six devient crieur (il donne les quêtes, comme l'aubergiste).
		ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
			if (!(e instanceof Villager v) || level.dimension() != Level.OVERWORLD || v.entityTags().contains(CHECKED)) return;
			for (String t : v.entityTags()) if (t.startsWith("rpgmod_")) return;
			v.addTag(CHECKED);
			if (v.isBaby() || level.getRandom().nextInt(6) != 0) return;
			v.addTag(QuestGivers.TAG);
			v.addTag(CRIER);
			v.setCustomName(Component.literal("✉ Crieur du village").withStyle(ChatFormatting.GOLD));
			v.setCustomNameVisible(true);
			v.setPersistenceRequired();
		});
	}

	/** Place Ysolde près de l'arrivée d'un monde si elle n'y est pas déjà. */
	public static void ensureYsolde(ServerLevel l, BlockPos spot) {
		if (!l.getEntitiesOfClass(Villager.class, new AABB(spot).inflate(48), v -> v.entityTags().contains(YSOLDE)).isEmpty()) return;
		Villager v = EntityTypes.VILLAGER.create(l, EntitySpawnReason.STRUCTURE);
		if (v == null) return;
		BlockPos at = spot.offset(2, 0, 2);
		if (!l.getBlockState(at).isAir() || l.getBlockState(at.below()).isAir()) at = spot;
		v.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		v.setNoAi(true);
		v.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE, -1, 4, false, false));
		v.setSilent(true);
		v.setPersistenceRequired();
		v.addTag(QuestGivers.TAG);
		v.addTag(YSOLDE);
		v.setCustomName(Component.literal("✦ Ysolde, Gardienne des Seuils").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
		v.setCustomNameVisible(true);
		l.addFreshEntity(v);
	}

	/** Donneur de quêtes connu le plus proche : PNJ chargés (crieurs, Ysolde, aubergistes), sinon la capitale la plus proche. */
	public static BlockPos nearestGiver(ServerPlayer p) {
		ServerLevel l = (ServerLevel) p.level();
		Entity best = null;
		for (Entity e : l.getEntities((Entity) null, p.getBoundingBox().inflate(512),
				e -> e.entityTags().contains(QuestGivers.TAG) || e.entityTags().contains("rpgmod_role_aubergiste")))
			if (best == null || e.distanceToSqr(p) < best.distanceToSqr(p)) best = e;
		if (best != null) return best.blockPosition();
		if (l.dimension() != Level.OVERWORLD) return null;
		BlockPos c = null;
		for (var k : com.carlostm2.rpgmod.kingdom.Kingdom.values()) {
			BlockPos x = com.carlostm2.rpgmod.kingdom.Kingdoms.capital(l, k);
			if (x != null && (c == null || x.distSqr(p.blockPosition()) < c.distSqr(p.blockPosition()))) c = x;
		}
		return c;
	}

	static class CompassItem extends Item {
		CompassItem(Properties p) {
			super(p);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
			ItemStack st = player.getItemInHand(hand);
			BlockPos t = nearestGiver(p);
			if (t == null) {
				p.sendOverlayMessage(Component.literal("L'aiguille tourne sans s'arrêter : aucun donneur de quêtes par ici.").withStyle(ChatFormatting.GRAY));
				st.remove(DataComponents.LODESTONE_TRACKER);
				return InteractionResult.SUCCESS;
			}
			st.set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(Optional.of(GlobalPos.of(level.dimension(), t)), false));
			p.sendOverlayMessage(Component.literal("Donneur de quêtes à " + (int) Math.sqrt(t.distSqr(p.blockPosition())) + " blocs.").withStyle(ChatFormatting.GOLD));
			p.getCooldowns().addCooldown(st, 40);
			return InteractionResult.SUCCESS;
		}
	}
}
