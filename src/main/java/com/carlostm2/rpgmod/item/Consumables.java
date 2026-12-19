package com.carlostm2.rpgmod.item;

import com.carlostm2.rpgmod.RpgMod;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Objets pratiques : parchemin de retour (vers la capitale la plus proche, après 3 s immobile), parchemin de groupe
 * (vers le chef). Les potions existent déjà côté alchimie.
 */
public final class Consumables {
	public static Item RETOUR, GROUPE, FOYER;
	/** Point de foyer du joueur : "dimension|x|y|z". */
	public static final net.fabricmc.fabric.api.attachment.v1.AttachmentType<String> HOME = net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry.create(
			RpgMod.id("foyer"), b -> b.persistent(com.mojang.serialization.Codec.STRING).copyOnDeath());

	private Consumables() {
	}

	@FunctionalInterface
	interface Effect {
		boolean apply(ServerPlayer p);
	}

	static class Use extends Item {
		private final Effect effect;
		private final int cooldown;

		Use(Properties p, Effect effect, int cooldown) {
			super(p);
			this.effect = effect;
			this.cooldown = cooldown;
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			ItemStack st = player.getItemInHand(hand);
			if (level.isClientSide()) return InteractionResult.SUCCESS;
			if (player instanceof ServerPlayer sp && effect.apply(sp)) {
				if (!sp.isCreative()) st.shrink(1);
				sp.getCooldowns().addCooldown(st, cooldown);
			}
			return InteractionResult.SUCCESS;
		}
	}

	private static Item reg(String id, Effect e, int cooldown, int stack) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, RpgMod.id(id));
		return Registry.register(BuiltInRegistries.ITEM, key, new Use(new Item.Properties().setId(key).stacksTo(stack), e, cooldown));
	}

	public static void init() {
		RETOUR = reg("parchemin_de_retour", Consumables::goHome, 20 * 30, 16);
		GROUPE = reg("parchemin_de_groupe", Consumables::goLeader, 20 * 30, 16);
		// Pierre de foyer : réutilisable. Accroupi : fixer le foyer ici ; sinon : y retourner (3 s immobile), recharge 10 min.
		ResourceKey<Item> fk = ResourceKey.create(Registries.ITEM, RpgMod.id("pierre_de_foyer"));
		FOYER = Registry.register(BuiltInRegistries.ITEM, fk, new Item(new Item.Properties().setId(fk).stacksTo(1)) {
			@Override
			public InteractionResult use(Level level, Player player, InteractionHand hand) {
				if (level.isClientSide() || !(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
				ItemStack st = player.getItemInHand(hand);
				var at = (net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) sp;
				if (sp.isShiftKeyDown()) {
					if (com.carlostm2.rpgmod.world.RpgDims.inInstance(sp)) {
						sp.sendOverlayMessage(Component.literal("Impossible de fixer ton foyer ici.").withStyle(ChatFormatting.RED));
						return InteractionResult.SUCCESS;
					}
					at.setAttached(HOME, sp.level().dimension().identifier() + "|" + sp.getX() + "|" + sp.getY() + "|" + sp.getZ());
					sp.sendOverlayMessage(Component.literal("Foyer fixé ici.").withStyle(ChatFormatting.GOLD));
					return InteractionResult.SUCCESS;
				}
				String h = at.getAttached(HOME);
				if (h == null) {
					sp.sendOverlayMessage(Component.literal("Pas de foyer : accroupi + clic droit pour le fixer.").withStyle(ChatFormatting.GRAY));
					return InteractionResult.SUCCESS;
				}
				String[] f = h.split("\\|");
				ServerLevel dest = sp.level().getServer().getLevel(ResourceKey.create(Registries.DIMENSION, net.minecraft.resources.Identifier.parse(f[0])));
				if (dest == null) return InteractionResult.SUCCESS;
				double x = Double.parseDouble(f[1]), y = Double.parseDouble(f[2]), z = Double.parseDouble(f[3]);
				if (channel(sp, () -> com.carlostm2.rpgmod.dungeon.DungeonInstance.tp(sp, dest, x, y, z))) sp.getCooldowns().addCooldown(st, 20 * 600);
				return InteractionResult.SUCCESS;
			}
		});
	}

	private static void fx(ServerPlayer p, net.minecraft.core.particles.ParticleOptions o, net.minecraft.sounds.SoundEvent s) {
		((ServerLevel) p.level()).sendParticles(o, p.getX(), p.getY() + 1, p.getZ(), 12, 0.4, 0.5, 0.4, 0.05);
		p.level().playSound(null, p.blockPosition(), s, SoundSource.PLAYERS, 1f, 1f);
	}

	/** Téléportation après 3 s sans bouger (annulée si on bouge ou si on est en instance). */
	private static boolean channel(ServerPlayer p, Runnable go) {
		if (com.carlostm2.rpgmod.dungeon.Dungeons.instanceOf(p) != null || com.carlostm2.rpgmod.raid.Raids.instanceOf(p) != null
				|| com.carlostm2.rpgmod.tower.Towers.instanceOf(p) != null) {
			p.sendOverlayMessage(Component.literal("Impossible ici.").withStyle(ChatFormatting.RED));
			return false;
		}
		var start = p.position();
		p.sendOverlayMessage(Component.literal("Ne bouge pas… (3 s)").withStyle(ChatFormatting.AQUA));
		com.carlostm2.rpgmod.spell.Tasks.later(60, () -> {
			if (!p.isAlive() || p.position().distanceToSqr(start) > 1) {
				p.sendOverlayMessage(Component.literal("Téléportation annulée.").withStyle(ChatFormatting.GRAY));
				return;
			}
			go.run();
		});
		((ServerLevel) p.level()).sendParticles(net.minecraft.core.particles.ParticleTypes.PORTAL, p.getX(), p.getY() + 1, p.getZ(), 60, 0.5, 1, 0.5, 0.3);
		return true;
	}

	private static boolean goHome(ServerPlayer p) {
		ServerLevel ow = p.level().getServer().overworld();
		BlockPos best = null;
		for (var k : com.carlostm2.rpgmod.kingdom.Kingdom.values()) {
			BlockPos c = com.carlostm2.rpgmod.kingdom.Kingdoms.capital(ow, k);
			if (c != null && (best == null || (p.level() == ow && c.distSqr(p.blockPosition()) < best.distSqr(p.blockPosition())))) best = c;
		}
		BlockPos dest = best != null ? best.offset(0, 0, 8) : ow.getRespawnData().pos();
		return channel(p, () -> {
			int y = ow.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, dest.getX(), dest.getZ());
			com.carlostm2.rpgmod.dungeon.DungeonInstance.tp(p, ow, dest.getX() + 0.5, y, dest.getZ() + 0.5);
		});
	}

	private static boolean goLeader(ServerPlayer p) {
		var ids = com.carlostm2.rpgmod.party.Parties.memberIds(p);
		if (ids.size() < 2) {
			p.sendOverlayMessage(Component.literal("Tu n'es pas en groupe.").withStyle(ChatFormatting.RED));
			return false;
		}
		ServerPlayer leader = p.level().getServer().getPlayerList().getPlayer(com.carlostm2.rpgmod.party.Parties.leaderOf(p));
		if (leader == null || leader == p) {
			p.sendOverlayMessage(Component.literal("Le chef est absent (ou c'est toi).").withStyle(ChatFormatting.RED));
			return false;
		}
		return channel(p, () -> com.carlostm2.rpgmod.dungeon.DungeonInstance.tp(p, (ServerLevel) leader.level(), leader.getX(), leader.getY(), leader.getZ()));
	}
}
