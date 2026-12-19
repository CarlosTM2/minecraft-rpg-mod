package com.carlostm2.rpgmod.world;

import java.util.ArrayList;
import java.util.List;

import com.carlostm2.rpgmod.RpgMod;
import com.carlostm2.rpgmod.kingdom.Kingdom;
import com.carlostm2.rpgmod.kingdom.Kingdoms;
import com.carlostm2.rpgmod.net.Ui;
import com.carlostm2.rpgmod.net.UiPayload;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Blocs pratiques (plus petits qu'un bloc plein) : établi d'artisan (onglet Métiers), pierre de voyage (aller vers une
 * capitale déjà visitée) et coffre de guilde.
 */
public final class UtilityBlocks {
	public static Block ETABLI, PIERRE, COFFRE, AUTEL;
	/** Côté client : ouvre l'onglet Métiers du menu (branché par le client). */
	public static Runnable OPEN_CRAFT;
	/** Capitales découvertes (passé à moins de 60 blocs de leur centre). */
	public static final AttachmentType<List<String>> VISITED = AttachmentRegistry.create(RpgMod.id("capitales_visitees"),
			b -> b.persistent(Codec.STRING.listOf()).initializer(ArrayList::new).copyOnDeath());

	private UtilityBlocks() {
	}

	/** Bloc à forme réduite (boîte en seizièmes). */
	static class Shaped extends Block {
		private final VoxelShape shape;
		private final java.util.function.BiFunction<ServerPlayer, BlockPos, Boolean> use;
		private final boolean clientCraft;

		Shaped(Properties p, VoxelShape shape, java.util.function.BiFunction<ServerPlayer, BlockPos, Boolean> use, boolean clientCraft) {
			super(p);
			this.shape = shape;
			this.use = use;
			this.clientCraft = clientCraft;
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
			return shape;
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, net.minecraft.world.entity.player.Player player, BlockHitResult hit) {
			if (level.isClientSide()) {
				if (clientCraft && OPEN_CRAFT != null) OPEN_CRAFT.run();
				return InteractionResult.SUCCESS;
			}
			if (use != null && player instanceof ServerPlayer sp) use.apply(sp, pos);
			return InteractionResult.SUCCESS;
		}

		@Override
		protected InteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state, Level level, BlockPos pos,
											  net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
			return useWithoutItem(state, level, pos, player, hit);
		}
	}

	public static void init() {
		ETABLI = RpgBlocks.block("etabli_d_artisan", p -> new Shaped(p, Block.box(1, 0, 2, 15, 13, 14), null, true),
				BlockBehaviour.Properties.of().strength(2.5f).sound(SoundType.WOOD).noOcclusion(), true);
		PIERRE = RpgBlocks.block("pierre_de_voyage", p -> new Shaped(p, Block.box(4, 0, 4, 12, 16, 12), (sp, pos) -> {
					travelMenu(sp);
					return true;
				}, false),
				BlockBehaviour.Properties.of().strength(4f).sound(SoundType.AMETHYST).lightLevel(s -> 10).noOcclusion(), true);
		COFFRE = RpgBlocks.block("coffre_de_guilde", p -> new Shaped(p, Block.box(1, 0, 1, 15, 14, 15), (sp, pos) -> {
					String err = com.carlostm2.rpgmod.item.Storage.openGuildChest(sp);
					if (err != null) sp.sendOverlayMessage(Component.literal(err).withStyle(ChatFormatting.RED));
					return true;
				}, false),
				BlockBehaviour.Properties.of().strength(2.5f).sound(SoundType.WOOD).noOcclusion(), true);
		AUTEL = RpgBlocks.block("autel_des_runes", p -> new Shaped(p, Block.box(1, 0, 1, 15, 12, 15), (sp, pos) -> {
					altarMenu(sp);
					return true;
				}, false),
				BlockBehaviour.Properties.of().strength(5f, 9f).sound(SoundType.DEEPSLATE_BRICKS).lightLevel(s -> 9).noOcclusion(), true);
		// Découverte des capitales : la pierre de voyage ne mène que là où l'on est déjà allé.
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(s -> {
			if (s.getTickCount() % 100 != 0) return;
			ServerLevel ow = s.overworld();
			for (ServerPlayer p : s.getPlayerList().getPlayers()) {
				if (p.level() != ow) continue;
				for (Kingdom k : Kingdom.values()) {
					BlockPos c = Kingdoms.capital(ow, k);
					if (c == null || c.distSqr(p.blockPosition()) > 60 * 60) continue;
					List<String> v = ((AttachmentTarget) p).getAttachedOrElse(VISITED, List.of());
					if (v.contains(k.id)) continue;
					List<String> nu = new ArrayList<>(v);
					nu.add(k.id);
					((AttachmentTarget) p).setAttached(VISITED, nu);
					Ui.say(p, Component.literal("Capitale découverte : " + k.name + ". Les pierres de voyage peuvent t'y mener.").withStyle(ChatFormatting.AQUA));
				}
			}
		});
		net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((d, reg, env) -> d.register(
				net.minecraft.commands.Commands.literal("voyage").then(net.minecraft.commands.Commands
						.argument("ville", com.mojang.brigadier.arguments.StringArgumentType.word()).executes(ctx -> {
							travel(ctx.getSource().getPlayerOrException(), com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "ville"));
							return 1;
						}))));
		net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((d, reg, env) -> d.register(
				net.minecraft.commands.Commands.literal("autel").then(net.minecraft.commands.Commands
						.argument("gravure", com.mojang.brigadier.arguments.StringArgumentType.word()).executes(ctx -> {
							engrave(ctx.getSource().getPlayerOrException(), com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "gravure"));
							return 1;
						}))));
	}

	public static final int TRAVEL_COST = 50;

	/** Gravures de l'autel : ingrédients (matériaux) → rune. */
	private record Engraving(String id, String label, com.carlostm2.rpgmod.item.Material out, java.util.Map<com.carlostm2.rpgmod.item.Material, Integer> in) {
	}

	private static final List<Engraving> ENGRAVINGS = List.of(
			new Engraving("forgemagie", "Rune de forgemagie", com.carlostm2.rpgmod.item.Material.RUNE_DE_FORGEMAGIE,
					java.util.Map.of(com.carlostm2.rpgmod.item.Material.ECLAT_RUNIQUE, 4)),
			new Engraving("purification", "Rune de purification", com.carlostm2.rpgmod.item.Material.RUNE_DE_PURIFICATION,
					java.util.Map.of(com.carlostm2.rpgmod.item.Material.RUNE_DE_FORGEMAGIE, 2, com.carlostm2.rpgmod.item.Material.FRAGMENT_D_AME, 4)),
			new Engraving("exotique", "Rune exotique", com.carlostm2.rpgmod.item.Material.RUNE_EXOTIQUE,
					java.util.Map.of(com.carlostm2.rpgmod.item.Material.RUNE_DE_FORGEMAGIE, 3, com.carlostm2.rpgmod.item.Material.RUNE_ANTIQUE, 1)));

	private static int count(ServerPlayer p, net.minecraft.world.item.Item it) {
		int n = 0;
		var inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(it)) n += inv.getItem(i).getCount();
		return n;
	}

	private static void take(ServerPlayer p, net.minecraft.world.item.Item it, int n) {
		var inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize() && n > 0; i++) {
			var st = inv.getItem(i);
			if (!st.is(it)) continue;
			int k = Math.min(n, st.getCount());
			st.shrink(k);
			n -= k;
		}
	}

	private static String recipe(Engraving e) {
		StringBuilder sb = new StringBuilder();
		e.in().forEach((m, n) -> sb.append(sb.length() > 0 ? " + " : "").append(n).append(" ").append(m.displayName));
		return sb.toString();
	}

	private static void altarMenu(ServerPlayer p) {
		List<UiPayload.Option> o = new ArrayList<>();
		for (Engraving e : ENGRAVINGS) {
			boolean ok = e.in().entrySet().stream().allMatch(x -> count(p, com.carlostm2.rpgmod.item.Materials.item(x.getKey())) >= x.getValue());
			o.add(new UiPayload.Option((ok ? "✦ " : "✗ ") + e.label(), "/autel " + e.id(), recipe(e)));
		}
		if (com.carlostm2.rpgmod.rpg.Myriade.is(p)) o.add(new UiPayload.Option("✦ Runes de Shinra Tengen", "/rpg myriade runes", "Changer l'élément d'une forme"));
		o.add(new UiPayload.Option("Fermer", "", ""));
		Ui.dialog(p, Component.literal("Autel des runes\n").withStyle(ChatFormatting.LIGHT_PURPLE)
				.append(Component.literal("Grave des runes à partir de tes matériaux. Survole un choix pour voir la recette.").withStyle(ChatFormatting.GRAY)), o);
	}

	private static boolean near(ServerPlayer p, Block b) {
		BlockPos at = p.blockPosition();
		for (BlockPos q : BlockPos.betweenClosed(at.offset(-5, -2, -5), at.offset(5, 2, 5)))
			if (p.level().getBlockState(q).is(b)) return true;
		return false;
	}

	private static void engrave(ServerPlayer p, String id) {
		Engraving e = ENGRAVINGS.stream().filter(x -> x.id().equals(id)).findFirst().orElse(null);
		if (e == null) return;
		if (!near(p, AUTEL)) {
			p.sendOverlayMessage(Component.literal("Approche-toi d'un autel des runes.").withStyle(ChatFormatting.RED));
			return;
		}
		for (var x : e.in().entrySet())
			if (count(p, com.carlostm2.rpgmod.item.Materials.item(x.getKey())) < x.getValue()) {
				p.sendOverlayMessage(Component.literal("Il manque : " + recipe(e)).withStyle(ChatFormatting.RED));
				return;
			}
		e.in().forEach((m, n) -> take(p, com.carlostm2.rpgmod.item.Materials.item(m), n));
		var out = new net.minecraft.world.item.ItemStack(com.carlostm2.rpgmod.item.Materials.item(e.out()));
		if (!p.getInventory().add(out)) p.spawnAtLocation((ServerLevel) p.level(), out);
		p.level().playSound(null, p.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1f, 1f);
		((ServerLevel) p.level()).sendParticles(net.minecraft.core.particles.ParticleTypes.ENCHANT, p.getX(), p.getY() + 1.5, p.getZ(), 40, 0.6, 0.6, 0.6, 0.5);
		Ui.say(p, Component.literal("Gravé : " + e.label() + ".").withStyle(ChatFormatting.LIGHT_PURPLE));
	}

	private static void travelMenu(ServerPlayer p) {
		List<UiPayload.Option> o = new ArrayList<>();
		List<String> v = ((AttachmentTarget) p).getAttachedOrElse(VISITED, List.of());
		for (Kingdom k : Kingdom.values())
			if (v.contains(k.id) && Kingdoms.capital(p.level().getServer().overworld(), k) != null)
				o.add(new UiPayload.Option(k.name, "/voyage " + k.id, "Voyage vers la capitale (" + com.carlostm2.rpgmod.item.Economy.format(TRAVEL_COST) + ")"));
		// Les mondes déjà découverts (Plan élémentaire, Royaume des Ombres, Abysses profondes).
		String[][] worlds = {{"plan_elementaire", "Plan élémentaire"}, {"royaume_des_ombres", "Royaume des Ombres"}, {"abysses_profondes", "Abysses profondes"}};
		for (String[] w : worlds)
			if (com.carlostm2.rpgmod.event.Discoveries.known(p, w[0]))
				o.add(new UiPayload.Option("✦ " + w[1], "/voyage " + w[0], "Vers l'arrivée de ce monde (" + com.carlostm2.rpgmod.item.Economy.format(TRAVEL_COST * 10) + ")"));
		Component text = Component.literal("Pierre de voyage\n").withStyle(ChatFormatting.AQUA)
				.append(Component.literal(o.isEmpty() ? "Aucune capitale découverte : approche-toi d'une capitale pour l'ajouter." :
						"Choisis une capitale déjà visitée.").withStyle(ChatFormatting.GRAY));
		o.add(new UiPayload.Option("Fermer", "", ""));
		Ui.dialog(p, text, o);
	}

	private static void travel(ServerPlayer p, String id) {
		if (id.equals("plan_elementaire") || id.equals("royaume_des_ombres") || id.equals("abysses_profondes")) {
			if (!com.carlostm2.rpgmod.event.Discoveries.known(p, id) || !near(p, PIERRE)) return;
			if (com.carlostm2.rpgmod.item.Economy.purse(p) < TRAVEL_COST * 10) {
				p.sendOverlayMessage(Component.literal("Il faut " + com.carlostm2.rpgmod.item.Economy.format(TRAVEL_COST * 10) + ".").withStyle(ChatFormatting.RED));
				return;
			}
			var before = p.level();
			switch (id) {
				case "plan_elementaire" -> PlanElementaire.enter(p);
				case "royaume_des_ombres" -> RoyaumeOmbres.enter(p);
				default -> AbyssesProfondes.enter(p);
			}
			if (p.level() != before) com.carlostm2.rpgmod.item.Economy.setPurse(p, com.carlostm2.rpgmod.item.Economy.purse(p) - TRAVEL_COST * 10);
			return;
		}
		Kingdom k = null;
		for (Kingdom x : Kingdom.values()) if (x.id.equals(id)) k = x;
		if (k == null || !((AttachmentTarget) p).getAttachedOrElse(VISITED, List.of()).contains(id)) return;
		// Il faut être près d'une pierre de voyage.
		boolean near = false;
		BlockPos at = p.blockPosition();
		for (BlockPos q : BlockPos.betweenClosed(at.offset(-4, -2, -4), at.offset(4, 2, 4)))
			if (p.level().getBlockState(q).is(PIERRE)) {
				near = true;
				break;
			}
		if (!near) {
			p.sendOverlayMessage(Component.literal("Approche-toi d'une pierre de voyage.").withStyle(ChatFormatting.RED));
			return;
		}
		if (com.carlostm2.rpgmod.item.Economy.purse(p) < TRAVEL_COST) {
			p.sendOverlayMessage(Component.literal("Il faut " + com.carlostm2.rpgmod.item.Economy.format(TRAVEL_COST) + ".").withStyle(ChatFormatting.RED));
			return;
		}
		ServerLevel ow = p.level().getServer().overworld();
		BlockPos c = Kingdoms.capital(ow, k);
		if (c == null) return;
		com.carlostm2.rpgmod.item.Economy.setPurse(p, com.carlostm2.rpgmod.item.Economy.purse(p) - TRAVEL_COST);
		int y = ow.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX(), c.getZ() + 8);
		com.carlostm2.rpgmod.dungeon.DungeonInstance.tp(p, ow, c.getX() + 0.5, y, c.getZ() + 8.5);
		ow.playSound(null, p.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1f, 1.2f);
	}
}
