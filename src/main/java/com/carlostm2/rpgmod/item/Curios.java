package com.carlostm2.rpgmod.item;

import com.carlostm2.rpgmod.RpgMod;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Objets insolites : des outils d'aventurier qui ne sont ni armes ni armures.
 * <ul>
 * <li><b>Grappin</b> : tire le joueur vers le bloc visé (24 blocs), recharge 3 s ;</li>
 * <li><b>Lanterne spectrale</b> : fait luire les créatures à 32 blocs pendant 15 s, recharge 30 s ;</li>
 * <li><b>Cloche du voyageur</b> : après 4 s d'immobilité, ramène au point d'apparition du monde, recharge 10 min ;</li>
 * <li><b>Pierre de rappel</b> : ramène au lieu de la dernière mort (usage unique) ;</li>
 * <li><b>Aimant à butin</b> : activé, attire les objets au sol à 7 blocs (clic droit pour basculer).</li>
 * </ul>
 */
public final class Curios {
	private Curios() {
	}

	public static Item GRAPPIN, LANTERNE_SPECTRALE, CLOCHE_DU_VOYAGEUR, PIERRE_DE_RAPPEL, AIMANT_A_BUTIN;
	public static final List<Item> ALL = new ArrayList<>();

	private static Item reg(String id, java.util.function.Function<Item.Properties, Item> f, Item.Properties p) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, RpgMod.id(id));
		Item it = Registry.register(BuiltInRegistries.ITEM, key, f.apply(p.setId(key)));
		ALL.add(it);
		return it;
	}

	public static void init() {
		GRAPPIN = reg("grappin", Grappin::new, new Item.Properties().stacksTo(1).durability(250).useCooldown(3f));
		LANTERNE_SPECTRALE = reg("lanterne_spectrale", Lanterne::new, new Item.Properties().stacksTo(1).useCooldown(30f));
		CLOCHE_DU_VOYAGEUR = reg("cloche_du_voyageur", Cloche::new, new Item.Properties().stacksTo(1).useCooldown(600f));
		PIERRE_DE_RAPPEL = reg("pierre_de_rappel", Rappel::new, new Item.Properties().stacksTo(16));
		AIMANT_A_BUTIN = reg("aimant_a_butin", Aimant::new, new Item.Properties().stacksTo(1));
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(srv -> {
			if (srv.getTickCount() % 5 != 0) return;
			for (ServerPlayer p : srv.getPlayerList().getPlayers()) magnet(p);
			CHANNEL.entrySet().removeIf(e -> tickChannel(srv, e.getKey(), e.getValue()));
		});
	}

	private static void msg(Player p, String s, ChatFormatting c) {
		if (p instanceof ServerPlayer sp) sp.sendOverlayMessage(Component.literal(s).withStyle(c));
	}

	// ------------------------------------------------------------------ grappin

	public static class Grappin extends Item {
		public Grappin(Properties p) {
			super(p);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
			Vec3 eye = player.getEyePosition(), end = eye.add(player.getLookAngle().scale(24));
			BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
			if (hit.getType() != HitResult.Type.BLOCK) {
				msg(player, "Le grappin ne trouve aucune prise.", ChatFormatting.GRAY);
				return InteractionResult.FAIL;
			}
			Vec3 to = hit.getLocation().subtract(player.position());
			Vec3 v = to.normalize().scale(Math.min(2.6, 0.9 + to.length() * 0.09)).add(0, 0.35, 0);
			player.setDeltaMovement(v);
			player.needsSync = true;
			if (player instanceof ServerPlayer sp) sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(sp));
			player.fallDistance = 0;
			for (int i = 0; i < 12; i++) {
				Vec3 q = eye.add(to.scale(i / 12.0));
				sl.sendParticles(ParticleTypes.CRIT, q.x, q.y, q.z, 1, 0, 0, 0, 0);
			}
			sl.playSound(null, player.blockPosition(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.PLAYERS, 1f, 0.6f);
			player.getItemInHand(hand).hurtAndBreak(1, player, hand == InteractionHand.MAIN_HAND ? net.minecraft.world.entity.EquipmentSlot.MAINHAND : net.minecraft.world.entity.EquipmentSlot.OFFHAND);
			return InteractionResult.SUCCESS;
		}
	}

	// ------------------------------------------------------------------ lanterne spectrale

	public static class Lanterne extends Item {
		public Lanterne(Properties p) {
			super(p);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
			int n = 0;
			for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(32), e -> e != player && e.isAlive())) {
				e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 300, 0));
				n++;
			}
			sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, player.getX(), player.getY() + 1, player.getZ(), 40, 1.5, 1, 1.5, 0.02);
			sl.playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1f, 1.6f);
			msg(player, "La lanterne révèle " + n + " créature" + (n > 1 ? "s" : "") + ".", ChatFormatting.AQUA);
			return InteractionResult.SUCCESS;
		}
	}

	// ------------------------------------------------------------------ cloche du voyageur

	private record Channel(Vec3 at, int left) {
	}

	private static final java.util.Map<java.util.UUID, Channel> CHANNEL = new java.util.HashMap<>();

	public static class Cloche extends Item {
		public Cloche(Properties p) {
			super(p);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
			CHANNEL.put(sp.getUUID(), new Channel(sp.position(), 80));
			msg(sp, "La cloche sonne… reste immobile 4 secondes.", ChatFormatting.GOLD);
			sp.level().playSound(null, sp.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 1f, 1.2f);
			return InteractionResult.SUCCESS;
		}
	}

	/** Vrai quand l'incantation est finie ou interrompue. */
	private static boolean tickChannel(net.minecraft.server.MinecraftServer srv, java.util.UUID id, Channel c) {
		ServerPlayer p = srv.getPlayerList().getPlayer(id);
		if (p == null || !p.isAlive()) return true;
		if (p.position().distanceToSqr(c.at()) > 0.5 || p.hurtTime > 0) {
			msg(p, "Le son de la cloche se dissipe.", ChatFormatting.GRAY);
			return true;
		}
		int left = c.left() - 5;
		((ServerLevel) p.level()).sendParticles(ParticleTypes.ENCHANT, p.getX(), p.getY() + 1, p.getZ(), 10, 0.5, 1, 0.5, 0.4);
		if (left > 0) {
			CHANNEL.put(id, new Channel(c.at(), left));
			return false;
		}
		// retour au point d'apparition du monde (la ville de départ)
		ServerLevel target = srv.overworld();
		net.minecraft.core.BlockPos pos = target.getRespawnData().pos();
		pos = target.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos);
		p.teleportTo(target, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, java.util.Set.of(), p.getYRot(), p.getXRot(), false);
		target.playSound(null, pos, SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 1f, 1f);
		msg(p, "Te voilà de retour.", ChatFormatting.GOLD);
		return true;
	}

	// ------------------------------------------------------------------ pierre de rappel

	public static class Rappel extends Item {
		public Rappel(Properties p) {
			super(p);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
			var death = sp.getLastDeathLocation();
			if (death.isEmpty()) {
				msg(sp, "La pierre reste froide : aucune mort récente.", ChatFormatting.GRAY);
				return InteractionResult.FAIL;
			}
			ServerLevel l = sp.level().getServer().getLevel(death.get().dimension());
			if (l == null) return InteractionResult.FAIL;
			var pos = death.get().pos();
			sp.teleportTo(l, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, java.util.Set.of(), sp.getYRot(), sp.getXRot(), false);
			if (!sp.isCreative()) sp.getItemInHand(hand).shrink(1);
			l.playSound(null, pos, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.PLAYERS, 1f, 1.2f);
			msg(sp, "La pierre te ramène là où tu es tombé.", ChatFormatting.LIGHT_PURPLE);
			return InteractionResult.SUCCESS;
		}
	}

	// ------------------------------------------------------------------ aimant à butin

	public static class Aimant extends Item {
		public Aimant(Properties p) {
			super(p);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			ItemStack st = player.getItemInHand(hand);
			boolean on = !Boolean.TRUE.equals(st.get(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE));
			st.set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, on);
			msg(player, on ? "Aimant activé." : "Aimant désactivé.", on ? ChatFormatting.GREEN : ChatFormatting.GRAY);
			return InteractionResult.SUCCESS;
		}
	}

	private static void magnet(ServerPlayer p) {
		boolean on = false;
		var inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize() && !on; i++) {
			ItemStack s = inv.getItem(i);
			if (s.getItem() == AIMANT_A_BUTIN && Boolean.TRUE.equals(s.get(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE))) on = true;
		}
		if (!on || p.isSpectator()) return;
		for (ItemEntity e : p.level().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(7))) {
			if (e.hasPickUpDelay()) continue;
			Vec3 d = p.position().add(0, 0.5, 0).subtract(e.position());
			e.setDeltaMovement(d.normalize().scale(0.45));
		}
	}
}
