package com.carlostm2.rpgmod.tower;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.world.RpgDims;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * La Tour (inspirée de Tower of God) : 100 étages dans sa propre dimension. On y entre avec le Sceau de la
 * Tour (réutilisable) : depuis l'étage 1, ou depuis le dernier palier atteint (11, 21, 31…). Les monstres ont
 * le niveau de l'étage. Un gardien tous les 10 étages. Le record de chacun est gardé, et classé.
 */
public final class Towers {
	public static final int MAX_FLOOR = 100;
	/** Meilleur étage franchi par le joueur. */
	public static final AttachmentType<Integer> BEST = AttachmentRegistry.create(RpgMod.id("tour_record"), b -> b
			.persistent(com.mojang.serialization.Codec.INT)
			.initializer(() -> 0)
			.copyOnDeath()
			.syncWith(net.minecraft.network.codec.ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));
	/** Sur l'Overworld : nom du joueur → meilleur étage (classement). */
	public static final AttachmentType<Map<String, Integer>> RANKING = AttachmentRegistry.create(RpgMod.id("tour_classement"), b -> b
			.persistent(com.mojang.serialization.Codec.unboundedMap(com.mojang.serialization.Codec.STRING, com.mojang.serialization.Codec.INT))
			.initializer(HashMap::new));

	public static Item SCEAU_DE_LA_TOUR;
	/** Épreuves de survie raccourcies (tests automatiques). */
	public static boolean fastTrials;
	private static final List<TowerInstance> RUNNING = new ArrayList<>();
	private static int nextSlot;

	private Towers() {
	}

	public static class TowerSeal extends Item {
		public TowerSeal(Properties p) {
			super(p);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			if (player instanceof ServerPlayer p) menu(p);
			return InteractionResult.SUCCESS;
		}
	}

	public static void init() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, RpgMod.id("sceau_de_la_tour"));
		SCEAU_DE_LA_TOUR = Registry.register(BuiltInRegistries.ITEM, key, new TowerSeal(new Item.Properties().setId(key).stacksTo(1)
				.component(net.minecraft.core.component.DataComponents.TOOLTIP_STYLE, com.carlostm2.rpgmod.item.ItemRarity.LEGENDAIRE.tooltipStyle())));
		ServerTickEvents.END_SERVER_TICK.register(Towers::tick);
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			RUNNING.clear();
			com.carlostm2.rpgmod.world.InstanceSlots.clear();
		});
		ServerPlayerEvents.AFTER_RESPAWN.register((oldP, newP, alive) -> {
			for (TowerInstance t : RUNNING) if (t.onRespawn(newP)) return;
		});
	}

	public static int best(Player p) {
		return ((AttachmentTarget) p).getAttachedOrElse(BEST, 0);
	}

	/** Enregistre un étage franchi (record personnel et classement). */
	static void record(ServerPlayer p, int floor) {
		if (floor <= best(p)) return;
		((AttachmentTarget) p).setAttached(BEST, floor);
		ServerLevel ow = p.level().getServer().overworld();
		Map<String, Integer> m = new HashMap<>(((AttachmentTarget) ow).getAttachedOrCreate(RANKING));
		m.merge(p.getName().getString(), floor, Math::max);
		((AttachmentTarget) ow).setAttached(RANKING, m);
		if (floor == 50) {
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("Au 50e étage, une fissure s'ouvre dans le mur : un passage vers les Abysses. Le Sceau de la Tour peut maintenant t'y conduire.")
					.withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD));
		}
	}

	public static int checkpoint(Player p) {
		return Math.max(1, (best(p) / 10) * 10 + 1);
	}

	/** Menu du Sceau dans le chat. */
	public static void menu(ServerPlayer p) {
		int best = best(p), cp = Math.min(MAX_FLOOR, checkpoint(p));
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("━━━ La Tour ━━━  record : étage " + best + " / " + MAX_FLOOR).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		MutableComponent line = Component.literal(" ").append(button("[Étage 1]", "/rpg tour 1", "Recommencer depuis le bas"));
		if (cp > 1) line.append(Component.literal("  ")).append(button("[Reprendre à l'étage " + cp + "]", "/rpg tour " + cp, "Depuis ton dernier palier"));
		if (Abysses.in(p.level())) line.append(Component.literal("  ")).append(button("[Remonter]", "/rpg abysses sortir", "Quitter les Abysses"));
		else if (best >= 50) line.append(Component.literal("  ")).append(button("[Abysses]", "/rpg abysses", "Descendre dans les Abysses (niveau 90+)"));
		line.append(Component.literal("  ")).append(button("[Classement]", "/rpg tour classement", "Les meilleurs grimpeurs"));
		com.carlostm2.rpgmod.net.Ui.say(p, line);
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal(" Tous les joueurs à 10 blocs montent avec toi. Mourir arrête la montée.").withStyle(ChatFormatting.GRAY));
	}

	private static Component button(String label, String cmd, String hover) {
		return Component.literal(label).withStyle(st -> st.withColor(ChatFormatting.AQUA).withUnderlined(true)
				.withClickEvent(new ClickEvent.RunCommand(cmd)).withHoverEvent(new HoverEvent.ShowText(Component.literal(hover))));
	}

	public static void ranking(ServerPlayer p) {
		Map<String, Integer> m = ((AttachmentTarget) p.level().getServer().overworld()).getAttachedOrCreate(RANKING);
		List<Map.Entry<String, Integer>> list = new ArrayList<>(m.entrySet());
		list.sort((a, b) -> b.getValue() - a.getValue());
		com.carlostm2.rpgmod.net.Ui.say(p, Component.literal("━━━ Classement de la Tour ━━━").withStyle(ChatFormatting.GOLD));
		for (int i = 0; i < Math.min(10, list.size()); i++) {
			com.carlostm2.rpgmod.net.Ui.say(p, Component.literal(" " + (i + 1) + ". " + list.get(i).getKey() + " — étage " + list.get(i).getValue())
					.withStyle(i == 0 ? ChatFormatting.YELLOW : ChatFormatting.WHITE));
		}
		if (list.isEmpty()) com.carlostm2.rpgmod.net.Ui.say(p, Component.literal(" Personne n'a encore franchi d'étage.").withStyle(ChatFormatting.GRAY));
	}

	public static TowerInstance instanceOf(ServerPlayer p) {
		for (TowerInstance t : RUNNING) if (t.party.contains(p.getUUID())) return t;
		return null;
	}

	/** Lance une montée à partir de cet étage (1 ou un palier déjà atteint). */
	public static boolean start(ServerPlayer p, int floor) {
		if (RpgDims.inInstance(p)) {
			p.sendOverlayMessage(Component.literal("Tu es déjà dans une instance.").withStyle(ChatFormatting.RED));
			return false;
		}
		if (floor != 1 && floor > checkpoint(p)) {
			p.sendOverlayMessage(Component.literal("Tu n'as pas encore atteint ce palier.").withStyle(ChatFormatting.RED));
			return false;
		}
		floor = Math.max(1, Math.min(MAX_FLOOR, floor));
		MinecraftServer server = p.level().getServer();
		ServerLevel level = RpgDims.tour(server);
		if (level == null) {
			RpgDims.missing(p, "la Tour");
			return false;
		}
		int slot = com.carlostm2.rpgmod.world.InstanceSlots.allocate(level.dimension());
		if (slot < 0) {
			p.sendOverlayMessage(Component.literal("La Tour est pleine, réessaie dans un instant.").withStyle(ChatFormatting.RED));
			return false;
		}
		List<ServerPlayer> group = com.carlostm2.rpgmod.party.Parties.departing(p, 0, o -> true, "la Tour");
		BlockPos center = new BlockPos(slot * 200, 100, 0);
		TowerInstance t = new TowerInstance(level, center);
		t.slot = slot;
		RUNNING.add(t);
		t.enter(group, floor);
		return true;
	}

	public static boolean leave(ServerPlayer p) {
		TowerInstance t = instanceOf(p);
		if (t == null) return false;
		t.leave(p);
		return true;
	}

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % 10 != 0) return;
		RUNNING.removeIf(t -> {
			if (!t.finished && t.tick()) return false;
			com.carlostm2.rpgmod.world.InstanceSlots.release(t.level.dimension(), t.slot);
			return true;
		});
	}
}
