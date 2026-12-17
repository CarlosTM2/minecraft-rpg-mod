package com.carlostm2.rpgmod.item;

import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.world.MobLevels;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.function.Supplier;

/** Sceau de convocation : invoque un boss devant soi, au niveau du joueur (au moins celui du boss). */
public class SummonSealItem extends Item {
	private final Supplier<EntityType<? extends Mob>> boss;
	public final int minLevel;
	public final String bossName;

	public SummonSealItem(Properties properties, Supplier<EntityType<? extends Mob>> boss, int minLevel, String bossName) {
		super(properties);
		this.boss = boss;
		this.minLevel = minLevel;
		this.bossName = bossName;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
		Mob mob = boss.get().create(sl, EntitySpawnReason.MOB_SUMMONED);
		if (mob == null) return InteractionResult.FAIL;
		Vec3 look = p.getLookAngle();
		Vec3 at = p.position().add(new Vec3(look.x, 0, look.z).normalize().scale(6));
		mob.setPos(at.x, p.getY(), at.z);
		int lvl = Math.max(minLevel, Math.min(com.carlostm2.rpgmod.rpg.Progression.MAX_LEVEL, RpgAttachments.get(p).level()));
		((AttachmentTarget) mob).setAttached(MobLevels.LEVEL, lvl);
		MobLevels.apply(mob, lvl);
		mob.setHealth(mob.getMaxHealth());
		mob.setTarget(p);
		sl.addFreshEntity(mob);
		sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, p.getY() + 1, at.z, 1, 0, 0, 0, 0);
		sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, p.getY() + 1, at.z, 60, 1.5, 2, 1.5, 0.05);
		sl.playSound(null, p.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1f, 0.8f);
		for (ServerPlayer o : sl.players()) {
			if (o.distanceToSqr(p) < 64 * 64) {
				com.carlostm2.rpgmod.net.Ui.say(o, Component.literal(p.getName().getString() + " a invoqué " + bossName + " (niveau " + lvl + ") !")
						.withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
			}
		}
		if (!p.isCreative()) player.getItemInHand(hand).shrink(1);
		return InteractionResult.SUCCESS;
	}
}
