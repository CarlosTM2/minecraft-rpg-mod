package com.carlostm2.rpgmod.item;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.rpg.RpgData;
import com.carlostm2.rpgmod.rpg.Stats;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Objets de chasse au trésor :
 * <ul>
 * <li><b>Carte au trésor</b> : au premier usage, un coffre est enterré à 80-160 blocs ; chaque usage donne la direction et
 * la distance ; à moins de 3 blocs, la carte se consume et déterre le coffre (butin de ton niveau, ×3).</li>
 * <li><b>Fiole d'étoile</b> : rend tout le mana et donne Vision nocturne pendant 3 minutes.</li>
 * <li><b>Longue-vue</b> : marque d'une lueur les monstres à 64 blocs dans la direction visée.</li>
 * </ul>
 */
public final class Treasure {
	private Treasure() {
	}

	public static Item CARTE_AU_TRESOR, FIOLE_D_ETOILE, LONGUE_VUE, BAGUETTE_DE_SOURCIER;

	private static Item reg(String id, java.util.function.Function<Item.Properties, Item> f, Item.Properties p) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, RpgMod.id(id));
		Item it = Registry.register(BuiltInRegistries.ITEM, key, f.apply(p.setId(key)));
		Curios.ALL.add(it);
		return it;
	}

	public static void init() {
		CARTE_AU_TRESOR = reg("carte_au_tresor", Carte::new, new Item.Properties().stacksTo(1).useCooldown(1f));
		FIOLE_D_ETOILE = reg("fiole_d_etoile", Fiole::new, new Item.Properties().stacksTo(16));
		LONGUE_VUE = reg("longue_vue", LongueVue::new, new Item.Properties().stacksTo(1).useCooldown(20f));
		BAGUETTE_DE_SOURCIER = reg("baguette_de_sourcier", Baguette::new, new Item.Properties().stacksTo(1).useCooldown(15f));
	}

	private static void msg(Player p, String s, ChatFormatting c) {
		if (p instanceof ServerPlayer sp) sp.sendOverlayMessage(Component.literal(s).withStyle(c));
	}

	// ------------------------------------------------------------------ carte au trésor

	/** Position du trésor enregistrée sur la carte, ou null si la carte est vierge. */
	public static BlockPos target(ItemStack map) {
		CustomData cd = map.get(DataComponents.CUSTOM_DATA);
		if (cd == null) return null;
		CompoundTag t = cd.copyTag();
		if (!t.contains("tresor_x")) return null;
		return new BlockPos(t.getIntOr("tresor_x", 0), t.getIntOr("tresor_y", 0), t.getIntOr("tresor_z", 0));
	}

	/** Enterre un coffre à 80-160 blocs du joueur, rempli pour son niveau, et l'inscrit sur la carte. */
	public static BlockPos bury(ServerLevel l, Player p, ItemStack map, RandomSource r) {
		double a = r.nextDouble() * Math.PI * 2;
		int d = 80 + r.nextInt(81);
		int x = p.getBlockX() + (int) Math.round(Math.cos(a) * d), z = p.getBlockZ() + (int) Math.round(Math.sin(a) * d);
		l.getChunk(x >> 4, z >> 4); // génère et charge le tronçon : sans lui, la hauteur vaut le fond du monde
		int top = l.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z);
		BlockPos chest = new BlockPos(x, top - 3, z);
		l.setBlock(chest, Blocks.CHEST.defaultBlockState(), 2);
		int lvl = Math.max(1, RpgAttachments.get(p).level());
		for (int k = 0; k < 3; k++) com.carlostm2.rpgmod.world.Ruins.fill(l, chest, lvl, r);
		CompoundTag t = new CompoundTag();
		t.putInt("tresor_x", x);
		t.putInt("tresor_y", chest.getY());
		t.putInt("tresor_z", z);
		map.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
		map.set(DataComponents.CUSTOM_NAME, Component.literal("Carte au trésor (" + x + ", " + z + ")").withStyle(ChatFormatting.GOLD));
		return chest;
	}

	static String heading(double dx, double dz) {
		String[] n = {"à l'est", "au sud-est", "au sud", "au sud-ouest", "à l'ouest", "au nord-ouest", "au nord", "au nord-est"};
		double a = Math.toDegrees(Math.atan2(dz, dx));
		return n[Math.floorMod((int) Math.round(a / 45.0), 8)];
	}

	public static class Carte extends Item {
		public Carte(Properties p) {
			super(p);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
			ItemStack map = player.getItemInHand(hand);
			BlockPos t = target(map);
			if (t == null) {
				t = bury(sl, player, map, sl.getRandom());
				sl.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 0.8f);
			}
			double dx = t.getX() + 0.5 - player.getX(), dz = t.getZ() + 0.5 - player.getZ();
			int dist = (int) Math.sqrt(dx * dx + dz * dz);
			if (dist <= 3) {
				dig(sl, t);
				if (!player.isCreative()) map.shrink(1);
				msg(player, "✦ Le trésor est là ! La carte tombe en poussière.", ChatFormatting.GOLD);
				return InteractionResult.SUCCESS;
			}
			msg(player, "La croix rouge est " + heading(dx, dz) + ", à " + dist + " blocs.", dist < 20 ? ChatFormatting.YELLOW : ChatFormatting.GRAY);
			// Trace de particules vers le trésor.
			var v = new net.minecraft.world.phys.Vec3(dx, 0, dz).normalize();
			for (int i = 1; i <= 8; i++)
				sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX() + v.x * i, player.getY() + 1.2, player.getZ() + v.z * i, 1, 0, 0, 0, 0);
			return InteractionResult.SUCCESS;
		}
	}

	/** Déterre le coffre : creuse au-dessus, particules et son. */
	public static void dig(ServerLevel l, BlockPos chest) {
		for (int y = chest.getY() + 1; y <= chest.getY() + 4; y++) {
			BlockPos p = new BlockPos(chest.getX(), y, chest.getZ());
			if (!l.getBlockState(p).isAir() && !l.getBlockState(p).is(Blocks.CHEST)) l.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
		}
		if (!l.getBlockState(chest).is(Blocks.CHEST)) l.setBlock(chest, Blocks.CHEST.defaultBlockState(), 2);
		l.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, chest.getX() + 0.5, chest.getY() + 1.5, chest.getZ() + 0.5, 40, 0.5, 0.8, 0.5, 0.3);
		l.playSound(null, chest, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1f, 0.7f);
	}

	// ------------------------------------------------------------------ fiole d'étoile

	public static class Fiole extends Item {
		public Fiole(Properties p) {
			super(p);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
			RpgData d = RpgAttachments.get(sp);
			RpgAttachments.set(sp, d.withMana(Stats.maxMana(sp)));
			sp.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 3600, 0, false, false, true));
			sl.sendParticles(ParticleTypes.END_ROD, sp.getX(), sp.getY() + 1, sp.getZ(), 20, 0.4, 0.6, 0.4, 0.05);
			sl.playSound(null, sp.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 1.4f);
			if (!sp.isCreative()) player.getItemInHand(hand).shrink(1);
			msg(sp, "La lumière des étoiles emplit ton esprit.", ChatFormatting.AQUA);
			return InteractionResult.SUCCESS;
		}
	}

	// ------------------------------------------------------------------ baguette de sourcier

	/** Fait jaillir des étincelles sur les minerais à 8 blocs autour du joueur, et dit lequel est le plus proche. */
	public static class Baguette extends Item {
		public Baguette(Properties p) {
			super(p);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
			BlockPos c = player.blockPosition();
			int n = 0;
			double best = 1e9;
			String bestName = null;
			for (BlockPos p : BlockPos.betweenClosed(c.offset(-8, -8, -8), c.offset(8, 8, 8))) {
				var st = sl.getBlockState(p);
				if (!st.is(net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags.ORES)) continue;
				n++;
				if (n <= 60) sl.sendParticles(ParticleTypes.WAX_ON, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 4, 0.3, 0.3, 0.3, 0);
				double d = p.distSqr(c);
				if (d < best) {
					best = d;
					bestName = st.getBlock().getName().getString();
				}
			}
			sl.playSound(null, c, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1f, n > 0 ? 1.6f : 0.6f);
			msg(player, n == 0 ? "La baguette reste immobile." : "La baguette frémit : " + n + " filon" + (n > 1 ? "s" : "") + " ; le plus proche : "
					+ bestName + " (" + (int) Math.sqrt(best) + " blocs).", n == 0 ? ChatFormatting.GRAY : ChatFormatting.GOLD);
			return InteractionResult.SUCCESS;
		}
	}

	// ------------------------------------------------------------------ longue-vue

	public static class LongueVue extends Item {
		public LongueVue(Properties p) {
			super(p);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
			var look = player.getLookAngle();
			int n = 0;
			for (var e : sl.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, player.getBoundingBox().inflate(64),
					e -> e != player && e instanceof net.minecraft.world.entity.monster.Enemy)) {
				var to = e.position().subtract(player.position()).normalize();
				if (to.dot(look) > 0.85) {
					e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 400, 0));
					n++;
				}
			}
			sl.playSound(null, player.blockPosition(), SoundEvents.SPYGLASS_USE, SoundSource.PLAYERS, 1f, 1f);
			msg(player, n == 0 ? "Rien à l'horizon." : n + " créature" + (n > 1 ? "s" : "") + " repérée" + (n > 1 ? "s" : "") + " au loin.",
					n == 0 ? ChatFormatting.GRAY : ChatFormatting.YELLOW);
			return InteractionResult.SUCCESS;
		}
	}
}
