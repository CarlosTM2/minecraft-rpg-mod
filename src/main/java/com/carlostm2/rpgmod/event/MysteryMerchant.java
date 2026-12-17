package com.carlostm2.rpgmod.event;

import com.carlostm2.rpgmod.item.Economy;
import com.carlostm2.rpgmod.item.FreeGear;
import com.carlostm2.rpgmod.item.ItemRarity;
import com.carlostm2.rpgmod.item.RpgItems;
import com.carlostm2.rpgmod.kingdom.Kingdoms;
import com.carlostm2.rpgmod.rpg.RpgAttachments;
import com.carlostm2.rpgmod.world.RpgDims;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Le marchand mystérieux : toutes les 60 à 90 minutes, il apparaît près d'un joueur pour 10 minutes avec
 * quatre offres rares (une seule fois chacune) : objet unique, équipement légendaire, clés, élixirs…
 */
public final class MysteryMerchant {
	public static final String TAG = "rpgmod_mystere";

	record Offer(String label, int price, Supplier<ItemStack> give) {
	}

	private static Mob merchant;
	private static long leaves;
	private static final List<Offer> OFFERS = new ArrayList<>();
	private static final List<Boolean> SOLD = new ArrayList<>();

	private MysteryMerchant() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(MysteryMerchant::tick);
		// Rien ne passe d'une sauvegarde à l'autre (solo : on peut ouvrir plusieurs mondes dans la même session).
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			merchant = null;
			OFFERS.clear();
			SOLD.clear();
		});
	}

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % 20 != 0) return;
		ServerLevel ow = server.overworld();
		long now = ow.getGameTime();
		long next = WorldClock.next(ow, "marchand_mysterieux", 60, 90);
		if (merchant != null) {
			if (merchant.isRemoved()) merchant = null;
			else {
				ow.sendParticles(ParticleTypes.WITCH, merchant.getX(), merchant.getY() + 2.2, merchant.getZ(), 3, 0.3, 0.3, 0.3, 0);
				if (now > leaves) {
					ow.sendParticles(ParticleTypes.LARGE_SMOKE, merchant.getX(), merchant.getY() + 1, merchant.getZ(), 30, 0.4, 0.8, 0.4, 0.02);
					for (ServerPlayer p : ow.players()) if (p.distanceToSqr(merchant) < 100 * 100)
						com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Le marchand mystérieux a disparu dans un nuage de fumée.").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
					merchant.discard();
					merchant = null;
				}
			}
			return;
		}
		if (now < next) return;
		WorldClock.reschedule(ow, "marchand_mysterieux", 60, 90);
		List<ServerPlayer> ps = new ArrayList<>();
		for (ServerPlayer p : ow.players()) if (!RpgDims.inInstance(p) && !p.isSpectator()) ps.add(p);
		if (!ps.isEmpty()) spawnNear(ow, ps.get(ow.getRandom().nextInt(ps.size())));
	}

	/** Fait apparaître le marchand près du joueur (public pour les tests). */
	public static Mob spawnNear(ServerLevel ow, ServerPlayer p) {
		RandomSource r = ow.getRandom();
		double ang = r.nextDouble() * Math.PI * 2;
		int x = (int) (p.getX() + Math.cos(ang) * 12), z = (int) (p.getZ() + Math.sin(ang) * 12);
		int y = ow.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		Mob m = EntityTypes.WANDERING_TRADER.create(ow, EntitySpawnReason.EVENT);
		if (m == null) return null;
		m.setPos(x + 0.5, y, z + 0.5);
		m.setNoAi(true);
		m.setPersistenceRequired();
		m.setCustomName(Component.literal("✦ Marchand mystérieux ✦").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD));
		m.setCustomNameVisible(true);
		m.addTag(Kingdoms.NPC_TAG);
		m.addTag(TAG);
		ow.addFreshEntity(m);
		merchant = m;
		leaves = ow.getGameTime() + 20L * 60 * 10;
		rollOffers(r, RpgAttachments.get(p).level(), p);
		ow.playSound(null, BlockPos.containing(m.position()), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.NEUTRAL, 1f, 0.8f);
		for (ServerPlayer o : ow.players()) if (o.distanceToSqr(m) < 200 * 200) {
			com.carlostm2.rpgmod.net.Ui.say(o, Component.literal("✦ Un marchand mystérieux est apparu en " + x + " " + y + " " + z + ". Il repart dans 10 minutes.")
					.withStyle(ChatFormatting.LIGHT_PURPLE));
		}
		return m;
	}

	private static void rollOffers(RandomSource r, int level, ServerPlayer p) {
		OFFERS.clear();
		SOLD.clear();
		int lvl = Math.max(5, Math.min(com.carlostm2.rpgmod.rpg.Progression.MAX_LEVEL, level));
		List<Offer> pool = new ArrayList<>();
		ItemStack unique = FreeGear.randomUniqueAtLeast(lvl, ItemRarity.EPIQUE, r);
		if (!unique.isEmpty()) pool.add(new Offer("Objet unique : " + unique.getHoverName().getString(), 3000 + lvl * lvl * 12, unique::copy));
		ItemStack leg = RpgItems.create(com.carlostm2.rpgmod.prof.Recipes.classWeapon(p), lvl, ItemRarity.LEGENDAIRE, r);
		pool.add(new Offer("Arme légendaire de ta classe (niv. " + lvl + ")", 8000 + lvl * lvl * 25, leg::copy));
		ItemStack armor = FreeGear.armor(r.nextInt(4), lvl, r.nextFloat() < 0.15f ? ItemRarity.LEGENDAIRE : ItemRarity.EPIQUE, r);
		pool.add(new Offer("Armure : " + armor.getHoverName().getString(), 1500 + lvl * lvl * 8, armor::copy));
		var dungeons = com.carlostm2.rpgmod.dungeon.Dungeons.all();
		var d = dungeons.get(r.nextInt(dungeons.size()));
		pool.add(new Offer("3 clés : " + d.name(), 300 + d.level() * d.level() * 4, () -> {
			ItemStack k = com.carlostm2.rpgmod.dungeon.Dungeons.keyStack(d.id());
			k.setCount(3);
			return k;
		}));
		var raids = com.carlostm2.rpgmod.raid.Raids.all();
		var rd = raids.get(r.nextInt(raids.size()));
		pool.add(new Offer("Sceau de raid : " + rd.name(), 1500 + rd.level() * rd.level() * 4, () -> com.carlostm2.rpgmod.raid.Raids.keyStack(rd.id())));
		for (var pot : com.carlostm2.rpgmod.prof.Recipes.POTIONS) {
			if (net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(pot).getPath().equals("elixir_de_chance")) {
				pool.add(new Offer("4 Élixirs de chance", 1200, () -> new ItemStack(pot, 4)));
			}
		}
		pool.add(new Offer("Sceau de renaissance (moitié prix)", 25000, () -> new ItemStack(Economy.SCEAU_RENAISSANCE)));
		java.util.Collections.shuffle(pool, new java.util.Random(r.nextLong()));
		for (int i = 0; i < 4 && i < pool.size(); i++) {
			OFFERS.add(pool.get(i));
			SOLD.add(false);
		}
	}

	/** Clic droit sur le marchand : liste des offres avec boutons. */
	public static void talk(ServerPlayer p, Entity npc) {
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✦ « Des choses rares, pour qui sait payer… »").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
		for (int i = 0; i < OFFERS.size(); i++) {
			Offer o = OFFERS.get(i);
			boolean sold = SOLD.get(i);
			MutableComponent line = Component.literal(" " + (i + 1) + ". " + o.label() + " — ").withStyle(sold ? ChatFormatting.DARK_GRAY : ChatFormatting.WHITE)
					.append(Component.literal(Economy.format(o.price())).withStyle(sold ? ChatFormatting.DARK_GRAY : ChatFormatting.GOLD));
			if (sold) line.append(Component.literal("  (vendu)").withStyle(ChatFormatting.DARK_GRAY));
			else {
				int n = i + 1;
				line.append(Component.literal("  [Acheter]").withStyle(st -> st.withColor(ChatFormatting.GREEN).withUnderlined(true)
						.withClickEvent(new ClickEvent.RunCommand("/rpg mystere " + n))
						.withHoverEvent(new HoverEvent.ShowText(Component.literal("Acheter pour " + Economy.format(o.price()))))));
			}
			com.carlostm2.rpgmod.net.Ui.say(p, line);
		}
	}

	/** /rpg mystere n */
	public static void buy(ServerPlayer p, int n) {
		if (merchant == null || merchant.isRemoved() || p.distanceToSqr(merchant) > 10 * 10) {
			p.sendOverlayMessage(Component.literal("Le marchand mystérieux n'est pas là.").withStyle(ChatFormatting.RED));
			return;
		}
		int i = n - 1;
		if (i < 0 || i >= OFFERS.size() || SOLD.get(i)) {
			p.sendOverlayMessage(Component.literal("Cette offre n'est plus disponible.").withStyle(ChatFormatting.RED));
			return;
		}
		Offer o = OFFERS.get(i);
		int purse = Economy.purse(p);
		if (purse < o.price()) {
			p.sendOverlayMessage(Component.literal("Pas assez d'argent : il faut " + Economy.format(o.price()) + ".").withStyle(ChatFormatting.RED));
			return;
		}
		Economy.setPurse(p, purse - o.price());
		SOLD.set(i, true);
		ItemStack st = o.give().get();
		Component name = st.getHoverName();
		if (!p.getInventory().add(st) && !st.isEmpty()) p.spawnAtLocation((ServerLevel) p.level(), st);
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("✦ Acheté : ").withStyle(ChatFormatting.LIGHT_PURPLE).append(name));
		p.level().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 0.8f);
	}
}
