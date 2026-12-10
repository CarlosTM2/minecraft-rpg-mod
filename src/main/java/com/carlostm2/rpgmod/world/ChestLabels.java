package com.carlostm2.rpgmod.world;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * Coffres de butin à palier et leur texte flottant :
 * <ul>
 *   <li>tant qu'il n'a pas été ouvert, un coffre de butin ne se casse pas en survie (on l'ouvre) ;</li>
 *   <li>à la première ouverture, son texte flottant disparaît ;</li>
 *   <li>si le coffre disparaît quand même (créatif, explosion), le texte est retiré, et au chargement d'un tronçon
 *       tout texte de coffre sans coffre dessous est supprimé (y compris ceux d'avant ce correctif).</li>
 * </ul>
 */
public final class ChestLabels {
	public static final String TAG = "rpgmod_coffre_butin";

	private ChestLabels() {
	}

	public static void init() {
		PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, be) -> {
			if (world.isClientSide() || !(state.getBlock() instanceof ChestBlock) || labels(world, pos).isEmpty()) return true;
			if (player.isCreative()) return true;
			if (player instanceof ServerPlayer sp)
				sp.sendOverlayMessage(Component.literal("Ce coffre de butin ne se casse pas : ouvre-le !").withStyle(ChatFormatting.GOLD));
			return false;
		});
		PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, be) -> {
			if (state.getBlock() instanceof ChestBlock) remove(world, pos);
		});
		ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
			if (isChestLabel(e) && !(level.getBlockState(chestUnder(e)).getBlock() instanceof ChestBlock)) e.discard();
		});
	}

	/** Texte de coffre : par étiquette, ou par son nom pour les coffres posés avant ce correctif. */
	public static boolean isChestLabel(Entity e) {
		if (!(e instanceof ArmorStand) || !e.entityTags().contains("rpgmod_label")) return false;
		if (e.entityTags().contains(TAG)) return true;
		return e.hasCustomName() && e.getCustomName().getString().startsWith("✦ Coffre de butin");
	}

	/** Le texte est posé 1,1 bloc au-dessus du coffre, et le porte-armure 1,8 bloc plus bas. */
	static BlockPos chestUnder(Entity e) {
		return BlockPos.containing(e.getX(), e.getY() + 0.7, e.getZ());
	}

	public static List<Entity> labels(Level l, BlockPos chest) {
		return l.getEntitiesOfClass(Entity.class, new AABB(chest).inflate(0.6, 1.5, 0.6),
				e -> isChestLabel(e) && chestUnder(e).equals(chest));
	}

	/** Retire le texte d'un coffre (ouvert ou disparu). */
	public static void remove(Level l, BlockPos chest) {
		for (Entity e : labels(l, chest)) e.discard();
	}

	public static void onOpened(ServerLevel l, BlockPos chest) {
		remove(l, chest);
	}
}
