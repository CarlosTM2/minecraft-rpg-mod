package com.carlostm2.rpgmod.mob;

import com.carlostm2.rpgmod.RpgMod;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Mimiques : une petite part des coffres de butin sont des monstres. À l'ouverture, le coffre se jette sur le joueur ;
 * vaincu, il rend tout son contenu, plus de l'or et parfois une carte au trésor.
 */
public final class Mimics {
	public static final net.fabricmc.fabric.api.attachment.v1.AttachmentType<List<Long>> MIMICS =
			net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry.create(RpgMod.id("mimiques"), b -> b
					.persistent(com.mojang.serialization.Codec.LONG.listOf())
					.initializer(ArrayList::new));
	/** Chance qu'un coffre rempli soit une mimique. */
	public static final float CHANCE = 0.05f;
	private static final Map<Mob, List<ItemStack>> HOARD = new WeakHashMap<>();

	private Mimics() {
	}

	public static void init() {
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.register((e, src) -> {
			if (!(e instanceof Mob m) || !(e.level() instanceof ServerLevel sl)) return;
			List<ItemStack> items = HOARD.remove(m);
			if (items == null) return;
			for (ItemStack st : items) m.spawnAtLocation(sl, st);
			m.spawnAtLocation(sl, new ItemStack(net.minecraft.world.item.Items.GOLD_INGOT, 2 + sl.getRandom().nextInt(4)));
			if (sl.getRandom().nextFloat() < 0.4f) m.spawnAtLocation(sl, new ItemStack(com.carlostm2.rpgmod.item.Treasure.CARTE_AU_TRESOR));
		});
	}

	static net.fabricmc.fabric.api.attachment.v1.AttachmentTarget at(ServerLevel l) {
		return (net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) l;
	}

	/** Marque (ou non) un coffre fraîchement rempli comme mimique. */
	public static void maybeMark(ServerLevel l, BlockPos chest, RandomSource r) {
		if (r.nextFloat() >= CHANCE) return;
		mark(l, chest);
	}

	public static void mark(ServerLevel l, BlockPos chest) {
		List<Long> list = new ArrayList<>(at(l).getAttachedOrCreate(MIMICS));
		if (list.contains(chest.asLong())) return;
		list.add(chest.asLong());
		if (list.size() > 4000) list.remove(0);
		at(l).setAttached(MIMICS, list);
	}

	public static void unmark(ServerLevel l, BlockPos chest) {
		List<Long> list = at(l).getAttached(MIMICS);
		if (list == null || !list.contains(chest.asLong())) return;
		List<Long> nl = new ArrayList<>(list);
		nl.remove(Long.valueOf(chest.asLong()));
		at(l).setAttached(MIMICS, nl);
	}

	public static boolean isMimic(ServerLevel l, BlockPos chest) {
		List<Long> list = at(l).getAttached(MIMICS);
		return list != null && list.contains(chest.asLong());
	}

	/** Le coffre s'éveille : il disparaît, la mimique apparaît avec son contenu. Renvoie la mimique (ou null). */
	public static Mob awaken(ServerLevel l, BlockPos chest, ServerPlayer p) {
		List<Long> list = new ArrayList<>(at(l).getAttachedOrCreate(MIMICS));
		list.remove(Long.valueOf(chest.asLong()));
		at(l).setAttached(MIMICS, list);
		List<ItemStack> items = new ArrayList<>();
		if (l.getBlockEntity(chest) instanceof Container c) {
			for (int i = 0; i < c.getContainerSize(); i++) if (!c.getItem(i).isEmpty()) items.add(c.getItem(i).copy());
			c.clearContent();
		}
		l.setBlock(chest, Blocks.AIR.defaultBlockState(), 3);
		var def = Bestiary.DEFS.stream().filter(d -> d.id().equals("mimique")).findFirst().orElse(null);
		if (def == null) return null;
		Mob m = Bestiary.type(def).create(l, EntitySpawnReason.MOB_SUMMONED);
		if (m == null) return null;
		m.setPos(chest.getX() + 0.5, chest.getY(), chest.getZ() + 0.5);
		m.setPersistenceRequired();
		if (p != null) m.setTarget(p);
		l.addFreshEntity(m);
		HOARD.put(m, items);
		l.playSound(null, chest, SoundEvents.CHEST_OPEN, SoundSource.HOSTILE, 1.2f, 0.5f);
		l.playSound(null, chest, SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 0.8f, 1.6f);
		l.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, chest.getX() + 0.5, chest.getY() + 0.8, chest.getZ() + 0.5, 20, 0.4, 0.3, 0.4, 0.02);
		if (p != null) p.sendOverlayMessage(Component.literal("Le coffre a des dents ! C'est une mimique !").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
		return m;
	}

	/** Pour les tests : butin gardé par une mimique. */
	public static List<ItemStack> hoard(Mob m) {
		return HOARD.get(m);
	}
}
